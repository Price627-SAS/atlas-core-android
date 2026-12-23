# ATLAS CORE v3.0.0 ("APEX ENGINE") — ESPECIFICACIÓN MAESTRA DEFINITIVA

**Proyecto:** Atlas Core (`com.atlascore.android`)  
**Base actual:** v2.9.5-debug (`versionCode 2905` -> subir a `3000`, `versionName = "3.0.0"`)  
**Entorno:** Dual-Stack sincronizado — App Nativa Android (Kotlin + Jetpack Compose + Shizuku UID 2000) + Espejo Web React/TypeScript (`tsc --noEmit` sin errores).

---

## INSTRUCCIÓN DE EJECUCIÓN PARA GOOGLE AI STUDIO
Implementa esta especificación por fases ordenadas (Fase 1 a Fase 7), verificando que `tsc --noEmit` y la suite de pruebas JUnit compilen y pasen sin errores en cada fase antes de avanzar a la siguiente.

---

## 0. REGLAS INQUEBRANTABLES DE ARQUITECTURA (ZERO-BREAKAGE)
1. **Conservación total de lo existente:** No eliminar ni romper `AllowlistExecutor`, `PsevjEngine`, `ThermalGuard`, `EncryptedJournalStore`, `KeystoreCrypto`, `EffectVerifier`, `DeviceInspector`, `OemCompatibility` ni el normalizador numérico `--mode 1/2/3` de `cmd game set` (vital para MagicOS/Android).
2. **Paridad estricta Web <-> Android:** Todo estado, configuración, perfil o interruptor nuevo añadido en Kotlin (`AtlasModels.kt` / `AtlasViewModel.kt`) debe reflejarse en `src/types/atlas.ts`, `src/core/defaults.ts`, `src/core/AtlasContext.tsx` y las vistas React (`JuegosView.tsx`, `HerramientasView.tsx`, `InicioView.tsx`).
3. **Modularidad limpia:** No engrosar innecesariamente `AtlasCoreScaffold.kt` ni `AtlasViewModel.kt`. Crear paquetes dedicados:
   - `app/src/main/java/com/atlascore/android/core/automation/`
   - `app/src/main/java/com/atlascore/android/core/network/`
   - `app/src/main/java/com/atlascore/android/ui/overlay/`
4. **Seguridad y Rollback Atómico:** Ninguna acción de sistema se ejecuta sin pasar por `AllowlistExecutor` y sin registrar el valor previo (`before`) en `EncryptedJournalStore` (con cadena SHA-256) para garantizar rollback automático al salir del juego o al reiniciar el dispositivo (`BOOT_COMPLETED`).

---

## 1. MÓDULO 1: MOTOR DE DETECCIÓN AUTÓNOMA DE JUEGOS (ZERO-TOUCH AUTOMATION)
Objetivo: Eliminar la activación manual. Atlas Core debe detectar el instante exacto en que entra o sale un juego en primer plano y aplicar/revertir su perfil automáticamente.

### 1.1 Componentes a crear
- **`GameDetectorAccessibilityService.kt`** (`core/automation/`):
  - Servicio ligero que escucha `AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED`.
  - Filtra ventanas del sistema (`com.android.systemui`, diálogos de volumen, teclado) para evitar falsos positivos y rollbacks accidentales mientras el usuario juega.
  - Si `packageName` está en la lista de juegos configurados en `AtlasRepository`:
    1. Aplica el perfil asignado al juego mediante `AllowlistExecutor` en `Dispatchers.IO` con `ioMutex.withLock`.
    2. Registra la sesión activa y los valores previos en `EncryptedJournalStore`.
    3. Inicia `AtlasOverlayService` si el usuario activó el monitor en partida.
    4. Inicia `GameFirewallVpnService` si el juego tiene activado "Modo Sin Distracciones / Bloqueo de Red".
  - Si el usuario sale del juego (vuelve al launcher o abre otra app no incluida en la sesión):
    1. Ejecuta rollback atómico de todos los parámetros modificados (`cmd game set --mode 1`, `wm size reset`, `wm density reset`, escalas de animación, sincronización, etc.).
    2. Detiene el overlay y el firewall VPN si estaban vinculados a la sesión.
- **`BootRecoveryReceiver.kt`** (`core/automation/`):
  - Escucha `android.intent.action.BOOT_COMPLETED`. Si el teléfono se reinició durante una sesión activa, lee `EncryptedJournalStore` y restaura los valores originales de fábrica al arrancar.
- **Archivo XML `res/xml/accessibility_service_config.xml`**:
  - Configurar `accessibilityEventTypes="typeWindowStateChanged"`, `accessibilityFeedbackType="feedbackGeneric"`, `notificationTimeout="100"`, `canRetrieveWindowContent="false"` (privacidad total: nunca lee contenido de pantalla, solo el nombre del paquete activo).

---

## 2. MÓDULO 2: SHIZUKU `UserService` (AIDL) Y EXTENSIÓN DEL `AllowlistExecutor`
Objetivo: Ejecutar comandos privilegiados de `shell` (UID 2000) con latencia mínima, soporte para Android 14/15/16+ (`compileSdk = 35`) y reglas ProGuard blindadas.

### 2.1 Configuración Gradle y ProGuard
- En `app/build.gradle.kts`, habilitar `aidl = true` dentro de `buildFeatures`.
- Crear `app/src/main/aidl/com/atlascore/android/IAtlasShellService.aidl`:
  ```java
  package com.atlascore.android;
  interface IAtlasShellService {
      String execAllowlisted(String command);
      void destroy();
  }
  ```
- Crear `AtlasShellUserService.kt` (`core/system/`) implementando `IAtlasShellService.Stub()`, enlazado desde `ShizukuBridge.kt` mediante `Shizuku.bindUserService(...)` con reconexión automática.
- En `app/proguard-rules.pro`, añadir:
  ```proguard
  -keep class com.atlascore.android.IAtlasShellService** { *; }
  -keep class com.atlascore.android.core.system.AtlasShellUserService { *; }
  ```

### 2.2 Nuevas acciones permitidas en `AllowlistExecutor.kt`
Añadir y validar estrictamente (con verificación real posterior en `EffectVerifier.kt`):
1. **GameManager numérico (MagicOS / Android 12+):**
   - `cmd game set --mode 2 <pkg>` (Rendimiento)
   - `cmd game set --mode 3 <pkg>` (Ahorro de batería)
   - `cmd game set --mode 1 <pkg>` (Estándar / Rollback)
2. **Escalado dinámico de resolución y DPI (Downscale para máximo FPS):**
   - Multiplicadores seguros por perfil (`100%` nativo, `85%`, `75%`) calculados sobre la resolución física real leída por `DeviceInspector` (ej. `1200x2640` -> `900x1980` con ajuste proporcional de `wm density` para no deformar la UI).
   - Rollback obligatorio: `wm size reset` y `wm density reset`.
3. **Control de tasa de refresco y animaciones (`WRITE_SECURE_SETTINGS`):**
   - `peak_refresh_rate` y `min_refresh_rate` (`60f`, `90f`, `120f`) con nota explícita de comportamiento LTPO/OEM.
   - `window_animation_scale`, `transition_animation_scale`, `animator_duration_scale` (`0.0f`, `0.1f`, `1.0f`).
4. **Hibernación y limpieza segura de apps en segundo plano:**
   - Pausar sincronización maestra (`ContentResolver.setMasterSyncAutomatically(false)`) durante el juego y restaurar al salir.
   - `am force-stop <pkg>` exclusivamente sobre paquetes de usuario no críticos seleccionados explícitamente por el usuario en una lista de exclusión/limpieza (nunca procesos de sistema ni Shizuku).
5. **Control térmico reactivo (`ThermalGuard` Activo):**
   - Si la temperatura supera `41.0 °C`, degrada automáticamente de perfil extremo a equilibrado (`1.0x`) y notifica en el overlay; si supera `44.0 °C`, fuerza rollback preventivo para proteger la batería.

---

## 3. MÓDULO 3: HUD FLOTANTE EN VIVO EN JETPACK COMPOSE (`AtlasOverlayService`)
Objetivo: Un panel flotante ultraligero (< 6 MB RAM) sobre los juegos, construido 100% en Jetpack Compose.

### 3.1 Arquitectura del Overlay
- **`AtlasOverlayService.kt`** (`ui/overlay/`):
  - `ForegroundService` con `foregroundServiceType="specialUse"` y notificación silenciosa de baja prioridad.
  - Implementa `LifecycleOwner`, `ViewModelStoreOwner` y `SavedStateRegistryOwner` personalizados para alojar un `ComposeView` directamente en `WindowManager` (`TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE`).
- **Dos modos de visualización en `AtlasHudOverlay.kt`:**
  1. **Modo Píldora Compacta (arrastrable a cualquier esquina):** Muestra en una sola línea `Temp (°C) · Hz · RAM libre · Perfil activo`.
  2. **Modo Panel Expandido (al tocar la píldora):**
     - Selector instantáneo de perfil: `Ahorro (0.5x)` · `Equilibrado (1.0x)` · `Apex Rendimiento`.
     - Botón **"Liberar RAM ahora"** (ejecuta limpieza segura de apps elegidas).
     - Toggle **"Bloquear notificaciones / red externa"** (activa/desactiva `GameFirewallVpnService`).
     - Toggle **"Mira Táctica (Crosshair)"**: Dibuja una retícula central personalizable (punto, cruz, círculo; color y tamaño ajustable; `FLAG_NOT_TOUCHABLE` para no bloquear toques en pantalla).
     - Botón **"Restaurar todo (Rollback)"**.

---

## 4. MÓDULO 4: FIREWALL VPN LOCAL SIN ROOT (`GameFirewallVpnService`)
Objetivo: Evitar picos de ping causados por apps en segundo plano descargando datos o enviando notificaciones mientras juegas, 100% offline y sin servidores externos.

- **`GameFirewallVpnService.kt`** (`core/network/`):
  - Extiende `android.net.VpnService`.
  - Utiliza `Builder.addAllowedApplication(pkg)` para enrutar únicamente el tráfico de las aplicaciones en segundo plano que el usuario eligió bloquear durante la partida hacia una interfaz local (`10.0.0.2/32`) que descarta paquetes silenciosamente, dejando el juego activo y los servicios esenciales con acceso directo y sin latencia adicional a la red Wi-Fi/5G real.

---

## 5. ACTUALIZACIÓN DE `AndroidManifest.xml`
Añadir los permisos y declaraciones requeridos para `targetSdk = 35`:
- Permisos: `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `READ_SYNC_SETTINGS`, `WRITE_SYNC_SETTINGS`, `PACKAGE_USAGE_STATS`.
- Declarar `<service>` para `GameDetectorAccessibilityService`, `AtlasOverlayService` (`specialUse`), `GameFirewallVpnService` (`BIND_VPN_SERVICE`) y `<receiver>` para `BootRecoveryReceiver`.

---

## 6. INTEGRACIÓN EN UI (ANDROID COMPOSE + ESPEJO WEB REACT)
1. **Pestaña `Juegos` (`JuegosView`):**
   - Añadir interruptor maestro **"Automatización Zero-Touch (Accesibilidad)"** con indicador de estado activo/inactivo.
   - Por cada juego instalado, permitir configurar un **Perfil Individual**: Modo GameManager (`1/2/3`), Escala de resolución (`100% / 85% / 75%`), Tasa de refresco (`Auto / 60 / 90 / 120 Hz`), Activar HUD flotante y Activar Firewall de red.
2. **Pestaña `Herramientas` (`HerramientasView`):**
   - Añadir tarjetas interactivas para lanzar/probar el **HUD Flotante**, configurar la **Mira Táctica**, gestionar la **Lista Negra de Red (Firewall VPN)** y la **Lista de Hibernación Segura**.
3. **Pestaña `Inicio` (`InicioView`):**
   - Añadir chip de estado rápido de **Automatización** y **HUD** junto al indicador de Shizuku UID 2000.

---

## 7. VERIFICACIÓN Y PRUEBAS OBLIGATORIAS ANTES DE ENTREGAR
1. Ejecutar y pasar toda la suite JUnit existente (`AllowlistExecutorTest`, `PsevjEngineTest`, `Sha256ChainVerifierTest`, `ThermalGuardTest`, `V28HonorMagicOsFixesTest`, `V293JournalAndGameModeTest`, etc.).
2. Añadir **`V30ApexEngineTest.kt`** verificando:
   - Cálculo proporcional de resolución (`wm size` + `wm density`) y su rollback exacto.
   - Protección térmica escalonada de `ThermalGuard` (`>41°C` y `>44°C`).
   - Registro y restauración atómica tras reinicio (`BootRecoveryReceiver`).
3. Verificar que el espejo web compile limpio con `npm run build` / `tsc --noEmit` sin errores de tipos.
