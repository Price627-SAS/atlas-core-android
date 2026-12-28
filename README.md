# Atlas Core

> **Herramientas de mantenimiento, diagnóstico y ajuste Android sin root, con perfiles situacionales, Shizuku, Dhizuku, modos de juego y cambios reversibles.**

[![Android CI](https://github.com/Price627-SAS/atlas-core-android/actions/workflows/android.yml/badge.svg)](https://github.com/Price627-SAS/atlas-core-android/actions/workflows/android.yml)
[![Versión](https://img.shields.io/badge/version-4.2.9-blue.svg)](CHANGELOG.md)
[![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-green.svg)](app/build.gradle.kts)
[![Privacidad](https://img.shields.io/badge/Telemetr%C3%ADa-0%25%20(Local)-brightgreen.svg)](PRIVACY.md)

---

## 1. Estado y especificaciones del proyecto

| Parámetro | Valor |
|---|---|
| **Versión actual** | `4.2.9` |
| **Código de versión (`versionCode`)** | `4209` |
| **Versión del esquema de datos (`schemaVersion`)** | `29` (retrocompatible con versiones 4.0.x y 3.x) |
| **Identificador de paquete Android** | `com.atlascore.android` |
| **Compatibilidad Android** | Android 10 o superior (`minSdk = 29`, `targetSdk = 35`, `compileSdk = 35`) |
| **Plataformas** | APK nativo (Kotlin + Jetpack Compose + Coroutines) y Espejo Web interactivo (React 19 + TypeScript + Vite + Tailwind CSS) |
| **Repositorio oficial** | `https://github.com/Price627-SAS/atlas-core-android` |

---

## 2. Funciones principales

- **Catálogo unificado de módulos:**  
  Reúne todos los módulos integrados y complementos verificados en una sola lista buscable y filtrable por categoría, riesgo y estado (activo, disponible o no compatible). Cada ficha indica qué hace, compatibilidad, requisito, nivel de riesgo y forma de revertir.
- **Limpiador y espacio libre honesto:**  
  Escaneo real con estado terminal garantizado, progreso, cancelación, reintento, clasificación por seguridad (*Seguro / Revisar / Protegido*), papelera reversible y doble confirmación antes de mover o vaciar archivos. Distingue cachés propias, temporales, descargas, duplicados, APK y memoria sin inventar datos.
- **Ajuste automático de perfiles:**  
  Usa un motor de reglas deterministas locales (temperatura, batería y memoria) para sugerir o aplicar ajustes dentro de límites seguros. No es un modelo de lenguaje ni requiere conexión externa; el perfil que elijas permanece guardado hasta que decidas cambiarlo.
- **Opciones de desarrollador, Pantalla y Renderizado GPU:**  
  Sección dedicada con ajustes accionables por categoría (*Animaciones, Depuración, Red, Renderizado, Entrada, Audio, Energía, Pantalla y Diagnóstico*), soporte para **Ancho mínimo (`sw dp`)**, resolución/DPI independientes, acceso directo a **Servicios en ejecución**, selector de renderizador HWUI (`OpenGL ES / Vulkan / ANGLE`) e información honesta sobre drivers de GPU.
- **Temas Material 3 Expressive y Accesibilidad:**  
  Paletas de alto contraste (*Apex Cyber*, *Emerald Pulse*, *Solar Flare*, *Monochrome Pro*), modo claro/oscuro/automático, **Material You** (Android 12+), negro OLED `#000000`, modo **Alto Contraste** y ajuste de densidad visual aplicados de forma coherente en toda la app.
- **HUD flotante y Mira Táctica:**  
  Overlay flotante sobre pantalla que respeta márgenes de seguridad (`safe-area-inset-top` y `status_bar_height`), protección anti-quemado OLED (*Pixel Shift* cada 45 s) y mira táctica no intrusiva (`FLAG_NOT_TOUCHABLE`).
- **Diario cifrado de auditoría (AES-256-GCM):**  
  Registro atómico con hash encadenado SHA-256 e instantáneas (*snapshots*) previas para revertir cambios cuando es seguro hacerlo.
- **Comprobador real de actualizaciones:**  
  Consulta directa mediante HTTPS a GitHub Releases sin descargas en segundo plano ni instalaciones silenciosas.

---

## 3. Requisitos de ejecución y puentes oficiales

Atlas Core está diseñado para funcionar **sin root**. La aplicación degrada de forma transparente cuando no dispone de privilegios elevados:

```
┌────────────────────────────────────────────────────────┐
│                      Atlas Core                        │
├──────────────────────────┬─────────────────────────────┤
│  Sin privilegios         │ Modo lectura, auditoría y   │
│  (Instalación estándar)  │ simulador interactivo       │
├──────────────────────────┼─────────────────────────────┤
│  WRITE_SECURE_SETTINGS   │ Ajustes directos de sistema │
│  (Vía ADB o Shizuku)     │ (escalas, animaciones)      │
├──────────────────────────┼─────────────────────────────┤
│  Shizuku (UID 2000) /    │ Ejecución completa segura   │
│  Dhizuku (gestión apps)  │ bajo catálogo auditado      │
└──────────────────────────┴─────────────────────────────┘
```

### Puentes oficiales compatibles

1. **Shizuku (UID 2000 — oficial):**  
   Otorga acceso controlado al servicio Shell de Android (`pm`, `settings`, `wm`, `cmd game`, `cmd power`, `dumpsys`) sin mantener cables USB conectados.  
   - Google Play oficial: `https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api`  
   - GitHub oficial: `https://github.com/RikkaApps/Shizuku/releases`
2. **Dhizuku (gestión de aplicaciones — oficial):**  
   Puente opcional utilizado únicamente cuando se requiere suspender/reactivar aplicaciones mediante API Device Owner delegada.  
   - GitHub oficial: `https://github.com/iamr0s/Dhizuku/releases`
3. **Degradación honesta:**  
   Si Shizuku, Dhizuku o `WRITE_SECURE_SETTINGS` no están disponibles, Atlas Core **no simula** que un ajuste fue aplicado: muestra el estado real como *No disponible* o *Solo lectura*, indica el permiso o paso exacto requerido y ofrece abrir la pantalla oficial correspondiente.

---

## 4. Instalación paso a paso

### Paso 1: Descargar el paquete oficial
Descarga el APK de release firmado y su archivo de suma de verificación desde la sección de [Releases de GitHub](https://github.com/Price627-SAS/atlas-core-android/releases):
- `atlas-core-v4.2.9.apk`
- `atlas-core-v4.2.9.apk.sha256`

### Paso 2: Verificar la integridad SHA-256
En tu terminal o entorno local, comprueba que el instalador no fue alterado:

```bash
sha256sum -c atlas-core-v4.2.9.apk.sha256
```
*El resultado debe indicar `atlas-core-v4.2.9.apk: OK`.*

### Paso 3: Verificar la firma criptográfica (opcional pero recomendado)
Si tienes las herramientas del Android SDK (`build-tools`):

```bash
apksigner verify --verbose --print-certs atlas-core-v4.2.9.apk
```
*Verifica que `Verifies: true` y que no reporta firma de depuración.*

### Paso 4: Instalar en el dispositivo
1. Transfiere o abre el archivo `atlas-core-v4.2.9.apk` en tu dispositivo Android.
2. Si el sistema lo solicita, autoriza temporalmente la instalación desde fuentes desconocidas para tu gestor de archivos o navegador.
3. Completa la instalación y abre **Atlas Core**.

---

## 5. Uso básico

1. **Diagnóstico inicial:** Al abrir la aplicación, revisa *Salud del equipo* y *Permisos* para comprobar qué sensores, accesos y puentes están activos (Atlas Core nunca pide todos los permisos al iniciar).
2. **Conexión con Shizuku / Dhizuku:** Si los utilizas, abre la app correspondiente siguiendo la guía de activación dentro de **Sistema** y autoriza a **Atlas Core**.
3. **Selección de perfil:** En **Inicio** puedes elegir perfiles preconfigurados (*Diario*, *Equilibrado*, *Jugar*, *Ahorro*, *Trabajo*, *Estudio*, *Ajuste automático*, etc.). Tu elección se guarda de forma persistente y no cambia sola.
4. **Catálogo único de módulos:** Visita **Catálogo** para filtrar todos los módulos disponibles por categoría o estado, revisar su riesgo y aplicarlos con verificación previa.
5. **Reversión instantánea:** Usa **«Salir y restaurar»** para devolver los ajustes del sistema a su estado previo capturado.

---

## 6. Riesgos y reversibilidad (Arquitectura P-S-E-V-J)

Toda acción que modifica parámetros del dispositivo opera bajo el ciclo **P-S-E-V-J**:

```
[ P: Precondiciones ] ──> [ S: Snapshot ] ──> [ E: Ejecución ] ──> [ V: Verificación ] ──> [ J: Journal ]
 (Batería ≥30%, Temp)     (Estado previo)     (Allowlist estricta)    (Comprobación real)    (AES-256-GCM)
```

1. **P (Precondiciones):** Evalúa guardas térmicas y nivel de batería antes de autorizar cambios sensibles.
2. **S (Snapshot):** Guarda una instantánea cifrada de los valores previos del sistema antes de modificar nada.
3. **E (Ejecución):** Valida cada parámetro contra una lista blanca (*allowlist*) cerrada; cualquier entrada fuera de formato es rechazada.
4. **V (Verificación):** Comprueba el valor real en el sistema después de ejecutar; nunca reporta *OK* si la lectura posterior no confirma el cambio.
5. **J (Journal):** Registra la operación con marca de tiempo en el diario cifrado local.

---

## 7. Privacidad y tratamiento de datos

- **Cero telemetría:** La aplicación no incluye analítica, publicidad, rastreadores ni envío automático de datos.
- **Procesamiento estrictamente local:** Perfiles, reglas, historial de limpieza y registros se almacenan únicamente en el dispositivo.
- **Redacción de datos sensibles:** Las exportaciones de diagnóstico enmascaran hosts DNS privados, rutas personales e identificadores.
- Consulta el documento completo en [`PRIVACY.md`](PRIVACY.md).

---

## 8. Compilación, desarrollo y firma release

El proyecto se compila con **Java 17 (Temurin)** y **Gradle 8.10.2** con Android Gradle Plugin 8.7.3.

```bash
# Ejecutar pruebas unitarias JVM
./gradlew :app:testDebugUnitTest

# Ejecutar lint de Android
./gradlew :app:lintDebug

# Compilar versión de depuración
./gradlew :app:assembleDebug

# Compilar versión de producción
./gradlew :app:assembleRelease
```

El pipeline de GitHub Actions (`.github/workflows/android.yml`) usa el Gradle Wrapper versionado (`./gradlew` 8.10.2) y permisos mínimos (`contents: read` por defecto; `contents: write` solo al publicar release en tags `v*`). El job `ci` (PR y push a `main`) ejecuta pruebas unitarias JVM, `:app:lintDebug` y `:app:assembleDebug` **sin secretos `RELEASE_*`**; los secretos `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` y `RELEASE_KEY_PASSWORD` se exigen únicamente en el job `signed-release` (tags `v*` o ejecución manual con `build_release: true`), que valida firma con `apksigner`, metadatos `versionCode = 4209` / `versionName = 4.2.9` y publica el hash **SHA-256** del APK como artefacto y en las notas del release. Consulta [`docs/SIGNING_AND_RELEASE.md`](docs/SIGNING_AND_RELEASE.md).

---

## 9. Registro de cambios (Changelog)

Consulta el historial completo de versiones en [`CHANGELOG.md`](CHANGELOG.md).

### Novedades de la versión 4.2.9 (versionCode 4209)
- **Apariencia unificada (Fase 1):** 13 temas en una sola categoría (Material You dinámico, Clásico plano, Monocromático, Adaptativo y AMOLED), 6 variantes de icono de lanzador (`activity-alias`), escala global de interfaz y switches estilo Material You.
- **Organización y navegación (Fase 2):** Directorio de 8 categorías, migas de pan legibles en fila dedicada desplazable en todos los temas (sin truncado ni pérdida de contraste), botones *Volver / Adelante* y búsqueda global.
- **Limpiador tipo SD Maid (Fase 3):** Detección de cadáveres, sistema, aplicaciones, duplicados, archivos grandes y restos; guía SAF/Shizuku para `Android/data` y `Android/obb`; papelera reversible con doble confirmación para borrado permanente.
- **Boost agresivo de memoria (Fase 4):** Niveles *Suave / Fuerte / Máxima* (con doble confirmación en *Máxima*), lectura real de RAM antes/después sin inyección en juegos.
- **Persistencia real tras reinicio (Fase 5):** Reaplicación verificada vía `BootRecoveryReceiver` de resolución, DPI, ancho mínimo, tema, icono, escala, perfil (incluido *Ajuste automático*) y módulos.
- **HUD rediseñado (Fase 6):** Escala real (`0.55`–`1.25`), modo píldora mínima, movimiento libre con imán en bordes y posición persistente acorde al tema activo.
- **Redirecciones y catálogo limpio (Fase 7):** Rutas corregidas a *Servicios en ejecución* (incl. MagicOS), batería sin restricciones, permisos y opciones de desarrollador; eliminadas funciones obsoletas sin efecto real.
- **Frases diarias dinámicas (Fase 8):** Banco local en español con frase, consejo o dato curioso al abrir o cambiar de sección, botón para rotar y ajuste para desactivarlas.
- **Diario honesto y rollbacks respetuosos (Fase 9):** Explicación clara cuando el refresco 90/120 Hz cae a 60 Hz (OEM/LTPO) con acceso a Pantalla, aviso de bloqueo OEM en SystemUI dejando solo la alternativa segura *Contraer cortina*, etiqueta honesta *No verificado* cuando no hay sonda, rollbacks que respetan los overrides persistentes y vista Principiante sin comandos ni SHA crudos.
- **CI y cierre v4.2.9 (Fase 10):** Workflow con pruebas unitarias, `lintDebug`, APK firmada, SHA-256 en artefacto y notas del release.

### Checklist de prueba en teléfono real Honor (MagicOS)
- [ ] **Apariencia y temas:** Cambio visible entre los 13 temas, negro AMOLED real, cambio de icono de lanzador y escala persistentes tras reiniciar.
- [ ] **Migas de pan y frases diarias:** Rutas completas legibles en temas oscuros y claros; frases rotan al cambiar de pestaña y pueden desactivarse en Sistema.
- [ ] **Limpiador y `Android/data` · `Android/obb`:** Explicación clara de permisos MagicOS, flujo SAF/Shizuku, papelera con restauración y borrado permanente con doble confirmación.
- [ ] **Boost *Suave / Fuerte / Máxima*:** Doble confirmación en *Máxima* y lectura real de RAM antes/después.
- [ ] **Persistencia tras reinicio:** Resolución, DPI, ancho mínimo, tema, icono, escala y perfil *Ajuste automático* se reaplican sin cambiarse solos.
- [ ] **HUD flotante:** Píldora mínima legible, escala real, movimiento libre con imán en bordes y sin tapar Buscar ni la barra inferior.
- [ ] **Redirecciones:** *Servicios en ejecución*, batería sin restricciones, opciones de desarrollador y pantalla de sistema abren la ventana correcta en MagicOS.
- [ ] **Diario honesto:** Refresco 90/120 Hz vs 60 Hz LTPO muestra ruta a Pantalla; `pkill SystemUI` bloqueado por OEM ofrece solo *Contraer cortina*; acciones sin sonda aparecen como *No verificado*.
- [ ] **Firma y SHA-256:** Verificación de `atlas-core-v4.2.9.apk.sha256` y `apksigner verify` tras descargar desde GitHub Releases.

*Nota honesta sobre capturas: las capturas finales del repositorio se actualizarán después de completar estas pruebas directamente en un teléfono físico Honor con MagicOS.*

---

## 10. Créditos

Desarrollado y mantenido por **John**.

---

## 11. Licencia y derechos

© 2026 Price627-SAS. Todos los derechos reservados.

El código fuente, diseños, módulos y documentación de este repositorio son propiedad de sus autores. Queda prohibida su distribución comercial, sublicenciamiento o modificación sin autorización previa y por escrito de los titulares de los derechos.
