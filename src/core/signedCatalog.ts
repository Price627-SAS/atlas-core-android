/**
 * Atlas Core — Módulo I: Verificación criptográfica real de módulos en línea firmados.
 * Usa WebCrypto (ECDSA P-256 + SHA-256) contra una clave pública fijada en la app.
 * Nunca contiene claves privadas y jamás marca un módulo como «verificado» sin comprobar firma y hash.
 */

export type SignedModuleStateKind =
  | 'AVAILABLE'
  | 'VERIFIED'
  | 'INSTALLED'
  | 'UPDATE_AVAILABLE'
  | 'REJECTED_SIGNATURE'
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
  OFFLINE: { beginner: 'Sin conexión', advanced: 'Sin conexión al catálogo' },
};

export interface SignedModuleEntry {
  id: string;
  version: string;
  sha256: string;
  commands?: string[];
  snapshotKeys?: string[];
}

export interface SignedCatalogManifest {
  schemaVersion: number;
  catalogVersion: string;
  publisher: string;
  modules: SignedModuleEntry[];
  signature?: {
    algorithm: 'ECDSA-P256-SHA256';
    keyId: string;
    signatureIeeeB64: string;
    signatureDerB64: string;
    manifestSha256: string;
  };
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

export const PINNED_CATALOG_PUBLIC_KEY_JWK: JsonWebKey = {
  kty: 'EC',
  x: 'hjzporcTiZfyfqoNA6iZ0P9ZXJ3Hdz79_uA8zLJL-BA',
  y: 'qUwuaPWAjCCcRAPMXoMSB1vr33oY-4IRE2dHjiZoHOc',
  crv: 'P-256',
};

export const PINNED_MANIFEST_SIGNATURE_IEEE_B64 =
  'iChrxgFhl0P9v4VuwhKZAD8gUwE/DSYVB5Tnez212a/DzR1qZgaiLtRf88sqUS3whhuf3eMieHNAq4ZrgbJAjg==';

export const PINNED_MANIFEST_SIGNATURE_DER_B64 =
  'MEYCIQDAlnbgATMaO2G6h9Nvkklv6p614J42txNzC+zXvkxHRAIhANh36twfjjvY5sG7zKlMLw0cTrHQTrpvGy7o+dejKC4T';

export const PINNED_MANIFEST_SHA256 =
  '46b358c077dbe9c131304f17b11322bad62755cd066c38fde40a155218e4ee9a';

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

export function buildCanonicalManifestString(manifest: Pick<SignedCatalogManifest, 'schemaVersion' | 'catalogVersion' | 'publisher' | 'modules'>): string {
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

/**
 * Verificación real WebCrypto de la firma ECDSA P-256 del manifiesto contra la clave pública fijada.
 */
export async function verifySignedManifest(
  manifest: SignedCatalogManifest,
  publicKeyJwk: JsonWebKey = PINNED_CATALOG_PUBLIC_KEY_JWK,
): Promise<ManifestVerificationResult> {
  const sigB64 = manifest.signature?.signatureIeeeB64?.trim();
  if (!sigB64) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: '',
      reasonBeginner: 'Este complemento no tiene comprobante de seguridad, así que no se instalará.',
      reasonAdvanced: 'Rechazado: manifiesto sin firma ECDSA P-256.',
    };
  }

  try {
    const canonical = buildCanonicalManifestString(manifest);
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
        reasonAdvanced: `Firma ECDSA P-256 inválida (hash ${computedHash.slice(0, 12)}…).`,
      };
    }
    return {
      valid: true,
      status: 'VERIFIED',
      computedManifestSha256: computedHash,
      reasonBeginner: 'Complemento comprobado y seguro para instalar.',
      reasonAdvanced: `ECDSA P-256 válida · keyId=${manifest.signature?.keyId ?? PINNED_CATALOG_KEY_ID} · sha256=${computedHash.slice(0, 16)}…`,
    };
  } catch (err) {
    const detail = err instanceof Error ? err.message : 'Error WebCrypto';
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: '',
      reasonBeginner: 'No se pudo comprobar la seguridad del complemento; quedó bloqueado.',
      reasonAdvanced: `Fallo al verificar firma: ${detail}`,
    };
  }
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
