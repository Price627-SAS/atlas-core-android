# Auditoría Total Atlas Core (A–L) — Cierre de implementación v4.2.2 (versionCode 4202)

Última actualización: **Cierre de Módulos I + J + K + L** (completando la cobertura A–L en código fuente Kotlin/Compose y espejo web).  
**Regla de honestidad**: ningún módulo se marca como `Verificado en hardware` sin compilación Gradle/CI y prueba real en el dispositivo físico. **Ningún cambio fue sincronizado ni enviado a GitHub.**  
**Versión coherente**: **`4.2.2`** (`versionCode = 4202`) en Gradle, workflow CI (conservando intactos todos los secretos `RELEASE_*`), `docs/modules.json`, catálogo, metadatos, espejo web y UI. `schemaVersion` se mantiene en `29`.

| Módulo | Alcance | Estado Web | Estado Código Kotlin/Compose | Verificación real pendiente |
| --- | --- | --- | --- | --- |
| **A** | Material 3 Expressive, carbono oscuro cian/menta por defecto, Claro completo WCAG AA, un solo «Activo» | Verificado en build web (`defaults.ts`, `index.css`, `InicioView.tsx`, mini vista previa) | Implementado en fuente (`AtlasTheme.kt`, `AtlasCoreScaffold.kt`, `ModuleAThemeInvariantTest.kt`) | Compilación Gradle + inspección visual en Honor real |
| **B** | Lilith IA sin jerga en Principiante; nav «Lilith»; perfiles sin `Hz`/`0.2x` en Principiante; TRIM Honor v4.2.1 (`APPLIED_NO_PROBE`) | Verificado en build web (`App.tsx`, `antiJargon.ts`, `InicioView.tsx`, `DiarioView.tsx`) | Implementado en fuente (`AntiJargon.kt`, `AtlasCoreScaffold.kt`, `PsevjEngine.kt`, `AtlasViewModel.kt`, `ModuleBPanelAndJargonTest.kt`) | JUnit/Gradle + prueba TRIM en Honor real |
| **C** | Voz «Código 12» con alternativa escrita | Implementado (`IaView.tsx` + botón en Hero Lilith con Web Speech API / fallback honesto) | Botón de acceso directo en Hero Lilith | Prueba real con micrófono físico en Android |
| **D** | HUD compacto carbono/cian sin encimarse (insets/cutouts/cabecera/Buscador/barra inferior), posición/opacidad/tamaño persistidos | Implementado y compilado (`src/core/hudBounds.ts`, `ApexHudPreview.tsx`) | Implementado en fuente (`HudBoundsCalculator.kt`, `AtlasHudOverlay.kt`, `AtlasOverlayService.kt`, `ModuleDHudAndPanelTest.kt`) | Prueba real sobre juegos y cutouts en Honor físico |
| **E** | Modo Banco temporal sin tocar resolución/DPI + Resolución y DPI independientes con sonda de relectura | Implementado y probado en `tsx` (`src/core/bankAndDisplay.ts`, `BankAndDisplayPanel.tsx`, fix en `HerramientasView.tsx`) | Implementado en fuente (`BankModeAndDisplayManager.kt`, fix en `AtlasViewModel.kt`, UI en `AtlasCoreScaffold.kt`, `ModuleEGHOemDhizukuTest.kt`) | Compilación Gradle + prueba real de `wm size`/`wm density` y snapshot en Honor |
| **F** | Panel «Comprobar todo» paso a paso, Benchmark real repetible, Guardas térmicas accionables (`≤38 / 39–41 / ≥42 °C`) | Implementado y compilado (`src/core/diagnosticsAndBench.ts`, `InicioView.tsx`) | Implementado en fuente (`RealDeviceBenchmark.kt`, `AtlasViewModel.kt`, `AtlasCoreScaffold.kt`, `ModuleDHudAndPanelTest.kt`) | Compilación Gradle + sensores/benchmark reales en Honor |
| **G** | OEM accionable (batería, inicio automático, overlay, accesibilidad) con sondas reales, Intents seguros y fallback manual | Implementado y probado en `tsx` (`src/core/oemGuides.ts`, `OemAndDhizukuPanel.tsx`, `SistemaView.tsx`) | Implementado en fuente (`OemPermissionGuides.kt`, `AtlasViewModel.kt`, UI en `AtlasCoreScaffold.kt`, `ModuleEGHOemDhizukuTest.kt`) | Pruebas de Intents reales en Honor/MagicOS, Xiaomi, Samsung |
| **H** | Dhizuku real (paquete, binder IPC `GET_BINDER` y permiso API sin estados falsos) separado de Shizuku | Implementado honestamente («Solo en Android» en `src/core/dhizukuStatus.ts` y `OemAndDhizukuPanel.tsx`) | Implementado en fuente (`AndroidManifest.xml`, `DhizukuBridge.kt`, `AtlasViewModel.kt`, UI en `AtlasCoreScaffold.kt`, `ModuleEGHOemDhizukuTest.kt`) | Prueba física con app Dhizuku instalada/activa |
| **I** | Módulos en línea firmados (ECDSA P-256 + SHA-256 con clave pública fijada, rechazo si la firma no coincide, estados honestos, progreso/reversión y diario) | Implementado y verificado con WebCrypto (`src/core/signedCatalog.ts`, `SignedCatalogPanel.tsx`, `ModulosView.tsx`, `docs/modules.json` firmado) | Implementado en fuente (`SignedModuleVerifier.kt`, `AtlasViewModel.kt` `toggleStoreModule`, `ModuleIJKLSignedCleanerTest.kt`) | Descarga HTTPS remota real desde APK en Honor + Gradle |
| **J** | Diario completo anti-jerga en Principiante y detalle técnico colapsable en Avanzado, filtros/búsqueda/exportar, auditoría por sonda, listas editables persistidas, sin tabla de paridad en UI | Implementado (`DiarioView.tsx`, `AuditoriaView.tsx` con leyenda por sonda y listas editables, `SistemaView.tsx` sin paridad) | Implementado en `DiarioScreen`, `AuditoriaScreen` y `SistemaScreen` | Revisión visual integral en APK compilado |
| **K** | Equivalentes propios seguros (limpieza con vista previa y confirmación obligatoria, papelera reversible, archivos grandes, duplicados SHA-256 y puente propio apoyado en Shizuku/Dhizuku) | Implementado y probado en `tsx` (`src/core/storageCleaner.ts`, `StorageCleanerPanel.tsx` en `HerramientasView.tsx`) | Implementado en fuente (`AtlasStorageCleaner.kt`, `AtlasViewModel.kt`, UI con diálogo de confirmación en `AtlasCoreScaffold.kt`, `ModuleIJKLSignedCleanerTest.kt`) | Prueba real sobre archivos y Scoped Storage en Honor |
| **L** | Créditos John (arquitecto) / Lilith (IA local) visibles en Panel, Lilith y Sistema, con licencias OSS y sin tabla de paridad en UI | Implementado en `InicioView.tsx`, `IaView.tsx` y `SistemaView.tsx` → Créditos | Implementado en `InicioScreen`, `IaScreen` y `SistemaScreen` | Inspección visual final en APK compilado |

## Pendientes reales antes de declarar «Verificado en dispositivo»
1. **Compilación Gradle y CI de GitHub**: ejecutar `./gradlew assembleDebug testDebugUnitTest` (no disponible en este entorno web; no se hizo push a GitHub y los secretos `RELEASE_*` siguen intactos).
2. **Validación en Honor físico con `v4.2.2`**: la evidencia previa de John corresponde a `v4.2.1` (incluyendo TRIM `exit=0` sin sonda).
3. **Pruebas físicas específicas**:
   - Modo Banco + `wm size`/`wm density` independientes con sonda de relectura.
   - Intents OEM en Honor/MagicOS, Xiaomi/HyperOS y Samsung/One UI.
   - Dhizuku real (`com.rosan.dhizuku` instalado, binder vivo y permiso API concedido).
   - Catálogo remoto HTTPS real (actualmente verificado con WebCrypto local y manifiesto firmado).
   - Limpieza en `cacheDir`/`externalCacheDir`/`filesDir` y papelera reversible en Android.
   - Micrófono físico «Voz · Código 12» y HUD flotante sobre un juego real con notch/cutout.

## Revisión profunda pantalla por pantalla (Principiante vs Avanzado + maquetación)

Revisión aplicada sobre el espejo web y el código fuente Kotlin/Compose (`v4.2.2` / `versionCode = 4202` / `schemaVersion = 29`, sin sincronización a GitHub y sin OK simulado):

| Pantalla | Estado Web | Estado Kotlin/Compose | Correcciones aplicadas |
| --- | --- | --- | --- |
| **Panel (Inicio)** | Cumplido | Cumplido en código | Hero Lilith, tarjeta «Todo listo» CPU/RAM/Batería, botón «Comprobar todo» degradado, perfiles sin `Hz`/escalas con un solo «Activo», temas Claro/Oscuro, créditos John/Lilith, barra flotante «Lilith». |
| **Juegos** | Cumplido | Cumplido en código | Eliminados en Principiante `GameManager cmd game mode`, `dumpsys`, `PackageManager`, `Compilación ART`, `TYPE_WINDOW`, `UID 2000`, `Hz`, escalas y nombres de paquete (`com.tencent.ig`). |
| **Herramientas** | Cumplido | Cumplido en código | Humanizados `settings put global`, `kill-all`, `FLAG_NOT_TOUCHABLE`, `am force-stop`, `WifiLock`, `ART (90 s)`, `DNS`, `OLED`, `Blur`, `wm size` y modales en Principiante; Modo Banco separado de resolución/DPI. |
| **Lilith IA** | Cumplido | Cumplido en código | Humanizados `runtime cuantizado`, `API key`, `fstrim`, `DNS`, `OLED`, `SHA-256` en cabecera, tarjetas de modelos, pronósticos y respuestas locales. |
| **Módulos** | Cumplido | Cumplido en código | Humanizados `UID`, `LMKd`, `AllowlistExecutor`, `HMAC`, `SHA-256`, `AES-256-GCM`; `SignedCatalogPanel` muestra «Complementos comprobados antes de instalarse» en Principiante. |
| **Diario** | Cumplido | Cumplido en código | Resumen llano, TRIM sin sonda = «Aplicado sin comprobar / no verificado», detalle técnico solo en Avanzado colapsable, `pb-36` / `contentPadding = 32.dp` para no cubrir la última tarjeta. |
| **Auditoría** | Cumplido | Cumplido en código | Eliminados `PackageManager` y `SensorManager` de la vista Principiante; leyenda por sonda y listas editables conservadas. |
| **Sistema** | Cumplido | Cumplido en código | Humanizados `QR`/`JSON`/`blur`/`OLED`/`AES-256-GCM`/`UID 2000`/`DNS`/`P-S-E-V-J`/`SHA-256`/`rollback` en pestañas, privacidad, riesgos, respaldo, toasts e historial; créditos John/Lilith sin tabla de paridad en UI. |
| **Navegación y espaciado** | Cumplido | Cumplido en código | Barra superior extra ahora hace salto limpio (`grid-cols-3 sm:flex-wrap` en web; `chunked(3)` en `AtlasCoreScaffold.kt`) sin recortar «Auditoría» ni «Sistema»; mayor espacio inferior sobre la píldora flotante. |

### Evidencia automática ejecutada en esta corrida
- `ANTI_JARGON_UNIT_TEST_OK`: 0 fugas en 6 muestras densas que cubren `cmd`, `dumpsys`, `UID`, `Hz`, `ART`, `DNS`, `settings put`, `kill-all`, `FLAG_`, `am force-stop`, `WifiLock`, `runtime`, `API key`, `fstrim`, `LMKd`, `zRAM`, `rollback`, `snapshot`, `schema`, `JSON`, `blur`, `OLED`, `SHA`, `ECDSA`, `hash`, `P-S-E-V-J`, `AES`.
- `vite build` y `tsc --noEmit`: sin errores.
- Balance sintáctico de llaves/paréntesis en `AntiJargon.kt` y `AtlasCoreScaffold.kt`: `0 / 0`.
- `schemaVersion = 29` intacto en `AtlasRepository.kt` y `36` referencias `RELEASE_*` intactas en `.github/workflows/android.yml`.
- **Pendiente real**: compilación Gradle/CI y pruebas en dispositivo Honor físico con `v4.2.2`.

## Equivalentes Propios Atlas Core (Módulos E, K y Limpieza RAM)

1. **Equivalentes SD Maid / Buge / Shizuku Next / Dhizuku (Módulo K)**:
   - *SD Maid equivalente*: «Restos de apps quitadas», buscador de archivos grandes, duplicados por SHA-256, limpieza de cachés, papelera reversible y confirmación obligatoria.
   - *Buge equivalente*: gestión de permisos por app, congelar/deshabilitar apps con reversión, cortafuegos local por app y ocultamiento de ajustes sensibles.
   - *Shizuku Next / Dhizuku equivalente*: estado honesto de vías (Shizuku, Dhizuku, ADB), guía de activación y indicador de vía activa (en web marcado honestamente como «Solo en Android»).
2. **Resolución y DPI independientes (Módulo E)**:
   - Selector de resolución segura (`wm size`) y tamaño de pantalla / DPI (`wm density`) estrictamente independientes (cambiar una jamás altera la otra ni Modo Banco/perfiles).
   - Cuenta atrás de 10 segundos con reversión automática si no se confirma.
   - Sonda de relectura y registro cifrado en el diario. En web, selector honesto «Solo en Android» con opciones simuladas.
3. **Limpieza RAM Agresiva con Guardas**:
   - Niveles **Suave / Fuerte / Máxima**.
   - Nivel Máximo exige confirmación explícita de riesgo (puede cerrar procesos y perder trabajo no guardado).
   - Lista protegida intocable: bancos, mensajería elegida, Lilith y sistema (jamás se cierran).
   - Guardas térmicas y de batería que bloquean la limpieza si la temperatura es alta o la batería es baja sin carga.

## Mapa de Rutas y Reorganización de Interfaz (v4.2.2)

1. **Navegación Inferior de 4 Destinos (Barra Píldora Flotante)**:
   - **Panel (`inicio`)**: Resumen de salud, Todo listo, perfiles y accesos rápidos a Pantalla, Rendimiento y Apps.
   - **Juegos (`juegos`)**: Catálogo, Game Intervention, FPS, sesiones y optimización de juegos.
   - **Limpiar (`limpiar`)**: Reúne Memoria RAM (Suave/Fuerte/Máxima con guardas y protegidas) y Archivos/Restos (duplicados, grandes, cachés y papelera).
   - **Lilith (`ia`)**: Núcleo de IA local + **Centro Core secundario** con tarjetas de acceso a:
     - **Complementos (`modulos`)**: Módulos firmados ECDSA P-256 y listas blancas/negras.
     - **Mi teléfono (`sistema`)**: Sistema, temas, QR, copias de seguridad AES-256-GCM y permisos.
     - **Diario (`diario`)**: Historial cifrado AES-256-GCM con sondas y rollback.
     - **Comprobaciones (`auditoria`)**: Auditoría de apps y Doze.
2. **Buscador Global («Buscar funciones» / Ctrl+K)**:
   - Permite encontrar por palabras llanas (limpiar, pantalla, banco, memoria, permisos, diario...) y navega a la función exacta de manera instantánea.

## Cierre de Navegación Regresar/Avanzar y Reversibilidad Función por Función (Web + Android Compose)

1. **Navegación con historial coherente y volver predictivo**:
   - **Web (`src/core/navigation.ts`, `src/App.tsx`, `src/core/AtlasContext.tsx`)**: historial interno sin duplicar rutas consecutivas, barra superior con botón **«Volver»**, botón **«Adelante»**, migas de pan (`Panel › Pantalla`, `Lilith › Diario`, `Limpiar › Memoria RAM`), accesos rápidos en `Panel` (Limpiar, Pantalla, Modo Banco, Memoria, Diario, Comprobar todo) y redirección limpia de vistas heredadas hacia el Hub de Lilith.
   - **Android Compose (`AtlasCoreScaffold.kt`, `AndroidManifest.xml`)**: `android:enableOnBackInvokedCallback="true"` + `BackHandler`, barra con botones **«Volver»** / **«Adelante»** y migas de pan, barra flotante de 4 destinos (`Panel / Juegos / Limpiar / Lilith`), `LimpiarScreen` dedicado (3 subpestañas: Memoria RAM, Archivos y cachés, Restos de apps), categorías claras en herramientas (`Pantalla`, `Rendimiento`, `Apps y permisos`, y `Avanzado` oculto en Principiante) y Hub de Lilith en `IaScreen`.

2. **Reversibilidad función por función y doble confirmación en irreversibles**:
   - Banner global **«Revertir»** visible tras cualquier cambio reversible en Web y Android (`lastReversibleAction`), además de **«Restaurar anterior»** y **«De fábrica»** / **«Restaurar de fábrica»** en resolución, DPI, perfil equilibrado, tema, juegos, permisos por app y listas permitidas.
   - Acciones irreversibles o de alto impacto marcadas **`(No se puede deshacer)`** con casilla de doble confirmación obligatoria antes de ejecutarse: **Vaciar papelera permanente**, **Limpieza RAM Máxima**, **Limpiar diario** y **Restablecer todo Atlas Core**.

3. **Comprobaciones reales ejecutadas en esta sesión (sin OK simulado ni push a GitHub)**:
   - `vite build` y `tsc --noEmit`: compilación web y chequeo de tipos aprobados sin errores.
   - Pruebas unitarias TypeScript (`tsx`): aprobadas sobre historial `Volver`/`Adelante`, aislamiento estricto de Modo Banco frente a resolución/DPI, limpieza con confirmación y papelera reversible, guardas térmicas de RAM y filtro anti-jerga en Principiante.
   - Verificación estructural Kotlin: llaves `{}` y paréntesis `()` balanceados en los 8 archivos `.kt` modificados; `versionName = "4.2.2"`, `versionCode = 4202`, `schemaVersion = 29`, `android:enableOnBackInvokedCallback="true"` y 36 referencias `RELEASE_*` conservadas en `.github/workflows/android.yml`.
   - **Pendientes reales**: compilación Gradle del APK (`./gradlew assembleDebug testDebugUnitTest`) y validación física en el Honor con `v4.2.2`.


