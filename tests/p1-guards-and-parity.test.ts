import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import { executeRamCleanup } from '../src/core/ramCleaner.ts';
import {
  executeConfirmedCleanup,
  permanentlyDeleteTrashBatch,
  permanentlyDeleteTrashItem,
  type ScannedFileItem,
} from '../src/core/storageCleaner.ts';

test('P1 Boost: executeRamCleanup blocks ALL levels without explicit user confirmation', () => {
  for (const level of ['suave', 'fuerte', 'maxima'] as const) {
    const res = executeRamCleanup(level, 6, 12, 34, 80, false, false, false);
    assert.equal(res.closedPreview.length, 0, `${level} must not preview closed apps without confirmation`);
    assert.equal(res.closedCount, 0);
    assert.equal(res.freedGb, 0);
    assert.match(res.message, /confirmaci[oó]n/i);
  }

  const confirmedSuave = executeRamCleanup('suave', 6, 12, 34, 80, false, true, false);
  assert.ok(confirmedSuave.closedPreview.length > 0);
  assert.equal(confirmedSuave.freedGb, 0);
  assert.equal(confirmedSuave.closedCount, 0);
});

test('P1 Papelera: freedBytes is 0 when moving to trash and accurate on permanent delete', () => {
  const sampleFiles: ScannedFileItem[] = [
    {
      id: 'f1',
      name: 'cache1.tmp',
      path: '/storage/emulated/0/Download/cache1.tmp',
      sizeBytes: 2048,
      lastModifiedMs: 1699000000000,
      category: 'cache',
      safetyClass: 'SAFE_CLEAN',
    },
    {
      id: 'f2',
      name: 'cache2.tmp',
      path: '/storage/emulated/0/Download/cache2.tmp',
      sizeBytes: 4096,
      lastModifiedMs: 1699000000000,
      category: 'cache',
      safetyClass: 'SAFE_CLEAN',
    },
  ];

  const moved = executeConfirmedCleanup(sampleFiles, ['f1', 'f2'], true, 1700000000000);
  assert.equal(moved.freedBytes, 0);
  assert.ok(moved.trashBatch);

  const batch = moved.trashBatch!;
  const blockedItemDelete = permanentlyDeleteTrashItem([batch], batch.id, 'f1', true, false);
  assert.equal(blockedItemDelete.freedBytes, 0);
  assert.ok(blockedItemDelete.blockedReason);

  const deletedItem = permanentlyDeleteTrashItem([batch], batch.id, 'f1', true, true);
  assert.equal(deletedItem.freedBytes, 2048);

  const deletedBatch = permanentlyDeleteTrashBatch(deletedItem.remainingBatches, batch.id, true, true);
  assert.equal(deletedBatch.freedBytes, 4096);
});

test('P1 Parity: Juegos/Herramientas/Sistema/PRIVACY use dual-stack fd00:4154::2/128 and no stale fd00:0:0:1::', () => {
  const files = [
    'src/components/JuegosView.tsx',
    'src/components/HerramientasView.tsx',
    'src/components/SistemaView.tsx',
    'src/core/firewallVpn.ts',
    'app/src/main/java/com/atlascore/android/core/network/GameFirewallVpnService.kt',
    'app/src/main/java/com/atlascore/android/ui/components/ApexToolsSection.kt',
    'app/src/main/java/com/atlascore/android/ui/AtlasCoreScaffold.kt',
    'PRIVACY.md',
  ];

  for (const file of files) {
    const content = fs.readFileSync(file, 'utf8');
    assert.ok(content.includes('fd00:4154::2'), `${file} must reference fd00:4154::2`);
    assert.ok(!content.includes('fd00:0:0:1::'), `${file} must not keep stale fd00:0:0:1::`);
  }

  const juegos = fs.readFileSync('src/components/JuegosView.tsx', 'utf8');
  assert.ok(juegos.includes('0.0.0.0/0 y ::/0'));
  assert.ok(juegos.includes('cortafuegos local (IPv4 + IPv6)'));
});
