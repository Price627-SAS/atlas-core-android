import assert from 'node:assert/strict';
import test from 'node:test';
import {
  buildCanonicalManifestString,
  buildCanonicalModuleString,
  constantTimeEqualsHex,
  resolveSafeModulePath,
  sha256Hex,
  verifyModuleBeforeInstall,
} from '../src/core/signedCatalog.ts';

async function generateEcdsaKeyPair() {
  return globalThis.crypto.subtle.generateKey(
    { name: 'ECDSA', namedCurve: 'P-256' },
    true,
    ['sign', 'verify'],
  );
}

async function signIeeeB64(privateKey: CryptoKey, data: string): Promise<string> {
  const sig = await globalThis.crypto.subtle.sign(
    { name: 'ECDSA', hash: { name: 'SHA-256' } },
    privateKey,
    new TextEncoder().encode(data),
  );
  return Buffer.from(sig).toString('base64');
}

async function exportPublicJwk(publicKey: CryptoKey): Promise<JsonWebKey> {
  return globalThis.crypto.subtle.exportKey('jwk', publicKey);
}

async function makeModule(id: string, version: string, commands: string[] = ['settings put global window_animation_scale 0.5']) {
  const base = {
    id,
    version,
    commands,
    snapshotKeys: ['window_animation_scale'],
  };
  const sha256 = await sha256Hex(buildCanonicalModuleString(base));
  return { ...base, sha256 };
}

test('SEC-01 web: accepts valid module bound to valid signed manifest', async () => {
  const kp = await generateEcdsaKeyPair();
  const pub = await exportPublicJwk(kp.publicKey);
  const mod = await makeModule('store.good', '1.2.0');
  const manifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '2.0.0',
    publisher: 'Price627-SAS',
    modules: [mod],
  });
  const sig = await signIeeeB64(kp.privateKey, manifest);

  const res = await verifyModuleBeforeInstall({
    module: mod,
    canonicalManifest: manifest,
    signatureIeeeB64: sig,
    publicKeyJwk: pub,
    installedVersion: '1.1.0',
    minimumCatalogVersion: '2.0.0',
    expectedPublisher: 'Price627-SAS',
  });
  assert.equal(res.valid, true);
  assert.equal(res.status, 'VERIFIED');
});

test('SEC-01 web: rejects different module.id not in signed manifest', async () => {
  const kp = await generateEcdsaKeyPair();
  const pub = await exportPublicJwk(kp.publicKey);
  const official = await makeModule('store.official', '1.2.0');
  const impostor = await makeModule('store.impostor', '1.2.0');
  const manifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '2.0.0',
    publisher: 'Price627-SAS',
    modules: [official],
  });
  const sig = await signIeeeB64(kp.privateKey, manifest);

  const res = await verifyModuleBeforeInstall({
    module: impostor,
    canonicalManifest: manifest,
    signatureIeeeB64: sig,
    publicKeyJwk: pub,
  });
  assert.equal(res.valid, false);
  assert.equal(res.status, 'REJECTED_SIGNATURE');
});

test('SEC-01 web: rejects different module.sha256 even when self-hash matches commands', async () => {
  const kp = await generateEcdsaKeyPair();
  const pub = await exportPublicJwk(kp.publicKey);
  const official = await makeModule('store.same', '1.2.0', ['settings put global window_animation_scale 0.5']);
  const swapped = await makeModule('store.same', '1.2.0', ['settings put global window_animation_scale 9.9']);
  const manifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '2.0.0',
    publisher: 'Price627-SAS',
    modules: [official],
  });
  const sig = await signIeeeB64(kp.privateKey, manifest);

  const res = await verifyModuleBeforeInstall({
    module: swapped,
    canonicalManifest: manifest,
    signatureIeeeB64: sig,
    publicKeyJwk: pub,
  });
  assert.equal(res.valid, false);
  assert.equal(res.status, 'REJECTED_SIGNATURE');
});

test('SEC-01 web: rejects invalid, missing, and wrong-key signatures', async () => {
  const kp = await generateEcdsaKeyPair();
  const wrongKp = await generateEcdsaKeyPair();
  const pub = await exportPublicJwk(kp.publicKey);
  const mod = await makeModule('store.sig', '1.0.0');
  const manifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '2.0.0',
    publisher: 'Price627-SAS',
    modules: [mod],
  });
  const wrongSig = await signIeeeB64(wrongKp.privateKey, manifest);

  assert.equal(
    (await verifyModuleBeforeInstall({ module: mod, canonicalManifest: manifest, signatureIeeeB64: wrongSig, publicKeyJwk: pub })).valid,
    false,
  );
  assert.equal(
    (await verifyModuleBeforeInstall({ module: mod, canonicalManifest: manifest, signatureIeeeB64: '', publicKeyJwk: pub })).valid,
    false,
  );
});

test('SEC-01 web: rejects malformed hash, missing manifest field, and duplicate IDs', async () => {
  const kp = await generateEcdsaKeyPair();
  const pub = await exportPublicJwk(kp.publicKey);
  const mod = await makeModule('store.bad', '1.0.0');
  const manifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '2.0.0',
    publisher: 'Price627-SAS',
    modules: [mod],
  });
  const sig = await signIeeeB64(kp.privateKey, manifest);

  assert.equal(
    (await verifyModuleBeforeInstall({ module: { ...mod, sha256: 'zz-not-hex' }, canonicalManifest: manifest, signatureIeeeB64: sig, publicKeyJwk: pub })).valid,
    false,
  );

  const missingPub = JSON.stringify({ schemaVersion: 1, catalogVersion: '2.0.0', modules: [{ id: mod.id, version: mod.version, sha256: mod.sha256 }] });
  const missingSig = await signIeeeB64(kp.privateKey, missingPub);
  assert.equal(
    (await verifyModuleBeforeInstall({ module: mod, canonicalManifest: missingPub, signatureIeeeB64: missingSig, publicKeyJwk: pub })).valid,
    false,
  );

  const dupManifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '2.0.0',
    publisher: 'Price627-SAS',
    modules: [mod, mod],
  });
  const dupSig = await signIeeeB64(kp.privateKey, dupManifest);
  assert.equal(
    (await verifyModuleBeforeInstall({ module: mod, canonicalManifest: dupManifest, signatureIeeeB64: dupSig, publicKeyJwk: pub })).valid,
    false,
  );
});

test('SEC-01 web: enforces anti-rollback for module and catalog versions', async () => {
  const kp = await generateEcdsaKeyPair();
  const pub = await exportPublicJwk(kp.publicKey);
  const oldMod = await makeModule('store.rb', '1.0.0');
  const manifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '1.5.0',
    publisher: 'Price627-SAS',
    modules: [oldMod],
  });
  const sig = await signIeeeB64(kp.privateKey, manifest);

  const modRollback = await verifyModuleBeforeInstall({
    module: oldMod,
    canonicalManifest: manifest,
    signatureIeeeB64: sig,
    publicKeyJwk: pub,
    installedVersion: '1.2.0',
  });
  assert.equal(modRollback.valid, false);
  assert.equal(modRollback.status, 'REJECTED_SIGNATURE');

  const catRollback = await verifyModuleBeforeInstall({
    module: oldMod,
    canonicalManifest: manifest,
    signatureIeeeB64: sig,
    publicKeyJwk: pub,
    minimumCatalogVersion: '2.0.0',
  });
  assert.equal(catRollback.valid, false);
  assert.equal(catRollback.status, 'REJECTED_SIGNATURE');
});

test('SEC-01 web: rejects revoked module ID and revoked version even with valid signature', async () => {
  const kp = await generateEcdsaKeyPair();
  const pub = await exportPublicJwk(kp.publicKey);
  const mod = await makeModule('store.rev', '1.2.0');
  const manifest = buildCanonicalManifestString({
    schemaVersion: 1,
    catalogVersion: '2.0.0',
    publisher: 'Price627-SAS',
    modules: [mod],
  });
  const sig = await signIeeeB64(kp.privateKey, manifest);

  const byId = await verifyModuleBeforeInstall({
    module: mod,
    canonicalManifest: manifest,
    signatureIeeeB64: sig,
    publicKeyJwk: pub,
    revokedIds: ['store.rev'],
  });
  assert.equal(byId.valid, false);
  assert.equal(byId.status, 'REVOKED_SECURITY');

  const byVer = await verifyModuleBeforeInstall({
    module: mod,
    canonicalManifest: manifest,
    signatureIeeeB64: sig,
    publicKeyJwk: pub,
    revokedVersions: ['store.rev@1.2.0'],
  });
  assert.equal(byVer.valid, false);
  assert.equal(byVer.status, 'REVOKED_SECURITY');
});

test('SEC-01 web: path traversal guard and constantTimeEqualsHex', () => {
  assert.equal(resolveSafeModulePath('/data/mods', 'pack/mod.json').ok, true);
  assert.equal(resolveSafeModulePath('/data/mods', '../evil.json').ok, false);
  assert.equal(resolveSafeModulePath('/data/mods', 'a/../../evil.json').ok, false);
  assert.equal(resolveSafeModulePath('/data/mods', '/etc/passwd').ok, false);
  assert.equal(resolveSafeModulePath('/data/mods', 'a\\evil.json').ok, false);
  assert.equal(resolveSafeModulePath('/data/mods', 'a/%2e%2e/evil.json').ok, false);
  assert.equal(resolveSafeModulePath('/data/mods', 'a\0b.json').ok, false);
  assert.equal(resolveSafeModulePath('/data/mods', 'C:/win.ini').ok, false);

  const h = 'a'.repeat(64);
  assert.equal(constantTimeEqualsHex(h, h.toUpperCase()), true);
  assert.equal(constantTimeEqualsHex(h, 'b'.repeat(64)), false);
  assert.equal(constantTimeEqualsHex('short', 'short'), false);
});
