import { API_BASE } from '@/lib/api-base';
import { cleanTrackMetadata } from '@/lib/metadata-cleaner';
import { fetchCachedArtwork } from '@/lib/artwork-cache';

export const AUDIO_EXTENSION_REGEX = /\.(mp3|wav|flac|m4a|ogg|aac|opus|webm)$/i;

export function isSupportedAudioFile(file: File): boolean {
  return file.type.startsWith('audio/') || AUDIO_EXTENSION_REGEX.test(file.name);
}

export function probeAudioDurationSec(file: File): Promise<number> {
  if (typeof window === 'undefined') return Promise.resolve(0);
  return new Promise((resolve) => {
    const blobUrl = URL.createObjectURL(file);
    const probe = new Audio();
    probe.preload = 'metadata';
    let settled = false;

    const finalize = (durationSec: number) => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      probe.onloadedmetadata = null;
      probe.onerror = null;
      URL.revokeObjectURL(blobUrl);
      resolve(durationSec);
    };

    const timer = window.setTimeout(() => finalize(0), 6000);
    probe.onloadedmetadata = () => {
      const dur = Number.isFinite(probe.duration) ? Math.floor(probe.duration) : 0;
      finalize(Math.max(0, dur));
    };
    probe.onerror = () => finalize(0);
    probe.src = blobUrl;
  });
}

export function extractEmbeddedAudioTags(
  file: File
): Promise<{ title?: string; artist?: string; imageUrl?: string | null }> {
  return new Promise((resolve) => {
    try {
      const jsmediatags = require('jsmediatags/dist/jsmediatags.min.js');
      if (!jsmediatags) {
        resolve({});
        return;
      }
      jsmediatags.read(file, {
        onSuccess: (tag: any) => {
          const tags = tag?.tags || {};
          const title = typeof tags.title === 'string' && tags.title.trim() ? tags.title.trim() : undefined;
          const artist = typeof tags.artist === 'string' && tags.artist.trim() ? tags.artist.trim() : undefined;
          let imageUrl: string | null = null;
          const picture = tags.picture;
          if (picture?.data) {
            let binary = '';
            for (let i = 0; i < picture.data.length; i++) {
              binary += String.fromCharCode(picture.data[i]);
            }
            imageUrl = `data:${picture.format};base64,${btoa(binary)}`;
          }
          resolve({ title, artist, imageUrl });
        },
        onError: () => resolve({}),
      });
    } catch {
      resolve({});
    }
  });
}

export function inferBatchTrackDefaults(fileNameOrTitle: string, rawArtist = ''): {
  title: string;
  artist: string;
  mood: string;
} {
  const noExt = fileNameOrTitle.replace(/\.[^/.]+$/, '').trim();
  const cleaned = cleanTrackMetadata(noExt, rawArtist);
  const title = cleaned.cleanTitle || noExt || 'Untitled Track';
  const artist = cleaned.cleanArtist || cleaned.primaryArtist || 'Unknown Artist';
  const hay = `${title} ${artist}`.toLowerCase();

  let mood = 'Auto';
  if (/gym|workout|beast|power|pump|run|fit/.test(hay)) mood = 'Workout';
  else if (/party|dj|club|dance|night|bass|swag|remix/.test(hay)) mood = 'Party';
  else if (/love|ishq|dil|mohabbat|pyar|tum|tera|meri|romance|romantic/.test(hay)) mood = 'Romance';
  else if (/sad|dard|bewafa|broken|alone|tears|judaa|channa/.test(hay)) mood = 'Sad';
  else if (/lofi|chill|relax|sleep|night|dream|acoustic|unplugged/.test(hay)) mood = 'Relax';
  else if (/drive|highway|flight|safari|road|commute/.test(hay)) mood = 'Commute';

  return { title, artist, mood };
}

export async function inspectAudioFileForBatch(file: File): Promise<{
  title: string;
  artist: string;
  mood: string;
  duration: number;
  imageUrl: string | null;
}> {
  const [duration, tags] = await Promise.all([
    probeAudioDurationSec(file),
    extractEmbeddedAudioTags(file),
  ]);
  const baseDefaults = inferBatchTrackDefaults(tags.title || file.name, tags.artist || '');
  let imageUrl = tags.imageUrl || null;
  if (!imageUrl) {
    imageUrl = await fetchCachedArtwork(baseDefaults.title, baseDefaults.artist).catch(() => null);
  }
  return {
    title: baseDefaults.title,
    artist: baseDefaults.artist,
    mood: baseDefaults.mood,
    duration,
    imageUrl,
  };
}

export function uploadToCloudinaryWithProgress(
  fileOrDataUri: File | string,
  resourceType: 'video' | 'image',
  onProgress?: (pct: number) => void
): Promise<string> {
  const cloudName = process.env.NEXT_PUBLIC_CLOUDINARY_CLOUD_NAME || 'dlmpk5juu';
  const uploadPreset = process.env.NEXT_PUBLIC_CLOUDINARY_UPLOAD_PRESET || 'rhythmx_unsigned';

  const formData = new FormData();
  formData.append('file', fileOrDataUri);
  formData.append('upload_preset', uploadPreset);

  return new Promise<string>((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', `https://api.cloudinary.com/v1_1/${cloudName}/${resourceType}/upload`);

    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && onProgress) {
        onProgress(Math.round((event.loaded / event.total) * 100));
      }
    };

    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        try {
          const parsed = JSON.parse(xhr.responseText);
          if (parsed?.secure_url) {
            resolve(parsed.secure_url);
            return;
          }
        } catch {}
        reject(new Error('Invalid response from Cloudinary.'));
      } else {
        let msg = `Cloudinary ${resourceType} upload failed.`;
        try {
          const err = JSON.parse(xhr.responseText);
          if (err?.error?.message) msg = err.error.message;
        } catch {}
        reject(new Error(msg));
      }
    };

    xhr.onerror = () => reject(new Error('Network error while uploading to media storage.'));
    xhr.send(formData);
  });
}

function dataUriToBlobAndName(dataUri: string): { blob: Blob; fileName: string; contentType: string } {
  const match = dataUri.match(/^data:([^;]+);base64,(.+)$/);
  const contentType = match?.[1] || 'image/jpeg';
  const b64 = match?.[2] || '';
  const binStr = atob(b64);
  const bytes = new Uint8Array(binStr.length);
  for (let i = 0; i < binStr.length; i++) {
    bytes[i] = binStr.charCodeAt(i);
  }
  const ext = contentType.split('/')[1]?.replace(/[^a-z0-9]/gi, '') || 'jpg';
  return {
    blob: new Blob([bytes], { type: contentType }),
    fileName: `cover.${ext}`,
    contentType,
  };
}

function uploadViaPresignedPut(
  uploadUrl: string,
  payload: Blob,
  contentType: string,
  onProgress?: (pct: number) => void
): Promise<void> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('PUT', uploadUrl);
    xhr.setRequestHeader('Content-Type', contentType);
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && onProgress) {
        onProgress(Math.round((event.loaded / event.total) * 100));
      }
    };
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        resolve();
      } else {
        reject(new Error(`Object storage upload failed (${xhr.status}).`));
      }
    };
    xhr.onerror = () => reject(new Error('Network error while uploading to Cloudflare R2.'));
    xhr.send(payload);
  });
}

/**
 * Uploads audio or cover art through Cloudflare R2 presigned PUT when configured,
 * falling back transparently to Cloudinary unsigned upload otherwise.
 */
export async function uploadMediaAsset(params: {
  fileOrDataUri: File | string;
  resourceType: 'video' | 'image';
  getAuthHeaders?: () => Promise<Record<string, string>>;
  useCredentials?: boolean;
  onProgress?: (pct: number) => void;
}): Promise<string> {
  const { fileOrDataUri, resourceType, getAuthHeaders, useCredentials = false, onProgress } = params;

  const isDataUri = typeof fileOrDataUri === 'string';
  const prepared = isDataUri
    ? dataUriToBlobAndName(fileOrDataUri)
    : {
        blob: fileOrDataUri,
        fileName: fileOrDataUri.name || (resourceType === 'image' ? 'cover.jpg' : 'track.mp3'),
        contentType:
          fileOrDataUri.type || (resourceType === 'image' ? 'image/jpeg' : 'audio/mpeg'),
      };

  try {
    const authHeaders = getAuthHeaders ? await getAuthHeaders() : {};
    const presignRes = await fetch(`${API_BASE}/api/upload/presign`, {
      method: 'POST',
      credentials: useCredentials ? 'include' : undefined,
      headers: {
        'Content-Type': 'application/json',
        ...authHeaders,
      },
      body: JSON.stringify({
        fileName: prepared.fileName,
        contentType: prepared.contentType,
        fileSize: prepared.blob.size,
        resourceType: resourceType === 'image' ? 'image' : 'audio',
      }),
    });

    if (presignRes.ok) {
      const presign = await presignRes.json();
      if (presign?.provider === 'r2' && presign?.uploadUrl && presign?.publicUrl) {
        await uploadViaPresignedPut(
          presign.uploadUrl,
          prepared.blob,
          presign.contentType || prepared.contentType,
          onProgress
        );
        return String(presign.publicUrl);
      }
    }
  } catch {
    // Fall back safely to Cloudinary if presign lookup isn't active.
  }

  return uploadToCloudinaryWithProgress(fileOrDataUri, resourceType, onProgress);
}

export async function runConcurrentQueue<T, R>(
  items: T[],
  concurrency: number,
  worker: (item: T, index: number) => Promise<R>
): Promise<R[]> {
  const results = new Array<R>(items.length);
  let nextIdx = 0;

  async function runWorker() {
    while (true) {
      const current = nextIdx++;
      if (current >= items.length) break;
      results[current] = await worker(items[current], current);
    }
  }

  const count = Math.max(1, Math.min(concurrency, items.length));
  await Promise.all(Array.from({ length: count }, () => runWorker()));
  return results;
}
