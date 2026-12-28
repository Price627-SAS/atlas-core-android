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

const SHA256_HEX_REGEX = /^[0-9a-fA-F]{64}$/;
const VERSION_REGEX = /^\d+(?:\.\d+)*$/;
const WINDOWS_DRIVE_REGEX = /^[a-zA-Z]:/;

export function isValidSha256Hex(value: string): boolean {
  return SHA256_HEX_REGEX.test(value.trim());
}

/**
 * Constant-time string comparison (bitwise XOR accumulator, no early exit on char mismatch).
 */
export function constantTimeEquals(a: string, b: string): boolean {
  const lenA = a.length;
  const lenB = b.length;
  const maxLen = Math.max(lenA, lenB);
  let diff = lenA ^ lenB;
  for (let i = 0; i < maxLen; i++) {
    const codeA = i < lenA ? a.charCodeAt(i) : 0;
    const codeB = i < lenB ? b.charCodeAt(i) : 0;
    diff |= codeA ^ codeB;
  }
  return diff === 0;
}

export function constantTimeEqualsHex(a: string, b: string): boolean {
  const normA = a.trim().toLowerCase();
  const normB = b.trim().toLowerCase();
  if (!SHA256_HEX_REGEX.test(normA) || !SHA256_HEX_REGEX.test(normB)) return false;
  return constantTimeEquals(normA, normB);
}

/**
 * Strictly numeric dotted version comparison. Returns <0, 0, >0, or null if malformed.
 */
export function compareVersions(a: string, b: string): number | null {
  const cleanA = a.trim();
  const cleanB = b.trim();
  if (!VERSION_REGEX.test(cleanA) || !VERSION_REGEX.test(cleanB)) return null;
  const partsA = cleanA.split('.').map((p) => Number(p));
  const partsB = cleanB.split('.').map((p) => Number(p));
  if (partsA.some((n) => !Number.isSafeInteger(n)) || partsB.some((n) => !Number.isSafeInteger(n))) return null;
  const maxLen = Math.max(partsA.length, partsB.length);
  for (let i = 0; i < maxLen; i++) {
    const va = partsA[i] ?? 0;
    const vb = partsB[i] ?? 0;
    if (va !== vb) return va < vb ? -1 : 1;
  }
  return 0;
}

export function isModuleRevoked(
  moduleId: string,
  moduleVersion: string,
  revokedIds: Iterable<string>,
  revokedVersions: Iterable<string> = [],
): boolean {
  const id = moduleId.trim();
  const ver = moduleVersion.trim();
  if (!id) return true;
  const idSet = new Set(revokedIds);
  const verSet = new Set(revokedVersions);
  const atKey = `${id}@${ver}`;
  const colonKey = `${id}:${ver}`;
  return (
    idSet.has(id) ||
    idSet.has(atKey) ||
    idSet.has(colonKey) ||
    verSet.has(id) ||
    verSet.has(atKey) ||
    verSet.has(colonKey)
  );
}

export interface ParsedStrictManifest {
  schemaVersion: number;
  catalogVersion: string;
  publisher: string;
  entriesById: Map<string, { id: string; version: string; sha256: string }>;
}

export function parseManifestStrict(canonicalManifest: string): { ok: true; value: ParsedStrictManifest } | { ok: false; reason: string } {
  if (!canonicalManifest || !canonicalManifest.trim()) {
    return { ok: false, reason: 'El manifiesto está vacío.' };
  }
  let parsed: unknown;
  try {
    parsed = JSON.parse(canonicalManifest);
  } catch {
    return { ok: false, reason: 'El manifiesto no es un JSON válido.' };
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    return { ok: false, reason: 'El manifiesto no es un objeto JSON válido.' };
  }
  const obj = parsed as Record<string, unknown>;
  const allowedTopKeys = new Set(['schemaVersion', 'catalogVersion', 'publisher', 'modules']);
  for (const k of Object.keys(obj)) {
    if (!allowedTopKeys.has(k)) {
      return { ok: false, reason: `Campo inesperado en el manifiesto: ${k}` };
    }
  }
  const schemaVersion = obj.schemaVersion;
  if (typeof schemaVersion !== 'number' || !Number.isInteger(schemaVersion) || schemaVersion <= 0) {
    return { ok: false, reason: 'Falta schemaVersion válido en el manifiesto.' };
  }
  const catalogVersion = typeof obj.catalogVersion === 'string' ? obj.catalogVersion.trim() : '';
  if (!VERSION_REGEX.test(catalogVersion)) {
    return { ok: false, reason: 'Falta catalogVersion válido en el manifiesto.' };
  }
  const publisher = typeof obj.publisher === 'string' ? obj.publisher.trim() : '';
  if (!publisher) {
    return { ok: false, reason: 'Falta publisher en el manifiesto.' };
  }
  if (!Array.isArray(obj.modules) || obj.modules.length === 0) {
    return { ok: false, reason: 'La lista de módulos del manifiesto está vacía o ausente.' };
  }
  const entriesById = new Map<string, { id: string; version: string; sha256: string }>();
  const allowedEntryKeys = new Set(['id', 'version', 'sha256']);
  for (const item of obj.modules) {
    if (!item || typeof item !== 'object' || Array.isArray(item)) {
      return { ok: false, reason: 'Entrada de módulo mal formada en el manifiesto.' };
    }
    const e = item as Record<string, unknown>;
    for (const k of Object.keys(e)) {
      if (!allowedEntryKeys.has(k)) {
        return { ok: false, reason: `Campo inesperado en entrada del manifiesto: ${k}` };
      }
    }
    const id = typeof e.id === 'string' ? e.id.trim() : '';
    const version = typeof e.version === 'string' ? e.version.trim() : '';
    const sha256 = typeof e.sha256 === 'string' ? e.sha256.trim() : '';
    if (!id) return { ok: false, reason: 'Módulo sin id en el manifiesto.' };
    if (!VERSION_REGEX.test(version)) return { ok: false, reason: `Módulo '${id}' con versión inválida.` };
    if (!isValidSha256Hex(sha256)) return { ok: false, reason: `Módulo '${id}' con SHA-256 inválido o ausente.` };
    if (entriesById.has(id)) return { ok: false, reason: `ID de módulo duplicado en el manifiesto: ${id}` };
    entriesById.set(id, { id, version, sha256: sha256.toLowerCase() });
  }
  return { ok: true, value: { schemaVersion, catalogVersion, publisher, entriesById } };
}

/**
 * Anti path traversal guard for module extraction/storage paths.
 */
export function resolveSafeModulePath(
  baseDir: string,
  relativePath: string,
): { ok: true; path: string } | { ok: false; reason: string } {
  const base = baseDir.replace(/\/+$/, '');
  if (!base || !relativePath || !relativePath.trim()) {
    return { ok: false, reason: 'Ruta vacía.' };
  }
  if (relativePath.includes('\0')) {
    return { ok: false, reason: 'Ruta con byte nulo rechazada.' };
  }
  if (relativePath.includes('\\')) {
    return { ok: false, reason: 'Separador inválido en la ruta.' };
  }
  if (relativePath.startsWith('/')) {
    return { ok: false, reason: 'No se permiten rutas absolutas.' };
  }
  if (WINDOWS_DRIVE_REGEX.test(relativePath)) {
    return { ok: false, reason: 'Prefijo de unidad no permitido.' };
  }
  const lower = relativePath.toLowerCase();
  if (lower.includes('%2e') || lower.includes('%2f') || lower.includes('%5c')) {
    return { ok: false, reason: 'Secuencia codificada no permitida en la ruta.' };
  }
  const segments = relativePath.split('/');
  if (segments.some((s) => !s || s === '.' || s === '..')) {
    return { ok: false, reason: 'Segmento de ruta no permitido.' };
  }
  return { ok: true, path: `${base}/${segments.join('/')}` };
}

export async function verifyModuleCanonicalHash(entry: {
  id: string;
  version: string;
  commands: string[];
  snapshotKeys: string[];
  sha256: string;
}): Promise<{ valid: boolean; computed: string }> {
  const computed = await sha256Hex(buildCanonicalModuleString(entry));
  if (!isValidSha256Hex(entry.sha256)) {
    return { valid: false, computed };
  }
  return { valid: constantTimeEqualsHex(computed, entry.sha256), computed };
}

export async function verifyModuleBeforeInstall(params: {
  module: { id: string; version: string; commands: string[]; snapshotKeys: string[]; sha256: string };
  canonicalManifest: string;
  signatureIeeeB64: string | undefined;
  publicKeyJwk?: JsonWebKey;
  revokedIds?: Iterable<string>;
  revokedVersions?: Iterable<string>;
  installedVersion?: string;
  minimumCatalogVersion?: string;
  expectedPublisher?: string;
}): Promise<ManifestVerificationResult> {
  const {
    module,
    canonicalManifest,
    signatureIeeeB64,
    publicKeyJwk = PINNED_CATALOG_PUBLIC_KEY_JWK,
    revokedIds = [],
    revokedVersions = [],
    installedVersion,
    minimumCatalogVersion,
    expectedPublisher,
  } = params;

  const computedModuleHash =
    module.id.trim() && module.version.trim()
      ? await sha256Hex(buildCanonicalModuleString(module))
      : '';

  if (!module.id.trim() || !VERSION_REGEX.test(module.version.trim())) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'Faltan datos válidos del complemento; no se instaló nada.',
      reasonAdvanced: 'Rechazado: id o versión ausente/mal formada en el módulo.',
    };
  }
  if (!isValidSha256Hex(module.sha256)) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'El código de seguridad del complemento no es válido; quedó bloqueado.',
      reasonAdvanced: 'Rechazado: SHA-256 del módulo ausente o mal formado (se exigen 64 caracteres hex).',
    };
  }
  if (isModuleRevoked(module.id, module.version, revokedIds, revokedVersions)) {
    return {
      valid: false,
      status: 'REVOKED_SECURITY',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'Este complemento o versión fue retirado por seguridad y no se puede activar.',
      reasonAdvanced: `Módulo revocado en lista oficial firmada (${module.id}@${module.version}).`,
    };
  }

  const sigOutcome = await verifyEcdsaP256Canonical(
    canonicalManifest,
    signatureIeeeB64,
    publicKeyJwk,
    PINNED_CATALOG_KEY_ID,
  );
  if (!sigOutcome.valid) {
    return sigOutcome;
  }

  const parsed = parseManifestStrict(canonicalManifest);
  if (!parsed.ok) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'La lista oficial está incompleta o dañada; no se instaló nada.',
      reasonAdvanced: `Manifiesto firmado rechazado: ${parsed.reason}`,
    };
  }

  if (expectedPublisher && expectedPublisher.trim() && parsed.value.publisher !== expectedPublisher.trim()) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'El origen de la lista oficial no coincide; se bloqueó la instalación.',
      reasonAdvanced: `Publisher no coincide (esperado='${expectedPublisher}', recibido='${parsed.value.publisher}').`,
    };
  }

  if (minimumCatalogVersion && minimumCatalogVersion.trim()) {
    const catCmp = compareVersions(parsed.value.catalogVersion, minimumCatalogVersion);
    if (catCmp === null || catCmp < 0) {
      return {
        valid: false,
        status: 'REJECTED_SIGNATURE',
        computedManifestSha256: computedModuleHash,
        reasonBeginner: 'Se bloqueó una lista antigua para evitar volver a una versión insegura.',
        reasonAdvanced: `Anti-rollback catálogo: ${parsed.value.catalogVersion} < ${minimumCatalogVersion}.`,
      };
    }
  }

  const manifestEntry = parsed.value.entriesById.get(module.id.trim());
  if (!manifestEntry) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'Este complemento no aparece en la lista oficial comprobada y fue bloqueado.',
      reasonAdvanced: `Rechazado: module.id '${module.id}' no existe en el manifiesto firmado.`,
    };
  }

  if (module.version.trim() !== manifestEntry.version) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'La versión del complemento no coincide con la lista oficial; fue bloqueado.',
      reasonAdvanced: `Rechazado: versión '${module.version}' != manifiesto '${manifestEntry.version}' para ${module.id}.`,
    };
  }

  if (!constantTimeEqualsHex(module.sha256, manifestEntry.sha256)) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'El código de seguridad del complemento no coincide con el oficial; fue bloqueado.',
      reasonAdvanced: `Rechazado: sha256 del módulo no coincide con el sha256 firmado (${module.id}).`,
    };
  }

  if (!constantTimeEqualsHex(computedModuleHash, manifestEntry.sha256)) {
    return {
      valid: false,
      status: 'REJECTED_SIGNATURE',
      computedManifestSha256: computedModuleHash,
      reasonBeginner: 'El archivo del complemento cambió y fue rechazado por seguridad.',
      reasonAdvanced: `Hash SHA-256 calculado no coincide con el manifiesto firmado (${module.id}).`,
    };
  }

  if (installedVersion && installedVersion.trim()) {
    const modCmp = compareVersions(module.version, installedVersion);
    if (modCmp === null || modCmp < 0) {
      return {
        valid: false,
        status: 'REJECTED_SIGNATURE',
        computedManifestSha256: computedModuleHash,
        reasonBeginner: 'No se permite volver a una versión anterior de este complemento por seguridad.',
        reasonAdvanced: `Anti-rollback módulo (${module.id}): ${module.version} < ${installedVersion}.`,
      };
    }
  }

  return { ...sigOutcome, computedManifestSha256: computedModuleHash };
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
