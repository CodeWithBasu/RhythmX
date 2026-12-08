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
