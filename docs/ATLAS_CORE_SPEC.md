# Atlas Core — Especificación y Manual Técnico (v4.3.0)

- **Nombre único:** Atlas Core
- **Paquete:** `com.atlascore.android`
- **Repositorio:** `Price627-SAS/atlas-core-android`
- **Versión:** `4.3.0` (`versionCode = 4300`)
- **Créditos:** Desarrollado por John · Price627-SAS.
- **Frase:** «Tu equipo, en su mejor punto.»
- **Compatibilidad:** `minSdk = 29` (Android 10), `compileSdk = 35` / `targetSdk = 35` (universal puro Kotlin/JVM compatible con `arm64-v8a`, `armeabi-v7a`, `x86_64`). *Nota CI:* AGP 8.7.3 soporta oficialmente hasta API 35; API 36 se sondea en GitHub Actions sin romper el build.

## Novedades de Atlas Core v4.3.0 (Fase 0, Fase 1 P0 y P1)
1. **Fase 0 — Gradle Wrapper y CI desacoplado:** Wrapper `8.10.2` versionado; job `ci` sin secretos `RELEASE_*` (`contents: read`); release firmada y `publish-release` (`contents: write`, `make_latest: "true"`) solo en tags `v*`.
2. **Fase 1 P0 (SEC-01 / CLN-01 / NET-01 / PRV-01):** Verificación ECDSA P-256 + SHA-256 en tiempo constante con anti-rollback y revocación; limpieza SAF verificada antes de borrar con `freedBytes = 0` hasta vaciar papelera; cortafuegos VPN local dual-stack (`10.0.0.2/32 + fd00:4154::2/128`, rutas `0.0.0.0/0` y `::/0`); retiro de IA externa muerta, `PRIVACY.md` 1:1 y Safe-Guard de 20 s tras reinicio.
3. **P1 — Estabilidad y paridad:** `ShizukuBridge` sin fallback silencioso ni bucles tras `DENIED`; confirmación explícita en todos los niveles de Boost; diálogo Safe-Guard expuesto en UI; timeout anti-ANR en `BootRecoveryReceiver`; cancelación de corrutinas en `onCleared()`; paridad dual-stack en Juegos/Herramientas/Sistema.
4. **Fix CI #75:** `V423UpgradeComprehensiveTest` actualizado al método real `DiagnosticSanitizer.sanitize(...)`.

## Correcciones críticas Honor/MagicOS y verificación real (base v2.8.0–v4.3.0)
1. **Verificación de efecto real (`EffectVerifier`) — cero falsos OK por `exit=0`:**
   - **Desenfoque de ventanas («Sin blur» / «Blur»):** comprueba `settings get global disable_window_blurs` **y** el estado vivo del compositor (`WindowManager.isCrossWindowBlurEnabled`, API 31+). Si Honor/MagicOS escribe `"1"` pero mantiene blur activo (o no lo expone), se marca fallo honesto con etiqueta **«Bloqueado por OEM / Requiere root»**.
   - **Tasa de refresco (`60 / 90 / 120 Hz`):** verifica equivalencia numérica (`"120.0" == 120`), modos reales soportados por el panel (`Display.supportedModes`) y la frecuencia real activa (`Display.refreshRate` ±6 Hz), intentando además `min_refresh_rate` dentro de allowlist. Si el OEM/LTPO la ignora, indica fallo honesto y ofrece abrir **Ajustes de pantalla**.
   - **SystemUI (`pkill -TERM com.android.systemui`):** `exit=1` o PID sin cambio reportan honestamente **«Bloqueado por OEM / Requiere root»** sin simular éxito.
2. **Alternativas seguras sin root:**
   - Botón **«Contraer cortina»** (`cmd statusbar collapse`, permitido en allowlist sin argumentos).
   - Accesos directos a **Ajustes de Accesibilidad** y **Ajustes de Pantalla**.
3. **Guía in-app de `WRITE_SECURE_SETTINGS` y puentes activos:**
   - Estado real (`hasWriteSecureSettings`), botón **1-toque vía Shizuku** (`pm grant <packageName> android.permission.WRITE_SECURE_SETTINGS`, restringido estrictamente al propio paquete en allowlist) y **comando ADB copiable**.
   - **Shizuku** (obligatorio para acciones avanzadas) y **Dhizuku** (opcional, con detección real y enlace oficial a GitHub).
4. **Etiqueta «Requiere root» honesta:** solo en funciones donde Android/OEM realmente bloquea UID 2000 (gobernadores CPU/GPU/zRAM/`lmkd`, `pkill SystemUI` en MagicOS/HyperOS y blur ignorado por compositor OEM).
5. **Esquema DataStore `schemaVersion = 29`**, preservando el tema, perfil, icono, escala y ajustes de pantalla elegidos por el usuario.

## Checklist de aceptación en teléfono real Honor/MagicOS (v4.3.0)
- [ ] **Apariencia, icono y escala:** 13 temas aplican cambios reales, negro AMOLED puro, variante de icono y escala global persisten tras reiniciar.
- [ ] **Migas de pan y frases diarias:** Sin truncado ni falta de contraste en temas oscuros/claros; frases rotan al cambiar de pestaña y se pueden desactivar.
- [ ] **Limpiador y `Android/data` · `Android/obb`:** Explicación clara de permisos MagicOS, SAF/Shizuku, papelera reversible y doble confirmación al borrar permanentemente.
- [ ] **Boost *Suave / Fuerte / Máxima*:** RAM real antes/después y doble confirmación en *Máxima*.
- [ ] **Persistencia tras reinicio:** Resolución, DPI, ancho mínimo, tema, icono, escala y perfil *Ajuste automático* se mantienen tras reiniciar.
- [ ] **HUD flotante:** Píldora mínima, escala real `0.55`–`1.25`, bordes con imán y sin tapar encabezado/Buscar/barra inferior.
- [ ] **Redirecciones:** *Servicios en ejecución*, batería sin restricciones, permisos y opciones de desarrollador abren la pantalla correcta en MagicOS.
- [ ] **Sin blur / Blur:** Si MagicOS mantiene `isCrossWindowBlurEnabled=true` tras escribir `1`, Diario marca fallo honesto con «Requiere root» (sin falso OK).
- [ ] **60 / 90 / 120 Hz:** Muestra modos reales del panel y `Display.refreshRate`; si MagicOS/LTPO lo ignora, falla honestamente y abre Ajustes de pantalla.
- [ ] **SystemUI `pkill` `exit=1`:** Reporta fallo honesto con «Bloqueado por fabricante»; **Contraer cortina** (`cmd statusbar collapse`) es la única alternativa segura mostrada.
- [ ] **Diario Principiante:** Sin comandos crudos ni hashes SHA; acciones sin sonda aparecen como **«No verificado»**.
- [ ] **`WRITE_SECURE_SETTINGS`:** Botón 1-toque vía Shizuku concede y verifica realmente, o comando ADB copiable funciona.
- [ ] **Shizuku / Dhizuku y CPU/GPU/zRAM:** Estados honestos sin prometer escritura kernel sin root.

*Nota honesta: las capturas finales de pantalla se incorporarán después de completar las pruebas físicas en el dispositivo Honor (MagicOS).*

## Correcciones críticas de prueba real (v2.7.0)
1. **Tema automático Auto/Día/Noche (`ThemeResolver`):** Sigue `isSystemInDarkTheme()` **y** horario nocturno (`19:00–06:59`) cuando el usuario elige `Auto`, persiste en DataStore (`schemaVersion = 27` sin sobrescribir la elección explícita de usuarios v2.6), y mantiene **4 temas oscuros + 4 claros + Material You** coherentes con la identidad Carbon verdosa (`#0E1113/#161B1F/#34BFA4`), sin acentos azules claros inesperados.
2. **Escalas optimizadas (`0.0x`–`1.0x`) y «Todo listo» respetuoso:**
   - Nueva escala **`0.0x`** soportada en `AnimationScale`, `AllowlistExecutor` y lectura/verificación.
   - Ningún perfil predeterminado abusa de `0.5x`: `Jugar`/`Rendimiento` → `0.0x`, `Ahorro`/`Viaje`/`Noche`/`Privacidad` → `0.1x`, `Diario`/`Trabajo`/`Estudio` → `0.2x`, `Equilibrado` → `1.0x`.
   - **Todo listo** respeta el perfil activo y la escala preferida del usuario (`resolveTodoListoTarget`), nunca impone `0.5x` ni borra personalizaciones, y en segunda pasada responde «Ya está óptimo según tu selección».
3. **Verificación real antes/después (sin falsos OK):**
   - `executeValidatedFeatureCommand` acepta `beforeArgv` y `customVerify`.
   - `SystemUI`: verifica cambio real de PID con `pidof com.android.systemui`; si el OEM lo bloquea, marca `FAILED_VERIFICATION` honestamente.
   - `Wi-Fi throttle`: verifica antes y después en `onToggle`, `onApply` y `onRestore`.
   - `Standby`, `AppOps` (`RUN_IN_BACKGROUND`) y `Congelar` (`pm list packages -d`): verificación real del estado resultante.
   - Si no existe lectura posterior disponible (ej. `cmd package compile`), lo etiqueta explícitamente sin fingir verificación de estado.
4. **Juegos:** Separa **Instalados en este equipo (accionables)** de **Catálogo no instalado (colapsado y desactivado)**; `applyGameMode` y `compileGameArt` comprueban `PackageManager` antes de invocar Shizuku para evitar `ROLLED_BACK` por paquetes ausentes.
5. **Rendimiento de navegación:** `collectAsState()` fuera de `items {}`, claves estables (`key = { ... }`), `remember` para filtros, paginación en Auditoría (`18` por página + «Cargar más»), IO fuera del hilo principal, `app/src/main/baseline-prof.txt` (reglas seguras de clase para ART), y R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) en `release`.
6. **`fstrim` con reintento al enfriar y firma debug estable en CI:**
   - Si la temperatura supera `38 °C`, `fstrim` puede programarse para reintento automático único al enfriar (`≤38 °C` y batería ≥30% o carga).
   - GitHub Actions cachea `~/.android/debug.keystore` (`atlas-core-stable-debug-keystore-v1`) para permitir actualizaciones sobre la instalación previa sin conflicto de firma.

## Herramientas de optimización y métricas (honesto)
- **Aclaración:** Android Studio Profiler, Perfetto, Macrobenchmark, LeakCanary y `StrictMode` (`app/src/debug/java/com/atlascore/android/DebugStrictModeInitializer.kt`) son herramientas de auditoría/desarrollo; **no** agregan telemetría ni dependencias de depuración en `release`.
- **Estado de mediciones:**

| Métrica | Web (medido aquí) | APK v2.7.0 (teléfono real / CI) |
| --- | --- | --- |
| Compilación TypeScript / Vite | OK (`tsc --noEmit` + `vite build`) | Pendiente en GitHub Actions |
| Arranque frío (TTID) | Instantáneo SPA | Pendiente medir con Perfetto / Macrobenchmark |
| Navegación / scroll / jank | Fluido 60 fps | Pendiente medir tras instalar APK + Baseline Profile |
| RAM (PSS) | N/A | Pendiente medir con Android Studio Profiler |
| Tamaño APK (`atlas-core-debug.apk`) | N/A | Se imprimirá en el log del workflow `android.yml` |

## Checklist de aceptación en teléfono real (v2.7.0)
- [ ] **Auto / Día / Noche:** Auto cambia según tema del sistema y horario `19:00–06:59`, persiste al cerrar/reabrir y no muestra secciones azules inesperadas.
- [ ] **Todo listo:** Con perfil `Jugar (0.0x)` o `Ahorro (0.1x)` o selección personalizada, Todo listo **no impone `0.5x`** y la segunda pasada indica «Ya está óptimo».
- [ ] **Escala `0.0x`:** Aplica y verifica las 3 claves globales sin `exit=-1`.
- [ ] **Juegos:** Solo los instalados aparecen activables; el catálogo no instalado está aparte/desactivado y no genera `ROLLED_BACK`.
- [ ] **SystemUI y Wi-Fi throttle:** Verificación real antes/después (si OEM bloquea `pkill`, reporta `FAILED_VERIFICATION` honestamente).
- [ ] **`fstrim` al enfriar:** Con `>38 °C` se pospone; al bajar `≤38 °C` reintenta una vez y limpia el flag.
- [ ] **Firma estable CI:** Instalar v2.7.0 encima de la próxima compilación CI sin desinstalar.
- [ ] **Scroll/Auditoría:** Paginación de 18 elementos y navegación fluida entre las 5 pestañas + hoja Más.
