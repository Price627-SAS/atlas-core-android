# Changelog — Atlas Core

Todos los cambios relevantes del APK nativo (`com.atlascore.android`) y del espejo web.

## [4.2.8] — 2026-12-26 (versionCode 4208)
Corrección integral de estabilidad, honestidad técnica, permisos mínimos y reorganización completa (`schemaVersion = 29` conservado, catálogo ECDSA P-256 `4.2.3` y secretos `RELEASE_*` intactos):
- **Limpiar / Liberar confiable y transparente**: estado terminal garantizado (`SUCCEEDED` / `FAILED` / `CANCELLED`), protección contra colisión entre escaneo y limpieza tras mover/restaurar archivos, timeout explícito por operación, cancelación funcional y botón **Volver a intentar**. Cada archivo muestra origen/app, ruta completa opcional, extensión, tamaño, antigüedad, clasificación de seguridad (*Seguro / Revisar / Protegido*) y consecuencia; selección individual y por grupo, **doble confirmación obligatoria** antes de mover a papelera o vaciar y resumen verificado del resultado.
- **Persistencia durable del perfil elegido**: eliminados el ajuste automático por escala real al arrancar (`syncActiveProfileWithRealScale`) y el disparo por desconexión de cargador activado por defecto (`ctx.power_disconnected_save = false`), garantizando que el perfil elegido (*Ajuste automático*, *Diario*, *Jugar*, etc.) nunca cambie solo al reiniciar o desconectar corriente.
- **Interfaz enfocada sin superficies de chat ni claves API**: retiradas la pestaña de chat, los selectores de proveedor/modelo, la entrada de claves API y los controles de micrófono/voz. El perfil **Ajuste automático** permanece integrado en el selector estándar junto al resto de perfiles, ejecutando exclusivamente reglas locales deterministas.
- **Permisos mínimos y batería sin restricciones**: retirado `RECORD_AUDIO` y consultas de servicios de voz/reconocimiento del `AndroidManifest.xml`; añadido `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` para enlazar directamente el diálogo oficial de exclusión de batería del paquete con refresco automático al regresar (`ON_RESUME`).
- **Catálogo único unificado**: fusionados los 48 packs verificados y los módulos integrados de sistema, batería, pantalla, GPU, almacenamiento, red, privacidad, accesibilidad, automatización, diagnóstico y juegos en una sola lista buscable y filtrable por categoría y estado.
- **Auditoría real de puentes (Shizuku y Dhizuku)**: retiradas todas las referencias y consultas a AxManager al no ser necesario ni contar con puente activo; conservados **Shizuku** (Google Play + GitHub oficial) y **Dhizuku** (GitHub oficial) con estado real, guía paso a paso y solo enlaces oficiales.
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
