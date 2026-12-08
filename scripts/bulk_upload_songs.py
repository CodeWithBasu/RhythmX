#!/usr/bin/env python3
"""
RhythmX Block & Playlist Uploader (R2 CDN + Cloudinary + 128kbps AAC Compression)
Supports:
  1. Local folder of audio files (.mp3/.m4a/.flac/.wav/.ogg/.aac):
       python scripts/bulk_upload_songs.py --dir "C:\\Users\\You\\Music" --language Hindi
  2. Line-by-line song queries file (fetched via yt-dlp -> ffmpeg 128k AAC -> R2/Cloudinary -> MongoDB):
       python scripts/bulk_upload_songs.py --query-file songs.txt --language Punjabi
  3. YouTube playlist URL (fetched concurrently -> 128k AAC -> R2/Cloudinary -> MongoDB):
       python scripts/bulk_upload_songs.py --playlist "https://youtube.com/playlist?list=..." --language Hindi
"""

import argparse
import concurrent.futures
import hashlib
import hmac
import mimetypes
import os
import re
import shutil
import subprocess
import tempfile
import threading
import urllib.parse
import uuid
from datetime import datetime, timezone

import requests
import yt_dlp
from pymongo import MongoClient

AUDIO_EXTS = {".mp3", ".m4a", ".flac", ".wav", ".ogg", ".aac", ".opus", ".webm"}
JUNK_PATTERNS = re.compile(
    r"\s*[\[(][^)\]]*\b(official\s+video|official\s+audio|music\s+video|lyric\s+video|lyrics|visualizer|hd|4k|320\s*kbps|full\s+song|mp3)\b[^)\]]*[\])]",
    re.IGNORECASE,
)


def load_dotenv(path=".env"):
    if not os.path.exists(path):
        return
    with open(path, "r", encoding="utf-8") as f:
        for raw in f:
            line = raw.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, v = line.split("=", 1)
            k = k.strip()
            v = v.strip().strip('"').strip("'")
            if k and k not in os.environ:
                os.environ[k] = v


def find_ffmpeg_exe() -> str | None:
    exe = shutil.which("ffmpeg")
    if exe:
        return exe
    try:
        import imageio_ffmpeg

        return imageio_ffmpeg.get_ffmpeg_exe()
    except Exception:
        return None


def optimize_audio_for_streaming(
    src_path: str,
    ffmpeg_exe: str | None,
    bitrate: str,
    tmp_dir: str,
) -> tuple[str, int]:
    """
    Compresses oversized/uncompressed audio into fast-start 128kbps AAC (.m4a)
    so files shrink from ~11-18 MB down to ~3-4 MB with instant HTTP seeking.
    Returns (upload_file_path, duration_hint_or_0).
    """
    if bitrate.lower() == "raw" or not ffmpeg_exe:
        return src_path, 0

    ext = os.path.splitext(src_path)[1].lower()
    size_bytes = os.path.getsize(src_path)
    # Already compact streaming format <= 4.8 MB -> skip re-encoding
    if ext in {".m4a", ".mp3", ".aac", ".opus", ".ogg"} and size_bytes <= 4_800_000:
        return src_path, 0

    out_path = os.path.join(tmp_dir, f"{uuid.uuid4().hex[:10]}.m4a")
    cmd = [
        ffmpeg_exe,
        "-y",
        "-i",
        src_path,
        "-vn",
        "-c:a",
        "aac",
        "-b:a",
        bitrate,
        "-movflags",
        "+faststart",
        out_path,
    ]
    try:
        proc = subprocess.run(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=120)
        if proc.returncode == 0 and os.path.exists(out_path) and os.path.getsize(out_path) > 8192:
            # Keep whichever is smaller
            if os.path.getsize(out_path) < size_bytes or ext in {".wav", ".flac", ".webm"}:
                return out_path, 0
    except Exception:
        pass
    return src_path, 0


def clean_title_artist(raw_title: str, raw_artist: str = ""):
    title = JUNK_PATTERNS.sub(" ", raw_title or "").strip()
    title = re.sub(r"\s+", " ", title).strip(" -|/")
    artist = (raw_artist or "").replace(" - Topic", "").replace(" VEVO", "").strip()
    if " - " in title and not artist:
        left, right = title.split(" - ", 1)
        if left.strip() and right.strip():
            artist, title = left.strip(), right.strip()
    return title or raw_title, artist or "Unknown Artist"


def infer_mood(title: str, artist: str, override: str | None) -> str | None:
    if override and override.lower() != "auto":
        return override
    hay = f"{title} {artist}".lower()
    if re.search(r"gym|workout|beast|power|pump", hay):
        return "Workout"
    if re.search(r"party|dj|club|dance|swag|remix", hay):
        return "Party"
    if re.search(r"love|ishq|dil|mohabbat|pyar|tum|romance", hay):
        return "Romance"
    if re.search(r"sad|dard|bewafa|broken|channa|alone", hay):
        return "Sad"
    if re.search(r"lofi|chill|relax|sleep|acoustic|unplugged", hay):
        return "Relax"
    return None


def lookup_itunes_artwork(title: str, artist: str) -> str | None:
    term = f"{title} {'' if artist == 'Unknown Artist' else artist}".strip()
    if not term:
        return None
    try:
        r = requests.get(
            f"https://itunes.apple.com/search?term={urllib.parse.quote(term)}&entity=song&limit=1",
            timeout=6,
        )
        if r.ok:
            results = r.json().get("results") or []
            if results and results[0].get("artworkUrl100"):
                return str(results[0]["artworkUrl100"]).replace("100x100", "600x600").replace("http://", "https://")
    except Exception:
        pass
    return None


def get_r2_config():
    account_id = os.environ.get("R2_ACCOUNT_ID", "").strip()
    access_key = os.environ.get("R2_ACCESS_KEY_ID", "").strip()
    secret_key = os.environ.get("R2_SECRET_ACCESS_KEY", "").strip()
    bucket = os.environ.get("R2_BUCKET", "").strip()
    public_url = os.environ.get("R2_PUBLIC_URL", "").strip().rstrip("/")
    if account_id and access_key and secret_key and bucket and public_url:
        return {
            "account_id": account_id,
            "access_key": access_key,
            "secret_key": secret_key,
            "bucket": bucket,
            "public_url": public_url,
        }
    return None


def _sigv4_sign(key: bytes, msg: str) -> bytes:
    return hmac.new(key, msg.encode("utf-8"), hashlib.sha256).digest()


def upload_r2_audio(file_path: str, title: str, r2_cfg: dict) -> str | None:
    """
    Uploads audio directly to Cloudflare R2 via AWS4-HMAC-SHA256 PUT (no boto3 required).
    """
    ext = os.path.splitext(file_path)[1].lower() or ".m4a"
    safe_slug = re.sub(r"[^a-zA-Z0-9._-]+", "-", title).strip("-")[:56] or "track"
    ym = datetime.now(timezone.utc).strftime("%Y-%m")
    object_key = f"audio/{ym}/bulk-{uuid.uuid4().hex[:8]}-{safe_slug}{ext}"

    host = f"{r2_cfg['account_id']}.r2.cloudflarestorage.com"
    encoded_bucket = urllib.parse.quote(r2_cfg["bucket"], safe="")
    encoded_key = "/".join(urllib.parse.quote(seg, safe="") for seg in object_key.split("/"))
    canonical_uri = f"/{encoded_bucket}/{encoded_key}"
    endpoint = f"https://{host}{canonical_uri}"

    content_type = (
        "audio/mp4"
        if ext == ".m4a"
        else mimetypes.guess_type(file_path)[0] or "audio/mpeg"
    )
    now = datetime.now(timezone.utc)
    amz_date = now.strftime("%Y%m%dT%H%M%SZ")
    date_stamp = now.strftime("%Y%m%d")
    region = "auto"
    service = "s3"
    credential_scope = f"{date_stamp}/{region}/{service}/aws4_request"
    payload_hash = "UNSIGNED-PAYLOAD"

    canonical_headers = (
        f"content-type:{content_type}\n"
        f"host:{host}\n"
        f"x-amz-content-sha256:{payload_hash}\n"
        f"x-amz-date:{amz_date}\n"
    )
    signed_headers = "content-type;host;x-amz-content-sha256;x-amz-date"
    canonical_request = "\n".join([
        "PUT",
        canonical_uri,
        "",
        canonical_headers,
        signed_headers,
        payload_hash,
    ])
    string_to_sign = "\n".join([
        "AWS4-HMAC-SHA256",
        amz_date,
        credential_scope,
        hashlib.sha256(canonical_request.encode("utf-8")).hexdigest(),
    ])

    k_date = _sigv4_sign(("AWS4" + r2_cfg["secret_key"]).encode("utf-8"), date_stamp)
    k_region = _sigv4_sign(k_date, region)
    k_service = _sigv4_sign(k_region, service)
    k_signing = _sigv4_sign(k_service, "aws4_request")
    signature = hmac.new(k_signing, string_to_sign.encode("utf-8"), hashlib.sha256).hexdigest()

    headers = {
        "Content-Type": content_type,
        "x-amz-content-sha256": payload_hash,
        "x-amz-date": amz_date,
        "Authorization": (
            f"AWS4-HMAC-SHA256 Credential={r2_cfg['access_key']}/{credential_scope}, "
            f"SignedHeaders={signed_headers}, Signature={signature}"
        ),
    }

    with open(file_path, "rb") as f:
        res = requests.put(endpoint, data=f, headers=headers, timeout=180)
    if res.ok:
        return f"{r2_cfg['public_url']}/{encoded_key}"
    print(f"[R2 Error] {res.status_code}: {res.text[:220]}")
    return None


def upload_cloudinary_audio(file_path: str, cloud_name: str, upload_preset: str) -> str | None:
    url = f"https://api.cloudinary.com/v1_1/{cloud_name}/video/upload"
    with open(file_path, "rb") as f:
        res = requests.post(url, files={"file": f}, data={"upload_preset": upload_preset}, timeout=180)
    if res.ok:
        return res.json().get("secure_url")
    print(f"[Cloudinary Error] {res.status_code}: {res.text[:200]}")
    return None


def main():
    parser = argparse.ArgumentParser(description="RhythmX Bulk Song Uploader (R2/Cloudinary + 128k AAC)")
    parser.add_argument("--dir", help="Local directory of audio files to upload as a block")
    parser.add_argument("--query-file", help="Text file with one song search query per line")
    parser.add_argument("--playlist", help="YouTube playlist URL to fetch & upload")
    parser.add_argument("--language", default="Hindi", help="Language tag for uploaded block")
    parser.add_argument("--mood", default="Auto", help="Optional mood override (or Auto)")
    parser.add_argument("--bitrate", default="128k", help="AAC target bitrate (e.g. 128k, 96k, or 'raw')")
    parser.add_argument("--workers", type=int, default=4, help="Concurrent upload workers")
    args = parser.parse_args()

    load_dotenv()
    mongo_uri = os.environ.get("DATABASE_URL") or os.environ.get("MONGO_URI")
    if not mongo_uri:
        raise RuntimeError("Missing DATABASE_URL or MONGO_URI in .env or environment")

    r2_cfg = get_r2_config()
    ffmpeg_exe = find_ffmpeg_exe()
    cloud_name = os.environ.get("NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME", "dlmpk5juu")
    upload_preset = os.environ.get("NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET", "rhythmx_unsigned")

    print(
        f"[RhythmX Uploader] Target Storage: {'Cloudflare R2 CDN' if r2_cfg else 'Cloudinary Fallback'} | "
        f"Compression: {args.bitrate if ffmpeg_exe else 'raw (ffmpeg unavailable)'}"
    )

    client = MongoClient(mongo_uri)
    songs_col = client.RhythmX.songs
    lock = threading.Lock()

    def exists_in_db(title: str) -> bool:
        return songs_col.find_one({"title": {"$regex": f"^{re.escape(title)}$", "$options": "i"}}) is not None

    def upload_audio(file_path: str, title: str) -> str | None:
        if r2_cfg:
            return upload_r2_audio(file_path, title, r2_cfg)
        return upload_cloudinary_audio(file_path, cloud_name, upload_preset)

    def process_local_file(file_path: str):
        base_name = os.path.splitext(os.path.basename(file_path))[0]
        title, artist = clean_title_artist(base_name)
        with lock:
            if exists_in_db(title):
                print(f"[Skip] Already in DB: {title}")
                return
        with tempfile.TemporaryDirectory() as tmpdir:
            optimized_path, _ = optimize_audio_for_streaming(file_path, ffmpeg_exe, args.bitrate, tmpdir)
            orig_mb = round(os.path.getsize(file_path) / 1048576, 2)
            opt_mb = round(os.path.getsize(optimized_path) / 1048576, 2)
            print(f"[Uploading] {title} - {artist} ({orig_mb}MB -> {opt_mb}MB)")
            secure_url = upload_audio(optimized_path, title)
            if not secure_url:
                return
            art = lookup_itunes_artwork(title, artist)
            songs_col.insert_one({
                "title": title,
                "artist": artist,
                "mood": infer_mood(title, artist, args.mood),
                "url": secure_url,
                "imageUrl": art,
                "language": args.language,
                "duration": 0,
                "uploadedBy": "bulk-uploader",
                "uploadedByEmail": "system@rhythmx.com",
                "createdAt": datetime.now(timezone.utc),
                "likedBy": [],
            })
            print(f"[Saved] {title}")

    def process_query(target: str):
        with tempfile.TemporaryDirectory() as tmpdir:
            ydl_opts = {
                "format": "140/251/bestaudio/best",
                "outtmpl": os.path.join(tmpdir, "%(id)s.%(ext)s"),
                "noplaylist": True,
                "quiet": True,
                "match_filter": yt_dlp.utils.match_filter_func("duration < 600"),
            }
            query = target if target.startswith("http") else f"ytsearch1:{target} audio"
            try:
                with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                    info = ydl.extract_info(query, download=True)
                    entries = info.get("entries", []) if "entries" in info else [info]
                    for entry in entries:
                        if not entry:
                            continue
                        raw_t = entry.get("track") or entry.get("title") or target
                        raw_a = entry.get("artist") or entry.get("channel") or ""
                        title, artist = clean_title_artist(raw_t, raw_a)
                        with lock:
                            if exists_in_db(title):
                                print(f"[Skip] Already in DB: {title}")
                                continue
                        local_files = [
                            os.path.join(tmpdir, f)
                            for f in os.listdir(tmpdir)
                            if os.path.splitext(f)[1].lower() in AUDIO_EXTS
                        ]
                        if not local_files:
                            continue
                        optimized_path, _ = optimize_audio_for_streaming(local_files[0], ffmpeg_exe, args.bitrate, tmpdir)
                        orig_mb = round(os.path.getsize(local_files[0]) / 1048576, 2)
                        opt_mb = round(os.path.getsize(optimized_path) / 1048576, 2)
                        print(f"[Uploading] {title} - {artist} ({orig_mb}MB -> {opt_mb}MB)")
                        secure_url = upload_audio(optimized_path, title)
                        if secure_url:
                            image_url = lookup_itunes_artwork(title, artist) or entry.get("thumbnail")
                            songs_col.insert_one({
                                "title": title,
                                "artist": artist,
                                "mood": infer_mood(title, artist, args.mood),
                                "url": secure_url,
                                "imageUrl": image_url,
                                "language": args.language,
                                "duration": int(entry.get("duration") or 0),
                                "uploadedBy": "bulk-uploader",
                                "uploadedByEmail": "system@rhythmx.com",
                                "createdAt": datetime.now(timezone.utc),
                                "likedBy": [],
                            })
                            print(f"[Saved] {title}")
            except Exception as exc:
                print(f"[Error] {target}: {exc}")

    if args.dir:
        files = [
            os.path.join(root, name)
            for root, _, filenames in os.walk(args.dir)
            for name in filenames
            if os.path.splitext(name)[1].lower() in AUDIO_EXTS
        ]
        print(f"Found {len(files)} audio files in {args.dir}")
        with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as ex:
            list(ex.map(process_local_file, files))
    elif args.query_file:
        with open(args.query_file, "r", encoding="utf-8") as f:
            queries = [line.strip() for line in f if line.strip() and not line.strip().startswith("#")]
        print(f"Fetching & uploading {len(queries)} tracks...")
        with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as ex:
            list(ex.map(process_query, queries))
    elif args.playlist:
        print(f"Extracting playlist entries from {args.playlist}...")
        with yt_dlp.YoutubeDL({"extract_flat": True, "quiet": True}) as ydl:
            info = ydl.extract_info(args.playlist, download=False)
            urls = [e.get("url") or f"https://www.youtube.com/watch?v={e['id']}" for e in info.get("entries", []) if e and (e.get("url") or e.get("id"))]
        print(f"Fetching & uploading {len(urls)} playlist tracks...")
        with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as ex:
            list(ex.map(process_query, urls))
    else:
        parser.print_help()


if __name__ == "__main__":
    main()
