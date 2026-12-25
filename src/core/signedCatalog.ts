/**
 * Atlas Core — Módulo I: Verificación criptográfica real de módulos en línea firmados
 * y lista oficial de módulos revocados.
 * Usa WebCrypto (ECDSA P-256 + SHA-256) contra una clave pública fijada en la app.
 * Nunca contiene claves privadas y jamás marca un módulo como «verificado» sin comprobar firma y hash.
 */

export type SignedModuleStateKind =
  | 'AVAILABLE'
  | 'VERIFIED'
  | 'INSTALLED'
  | 'UPDATE_AVAILABLE'
  | 'REJECTED_SIGNATURE'
  | 'REVOKED_SECURITY'
  | 'OFFLINE';

export const SIGNED_MODULE_STATE_LABELS: Record<
  SignedModuleStateKind,
  { beginner: string; advanced: string }
> = {
  AVAILABLE: { beginner: 'Disponible', advanced: 'Disponible (pendiente de firma)' },
  VERIFIED: { beginner: 'Comprobado', advanced: 'Verificado (ECDSA P-256 + SHA-256)' },
  INSTALLED: { beginner: 'Instalado', advanced: 'Instalado y verificado' },
  UPDATE_AVAILABLE: { beginner: 'Actualización', advanced: 'Actualización disponible' },
  REJECTED_SIGNATURE: { beginner: 'Rechazado por seguridad', advanced: 'Rechazado por firma inválida' },
  REVOKED_SECURITY: { beginner: 'Revocado por seguridad', advanced: 'Revocado en lista oficial firmada' },
  OFFLINE: { beginner: 'Sin conexión', advanced: 'Sin conexión al catálogo' },
};

export interface SignedModuleEntry {
  id: string;
  version: string;
  sha256: string;
  commands?: string[];
  snapshotKeys?: string[];
}

export interface SignedRevocationList {
  schemaVersion: number;
  revocationVersion: string;
  updatedAt: string;
  publisher: string;
  revokedIds: string[];
  signatureIeeeB64?: string;
  signatureDerB64?: string;
  revocationSha256?: string;
}

export interface SignedCatalogManifest {
  schemaVersion: number;
  catalogVersion: string;
  updatedAt?: string;
  publisher: string;
  modules: SignedModuleEntry[];
  signature?: {
    algorithm: 'ECDSA-P256-SHA256';
    keyId: string;
    signatureIeeeB64: string;
    signatureDerB64: string;
    manifestSha256: string;
  };
  revocationList?: SignedRevocationList;
}

export interface ManifestVerificationResult {
  valid: boolean;
  status: SignedModuleStateKind;
  computedManifestSha256: string;
  reasonBeginner: string;
  reasonAdvanced: string;
}

/**
 * Clave pública fijada (ECDSA P-256). No existe clave privada en el cliente.
 */
export const PINNED_CATALOG_KEY_ID = 'atlas-catalog-p256-2026';
export const PINNED_MANIFEST_CATALOG_VERSION = '4.2.3';

export const PINNED_CATALOG_PUBLIC_KEY_JWK: JsonWebKey = {
  kty: 'EC',
  x: 'QX4PDaQoxw1tz7MROFxhUlcqsKaCYonb-gec3uuoFLM',
  y: 'x-dAJdzzliyl0sXMKDJXTpuE8ukHECXCXZ9XflX-MLE',
  crv: 'P-256',
};

export const PINNED_MANIFEST_SIGNATURE_IEEE_B64 =
  'wYeQz+6s2Dt0JJMBemIzu9fkyRIfawk0YNtflmRzWw1jzoQhT196SBu5t2xg9hVYRtVholIJc59BmC7D7rx4yA==';

export const PINNED_MANIFEST_SIGNATURE_DER_B64 =
  'MEQCIDdsDVauCPUHqKuRLrlypW1XNExzb7HEnYbErwpNe3QPAiByIWC80QC7ufTJ5zVLo42/9Q3KIjGe9JRfnhlzXgRu1A==';

export const PINNED_MANIFEST_SHA256 =
  '68106c8c0019226ba25dbe82d8a33d6ea2daa8b31954f1b41f98373e82fc3aca';

export const PINNED_REVOCATION_LIST: SignedRevocationList = {
  schemaVersion: 1,
  revocationVersion: '4.2.3',
  updatedAt: '2026-12-25T00:00:00Z',
  publisher: 'Price627-SAS',
  revokedIds: [],
  signatureIeeeB64:
    'SwbsmOhXlTcVapZoAedCV/fGPJ6roaFdgztTWwqXIiZ2AkslxJ9oEExj8Y3X+DQowbpjxXGZjzJSS4cL9dwVqQ==',
  signatureDerB64:
    'MEYCIQDbIxbhkgY2rt4iQv7pQjnbhy0nrZ2WCnUlPAJNokDxswIhANoSqv6XLVizzX/aJpfeTVgk7eZ21mDND7tdBf1WKlll',
};

export const OFFICIAL_SIGNED_CATALOG_URL =
  'https://raw.githubusercontent.com/Price627-SAS/atlas-core-android/main/docs/modules.json';

function escapeJsonString(value: string): string {
  return value.replace(/\\/g, '\\\\').replace(/"/g, '\\"');
}

export function buildCanonicalModuleString(entry: {
  id: string;
  version: string;
  commands: string[];
  snapshotKeys: string[];
}): string {
  const cmds = entry.commands.map((c) => `"${escapeJsonString(c)}"`).join(',');
  const keys = entry.snapshotKeys.map((k) => `"${escapeJsonString(k)}"`).join(',');
  return `{"commands":[${cmds}],"id":"${escapeJsonString(entry.id)}","snapshotKeys":[${keys}],"version":"${escapeJsonString(entry.version)}"}`;
}

export function buildCanonicalManifestString(
  manifest: Pick<SignedCatalogManifest, 'schemaVersion' | 'catalogVersion' | 'publisher' | 'modules'>,
): string {
  return JSON.stringify({
    schemaVersion: manifest.schemaVersion,
    catalogVersion: manifest.catalogVersion,
    publisher: manifest.publisher,
    modules: manifest.modules.map((m) => ({
      id: m.id,
      version: m.version,
      sha256: m.sha256,
    })),
  });
}

export function buildCanonicalRevocationString(
  revocation: Pick<SignedRevocationList, 'schemaVersion' | 'revocationVersion' | 'updatedAt' | 'publisher' | 'revokedIds'>,
): string {
  return JSON.stringify({
    schemaVersion: revocation.schemaVersion,
    revocationVersion: revocation.revocationVersion,
    updatedAt: revocation.updatedAt,
    publisher: revocation.publisher,
    revokedIds: revocation.revokedIds,
  });
}

function base64ToBytes(b64: string): Uint8Array {
  const clean = b64.trim();
  if (typeof atob === 'function') {
    const bin = atob(clean);
    const out = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
    return out;
  }
  return new Uint8Array(Buffer.from(clean, 'base64'));
}

function bytesToHex(bytes: ArrayBuffer): string {
  return Array.from(new Uint8Array(bytes))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

function toArrayBuffer(bytes: Uint8Array): ArrayBuffer {
  return bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength) as ArrayBuffer;
}

export async function sha256Hex(text: string): Promise<string> {
  const enc = new TextEncoder().encode(text);
  const digest = await globalThis.crypto.subtle.digest('SHA-256', enc);
  return bytesToHex(digest);
}

async function verifyEcdsaP256Canonical(
  canonical: string,
  signatureIeeeB64: string | undefined,
  publicKeyJwk: JsonWebKey,
  contextLabel: string,
): Promise<ManifestVerificationResult> {
  const sigB64 = signatureIeeeB64?.trim();
  if (!sigB64) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: '',
      reasonBeginner: 'Este complemento no tiene comprobante de seguridad, así que no se instalará.',
      reasonAdvanced: `Rechazado: ${contextLabel} sin firma ECDSA P-256.`,
    };
  }

  try {
    const computedHash = await sha256Hex(canonical);
    const sigBytes = base64ToBytes(sigB64);
    const key = await globalThis.crypto.subtle.importKey(
      'jwk',
      publicKeyJwk,
      { name: 'ECDSA', namedCurve: 'P-256' },
      false,
      ['verify'],
    );
    const dataBytes = new TextEncoder().encode(canonical);
    const ok = await globalThis.crypto.subtle.verify(
      { name: 'ECDSA', hash: { name: 'SHA-256' } },
      key,
      toArrayBuffer(sigBytes),
      toArrayBuffer(dataBytes),
    );
    if (!ok) {
      return {
        valid: false,
        status: 'REJECTED_SIGNATURE',
        computedManifestSha256: computedHash,
        reasonBeginner: 'La comprobación de seguridad falló. Este complemento fue bloqueado.',
        reasonAdvanced: `Firma ECDSA P-256 inválida en ${contextLabel} (hash ${computedHash.slice(0, 12)}…).`,
      };
    }
    return {
      valid: true,
      status: 'VERIFIED',
      computedManifestSha256: computedHash,
      reasonBeginner: 'Complemento comprobado y seguro para instalar.',
      reasonAdvanced: `ECDSA P-256 válida · ${contextLabel} · sha256=${computedHash.slice(0, 16)}…`,
    };
  } catch (err) {
    const detail = err instanceof Error ? err.message : 'Error WebCrypto';
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: '',
      reasonBeginner: 'No se pudo comprobar la seguridad del complemento; quedó bloqueado.',
      reasonAdvanced: `Fallo al verificar firma (${contextLabel}): ${detail}`,
    };
  }
}

export async function verifySignedManifest(
  manifest: SignedCatalogManifest,
  publicKeyJwk: JsonWebKey = PINNED_CATALOG_PUBLIC_KEY_JWK,
): Promise<ManifestVerificationResult> {
  return verifyEcdsaP256Canonical(
    buildCanonicalManifestString(manifest),
    manifest.signature?.signatureIeeeB64,
    publicKeyJwk,
    manifest.signature?.keyId ?? PINNED_CATALOG_KEY_ID,
  );
}

export async function verifySignedRevocationList(
  revocation: SignedRevocationList,
  publicKeyJwk: JsonWebKey = PINNED_CATALOG_PUBLIC_KEY_JWK,
): Promise<ManifestVerificationResult> {
  return verifyEcdsaP256Canonical(
    buildCanonicalRevocationString(revocation),
    revocation.signatureIeeeB64,
    publicKeyJwk,
    'lista-revocados',
  );
}

export async function verifyModuleCanonicalHash(entry: {
  id: string;
  version: string;
  commands: string[];
  snapshotKeys: string[];
  sha256: string;
}): Promise<{ valid: boolean; computed: string }> {
  const computed = await sha256Hex(buildCanonicalModuleString(entry));
  return { valid: computed.toLowerCase() === entry.sha256.trim().toLowerCase(), computed };
}

export async function fetchOnlineCatalogHonest(
  url: string = OFFICIAL_SIGNED_CATALOG_URL,
  timeoutMs: number = 4500,
): Promise<{ ok: boolean; status: SignedModuleStateKind; manifest: SignedCatalogManifest | null; message: string }> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, { signal: controller.signal, cache: 'no-store' });
    if (!res.ok) {
      return {
        ok: false,
        status: 'OFFLINE',
        manifest: null,
        message: `El servidor respondió HTTP ${res.status}. Usando catálogo local comprobable.`,
      };
    }
    const manifest = (await res.json()) as SignedCatalogManifest;
    const verification = await verifySignedManifest(manifest);
    return {
      ok: verification.valid,
      status: verification.status,
      manifest,
      message: verification.reasonAdvanced,
    };
  } catch {
    return {
      ok: false,
      status: 'OFFLINE',
      manifest: null,
      message: 'Sin conexión al catálogo en línea. Nada se marcó como verificado sin comprobarse.',
    };
  } finally {
    clearTimeout(timer);
  }
}
