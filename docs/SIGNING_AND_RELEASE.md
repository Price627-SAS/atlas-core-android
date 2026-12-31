# Firma de Release y Publicación — Atlas Core

A partir de **v4.0.2** y endurecido en **v4.4.0**, Atlas Core **nunca** firma un build `release` con `debug.keystore` y el job de release de GitHub Actions **exige firma de producción verificada**.

## Estado actual en GitHub Actions

- Los 4 secretos **ya están cargados** en **Settings → Secrets and variables → Actions** del repositorio `Price627-SAS/atlas-core-android` bajo los nombres exactos `RELEASE_*`.
- El workflow `.github/workflows/android.yml` usa permisos mínimos por defecto (`permissions: contents: read`) y separa las responsabilidades en 3 jobs:
  1. **`ci` (`contents: read`)**: se ejecuta en cada `push` a `main`/`master`, tags `v*`, `pull_request` y `workflow_dispatch`, **sin leer ningún secreto `RELEASE_*`**. Verifica el Gradle Wrapper (`./gradlew` 8.10.2), corre `:app:testDebugUnitTest`, `:app:lintDebug` y `:app:assembleDebug`, valida los metadatos `debug` y calcula su SHA-256.
  2. **`signed-release` (`contents: read`)**: se ejecuta **únicamente** en tags `v*` o en `workflow_dispatch` con `build_release: true`. Es el único job que lee `RELEASE_*`; si falta o está vacío alguno de los 4 secretos, falla de inmediato con mensaje claro **sin romper el CI normal**.
  3. **`publish-release` (`contents: write`)**: se ejecuta **únicamente** en tags `v*` tras `signed-release`, y es el único job con permiso de escritura para publicar la release como **Latest** (`make_latest: "true"`) con `dist/atlas-core-v4.4.0.apk` y `dist/atlas-core-v4.4.0.apk.sha256`.
- El workflow mapea los secretos de GitHub a las variables internas de compilación que consume Gradle (`ATLAS_RELEASE_*`).
- Un job `signed-release` verde **garantiza** que el artefacto generado está firmado con la clave de producción, pasó `apksigner verify --verbose --print-certs` y coincide en metadatos (`com.atlascore.android`, `versionCode = 4400`, `versionName = 4.4.0`).

## Secretos configurados en GitHub Actions (Settings → Secrets and variables → Actions)

| Secreto en GitHub | Variable interna Gradle (`System.getenv`) | Descripción |
|---|---|---|
| `RELEASE_KEYSTORE_BASE64` | `ATLAS_RELEASE_KEYSTORE` | Contenido del keystore de producción en Base64 (`base64 -w0 atlas-release.jks`), decodificado al vuelo en `$RUNNER_TEMP/atlas-release.jks`. |
| `RELEASE_KEYSTORE_PASSWORD` | `ATLAS_RELEASE_STORE_PASSWORD` | Contraseña del keystore de release. |
| `RELEASE_KEY_ALIAS` | `ATLAS_RELEASE_KEY_ALIAS` | Alias de la clave privada (p. ej. `atlascore`). |
| `RELEASE_KEY_PASSWORD` | `ATLAS_RELEASE_KEY_PASSWORD` | Contraseña de la clave privada de release. |

Nunca subas el archivo `.jks` ni sus contraseñas al repositorio (protegidos por `.gitignore`). Conserva una copia de seguridad cifrada fuera de Git: Android no permite actualizar una app instalada si cambia la firma.

## Qué valida cada ejecución de `.github/workflows/android.yml`

1. **Job `ci` (sin secretos)**: valida los 4 archivos del Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`), ejecuta `./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug` y `./gradlew :app:assembleDebug`, verifica badging debug (`com.atlascore.android.debug`, `4400`, `4.4.0-debug`) y sube `atlas-core-debug.apk` con su `.sha256`.
2. **Job `signed-release` (solo tags `v*` o `workflow_dispatch` con `build_release=true`)**:
   - **Presencia de secretos**: falla al inicio si falta o está vacío cualquiera de los 4 secretos `RELEASE_*` (sin imprimir valores).
   - **Decodificación temporal segura**: escribe el keystore en `$RUNNER_TEMP/atlas-release.jks` con permisos `600`, expone `ATLAS_RELEASE_KEYSTORE` en el entorno y lo elimina en un paso `if: always()`.
   - **Compilación firmada**: ejecuta `./gradlew :app:assembleRelease` pasando las variables `ATLAS_RELEASE_*` a Gradle.
   - **Rechazo de APK sin firmar**: exige `app/build/outputs/apk/release/app-release.apk` y falla si existe `app-release-unsigned.apk`.
   - **Firma verificada**: ejecuta `apksigner verify --verbose --print-certs` desde `$ANDROID_HOME/build-tools/*/apksigner`.
   - **Metadatos exactos**: usa `aapt2`/`aapt dump badging` (con respaldo `apkanalyzer`) para validar `package='com.atlascore.android'`, `versionCode='4400'` y `versionName='4.4.0'`.
   - **Integridad y artefacto**: genera `dist/atlas-core-v4.4.0.apk` y `dist/atlas-core-v4.4.0.apk.sha256` y los sube como `atlas-core-v4.4.0-release-apk` (`if-no-files-found: error`).
3. **Job `publish-release` (solo tags `v*`, `contents: write`)**: descarga el artefacto firmado y publica la release como **Latest** (`make_latest: "true"`) con `softprops/action-gh-release@v2` incluyendo el SHA-256 verificado.

## Compilación local firmada (opcional)

Exporta las variables en tu shell sin guardarlas en archivos del repo:

```bash
export ATLAS_RELEASE_KEYSTORE=/ruta/segura/atlas-release.jks
export ATLAS_RELEASE_STORE_PASSWORD="..."
export ATLAS_RELEASE_KEY_ALIAS="atlascore"
export ATLAS_RELEASE_KEY_PASSWORD="..."
./gradlew :app:assembleRelease
```

Si las variables locales no están definidas, Gradle **no** usa `debug.keystore` como respaldo; falla con `GradleException` al solicitar tareas de release sin firma configurada.

## Verificación manual de firma y hash

```bash
sha256sum -c dist/atlas-core-v4.4.0.apk.sha256
apksigner verify --verbose --print-certs dist/atlas-core-v4.4.0.apk
```
