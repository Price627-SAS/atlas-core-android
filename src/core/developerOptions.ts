import { RiskLevel } from '../types/atlas';

export type DevOptionCategory =
  | 'Animaciones'
  | 'Depuración'
  | 'Red'
  | 'Renderizado'
  | 'Entrada'
  | 'Audio'
  | 'Energía'
  | 'Pantalla'
  | 'Diagnóstico';

export const DEV_OPTION_CATEGORIES: DevOptionCategory[] = [
  'Animaciones',
  'Depuración',
  'Red',
  'Renderizado',
  'Entrada',
  'Audio',
  'Energía',
  'Pantalla',
  'Diagnóstico',
];

export type DevOptionRequirement =
  | 'Solo lectura / Ajustes'
  | 'Shizuku o WRITE_SECURE_SETTINGS'
  | 'Shizuku UID 2000'
  | 'Solo Ajustes de Android';

export interface DeveloperOptionSpec {
  id: string;
  category: DevOptionCategory;
  title: string;
  plainDescription: string;
  normalValue: string;
  optimalValue: string;
  normalLabel: string;
  optimalLabel: string;
  risk: RiskLevel;
  riskNote: string;
  requirement: DevOptionRequirement;
  minApi: number;
  readCommand?: string;
  writeCommandPrefix?: string;
  doubleConfirmRecommended?: boolean;
}

export const DEVELOPER_OPTIONS_REGISTRY: DeveloperOptionSpec[] = [
  // 1. Animaciones
  {
    id: 'dev.anim_window',
    category: 'Animaciones',
    title: 'Escala de animación de ventana',
    plainDescription: 'Velocidad con la que se abren y cierran las ventanas.',
    normalValue: '1.0',
    optimalValue: '0.2',
    normalLabel: '1.0x (Normal)',
    optimalLabel: '0.2x (Ágil recomendado)',
    risk: 'Seguro',
    riskNote: 'Totalmente reversible en cualquier momento.',
    requirement: 'Shizuku o WRITE_SECURE_SETTINGS',
    minApi: 29,
    readCommand: 'settings get global window_animation_scale',
    writeCommandPrefix: 'settings put global window_animation_scale',
  },
  {
    id: 'dev.anim_transition',
    category: 'Animaciones',
    title: 'Escala de animación de transición',
    plainDescription: 'Duración del cambio al pasar de una pantalla a otra.',
    normalValue: '1.0',
    optimalValue: '0.2',
    normalLabel: '1.0x (Normal)',
    optimalLabel: '0.2x (Ágil recomendado)',
    risk: 'Seguro',
    riskNote: 'Totalmente reversible.',
    requirement: 'Shizuku o WRITE_SECURE_SETTINGS',
    minApi: 29,
    readCommand: 'settings get global transition_animation_scale',
    writeCommandPrefix: 'settings put global transition_animation_scale',
  },
  {
    id: 'dev.anim_animator',
    category: 'Animaciones',
    title: 'Escala de duración de animador',
    plainDescription: 'Ritmo de barras de progreso y efectos de botones.',
    normalValue: '1.0',
    optimalValue: '0.2',
    normalLabel: '1.0x (Normal)',
    optimalLabel: '0.2x (Ágil recomendado)',
    risk: 'Seguro',
    riskNote: 'En 0.0x algunas apps pueden omitir transiciones visuales.',
    requirement: 'Shizuku o WRITE_SECURE_SETTINGS',
    minApi: 29,
    readCommand: 'settings get global animator_duration_scale',
    writeCommandPrefix: 'settings put global animator_duration_scale',
  },
  // 2. Depuración
  {
    id: 'dev.adb_state',
    category: 'Depuración',
    title: 'Estado de depuración USB (ADB)',
    plainDescription: 'Muestra si la depuración por USB está activa en este teléfono.',
    normalValue: '0',
    optimalValue: '0',
    normalLabel: 'Desactivada (recomendada fuera de pruebas)',
    optimalLabel: 'Abrir Ajustes de desarrollador',
    risk: 'Normal',
    riskNote: 'Por seguridad, Android exige activar o desactivar ADB manualmente desde Ajustes.',
    requirement: 'Solo Ajustes de Android',
    minApi: 29,
    readCommand: 'settings get global adb_enabled',
  },
  {
    id: 'dev.stay_on_plugged',
    category: 'Depuración',
    title: 'Pantalla activa al cargar',
    plainDescription: 'Evita que la pantalla se apague mientras está conectada por USB/AC.',
    normalValue: '0',
    optimalValue: '3',
    normalLabel: 'Apagar normal (0)',
    optimalLabel: 'Activa en AC/USB (3)',
    risk: 'Normal',
    riskNote: 'En pantallas OLED mantener imagen fija mucho tiempo puede aumentar desgaste.',
    requirement: 'Shizuku UID 2000',
    minApi: 29,
    readCommand: 'settings get global stay_on_while_plugged_in',
    writeCommandPrefix: 'settings put global stay_on_while_plugged_in',
  },
  // 3. Red
  {
    id: 'dev.wifi_throttle',
    category: 'Red',
    title: 'Limitación de búsqueda Wi-Fi',
    plainDescription: 'Limita la frecuencia con que las apps escanean redes Wi-Fi en segundo plano.',
    normalValue: '1',
    optimalValue: '1',
    normalLabel: 'Activa (ahorro de batería)',
    optimalLabel: '0 (Máxima frecuencia en pruebas)',
    risk: 'Seguro',
    riskNote: 'Desactivarla aumenta escaneos Wi-Fi en fondo y consumo leve de batería.',
    requirement: 'Shizuku UID 2000',
    minApi: 29,
    readCommand: 'settings get global wifi_scan_throttle_enabled',
    writeCommandPrefix: 'settings put global wifi_scan_throttle_enabled',
  },
  {
    id: 'dev.private_dns',
    category: 'Red',
    title: 'Modo de DNS privado',
    plainDescription: 'Controla si el cifrado DNS sobre TLS está desactivado, automático o fijo.',
    normalValue: 'opportunistic',
    optimalValue: 'opportunistic',
    normalLabel: 'Automático (opportunistic)',
    optimalLabel: 'Automático (recomendado)',
    risk: 'Avanzado',
    riskNote: 'Cambiar a hostname o apagar DNS puede afectar redes públicas o captivas.',
    requirement: 'Shizuku UID 2000',
    minApi: 29,
    readCommand: 'settings get global private_dns_mode',
    writeCommandPrefix: 'settings put global private_dns_mode',
    doubleConfirmRecommended: true,
  },
  // 4. Renderizado
  {
    id: 'dev.hwui_renderer',
    category: 'Renderizado',
    title: 'Motor de renderizado 2D (HWUI)',
    plainDescription: 'Elige entre OpenGL ES (SkiaGL), Vulkan o ANGLE según soporte real.',
    normalValue: 'skiagl',
    optimalValue: 'skiavk',
    normalLabel: 'OpenGL ES (skiagl)',
    optimalLabel: 'Vulkan (skiavk)',
    risk: 'Avanzado',
    riskNote: 'En algunos fabricantes un motor distinto puede causar parpadeos hasta revertir o reiniciar la app.',
    requirement: 'Shizuku UID 2000',
    minApi: 29,
    readCommand: 'getprop debug.hwui.renderer',
    writeCommandPrefix: 'setprop debug.hwui.renderer',
    doubleConfirmRecommended: true,
  },
  {
    id: 'dev.window_blurs',
    category: 'Renderizado',
    title: 'Desactivar desenfoques de ventana',
    plainDescription: 'Apaga transparencias y desenfoque de fondo para reducir carga de GPU en UI.',
    normalValue: '0',
    optimalValue: '1',
    normalLabel: 'Desenfoques activos (0)',
    optimalLabel: 'Sin desenfoques (1 · más ligero)',
    risk: 'Seguro',
    riskNote: 'Solo cambia estética de fondos translúcidos en Android 12+.',
    requirement: 'Shizuku UID 2000',
    minApi: 31,
    readCommand: 'settings get global disable_window_blurs',
    writeCommandPrefix: 'settings put global disable_window_blurs',
  },
  // 5. Entrada
  {
    id: 'dev.show_touches',
    category: 'Entrada',
    title: 'Mostrar toques en pantalla',
    plainDescription: 'Muestra un punto visual cada vez que tocas la pantalla.',
    normalValue: '0',
    optimalValue: '1',
    normalLabel: 'Oculto (0)',
    optimalLabel: 'Visible (1 · útil al grabar)',
    risk: 'Seguro',
    riskNote: 'Visual únicamente; sin riesgo.',
    requirement: 'Shizuku o WRITE_SECURE_SETTINGS',
    minApi: 29,
    readCommand: 'settings get system show_touches',
    writeCommandPrefix: 'settings put system show_touches',
  },
  {
    id: 'dev.pointer_location',
    category: 'Entrada',
    title: 'Ubicación del puntero',
    plainDescription: 'Muestra barra superior con coordenadas X/Y y trazos táctiles en tiempo real.',
    normalValue: '0',
    optimalValue: '0',
    normalLabel: 'Desactivado (0)',
    optimalLabel: 'Activar para diagnóstico táctil (1)',
    risk: 'Seguro',
    riskNote: 'Cubre la parte superior de la pantalla mientras esté activo.',
    requirement: 'Shizuku UID 2000',
    minApi: 29,
    readCommand: 'settings get system pointer_location',
    writeCommandPrefix: 'settings put system pointer_location',
  },
  // 6. Audio
  {
    id: 'dev.audio_effects',
    category: 'Audio',
    title: 'Efectos y latencia de salida de audio',
    plainDescription: 'Inspecciona hardware real de cancelación de ruido (NS/AEC/AGC) y salidas activas.',
    normalValue: 'hardware',
    optimalValue: 'hardware',
    normalLabel: 'Inspección de hardware',
    optimalLabel: 'Ajustes de desarrollador (Audio HD/BT)',
    risk: 'Seguro',
    riskNote: 'El códec Bluetooth y audio absoluto requieren cambiarse en Ajustes del sistema por seguridad.',
    requirement: 'Solo lectura / Ajustes',
    minApi: 29,
  },
  // 7. Energía
  {
    id: 'dev.cached_freezer',
    category: 'Energía',
    title: 'Suspensión de apps en caché',
    plainDescription: 'Congela procesos en segundo plano para reducir consumo de CPU y batería.',
    normalValue: 'device_default',
    optimalValue: 'enabled',
    normalLabel: 'Por defecto del equipo',
    optimalLabel: 'Activo (enabled · recomendado)',
    risk: 'Normal',
    riskNote: 'Recomendado en Android 11+; puede volver a device_default al instante.',
    requirement: 'Shizuku UID 2000',
    minApi: 30,
    readCommand: 'settings get global cached_apps_freezer',
    writeCommandPrefix: 'settings put global cached_apps_freezer',
  },
  {
    id: 'dev.adaptive_battery',
    category: 'Energía',
    title: 'Batería adaptativa del sistema',
    plainDescription: 'Limita el consumo en segundo plano de aplicaciones poco usadas.',
    normalValue: '1',
    optimalValue: '1',
    normalLabel: 'Activada (1)',
    optimalLabel: 'Activada (1 · recomendado)',
    risk: 'Seguro',
    riskNote: 'Ajuste nativo reversible.',
    requirement: 'Shizuku UID 2000',
    minApi: 29,
    readCommand: 'settings get global adaptive_battery_management_enabled',
    writeCommandPrefix: 'settings put global adaptive_battery_management_enabled',
  },
  {
    id: 'dev.fixed_perf',
    category: 'Energía',
    title: 'Modo rendimiento sostenido (power HAL)',
    plainDescription: 'Solicita relojes de CPU/GPU estables cuando la temperatura es segura.',
    normalValue: 'false',
    optimalValue: 'true',
    normalLabel: 'Automático (false)',
    optimalLabel: 'Sostenido (true · juegos)',
    risk: 'Avanzado',
    riskNote: 'Eleva consumo energético y temperatura; no usar con equipo caliente.',
    requirement: 'Shizuku UID 2000',
    minApi: 30,
    writeCommandPrefix: 'cmd power set-fixed-performance-mode-enabled',
    doubleConfirmRecommended: true,
  },
  // 8. Pantalla
  {
    id: 'dev.peak_refresh_rate',
    category: 'Pantalla',
    title: 'Frecuencia máxima de refresco',
    plainDescription: 'Fija el techo de Hz del panel (60 / 90 / 120 Hz según pantalla compatible).',
    normalValue: '60',
    optimalValue: '120',
    normalLabel: '60 Hz (Ahorro)',
    optimalLabel: '120 Hz / Máximo soportado',
    risk: 'Normal',
    riskNote: 'Mayor refresco consume algo más de batería; en paneles LTPO el OEM controla mínimos.',
    requirement: 'Shizuku o WRITE_SECURE_SETTINGS',
    minApi: 29,
    readCommand: 'settings get system peak_refresh_rate',
    writeCommandPrefix: 'settings put system peak_refresh_rate',
  },
  {
    id: 'dev.force_rtl',
    category: 'Pantalla',
    title: 'Forzar diseño derecha a izquierda (RTL)',
    plainDescription: 'Invierte la alineación de interfaces para pruebas de accesibilidad.',
    normalValue: '0',
    optimalValue: '0',
    normalLabel: 'Normal (0)',
    optimalLabel: 'Activar prueba RTL (1)',
    risk: 'Normal',
    riskNote: 'Invierte botones y menús de todas las apps hasta revertirlo a 0.',
    requirement: 'Shizuku UID 2000',
    minApi: 29,
    readCommand: 'settings get global debug.force_rtl',
    writeCommandPrefix: 'settings put global debug.force_rtl',
  },
  // 9. Diagnóstico
  {
    id: 'dev.running_services',
    category: 'Diagnóstico',
    title: 'Servicios en ejecución (Android)',
    plainDescription: 'Visor real de RAM (Sistema / Apps / Libre) y servicios en la app Android. En Honor/MagicOS el acceso del sistema abre «Todas las aplicaciones».',
    normalValue: 'intent',
    optimalValue: 'intent',
    normalLabel: 'Solo inspección',
    optimalLabel: 'Ver Servicios y RAM (detalle)',
    risk: 'Seguro',
    riskNote: 'Acceso directo seguro; si el fabricante oculta la ruta abre Opciones de desarrollador.',
    requirement: 'Solo Ajustes de Android',
    minApi: 29,
  },
];

export interface HwuiRendererOption {
  id: 'default' | 'skiagl' | 'skiavk' | 'angle';
  label: string;
  propValue: string | null;
  description: string;
  requirementNote: string;
}

export const HWUI_RENDERER_OPTIONS: HwuiRendererOption[] = [
  {
    id: 'default',
    label: 'Predeterminado del sistema',
    propValue: null,
    description: 'Usa el motor asignado por el fabricante del teléfono.',
    requirementNote: 'Estándar de fábrica',
  },
  {
    id: 'skiagl',
    label: 'OpenGL ES (SkiaGL)',
    propValue: 'skiagl',
    description: 'Renderizado 2D clásico sobre OpenGL ES; máxima compatibilidad en apps.',
    requirementNote: 'Shizuku UID 2000 (Android 10+)',
  },
  {
    id: 'skiavk',
    label: 'Vulkan (SkiaVK)',
    propValue: 'skiavk',
    description: 'Usa Vulkan para aceleración 2D/UI en hardware compatible.',
    requirementNote: 'Shizuku UID 2000 + GPU Vulkan',
  },
  {
    id: 'angle',
    label: 'ANGLE (OpenGL sobre Vulkan)',
    propValue: 'angle',
    description: 'Capa de traducción OpenGL ES sobre Vulkan (solo equipos con ANGLE/Android 14+).',
    requirementNote: 'Shizuku UID 2000 + Android 14+ / paquete ANGLE',
  },
];

export interface WebGpuProbeResult {
  rendererText: string;
  vendorText: string;
  gpuFamily: string;
  webglVersion: string;
  webgpuSupported: boolean;
  proprietaryDriverNotice: string;
}

export function classifyGpuFamilyFromRenderer(text: string): string {
  const lower = text.toLowerCase();
  if (/adreno|qualcomm|qcom/.test(lower)) return 'Qualcomm Adreno';
  if (/xclipse|samsung|exynos/.test(lower)) return 'Samsung Xclipse / Mali';
  if (/immortalis/.test(lower)) return 'ARM Immortalis';
  if (/mali|mediatek|dimensity|kirin/.test(lower)) return 'ARM Mali (MediaTek / SoC)';
  if (/powervr|img|rogue/.test(lower)) return 'Imagination PowerVR';
  if (/apple/.test(lower)) return 'Apple GPU';
  if (/nvidia|geforce|rtx|gtx/.test(lower)) return 'NVIDIA';
  if (/intel|iris|uhd/.test(lower)) return 'Intel Graphics';
  if (/amd|radeon/.test(lower)) return 'AMD Radeon';
  if (/angle|swiftshader/.test(lower)) return 'ANGLE / Renderizador del navegador';
  return 'GPU integrada detectada por WebGL';
}

export function probeBrowserGpuHonest(): WebGpuProbeResult {
  let rendererText = 'No expuesto por el navegador';
  let vendorText = 'No expuesto';
  let webglVersion = 'No disponible';

  try {
    const canvas = document.createElement('canvas');
    const gl = canvas.getContext('webgl2') || canvas.getContext('webgl');
    if (gl) {
      webglVersion = gl.getParameter(gl.VERSION) ? String(gl.getParameter(gl.VERSION)) : 'WebGL activo';
      const dbg = gl.getExtension('WEBGL_debug_renderer_info');
      if (dbg) {
        const unmaskedRenderer = gl.getParameter(dbg.UNMASKED_RENDERER_WEBGL);
        const unmaskedVendor = gl.getParameter(dbg.UNMASKED_VENDOR_WEBGL);
        if (unmaskedRenderer) rendererText = String(unmaskedRenderer);
        if (unmaskedVendor) vendorText = String(unmaskedVendor);
      } else {
        const basicRenderer = gl.getParameter(gl.RENDERER);
        const basicVendor = gl.getParameter(gl.VENDOR);
        if (basicRenderer) rendererText = String(basicRenderer);
        if (basicVendor) vendorText = String(basicVendor);
      }
    }
  } catch {
    // WebGL blocked or unavailable
  }

  const gpuFamily = classifyGpuFamilyFromRenderer(`${vendorText} ${rendererText}`);
  const webgpuSupported = typeof navigator !== 'undefined' && 'gpu' in navigator;

  return {
    rendererText,
    vendorText,
    gpuFamily,
    webglVersion,
    webgpuSupported,
    proprietaryDriverNotice:
      `Los controladores nativos de ${gpuFamily} en Android son binarios propietarios firmados en /vendor. ` +
      'Ninguna app sin root ni gestor de sistema puede instalar o sustituir drivers GPU directamente; las actualizaciones reales llegan por OTA del fabricante o Google Play System. ' +
      'Alternativa segura real en Android: alternar el motor de renderizado 2D (Predeterminado / SkiaGL / Vulkan / ANGLE) vía Shizuku o abrir Opciones de desarrollador → Preferencias del controlador gráfico.',
  };
}

export interface AuditedAppPermissionItem {
  id: string;
  permissionName: string;
  title: string;
  reason: string;
  whenRequested: string;
  settingsRoute: string;
  requiredByFeature: string;
}

export const AUDITED_ANDROID_PERMISSIONS: AuditedAppPermissionItem[] = [
  {
    id: 'perm.battery',
    permissionName: 'REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
    title: 'Batería sin restricciones',
    reason: 'Evita que Android o la capa del fabricante cierre Atlas Core mientras mantiene sesiones activas o restaura cambios al salir.',
    whenRequested: 'Solo cuando pulsas «Sin restricciones» en Ajustes o Módulos.',
    settingsRoute: 'ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (package:)',
    requiredByFeature: 'Estabilidad en segundo plano y reversión al salir de perfil/juego',
  },
  {
    id: 'perm.notifications',
    permissionName: 'POST_NOTIFICATIONS (Android 13+)',
    title: 'Notificaciones de estado y reversión',
    reason: 'Permite avisarte cuando hay una guarda térmica activa o cuando puedes revertir una sesión.',
    whenRequested: 'Al activar alertas de sesión o protección térmica.',
    settingsRoute: 'Ajustes de notificaciones de Atlas Core',
    requiredByFeature: 'Avisos de guarda térmica y progreso de limpieza',
  },
  {
    id: 'perm.overlay',
    permissionName: 'SYSTEM_ALERT_WINDOW',
    title: 'Mostrar sobre otras apps (opcional)',
    reason: 'Solo necesario si decides activar el pequeño panel flotante o mira sobre juegos.',
    whenRequested: 'Únicamente cuando activas el panel flotante en Pantalla o Juegos.',
    settingsRoute: 'Settings.ACTION_MANAGE_OVERLAY_PERMISSION',
    requiredByFeature: 'Panel flotante durante partidas',
  },
  {
    id: 'perm.accessibility',
    permissionName: 'BIND_ACCESSIBILITY_SERVICE (opcional)',
    title: 'Detección de juego activo (sin leer contenido)',
    reason: 'Detecta únicamente qué paquete de app pasa a primer plano para aplicar tu perfil de juego (canRetrieveWindowContent=false).',
    whenRequested: 'Únicamente si activas detección automática en Juegos.',
    settingsRoute: 'Settings.ACTION_ACCESSIBILITY_SETTINGS',
    requiredByFeature: 'Modo juego automático sin lectura de pantalla',
  },
  {
    id: 'perm.shizuku',
    permissionName: 'moe.shizuku.manager.permission.API_V23 (opcional)',
    title: 'Puente Shizuku UID 2000',
    reason: 'Ejecuta únicamente comandos aprobados en Allowlist (animaciones, Hz, DNS, Game Intervention, fstrim, HWUI) sin root.',
    whenRequested: 'Cuando conectas o autorizas Shizuku manualmente.',
    settingsRoute: 'Aplicación Shizuku → Autorizar Atlas Core',
    requiredByFeature: 'Ajustes avanzados del sistema sin root',
  },
  {
    id: 'perm.usage',
    permissionName: 'PACKAGE_USAGE_STATS (opcional)',
    title: 'Acceso a estadísticas de uso',
    reason: 'Opcional para comprobar buckets de espera y diagnóstico real de aplicaciones.',
    whenRequested: 'Solo si consultas auditoría avanzada en Android.',
    settingsRoute: 'Settings.ACTION_USAGE_ACCESS_SETTINGS',
    requiredByFeature: 'Auditoría de apps y tiempo de uso',
  },
];
