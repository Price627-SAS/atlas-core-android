# Firma de Release y Publicación — Atlas Core

A partir de **v4.0.2** y endurecido en **v4.0.3**, Atlas Core **nunca** firma un build `release` con `debug.keystore` y el pipeline de GitHub Actions **exige firma de producción verificada**.

## Estado actual en GitHub Actions

- Los 4 secretos `ATLAS_RELEASE_*` **ya están cargados** en **Settings → Secrets and variables → Actions** del repositorio `Price627-SAS/atlas-core-android`.
- El workflow `.github/workflows/android.yml` **falla de inmediato** si cualquiera de los 4 secretos falta o está vacío, comprobando únicamente su presencia (nunca imprime ni registra sus valores).
- Un run verde de CI **garantiza** que el artefacto generado está firmado con la clave de producción, pasó `apksigner verify --verbose --print-certs` y coincide en metadatos (`com.atlascore.android`, `versionCode = 4003`, `versionName = 4.0.3`).

## Secretos configurados en GitHub Actions

| Secreto | Descripción |
|---|---|
| `ATLAS_RELEASE_KEYSTORE_BASE64` | Contenido del keystore de producción codificado en Base64 (`base64 -w0 atlas-release.jks`). |
| `ATLAS_RELEASE_STORE_PASSWORD` | Contraseña del keystore. |
| `ATLAS_RELEASE_KEY_ALIAS` | Alias de la clave privada. |
| `ATLAS_RELEASE_KEY_PASSWORD` | Contraseña de la clave privada. |

Nunca subas el archivo `.jks` ni sus contraseñas al repositorio (protegidos por `.gitignore`). Conserva una copia de seguridad cifrada fuera de Git: Android no permite actualizar una app instalada si cambia la firma.

## Qué valida cada ejecución de `.github/workflows/android.yml`

1. **Presencia de secretos**: falla al inicio si falta o está vacío cualquiera de los 4 `ATLAS_RELEASE_*` (sin imprimir valores).
2. **Decodificación temporal segura**: escribe el keystore en `$RUNNER_TEMP/atlas-release.jks` con permisos `600` y lo elimina en un paso `if: always()`.
3. **Compilación y tests**: ejecuta `testDebugUnitTest`, `assembleDebug` y `assembleRelease`.
4. **Rechazo de APK sin firmar**: exige `app/build/outputs/apk/release/app-release.apk` y falla si existe `app-release-unsigned.apk`.
5. **Firma verificada**: ejecuta `apksigner verify --verbose --print-certs` desde `$ANDROID_HOME/build-tools/*/apksigner`.
6. **Metadatos exactos**: usa `aapt2`/`aapt dump badging` para validar `package='com.atlascore.android'`, `versionCode='4003'` y `versionName='4.0.3'`.
7. **Integridad y artefacto**: genera `dist/atlas-core-v4.0.3.apk` y `dist/atlas-core-v4.0.3.apk.sha256` y los sube como `atlas-core-v4.0.3-release-apk` (`if-no-files-found: error`).

## Compilación local firmada (opcional)

Exporta las variables en tu shell sin guardarlas en archivos del repo:

```bash
export ATLAS_RELEASE_KEYSTORE=/ruta/segura/atlas-release.jks
export ATLAS_RELEASE_STORE_PASSWORD="..."
export ATLAS_RELEASE_KEY_ALIAS="atlascore"
export ATLAS_RELEASE_KEY_PASSWORD="..."
gradle :app:assembleRelease
```

Si las variables locales no están definidas, Gradle **no** usa `debug.keystore` como respaldo; deja `signingConfig = null` (`app-release-unsigned.apk`), que el workflow de CI rechaza explícitamente.

## Verificación manual de firma y hash

```bash
sha256sum -c dist/atlas-core-v4.0.3.apk.sha256
apksigner verify --verbose --print-certs dist/atlas-core-v4.0.3.apk
```
