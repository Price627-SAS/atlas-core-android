# Atlas Core

> **Suite universal de optimización Android sin root con IA local, Shizuku, perfiles situacionales, optimización de juegos y herramientas reversibles bajo arquitectura P-S-E-V-J.**

[![Android CI](https://github.com/Price627-SAS/atlas-core-android/actions/workflows/android.yml/badge.svg)](https://github.com/Price627-SAS/atlas-core-android/actions/workflows/android.yml)
[![Versión](https://img.shields.io/badge/version-4.0.4-blue.svg)](CHANGELOG.md)
[![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%2B)-green.svg)](app/build.gradle.kts)
[![Privacidad](https://img.shields.io/badge/Telemetr%C3%ADa-0%25%20(Local)-brightgreen.svg)](PRIVACY.md)

> 📖 **Manual:** [Instalación y uso](MANUAL-INSTALACION-Y-USO.md)

---

## Capturas de pantalla

Atlas Core v4.0.4 en un dispositivo real:

| Panel | Juegos |
| :---: | :---: |
| <img src="docs/screenshots/panel.jpg" alt="Panel de Atlas Core v4.0.4" width="260"> | <img src="docs/screenshots/juegos.jpg" alt="Juegos en Atlas Core v4.0.4" width="260"> |
| **IA** | **Sistema** |
| <img src="docs/screenshots/ia.jpg" alt="IA local en Atlas Core v4.0.4" width="260"> | <img src="docs/screenshots/sistema.jpg" alt="Sistema en Atlas Core v4.0.4" width="260"> |

---

## 1. Estado y especificaciones del proyecto

| Parámetro | Valor |
|---|---|
| **Versión actual** | `4.0.4` (Apex Singularity) |
| **Código de versión (`versionCode`)** | `4004` |
| **Versión del esquema de datos (`schemaVersion`)** | `29` (retrocompatible con versiones 4.0.x y 3.x) |
| **Identificador de paquete Android** | `com.atlascore.android` |
| **Compatibilidad Android** | Android 10 o superior (`minSdk = 29`, `targetSdk = 35`, `compileSdk = 35`) |
| **Plataformas** | APK nativo (Kotlin + Jetpack Compose + Coroutines) y Espejo Web interactivo (React 19 + TypeScript + Vite + Tailwind CSS) |
| **Repositorio oficial** | `https://github.com/Price627-SAS/atlas-core-android` |

---

## 2. Funciones principales

- **Tienda de módulos verificados por SHA-256:**  
  Catálogo curado disponible en [`docs/modules.json`](docs/modules.json) con 6 paquetes oficiales (*MagicOS Gaming Unleashed*, *Competitive 120Hz Low-Latency*, *Thermal Shield Pro*, *AOT Shader Pre-Compiler*, *Zero-Ping Firewall Pack* y *OLED Safe Pro HUD*). Cada módulo valida su suma de comprobación SHA-256 antes de permitir la aplicación.
- **Motor de temas Material 3 Expressive (v4.0):**  
  4 paletas curadas de alto contraste (*Apex Cyber*, *Emerald Pulse*, *Solar Flare*, *Monochrome Pro*), soporte para negro puro OLED (`#000000`) y modo claro con contraste estricto certificado **WCAG AA (≥ 4.5:1)** en todas las superficies, más 9 presets clásicos y soporte de importación/exportación de temas por código QR.
- **HUD flotante y Mira Táctica:**  
  Overlay flotante sobre pantalla que respeta márgenes de seguridad (`safe-area-inset-top` y `status_bar_height`) para no obstruir la barra de estado ni los encabezados, protección anti-quemado OLED (*Pixel Shift* dinámico de ±2 px cada 45 segundos) y mira táctica con bandera `FLAG_NOT_TOUCHABLE`.
- **Agente IA local y autónomo sin nube:**  
  Motor de diagnóstico y recomendaciones que opera al 100% en el dispositivo, sin consumo de datos, sin enviar información a servidores externos y sin telemetría. Ofrece 3 modos de autonomía (*Asistente pasivo*, *Piloto inteligente*, *Agente autónomo*); las acciones de riesgo y las modificaciones de la lista negra requieren doble confirmación explícita.
- **Diario cifrado de auditoría (AES-256-GCM):**  
  Registro atómico respaldado con `Mutex` de cada comando aplicado, con hash encadenado SHA-256. Permite limpiar registros de auditoría sin perder las instantáneas (*snapshots*) de configuración previa ni las claves criptográficas locales.
- **Prueba y Diagnóstico seguro con tabla de paridad:**  
  Comprobación de estado sin modificar perfiles ni DNS, con tabla de paridad Web/APK colapsable (cerrada por defecto para preservar la interfaz) y exportable en formato JSON, Markdown o CSV sin datos personales.
- **Comprobador real de actualizaciones:**  
  Consulta directa mediante HTTPS a GitHub Releases sin descargas en segundo plano ni instalaciones silenciosas.

---

## 3. Requisitos de ejecución y privilegios

Atlas Core está diseñado para funcionar **sin root**. La aplicación degrada de forma limpia y transparente cuando no dispone de privilegios elevados:

```
┌────────────────────────────────────────────────────────┐
│                      Atlas Core                        │
├──────────────────────────┬─────────────────────────────┤
│  Sin privilegios         │ Modo lectura, auditoría y   │
│  (Instalación estándar)  │ simulador interactivo       │
├──────────────────────────┼─────────────────────────────┤
│  Con AxManager /         │ Ajustes directos de sistema │
│  WRITE_SECURE_SETTINGS   │ (escalas, animaciones)      │
├──────────────────────────┼─────────────────────────────┤
│  Con Shizuku             │ Ejecución completa segura   │
│  (UID 2000 / Shell ADB)  │ bajo catálogo verificado    │
└──────────────────────────┴─────────────────────────────┘
```

### ¿Qué habilita cada método?

1. **Shizuku (UID 2000):**  
   Otorga acceso al servicio Shell de Android sin cables permanentes. Habilita comandos avanzados como compilación AOT (`cmd package compile`), gestión de cachés (`pm trim-caches`), ajustes de rendimiento (`cmd power set-fixed-performance-mode-enabled`), frecuencia de refresco forzada y telemetría de cuadros con SurfaceFlinger (`--timestats`).
2. **AxManager / Permiso `WRITE_SECURE_SETTINGS`:**  
   Permite modificar configuraciones seguras (`settings put global/secure/system`) para ajustar escalas de animación, modo de refresco LTPO y parámetros de pantalla sin requerir reinicio.
3. **Degradación honesta:**  
   Si Shizuku o los permisos de ajustes no están disponibles, Atlas Core **no finge** haber realizado cambios ni muestra métricas falsas. Muestra el estado como *No disponible*, ofrece el comando de ADB exacto para ser ejecutado por el usuario vía terminal (`adb shell pm grant com.atlascore.android android.permission.WRITE_SECURE_SETTINGS`), o permite explorar las configuraciones en modo espejo interactivo.

---

## 4. Instalación paso a paso

### Paso 1: Descargar el paquete oficial
Descarga el APK de release firmado y su archivo de suma de verificación desde la sección de [Releases de GitHub](https://github.com/Price627-SAS/atlas-core-android/releases):
- `atlas-core-v4.0.4.apk`
- `atlas-core-v4.0.4.apk.sha256`

### Paso 2: Verificar la integridad SHA-256
En tu terminal o entorno local, comprueba que el instalador no fue alterado:

```bash
sha256sum -c atlas-core-v4.0.4.apk.sha256
```
*El resultado debe indicar `atlas-core-v4.0.4.apk: OK`.*

### Paso 3: Verificar la firma criptográfica (opcional pero recomendado)
Si tienes las herramientas del Android SDK (`build-tools`):

```bash
apksigner verify --verbose --print-certs atlas-core-v4.0.4.apk
```
*Verifica que `Verifies: true` y que no reporta firma de depuración.*

### Paso 4: Instalar en el dispositivo
1. Transfiere o abre el archivo `atlas-core-v4.0.4.apk` en tu dispositivo Android.
2. Si el sistema lo solicita, autoriza temporalmente la instalación desde fuentes desconocidas para tu gestor de archivos o navegador.
3. Completa la instalación y abre **Atlas Core**.

---

## 5. Uso básico

1. **Diagnóstico inicial:** Al abrir la aplicación, revisa el panel de *Salud del equipo* para comprobar qué sensores y privilegios están activos en tu dispositivo.
2. **Conexión con Shizuku:** Si utilizas Shizuku, abre la app de Shizuku y autoriza a **Atlas Core** cuando solicite el permiso de servicio.
3. **Selección de perfil situacional:** En la pestaña principal puedes activar perfiles preconfigurados (*Equilibrado*, *Juegos Competitivos*, *Ahorro Térmico*, *Ultra FPS*, etc.).
4. **Instalación de módulos:** Visita la sección de módulos en el *Centro Core* para inspeccionar los comandos exactos y aplicar perfiles verificados con verificación de hash SHA-256.
5. **Reversión instantánea:** Siempre puedes usar el botón **«Salir y restaurar»** para devolver los ajustes del sistema a su estado previo capturado en el snapshot.

---

## 6. Riesgos y reversibilidad (Arquitectura P-S-E-V-J)

Toda acción que modifica el comportamiento del dispositivo opera bajo el ciclo de seguridad **P-S-E-V-J**:

```
[ P: Precondiciones ] ──> [ S: Snapshot ] ──> [ E: Ejecución ] ──> [ V: Verificación ] ──> [ J: Journal ]
 (Batería ≥30%, Temp)     (Estado previo)     (Allowlist estricta)    (Comprobación real)    (AES-256-GCM)
```

1. **P (Precondiciones):** Se evalúan guardas térmicas (≤38 °C o ≤41 °C según el perfil) y nivel de batería (≥30%) antes de autorizar cualquier cambio sensible.
2. **S (Snapshot):** Se guarda una instantánea cifrada de los valores previos del sistema antes de realizar cualquier cambio.
3. **E (Ejecución):** El comando se valida estrictamente contra una lista blanca (*allowlist*) de patrones permitidos; cualquier comando fuera de la lista es bloqueado de inmediato.
4. **V (Verificación):** El componente `EffectVerifier` comprueba que el valor del sistema realmente cambió y no asume éxito basándose únicamente en el código de salida del proceso.
5. **J (Journal):** Se registra la operación con marca de tiempo en el diario cifrado local.

### Clasificación de riesgos
- **Bajo:** Modificación de escalas de animación, cambio de temas, consultas de diagnóstico y lecturas de sensores.
- **Medio:** Ajustes de frecuencia de pantalla (Hz), optimizaciones de compilador ART (`bg-dexopt`), limpieza segura de cachés temporales.
- **Alto / Riesgo:** Configuración de DNS sobre TLS privado o variables de sistema OEM no estándar. Requiere confirmación manual adicional por parte del usuario.

### Descargo de responsabilidad y buenas prácticas
- Atlas Core no requiere root ni altera la partición del sistema operativo (`/system`).
- El usuario es el único responsable de los privilegios otorgados mediante Shizuku o ADB.
- No intentes desbloquear la lista negra ni forzar comandos ajenos a los módulos auditados.

---

## 7. Privacidad y tratamiento de datos

- **Cero telemetría:** La aplicación no incluye bibliotecas de analítica, publicidad, rastreadores ni identificadores remotos.
- **Procesamiento estrictamente local:** Todos los análisis, perfiles y registros se almacenan y ejecutan en la memoria interna cifrada del dispositivo.
- **Redacción de datos sensibles:** Las exportaciones de diagnóstico y copias de seguridad reemplazan hosts de DNS privados e identificadores personales con marcas redactadas para evitar fugas al compartir registros.
- Consulta el documento completo en [`PRIVACY.md`](PRIVACY.md).

---

## 8. Compilación, desarrollo y firma release

El proyecto se compila con **Java 17 (Temurin)** y **Gradle 8.10.2** con Android Gradle Plugin 8.7.3.

### Compilación local
```bash
# Ejecutar pruebas unitarias de la máquina virtual Java
./gradlew :app:testDebugUnitTest

# Compilar versión de depuración
./gradlew :app:assembleDebug

# Compilar versión de producción
./gradlew :app:assembleRelease
```

### Firma de producción estricta en CI
El pipeline de GitHub Actions (`.github/workflows/android.yml`) opera en modo *fail-closed*:
- Exige la presencia de los 4 secretos en GitHub Settings: `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` y `RELEASE_KEY_PASSWORD` (mapeados internamente a las variables `ATLAS_RELEASE_*` de Gradle).
- Comprueba su existencia sin imprimir sus valores.
- Rechaza cualquier binario `app-release-unsigned.apk` y **nunca** utiliza `debug.keystore` como reemplazo en release.
- Valida la firma del APK resultante con `apksigner` y los metadatos de empaquetado (`com.atlascore.android`, `versionCode = 4004`, `versionName = 4.0.4`) con `aapt2`/`aapt dump badging`.
- Genera el paquete final `dist/atlas-core-v4.0.4.apk` y su suma `dist/atlas-core-v4.0.4.apk.sha256`, y publica la release automáticamente en GitHub ante pushes con tag `v*`.
- Para más detalles, consulta [`docs/SIGNING_AND_RELEASE.md`](docs/SIGNING_AND_RELEASE.md).

---

## 9. Registro de cambios (Changelog)

Consulta el historial completo de versiones en [`CHANGELOG.md`](CHANGELOG.md).

### Novedades de la versión 4.0.4 (versionCode 4004)
- **Auditoría P0 completa:** HUD flotante independiente de densidad (dp) sumando insets de barra de estado y navegación sin tapar el botón Buscar ni bloquear toques externos; DNS privado honesto activo con hostname configurado; eliminación total de claves de respaldo y HMAC fijas en `crypto.ts` (fail-closed / clave aleatoria por dispositivo); limpieza de activos y simplificación de listas para principiantes.
- **Alineación total de versión:** Sincronización de constantes, módulos, documentación y textos visibles en `4.0.4` (código `4004`), manteniendo `schemaVersion = 29` para compatibilidad total con datos existentes.

---

## 10. Créditos

Desarrollado y mantenido por **John** y **Lilith**.

---

## 11. Licencia y derechos

© 2026 Price627-SAS (John y Lilith). Todos los derechos reservados.

El código fuente, diseños, módulos y documentación de este repositorio son propiedad de sus autores. Queda prohibida su distribución comercial, sublicenciamiento o modificación sin autorización previa y por escrito de los titulares de los derechos.
📖 **¿Primera vez?** Sigue el **[Manual de instalación y uso](MANUAL-INSTALACION-Y-USO.md)**: instalación paso a paso, conexión con Shizuku, primer uso, perfiles, 
