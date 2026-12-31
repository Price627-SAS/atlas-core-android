/**
 * Atlas Core v4.4.1 — Boost Agresivo de RAM y cachés (Suave / Fuerte / Máxima).
 * En la vista previa web solo muestra la vista previa honesta del flujo y nunca cierra
 * apps reales ni inventa MB liberados.
 * En Android protege launcher (ej. Nova), accesibilidad (doble toque), Device Admin,
 * teclado IME, Shizuku/Dhizuku, VPN activa, bancos, llamadas/alarmas y Atlas Core
 * en TODOS los niveles — incluida Máxima — salvo desbloqueo individual explícito.
 */

export type RamCleanerLevel = 'suave' | 'fuerte' | 'maxima';

export type BoostProtectionCategory =
  | 'launcher'
  | 'accesibilidad'
  | 'admin'
  | 'teclado'
  | 'shizuku'
  | 'vpn'
  | 'banco'
  | 'llamadas_alarmas'
  | 'mensajeria'
  | 'sistema'
  | 'juegos';

export interface ProtectedRamApp {
  id: string;
  name: string;
  category: BoostProtectionCategory;
  reasonBeginner: string;
  reasonAdvanced: string;
  canOverrideIndividually: boolean;
}

export const PROTECTED_RAM_APPS: ProtectedRamApp[] = [
  {
    id: 'role.launcher.default',
    name: 'Pantalla de inicio y gestos (cualquier launcher)',
    category: 'launcher',
    reasonBeginner: 'Protege tu pantalla principal y gestos como doble toque para apagar (por ejemplo, Nova Launcher u otro launcher instalado).',
    reasonAdvanced: 'Detectado dinámicamente por CATEGORY_HOME (predeterminado e instalados), sin lista fija de paquetes.',
    canOverrideIndividually: true,
  },
  {
    id: 'role.accessibility.active',
    name: 'Servicios de accesibilidad habilitados (cualquier app)',
    category: 'accesibilidad',
    reasonBeginner: 'Evita apagar servicios activos como doble toque para bloquear o autocompletado (por ejemplo, Nova Launcher o Bitwarden).',
    reasonAdvanced: 'ENABLED_ACCESSIBILITY_SERVICES / AccessibilityManager: cerrarlos deja el interruptor activo pero el servicio muerto.',
    canOverrideIndividually: true,
  },
  {
    id: 'role.device_admin.active',
    name: 'Administradores de dispositivo activos',
    category: 'admin',
    reasonBeginner: 'Cuida apps con permiso para bloquear la pantalla o proteger el equipo.',
    reasonAdvanced: 'Detectado dinámicamente en DevicePolicyManager.activeAdmins.',
    canOverrideIndividually: true,
  },
  {
    id: 'role.ime.active',
    name: 'Teclado activo (IME)',
    category: 'teclado',
    reasonBeginner: 'Mantiene disponible tu teclado para escribir sin cortes.',
    reasonAdvanced: 'Detectado dinámicamente en DEFAULT_INPUT_METHOD / InputMethodManager.',
    canOverrideIndividually: true,
  },
  {
    id: 'moe.shizuku.privileged.api',
    name: 'Shizuku y Dhizuku',
    category: 'shizuku',
    reasonBeginner: 'Permite aplicar y deshacer ajustes del teléfono.',
    reasonAdvanced: 'Puente UID 2000 necesario para revertir cambios.',
    canOverrideIndividually: false,
  },
  {
    id: 'com.atlascore.android',
    name: 'Atlas Core',
    category: 'sistema',
    reasonBeginner: 'Es esta misma app.',
    reasonAdvanced: 'Proceso propio (nunca se autocierra).',
    canOverrideIndividually: false,
  },
  {
    id: 'role.vpn.active',
    name: 'Conexión privada o filtro de red activo (VPN)',
    category: 'vpn',
    reasonBeginner: 'Evita cortar tu protección de red o conexión privada.',
    reasonAdvanced: 'TRANSPORT_VPN activo + VpnService / dumpsys connectivity.',
    canOverrideIndividually: true,
  },
  {
    id: 'role.banking',
    name: 'Bancos y pagos',
    category: 'banco',
    reasonBeginner: 'Cuida tus apps bancarias para no perder sesiones abiertas.',
    reasonAdvanced: 'Apps financieras protegidas en todos los niveles.',
    canOverrideIndividually: true,
  },
  {
    id: 'role.call_alarm',
    name: 'Llamadas, reloj y alarmas',
    category: 'llamadas_alarmas',
    reasonBeginner: 'Evita interrumpir llamadas en curso o apagar alarmas importantes.',
    reasonAdvanced: 'Rol Telecom / InCallService / ACTION_DIAL / AlarmClock.',
    canOverrideIndividually: false,
  },
  {
    id: 'role.messaging.default',
    name: 'SMS predeterminado y mensajería principal',
    category: 'mensajeria',
    reasonBeginner: 'Cuida tus chats y SMS predeterminados para no perder avisos importantes.',
    reasonAdvanced: 'Telephony.Sms.getDefaultSmsPackage + mensajería principal.',
    canOverrideIndividually: true,
  },
  {
    id: 'role.system.core',
    name: 'Controles del sistema y barra superior',
    category: 'sistema',
    reasonBeginner: 'Mantiene viva la pantalla y los botones del teléfono.',
    reasonAdvanced: 'Núcleo Android / SystemUI no cerrable.',
    canOverrideIndividually: false,
  },
];

export const ACCESSIBILITY_RECOVERY_STEPS_BEGINNER: string[] = [
  '1. Abre Ajustes → Accesibilidad → Apps instaladas (o Servicios instalados) y busca tu pantalla de inicio o app afectada (por ejemplo, Nova Launcher o Bitwarden).',
  '2. Aunque ya aparezca encendido, apágalo y vuélvelo a encender para intentar reactivar el servicio.',
  '3. Abre esa app para que vuelva a cargar sus gestos, bloqueo por doble toque o autocompletado.',
  '4. Revisa Batería → Lanzamiento de apps y déjala en modo manual / «Sin restricciones».',
  '5. Si sigue sin responder (ocurre en algunos MagicOS), reinicia el teléfono: tras el reinicio el servicio vuelve a enlazar.',
];

// Alias backward-compatible
export const NOVA_RECOVERY_STEPS_BEGINNER: string[] = ACCESSIBILITY_RECOVERY_STEPS_BEGINNER;

export interface RoleProtectionSnapshot {
  defaultLauncherPackage?: string | null;
  installedLauncherPackages?: string[];
  enabledAccessibilityPackages?: string[];
  activeDeviceAdminPackages?: string[];
  activeImePackages?: string[];
  activeVpnPackages?: string[];
  vpnCandidatePackages?: string[];
  activeCallOrAlarmPackages?: string[];
  ongoingCallActive?: boolean;
  bankingPackages?: string[];
  messagingPackages?: string[];
}

export function classifyBoostTargetByRole(
  packageName: string,
  level: RamCleanerLevel,
  snapshot: RoleProtectionSnapshot,
  unlockedPackages: string[] = [],
  selfPackageName: string = 'com.atlascore.android',
): { shouldAttemptStop: boolean; reason: string | null; category: BoostProtectionCategory | null } {
  const pkg = packageName.trim();
  const lower = pkg.toLowerCase();
  const coreLocked =
    lower === selfPackageName.toLowerCase() ||
    lower === 'android' ||
    lower === 'com.android.systemui' ||
    lower === 'com.android.phone' ||
    lower === 'com.android.server.telecom' ||
    lower === 'moe.shizuku.privileged.api' ||
    lower === 'com.rosan.dhizuku';

  if (coreLocked) {
    return { shouldAttemptStop: false, reason: 'Rol esencial o puente Shizuku/Atlas (no desbloqueable)', category: 'sistema' };
  }
  const unlocked = new Set(unlockedPackages.map((p) => p.toLowerCase()));
  if (unlocked.has(lower) && !snapshot.ongoingCallActive) {
    return { shouldAttemptStop: true, reason: null, category: null };
  }
  const inSet = (list?: string[]) => (list ?? []).some((p) => p.toLowerCase() === lower);

  if (inSet(snapshot.activeCallOrAlarmPackages)) {
    return { shouldAttemptStop: false, reason: 'Llamada/marcador/alarma detectados por rol', category: 'llamadas_alarmas' };
  }
  if (snapshot.defaultLauncherPackage?.toLowerCase() === lower || inSet(snapshot.installedLauncherPackages)) {
    return { shouldAttemptStop: false, reason: 'Launcher detectado dinámicamente (CATEGORY_HOME)', category: 'launcher' };
  }
  if (inSet(snapshot.enabledAccessibilityPackages)) {
    return { shouldAttemptStop: false, reason: 'Servicio de accesibilidad habilitado', category: 'accesibilidad' };
  }
  if (inSet(snapshot.activeDeviceAdminPackages)) {
    return { shouldAttemptStop: false, reason: 'Administrador de dispositivo activo', category: 'admin' };
  }
  if (inSet(snapshot.activeImePackages)) {
    return { shouldAttemptStop: false, reason: 'Teclado IME activo', category: 'teclado' };
  }
  if (inSet(snapshot.activeVpnPackages) || inSet(snapshot.vpnCandidatePackages)) {
    return { shouldAttemptStop: false, reason: 'VPN activa o candidata VpnService', category: 'vpn' };
  }
  if (inSet(snapshot.bankingPackages)) {
    return { shouldAttemptStop: false, reason: 'App bancaria protegida', category: 'banco' };
  }
  if (level !== 'fuerte' && inSet(snapshot.messagingPackages)) {
    return { shouldAttemptStop: false, reason: 'SMS predeterminado / mensajería protegida', category: 'mensajeria' };
  }
  return { shouldAttemptStop: true, reason: null, category: null };
}

export function buildPerAppOverrideWarning(app: ProtectedRamApp): string {
  const detail =
    app.category === 'launcher'
      ? 'Forzar el cierre de tu pantalla de inicio puede detener gestos (como doble toque para apagar) aunque el interruptor siga encendido.'
      : app.category === 'accesibilidad'
        ? 'Forzar el cierre de una app con accesibilidad habilitada puede dejar el servicio muerto en segundo plano aunque siga marcado como activo.'
        : app.category === 'admin'
          ? 'Forzar el cierre de un administrador de dispositivo activo puede afectar el bloqueo o seguridad de pantalla.'
          : app.category === 'teclado'
            ? 'Forzar el cierre de tu teclado activo puede impedir escribir hasta que Android lo recargue.'
            : app.category === 'vpn'
              ? 'Forzar el cierre de tu VPN o filtro de red puede dejarte sin conexión o sin protección.'
              : app.reasonBeginner;
  return `${detail} Advertencia: en algunos teléfonos (como MagicOS/Android) puede requerir reiniciar el teléfono para recuperar gestos o accesibilidad.`;
}

export interface RamBoostAppPreview {
  packageName: string;
  label: string;
  isSystem: boolean;
  reason: string;
}

export interface RamCleanResult {
  level: RamCleanerLevel;
  freedGb: number;
  closedCount: number;
  protectedSkippedCount: number;
  thermalBlocked: boolean;
  batteryBlocked: boolean;
  isWebPreviewOnly: boolean;
  closedPreview: RamBoostAppPreview[];
  protectedPreview: RamBoostAppPreview[];
  nonClosablePreview: RamBoostAppPreview[];
  skipKillAllApplied: boolean;
  message: string;
}

export function evaluateRamCleanGuards(
  tempC: number | null,
  batteryPct: number | null,
  charging: boolean | null,
  level: RamCleanerLevel,
): { blocked: boolean; reason: string | null } {
  // En Máxima el usuario decide tras doble confirmación (sin bloqueo automático térmico/batería).
  if (level === 'maxima') {
    return { blocked: false, reason: null };
  }
  if (tempC !== null && tempC >= 42) {
    return { blocked: true, reason: `Temperatura crítica (${tempC} °C). Niveles Suave/Fuerte pausados por seguridad térmica.` };
  }
  if (batteryPct !== null && batteryPct <= 15 && charging !== true) {
    return { blocked: true, reason: `Batería muy baja (${batteryPct}%) sin carga. Conecta el cargador antes de ejecutar ${level}.` };
  }
  return { blocked: false, reason: null };
}

export function getProtectedAppsForBoost(unlockedIds: string[] = []): ProtectedRamApp[] {
  const unlocked = new Set(unlockedIds);
  return PROTECTED_RAM_APPS.filter((item) => !item.canOverrideIndividually || !unlocked.has(item.id));
}

export function executeRamCleanup(
  level: RamCleanerLevel,
  _currentRamUsedGb: number | null,
  _ramTotalGb: number | null,
  tempC: number | null,
  batteryPct: number | null,
  charging: boolean | null,
  confirmedRisk: boolean,
  includeGamesInMaxima: boolean = false,
  unlockedProtectedIds: string[] = [],
): RamCleanResult {
  const guard = evaluateRamCleanGuards(tempC, batteryPct, charging, level);
  if (guard.blocked) {
    return {
      level,
      freedGb: 0,
      closedCount: 0,
      protectedSkippedCount: PROTECTED_RAM_APPS.length,
      thermalBlocked: true,
      batteryBlocked: false,
      isWebPreviewOnly: true,
      closedPreview: [],
      protectedPreview: [],
      nonClosablePreview: [],
      skipKillAllApplied: true,
      message: guard.reason ?? 'Bloqueado por guardas de seguridad.',
    };
  }

  if (!confirmedRisk) {
    return {
      level,
      freedGb: 0,
      closedCount: 0,
      protectedSkippedCount: PROTECTED_RAM_APPS.length,
      thermalBlocked: false,
      batteryBlocked: false,
      isWebPreviewOnly: true,
      closedPreview: [],
      protectedPreview: [],
      nonClosablePreview: [],
      skipKillAllApplied: true,
      message:
        level === 'maxima'
          ? 'El nivel Máxima mantiene protegidas tus apps esenciales (launcher, accesibilidad, teclado, Shizuku, VPN, bancos y alarmas) y requiere doble confirmación explícita.'
          : 'Confirmación explícita requerida: no se cerró ninguna app.',
    };
  }

  const protectedList = getProtectedAppsForBoost(unlockedProtectedIds);
  const protectedPreview: RamBoostAppPreview[] = protectedList.map((app) => ({
    packageName: app.id,
    label: app.name,
    isSystem: app.category === 'sistema' || app.category === 'llamadas_alarmas',
    reason: app.reasonBeginner,
  }));

  const closedPreview: RamBoostAppPreview[] =
    level === 'suave'
      ? [
          { packageName: 'usuario.segundo_plano', label: 'Apps inactivas no protegidas (en APK)', isSystem: false, reason: 'Cierre en segundo plano respetando protegidas' },
        ]
      : level === 'fuerte'
        ? [
            { packageName: 'usuario.no_esencial', label: 'Apps de usuario no protegidas (en APK)', isSystem: false, reason: 'force-stop vía Shizuku o API estándar (sin `am kill-all` ciego)' },
            { packageName: 'sistema.cache', label: 'Caché interna del sistema (en APK)', isSystem: true, reason: 'pm trim-caches 256M internal' },
          ]
        : [
            { packageName: 'usuario.todas_no_protegidas', label: 'Apps de usuario no protegidas (en APK)', isSystem: false, reason: 'force-stop vía Shizuku (protege launcher y accesibilidad)' },
            { packageName: 'sistema.cerrables', label: 'Apps de sistema no persistentes ni protegidas (en APK)', isSystem: true, reason: 'force-stop vía Shizuku + pm trim-caches 512M (omite `am kill-all` si hay servicios críticos)' },
            ...(includeGamesInMaxima
              ? [{ packageName: 'juegos.abiertos', label: 'Juegos abiertos (en APK, sin inyección)', isSystem: false, reason: 'Solo cierre de proceso normal; cero inyección' }]
              : []),
          ];

  const nonClosablePreview: RamBoostAppPreview[] = [
    ...(level !== 'maxima'
      ? [{ packageName: 'sistema.base', label: 'Apps de sistema', isSystem: true, reason: 'Solo se intentan en nivel Máxima' }]
      : [{ packageName: 'sistema.persistentes', label: 'Servicios persistentes del teléfono', isSystem: true, reason: 'Android los reinicia automáticamente' }]),
    ...(!(level === 'maxima' && includeGamesInMaxima)
      ? [{ packageName: 'juegos.detectados', label: 'Juegos detectados', isSystem: false, reason: 'Excluidos por defecto (nunca se inyecta en juegos)' }]
      : []),
  ];

  const levelLabel = level === 'suave' ? 'Suave' : level === 'fuerte' ? 'Fuerte' : 'Máxima';

  return {
    level,
    freedGb: 0,
    closedCount: 0,
    protectedSkippedCount: protectedPreview.length,
    thermalBlocked: false,
    batteryBlocked: false,
    isWebPreviewOnly: true,
    closedPreview,
    protectedPreview,
    nonClosablePreview,
    skipKillAllApplied: true,
    message: `Vista previa [${levelLabel}]: el navegador no cierra apps Android ni mide RAM real. En la app Android se comprueba después si tu pantalla de inicio y tus servicios de accesibilidad siguen activos.`,
  };
}
