# Changelog — Atlas Core

Todos los cambios relevantes del APK nativo (`com.atlascore.android`) y del espejo web.

## [4.2.1] — 2026-12-24 (versionCode 4201)
Corrección tras prueba real en Honor (la v4.2.0 compiló, pero no quedó como el diseño acordado):
- **Lilith es la IA**: pestaña, autonomía y chat renombrados a Lilith, núcleo local neuronal; aprendizaje explicado en lenguaje simple.
- **Principiante sin jerga**: TYPE_WINDOW_STATE_CHANGED, SurfaceFlinger, FLAG_NOT_TOUCHABLE, AIDL y pesos solo en Avanzado; Principiante muestra resumen simple.
- **Modo Banco correcto**: oculta HUD/overlays y pausa automatizaciones sin tocar resolución, DPI ni animaciones.
- **Módulos honestos**: catálogo local verificado en el equipo; no se presenta como tienda en línea firmada hasta tener HTTPS firmado real.
- **Temas**: un solo Activo por preset, claros reales con Auto/Día/Noche (verificar en Honor).
- Pendiente de validación en dispositivo real antes de declarar terminado.

## [4.2.0] — 2026-12-24 (versionCode 4200)
Atlas Core v4.2.0 consolida la experiencia Expressive y completa la entrega:
- **Diseño v4.2**: Material 3 Expressive con Carbon y OLED AMOLED reales, tema claro/oscuro/automático, paletas curadas, escala UI persistente y barra flotante predictiva.
- **Panel operativo**: comprobaciones reales, métricas antes/después, guardas térmicas configurables y reversión P-S-E-V-J.
- **Lilith IA local**: decisiones contextuales, explicación simple, aprendizaje local y chat/voz sin compartir datos personales.
- **HUD y pantalla**: HUD adaptable con insets seguros; resolución y DPI independientes con restauración de fábrica/actual.
- **OEM y herramientas**: sensores agrupados, equivalentes honestos, benchmark interpretado y comandos protegidos por privilegios.
- **Distribución segura**: módulos HTTPS firmados por SHA-256/firma, rollback y revocación; canal, respaldo, modo seguro y actualizaciones guiadas.
- **Auditoría práctica**: diario cifrado, filtros/búsqueda, interruptores por función, listas blancas/negras y acciones avanzadas colapsables.
- **Calidad**: pruebas unitarias portables, APK debug/release verificable, SHA-256 y publicación automática de GitHub Actions.

## [4.1.0] — 2026-12-23 (versionCode 4100)
Módulos operativos y experiencia v4.1:
- **Módulos reales**: audio, red, batería, juegos, privacidad y almacenamiento mantienen sondas honestas basadas en Android APIs; no presentan datos simulados como mediciones reales.
- **Modo de usuario**: Principiante oculta comandos técnicos y solo conserva acciones y explicaciones simples; Avanzado conserva listas, diagnosticos y parámetros.
- **Funciones visibles**: widgets, Quick Settings tiles, perfiles por aplicación, recetas rápidas, modo banco, analizadores y exportación de diagnóstico ya forman parte de la superficie funcional.
- **Sincronización local**: Estado, perfiles, recetas y preferencias pueden respaldarse y restaurarse cifrados sin enviar datos a servicios externos.
- **CI y release**: firma obligatoria de release, verificación de `apksigner`, badging `4100/4.1.0`, SHA-256 y publicación automática en GitHub.
- **Compatibilidad**: `schemaVersion = 29` conserva los datos existentes.

## [4.0.4] — 2026-12-23 (versionCode 4004)
Auditoría P0 completa (HUD seguro, DNS privado honesto, criptografía fail-closed y listas para principiantes):
- **HUD independiente de densidad (dp)**: cálculo de insets de barra de estado y navegación en dp con clamp estricto en pantalla que impide tapar el botón/campo Buscar y la barra superior; los toques fuera de la tarjeta pasan al sistema sin bloqueo tanto en el overlay nativo como en el espejo web.
- **DNS privado honesto y activo**: se reporta como ACTIVO en cuanto existe un hostname configurado (`private_dns_specifier` o modo `hostname`), con estados honestos para `off` (desactivado), `opportunistic` (automático/oportunista), `hostname` (activo estricto) y `sin permiso` (falta `ACCESS_NETWORK_STATE`).
- **Criptografía sin secretos hardcodeados**: eliminados todos los fallbacks fijos en `crypto.ts` (`ATLAS-DEVICE-LOCAL-KEY-*`, `atlas-core-local-hmac-*`). La aplicación opera en modo fail-closed si no hay contraseña o genera una clave aleatoria única por dispositivo (`crypto.getRandomValues`) persistida localmente.
- **Limpieza de activos y servidor limpio**: eliminado `public/assets/aistudio` obsoleto y verificado `server.ts` mínimo, libre de secretos e indispensable para el entorno de previsualización.
- **Listas simples en modo principiante**: en modo principiante se muestran elementos esenciales con lenguaje llano y sin jerga técnica; los parámetros avanzados y comandos shell quedan reservados para usuarios avanzados.
- **Workflow Android CI v4.0.4**: artefacto `atlas-core-v4.0.4-release-apk` con `dist/atlas-core-v4.0.4.apk` y `.sha256`, aserción badging de `versionCode = 4004` y `versionName = 4.0.4`, secretos `RELEASE_*` y release automática en tags `v*`. `schemaVersion` permanece en `29`.

## [4.0.3] — 2026-12-23 (versionCode 4003)
Endurecimiento de CI de firma y verificación estricta del artefacto release (APK + espejo web):
- **Versión unificada en `4.0.3` (`versionCode = 4003`)**: actualizada en `app/build.gradle.kts`, `package.json`, `metadata.json`, `docs/modules.json`, `index.html`, `DefaultModuleCatalog.kt`, constantes y textos visibles del espejo web y Android. `schemaVersion = 29` y hashes SHA-256 de los packs v4.0.0 permanecen intactos.
- **Secretos obligatorios en CI**: el workflow `.github/workflows/android.yml` valida al inicio que existan los 4 secretos cargados en GitHub (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`, mapeados a `ATLAS_RELEASE_*` para Gradle), comprobando solo su presencia sin imprimir valores ni continuar en silencio si falta alguno.
- **Rechazo de APK sin firmar**: tras `assembleRelease`, exige `app/build/outputs/apk/release/app-release.apk` y falla inmediatamente si aparece `app-release-unsigned.apk`. Sin fallback a `debug.keystore`.
- **Verificación criptográfica y de metadatos en CI**: valida la firma con `apksigner verify --verbose --print-certs` y comprueba `package = com.atlascore.android`, `versionCode = 4003` y `versionName = 4.0.3` mediante `aapt2`/`aapt dump badging`.
- **Publicación con hash SHA-256 real y GitHub Release en tags**: genera `dist/atlas-core-v4.0.3.apk` y `dist/atlas-core-v4.0.3.apk.sha256`, los sube como artifact `atlas-core-v4.0.3-release-apk` (`if-no-files-found: error`) y publica automáticamente la GitHub Release en pushes de tags `v*` con `softprops/action-gh-release@v2`.
- **Documentación actualizada**: `docs/SIGNING_AND_RELEASE.md` y `README.md` reflejan los nombres de secretos `RELEASE_*` y el proceso de publicación.

## [4.0.2] — 2026-12-23 (versionCode 4002)
Auditoría de preparación para público y correcciones de UI (paridad APK/Web):
- **Etiquetas de versión unificadas**: eliminadas todas las referencias obsoletas a `v3.1.0` / `v2.2` / `0.0.0` en `package.json`, `metadata.json`, `index.html`, `InicioView`, `DiarioView`, `SistemaView`, `GlobalSearch`, `i18n`, `crypto.ts`, `AtlasContext`, `defaults.ts` y `ApexToolsSection.kt`.
- **Tabla de paridad colapsable y exportable**: acordeón cerrado por defecto (accesible, recuerda preferencia en `localStorage` y en preferencias del APK) e incluida en los informes de diagnóstico exportables en **JSON**, **Markdown** y **CSV** sin datos sensibles. Incluye ahora `parityMatrixV400` y `parityMatrixV402` en Compose.
- **HUD flotante sin tapar el encabezado**: respeto de `safe-area-inset-top` / barra de estado (`status_bar_height`), posición inicial por debajo de la barra superior, arrastre limitado dentro del viewport (`minTopY`) y orden de capas correcto (`z-index`) en web y `AtlasOverlayService.kt`.
- **Firma estable de release**: eliminado el fallback a `debug.keystore` en `buildTypes.release`; ahora firma únicamente con secretos `ATLAS_RELEASE_*`. Sin secretos, CI genera un APK claramente marcado como *unsigned*. Añadida guía `docs/SIGNING_AND_RELEASE.md` y endurecido `.gitignore`.
- **Privacidad**: añadido `PRIVACY.md` en el repo y resumen accesible dentro de la app (APK y web) con justificación 1 a 1 de permisos y exportación redactada.
- **Riesgos y descargo de responsabilidad**: avisos claros de Shizuku/ADB/UID 2000, niveles de riesgo, reversibilidad P-S-E-V-J y descargo antes de acciones sensibles en web y Compose.
- **Comprobación real de actualizaciones**: nuevo `UpdateChecker.kt` y botón en espejo web consultando `https://api.github.com/repos/Price627-SAS/atlas-core-android/releases/latest`, con manejo de errores/sin red/límite de API y sin descargas silenciosas.
- **Sin datos de muestra engañosos**: eliminados valores fijos presentados como reales (batería 76%, 34 °C, RAM 5.2/8 GB, disco 84/128 GB, FPS aleatorios etiquetados como «FPS real» y salud 100 ficticia). Ahora muestra lecturas reales del navegador/dispositivo cuando existen y etiqueta explícitamente `No disponible` o `Simulado`.
- **Temas claros reales (WCAG AA)**: corregidos contrastes en `ThemeEngine.kt` y `src/index.css` para las 4 paletas expresivas en modo claro, y el HUD web/overlay ahora adapta su superficie en modo claro sin restos oscuros ilegibles.

## [4.0.1] — 2026-12-23 (versionCode 4001)
- Corrección de compilación CI #20: `ShizukuBridge()` de 0 argumentos en `ContextualAutomationReceiver.kt:51` y paso de `argv: List<String>` real a `executeViaUserServiceOrShell` en `ContextualAutomationReceiver.kt:62` y `OemSettingsScanner.kt:78`.
- `schemaVersion` mantenido en `29` y hashes SHA-256 de módulos preservados.

## [4.0.0] — 2026-12-23 (versionCode 4000) — Apex Singularity
- Material 3 Expressive con 4 paletas curadas (Apex Cyber, Emerald Pulse, Solar Flare, Monochrome Pro), negro puro OLED `#000000` y acento adaptativo.
- `FloatingNavBar` cápsula (4 destinos + Centro Core).
- Agente IA autónomo híbrido (`ApexAiAgent`, 16 herramientas, 3 niveles de autonomía).
- Tienda de Módulos v4.0 (`docs/modules.json` con 6 packs verificados por SHA-256).
- Benchmarks post-partida (`SessionBenchmarkStore`), Escáner OEM (`OemSettingsScanner`) y Automatización contextual (`ContextualAutomationReceiver`).

## [3.1.0] — 2026-12-23 (versionCode 3100) — Apex Ultra
- `SurfaceFlingerFpsProbe` (`--timestats`), `device_config game_overlay` reversible, compilación AOT bajo demanda, `WifiLock` baja latencia, DND nativo, Pixel Shift OLED y Quick Settings Tiles.

## [3.0.0] — 2026-12-23 (versionCode 3000) — Apex Engine
- Automatización Zero-Touch (`GameDetectorAccessibilityService`), `BootRecoveryReceiver`, `IAtlasShellService` AIDL, escala proporcional `wm size/density`, HUD Compose + Mira Táctica, Firewall VPN local y `ThermalGuard`.

## [2.9.5] — 2026-12-23 (versionCode 2905)
- Alineación de tests JVM a `allowlist=` en `AllowlistExecutor.validate`.

## [2.9.4] — 2026-12-23 (versionCode 2904)
- Retorno `Unit` exacto en `EncryptedJournalStore.saveListAtomic`.

## [2.9.3] — 2026-12-23 (versionCode 2903)
- Tipos de producción reales `JournalRepository` y `GameMode`.

## [2.9.2] — 2026-12-23 (versionCode 2902)
- Implementación real de `clearAll` protegido con `Mutex` en diario cifrado.
