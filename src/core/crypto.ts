import { EncryptedPayload, JournalEntry } from '../types/atlas';

const KEY_STORAGE = 'atlas_core_keystore_jwk_v2';

function bufToB64(buf: ArrayBuffer | Uint8Array): string {
  const bytes = buf instanceof Uint8Array ? buf : new Uint8Array(buf);
  let binary = '';
  for (let i = 0; i < bytes.byteLength; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary);
}

function b64ToBuf(b64: string): Uint8Array {
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

export async function sha256Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const hash = await crypto.subtle.digest('SHA-256', data);
  return Array.from(new Uint8Array(hash))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

const DEVICE_HMAC_KEY_STORAGE = 'atlas_device_random_hmac_key_v1';

function getOrCreateDeviceHmacSecret(): string {
  let secret = localStorage.getItem(DEVICE_HMAC_KEY_STORAGE);
  if (!secret) {
    const bytes = crypto.getRandomValues(new Uint8Array(32));
    secret = bufToB64(bytes);
    localStorage.setItem(DEVICE_HMAC_KEY_STORAGE, secret);
  }
  return secret;
}

export async function hmacSha256Hex(message: string, secret?: string): Promise<string> {
  const effectiveSecret = secret?.trim() || getOrCreateDeviceHmacSecret();
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    'raw',
    enc.encode(effectiveSecret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign'],
  );
  const sig = await crypto.subtle.sign('HMAC', key, enc.encode(message));
  return Array.from(new Uint8Array(sig))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

async function getOrCreateJournalKey(): Promise<CryptoKey> {
  const existing = localStorage.getItem(KEY_STORAGE);
  if (existing) {
    try {
      const jwk = JSON.parse(existing) as JsonWebKey;
      return await crypto.subtle.importKey('jwk', jwk, { name: 'AES-GCM', length: 256 }, true, [
        'encrypt',
        'decrypt',
      ]);
    } catch {
      // Preserve corrupted key reference without silently overwriting history
      localStorage.setItem(`${KEY_STORAGE}_corrupted_bak`, existing);
    }
  }
  const key = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, true, [
    'encrypt',
    'decrypt',
  ]);
  const jwk = await crypto.subtle.exportKey('jwk', key);
  localStorage.setItem(KEY_STORAGE, JSON.stringify(jwk));
  return key;
}

export async function encryptJournalEntry(
  payload: unknown,
  id: string,
  timestamp: string,
): Promise<EncryptedPayload> {
  const key = await getOrCreateJournalKey();
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const aad = `${id}|${timestamp}`;
  const encoded = new TextEncoder().encode(JSON.stringify(payload));
  const additionalData = new TextEncoder().encode(aad);
  const ct = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData },
    key,
    encoded,
  );
  return {
    ivB64: bufToB64(iv),
    ciphertextB64: bufToB64(ct),
    aad,
  };
}

export async function decryptJournalEntry(env: EncryptedPayload): Promise<unknown> {
  const key = await getOrCreateJournalKey();
  const iv = b64ToBuf(env.ivB64);
  const ct = b64ToBuf(env.ciphertextB64);
  const additionalData = new TextEncoder().encode(env.aad);
  const plain = await crypto.subtle.decrypt(
    { name: 'AES-GCM', iv: iv as BufferSource, additionalData },
    key,
    ct as BufferSource,
  );
  return JSON.parse(new TextDecoder().decode(plain));
}

export const GENESIS_HASH = 'GENESIS_ATLAS_CORE_V2_9';

export async function verifyJournalChain(
  entries: JournalEntry[],
): Promise<{ valid: boolean; checked: number; brokenAtId: string | null }> {
  // Entries are stored newest-first in state; verify oldest -> newest
  const ordered = [...entries].sort((a, b) => a.seq - b.seq);
  if (ordered.length === 0) return { valid: true, checked: 0, brokenAtId: null };
  const firstPrev = ordered[0].prevHash;
  let expectedPrev =
    firstPrev === 'GENESIS_ATLAS_CORE_V2_2' || firstPrev === 'GENESIS_ATLAS_CORE_V2_8'
      ? firstPrev
      : GENESIS_HASH;
  for (const entry of ordered) {
    if (entry.prevHash !== expectedPrev) {
      return { valid: false, checked: ordered.length, brokenAtId: entry.id };
    }
    const recomputed = await sha256Hex(
      `${entry.prevHash}|${entry.id}|${entry.timestamp}|${entry.command}|${entry.status}|${entry.encrypted.ciphertextB64}`,
    );
    if (recomputed !== entry.hash) {
      return { valid: false, checked: ordered.length, brokenAtId: entry.id };
    }
    expectedPrev = entry.hash;
  }
  return { valid: true, checked: ordered.length, brokenAtId: null };
}

const DEVICE_BACKUP_KEY_STORAGE = 'atlas_device_random_backup_key_v1';

function getOrCreateDeviceBackupSecret(): string {
  let secret = localStorage.getItem(DEVICE_BACKUP_KEY_STORAGE);
  if (!secret) {
    const bytes = crypto.getRandomValues(new Uint8Array(32));
    secret = bufToB64(bytes);
    localStorage.setItem(DEVICE_BACKUP_KEY_STORAGE, secret);
  }
  return secret;
}

export async function encryptBackupBundle(
  data: unknown,
  password: string,
): Promise<{ format: string; version: string; createdAt: string; sha256: string; encrypted: boolean; saltB64: string; ivB64: string; ciphertextB64: string }> {
  const createdAt = new Date().toISOString();
  const json = JSON.stringify(data);
  const sha256 = await sha256Hex(json);

  const effectiveSecret = password.trim() || getOrCreateDeviceBackupSecret();
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const baseKey = await crypto.subtle.importKey(
    'raw',
    new TextEncoder().encode(effectiveSecret),
    'PBKDF2',
    false,
    ['deriveKey'],
  );
  const aesKey = await crypto.subtle.deriveKey(
    { name: 'PBKDF2', salt, iterations: 120000, hash: 'SHA-256' },
    baseKey,
    { name: 'AES-GCM', length: 256 },
    false,
    ['encrypt'],
  );
  const ct = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv },
    aesKey,
    new TextEncoder().encode(json),
  );

  return {
    format: 'atlas-core-backup',
    version: '4.2.5',
    createdAt,
    sha256,
    encrypted: true,
    saltB64: bufToB64(salt),
    ivB64: bufToB64(iv),
    ciphertextB64: bufToB64(ct),
  };
}

export async function decryptBackupBundle(
  bundle: {
    format?: string;
    version?: string;
    sha256?: string;
    saltB64?: string;
    ivB64?: string;
    ciphertextB64?: string;
  },
  password: string,
): Promise<{ data: unknown; integrityOk: boolean }> {
  if (!bundle.saltB64 || !bundle.ivB64 || !bundle.ciphertextB64) {
    throw new Error('Formato de respaldo incompleto o inválido.');
  }
  const effectiveSecret = password.trim() || localStorage.getItem(DEVICE_BACKUP_KEY_STORAGE);
  if (!effectiveSecret) {
    throw new Error('Contraseña requerida: este respaldo no se puede descifrar sin su clave.');
  }
  const baseKey = await crypto.subtle.importKey(
    'raw',
    new TextEncoder().encode(effectiveSecret),
    'PBKDF2',
    false,
    ['deriveKey'],
  );
  const aesKey = await crypto.subtle.deriveKey(
    {
      name: 'PBKDF2',
      salt: b64ToBuf(bundle.saltB64) as BufferSource,
      iterations: 120000,
      hash: 'SHA-256',
    },
    baseKey,
    { name: 'AES-GCM', length: 256 },
    false,
    ['decrypt'],
  );
  const plain = await crypto.subtle.decrypt(
    { name: 'AES-GCM', iv: b64ToBuf(bundle.ivB64) as BufferSource },
    aesKey,
    b64ToBuf(bundle.ciphertextB64) as BufferSource,
  );
  const text = new TextDecoder().decode(plain);
  const computed = await sha256Hex(text);
  const integrityOk = !bundle.sha256 || computed === bundle.sha256;
  return { data: JSON.parse(text), integrityOk };
}

export function redactDiagnosticText(raw: string, privateDnsHost: string): string {
  let out = raw;
  if (privateDnsHost && privateDnsHost.trim()) {
    out = out.split(privateDnsHost.trim()).join('[DNS_PRIVADO_REDACTADO]');
  }
  out = out.replace(/AIza[0-9A-Za-z\-_]{12,}/g, '[API_KEY_REDACTADA]');
  out = out.replace(/sk-[0-9A-Za-z\-_]{12,}/g, '[API_KEY_REDACTADA]');
  out = out.replace(/gsk_[0-9A-Za-z\-_]{12,}/g, '[API_KEY_REDACTADA]');
  out = out.replace(/[\w.-]+@[\w.-]+\.\w+/g, '[CORREO_REDACTADO]');
  return out;
}
