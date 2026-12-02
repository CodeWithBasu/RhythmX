import { createRemoteJWKSet, jwtVerify, type JWTPayload } from 'jose';

const projectId = process.env.NEXT_PUBLIC_FIREBASE_PROJECT_ID || 'rhythmx-39fcd';
const JWKS_URL = 'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com';

const JWKS = createRemoteJWKSet(new URL(JWKS_URL));

export interface VerifiedFirebaseToken extends JWTPayload {
  uid: string;
  email?: string;
}

export async function verifyFirebaseToken(token: string): Promise<VerifiedFirebaseToken> {
  try {
    const cleanToken = token.trim();
    if (!cleanToken) {
      throw new Error('Missing token');
    }
    const { payload } = await jwtVerify(cleanToken, JWKS, {
      issuer: `https://securetoken.google.com/${projectId}`,
      audience: projectId,
      clockTolerance: 120,
    });
    const uid = String(payload.sub || payload.user_id || '').trim();
    if (!uid) {
      throw new Error('Token missing subject uid');
    }
    return {
      ...payload,
      uid,
      email: typeof payload.email === 'string' ? payload.email : undefined,
    };
  } catch (error: any) {
    console.error('JWT verification failed:', error?.code || error?.message);
    throw new Error('Invalid or expired authentication token');
  }
}
