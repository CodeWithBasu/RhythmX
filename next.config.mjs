import path from 'path';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const isMobileExport = process.env.CAPACITOR_EXPORT === 'true';

/** @type {import('next').NextConfig} */
const nextConfig = {
  output: isMobileExport ? 'export' : 'standalone',
  outputFileTracingRoot: __dirname,
  images: {
    unoptimized: true,
  },
  ...(isMobileExport
    ? {}
    : {
        turbopack: {
          root: __dirname,
        },
        async headers() {
          return [
            {
              source: '/(.*)',
              headers: [
                { key: 'X-Content-Type-Options', value: 'nosniff' },
                { key: 'Referrer-Policy', value: 'strict-origin-when-cross-origin' },
                { key: 'X-Frame-Options', value: 'SAMEORIGIN' },
                { key: 'Strict-Transport-Security', value: 'max-age=63072000; includeSubDomains; preload' },
                { key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=()' },
              ],
            },
          ];
        },
      }),
};

export default nextConfig;
