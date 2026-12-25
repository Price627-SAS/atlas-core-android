# Firma de Release y Publicación — Atlas Core

A partir de **v4.0.2** y endurecido en **v4.1.0**, Atlas Core **nunca** firma un build `release` con `debug.keystore` y el pipeline de GitHub Actions **exige firma de producción verificada**.

## Estado actual en GitHub Actions

- Los 4 secretos **ya están cargados** en **Settings → Secrets and variables → Actions** del repositorio `Price627-SAS/atlas-core-android` bajo los nombres exactos `RELEASE_*`.
- El workflow `.github/workflows/android.yml` **falla de inmediato** si cualquiera de los 4 secretos falta o está vacío, comprobando únicamente su presencia (nunca imprime ni registra sus valores).
- El workflow mapea los secretos de GitHub a las variables internas de compilación que consume Gradle (`ATLAS_RELEASE_*`).
- Un run verde de CI **garantiza** que el artefacto generado está firmado con la clave de producción, pasó `apksigner verify --verbose --print-certs` y coincide en metadatos (`com.atlascore.android`, `versionCode = 4100`, `versionName = 4.1.0`).
- Al hacer push a un tag que comience por `v*` (p. ej. `v4.1.0`), el workflow publica automáticamente la release en GitHub con `dist/atlas-core-v4.1.0.apk` y `dist/atlas-core-v4.1.0.apk.sha256`.

## Secretos configurados en GitHub Actions (Settings → Secrets and variables → Actions)

| Secreto en GitHub | Variable interna Gradle (`System.getenv`) | Descripción |
|---|---|---|
| `RELEASE_KEYSTORE_BASE64` | `ATLAS_RELEASE_KEYSTORE` | Contenido del keystore de producción en Base64 (`base64 -w0 atlas-release.jks`), decodificado al vuelo en `$RUNNER_TEMP/atlas-release.jks`. |
| `RELEASE_KEYSTORE_PASSWORD` | `ATLAS_RELEASE_STORE_PASSWORD` | Contraseña del keystore de release. |
| `RELEASE_KEY_ALIAS` | `ATLAS_RELEASE_KEY_ALIAS` | Alias de la clave privada (p. ej. `atlascore`). |
| `RELEASE_KEY_PASSWORD` | `ATLAS_RELEASE_KEY_PASSWORD` | Contraseña de la clave privada de release. |

Nunca subas el archivo `.jks` ni sus contraseñas al repositorio (protegidos por `.gitignore`). Conserva una copia de seguridad cifrada fuera de Git: Android no permite actualizar una app instalada si cambia la firma.

## Qué valida cada ejecución de `.github/workflows/android.yml`

1. **Presencia de secretos**: falla al inicio si falta o está vacío cualquiera de los 4 secretos `RELEASE_*` (sin imprimir valores).
2. **Decodificación temporal segura**: escribe el keystore en `$RUNNER_TEMP/atlas-release.jks` con permisos `600`, expone `ATLAS_RELEASE_KEYSTORE` en el entorno y lo elimina en un paso `if: always()`.
3. **Compilación y tests**: ejecuta `testDebugUnitTest`, `assembleDebug` y `assembleRelease` pasando las variables `ATLAS_RELEASE_*` a Gradle.
4. **Rechazo de APK sin firmar**: exige `app/build/outputs/apk/release/app-release.apk` y falla si existe `app-release-unsigned.apk`.
5. **Firma verificada**: ejecuta `apksigner verify --verbose --print-certs` desde `$ANDROID_HOME/build-tools/*/apksigner`.
6. **Metadatos exactos**: usa `aapt2`/`aapt dump badging` para validar `package='com.atlascore.android'`, `versionCode='4100'` y `versionName='4.1.0'`.
7. **Integridad y artefacto**: genera `dist/atlas-core-v4.1.0.apk` y `dist/atlas-core-v4.1.0.apk.sha256` y los sube como `atlas-core-v4.1.0-release-apk` (`if-no-files-found: error`).
8. **Publicación automática en tags**: en pushes con tag `v*`, publica la release con `softprops/action-gh-release@v2`.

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
sha256sum -c dist/atlas-core-v4.1.0.apk.sha256
apksigner verify --verbose --print-certs dist/atlas-core-v4.1.0.apk
```
