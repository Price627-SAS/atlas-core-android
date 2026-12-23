# ATLAS CORE v4.0.0 ("APEX SINGULARITY") — ESPECIFICACIÓN MAESTRA DEFINITIVA Y COMPLETA

**Proyecto:** Atlas Core (`com.atlascore.android`)  
**Evolución:** v3.1.0-debug (`3100`) -> **v4.0.0 (`4000`, `versionName = "4.0.0"`)**  
**Arquitectura Dual-Stack:** App Nativa Android (Kotlin + Jetpack Compose + Material 3 Expressive + Shizuku UID 2000 + Agente IA Híbrido) + Espejo Web React/TypeScript (`tsc --noEmit` 100% sincronizado).

---

## 0. REGLAS INQUEBRANTABLES DE INGENIERÍA Y COMPATIBILIDAD
1. **Preservación Absoluta del Núcleo (Zero-Breakage):** Mantener intactos y funcionales `AllowlistExecutor`, `PsevjEngine`, `ThermalGuard`, `EncryptedJournalStore` (cadena SHA-256 + Android Keystore), `EffectVerifier`, `DeviceInspector`, `OemCompatibility`, `IAtlasShellService` (AIDL), `SurfaceFlingerFpsProbe`, `GameDetectorAccessibilityService`, `AtlasOverlayService` y `GameFirewallVpnService`.
2. **Normalizador GameManager Obligatorio:** Mantener el envío numérico `--mode 1` (Estándar), `--mode 2` (Rendimiento), `--mode 3` (Ahorro) en `cmd game set` para evitar `NumberFormatException` en MagicOS/Honor y variantes AOSP.
3. **Paridad Total Android <-> Web:** Cada modelo, paleta de tema, herramienta de IA, módulo descargable o métrica post-partida añadida en Kotlin debe reflejarse en `src/types/atlas.ts`, `src/core/defaults.ts`, `src/core/AtlasContext.tsx` y los componentes React (`src/components/`).
4. **Cinturón de Seguridad Zero-Trust:** Ninguna acción (ni de la IA, ni de módulos descargados por HTTPS, ni de reglas automáticas) puede ejecutar comandos fuera de `AllowlistExecutor` ni omitir el registro `before -> after` en `EncryptedJournalStore` para rollback instantáneo o tras reinicio (`BootRecoveryReceiver`).
5. **Presupuesto de Memoria:** Mantener el consumo base en segundo plano por debajo de **18 MB de Heap JVM** usando carga diferida (*lazy loading*) para modelos de IA offline y animaciones ligeras.

---

## 1. MÓDULO 1: REDISEÑO VISUAL "MATERIAL 3 EXPRESSIVE" + MOTOR DE TEMAS
Objetivo: Transformar la interfaz de Atlas Core en una experiencia moderna, fresca, colorida, fluida y ergonómica para uso con una sola mano, tanto en Jetpack Compose como en CSS/React.

### 1.1 Motor de Temas Dinámicos (`ThemeEngine.kt` & `ThemeResolver.kt`)
Implementar un selector de temas en vivo con vista previa inmediata y persistencia:
1. **Material You Dinámico (Android 12+):** `dynamicDarkColorScheme` / `dynamicLightColorScheme` extraído del fondo de pantalla del sistema.
2. **4 Paletas Curadas Exclusivas (con soporte Modo Claro + Modo Oscuro + Modo OLED Negro Puro `#000000`):**
   - **`APEX_CYBER` (Predeterminado):** Cian eléctrico (`#00E5FF`) + Violeta neón (`#7C4DFF`) sobre obsidiana profundo (`#090D16`).
   - **`EMERALD_PULSE`:** Verde menta vivo (`#00E676`) + Turquesa (`#1DE9B6`), fresco y orientado a eficiencia térmica.
   - **`SOLAR_FLARE`:** Naranja coral (`#FF6D00`) + Ámbar dorado (`#FFC400`), energético y de alto contraste.
   - **`MONOCHROME_PRO`:** Titanio y blanco puro minimalista de máxima legibilidad.
3. **Tema Adaptativo por Estado (Opcional):** Cuando está activo, el color de acento transiciona suavemente según el perfil activo o alerta térmica (Verde en *Ahorro*, Cian en *Equilibrado*, Coral/Ámbar en *Apex Rendimiento* o *Temp > 41 °C*).

### 1.2 Navegación Flotante y Jerarquía Bento Grid
- **Barra de Navegación Flotante (`FloatingNavBar`):** Cápsula translúcida flotante con bordes redondeados (`CircleShape`), física de resortes (`spring(dampingRatio = 0.8f)`), respuesta háptica sutil (`HapticFeedbackType.TextHandleMove`) y 4 destinos principales claros:
  1. **Panel (Inicio):** Anillo de salud interactivo, telemetría en vivo con números tabulares (`fontFeatureSettings = "tnum"` para evitar vibración de dígitos), chips de estado (Shizuku UID 2000, Accesibilidad, HUD, VPN), selector rápido de perfil con *Segmented Buttons* y lanzador directo de juegos recientes.
  2. **Juegos:** Tarjetas visuales modernas por juego con perfil individual (`Modo 1/2/3`, `Downscale 75%/85%/100%`, `Hz`, `HUD`, `Firewall VPN`), botón de **Compilación AOT (`speed-profile` / `everything`)**, interruptor maestro de **Automatización Zero-Touch** y acceso a **Telemetría Post-Partida**.
  3. **Herramientas:** Cuadrícula **Bento Grid** con tarjetas interactivas coloridas para:
     - *HUD Flotante & Mira Táctica* (con selector visual de retícula, color, tamaño y Pixel Shift OLED).
     - *Firewall VPN Local* (selector de apps bloqueadas en segundo plano).
     - *Laboratorio OEM (Buscador de claves ocultas)* + *Hibernación / Standby Buckets*.
  4. **Centro Core (IA · Módulos · Sistema):** Sub-navegación limpia con *Segmented Buttons* superiores entre:
     - **Agente IA** (Asistente autónomo gestor).
     - **Módulos** (Tienda/Catálogo HTTPS + Creador IA + Allowlist/Blacklist).
     - **Sistema & Diario** (Diagnóstico seguro de 13+ puntos, gráficas de sesiones, historial cifrado SHA-256 y respaldo).

---

## 2. MÓDULO 2: AGENTE IA AUTÓNOMO GESTOR DE LA APP Y DEL TELÉFONO (`ApexAiAgent`)
Objetivo: Dotar a Atlas Core de una Inteligencia Artificial completa capaz de diagnosticar, configurar la app y administrar el teléfono en tiempo real mediante **Function Calling (Herramientas Nativas)**.

### 2.1 Arquitectura Híbrida (Nube con Function Calling + Opción Offline)
1. **Motor Principal en la Nube (`GeminiAgentClient.kt`):**
   - Compatible con API Key de Gemini (`gemini-2.5-flash` / `gemini-2.5-pro`) o endpoints compatibles con OpenAI configurable en Ajustes de IA (con almacenamiento cifrado en `KeystoreCrypto`).
   - Envía en cada turno el contexto compacto de telemetría actual (`PrivilegeMode`, `Temp`, `RAM`, `Hz`, perfil activo, OEM) y el esquema JSON de herramientas (`AgentToolRegistry`).
2. **Motor Offline Local (`OfflineRuleAndLlmEngine.kt`):**
   - Funciona 100% sin internet: combina un parser semántico determinista avanzado en español (capaz de ejecutar todas las herramientas mediante comandos naturales offline) + soporte opcional para cargar un modelo cuantizado local (`.task` / `.bin` vía MediaPipe/LiteRT en almacenamiento externo bajo demanda, liberando memoria al salir).

### 2.2 Catálogo de Herramientas del Agente (`AgentToolRegistry.kt`)
El Agente IA puede invocar las siguientes funciones nativas:
- **Diagnóstico y Lectura (Ejecución inmediata):**
  - `get_live_telemetry()`: Devuelve batería, temperatura, RAM, almacenamiento, Hz, red, DNS privado y estado Shizuku.
  - `measure_real_fps()`: Ejecuta `SurfaceFlingerFpsProbe` y devuelve FPS promedio, 1% Low y frametime.
  - `inspect_apps_and_buckets(filter)`: Lista apps instaladas, memoria y su *App Standby Bucket*.
  - `scan_oem_hidden_settings(query)`: Busca claves internas en `system`, `secure` y `global`.
  - `get_session_benchmarks(packageName)`: Consulta historial de partidas pasadas.
- **Control de Atlas Core (App):**
  - `set_global_profile(profile)`: Cambia entre `SAVING`, `BALANCED`, `APEX`.
  - `configure_game(packageName, gameMode, downscale, targetHz, enableHud, enableVpn)`: Configura el perfil completo de un juego.
  - `control_hud(visible, crosshairStyle, crosshairColor)`: Enciende/apaga el HUD y personaliza la mira.
  - `set_app_theme(palette, darkMode, oledBlack, adaptiveState)`: Cambia la apariencia y paleta de Atlas Core al instante.
- **Control del Teléfono (Vía Shizuku UID 2000 + `AllowlistExecutor`):**
  - `run_aot_compile(packageName, mode)`: Ejecuta `cmd package compile -m <speed-profile|everything> -f <pkg>`.
  - `apply_game_intervention(packageName, downscaleFactor, fps)`: Aplica `device_config put game_overlay` y `cmd game set --mode`.
  - `optimize_background_apps(packages, action)`: Aplica `am set-standby-bucket restricted`, `RUN_IN_BACKGROUND ignore` o limpieza segura de caché.
  - `set_display_and_system(peakHz, animScale, disableBlur, dndEnabled)`: Ajusta pantalla, animaciones, blur y No Molestar.
  - `set_network_firewall(blockedPackages, enabled)`: Activa/desactiva el bloqueo VPN local para apps ruidosas.
  - `create_and_install_module(name, description, actions)`: Genera un nuevo contrato declarativo `AtlasModuleSpec`, lo valida contra la Allowlist y lo instala en la pestaña **Módulos**.
  - `execute_full_rollback()`: Revierte todos los cambios activos a su estado original.

### 2.3 Gobernanza de Autonomía en 3 Niveles + Guardian AI
- **Modo 1 — Copiloto Seguro:** Muestra tarjeta interactiva de vista previa (`antes -> después`) con botones **[Ejecutar plan]** y **[Cancelar]** antes de aplicar cambios en el sistema.
- **Modo 2 — Piloto Inteligente (Predeterminado):** Ejecuta automáticamente lecturas, ajustes de UI/temas, HUD y limpieza segura; pide confirmación en pantalla solo para cambios profundos (`wm size`, `AOT everything`, `Standby Buckets`).
- **Modo 3 — Guardian AI Autónomo en Partida:** Bucle reactivo ligero activo solo durante sesiones de juego que monitorea `ThermalGuard` + `SurfaceFlingerFpsProbe` + RAM cada 15 segundos y ajusta dinámicamente el perfil si detecta caída de FPS o subida térmica (`>41 °C`).

---

## 3. MÓDULO 3: TIENDA DE MÓDULOS EN LÍNEA + CREADOR POR IA (`AtlasModuleStore`)
Objetivo: Potenciar la infraestructura existente de `AtlasModuleSpec` y fuentes HTTPS verificadas por SHA-256.

1. **Catálogo Oficial Precargado (`DefaultModuleCatalog`):**
   - Precargar la fuente oficial de GitHub (`https://raw.githubusercontent.com/Price627-SAS/atlas-core-android/main/docs/modules.json`) junto con un paquete de **6 módulos curados listos para instalar con un toque** (aunque no haya conexión):
     - *MagicOS / Honor Gaming Unleashed* (Normalizador `--mode 2`, blur off, animaciones `0.0`, standby restrictivo).
     - *Competitive 120Hz Low-Latency* (`WifiLock` baja latencia, No Molestar en partida, `game_overlay` 85%).
     - *Thermal Shield Pro* (Degradación escalonada a 40 °C, brillo controlado, `mode 3`).
     - *AOT Shader Pre-Compiler* (Compilación `speed-profile` para juegos instalados).
     - *Zero-Ping Firewall Pack* (Bloqueo VPN local de redes sociales y actualizaciones en segundo plano).
     - *OLED Safe Pro HUD* (HUD minimalista + Mira Táctica punto cian + Pixel Shift cada 60s).
2. **Importar / Exportar y Compartir:**
   - Botón para exportar cualquier módulo creado por el usuario o por la IA a JSON firmado con su hash SHA-256 para compartirlo o subirlo a GitHub.
3. **Crear `docs/modules.json` en el repositorio:**
   - Incluir en el repo el archivo `docs/modules.json` real con el esquema válido y los hashes SHA-256 calculados para que funcione desde el primer segundo.

---

## 4. MÓDULO 4: TELEMETRÍA POST-PARTIDA, ESCÁNER OEM Y REGLAS CONTEXTUALES
1. **Benchmarks y Gráficas Post-Partida (`SessionBenchmarkStore.kt`):**
   - Al finalizar cada sesión detectada por `GameDetectorAccessibilityService`, guardar en `EncryptedJournalStore` un resumen estructurado: duración, **FPS promedio**, **FPS mínimos (1% Low)**, **temperatura inicial / pico**, **batería consumida (%)** y perfil utilizado.
   - Mostrar tarjetas visuales con barras comparativas en la vista de cada juego para comparar el rendimiento entre perfiles (ej. *Equilibrado* vs *Apex*).
2. **Escáner de Claves Ocultas del Fabricante (`OemSettingsScanner.kt`):**
   - Ejecuta `settings list system`, `settings list secure` y `settings list global` vía `ShizukuBridge` (`UserService`), filtra por palabras clave (`game`, `touch`, `refresh`, `gpu`, `thermal`, `fps`, `charge`, `pass_through`) y permite crear un *Tweak Personalizado* con rollback automático previo análisis de la IA.
3. **Reglas Contextuales Cargador vs. Batería + Auto-AOT (`ContextualAutomationEngine.kt`):**
   - **Detección de estado de carga (`ACTION_POWER_CONNECTED` / `DISCONNECTED`):** Permite reglas automáticas (ej. *Conectado + Temp < 38 °C -> Perfil Apex*; *Batería < 25% -> Perfil Ahorro*).
   - **Auto-AOT tras actualizaciones (`ACTION_PACKAGE_REPLACED`):** Cuando Google Play actualiza un juego de la lista, programa automáticamente `cmd package compile -m speed-profile -f <pkg>` en segundo plano cuando el teléfono esté cargando y en reposo.

---

## 5. MÓDULO 5: ARSENAL COMPLETO DE SISTEMA (SIN ROOT / UID 2000)
Verificar que `AllowlistExecutor` y `EffectVerifier` soporten todas las capacidades reales disponibles bajo UID 2000:
- `device_config put game_overlay` (downscale interno 3D por paquete sin deformar UI + tope FPS).
- `cmd game set --mode 1/2/3 <pkg>` (normalizado numérico).
- `dumpsys SurfaceFlinger --timestats` (FPS reales presentados y frametimes).
- `cmd package compile -m <speed-profile|everything> -f <pkg>` (compilación AOT).
- `am set-standby-bucket <pkg> restricted` + `cmd appops set <pkg> RUN_IN_BACKGROUND ignore`.
- `WifiManager.WifiLock` (`WIFI_MODE_FULL_LOW_LATENCY`) + `GameFirewallVpnService` local.
- `NotificationManager.Policy` (No Molestar automático en partida).
- `Quick Settings Tiles` (`ApexModeTileService` y `HudOverlayTileService`) + `Pixel Shift` OLED en `AtlasOverlayService`.

---

## 6. CONFIGURACIÓN DE COMPILACIÓN `RELEASE` Y CI/CD (`.github/workflows/android.yml`)
1. **Versionado:** Actualizar `versionCode = 4000` y `versionName = "4.0.0"` en `app/build.gradle.kts`.
2. **Optimización R8 + Baseline Profiles:** Asegurar que `proguard-rules.pro` conserve las clases AIDL (`IAtlasShellService`, `AtlasShellUserService`), modelos serializables de IA/Módulos y servicios de sistema.
3. **Workflow de GitHub Actions:** Mantener compilación y pruebas unitarias (`./gradlew testDebugUnitTest assembleDebug`) y añadir generación de `assembleRelease` (firmado con keystore de debug/CI si no hay secrets configurados, para que siempre entregue tanto el APK Debug como el APK Release optimizado de bajo consumo).

---

## 7. VERIFICACIÓN OBLIGATORIA ANTES DE ENTREGAR
1. Ejecutar toda la suite JUnit existente (`AllowlistExecutorTest`, `PsevjEngineTest`, `Sha256ChainVerifierTest`, `ThermalGuardTest`, `V28HonorMagicOsFixesTest`, `V293JournalAndGameModeTest`, `V30ApexEngineTest`, `V31ApexUltraTest`).
2. Crear **`V40ApexSingularityTest.kt`** validando:
   - Parseo y ejecución segura de `AgentToolRegistry` (incluyendo validación de Allowlist y rollback).
   - Validación SHA-256 e instalación de `AtlasModuleSpec` y `docs/modules.json`.
   - Cálculo de métricas post-partida (`SessionBenchmarkStore`) y filtrado del `OemSettingsScanner`.
   - Resolución de las 4 paletas de temas (`APEX_CYBER`, `EMERALD_PULSE`, `SOLAR_FLARE`, `MONOCHROME_PRO`).
3. Ejecutar `npm run build` / `tsc --noEmit` en el espejo web para garantizar cero errores de TypeScript y paridad visual completa.
