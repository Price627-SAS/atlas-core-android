# Changelog — Atlas Core

Todos los cambios relevantes del APK nativo (`com.atlascore.android`) y del espejo web.

## [4.4.1] — 2026-12-31 (versionCode 4410)
Correcciones reales reportadas en Honor MagicOS v4.4.0 (`schemaVersion = 29` conservado, catálogo ECDSA P-256 `4.2.3` intacto):
- **Boost protegido en todos los niveles (incluida Máxima) (`AtlasRamBooster` / `ramCleaner.ts` / `RamCleanerPanel.tsx`)**: detecta y protege dinámicamente la pantalla de inicio y gestos (p. ej. **Nova Launcher**), servicios de accesibilidad habilitados (doble toque para apagar pantalla), administradores de dispositivo activos, teclado IME, Shizuku/Dhizuku, VPN activa, bancos/pagos, llamadas/reloj/alarmas, mensajería y Atlas Core **en Suave, Fuerte y Máxima**. Omite `am kill-all` ciego cuando existen launcher o servicios de accesibilidad activos (tanto en `AtlasRamBooster` como en `freeBackgroundRam()`), añade vista previa de protegidas y desbloqueo individual opcional (todo apagado por defecto), informe en 3 vías (*Cerradas / Protegidas / No cerrables*), comprobación posterior real (*read-back* de launcher y accesibilidad) y guía de recuperación para Nova Launcher con botón a Ajustes de Accesibilidad.
- **Visor real integrado de Servicios y RAM en ejecución (`RunningServicesInspector` / `TruthEngineContracts` / `DesarrolladorView.tsx`)**: en Honor/MagicOS el intent público `Settings$RunningServicesActivity` redirige silenciosamente a «Todas las aplicaciones». Ahora *TruthEngine* no marca ese salto como exacto en Honor/MagicOS, todos los botones «Servicios» abren primero el visor real integrado en Atlas con barra **Sistema / Apps / Libre** (`ActivityManager.MemoryInfo` + Shizuku `dumpsys meminfo`), conteo de procesos/servicios y tiempo activo real (`dumpsys activity services`, *Sin tiempo expuesto* si no está disponible). En la vista previa web muestra estado honesto *«No disponible en web (sí en la app Android)»*.
- **Pruebas v4.4.1:** `V441BoostProtectionAndServicesTest` (Android JUnit), `V440RedirectIntentsTest` actualizado de forma coherente y `tests/v441-boost-and-services.test.ts` (web).

## [4.4.0] — 2026-12-31 (versionCode 4400)
Fase 2 «Verdad del motor», rediseño total «Atlas Vivo» y 5 correcciones raíz detectadas en Honor MagicOS v4.3.0 (`schemaVersion = 29` conservado, catálogo ECDSA P-256 `4.2.3` intacto):
- **Escáner real cancelable (`AtlasStorageCleaner` / `storageCleaner.ts`)**: corrutina cancelable real (`Job` + `ensureActive`), timeout por carpeta (`8 s`) y tope SAF (`14 s`), progreso dinámico (72–79 %) mostrando la carpeta actual, cancelación inmediata (`<1 s`), preservación de resultados parciales aprovechables, agrupación por seguridad/origen y caducidad de papelera de 7 días.
- **Redirecciones verificadas por OEM (`TruthEngine` / `OemPermissionGuides`)**: contratos de intents por fabricante que evitan la trampa de `SubSettings` en Honor/MagicOS al abrir *Servicios en ejecución*; si no existe ruta exacta, lo informa honestamente en lugar de abrir una pestaña equivocada.
- **Fuente única de verdad (cero contradicciones)**:
  - `UnifiedShizukuTruth`: si el puente está activo (`UID 2000`), nunca muestra «Shizuku: No».
  - `UnifiedBatteryTruth`: un único estado coherente (nunca «En uso» y «En descarga» a la vez).
  - `UnifiedThermalTruth`: umbral unificado `ThermalGuard.NORMAL_MAX_CELSIUS` (`38 °C`) y limpieza automática de pausas térmicas obsoletas (a `29 °C` nunca aparece pausado).
  - `UnifiedDisplayTruth`: resolución, DPI y ancho mínimo (`sw dp`) coherentes entre sí.
  - Semáforo honesto (`TrafficLightStatus`: verde verificado, amarillo sin verificar, gris no disponible, rojo falló; el amarillo nunca se muestra en verde).
- **Rediseño «Atlas Vivo» (Material 3 Expressive)**: tokens semánticos por área (claro/oscuro), barra superior mínima (logo, buscador global y chip honesto de Shizuku), sin botón *Volver* en rutas principales (*Inicio*), barra flotante inferior de **4 destinos (*Inicio / Limpiar / Juegos / Sistema*)** con riel lateral en escritorio (*Catálogo* y *Diario*), Hero con saludo dinámico, frase diaria + *Otra*, anillo de estado real y «Comprobar estado» (*Todo listo* solo si `allClearVerified`), botón *Deshacer último cambio* en Inicio y 6 tarjetas Bento con tinte por área.
- **Cero jerga en Principiante y cero huella de IA**: etiqueta visible `Guardian AI` → `Guardia térmica`; filtro anti-jerga ampliado (`Binder`, `API_V23`, `AIDL`, `activity-alias`, `#000000`, `w-t-a`, `SubSettings`); eliminado botón duplicado de carpeta tras autorizar almacenamiento.
- **Matriz de compatibilidad OEM v4.4 y pruebas**: `OEM_COMPAT_MATRIX_V44` (Honor, Samsung, Xiaomi, Pixel, Motorola) visible en Diario; nuevos tests unitarios JVM (`V440ScannerCancellationTest`, `V440RedirectIntentsTest`, `V440TruthAndContradictionsTest`), `androidTest` (`V440AtlasVivoSmokeTest`) y web (`tests/v440-truth-and-scanner.test.ts`).

## [4.3.0] — 2026-12-28 (versionCode 4300)
Cierre de seguridad, estabilidad, red dual-stack y publicación (`schemaVersion = 29` conservado, catálogo ECDSA P-256 `4.2.3` intacto):
- **Fase 0 · Gradle Wrapper y CI desacoplado**: Wrapper `8.10.2` completo y versionado (`gradlew`, `gradlew.bat`, `gradle-wrapper.properties`, `gradle-wrapper.jar`); job `ci` (PR y push a `main`) desacoplado de secretos `RELEASE_*` (`contents: read`); secretos de firma y `contents: write` restringidos a tags `v*` / `publish-release` con `make_latest: "true"`.
- **Fase 1 P0 · SEC-01 (`SignedModuleVerifier` / `signedCatalog.ts`)**: verificación ECDSA P-256 del manifiesto y coincidencia exacta de `module.id`, `version` y `sha256` en tiempo constante (`MessageDigest.isEqual`), anti-rollback por versión de módulo y catálogo, respeto a listas de revocación firmadas y guardas anti path traversal.
- **Fase 1 P0 · CLN-01 (`AtlasStorageCleaner` / `storageCleaner.ts`)**: en SAF nunca se borra el original sin comprobar tamaño (y hash cuando aplica) de la copia; restauración a la ruta original real registrada; guardas anti path traversal y anti-sobrescritura; `freedBytes = 0` al mover a papelera o restaurar (solo cuenta al borrar definitivamente); doble confirmación obligatoria.
- **Fase 1 P0 · NET-01 (`GameFirewallVpnService` / `firewallVpn.ts`)**: túnel local **dual-stack** (`10.0.0.2/32` + `fd00:4154::2/128`, rutas `0.0.0.0/0` y `::/0`, DNS local `10.0.0.1` / `fd00:4154::1`), estado honesto si IPv6 falla (posible fuga), `START_STICKY` con manejo seguro de `intent == null`, acciones start/stop idempotentes y notificación foreground con icono `ic_notif_firewall` y botón *Detener*.
- **Fase 1 P0 · PRV-01 (`PRIVACY.md` / `BootPersistenceReapplicator`)**: eliminados `GeminiAgentClient.kt`, `AiApiKeyStore.kt` y `src/core/aiProviders.ts` (100% local offline sin huella de IA externa); `PRIVACY.md` alineada 1:1 con `AndroidManifest.xml`; reaplicación de resolución/DPI al arrancar únicamente bajo **Safe-Guard** (ventana de confirmación de 20 s y reversión automática).
- **P1 · Shizuku, Boost, Safe-Guard, estabilidad y paridad**:
  - `ShizukuBridge`: estado explícito `ShizukuPermissionState`; tras `DENIED` no hace fallback silencioso ni reintentos en bucle (solo reintento manual).
  - `AtlasRamBooster` y `ramCleaner.ts`: confirmación explícita obligatoria en **todos** los niveles (`Suave`, `Fuerte` y doble en `Máxima`); eliminado fallback silencioso tras fallo de `am force-stop`; cancelación cooperativa.
  - `BootPersistenceReapplicator` / `AtlasViewModel` / `AtlasCoreScaffold`: diálogo Safe-Guard conectado a la UI (*Mantener ajuste* / *Restaurar original*) y timeout de `8.5 s` en `BootRecoveryReceiver` para evitar ANR.
  - Estabilidad: `onCleared()` cancela `storageScanJob`, marca `storageScanCancelFlag` y cancela `aiStreamJob`.
  - Paridad web/Android: texto de cortafuegos en `Juegos`, `Herramientas`, `Sistema`, `ApexToolsSection`, `AtlasCoreScaffold`, `AtlasModels`, `defaults.ts` y `PRIVACY.md` actualizado a `10.0.0.2/32 + fd00:4154::2/128` (`0.0.0.0/0` y `::/0`) sin jerga en Principiante.
- **Corrección Actions #75**: `V423UpgradeComprehensiveTest.kt:235` corregido para invocar `DiagnosticSanitizer.sanitize(...)` (método local real) en lugar del obsoleto `sanitizeText(...)`.

## [4.2.9] — 2026-12-26 (versionCode 4209)
Bloques A, B, C y D — **Cierre completo v4.2.9 (Fases 1–10)** (`schemaVersion = 29` conservado, catálogo ECDSA P-256 intacto):
- **Fase 1 · Un solo catálogo de temas coherente**: reunidos todos los temas en una sola tarjeta con filtros por categoría (*Material You dinámico, Material Clásico plano, Monocromático, Adaptativo y AMOLED*), variedad claro/oscuro y Auto día/noche (19:00–06:59), con exactamente un tema **Activo** a la vez y persistente tras reiniciar.
- **Fase 1 · Corrección real de aplicación de temas**: en Android (`AtlasTheme.kt` y `MainActivity.kt`) los colores dinámicos de **Material You** (Android 12+) ahora se propagan a `LocalAtlasColors` para afectar todas las tarjetas, botones y barras del sistema; en web se eliminan gradientes fijos y se refuerzan los tokens de tinta en temas oscuros.
- **Fase 1 · Icono/logo nuevo con 6 variantes (`activity-alias`)**: rediseño geométrico del emblema Atlas Core con 6 variantes elegibles y reversibles al original (*Esmeralda Atlas, Obsidiana AMOLED, Apex Cyber, Monocromático, Solar Flare y Clásico Claro*), aplicables en el lanzador Android vía `activity-alias` (`LauncherIconManager`) y reflejadas en vivo en el emblema y favicon de la vista previa web.
- **Fase 1 · Escala de interfaz unificada e interruptores Material You**: un único control **Escala de interfaz** (`0.85x–1.25x`) reemplaza los sliders separados de bordes redondeados y tamaño de letra; nuevos interruptores **Material You** (`AtlasSwitch`) en toda la app.
- **Fase 2 · Organización por categorías, navegación y buscador total**: nuevo directorio completo de funciones por categoría (8 áreas), historial **Volver / Adelante** con `window.history` en web y `PredictiveBackHandler` en Android, **migas de pan en fila dedicada de ancho completo** (alto contraste en temas oscuros y claros, nunca truncadas a una letra) y **buscador completo** que indexa el 100% del catálogo, opciones de desarrollador, perfiles, temas, iconos, juegos y modificadores individuales.
- **Fase 3 · Limpiar reforzado**: módulos de análisis para restos de apps desinstaladas (*cadáveres*), sistema, aplicaciones, duplicados, archivos grandes y temporales; manejo honesto de permisos en `Android/data` y `Android/obb` (SAF con carpeta elegida por el usuario y guía MagicOS), progreso real con cancelación y resultado parcial honesto, y papelera con restaurar o borrado permanente con doble confirmación.
- **Fase 4 · Boost de memoria RAM**: niveles **Suave / Fuerte / Máxima** (doble confirmación en Máxima), lectura real de memoria antes/después en Android, lista honesta de cerradas y no cerrables con motivo, registro en diario y cero inyección en juegos. En vista previa web se marca honestamente que el cierre real ocurre únicamente en el APK.
- **Fase 5 · Persistencia verificada tras reinicio**: `BootPersistenceReapplicator` + `BootRecoveryReceiver` reaplican resolución (`wm size`), DPI (`wm density`), ancho mínimo (`sw dp`), tema, icono, escala, perfil y módulos activos sin revertir cambios del usuario ni cambiar nunca el perfil **Ajuste automático**. Resolución y DPI se gestionan de forma independiente con valores visibles, *restaurar anterior* y *restaurar de fábrica*.
- **Fase 6 · HUD rediseñado y compacto**: escala real ampliada a **55%–125%**, nuevo modo adicional de **píldora mínima** (`Mínima / Compacto / Expandido`), colores sincronizados con el tema activo, movimiento libre con **efecto imán en bordes**, posición persistente y límites seguros que nunca tapan cabecera, Buscar ni barra inferior.
- **Fase 7 · Redirecciones, catálogo único y puentes limpios**: `openRunningServicesWithDetail` y `openPermissionSettingsWithDetail` abren rutas reales de Android/MagicOS (`SubSettings` con fragmento `RunningServices`, confirmación directa de batería sin restricciones, opciones de desarrollador) con explicación honesta de qué pantalla se abrió. Retirados los controles heredados de audio, listas externas y descargas manuales; catálogo en una sola lista integrada sin exigir descargas. Contadores de permisos honestos (`inicio automático` no verificable nunca cuenta como faltante). **Shizuku** requerido y **Dhizuku** opcional con enlace oficial.
- **Fase 8 · Frases diarias dinámicas**: banco local en español simple (`DailyPhrases.kt` y `dailyPhrases.ts`) con frases, consejos y datos curiosos que cambian al iniciar la app o cambiar de pestaña, botón **Otra** al lado y opción para desactivarlas desde Ajustes.
- **Fase 9 · Diario honesto y rollbacks respetuosos**: `JournalHonestyAdvisor` / `journalHonesty.ts` explican en lenguaje claro cuando el refresco 90/120 Hz sigue en 60 Hz por OEM/LTPO (con acceso a Ajustes de pantalla), cuando `pkill` de SystemUI es bloqueado por el fabricante (ofreciendo solo la alternativa segura *Contraer cortina*), marcan `APPLIED_NO_PROBE` como **No verificado** y limpian comandos y SHA crudos en modo Principiante. Además, `ApexSessionCoordinator.restoreDisplayOverrides` respeta los valores persistentes elegidos por el usuario al cerrar una sesión de juego.
- **Fase 10 · Cierre CI/CD y documentación v4.2.9**: GitHub Actions añade `lintDebug` (reporte adjunto como artefacto), publica el **SHA-256** de `atlas-core-v4.2.9.apk` como artefacto, en `$GITHUB_STEP_SUMMARY` y en las notas de lanzamiento; README, manual y checklist de prueba en Honor (MagicOS) actualizados. Las capturas finales se actualizarán tras la validación en teléfono Honor real.

## [4.2.8] — 2026-12-26 (versionCode 4208)
Corrección integral de estabilidad, honestidad técnica, permisos mínimos y reorganización completa (`schemaVersion = 29` conservado, catálogo ECDSA P-256 `4.2.3` y secretos `RELEASE_*` intactos):
- **Limpiar / Liberar confiable y transparente**: estado terminal garantizado (`SUCCEEDED` / `FAILED` / `CANCELLED`), protección contra colisión entre escaneo y limpieza tras mover/restaurar archivos, timeout explícito por operación, cancelación funcional y botón **Volver a intentar**. Cada archivo muestra origen/app, ruta completa opcional, extensión, tamaño, antigüedad, clasificación de seguridad (*Seguro / Revisar / Protegido*) y consecuencia; selección individual y por grupo, **doble confirmación obligatoria** antes de mover a papelera o vaciar y resumen verificado del resultado.
- **Persistencia durable del perfil elegido**: eliminados el ajuste automático por escala real al arrancar (`syncActiveProfileWithRealScale`) y el disparo por desconexión de cargador activado por defecto (`ctx.power_disconnected_save = false`), garantizando que el perfil elegido (*Ajuste automático*, *Diario*, *Jugar*, etc.) nunca cambie solo al reiniciar o desconectar corriente.
- **Interfaz enfocada sin superficies de chat ni claves API**: retiradas la pestaña de chat, los selectores de proveedor/modelo, la entrada de claves API y los controles de micrófono/voz. El perfil **Ajuste automático** permanece integrado en el selector estándar junto al resto de perfiles, ejecutando exclusivamente reglas locales deterministas.
- **Permisos mínimos y batería sin restricciones**: retirado `RECORD_AUDIO` y consultas de servicios de voz/reconocimiento del `AndroidManifest.xml`; añadido `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` para enlazar directamente el diálogo oficial de exclusión de batería del paquete con refresco automático al regresar (`ON_RESUME`).
- **Catálogo único unificado**: fusionados los 48 packs verificados y los módulos integrados de sistema, batería, pantalla, GPU, almacenamiento, red, privacidad, accesibilidad, automatización, diagnóstico y juegos en una sola lista buscable y filtrable por categoría y estado.
- **Auditoría real de puentes (Shizuku y Dhizuku)**: conservados **Shizuku** (Google Play + GitHub oficial) y **Dhizuku** (GitHub oficial) con estado real, guía paso a paso y solo enlaces oficiales.
- **Opciones de desarrollador, Pantalla `sw dp` y Renderizado GPU honesto**: nueva sección **Desarrollador** agrupada en 9 categorías (*Animaciones, Depuración, Red, Renderizado, Entrada, Audio, Energía, Pantalla y Diagnóstico*) con *Normal / Óptimo / Revertir*, lectura real previa/posterior y doble confirmación en cambios riesgosos; cálculo y ajuste de **Ancho mínimo (`sw dp`)**, acceso a **Servicios en ejecución**, selector de renderizador HWUI (`Predeterminado`, `OpenGL ES`, `Vulkan`, `ANGLE` según soporte) e información transparente sobre drivers propietarios de GPU.
- **Temas y accesibilidad unificados**: soporte coherente en toda la app para modo claro, oscuro, día/noche automático, Material You (Android 12+), negro OLED `#000000`, **Alto Contraste** y **densidad visual** (*Compacta / Cómoda / Amplia*).

## [4.2.7] — 2026-12-25 (versionCode 4207)
Mejoras de herramientas internas, confirmaciones por nivel de riesgo y corrección de permisos en OEM (`schemaVersion = 29` conservado):
- **Confirmación proporcional al riesgo y diario auditable**: clasificación `LOW` / `MEDIUM` / `HIGH` / `CRITICAL` con diálogo de consecuencias, doble confirmación en acciones críticas y botón `Revertir cambio` cuando existe snapshot previo.
- **Corrección autostart (`3/4` falso negativo)**: `OemPermissionGuides.summarizePermissions()` separa `GRANTED`/`DENIED` de `NOT_VERIFIABLE` (`UNKNOWN`), evitando contar el inicio automático OEM como denegado (`3/3 verificables · 1 manual`).
- **Accesos rápidos ergonómicos**: barra superior compacta en el Panel con accesos directos a Limpiar, Pantalla, Memoria, Modo Banco, Diario, Juegos, Catálogo y Sistema.

## [4.2.6] — 2026-12-25 (versionCode 4206)
Corrección de la única prueba JUnit fallida en CI run #54 (`V423UpgradeComprehensiveTest > version423PreservesSchemaVersion29`, `schemaVersion = 29` conservado):
- **Causa raíz**: en `:app:testDebugUnitTest`, `BuildConfig.VERSION_NAME` incluye el sufijo `"-debug"`, por lo que la aserción estricta fallaba al esperar versión sin sufijo.
- `V423UpgradeComprehensiveTest.kt` y `V420ExpressiveReleaseTest.kt`: ahora normalizan `"-debug"`, validan formato semver `major.minor.patch`, comprueban `VERSION_CODE == major*1000 + minor*100 + patch` y mantienen `schemaVersion = 29`.

## [4.2.5] — 2026-12-25 (versionCode 4205)
Corrección de las 4 pruebas JUnit fallidas (CI run #53, `schemaVersion = 29` conservado):
- `RealDeviceBenchmark.kt`: restauradas las etiquetas honestas de `PanelCheckStatus` (`Verificado` / `Aplicado` / `Sin comprobar` / `No disponible` / `Falló`).
- `DiagnosticSanitizer.kt`: unificado marcador redactado en paridad con `SafeStartupTest` y `src/core/crypto.ts`.
- `AllowlistExecutor.kt`: excepción exacta y estricta para `pm grant com.atlascore.android(.debug) android.permission.WRITE_SECURE_SETTINGS` vía `wl.pm_grant_wss`, manteniendo `bl.atlas` activo.

## [4.2.4] — 2026-12-25 (versionCode 4204)
Corrección de compilación Kotlin (CI run #52, `schemaVersion = 29` conservado):
- `AtlasStorageCleaner.kt`: redacción de ruta segura en `CleanerFileItem.redactedPath` y utilidad `AtlasStorageCleaner.formatBytes(bytes)`.
- `AtlasViewModel.kt`: lectura segura de `RealPermissionState` y copia local inmutable en `entry.keyPath`.

## [4.2.3] — 2026-12-25 (versionCode 4203)
Actualización integral en APK Kotlin/Compose y espejo web (`schemaVersion = 29` conservado):
- **Dhizuku real en Mi teléfono**: distinción entre `ACTIVE_READY` y `ACTIVE_NO_PERMISSION` con botón accionable de solicitud de permiso y guía clara en modo Principiante.
- **Limpiador real por seguridad de ruta**: escaneo real (`StorageManager`/`StorageStatsManager`/SAF/`MediaStore` en Android; File System Access/webkitdirectory en web) con clasificación `SAFE_CLEAN` / `MANUAL_REVIEW` / `PERSONAL_PROTECTED` y papelera reversible.
- **Tienda de 48 módulos firmados**: expansión a 48 módulos en 11 categorías verificados con ECDSA P-256 + SHA-256 y lista de revocados firmada.
- **Congelar / Descongelar apps garantizado**: sección **«Congeladas ahora»** con **«Descongelar»** / **«Descongelar todas»**, bloqueo de apps críticas y sonda real `PackageManager`.

## [4.2.2] — 2026-12-24 (versionCode 4202)
Alineación de versión (`4.2.2/4202`) e implementación de **Módulos D + F**:
- **Módulo D — HUD sin encimarse**: HUD compacto arrastrable con límites seguros (`HudBoundsCalculator.kt` / `hudBounds.ts`) respecto a barras del sistema, cutouts y navegación.
- **Módulo F — Panel «Comprobar todo», benchmark real y guardas térmicas**: 12 comprobaciones con estados honestos, benchmark repetible sin datos inventados y guardas térmicas con umbrales claros (`≤38 °C`, `39–41 °C`, `≥42 °C`).

## [4.1.0] — 2026-12-23 (versionCode 4100)
Expansión de módulos declarativos, widgets AppWidget, Quick Settings Tile, respaldo SAF, perfiles por app, modo banco, analizador de almacenamiento y exportación de paridad en Diagnóstico.

## [4.0.4] — 2026-12-23 (versionCode 4004)
Auditoría P0: HUD independiente de densidad, DNS privado honesto, criptografía local sin secretos fijos y workflow CI estricto.

## [4.0.3] — 2026-12-23 (versionCode 4003)
Endurecimiento de firma release en CI, verificación `apksigner` / `aapt2` y publicación de artefactos SHA-256.

## [4.0.2] — 2026-12-23 (versionCode 4002)
Eliminación de datos de muestra engañosos, temas claros con contraste WCAG AA, `PRIVACY.md` y comprobador real de GitHub Releases.

## [4.0.0] — 2026-12-23 (versionCode 4000) — Apex Singularity
Temas Material 3 Expressive, barra flotante, catálogo de módulos firmados SHA-256, benchmarks de sesión, escáner OEM y automatización contextual.

## [3.1.0] — 2026-12-23 (versionCode 3100) — Apex Ultra
`SurfaceFlingerFpsProbe`, `device_config game_overlay` reversible, compilación ART bajo demanda, `WifiLock` baja latencia y DND nativo.

## [3.0.0] — 2026-12-23 (versionCode 3000) — Apex Engine
`GameDetectorAccessibilityService`, `BootRecoveryReceiver`, `IAtlasShellService` AIDL, escala proporcional `wm size/density`, HUD + Mira Táctica y Firewall VPN local.
