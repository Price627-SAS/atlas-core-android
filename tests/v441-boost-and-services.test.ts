import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {
  ACCESSIBILITY_RECOVERY_STEPS_BEGINNER,
  buildPerAppOverrideWarning,
  classifyBoostTargetByRole,
  executeRamCleanup,
  getProtectedAppsForBoost,
  NOVA_RECOVERY_STEPS_BEGINNER,
  PROTECTED_RAM_APPS,
} from '../src/core/ramCleaner.ts';
import { DEVELOPER_OPTIONS_REGISTRY } from '../src/core/developerOptions.ts';

test('v4.4.1 Boost protects any package dynamically by role across all levels (not hardcoded Nova)', () => {
  const categories = new Set(PROTECTED_RAM_APPS.map((item) => item.category));
  for (const required of ['launcher', 'accesibilidad', 'admin', 'teclado', 'shizuku', 'vpn', 'banco', 'llamadas_alarmas', 'sistema']) {
    assert.ok(categories.has(required as never), `Missing protected category: ${required}`);
  }
  assert.ok(!PROTECTED_RAM_APPS.some((p) => p.id === 'com.teslacoilsw.launcher'), 'Must use generic role ID, not hardcoded Nova ID');
  assert.ok(PROTECTED_RAM_APPS.some((p) => p.id === 'role.launcher.default' && p.canOverrideIndividually));
  assert.ok(PROTECTED_RAM_APPS.some((p) => p.id === 'role.accessibility.active' && p.canOverrideIndividually));
  assert.ok(PROTECTED_RAM_APPS.some((p) => p.id === 'com.atlascore.android' && !p.canOverrideIndividually));
  assert.ok(PROTECTED_RAM_APPS.some((p) => p.id === 'moe.shizuku.privileged.api' && !p.canOverrideIndividually));

  // Fictional packages by role are protected in EVERY level (suave, fuerte, maxima).
  const snap = {
    defaultLauncherPackage: 'org.fictional.launcher',
    enabledAccessibilityPackages: ['org.fictional.a11ytool'],
    activeDeviceAdminPackages: ['org.fictional.lockadmin'],
    activeImePackages: ['org.fictional.keyboard'],
    activeVpnPackages: ['org.fictional.tunnelvpn'],
    activeCallOrAlarmPackages: ['org.fictional.alarm'],
    bankingPackages: ['org.fictional.bankapp'],
  };
  for (const lvl of ['suave', 'fuerte', 'maxima'] as const) {
    for (const pkg of [
      'org.fictional.launcher',
      'org.fictional.a11ytool',
      'org.fictional.lockadmin',
      'org.fictional.keyboard',
      'org.fictional.tunnelvpn',
      'org.fictional.alarm',
      'org.fictional.bankapp',
    ]) {
      const dec = classifyBoostTargetByRole(pkg, lvl, snap, []);
      assert.equal(dec.shouldAttemptStop, false, `Expected ${pkg} protected in ${lvl}`);
    }
  }

  // Without runtime role assignment, neither fictional nor Nova is hardcoded-protected.
  assert.equal(classifyBoostTargetByRole('org.fictional.launcher', 'maxima', {}, []).shouldAttemptStop, true);
  assert.equal(classifyBoostTargetByRole('com.teslacoilsw.launcher', 'maxima', {}, []).shouldAttemptStop, true);

  // Even confirmed Máxima keeps every protected category intact by default and skips blind kill-all.
  const maxima = executeRamCleanup('maxima', 6, 12, 34, 80, false, true, false, []);
  assert.equal(maxima.skipKillAllApplied, true);
  assert.equal(maxima.freedGb, 0);
  assert.equal(maxima.protectedPreview.length, PROTECTED_RAM_APPS.length);

  // Individual unlock only removes an explicitly overridable role, never Atlas or Shizuku.
  const unlocked = getProtectedAppsForBoost(['role.launcher.default', 'com.atlascore.android', 'moe.shizuku.privileged.api']);
  assert.ok(!unlocked.some((item) => item.id === 'role.launcher.default'));
  assert.ok(unlocked.some((item) => item.id === 'com.atlascore.android'));
  assert.ok(unlocked.some((item) => item.id === 'moe.shizuku.privileged.api'));

  // Per-app override warning must mention rebooting the phone.
  const launcherApp = PROTECTED_RAM_APPS.find((p) => p.id === 'role.launcher.default')!;
  assert.ok(buildPerAppOverrideWarning(launcherApp).toLowerCase().includes('reiniciar'));

  const panelSrc = fs.readFileSync('src/components/RamCleanerPanel.tsx', 'utf8');
  assert.ok(panelSrc.includes('pendingOverrideApp'));
  assert.ok(panelSrc.includes('reiniciar el teléfono'));
});

test('v4.4.1 generic recovery steps and web Running Services copy stay Beginner-friendly and honest', () => {
  assert.ok(ACCESSIBILITY_RECOVERY_STEPS_BEGINNER.length >= 4);
  assert.equal(NOVA_RECOVERY_STEPS_BEGINNER, ACCESSIBILITY_RECOVERY_STEPS_BEGINNER);
  const recoveryText = ACCESSIBILITY_RECOVERY_STEPS_BEGINNER.join(' ').toLowerCase();
  assert.ok(recoveryText.includes('reinicia'));
  for (const banned of ['binder', 'aidl', 'api_v23', 'subsettings', 'activity-alias']) {
    assert.ok(!recoveryText.includes(banned), `Banned jargon found: ${banned}`);
  }

  const rsSpec = DEVELOPER_OPTIONS_REGISTRY.find((o) => o.id === 'dev.running_services');
  assert.ok(rsSpec);
  assert.ok(rsSpec!.plainDescription.includes('MagicOS'));
  assert.ok(rsSpec!.plainDescription.includes('Todas las aplicaciones'));

  const devView = fs.readFileSync('src/components/DesarrolladorView.tsx', 'utf8');
  assert.ok(devView.includes('No disponible en web (sí en la app Android)'));
  assert.ok(devView.includes('Todas las aplicaciones'));
});

test('v4.4.1 version coherence across Android, web, metadata, workflow, and docs', () => {
  const gradle = fs.readFileSync('app/build.gradle.kts', 'utf8');
  assert.ok(gradle.includes('versionCode = 4410'));
  assert.ok(gradle.includes('versionName = "4.4.1"'));

  const pkg = JSON.parse(fs.readFileSync('package.json', 'utf8'));
  assert.equal(pkg.version, '4.4.1');

  const html = fs.readFileSync('index.html', 'utf8');
  assert.ok(html.includes('v4.4.1'));

  const meta = JSON.parse(fs.readFileSync('metadata.json', 'utf8'));
  assert.equal(meta.name, 'Atlas Core');
  assert.ok(meta.description.includes('v4.4.1'));

  const yml = fs.readFileSync('.github/workflows/android.yml', 'utf8');
  assert.ok(yml.includes('ATLAS_VERSION: "4.4.1"'));
  assert.ok(yml.includes('ATLAS_VERSION_CODE: "4410"'));
  assert.ok(yml.includes('atlas-core-v4.4.1.apk'));
  assert.ok(yml.includes('make_latest: "true"'));

  const readme = fs.readFileSync('README.md', 'utf8');
  assert.ok(readme.includes('4.4.1'));
  assert.ok(readme.includes('4410'));

  const changelog = fs.readFileSync('CHANGELOG.md', 'utf8');
  assert.ok(changelog.includes('## [4.4.1]'));
});
