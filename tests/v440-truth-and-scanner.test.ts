import assert from 'node:assert/strict';
import test from 'node:test';
import {
  deriveBatteryTruth,
  deriveDisplayTruth,
  deriveShizukuTruth,
  deriveThermalTruth,
  OEM_COMPAT_MATRIX_V44,
  REDIRECT_CONTRACTS,
  resolveEffectiveThermalPause,
  resolveTrafficLight,
  TRAFFIC_LIGHT_META,
} from '../src/core/truthEngine.ts';
import { computeTrashExpiryMs, scanStorageCancellable } from '../src/core/storageCleaner.ts';
import { findBeginnerJargonLeaks, humanizeForBeginners } from '../src/core/antiJargon.ts';

test('v4.4.0 thermal truth: 29 C never pauses even with stale persisted flag', () => {
  const t = deriveThermalTruth(29);
  assert.equal(t.level, 'normal');
  assert.equal(t.shouldPauseHeavyTasks, false);
  assert.equal(t.trafficLight, 'VERIFIED_GREEN');
  assert.equal(resolveEffectiveThermalPause(29, true, false), false);
  assert.equal(resolveEffectiveThermalPause(29, false, true), true);

  // 38.5 C must match ThermalGuard caution zone
  const warm = deriveThermalTruth(38.5);
  assert.equal(warm.level, 'caution');
  assert.equal(warm.shouldPauseHeavyTasks, true);
  assert.equal(warm.trafficLight, 'UNVERIFIED_YELLOW');
});

test('v4.4.0 Shizuku & Battery single source of truth', () => {
  const sz = deriveShizukuTruth({
    installed: false,
    binderAlive: true,
    permissionGranted: true,
  });
  assert.equal(sz.ready, true);
  assert.equal(sz.trafficLight, 'VERIFIED_GREEN');

  const webPreviewSz = deriveShizukuTruth({
    installed: false,
    binderAlive: false,
    permissionGranted: false,
    isWebPreview: true,
  });
  assert.equal(webPreviewSz.ready, false);
  assert.equal(webPreviewSz.trafficLight, 'UNAVAILABLE_GRAY');

  const batDischarging = deriveBatteryTruth({ percent: 72, charging: false });
  assert.equal(batDischarging.state, 'DISCHARGING');
  assert.equal(batDischarging.statusLabel, 'En descarga');

  const batCharging = deriveBatteryTruth({ percent: 72, charging: true });
  assert.equal(batCharging.state, 'CHARGING');
  assert.equal(batCharging.statusLabel, 'Cargando');
});

test('v4.4.0 Display coherence & traffic-light never lies green', () => {
  const disp = deriveDisplayTruth({ widthPx: 1200, heightPx: 2664, dpi: 409, overridden: true });
  assert.equal(disp.resolutionLabel, '1200×2664');
  assert.equal(disp.smallestWidthDp, 469);
  assert.match(disp.coherenceExplanation, /469 dp/);

  const unverified = resolveTrafficLight({ applied: true, readBackConfirmed: false });
  assert.equal(unverified, 'UNVERIFIED_YELLOW');
  assert.equal(TRAFFIC_LIGHT_META[unverified].countsAsVerified, false);

  const verified = resolveTrafficLight({ applied: true, readBackConfirmed: true });
  assert.equal(verified, 'VERIFIED_GREEN');
  assert.equal(TRAFFIC_LIGHT_META[verified].countsAsVerified, true);
});

test('v4.4.0 AbortController cancellable scan preserves partial items and times out slow folder', async () => {
  const controller = new AbortController();
  let cleaned = false;
  const res = await scanStorageCancellable(
    [
      { name: 'Cachés', read: async () => [{ name: 'a.tmp', sizeBytes: 100 }] },
      {
        name: 'CarpetaLenta',
        read: async () => {
          controller.abort();
          return [{ name: 'b.tmp', sizeBytes: 200 }];
        },
      },
      { name: 'NoDebeEntrar', read: async () => [{ name: 'c.tmp', sizeBytes: 300 }] },
    ],
    {
      signal: controller.signal,
      onCleanup: () => {
        cleaned = true;
      },
    },
  );
  assert.equal(res.cancelled, true);
  assert.equal(res.cleanedUp, true);
  assert.equal(cleaned, true);
  assert.equal(res.items.length, 2);
  assert.equal(res.foundBytes, 300);

  const timeoutRes = await scanStorageCancellable(
    [
      { name: 'Rapida', read: async () => [{ name: 'r.tmp', sizeBytes: 50 }] },
      {
        name: 'Colgada',
        read: (sig) =>
          new Promise((resolve) => {
            const t = setTimeout(() => resolve([{ name: 'late.tmp', sizeBytes: 99 }]), 400);
            sig.addEventListener('abort', () => {
              clearTimeout(t);
              resolve([]);
            });
          }),
      },
    ],
    { perFolderTimeoutMs: 40 },
  );
  assert.equal(timeoutRes.cancelled, false);
  assert.deepEqual(timeoutRes.timedOutFolders, ['Colgada']);
  assert.equal(timeoutRes.items.length, 1);

  assert.equal(computeTrashExpiryMs(1_000_000), 1_000_000 + 7 * 86_400_000);
});

test('v4.4.0 OEM compatibility matrix, redirect contracts & Beginner anti-jargon', () => {
  const vendors = OEM_COMPAT_MATRIX_V44.map((o) => o.id);
  for (const required of ['honor', 'samsung', 'xiaomi', 'pixel', 'motorola']) {
    assert.ok(vendors.includes(required), `missing OEM ${required}`);
  }
  assert.ok(REDIRECT_CONTRACTS.length >= 10);
  const running = REDIRECT_CONTRACTS.find((r) => r.id === 'running_services');
  assert.ok(running);
  assert.equal(running.isDirectOnHonor, false);

  const leaked = 'Binder API_V23 AIDL SAF activity-alias #000000 w-t-a';
  const humanized = humanizeForBeginners(leaked, true);
  assert.deepEqual(findBeginnerJargonLeaks(humanized), []);
});
