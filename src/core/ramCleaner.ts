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
    id: 'com.teslacoilsw.launcher',
    name: 'Pantalla de inicio y gestos (ej. Nova Launcher)',
    category: 'launcher',
    reasonBeginner: 'Protege tu pantalla principal y gestos como doble toque para apagar.',
    reasonAdvanced: 'Launcher predeterminado/instalado: cerrarlo rompe gestos en MagicOS.',
    canOverrideIndividually: true,
  },
  {
    id: 'android.accessibility.active',
    name: 'Servicios de accesibilidad activos',
    category: 'accesibilidad',
    reasonBeginner: 'Evita apagar atajos como doble toque para bloquear o lectura de pantalla.',
    reasonAdvanced: 'Servicios en ENABLED_ACCESSIBILITY_SERVICES: cerrarlos deja el interruptor activo pero el servicio muerto.',
    canOverrideIndividually: true,
  },
  {
    id: 'android.device.admin',
    name: 'Administradores de pantalla activos',
    category: 'admin',
    reasonBeginner: 'Cuida apps con permiso para bloquear la pantalla o proteger el equipo.',
    reasonAdvanced: 'DevicePolicyManager.activeAdmins.',
    canOverrideIndividually: true,
  },
  {
    id: 'android.ime.default',
    name: 'Teclado activo',
    category: 'teclado',
    reasonBeginner: 'Mantiene disponible tu teclado para escribir sin cortes.',
    reasonAdvanced: 'DEFAULT_INPUT_METHOD / InputMethodManager habilitado.',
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
    id: 'android.vpn.active',
    name: 'Conexión privada o filtro de red activo',
    category: 'vpn',
    reasonBeginner: 'Evita cortar tu protección de red o conexión privada.',
    reasonAdvanced: 'Interfaz TRANSPORT_VPN activa.',
    canOverrideIndividually: true,
  },
  {
    id: 'app.bank.main',
    name: 'Bancos y pagos',
    category: 'banco',
    reasonBeginner: 'Cuida tus apps bancarias para no perder sesiones abiertas.',
    reasonAdvanced: 'Paquetes financieros protegidos en todos los niveles.',
    canOverrideIndividually: true,
  },
  {
    id: 'android.calls.alarms',
    name: 'Llamadas, reloj y alarmas',
    category: 'llamadas_alarmas',
    reasonBeginner: 'Evita interrumpir llamadas o apagar alarmas importantes.',
    reasonAdvanced: 'Telecom, Dialer y DeskClock protegidos.',
    canOverrideIndividually: false,
  },
  {
    id: 'app.chat.whatsapp',
    name: 'Mensajería principal (WhatsApp / Telegram)',
    category: 'mensajeria',
    reasonBeginner: 'Cuida tus chats para no perder avisos importantes.',
    reasonAdvanced: 'Apps de mensajería protegidas por defecto.',
    canOverrideIndividually: true,
  },
  {
    id: 'android.system.ui',
    name: 'Controles del sistema y barra superior',
    category: 'sistema',
    reasonBeginner: 'Mantiene viva la pantalla y los botones del teléfono.',
    reasonAdvanced: 'Núcleo Android / SystemUI no cerrable.',
    canOverrideIndividually: false,
  },
];

export const NOVA_RECOVERY_STEPS_BEGINNER: string[] = [
  '1. Abre Ajustes → Accesibilidad → Apps instaladas (o Servicios instalados) → Nova Launcher.',
  '2. Aunque ya aparezca encendido, apágalo y vuélvelo a encender para que el teléfono reinicie el servicio.',
  '3. Abre Nova Launcher para que vuelva a cargar tus gestos (como doble toque para apagar pantalla).',
  '4. Revisa Batería → Lanzamiento de apps → Nova Launcher en modo manual / «Sin restricciones».',
  '5. Si usas bloqueo por administrador, revisa Seguridad → Administración del dispositivo.',
];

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
