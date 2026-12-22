import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';

const partsDir = path.join(process.cwd(), 'android-native', 'dist', 'apk-parts');
const manifestPath = path.join(partsDir, 'manifest.json');
const outPath = path.join(process.cwd(), 'public', 'downloads', 'RhythmX.apk');

if (!fs.existsSync(manifestPath)) {
  console.log('[assemble-apk] No apk-parts/manifest.json found; skipping.');
  process.exit(0);
}

const rawManifest = fs.readFileSync(manifestPath, 'utf8').replace(/^\uFEFF/, '');
const manifest = JSON.parse(rawManifest);

if (!Array.isArray(manifest.parts) || manifest.parts.length === 0) {
  throw new Error('[assemble-apk] Invalid manifest: missing parts array.');
}

fs.mkdirSync(path.dirname(outPath), { recursive: true });
const tmpPath = `${outPath}.tmp`;
const hash = crypto.createHash('sha256');
const fd = fs.openSync(tmpPath, 'w');
let totalBytes = 0;

try {
  for (const part of manifest.parts) {
    const partPath = path.join(partsDir, part.name);
    if (!fs.existsSync(partPath)) {
      throw new Error(`[assemble-apk] Missing chunk: ${part.name}`);
    }
    const buf = fs.readFileSync(partPath);
    if (buf.length !== part.bytes) {
      throw new Error(`[assemble-apk] Chunk ${part.name} size mismatch: ${buf.length} != ${part.bytes}`);
    }
    fs.writeSync(fd, buf);
    hash.update(buf);
    totalBytes += buf.length;
  }
} catch (err) {
  fs.closeSync(fd);
  if (fs.existsSync(tmpPath)) fs.unlinkSync(tmpPath);
  throw err;
}
fs.closeSync(fd);

const actualSha = hash.digest('hex').toLowerCase();
const expectedSha = String(manifest.sha256 || '').toLowerCase();
if (totalBytes !== manifest.bytes || actualSha !== expectedSha) {
  if (fs.existsSync(tmpPath)) fs.unlinkSync(tmpPath);
  throw new Error(
    `[assemble-apk] Verification failed: bytes=${totalBytes}/${manifest.bytes}, sha256=${actualSha}/${expectedSha}`
  );
}

fs.renameSync(tmpPath, outPath);
console.log(
  `[assemble-apk] Assembled RhythmX v${manifest.versionName} (${totalBytes} bytes, sha256=${actualSha.slice(0, 12)}...)`
);
