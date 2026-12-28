import assert from 'node:assert/strict';
import test from 'node:test';
import {
  ACTION_START_VPN,
  ACTION_STOP_VPN,
  buildFirewallRoutePlan,
  getHonestFirewallStatusMessage,
  resolveFirewallStartCommand,
  sanitizeBlockedPackages,
} from '../src/core/firewallVpn.ts';

test('NET-01 web: buildFirewallRoutePlan produces coherent dual-stack IPv4+IPv6 and IPv4-only fallback', () => {
  const dual = buildFirewallRoutePlan(true);
  assert.equal(dual.dualStack, true);
  assert.equal(dual.ipv4Address, '10.0.0.2');
  assert.equal(dual.ipv4Route, '0.0.0.0');
  assert.equal(dual.ipv4RoutePrefix, 0);
  assert.equal(dual.ipv4Dns, '10.0.0.1');
  assert.equal(dual.ipv6Address, 'fd00:0:0:1::2');
  assert.equal(dual.ipv6Route, '::');
  assert.equal(dual.ipv6RoutePrefix, 0);
  assert.equal(dual.ipv6Dns, 'fd00:0:0:1::1');

  const v4Only = buildFirewallRoutePlan(false);
  assert.equal(v4Only.dualStack, false);
  assert.equal(v4Only.ipv6Address, null);
  assert.equal(v4Only.ipv6Route, null);
  assert.equal(v4Only.ipv6Dns, null);
});

test('NET-01 web: sanitizeBlockedPackages excludes active game, protected apps, and invalid names', () => {
  const out = sanitizeBlockedPackages(
    [
      'com.example.social',
      'com.example.social',
      ' com.example.feed ',
      'com.atlascore.android',
      'com.android.systemui',
      'moe.shizuku.privileged.api',
      'com.active.game',
      'bad',
      '',
    ],
    'com.active.game',
  );
  assert.deepEqual(out, ['com.example.feed', 'com.example.social']);
});

test('NET-01 web: resolveFirewallStartCommand handles null intent restart honestly', () => {
  const saved = {
    enabled: true,
    blockedPackages: ['com.example.b', 'com.example.a'],
    activeGamePackage: 'com.active.game',
  };

  const restore = resolveFirewallStartCommand({
    intentAction: null,
    intentHasData: false,
    rawPackages: [],
    activeGamePackage: null,
    currentlyRunning: false,
    currentPackages: [],
    currentActiveGame: null,
    persistedConfig: saved,
    vpnPermissionGranted: true,
  });
  assert.equal(restore.action, 'START_OR_UPDATE');
  assert.equal(restore.sticky, true);
  assert.deepEqual(restore.effectivePackages, ['com.example.a', 'com.example.b']);

  const revoked = resolveFirewallStartCommand({
    intentAction: null,
    intentHasData: false,
    rawPackages: [],
    activeGamePackage: null,
    currentlyRunning: false,
    currentPackages: [],
    currentActiveGame: null,
    persistedConfig: saved,
    vpnPermissionGranted: false,
  });
  assert.equal(revoked.action, 'STOP_NO_VALID_CONFIG');
  assert.equal(revoked.sticky, false);

  const empty = resolveFirewallStartCommand({
    intentAction: null,
    intentHasData: false,
    rawPackages: [],
    activeGamePackage: null,
    currentlyRunning: false,
    currentPackages: [],
    currentActiveGame: null,
    persistedConfig: null,
    vpnPermissionGranted: true,
  });
  assert.equal(empty.action, 'STOP_NO_VALID_CONFIG');
  assert.equal(empty.sticky, false);
});

test('NET-01 web: start and stop commands are idempotent', () => {
  const repeat = resolveFirewallStartCommand({
    intentAction: ACTION_START_VPN,
    intentHasData: true,
    rawPackages: ['com.example.b', 'com.example.a'],
    activeGamePackage: 'com.active.game',
    currentlyRunning: true,
    currentPackages: ['com.example.a', 'com.example.b'],
    currentActiveGame: 'com.active.game',
    persistedConfig: null,
    vpnPermissionGranted: true,
  });
  assert.equal(repeat.action, 'KEEP_CURRENT_IDEMPOTENT');
  assert.equal(repeat.sticky, true);

  const changed = resolveFirewallStartCommand({
    intentAction: ACTION_START_VPN,
    intentHasData: true,
    rawPackages: ['com.example.a', 'com.example.c'],
    activeGamePackage: 'com.active.game',
    currentlyRunning: true,
    currentPackages: ['com.example.a', 'com.example.b'],
    currentActiveGame: 'com.active.game',
    persistedConfig: null,
    vpnPermissionGranted: true,
  });
  assert.equal(changed.action, 'START_OR_UPDATE');
  assert.equal(changed.sticky, true);

  const stopAlreadyStopped = resolveFirewallStartCommand({
    intentAction: ACTION_STOP_VPN,
    intentHasData: false,
    rawPackages: [],
    activeGamePackage: null,
    currentlyRunning: false,
    currentPackages: [],
    currentActiveGame: null,
    persistedConfig: null,
    vpnPermissionGranted: true,
  });
  assert.equal(stopAlreadyStopped.action, 'STOP_IDEMPOTENT');
  assert.equal(stopAlreadyStopped.sticky, false);
});

test('NET-01 web: honest status messages never claim full protection on IPv4-only leak risk', () => {
  const dual = getHonestFirewallStatusMessage('ACTIVE_DUAL_STACK', 3, true);
  assert.match(dual, /IPv4 e IPv6/i);

  const partial = getHonestFirewallStatusMessage('ACTIVE_IPV4_ONLY_LEAK_RISK', 3, true);
  assert.match(partial, /parcial/i);
  assert.match(partial, /fuga/i);
  assert.doesNotMatch(partial, /cubiertos/i);

  const failed = getHonestFirewallStatusMessage('FAILED', 3, true);
  assert.match(failed, /no hay bloqueo/i);
});
