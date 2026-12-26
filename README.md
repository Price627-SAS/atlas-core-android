# Atlas Core

> **Herramientas de mantenimiento, diagnóstico y ajuste Android sin root, con perfiles situacionales, Shizuku, Dhizuku, modos de juego y cambios reversibles.**

[![Android CI](https://github.com/Price627-SAS/atlas-core-android/actions/workflows/android.yml/badge.svg)](https://github.com/Price627-SAS/atlas-core-android/actions/workflows/android.yml)
[![Versión](https://img.shields.io/badge/version-4.2.8-blue.svg)](CHANGELOG.md)
[![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-green.svg)](app/build.gradle.kts)
[![Privacidad](https://img.shields.io/badge/Telemetr%C3%ADa-0%25%20(Local)-brightgreen.svg)](PRIVACY.md)

---

## 1. Estado y especificaciones del proyecto

| Parámetro | Valor |
|---|---|
| **Versión actual** | `4.2.8` |
| **Código de versión (`versionCode`)** | `4208` |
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
- `atlas-core-v4.2.8.apk`
- `atlas-core-v4.2.8.apk.sha256`

### Paso 2: Verificar la integridad SHA-256
En tu terminal o entorno local, comprueba que el instalador no fue alterado:

```bash
sha256sum -c atlas-core-v4.2.8.apk.sha256
```
*El resultado debe indicar `atlas-core-v4.2.8.apk: OK`.*

### Paso 3: Verificar la firma criptográfica (opcional pero recomendado)
Si tienes las herramientas del Android SDK (`build-tools`):

```bash
apksigner verify --verbose --print-certs atlas-core-v4.2.8.apk
```
*Verifica que `Verifies: true` y que no reporta firma de depuración.*

### Paso 4: Instalar en el dispositivo
1. Transfiere o abre el archivo `atlas-core-v4.2.8.apk` en tu dispositivo Android.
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

# Compilar versión de depuración
./gradlew :app:assembleDebug

# Compilar versión de producción
./gradlew :app:assembleRelease
```

El pipeline de GitHub Actions (`.github/workflows/android.yml`) opera en modo *fail-closed* con los secretos `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` y `RELEASE_KEY_PASSWORD`, validando firma con `apksigner` y metadatos `versionCode = 4208` / `versionName = 4.2.8`. Consulta [`docs/SIGNING_AND_RELEASE.md`](docs/SIGNING_AND_RELEASE.md).

---

## 9. Registro de cambios (Changelog)

Consulta el historial completo de versiones en [`CHANGELOG.md`](CHANGELOG.md).

### Novedades de la versión 4.2.8 (versionCode 4208)
- **Persistencia real del perfil elegido:** Eliminadas las sincronizaciones automáticas que sobrescribían el perfil del usuario al iniciar o desconectar el cargador.
- **Limpiador endurecido y transparente:** Estado terminal garantizado (`Completado / Cancelado / Error`), cancelación real, reintento, desglose completo por archivo y doble confirmación antes de mover o vaciar.
- **Permisos mínimos y batería directa:** Retirado `RECORD_AUDIO` y consultas innecesarias; botón de batería *Sin restricciones* enlazado a la pantalla oficial del paquete con actualización automática al volver.
- **Catálogo unificado:** Todas las herramientas integradas y packs verificados reunidos en una sola pantalla buscable y filtrable.
- **Sección Desarrollador, Ancho mínimo (`sw dp`) y Renderizado GPU honesto:** Controles reales por categoría con *Normal / Óptimo / Revertir*, detección de SoC/GPU sin descargas ni instalaciones falsas y botón a *Servicios en ejecución*.
- **Puentes limpios:** Conservados únicamente **Shizuku** y **Dhizuku** con enlaces oficiales verificados (Play Store / GitHub).

---

## 10. Créditos

Desarrollado y mantenido por **John**.

---

## 11. Licencia y derechos

© 2026 Price627-SAS. Todos los derechos reservados.

El código fuente, diseños, módulos y documentación de este repositorio son propiedad de sus autores. Queda prohibida su distribución comercial, sublicenciamiento o modificación sin autorización previa y por escrito de los titulares de los derechos.
