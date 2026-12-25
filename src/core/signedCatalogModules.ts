import { StoreModuleSpec } from '../types/atlas';

export const STORE_CATEGORIES: string[] = [
  "Juegos",
  "Pantalla",
  "Rendimiento",
  "Batería",
  "Red",
  "Privacidad",
  "Limpieza/Storage",
  "Accesibilidad",
  "Automatización",
  "Seguridad",
  "Diagnóstico"
];

export const CATALOG_STORE_MODULES: StoreModuleSpec[] = [
  {
    "id": "store.magicos_gaming_unleashed",
    "version": "4.0.0",
    "title": "MagicOS / Honor Gaming Unleashed",
    "category": "Juegos",
    "description": "Perfil seguro UID 2000 para Honor/MagicOS: escalas 0.2x, peak_refresh_rate 120 Hz, desactiva escaneo Wi-Fi y aplica game_overlay compatible con fallback wm size.",
    "beginnerSummary": "Acelera las transiciones y ajusta la pantalla a 120 Hz para jugar con menos tirones en Honor.",
    "advancedDetail": "Aplica escalas 0.2x, peak_refresh_rate 120 y desactiva wifi_scan_throttle_enabled vía allowlist UID 2000.",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000",
      "Honor / MagicOS o AOSP compatible"
    ],
    "snapshotKeys": [
      "window_animation_scale",
      "transition_animation_scale",
      "animator_duration_scale",
      "peak_refresh_rate",
      "wifi_scan_throttle_enabled"
    ],
    "rollbackStrategy": "Restaurar escalas previas, Hz y escaneo Wi-Fi desde copia previa",
    "commands": [
      "settings put global window_animation_scale 0.2",
      "settings put global transition_animation_scale 0.2",
      "settings put global animator_duration_scale 0.2",
      "settings put global wifi_scan_throttle_enabled 0",
      "settings put system peak_refresh_rate 120"
    ],
    "tags": [
      "honor",
      "magicos",
      "gaming",
      "120hz"
    ],
    "actionKey": "",
    "sha256": "5a8d4ad0809bb471cc93650e9c4675cae186f3ab71c518a89e88ecaddd5a198f"
  },
  {
    "id": "store.game_dnd_priority",
    "version": "4.2.3",
    "title": "Modo Concentración en Partida",
    "category": "Juegos",
    "description": "Activa No Molestar prioritario y reduce escaneos Wi-Fi en segundo plano mientras juegas.",
    "beginnerSummary": "Evita avisos molestos y pausas de red mientras estás jugando.",
    "advancedDetail": "cmd notification set_dnd priority + wifi_scan_throttle_enabled 0 con snapshot previo.",
    "riskLevel": "Seguro",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000 o permiso No Molestar"
    ],
    "snapshotKeys": [
      "zen_mode",
      "wifi_scan_throttle_enabled"
    ],
    "rollbackStrategy": "Restaurar No Molestar y escaneo Wi-Fi originales",
    "commands": [
      "cmd notification set_dnd priority",
      "settings put global wifi_scan_throttle_enabled 0"
    ],
    "tags": [
      "juegos",
      "no molestar",
      "concentracion"
    ],
    "actionKey": "",
    "sha256": "95eb15bf1f45f93d618f4c63980d8e58281ada0debd8e9688282ac8f28c08b55"
  },
  {
    "id": "store.game_hud_overlay_pack",
    "version": "4.2.3",
    "title": "Monitor flotante en partida",
    "category": "Juegos",
    "description": "Activa o desactiva la píldora flotante en pantalla con temperatura, batería y fluidez en tiempo real.",
    "beginnerSummary": "Muestra una pequeña etiqueta discreta con temperatura y fluidez mientras juegas.",
    "advancedDetail": "Controla AtlasOverlayService (WindowManager + PixelShift anti-quemado ±2 px / 45 s).",
    "riskLevel": "Seguro",
    "requiredBridge": "Permiso mostrar sobre otras apps",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Permiso SYSTEM_ALERT_WINDOW"
    ],
    "snapshotKeys": [
      "hud.overlay_enabled"
    ],
    "rollbackStrategy": "Apagar el monitor flotante al instante",
    "commands": [],
    "tags": [
      "hud",
      "temperatura",
      "juegos",
      "flotante"
    ],
    "actionKey": "mod.toggle_hud_overlay",
    "sha256": "42f21cbc96cc0cd5921607c1089345ab880a368ebfce52582fc08b6d22037222"
  },
  {
    "id": "store.game_tactical_crosshair",
    "version": "4.2.3",
    "title": "Punto de mira central",
    "category": "Juegos",
    "description": "Superpone un punto central no táctil con desplazamiento anti-quemado para juegos de puntería.",
    "beginnerSummary": "Agrega una guía visual discreta en el centro de la pantalla sin estorbar tus toques.",
    "advancedDetail": "Ventana FLAG_NOT_TOUCHABLE con protección PixelShift OLED.",
    "riskLevel": "Seguro",
    "requiredBridge": "Permiso mostrar sobre otras apps",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Permiso SYSTEM_ALERT_WINDOW"
    ],
    "snapshotKeys": [
      "hud.crosshair_enabled"
    ],
    "rollbackStrategy": "Ocultar el punto de mira al desactivar",
    "commands": [],
    "tags": [
      "mira",
      "juegos",
      "disparo",
      "pantalla"
    ],
    "actionKey": "mod.toggle_crosshair_assist",
    "sha256": "1331b74091504ac07146aa8764242a7e90f84a2cbe9964a9f2dde3526767b49a"
  },
  {
    "id": "store.game_manager_telemetry_probe",
    "version": "4.2.3",
    "title": "Sonda real de cuadros y juego",
    "category": "Juegos",
    "description": "Lee el estado de GameManager e inicia muestreo SurfaceFlinger --timestats sin root.",
    "beginnerSummary": "Mide si tus juegos realmente están corriendo con fluidez sin adivinar.",
    "advancedDetail": "Ejecuta dumpsys game y dumpsys SurfaceFlinger --timestats -clear -enable en modo lectura.",
    "riskLevel": "Seguro",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "telemetry.timestats_probe"
    ],
    "rollbackStrategy": "Solo lectura; opcionalmente desactivar timestats al salir",
    "commands": [
      "dumpsys game",
      "dumpsys SurfaceFlinger --timestats -clear -enable"
    ],
    "tags": [
      "fps",
      "medicion",
      "juegos",
      "telemetria"
    ],
    "actionKey": "",
    "sha256": "0256304c3caf9e76ca60c7309e1448ba5f0b938f3d443a27045ff9b81b5bc4b1"
  },
  {
    "id": "store.competitive_120hz_low_latency",
    "version": "4.0.0",
    "title": "Competitive 120Hz Low-Latency",
    "category": "Pantalla",
    "description": "Animaciones instantáneas 0.0x, panel a 120 Hz sostenido y prioridad Wi-Fi baja latencia para shooters competitivos.",
    "beginnerSummary": "Pone la pantalla al máximo de fluidez (120 Hz) y quita pausas visuales.",
    "advancedDetail": "Escalas a 0.0x + peak_refresh_rate 120 + min_refresh_rate 120.",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Panel ≥ 120 Hz",
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "window_animation_scale",
      "transition_animation_scale",
      "animator_duration_scale",
      "peak_refresh_rate",
      "min_refresh_rate"
    ],
    "rollbackStrategy": "Restaurar valores de animación y frecuencia LTPO originales",
    "commands": [
      "settings put global window_animation_scale 0.0",
      "settings put global transition_animation_scale 0.0",
      "settings put global animator_duration_scale 0.0",
      "settings put system peak_refresh_rate 120",
      "settings put system min_refresh_rate 120"
    ],
    "tags": [
      "fps",
      "120hz",
      "competitive",
      "touch"
    ],
    "actionKey": "",
    "sha256": "c26ff0cc06cf8255416d32247abde9ad351c076315b442402893ea4e1e45b089"
  },
  {
    "id": "store.oled_safe_pro_hud",
    "version": "4.0.0",
    "title": "OLED Safe Pro HUD",
    "category": "Pantalla",
    "description": "Optimiza paneles OLED/AMOLED activando luz cálida nocturna opcional, desactivando AOD durante juego y preparando Pixel Shift ±2 px / 45 s.",
    "beginnerSummary": "Cuida tu pantalla contra marcas fijas apagando la pantalla siempre encendida y quitando desenfoques pesados.",
    "advancedDetail": "settings put secure doze_always_on 0 + settings put global disable_window_blurs 1.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Panel OLED/AMOLED",
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "doze_always_on",
      "disable_window_blurs"
    ],
    "rollbackStrategy": "Restaurar AOD y blur de ventanas al salir del perfil",
    "commands": [
      "settings put secure doze_always_on 0",
      "settings put global disable_window_blurs 1"
    ],
    "tags": [
      "oled",
      "burn-in",
      "hud",
      "amoled"
    ],
    "actionKey": "",
    "sha256": "e6a8adec57353c2bc5b1e05ef82ada18b60275e9784327315ba80f1b79197769"
  },
  {
    "id": "store.balanced_90hz_smooth",
    "version": "4.2.3",
    "title": "Fluidez equilibrada 90 Hz",
    "category": "Pantalla",
    "description": "Ajusta el límite superior a 90 Hz y mínimo a 60 Hz para suavidad diaria sin gastar batería de más.",
    "beginnerSummary": "Da buena suavidad al deslizar sin consumir tanta pila como los 120 Hz fijos.",
    "advancedDetail": "settings put system peak_refresh_rate 90 y min_refresh_rate 60 verificados.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Panel ≥ 90 Hz"
    ],
    "snapshotKeys": [
      "peak_refresh_rate",
      "min_refresh_rate"
    ],
    "rollbackStrategy": "Restaurar frecuencia anterior del panel",
    "commands": [
      "settings put system peak_refresh_rate 90",
      "settings put system min_refresh_rate 60"
    ],
    "tags": [
      "pantalla",
      "90hz",
      "equilibrio",
      "bateria"
    ],
    "actionKey": "",
    "sha256": "353c913bfe28ce4931d2bd142221c692e41c07e83a3913cd370dbc8752d5cfa9"
  },
  {
    "id": "store.night_eye_comfort_on",
    "version": "4.2.3",
    "title": "Descanso visual nocturno",
    "category": "Pantalla",
    "description": "Activa el tono cálido nocturno y el brillo automático para descansar la vista en poca luz.",
    "beginnerSummary": "Suaviza la luz azul de la pantalla para leer o usar el teléfono de noche sin cansar la vista.",
    "advancedDetail": "settings put secure night_display_activated 1 + screen_brightness_mode 1.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "night_display_activated",
      "screen_brightness_mode"
    ],
    "rollbackStrategy": "Desactivar tono cálido y volver al modo de brillo previo",
    "commands": [
      "settings put secure night_display_activated 1",
      "settings put system screen_brightness_mode 1"
    ],
    "tags": [
      "noche",
      "ojos",
      "calido",
      "brillo"
    ],
    "actionKey": "",
    "sha256": "6332c1e8869fe2d9b6ba270b4300f01770681bcc81958d6b43e3eaffc523e99c"
  },
  {
    "id": "store.disable_window_blurs_lite",
    "version": "4.2.3",
    "title": "Interfaz ligera sin desenfoque",
    "category": "Pantalla",
    "description": "Desactiva desenfoques pesados en cortina y tarjetas del sistema donde el fabricante lo permite.",
    "beginnerSummary": "Hace que abrir el panel rápido sea más ligero quitando efectos pesados de transparencia.",
    "advancedDetail": "settings put global disable_window_blurs 1 con comprobación posterior en WindowManager.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Soporte AOSP de blur de ventanas"
    ],
    "snapshotKeys": [
      "disable_window_blurs"
    ],
    "rollbackStrategy": "Reactivar el desenfoque original",
    "commands": [
      "settings put global disable_window_blurs 1"
    ],
    "tags": [
      "interfaz",
      "fluidez",
      "ligero",
      "pantalla"
    ],
    "actionKey": "",
    "sha256": "f7da6c7f2c68b7ea013b3bcecb3355ba8eff36a41a6b1a6400db972a365c034b"
  },
  {
    "id": "store.aot_shader_precompiler",
    "version": "4.0.0",
    "title": "AOT Shader Pre-Compiler",
    "category": "Rendimiento",
    "description": "Pre-compila perfiles ART speed-profile y limpia cachés temporales del sistema para reducir micro-tirones al abrir juegos pesados.",
    "beginnerSummary": "Prepara las apps y juegos por adelantado para que abran más rápido y con menos trabas.",
    "advancedDetail": "pm trim-caches 256M internal + cmd package bg-dexopt-job (sujeto a guarda térmica).",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": false,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000",
      "Temp ≤ 38 °C y batería ≥ 30%"
    ],
    "snapshotKeys": [
      "art.last_compile_job"
    ],
    "rollbackStrategy": "Operación idempotente del runtime ART de Android",
    "commands": [
      "pm trim-caches 256M internal",
      "cmd package bg-dexopt-job"
    ],
    "tags": [
      "art",
      "aot",
      "shaders",
      "stutter",
      "rendimiento"
    ],
    "actionKey": "",
    "sha256": "dbbf28f2e37eeebb10c957359d7c88bb868a94c28a635c3e2ca5a890f18658dc"
  },
  {
    "id": "store.instant_animations_zero",
    "version": "4.2.3",
    "title": "Respuesta instantánea (0.0x)",
    "category": "Rendimiento",
    "description": "Elimina las esperas de animación de ventanas, transiciones y controles del sistema.",
    "beginnerSummary": "Las pantallas y menús abren al instante sin esperas visuales.",
    "advancedDetail": "window/transition/animator_duration_scale = 0.0 verificados.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "window_animation_scale",
      "transition_animation_scale",
      "animator_duration_scale"
    ],
    "rollbackStrategy": "Restaurar velocidades de animación anteriores",
    "commands": [
      "settings put global window_animation_scale 0.0",
      "settings put global transition_animation_scale 0.0",
      "settings put global animator_duration_scale 0.0"
    ],
    "tags": [
      "velocidad",
      "animaciones",
      "instantaneo"
    ],
    "actionKey": "",
    "sha256": "fccfac99622c34b3463bf28c7d92fad9e0ac6bac03915713f1d3244f86595187"
  },
  {
    "id": "store.snappy_animations_02x",
    "version": "4.2.3",
    "title": "Suavidad rápida (0.2x)",
    "category": "Rendimiento",
    "description": "Reduce animaciones a un quinto manteniendo una transición agradable y nítida.",
    "beginnerSummary": "Equilibrio ideal: todo se siente mucho más rápido sin perder transiciones suaves.",
    "advancedDetail": "window/transition/animator_duration_scale = 0.2 verificados.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "window_animation_scale",
      "transition_animation_scale",
      "animator_duration_scale"
    ],
    "rollbackStrategy": "Restaurar velocidades previas desde copia guardada",
    "commands": [
      "settings put global window_animation_scale 0.2",
      "settings put global transition_animation_scale 0.2",
      "settings put global animator_duration_scale 0.2"
    ],
    "tags": [
      "animaciones",
      "suave",
      "rapido"
    ],
    "actionKey": "",
    "sha256": "d19290f34ea3bb275d507abafb5b513349402b0d6e7ab15dbbb4182e60960ee7"
  },
  {
    "id": "store.sustained_performance_mode",
    "version": "4.2.3",
    "title": "Modo potencia sostenida",
    "category": "Rendimiento",
    "description": "Activa el modo de rendimiento fijo oficial de Android mientras la temperatura siga segura.",
    "beginnerSummary": "Mantiene el procesador estable cuando necesitas potencia continua y lo desactiva al restaurar.",
    "advancedDetail": "cmd power set-fixed-performance-mode-enabled true (reversible con false).",
    "riskLevel": "Avanzado",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": false,
    "reversible": true,
    "thermalLevel": "warm",
    "experimental": false,
    "preconditions": [
      "Android 11+",
      "Shizuku UID 2000",
      "Temperatura segura (< 40 °C)"
    ],
    "snapshotKeys": [
      "power.fixed_performance"
    ],
    "rollbackStrategy": "Desactivar fixed-performance-mode al salir o subir temperatura",
    "commands": [
      "cmd power set-fixed-performance-mode-enabled true"
    ],
    "tags": [
      "potencia",
      "cpu",
      "rendimiento",
      "estable"
    ],
    "actionKey": "",
    "sha256": "24398b8cc7b1a35e99fbe13db73a3be0167407b5416b6fda9151ef727b82a2b9"
  },
  {
    "id": "store.bg_process_trim",
    "version": "4.2.3",
    "title": "Liberar memoria en segundo plano",
    "category": "Rendimiento",
    "description": "Cierra procesos no esenciales en caché usando ActivityManager am kill-all sin tocar alarmas ni apps protegidas.",
    "beginnerSummary": "Libera memoria ocupada por apps viejas abiertas en segundo plano.",
    "advancedDetail": "Ejecuta am kill-all vía Shizuku y reporta RAM liberada real.",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": false,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "ram.free_mb_before"
    ],
    "rollbackStrategy": "Las apps se reabren normalmente cuando las necesites",
    "commands": [
      "am kill-all"
    ],
    "tags": [
      "ram",
      "memoria",
      "liberar",
      "lento"
    ],
    "actionKey": "",
    "sha256": "2df0c1ce17e1f0ef646d663a5855d35ecacf4ab2e1b3a5fe7d4f40b638004832"
  },
  {
    "id": "store.thermal_shield_pro",
    "version": "4.0.0",
    "title": "Thermal Shield Pro",
    "category": "Batería",
    "description": "Protección térmica preventiva: activa ahorro adaptativo, baja a 60 Hz y habilita congelador de procesos en caché para enfriar sesiones largas.",
    "beginnerSummary": "Ayuda a bajar el calor del teléfono limitando tareas ocultas y bajando a 60 Hz.",
    "advancedDetail": "peak_refresh_rate 60 + adaptive_battery 1 + cached_apps_freezer enabled + fixed-perf false.",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000",
      "Temp ≥ 39 °C recomendada"
    ],
    "snapshotKeys": [
      "peak_refresh_rate",
      "adaptive_battery_management_enabled",
      "cached_apps_freezer"
    ],
    "rollbackStrategy": "Restaurar frecuencia previa y congelador de caché original",
    "commands": [
      "settings put system peak_refresh_rate 60",
      "settings put global adaptive_battery_management_enabled 1",
      "settings put global cached_apps_freezer enabled",
      "cmd power set-fixed-performance-mode-enabled false"
    ],
    "tags": [
      "thermal",
      "cooling",
      "battery",
      "shield",
      "calor"
    ],
    "actionKey": "",
    "sha256": "c5acf484c8c7a10fb293734376ab9265fbe105000676edd26d31e0b1cd238e4a"
  },
  {
    "id": "store.adaptive_battery_enforcer",
    "version": "4.2.3",
    "title": "Batería adaptativa inteligente",
    "category": "Batería",
    "description": "Activa la gestión adaptativa de batería y la suspensión de apps en caché del sistema.",
    "beginnerSummary": "Ahorra batería frenando apps que casi no usas cuando están en reposo.",
    "advancedDetail": "adaptive_battery_management_enabled 1 + cached_apps_freezer enabled.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Android 11+",
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "adaptive_battery_management_enabled",
      "cached_apps_freezer"
    ],
    "rollbackStrategy": "Devolver ambos ajustes al estado previo",
    "commands": [
      "settings put global adaptive_battery_management_enabled 1",
      "settings put global cached_apps_freezer enabled"
    ],
    "tags": [
      "bateria",
      "autonomia",
      "adaptativa"
    ],
    "actionKey": "",
    "sha256": "ac251aab9e02f66f23745b0caf383dfd299c7741cbfb2b4528f1469a19ff75ea"
  },
  {
    "id": "store.system_power_saver_60hz",
    "version": "4.2.3",
    "title": "Ahorro máximo de energía",
    "category": "Batería",
    "description": "Activa el ahorro de batería del sistema y limita la pantalla a 60 Hz para estirar las horas de uso.",
    "beginnerSummary": "Alarga la duración de la pila cuando te queda poca carga o sales de viaje.",
    "advancedDetail": "settings put global low_power 1 + settings put system peak_refresh_rate 60.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "low_power",
      "peak_refresh_rate"
    ],
    "rollbackStrategy": "Apagar ahorro y restaurar frecuencia anterior",
    "commands": [
      "settings put global low_power 1",
      "settings put system peak_refresh_rate 60"
    ],
    "tags": [
      "ahorro",
      "pila",
      "viaje",
      "60hz"
    ],
    "actionKey": "",
    "sha256": "62a4b3e1f2e6a8b2918b1ab1d2840c879e276d1d659605c13a25298a4944e959"
  },
  {
    "id": "store.cached_apps_freezer_on",
    "version": "4.2.3",
    "title": "Congelador nativo en caché",
    "category": "Batería",
    "description": "Habilita el mecanismo nativo de Android para pausar procesos inactivos en memoria sin cerrar tus datos.",
    "beginnerSummary": "Detiene apps dormidas para que no gasten batería mientras no las abres.",
    "advancedDetail": "settings put global cached_apps_freezer enabled.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Android 11+",
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "cached_apps_freezer"
    ],
    "rollbackStrategy": "Restaurar cached_apps_freezer a device_default o valor previo",
    "commands": [
      "settings put global cached_apps_freezer enabled"
    ],
    "tags": [
      "bateria",
      "congelador",
      "reposo"
    ],
    "actionKey": "",
    "sha256": "b5a4b73ff27d17a4703d990b2a454329a2db85c6315a54c30a8f02ef095a6269"
  },
  {
    "id": "store.battery_saver_off_restore",
    "version": "4.2.3",
    "title": "Salida rápida de ahorro",
    "category": "Batería",
    "description": "Desactiva el ahorro de sistema y devuelve el control energético normal al conectar corriente.",
    "beginnerSummary": "Quita las restricciones de ahorro cuando ya pusiste a cargar el teléfono.",
    "advancedDetail": "low_power 0 + fixed-performance-mode false.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "low_power"
    ],
    "rollbackStrategy": "Volver al modo de ahorro anterior",
    "commands": [
      "settings put global low_power 0",
      "cmd power set-fixed-performance-mode-enabled false"
    ],
    "tags": [
      "bateria",
      "carga",
      "restaurar"
    ],
    "actionKey": "",
    "sha256": "6f682aa4bc4a6127361a08e8b9abe6b57c9fbdef1ca51ce04a2626118eda2a9f"
  },
  {
    "id": "store.zero_ping_firewall_pack",
    "version": "4.0.0",
    "title": "Zero-Ping Firewall Pack",
    "category": "Red",
    "description": "Configura DNS sobre TLS rápido (Cloudflare 1.1.1.1) y desactiva escaneos Wi-Fi en segundo plano para estabilizar la latencia en partida.",
    "beginnerSummary": "Mejora la respuesta de tu conexión con un servidor rápido (1.1.1.1) y menos saltos de Wi-Fi.",
    "advancedDetail": "private_dns_mode=hostname (one.one.one.one) + wifi_scan_throttle_enabled 0.",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Confirmación previa de cambio DNS",
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "private_dns_mode",
      "private_dns_specifier",
      "wifi_scan_throttle_enabled"
    ],
    "rollbackStrategy": "Restaurar modo y servidor DNS previo más escaneo Wi-Fi",
    "commands": [
      "settings put global private_dns_mode hostname",
      "settings put global private_dns_specifier one.one.one.one",
      "settings put global wifi_scan_throttle_enabled 0"
    ],
    "tags": [
      "dns",
      "ping",
      "wifi",
      "firewall",
      "red"
    ],
    "actionKey": "",
    "sha256": "e84b5596815624f4eb0a8033aeee3594a131c5bf2cf1d6b19152e3a2782b3f06"
  },
  {
    "id": "store.dns_quad9_security",
    "version": "4.2.3",
    "title": "Protección de red Quad9",
    "category": "Red",
    "description": "Activa DNS privado cifrado con Quad9 (dns.quad9.net) para bloquear sitios maliciosos conocidos.",
    "beginnerSummary": "Bloquea páginas peligrosas y enlaces falsos antes de que carguen en tu teléfono.",
    "advancedDetail": "private_dns_mode=hostname + private_dns_specifier=dns.quad9.net.",
    "riskLevel": "Normal",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Confirmación de cambio de red"
    ],
    "snapshotKeys": [
      "private_dns_mode",
      "private_dns_specifier"
    ],
    "rollbackStrategy": "Restaurar el modo DNS anterior",
    "commands": [
      "settings put global private_dns_mode hostname",
      "settings put global private_dns_specifier dns.quad9.net"
    ],
    "tags": [
      "red",
      "seguridad",
      "enlaces",
      "proteccion"
    ],
    "actionKey": "",
    "sha256": "206d995596a9bc5eeb03214581cf4be772cc9972ec8cf901e4a04e2e3cbb58c1"
  },
  {
    "id": "store.dns_adguard_privacy",
    "version": "4.2.3",
    "title": "Filtro de anuncios en red (AdGuard)",
    "category": "Red",
    "description": "Usa dns.adguard-dns.com sobre TLS para reducir rastreadores y anuncios en apps.",
    "beginnerSummary": "Reduce anuncios molestos y rastreadores sin instalar extensiones pesadas.",
    "advancedDetail": "private_dns_mode=hostname + private_dns_specifier=dns.adguard-dns.com.",
    "riskLevel": "Normal",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Confirmación de cambio de red"
    ],
    "snapshotKeys": [
      "private_dns_mode",
      "private_dns_specifier"
    ],
    "rollbackStrategy": "Restaurar el servidor de red previo",
    "commands": [
      "settings put global private_dns_mode hostname",
      "settings put global private_dns_specifier dns.adguard-dns.com"
    ],
    "tags": [
      "anuncios",
      "rastreadores",
      "red",
      "privacidad"
    ],
    "actionKey": "",
    "sha256": "93db8cea6c13bea4df2068f7ca764f12e00c0e069f7f15f4d870d25088134697"
  },
  {
    "id": "store.dns_auto_opportunistic",
    "version": "4.2.3",
    "title": "Red automática compatible",
    "category": "Red",
    "description": "Vuelve al modo DNS cifrado automático (opportunistic) ideal para Wi-Fi de hoteles o redes públicas.",
    "beginnerSummary": "Deja la red en modo automático para evitar problemas al conectarte a Wi-Fi de hoteles o aeropuertos.",
    "advancedDetail": "settings put global private_dns_mode opportunistic.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "private_dns_mode"
    ],
    "rollbackStrategy": "Restaurar modo anterior",
    "commands": [
      "settings put global private_dns_mode opportunistic"
    ],
    "tags": [
      "wifi",
      "viaje",
      "automatico",
      "hotel"
    ],
    "actionKey": "",
    "sha256": "0bde65075ff7cf059cffb5cf068a8ebfaddadf0ca9b7694e7c741599b546c729"
  },
  {
    "id": "store.wifi_low_latency_lock",
    "version": "4.2.3",
    "title": "Wi-Fi estable baja latencia",
    "category": "Red",
    "description": "Solicita el bloqueo nativo WIFI_MODE_FULL_LOW_LATENCY del sistema mientras Atlas está en sesión.",
    "beginnerSummary": "Mantiene tu Wi-Fi más estable y rápido sin cambiar tu contraseña ni tu red.",
    "advancedDetail": "WifiManager.WifiLock (WIFI_MODE_FULL_LOW_LATENCY) reversible.",
    "riskLevel": "Seguro",
    "requiredBridge": "Permiso Wi-Fi del sistema",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Conexión Wi-Fi activa"
    ],
    "snapshotKeys": [
      "wifi.low_latency_lock"
    ],
    "rollbackStrategy": "Soltar el bloqueo Wi-Fi al desactivar el módulo",
    "commands": [],
    "tags": [
      "wifi",
      "latencia",
      "estabilidad",
      "red"
    ],
    "actionKey": "mod.wifi_low_latency_lock",
    "sha256": "05ee74ca62744c40ae7ac9103a7203c0e394647a60218d79ca0c354ad21f0597"
  },
  {
    "id": "store.private_dns_strict_google",
    "version": "4.2.3",
    "title": "Conexión cifrada de alta compatibilidad",
    "category": "Privacidad",
    "description": "Configura DNS sobre TLS con dns.google para cifrar consultas en redes donde otros servidores fallan.",
    "beginnerSummary": "Cifra tus búsquedas de red para que redes públicas no vean qué sitios visitas.",
    "advancedDetail": "private_dns_mode=hostname + private_dns_specifier=dns.google.",
    "riskLevel": "Normal",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Confirmación previa"
    ],
    "snapshotKeys": [
      "private_dns_mode",
      "private_dns_specifier"
    ],
    "rollbackStrategy": "Volver al ajuste de red anterior",
    "commands": [
      "settings put global private_dns_mode hostname",
      "settings put global private_dns_specifier dns.google"
    ],
    "tags": [
      "privacidad",
      "cifrado",
      "red"
    ],
    "actionKey": "",
    "sha256": "c73d674e2640db9c68ac4eee2643a3e496cd1f218f6d8453a4cdef185dda6c5e"
  },
  {
    "id": "store.aod_lockscreen_hide",
    "version": "4.2.3",
    "title": "Ocultar pantalla siempre activa",
    "category": "Privacidad",
    "description": "Apaga doze_always_on para ahorrar batería y evitar mostrar reloj o iconos con el teléfono en reposo.",
    "beginnerSummary": "Apaga la pantalla cuando el teléfono está bloqueado para mayor discreción y menos gasto.",
    "advancedDetail": "settings put secure doze_always_on 0 reversible.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "doze_always_on"
    ],
    "rollbackStrategy": "Volver a encender pantalla siempre activa",
    "commands": [
      "settings put secure doze_always_on 0"
    ],
    "tags": [
      "bloqueo",
      "privacidad",
      "pantalla"
    ],
    "actionKey": "",
    "sha256": "bb9895572a580ad7d1fd577b408c55b36ce672613fc8d45eb7cd8884341f61c0"
  },
  {
    "id": "store.wifi_scan_throttle_on",
    "version": "4.2.3",
    "title": "Frenar rastreo Wi-Fi en fondo",
    "category": "Privacidad",
    "description": "Activa wifi_scan_throttle_enabled 1 para limitar cuántas veces las apps escanean redes cercanas.",
    "beginnerSummary": "Limita que las apps busquen redes Wi-Fi a tus espaldas para ahorrar pila y cuidar tu privacidad.",
    "advancedDetail": "settings put global wifi_scan_throttle_enabled 1.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "wifi_scan_throttle_enabled"
    ],
    "rollbackStrategy": "Restaurar política de escaneo Wi-Fi previa",
    "commands": [
      "settings put global wifi_scan_throttle_enabled 1"
    ],
    "tags": [
      "privacidad",
      "wifi",
      "fondo"
    ],
    "actionKey": "",
    "sha256": "a946df5e1d0ac6142082e0b3a83cd4653a361d647a4a64ce24e596ac552f11ef"
  },
  {
    "id": "store.netpolicy_blacklist_audit",
    "version": "4.2.3",
    "title": "Revisión de datos en segundo plano",
    "category": "Privacidad",
    "description": "Consulta real de qué apps tienen bloqueado el uso de datos ocultos en segundo plano.",
    "beginnerSummary": "Revisa qué aplicaciones tienen limitado gastar datos móviles sin avisarte.",
    "advancedDetail": "Ejecuta cmd netpolicy list restrict-background-blacklist vía Shizuku (solo lectura).",
    "riskLevel": "Seguro",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "netpolicy.blacklist_list"
    ],
    "rollbackStrategy": "Lectura sin cambios en el sistema",
    "commands": [
      "cmd netpolicy list restrict-background-blacklist"
    ],
    "tags": [
      "datos",
      "privacidad",
      "auditoria"
    ],
    "actionKey": "",
    "sha256": "ff288e3c6d3a81453b62255a7665ae702388a825c7419c29bd0d2aa9e908ef57"
  },
  {
    "id": "store.trim_caches_256m",
    "version": "4.2.3",
    "title": "Limpieza ligera de caché temporal (256 MB)",
    "category": "Limpieza/Storage",
    "description": "Solicita al sistema liberar hasta 256 MB de cachés temporales descartables sin borrar tus fotos ni cuentas.",
    "beginnerSummary": "Libera espacio temporal que las apps ya no necesitan sin tocar tus fotos ni chats.",
    "advancedDetail": "pm trim-caches 256M internal vía Shizuku + verificación de almacenamiento.",
    "riskLevel": "Seguro",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": false,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "storage.free_mb"
    ],
    "rollbackStrategy": "Android regenera cachés necesarias automáticamente",
    "commands": [
      "pm trim-caches 256M internal"
    ],
    "tags": [
      "limpiar",
      "espacio",
      "cache",
      "almacenamiento"
    ],
    "actionKey": "",
    "sha256": "aee6f97c894b4283ed3af24a93d0d2094cb5a3d2c91037614835d5a18cd552e8"
  },
  {
    "id": "store.trim_caches_512m",
    "version": "4.2.3",
    "title": "Limpieza amplia de caché temporal (512 MB)",
    "category": "Limpieza/Storage",
    "description": "Solicita liberar hasta 512 MB de cachés internas seguras cuando falta espacio libre.",
    "beginnerSummary": "Libera más espacio temporal cuando el almacenamiento está casi lleno.",
    "advancedDetail": "pm trim-caches 512M internal con medición posterior StatFs.",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": false,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "storage.free_mb"
    ],
    "rollbackStrategy": "Operación segura del sistema sin borrado de datos personales",
    "commands": [
      "pm trim-caches 512M internal"
    ],
    "tags": [
      "limpiar",
      "espacio",
      "lleno",
      "cache"
    ],
    "actionKey": "",
    "sha256": "01c0ad8c0bd82af038e127adc0f7bfb7c451ef2fd3a3e6951a10687124742df2"
  },
  {
    "id": "store.flash_fstrim_guarded",
    "version": "4.2.3",
    "title": "Mantenimiento seguro de memoria (fstrim)",
    "category": "Limpieza/Storage",
    "description": "Ejecuta sm fstrim en la memoria interna solo si la temperatura es ≤ 38 °C y hay batería suficiente.",
    "beginnerSummary": "Ordena los bloques libres de la memoria para que guardar y leer archivos siga ágil.",
    "advancedDetail": "sm fstrim protegido por guarda térmica y batería antes de ejecutar.",
    "riskLevel": "Avanzado",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": false,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Temperatura ≤ 38 °C",
      "Batería ≥ 30% o cargador conectado"
    ],
    "snapshotKeys": [
      "storage.last_fstrim"
    ],
    "rollbackStrategy": "Operación idempotente de mantenimiento flash",
    "commands": [
      "sm fstrim"
    ],
    "tags": [
      "almacenamiento",
      "memoria",
      "mantenimiento"
    ],
    "actionKey": "",
    "sha256": "1ba2fcf862ab248a83a1637c73e0729b4c36fa88accb81ea2d86428486f4842f"
  },
  {
    "id": "store.honor_storage_deep_scan",
    "version": "4.2.3",
    "title": "Escáner real de restos y caché",
    "category": "Limpieza/Storage",
    "description": "Lanza el escaneo real de almacenamiento interno, carpetas autorizadas y restos movibles a la papelera temporal.",
    "beginnerSummary": "Busca archivos grandes, duplicados y restos seguros para que decidas qué mandar a la papelera.",
    "advancedDetail": "Invoca AtlasStorageCleaner sobre MediaStore, SAF, rutas propias y restos Android/data|obb.",
    "riskLevel": "Seguro",
    "requiredBridge": "Permiso de archivos / carpetas",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Solo escanea, nunca borra sin tu aprobación"
    ],
    "snapshotKeys": [
      "cleaner.last_scan"
    ],
    "rollbackStrategy": "Cualquier archivo movido puede restaurarse desde Papelera temporal",
    "commands": [],
    "tags": [
      "limpiar",
      "honor",
      "restos",
      "duplicados",
      "archivos"
    ],
    "actionKey": "mod.run_honor_storage_scan",
    "sha256": "59bb48d7073b6bc8c9dc1d49bfd4287c1a33d1b0f4dd070ec9f6c35648216bd5"
  },
  {
    "id": "store.comfort_scale_readable_10x",
    "version": "4.2.3",
    "title": "Transiciones tranquilas sin mareo",
    "category": "Accesibilidad",
    "description": "Restaura animaciones pausadas 1.0x y apaga desenfoques de ventana para mayor claridad al leer.",
    "beginnerSummary": "Hace los movimientos más tranquilos y fáciles de seguir visualmente.",
    "advancedDetail": "Escalas a 1.0x + disable_window_blurs 1 para lectura cómoda y accesibilidad.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "window_animation_scale",
      "transition_animation_scale",
      "animator_duration_scale",
      "disable_window_blurs"
    ],
    "rollbackStrategy": "Restaurar escalas previas y desenfoques",
    "commands": [
      "settings put global window_animation_scale 1.0",
      "settings put global transition_animation_scale 1.0",
      "settings put global animator_duration_scale 1.0",
      "settings put global disable_window_blurs 1"
    ],
    "tags": [
      "accesibilidad",
      "lectura",
      "calma",
      "claro"
    ],
    "actionKey": "",
    "sha256": "a23ab61f3e8cd0b028a21b387642b4e9e6d32e0939ee3bbf3639655f3c01b844"
  },
  {
    "id": "store.screen_timeout_2min",
    "version": "4.2.3",
    "title": "Tiempo de espera cómodo (2 minutos)",
    "category": "Accesibilidad",
    "description": "Extiende el apagado automático de pantalla a 2 minutos para leer mensajes largos sin que se apague.",
    "beginnerSummary": "Evita que la pantalla se apague rápido mientras lees algo con calma.",
    "advancedDetail": "settings put system screen_off_timeout 120000.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "screen_off_timeout"
    ],
    "rollbackStrategy": "Restaurar tiempo de apagado anterior",
    "commands": [
      "settings put system screen_off_timeout 120000"
    ],
    "tags": [
      "tiempo",
      "pantalla",
      "leer",
      "accesibilidad"
    ],
    "actionKey": "",
    "sha256": "d5662cae067b8268350ba87bf43278838a9e808a3fc83bd5b1d6a1e6baef7a08"
  },
  {
    "id": "store.screen_timeout_5min",
    "version": "4.2.3",
    "title": "Tiempo de lectura extendido (5 minutos)",
    "category": "Accesibilidad",
    "description": "Amplía el tiempo de pantalla encendida a 5 minutos para estudio, recetas o lectura continua.",
    "beginnerSummary": "Mantiene la pantalla encendida hasta 5 minutos sin toques continuos.",
    "advancedDetail": "settings put system screen_off_timeout 300000.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "screen_off_timeout"
    ],
    "rollbackStrategy": "Restaurar tiempo de espera original",
    "commands": [
      "settings put system screen_off_timeout 300000"
    ],
    "tags": [
      "estudio",
      "lectura",
      "accesibilidad"
    ],
    "actionKey": "",
    "sha256": "ae5cab245a613cfcda0705db5f9fe1b660db8e7a3dc56d0d7c50d2c708d455ce"
  },
  {
    "id": "store.touch_visual_feedback",
    "version": "4.2.3",
    "title": "Guía visual de toques",
    "category": "Accesibilidad",
    "description": "Muestra un pequeño punto donde tocas la pantalla para demostraciones o apoyo visual.",
    "beginnerSummary": "Muestra un punto claro en la pantalla cada vez que la tocas.",
    "advancedDetail": "settings put system show_touches 1 con restauración exacta a 0.",
    "riskLevel": "Seguro",
    "requiredBridge": "Ajustes seguros o Shizuku",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "WRITE_SECURE_SETTINGS o Shizuku"
    ],
    "snapshotKeys": [
      "show_touches"
    ],
    "rollbackStrategy": "Apagar la guía visual de toques",
    "commands": [
      "settings put system show_touches 1"
    ],
    "tags": [
      "toques",
      "ayuda visual",
      "accesibilidad"
    ],
    "actionKey": "",
    "sha256": "bf605de3f741577eba9601eba4199a9847d765c5a70c9975e04b095e7c5f0c41"
  },
  {
    "id": "store.auto_collapse_statusbar",
    "version": "4.2.3",
    "title": "Recoger cortina superior",
    "category": "Automatización",
    "description": "Contrae el panel de notificaciones de forma segura sin reiniciar la interfaz del sistema.",
    "beginnerSummary": "Cierra la barra superior rápidamente sin afectar tus iconos ni tu fondo.",
    "advancedDetail": "cmd statusbar collapse vía allowlist sin root.",
    "riskLevel": "Seguro",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "ui.statusbar_collapse"
    ],
    "rollbackStrategy": "Acción momentánea totalmente inocua",
    "commands": [
      "cmd statusbar collapse"
    ],
    "tags": [
      "cortina",
      "atajo",
      "automatizacion"
    ],
    "actionKey": "",
    "sha256": "57dfe9461b5f7670f33da49f843211f8b81d7c02093ad59aa31496012006f6b4"
  },
  {
    "id": "store.auto_charger_context_rule",
    "version": "4.2.3",
    "title": "Regla al conectar cargador",
    "category": "Automatización",
    "description": "Activa la regla automática que ajusta el perfil recomendado al enchufar el cable de carga.",
    "beginnerSummary": "Cambia automáticamente a un modo cómodo cuando pones a cargar tu teléfono.",
    "advancedDetail": "Habilita ContextualTriggerKind.POWER_CONNECTED en ContextualAutomationEngine.",
    "riskLevel": "Seguro",
    "requiredBridge": "Sin permisos extra (in-app)",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Ninguna"
    ],
    "snapshotKeys": [
      "ctx.power_connected"
    ],
    "rollbackStrategy": "Desactivar la regla automática en cualquier momento",
    "commands": [],
    "tags": [
      "cargador",
      "regla",
      "automatico"
    ],
    "actionKey": "mod.toggle_charger_rule",
    "sha256": "41614d7d34bdbe8e08ae79f8dbe9758ecf277ea490f604641c005a2d771e387a"
  },
  {
    "id": "store.auto_unplug_restore_rule",
    "version": "4.2.3",
    "title": "Regla al desconectar cargador",
    "category": "Automatización",
    "description": "Activa el retorno al perfil Diario cuando desconectas el cargador para equilibrar pila.",
    "beginnerSummary": "Vuelve automáticamente al modo Diario en cuanto desconectas el cargador.",
    "advancedDetail": "Habilita ContextualTriggerKind.POWER_DISCONNECTED en ContextualAutomationEngine.",
    "riskLevel": "Seguro",
    "requiredBridge": "Sin permisos extra (in-app)",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Ninguna"
    ],
    "snapshotKeys": [
      "ctx.power_disconnected"
    ],
    "rollbackStrategy": "Desactivar la regla automática al instante",
    "commands": [],
    "tags": [
      "desconectar",
      "diario",
      "regla"
    ],
    "actionKey": "mod.toggle_unplug_rule",
    "sha256": "ed81a2925d526536739d937a776f429e43cb957cdd90e2718d1f1b07af7c8417"
  },
  {
    "id": "store.auto_aot_on_game_update",
    "version": "4.2.3",
    "title": "Optimizar juego al actualizarse",
    "category": "Automatización",
    "description": "Pre-compila automáticamente los juegos registrados cuando reciben una actualización de tienda.",
    "beginnerSummary": "Si se actualiza uno de tus juegos, lo deja listo para que no dé tirones al abrirlo.",
    "advancedDetail": "Regla PACKAGE_REPLACED con cmd package compile -m speed-profile -f <paquete>.",
    "riskLevel": "Normal",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Al menos un juego en tu lista y Shizuku activo"
    ],
    "snapshotKeys": [
      "ctx.package_replaced_aot"
    ],
    "rollbackStrategy": "Desactivar el disparo automático sin perder tus juegos",
    "commands": [],
    "tags": [
      "juegos",
      "actualizar",
      "automatico"
    ],
    "actionKey": "mod.toggle_auto_aot_rule",
    "sha256": "5aaead4a1bd9c2985dbb87a185b93959694779c045a94ad1a30788b4c8ccdb7f"
  },
  {
    "id": "store.bank_mode_shield",
    "version": "4.2.3",
    "title": "Modo Banco Protector",
    "category": "Seguridad",
    "description": "Protege aplicaciones bancarias y desactiva temporalmente acciones agresivas mientras haces pagos.",
    "beginnerSummary": "Activa protección extra para que ninguna limpieza o cierre toque tus apps de banco ni mensajes.",
    "advancedDetail": "Activa bankModeEnabled en AtlasViewModel bloqueando congelado/force-stop sobre banca.",
    "riskLevel": "Seguro",
    "requiredBridge": "Sin permisos extra (in-app)",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Ninguna"
    ],
    "snapshotKeys": [
      "security.bank_mode"
    ],
    "rollbackStrategy": "Desactivar Modo Banco cuando termines",
    "commands": [],
    "tags": [
      "banco",
      "pagos",
      "seguridad",
      "proteger"
    ],
    "actionKey": "mod.toggle_bank_mode",
    "sha256": "e7903a7650aa5ba3ee9399b7ce3f42ff078b39af60da90e5f524d1c99abdaae6"
  },
  {
    "id": "store.thermal_guard_protect",
    "version": "4.2.3",
    "title": "Guarda térmica preventiva",
    "category": "Seguridad",
    "description": "Vigila la temperatura real de batería y sistema para evitar optimizaciones en caliente y revertir si sube demasiado.",
    "beginnerSummary": "Cuida tu batería evitando tareas pesadas si el teléfono está caliente.",
    "advancedDetail": "Activa systemThermalGuardEnabled + batteryGuardEnabled en ThermalGuardConfig.",
    "riskLevel": "Seguro",
    "requiredBridge": "Sin permisos extra (in-app)",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Ninguna"
    ],
    "snapshotKeys": [
      "thermal.guard_enabled"
    ],
    "rollbackStrategy": "Configuración totalmente reversible en el estado de seguridad",
    "commands": [],
    "tags": [
      "temperatura",
      "calor",
      "proteccion",
      "bateria"
    ],
    "actionKey": "mod.enable_thermal_guard",
    "sha256": "e6a2445dd8f09f09b1355fb7be95789ff11d6520afaa63aa2c8764846d2f46da"
  },
  {
    "id": "store.frozen_apps_audit_probe",
    "version": "4.2.3",
    "title": "Control real de apps congeladas",
    "category": "Seguridad",
    "description": "Sonda real con PackageManager y Shizuku para listar cualquier app congelada o suspendida y ofrecer descongelar en un toque.",
    "beginnerSummary": "Revisa qué apps están pausadas o congeladas en este momento para poder descongelarlas fácil.",
    "advancedDetail": "Ejecuta DeviceInspector.auditInstalledAppsWithBridges y sincroniza frozenAppRecords.",
    "riskLevel": "Seguro",
    "requiredBridge": "Lista de apps / Shizuku opcional",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Ninguna"
    ],
    "snapshotKeys": [
      "audit.frozen_refresh"
    ],
    "rollbackStrategy": "Solo consulta y sincroniza estado real",
    "commands": [],
    "tags": [
      "congelar",
      "descongelar",
      "apps",
      "seguridad"
    ],
    "actionKey": "mod.audit_frozen_apps",
    "sha256": "e509b2064051971554bb2d6233196f1bcbc780a6f4495b743f14371b91231fa9"
  },
  {
    "id": "store.verify_signed_revocations",
    "version": "4.2.3",
    "title": "Comprobar firmas y lista de revocados",
    "category": "Seguridad",
    "description": "Verifica la firma ECDSA P-256 del catálogo completo y desactiva automáticamente cualquier módulo revocado por seguridad.",
    "beginnerSummary": "Comprueba que todos los módulos estén firmados y no haya ninguno bloqueado por seguridad.",
    "advancedDetail": "Verificación ECDSA P-256 + SHA-256 del manifiesto y lista de revocados.",
    "riskLevel": "Seguro",
    "requiredBridge": "Conexión opcional (comprueba local siempre)",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Ninguna"
    ],
    "snapshotKeys": [
      "catalog.revocation_check"
    ],
    "rollbackStrategy": "Solo lectura; revoca y restaura copia previa si halla un ID bloqueado",
    "commands": [],
    "tags": [
      "firma",
      "seguridad",
      "revocado",
      "verificar"
    ],
    "actionKey": "mod.verify_catalog_and_revocations",
    "sha256": "a0639d4ecea88db4ce4cf1d18dc11f0d53a2078df6c07b932e2af42e6fa5c9f5"
  },
  {
    "id": "store.full_panel_system_check",
    "version": "4.2.3",
    "title": "Comprobación completa del sistema",
    "category": "Diagnóstico",
    "description": "Analiza procesador, memoria, batería, temperatura, almacenamiento, apps congeladas, red, pantalla, vías y respaldos.",
    "beginnerSummary": "Revisa punto por punto cómo está todo el teléfono sin inventar resultados.",
    "advancedDetail": "Dispara runTodoListo() completo con sondas reales de hardware y estado.",
    "riskLevel": "Seguro",
    "requiredBridge": "Funciona sin permisos extra (más completo con Shizuku)",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Ninguna"
    ],
    "snapshotKeys": [
      "panel.last_full_check"
    ],
    "rollbackStrategy": "Revisión de solo lectura con correcciones opcionales",
    "commands": [],
    "tags": [
      "diagnostico",
      "revisar",
      "todo listo",
      "comprobar"
    ],
    "actionKey": "mod.run_full_panel_check",
    "sha256": "2b0a61e95508962769a01166cd7d91d6c914337d3f04c5b7d084cfd352bceb38"
  },
  {
    "id": "store.real_benchmark_suite",
    "version": "4.2.3",
    "title": "Prueba de rendimiento real comparada",
    "category": "Diagnóstico",
    "description": "Mide velocidad de cálculo, memoria, escritura en almacenamiento y tasa de pantalla, guardando historial para comparar.",
    "beginnerSummary": "Mide qué tan rápido responde hoy tu teléfono y lo compara con tu prueba anterior.",
    "advancedDetail": "Ejecuta RealDeviceBenchmark.run(context) y guarda entrada en realBenchmarkHistory.",
    "riskLevel": "Seguro",
    "requiredBridge": "Sin permisos extra (in-app)",
    "requiresUid2000": false,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Respeta guardas térmicas antes de exigir carga al procesador"
    ],
    "snapshotKeys": [
      "benchmark.last_run"
    ],
    "rollbackStrategy": "Prueba segura sobre archivo temporal limpio",
    "commands": [],
    "tags": [
      "rendimiento",
      "benchmark",
      "velocidad",
      "comparar"
    ],
    "actionKey": "mod.run_real_benchmark",
    "sha256": "3a177e9ba4efa5328fc5528cbad2644c0e7ce18579f0d3bfd30b2ff953de4436"
  },
  {
    "id": "store.surfaceflinger_fps_probe",
    "version": "4.2.3",
    "title": "Lectura real de cuadros en pantalla",
    "category": "Diagnóstico",
    "description": "Consulta dumpsys SurfaceFlinger --timestats -dump para inspeccionar cuadros presentados sin inventar cifras.",
    "beginnerSummary": "Lee directamente cuántos cuadros reales por segundo está dibujando la pantalla.",
    "advancedDetail": "dumpsys SurfaceFlinger --timestats -dump (solo lectura UID 2000).",
    "riskLevel": "Seguro",
    "requiredBridge": "Asistente de permisos (Shizuku)",
    "requiresUid2000": true,
    "readOnlyFallback": true,
    "reversible": true,
    "thermalLevel": "normal",
    "experimental": false,
    "preconditions": [
      "Shizuku UID 2000"
    ],
    "snapshotKeys": [
      "telemetry.surfaceflinger_dump"
    ],
    "rollbackStrategy": "Lectura pura sin escritura",
    "commands": [
      "dumpsys SurfaceFlinger --timestats -dump"
    ],
    "tags": [
      "fps",
      "diagnostico",
      "pantalla",
      "cuadros"
    ],
    "actionKey": "",
    "sha256": "63adfbfb3c15fc40b0955574ac397049fcdaf0dfc2a1224ec178bf54e6d7b959"
  }
];
