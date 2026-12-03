const { execSync } = require('child_process');
const fs = require('fs');
const path = require('path');

const rootDir = __dirname;
const stageDir = path.join(rootDir, '_mobile_build_stage');
const outDir = path.join(rootDir, 'out');

const ROOT_FILES = [
  'package.json',
  'tsconfig.json',
  'tailwind.config.ts',
  'postcss.config.mjs',
  'next.config.mjs',
  'next-env.d.ts',
  'capacitor.config.ts',
  '.env',
];

const COPY_DIRS = ['app', 'components', 'contexts', 'hooks', 'lib', 'public'];
const EXCLUDED_REL_PATHS = new Set([
  path.normalize('app/api'),
  path.normalize('app/admin'),
  path.normalize('public/songs'),
  path.normalize('public/google915002e3e9783099.html'),
]);

function copyFilteredDir(srcBase, destBase, relBase = '') {
  fs.mkdirSync(destBase, { recursive: true });
  for (const entry of fs.readdirSync(srcBase, { withFileTypes: true })) {
    const relPath = path.normalize(path.join(relBase, entry.name));
    if (EXCLUDED_REL_PATHS.has(relPath)) continue;

    const srcPath = path.join(srcBase, entry.name);
    const destPath = path.join(destBase, entry.name);
    if (entry.isDirectory()) {
      copyFilteredDir(srcPath, destPath, relPath);
    } else if (entry.isFile()) {
      fs.copyFileSync(srcPath, destPath);
    }
  }
}

console.log('🚀 Starting Play-Store Safe Mobile Export...');

try {
  fs.rmSync(stageDir, { recursive: true, force: true });
  fs.mkdirSync(stageDir, { recursive: true });

  for (const file of ROOT_FILES) {
    const src = path.join(rootDir, file);
    if (fs.existsSync(src)) {
      fs.copyFileSync(src, path.join(stageDir, file));
    }
  }

  for (const dir of COPY_DIRS) {
    const src = path.join(rootDir, dir);
    if (fs.existsSync(src)) {
      copyFilteredDir(src, path.join(stageDir, dir), dir);
    }
  }

  console.log('🏗️ Building static mobile bundle (excluding server API routes, admin & local sample MP3s)...');
  execSync('npx next build --webpack', {
    cwd: stageDir,
    stdio: 'inherit',
    env: {
      ...process.env,
      CAPACITOR_EXPORT: 'true',
      NEXT_PUBLIC_BASE_URL: process.env.NEXT_PUBLIC_BASE_URL || 'https://rhythm-x.vercel.app',
    },
  });

  const stageOut = path.join(stageDir, 'out');
  if (!fs.existsSync(stageOut)) {
    throw new Error('Static mobile export output folder was not produced.');
  }

  fs.rmSync(outDir, { recursive: true, force: true });
  fs.cpSync(stageOut, outDir, { recursive: true });

  console.log('📲 Syncing clean bundle with Capacitor...');
  execSync('npx cap sync', { cwd: rootDir, stdio: 'inherit' });

  console.log('✅ Mobile build complete! "out" and Android/iOS assets synced cleanly.');
} catch (error) {
  console.error('❌ Export failed:', error.message);
  process.exitCode = 1;
} finally {
  fs.rmSync(stageDir, { recursive: true, force: true });
}
