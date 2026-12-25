# Changelog — Atlas Core

Todos los cambios relevantes del APK nativo (`com.atlascore.android`) y del espejo web.

## [4.2.8] — 2026-12-25 (versionCode 4208)
Reubicación ergonómica de **Accesos rápidos** en la parte superior del Panel (Android y espejo web):
- **Accesos rápidos arriba y sin duplicar**: barra compacta con iconos + etiquetas cortas (Limpiar, Pantalla, Memoria, Modo Banco, Diario, Juegos, Módulos y Sistema) situada justo debajo del encabezado del Panel y antes de la tarjeta de Lilith / «Todo listo», visible sin hacer scroll; eliminadas las secciones duplicadas de abajo («Accesos rápidos» inferior y «Herramientas principales»). «Comprobar todo» no se repite dentro de Accesos rápidos.
- Mantiene intactos `schemaVersion = 29`, el catálogo firmado ECDSA P-256 `4.2.3`, `revocationVersion = "4.2.3"`, los 4 secretos `RELEASE_*`, `gemini-3.5-flash-lite`, sin permiso de cámara y sin «Código 12».

## [4.2.7] — 2026-12-25 (versionCode 4207)
Integración de extremo a extremo de **Lilith IA con herramientas internas**, confirmación proporcional al riesgo y 4 correcciones de raíz (`schemaVersion = 29` conservado, catálogo ECDSA P-256 `4.2.3` y secretos `RELEASE_*` intactos):
- **Herramientas internas de Lilith (`LilithToolRegistry.kt` / `src/core/lilithTools.ts`)**: registro cerrado tipado de 11 funciones reales (`navigate_section`, `get_device_status`, `get_permissions_status`, `open_permission_settings`, `run_full_check`, `set_theme_preset`, `set_ux_mode`, `apply_profile`, `unfreeze_app`, `freeze_app`, `reset_lilith_preferences`), validación estricta de nombre y argumentos, bloqueo de paquetes críticos, sin comandos arbitrarios ni URLs libres.
- **Confirmación proporcional al riesgo y diario auditable**: `LOW` (lectura sin mutación u opt-in revocable por herramienta individual, apagado por defecto), `MEDIUM`/`HIGH` (diálogo con consecuencias, args redactados y timeout 60 s = denegar), `CRITICAL` (doble confirmación obligatoria). Diario de acciones de Lilith con filtros por riesgo, botón `Revertir cambio` (solo cuando es seguro y existe snapshot previo) y revocación de aprobaciones individuales.
- **Corrección autostart (`3/4` falso negativo)**: `OemPermissionGuides.summarizePermissions()` separa `GRANTED`/`DENIED` de `NOT_VERIFIABLE` (`UNKNOWN`), evitando contar inicio automático como denegado (`3/3 verificables · 1 manual`).
- **Modelo Gemini por defecto y migración**: cambiado a `gemini-3.5-flash-lite` con `migrateGeminiModelIfNeeded()` (migra el default anterior `gemini-2.5-flash` y modelos obsoletos `gemini-1.5-*`/`2.0-*`/`gemini-pro`, respetando elecciones manuales válidas).
- **Correcciones HTTP 400 de Gemini**: normalización estricta (`contents[0].role = "user"`, fusión de turnos consecutivos del mismo rol, eliminación de partes vacías/errores/caracteres de control), `systemInstruction` camelCase, `functionResponse` como objeto JSON, limpieza del prefijo `models/` y fallback único no ciego solo cuando 400 rechaza combinar herramientas.
- **Búsqueda web con citas y clima honesto**: etiqueta de origen (`Herramienta interna` / `Búsqueda web` / `Conocimiento del modelo` / `Modo local honesto`), enlaces clicables seguros (`https://`/`http://`), fecha/hora con zona horaria y compuerta honesta para clima/datos en vivo sin inventar información.

## [4.2.6] — 2026-12-25 (versionCode 4206)
Corrección de la única prueba JUnit fallida en CI run #54 (`V423UpgradeComprehensiveTest > version423PreservesSchemaVersion29`, `schemaVersion = 29` conservado):
- **Causa raíz**: en `:app:testDebugUnitTest`, `BuildConfig.VERSION_NAME` incluye el sufijo `"-debug"` (`versionNameSuffix = "-debug"` en `app/build.gradle.kts`), por lo que la aserción estricta `assertEquals("4.2.5", BuildConfig.VERSION_NAME)` recibía `"4.2.5-debug"`.
- `V423UpgradeComprehensiveTest.kt` y `V420ExpressiveReleaseTest.kt`: ahora eliminan `"-debug"`, validan formato semver `major.minor.patch`, comprueban la fórmula exacta `VERSION_CODE == major*1000 + minor*100 + patch` (sin hardcodear versiones que se rompan en cada bump), verifican monotonicidad (`>= 4206`) y mantienen `schemaVersion = 29`.
- Versión unificada a `4.2.6` (`4206`) en Gradle, CI, metadatos y espejo web; firma ECDSA P-256 del catálogo (`4.2.3`) y secretos `RELEASE_*` intactos.

## [4.2.5] — 2026-12-25 (versionCode 4205)
Corrección de las 4 pruebas JUnit fallidas (CI run #53, `schemaVersion = 29` conservado, sin debilitar seguridad ni borrar funciones):
- `RealDeviceBenchmark.kt`: restauradas las etiquetas honestas de `PanelCheckStatus` (`Verificado` / `Aplicado` / `Sin comprobar` / `No disponible` / `Falló`) alineadas con `ModuleDHudAndPanelTest` y el espejo web.
- `DiagnosticSanitizer.kt`: unificado el marcador redactado a `[API_KEY_REDACTADA]` en paridad 1:1 con `SafeStartupTest` y `src/core/crypto.ts`.
- `AllowlistExecutor.kt`: excepción exacta y estricta para `pm grant com.atlascore.android(.debug) android.permission.WRITE_SECURE_SETTINGS` vía `wl.pm_grant_wss`, manteniendo `bl.atlas` activo contra congelado, parada o desinstalación.
- Pruebas y metadatos (`build.gradle.kts`, CI, `V420ExpressiveReleaseTest`, `V423UpgradeComprehensiveTest` y espejo web) actualizados a `4.2.5` (`4205`); firma ECDSA P-256 del catálogo (`4.2.3`) y secretos `RELEASE_*` intactos.

## [4.2.4] — 2026-12-25 (versionCode 4204)
Corrección de compilación Kotlin (CI run #52, `schemaVersion = 29` conservado, sin borrar funciones):
- `AtlasStorageCleaner.kt`: se pasó `isBeginner = true` en `DiagnosticSanitizer.redactFilePath` dentro de `CleanerFileItem.redactedPath` y se añadió `AtlasStorageCleaner.formatBytes(bytes: Long): String`.
- `AtlasCoreScaffold.kt`: asegurado argumento `String` no nulo en el aviso de voz de Lilith (`voiceState.statusText.orEmpty()`).
- `AtlasViewModel.kt`: se importó `RealPermissionState` y se reemplazó `it.granted` por `it.state != RealPermissionState.GRANTED` / `it.state.name`; lectura segura de `entry.keyPath` con variable local inmutable antes de `startsWith`/`removePrefix`.
- Espejo web, metadatos, pruebas de versión y CI sincronizados a `4.2.4` (`4204`), manteniendo intacta la firma ECDSA P-256 del catálogo (`4.2.3`) y los secretos `RELEASE_*`.

## [4.2.3] — 2026-12-25 (versionCode 4203)
Actualización integral en APK Kotlin/Compose y espejo web (`schemaVersion = 29` conservado):
- **Lilith IA interactiva y clave segura**: historial multiconversación persistente (crear, renombrar, borrar con confirmación), selector de proveedor y modelo (Local honesto, Gemini, Groq, compatible OpenAI con streaming SSE, reintentar, detener y copiar), confirmación previa de envío y resguardo seguro de la API key (Android Keystore AES-256-GCM en APK; memoria RAM de sesión en web).
- **Dhizuku real en Mi teléfono**: distinción entre `ACTIVE_READY` y `ACTIVE_NO_PERMISSION` con botón accionable de solicitud de permiso y guía clara en modo Principiante.
- **Limpiador real por seguridad de ruta**: escaneo real (`StorageManager`/`StorageStatsManager`/SAF/`MediaStore` en Android; File System Access/webkitdirectory en web) con progreso, cancelación, clasificación `SAFE_CLEAN` / `MANUAL_REVIEW` / `PERSONAL_PROTECTED` (bloqueando fotos, documentos, bancos y mensajería) y papelera reversible con restauración individual o por lote.
- **Tienda de 48 módulos firmados**: expansión a 48 módulos reales en 11 categorías verificados con ECDSA P-256 + SHA-256 y lista de revocados firmada, detalle llano + técnico colapsable, confirmación según riesgo e indicador honesto «Solo en Android» cuando aplica.
- **Congelar / Descongelar apps garantizado**: sección destacada **«Congeladas ahora»** siempre visible con **«Descongelar»** / **«Descongelar todas»**, bloqueo de apps críticas (`com.atlascore.android`, `com.rosan.dhizuku`, bancos, mensajería), confirmación al congelar, sonda `PackageManager` en Android y guía manual por si el OEM revoca la vía.
- **Pulido visual hero Lilith + 12 comprobaciones y Test de rendimiento**: nuevo avatar vectorial `LilithAvatar`, botón interactivo «Código 12» explicado en lenguaje llano, las **12 comprobaciones** reales de «Comprobar todo» (con resumen honesto y botón de acción por cada una) y comparativa histórica **Actual vs. Anterior vs. Óptimo/Esperado** en el test de rendimiento.

## [4.2.2] — 2026-12-24 (versionCode 4202)
Alineación de versión tras evidencia real de John en Honor (`v4.2.1`) e implementación de **Módulos D + F** (pendiente de compilar en Gradle/CI y de probar en el Honor físico):
- **Alineación honesta de versión (`4.1.0/4100 → 4.2.2/4202`)**: el repositorio estaba detrás de la evidencia Honor `v4.2.1`; se actualiza de forma coherente a la siguiente versión de desarrollo sin afirmar que este APK ya se probó en el teléfono físico. `schemaVersion` se mantiene en `29`.
- **Navegación y lenguaje llano**: la barra inferior flotante cambia «Centro Core» por **«Lilith»** con su icono tanto en web como en Compose; en modo Principiante los perfiles muestran etiquetas llanas («Fluidez alta», «Ahorro de batería», etc.) sin `Hz` ni escalas `0.2x`.
- **Módulo D — HUD sin encimarse**: HUD compacto carbono/cian arrastrable con cálculo determinista de límites seguros (`HudBoundsCalculator.kt` / `hudBounds.ts`) que respeta barras del sistema, muescas/cutouts, cabecera, botón Buscar y barra inferior flotante. Persiste posición, estado contraído (píldora), opacidad y tamaño; cero jerga en Principiante.
- **Módulo F — Panel «Comprobar todo», benchmark real y guardas térmicas**:
  - «Comprobar todo» ejecuta comprobaciones reales paso a paso (batería, temperatura, almacenamiento, memoria, permisos, módulos) con estados honestos (`Verificado con sonda` / `Aplicado` / `Sin sonda` / `No disponible` / `Falló`), resumen llano en Principiante y detalle técnico colapsable en Avanzado.
  - Benchmark real y repetible (CPU, memoria, IO local y cadencia de fotogramas real en web; CPU/memoria/StatFs real en Android) sin puntuaciones ni FPS inventados.
  - Guardas térmicas accionables con umbrales claros (`≤38 °C Normal`, `39–41 °C Precaución`, `≥42 °C Crítico`), pausa automática/manual de tareas pesadas, alerta llana a Lilith y registro limpio en el diario.

## [4.1.0] — 2026-12-23 (versionCode 4100)
Expansión de módulos declarativos, widgets, Tile QS, respaldo SAF, perfiles por app, recetas, modo banco, analizador y eliminación de tabla de paridad de la UI:
- **Módulos declarativos reales**: integración y expansión en APK y web de módulos ejecutables de audio, red, batería, juegos, privacidad y almacenamiento con P-S-E-V-J, verificación y rollback.
- **Widgets AppWidget y Tile QS**: widgets Android reales con RemoteViews y TileService en Ajustes rápidos con alternancia segura y `requestAddTileService`.
- **Respaldo SAF y Novedades**: pantalla de respaldo visible con verificación de checksum/schema y sección «Novedades» con el changelog integrado.
- **Perfiles por App, Recetas y Modo Banco**: asignación por paquete con P-S-E-V-J, recetas declarativas guiadas y temporizador de compatibilidad bancaria sin acceso a datos privados.
- **Analizador de Almacenamiento y Permisos**: visualización con StorageStatsManager/PackageManager y permisos peligrosos agrupados con exportación desde Diagnóstico.
- **Eliminación de la tabla de paridad en UI**: retirada completa de la tabla y acordeón de la interfaz visual, conservando únicamente su exportación en Diagnóstico (JSON, Markdown y CSV redactada).
- **Simplificación para Principiante**: ocultación de listas y detalles técnicos complejos en modo principiante, priorizando tarjetas limpias y acciones recomendadas.
- **Versión unificada 4.1.0 (versionCode 4100)**: actualizada en Gradle, metadatos, espejo web, workflow Android CI y documentación. `schemaVersion` permanece en 29.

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
