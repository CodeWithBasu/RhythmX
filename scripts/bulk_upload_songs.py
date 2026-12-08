#!/usr/bin/env python3
"""
RhythmX Block & Playlist Uploader
Supports:
  1. Local folder of audio files (.mp3/.m4a/.flac/.wav/.ogg/.aac):
       python scripts/bulk_upload_songs.py --dir "C:\\Users\\You\\Music" --language Hindi
  2. Line-by-line song queries file (fetched via yt-dlp -> Cloudinary -> MongoDB):
       python scripts/bulk_upload_songs.py --query-file songs.txt --language Punjabi
  3. YouTube playlist URL (fetched concurrently -> Cloudinary -> MongoDB):
       python scripts/bulk_upload_songs.py --playlist "https://youtube.com/playlist?list=..." --language Hindi
"""

import argparse
import concurrent.futures
import os
import re
import tempfile
import threading
import urllib.parse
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


def upload_cloudinary_audio(file_path: str, cloud_name: str, upload_preset: str) -> str | None:
    url = f"https://api.cloudinary.com/v1_1/{cloud_name}/video/upload"
    with open(file_path, "rb") as f:
        res = requests.post(url, files={"file": f}, data={"upload_preset": upload_preset}, timeout=180)
    if res.ok:
        return res.json().get("secure_url")
    print(f"[Cloudinary Error] {res.status_code}: {res.text[:200]}")
    return None


def main():
    parser = argparse.ArgumentParser(description="RhythmX Bulk Song Uploader")
    parser.add_argument("--dir", help="Local directory of audio files to upload as a block")
    parser.add_argument("--query-file", help="Text file with one song search query per line")
    parser.add_argument("--playlist", help="YouTube playlist URL to fetch & upload")
    parser.add_argument("--language", default="Hindi", help="Language tag for uploaded block")
    parser.add_argument("--mood", default="Auto", help="Optional mood override (or Auto)")
    parser.add_argument("--workers", type=int, default=4, help="Concurrent upload workers")
    args = parser.parse_args()

    load_dotenv()
    mongo_uri = os.environ.get("DATABASE_URL") or os.environ.get("MONGO_URI")
    if not mongo_uri:
        raise RuntimeError("Missing DATABASE_URL or MONGO_URI in .env or environment")

    cloud_name = os.environ.get("NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME", "dlmpk5juu")
    upload_preset = os.environ.get("NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET", "rhythmx_unsigned")

    client = MongoClient(mongo_uri)
    songs_col = client.RhythmX.songs
    lock = threading.Lock()

    def exists_in_db(title: str) -> bool:
        return songs_col.find_one({"title": {"$regex": f"^{re.escape(title)}$", "$options": "i"}}) is not None

    def process_local_file(file_path: str):
        base_name = os.path.splitext(os.path.basename(file_path))[0]
        title, artist = clean_title_artist(base_name)
        with lock:
            if exists_in_db(title):
                print(f"[Skip] Already in DB: {title}")
                return
        print(f"[Uploading] {title} - {artist}")
        secure_url = upload_cloudinary_audio(file_path, cloud_name, upload_preset)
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
                "format": "251/bestaudio/best",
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
                        print(f"[Uploading] {title} - {artist}")
                        secure_url = upload_cloudinary_audio(local_files[0], cloud_name, upload_preset)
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
