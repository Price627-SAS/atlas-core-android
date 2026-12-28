import assert from 'node:assert/strict';
import test from 'node:test';
import {
  computePermanentFreedBytes,
  emptyTrashForever,
  executeConfirmedCleanup,
  isSafeStoragePath,
  resolveNonOverwritingPath,
  restoreSingleTrashItem,
  restoreTrashBatch,
  verifyCopiedIntegrity,
  type ScannedFileItem,
} from '../src/core/storageCleaner.ts';

function makeFile(overrides: Partial<ScannedFileItem> = {}): ScannedFileItem {
  return {
    id: overrides.id ?? 'f1',
    name: overrides.name ?? 'temp.log',
    path: overrides.path ?? '/storage/emulated/0/Download/temp.log',
    sizeBytes: overrides.sizeBytes ?? 4096,
    lastModifiedMs: overrides.lastModifiedMs ?? 1_700_000_000_000,
    category: overrides.category ?? 'temp',
    safetyClass: overrides.safetyClass,
    hashHex: overrides.hashHex,
  };
}

test('CLN-01 web: verifyCopiedIntegrity rejects size mismatch and bad hash', () => {
  assert.equal(verifyCopiedIntegrity(2048, 2048).ok, true);
  assert.equal(verifyCopiedIntegrity(2048, 1024).ok, false);
  assert.equal(verifyCopiedIntegrity(-1, 0).ok, false);

  const hashA = 'a'.repeat(64);
  const hashB = 'b'.repeat(64);
  assert.equal(verifyCopiedIntegrity(2048, 2048, hashA, hashA.toUpperCase()).ok, true);
  assert.equal(verifyCopiedIntegrity(2048, 2048, hashA, hashB).ok, false);
  assert.equal(verifyCopiedIntegrity(2048, 2048, hashA, 'bad-hash').ok, false);
  assert.equal(verifyCopiedIntegrity(2048, 2048, hashA, undefined).ok, false);
});

test('CLN-01 web: isSafeStoragePath blocks traversal, backslashes, encoded separators, and null bytes', () => {
  assert.equal(isSafeStoragePath('/storage/emulated/0/Download/file.tmp'), true);
  assert.equal(isSafeStoragePath(''), false);
  assert.equal(isSafeStoragePath('relative/file.tmp'), false);
  assert.equal(isSafeStoragePath('/storage/../etc/passwd'), false);
  assert.equal(isSafeStoragePath('/storage/./file.tmp'), false);
  assert.equal(isSafeStoragePath('/storage\\file.tmp'), false);
  assert.equal(isSafeStoragePath('C:/Windows/win.ini'), false);
  assert.equal(isSafeStoragePath('/storage/%2e%2e/secret'), false);
  assert.equal(isSafeStoragePath('/storage/bad%2ffile'), false);
  assert.equal(isSafeStoragePath('/storage/null\0byte'), false);
});

test('CLN-01 web: resolveNonOverwritingPath avoids silent overwrites', () => {
  const target = '/storage/emulated/0/Download/reporte.tmp';
  assert.equal(resolveNonOverwritingPath([], target), target);
  assert.equal(
    resolveNonOverwritingPath([target], target),
    '/storage/emulated/0/Download/reporte (restaurado 1).tmp',
  );
  assert.equal(
    resolveNonOverwritingPath(
      [target, '/storage/emulated/0/Download/reporte (restaurado 1).tmp'],
      target,
    ),
    '/storage/emulated/0/Download/reporte (restaurado 2).tmp',
  );
});

test('CLN-01 web: executeConfirmedCleanup reports 0 freedBytes when moving to trash and protects personal files', () => {
  const tempFile = makeFile({ id: 't1', name: 'old.tmp', path: '/cache/old.tmp', sizeBytes: 5000, safetyClass: 'SAFE_CLEAN' });
  const personalFile = makeFile({
    id: 'p1',
    name: 'foto.jpg',
    path: '/storage/emulated/0/DCIM/Camera/foto.jpg',
    sizeBytes: 9000,
    category: 'other',
    safetyClass: 'PERSONAL_PROTECTED',
  });

  const unconfirmed = executeConfirmedCleanup([tempFile], ['t1'], false, 100);
  assert.equal(unconfirmed.trashBatch, null);
  assert.equal(unconfirmed.freedBytes, 0);

  const personalBlocked = executeConfirmedCleanup([personalFile], ['p1'], true, 100);
  assert.equal(personalBlocked.trashBatch, null);
  assert.equal(personalBlocked.freedBytes, 0);

  const moved = executeConfirmedCleanup([tempFile, personalFile], ['t1', 'p1'], true, 100);
  assert.equal(moved.deleted.length, 1);
  assert.equal(moved.deleted[0].id, 't1');
  assert.equal(moved.freedBytes, 0);
  assert.equal(moved.trashBatch?.totalBytes, 5000);
});

test('CLN-01 web: restoreTrashBatch and restoreSingleTrashItem avoid overwrites, block traversal, and report 0 freedBytes', () => {
  const collidingOriginal = makeFile({
    id: 'existing',
    name: 'nota.log',
    path: '/storage/emulated/0/Download/nota.log',
    sizeBytes: 100,
  });
  const trashColliding = makeFile({
    id: 'trashed_ok',
    name: 'nota.log',
    path: '/storage/emulated/0/Download/nota.log',
    sizeBytes: 2048,
  });
  const trashTraversal = makeFile({
    id: 'trashed_evil',
    name: 'evil.tmp',
    path: '/storage/emulated/0/../../system/evil.tmp',
    sizeBytes: 1024,
  });
  const batch = {
    id: 'trash_1',
    createdAtMs: 1,
    items: [trashColliding, trashTraversal],
    totalBytes: 3072,
    restored: false,
  };

  const singleBlocked = restoreSingleTrashItem([collidingOriginal], batch, 'trashed_evil');
  assert.notEqual(singleBlocked.blockedReason, null);
  assert.equal(singleBlocked.freedBytes, 0);
  assert.equal(singleBlocked.updatedBatch.items.length, 2);

  const singleRenamed = restoreSingleTrashItem([collidingOriginal], batch, 'trashed_ok');
  assert.equal(singleRenamed.blockedReason, null);
  assert.equal(singleRenamed.renamedTo, 'nota (restaurado 1).log');
  assert.equal(singleRenamed.freedBytes, 0);
  assert.equal(singleRenamed.restoredFiles.some((f) => f.id === 'existing' && f.name === 'nota.log'), true);

  const batchRes = restoreTrashBatch([collidingOriginal], batch);
  assert.equal(batchRes.freedBytes, 0);
  assert.deepEqual(batchRes.renamedPaths, ['/storage/emulated/0/Download/nota (restaurado 1).log']);
  assert.deepEqual(batchRes.blockedPaths, ['/storage/emulated/0/../../system/evil.tmp']);
  assert.equal(batchRes.updatedBatch.restored, false);
  assert.equal(batchRes.updatedBatch.items.length, 1);
});

test('CLN-01 web: emptyTrashForever requires double confirmation and computePermanentFreedBytes gates on success', () => {
  const batch = {
    id: 'trash_2',
    createdAtMs: 2,
    items: [makeFile({ id: 'x1', sizeBytes: 8192 })],
    totalBytes: 8192,
    restored: false,
  };

  const noConfirm = emptyTrashForever([batch], true, false);
  assert.equal(noConfirm.freedBytes, 0);
  assert.equal(noConfirm.remainingBatches.length, 1);

  const purged = emptyTrashForever([batch], true, true);
  assert.equal(purged.purgedItems, 1);
  assert.equal(purged.freedBytes, 8192);
  assert.equal(purged.remainingBatches.length, 0);

  assert.equal(computePermanentFreedBytes(8192, false), 0);
  assert.equal(computePermanentFreedBytes(8192, true), 8192);
  assert.equal(computePermanentFreedBytes(-50, true), 0);
});
