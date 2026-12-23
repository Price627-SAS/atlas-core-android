# ATLAS CORE v3.1.0 ("APEX ULTRA") — ANEXO TÉCNICO DEFINITIVO (TECHO UID 2000)

**Proyecto:** Atlas Core (`com.atlascore.android`)  
**Base requerida:** Atlas Core v3.0.0 ("Apex Engine") ya compilado y sincronizado.  
**Objetivo:** Integrar el bloque final de capacidades reales permitidas por Android sin root (UID 2000 + APIs nativas), manteniendo paridad estricta con el espejo web React/TypeScript (`tsc --noEmit`) y rollback atómico en `EncryptedJournalStore`.

---

## INSTRUCCIÓN DE EJECUCIÓN PARA GOOGLE AI STUDIO
Implementa este Anexo Técnico v3.1.0 sobre la base existente de v3.0.0 en fases ordenadas, verificando que `tsc --noEmit` y toda la suite de pruebas JUnit pasen sin errores en cada paso. No modifiques ni rompas `AllowlistExecutor`, `PsevjEngine`, `ThermalGuard`, `EncryptedJournalStore` ni la compatibilidad con MagicOS/Honor (`--mode 1/2/3`).

---

## 1. TELEMETRÍA REAL DE FPS (`SurfaceFlinger TimeStats`)
Objetivo: Mostrar en el HUD flotante (`AtlasOverlayService`) los **FPS reales presentados** por el juego cuadro a cuadro, en lugar de mostrar únicamente la tasa de refresco (Hz) de la pantalla.

### 1.1 Implementación en `core/system/SurfaceFlingerFpsProbe.kt`
- Ejecutar mediante `AtlasShellUserService` (Shizuku UID 2000) únicamente mientras una sesión de juego y el HUD estén activos:
  - **Iniciar captura:** `dumpsys SurfaceFlinger --timestats -clear -enable`
  - **Muestreo periódico (cada 1000 ms en `Dispatchers.IO`):** `dumpsys SurfaceFlinger --timestats -dump`
  - **Parseo seguro:** Extraer el valor `averageFPS` (o calcular desde `presentToPresent` histogram) correspondiente al paquete del juego activo; si el OEM bloquea o devuelve vacío el dump, degradar limpiamente mostrando la tasa de refresco del `Display` sin lanzar excepciones.
  - **Detener al salir del juego (Rollback obligatorio):** `dumpsys SurfaceFlinger --timestats -disable`

---

## 2. GAME INTERVENTIONS NATIVAS SIN DEFORMAR UI (`device_config game_overlay`)
Objetivo: Aplicar downscale interno del renderizado 3D y límite de FPS por juego usando la API nativa de Android 12–16+ sin alterar `wm size` global (evitando recortes en barras de estado o controles táctiles).

### 2.1 Extensión de `AllowlistExecutor.kt` y `EffectVerifier.kt`
- **Comando de aplicación por paquete:**
  - Perfil Apex Rendimiento (`85%` o `75%` escalado 3D + 120 FPS):
    `device_config put game_overlay <pkg> mode=2,downscaleFactor=0.85,fps=120:mode=3,downscaleFactor=0.65,fps=60`
    seguido de `cmd game set --mode 2 <pkg>`.
- **Rollback obligatorio al salir del juego:**
  - `device_config delete game_overlay <pkg>`
  - `cmd game set --mode 1 <pkg>`
- **Fallback automático:** Si `EffectVerifier` detecta que el firmware del fabricante (ej. capas OEM modificadas) ignora `device_config game_overlay`, usar el escalado proporcional `wm size` + `wm density` de v3.0.0 como respaldo.

---

## 3. COMPILACIÓN AOT BAJO DEMANDA (`cmd package compile`) + `Standby Buckets`
Objetivo: Eliminar tirones (*shader/DEX stuttering*) al iniciar juegos pesados y restringir el consumo en segundo plano sin matar procesos críticos.

### 3.1 Optimizador AOT en la ficha de cada juego (`JuegosView` + `AllowlistExecutor`)
- Añadir botón **"Optimizar Código AOT"** en el detalle de cada juego:
  - Ejecuta vía `AtlasShellUserService`: `cmd package compile -m speed-profile -f <pkg>` (con opción avanzada `-m everything`).
  - Mostrar progreso en UI y registrar resultado en `EncryptedJournalStore`.
- **Hibernación suave de apps en segundo plano durante la partida:**
  - Guardar bucket original con `am get-standby-bucket <pkg_bg>`.
  - Aplicar durante el juego: `am set-standby-bucket <pkg_bg> restricted` y `cmd appops set <pkg_bg> RUN_ANY_IN_BACKGROUND ignore`.
  - Restaurar al salir del juego el bucket original (`active` / `working_set`) y `cmd appops set <pkg_bg> RUN_ANY_IN_BACKGROUND allow`.

---

## 4. RED DE BAJA LATENCIA (`WifiLock`) Y MODO NO MOLESTAR (`DND Policy`)
Objetivo: Reducir el *jitter* en partidas online y evitar interrupciones por llamadas o banners flotantes.

### 4.1 `NetworkLatencyController.kt` (`core/network/`)
- Solicitar permiso `android.permission.WAKE_LOCK` y `android.permission.ACCESS_WIFI_STATE` en `AndroidManifest.xml`.
- Al iniciar una sesión de juego en Wi-Fi, adquirir un `WifiManager.WifiLock` con `WifiManager.WIFI_MODE_FULL_LOW_LATENCY` (API 29+) y liberarlo (`lock.release()`) inmediatamente al salir del juego.

### 4.2 Silenciador de distracciones (`NotificationPolicyController.kt`)
- Declarar `android.permission.ACCESS_NOTIFICATION_POLICY`.
- Si el usuario activa **"Bloquear llamadas y banners en partida"** y concedió acceso a No Molestar:
  1. Guardar `interruptionFilter` actual de `NotificationManager`.
  2. Activar `INTERRUPTION_FILTER_PRIORITY` (o `ALARMS`) durante la partida.
  3. Restaurar el filtro original al salir del juego.

---

## 5. PROTECCIÓN ANTI-QUEMADO OLED (`Pixel Shift`) EN EL HUD FLOTANTE
Objetivo: Proteger pantallas AMOLED/OLED durante sesiones largas cuando el HUD flotante o la Mira Táctica permanecen visibles.

### 5.1 Actualización de `AtlasOverlayService.kt` y `AtlasHudOverlay.kt`
- Implementar un temporizador ligero (`LaunchedEffect` cada `45_000L` ms) que desplace suavemente las coordenadas `(x, y)` del contenedor `WindowManager.LayoutParams` en un patrón circular de `±2 px` (`(-2,0) -> (0,-2) -> (+2,0) -> (0,+2)`).
- Aplicarlo tanto a la píldora del HUD como a la **Mira Táctica (Crosshair)** cuando estén activas, con interruptor **"Protección OLED (Pixel Shift)"** activado por defecto.

---

## 6. ATAJOS DEL SISTEMA: QUICK SETTINGS TILES (`TileService`)
Objetivo: Permitir activar/desactivar funciones clave desde el panel de ajustes rápidos de Android sin salir de ninguna app.

### 6.1 Servicios a crear en `core/automation/`
1. **`ApexModeTileService.kt`** (`android.service.quicksettings.TileService`):
   - Alterna instantáneamente entre el perfil **Equilibrado (1.0x)** y **Apex Rendimiento** desde la cortina de notificaciones.
2. **`HudOverlayTileService.kt`**:
   - Enciende o apaga el **HUD Flotante en Vivo** con un toque desde los ajustes rápidos.
- Registrar ambos `<service>` en `AndroidManifest.xml` con `android:permission="android.permission.BIND_QUICK_SETTINGS_TILE"` y sus iconos vectoriales `ic_qs_apex.xml` / `ic_qs_hud.xml`.

---

## 7. PARIDAD WEB Y PRUEBAS UNITARIAS (`V31ApexUltraTest.kt`)
1. **Espejo Web React/TS (`src/`):**
   - Actualizar `src/types/atlas.ts`, `src/core/defaults.ts`, `JuegosView.tsx` y `HerramientasView.tsx` con los nuevos controles: *FPS reales (SurfaceFlinger)*, *Game Overlay Downscale*, *Optimización AOT*, *Wi-Fi Low Latency*, *Bloqueo DND* y *Pixel Shift OLED*.
   - Verificar compilación limpia con `tsc --noEmit`.
2. **Pruebas JUnit (`app/src/test/java/com/atlascore/android/V31ApexUltraTest.kt`):**
   - Validar parseo seguro de salida de `SurfaceFlinger --timestats` (incluyendo respuestas vacías o malformadas de OEM).
   - Validar construcción y rollback de comandos `device_config game_overlay` y `cmd package compile`.
   - Validar ciclo de coordenadas de `PixelShiftCalculator` (`±2 px`) y restauración de `NotificationManager` / `WifiLock`.
