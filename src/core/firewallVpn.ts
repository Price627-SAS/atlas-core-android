/**
 * Atlas Core — NET-01: Pure dual-stack firewall VPN route planner, command resolver,
 * and honest status helpers mirroring Android `GameFirewallVpnService`.
 */

export type FirewallProtectionState =
  | 'STOPPED'
  | 'ACTIVE_DUAL_STACK'
  | 'ACTIVE_IPV4_ONLY_LEAK_RISK'
  | 'FAILED';

export interface FirewallRoutePlan {
  ipv4Address: string;
  ipv4Prefix: number;
  ipv4Route: string;
  ipv4RoutePrefix: number;
  ipv4Dns: string;
  ipv6Address: string | null;
  ipv6Prefix: number | null;
  ipv6Route: string | null;
  ipv6RoutePrefix: number | null;
  ipv6Dns: string | null;
  dualStack: boolean;
}

export interface PersistedFirewallConfig {
  enabled: boolean;
  blockedPackages: string[];
  activeGamePackage: string | null;
}

export type FirewallCommandAction =
  | 'START_OR_UPDATE'
  | 'KEEP_CURRENT_IDEMPOTENT'
  | 'STOP_IDEMPOTENT'
  | 'STOP_NO_VALID_CONFIG';

export interface FirewallCommandDecision {
  action: FirewallCommandAction;
  effectivePackages: string[];
  effectiveActiveGame: string | null;
  sticky: boolean;
  reason: string;
}

export const ACTION_START_VPN = 'com.atlascore.android.vpn.START';
export const ACTION_STOP_VPN = 'com.atlascore.android.vpn.STOP';

export const IPV4_ADDRESS = '10.0.0.2';
export const IPV4_PREFIX = 32;
export const IPV4_ROUTE = '0.0.0.0';
export const IPV4_ROUTE_PREFIX = 0;
export const IPV4_DNS = '10.0.0.1';

export const IPV6_ADDRESS = 'fd00:0:0:1::2';
export const IPV6_PREFIX = 128;
export const IPV6_ROUTE = '::';
export const IPV6_ROUTE_PREFIX = 0;
export const IPV6_DNS = 'fd00:0:0:1::1';

export const PROTECTED_FIREWALL_EXCLUSIONS = new Set([
  'com.atlascore.android',
  'com.atlascore.android.debug',
  'moe.shizuku.privileged.api',
  'com.android.systemui',
  'com.android.phone',
  'com.android.server.telecom',
  'com.android.settings',
]);

const PACKAGE_NAME_REGEX = /^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$/;

export function sanitizeBlockedPackages(
  rawPackages: readonly string[],
  activeGamePackage: string | null | undefined,
): string[] {
  const activeClean = activeGamePackage?.trim() || null;
  const seen = new Set<string>();
  const out: string[] = [];
  for (const raw of rawPackages) {
    const pkg = raw.trim();
    if (!pkg || !PACKAGE_NAME_REGEX.test(pkg)) continue;
    if (pkg === activeClean) continue;
    if (PROTECTED_FIREWALL_EXCLUSIONS.has(pkg)) continue;
    if (seen.has(pkg)) continue;
    seen.add(pkg);
    out.push(pkg);
  }
  return out.sort();
}

export function buildFirewallRoutePlan(includeIpv6: boolean): FirewallRoutePlan {
  if (includeIpv6) {
    return {
      ipv4Address: IPV4_ADDRESS,
      ipv4Prefix: IPV4_PREFIX,
      ipv4Route: IPV4_ROUTE,
      ipv4RoutePrefix: IPV4_ROUTE_PREFIX,
      ipv4Dns: IPV4_DNS,
      ipv6Address: IPV6_ADDRESS,
      ipv6Prefix: IPV6_PREFIX,
      ipv6Route: IPV6_ROUTE,
      ipv6RoutePrefix: IPV6_ROUTE_PREFIX,
      ipv6Dns: IPV6_DNS,
      dualStack: true,
    };
  }
  return {
    ipv4Address: IPV4_ADDRESS,
    ipv4Prefix: IPV4_PREFIX,
    ipv4Route: IPV4_ROUTE,
    ipv4RoutePrefix: IPV4_ROUTE_PREFIX,
    ipv4Dns: IPV4_DNS,
    ipv6Address: null,
    ipv6Prefix: null,
    ipv6Route: null,
    ipv6RoutePrefix: null,
    ipv6Dns: null,
    dualStack: false,
  };
}

export function resolveFirewallStartCommand(input: {
  intentAction: string | null;
  intentHasData: boolean;
  rawPackages: readonly string[];
  activeGamePackage: string | null;
  currentlyRunning: boolean;
  currentPackages: readonly string[];
  currentActiveGame: string | null;
  persistedConfig: PersistedFirewallConfig | null;
  vpnPermissionGranted: boolean;
}): FirewallCommandDecision {
  if (input.intentAction === ACTION_STOP_VPN) {
    return {
      action: 'STOP_IDEMPOTENT',
      effectivePackages: [],
      effectiveActiveGame: null,
      sticky: false,
      reason: 'Detención solicitada por el usuario.',
    };
  }

  const usePersisted = !input.intentHasData && input.intentAction === null;
  const targetRaw = usePersisted
    ? input.persistedConfig?.enabled
      ? input.persistedConfig.blockedPackages
      : []
    : input.rawPackages;
  const targetGame = usePersisted
    ? (input.persistedConfig?.activeGamePackage ?? null)
    : input.activeGamePackage;

  if (!input.vpnPermissionGranted) {
    return {
      action: 'STOP_NO_VALID_CONFIG',
      effectivePackages: [],
      effectiveActiveGame: null,
      sticky: false,
      reason: 'Permiso VPN no concedido; cortafuegos detenido.',
    };
  }

  const safeTargets = sanitizeBlockedPackages(targetRaw, targetGame);
  if (safeTargets.length === 0) {
    return {
      action: 'STOP_NO_VALID_CONFIG',
      effectivePackages: [],
      effectiveActiveGame: null,
      sticky: false,
      reason: usePersisted
        ? 'No había apps guardadas para restaurar tras reinicio.'
        : 'No hay apps válidas seleccionadas para bloquear.',
    };
  }

  const normalizedCurrent = sanitizeBlockedPackages(input.currentPackages, input.currentActiveGame);
  const sameList =
    normalizedCurrent.length === safeTargets.length &&
    normalizedCurrent.every((pkg, idx) => pkg === safeTargets[idx]);

  if (input.currentlyRunning && sameList && input.currentActiveGame === targetGame) {
    return {
      action: 'KEEP_CURRENT_IDEMPOTENT',
      effectivePackages: safeTargets,
      effectiveActiveGame: targetGame,
      sticky: true,
      reason: 'Cortafuegos ya activo con la misma configuración.',
    };
  }

  return {
    action: 'START_OR_UPDATE',
    effectivePackages: safeTargets,
    effectiveActiveGame: targetGame,
    sticky: true,
    reason: usePersisted
      ? 'Configuración restaurada tras reinicio del sistema.'
      : 'Iniciando cortafuegos local.',
  };
}

export function getHonestFirewallStatusMessage(
  state: FirewallProtectionState,
  blockedCount: number,
  isBeginner = true,
): string {
  switch (state) {
    case 'STOPPED':
      return isBeginner ? 'Cortafuegos desactivado.' : 'Firewall VPN detenido.';
    case 'ACTIVE_DUAL_STACK':
      return isBeginner
        ? `Bloqueando internet a ${blockedCount} app(s) (IPv4 e IPv6 cubiertos).`
        : `Firewall local dual-stack activo: ${blockedCount} app(s) en 0.0.0.0/0 y ::/0 con DNS local.`;
    case 'ACTIVE_IPV4_ONLY_LEAK_RISK':
      return isBeginner
        ? `Bloqueo parcial en ${blockedCount} app(s): este equipo no permitió cubrir IPv6 (posible fuga).`
        : `Parcial (solo IPv4): ${blockedCount} app(s). Falló la captura ::/0; riesgo real de fuga IPv6.`;
    case 'FAILED':
      return isBeginner
        ? 'No se pudo activar el cortafuegos. No hay bloqueo aplicado.'
        : 'Error al establecer el túnel VPN local. Sin filtrado activo.';
  }
}
