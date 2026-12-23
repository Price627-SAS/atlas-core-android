# Firma de Release y Publicación — Atlas Core

A partir de **v4.0.2**, Atlas Core **nunca** firma un build `release` con `debug.keystore`.

## Comportamiento sin secretos

- Si las variables `ATLAS_RELEASE_*` no están configuradas, Gradle compila `app-release-unsigned.apk` y emite una advertencia explícita.
- El workflow de GitHub Actions (`.github/workflows/android.yml`) sube ese archivo bajo el nombre **`atlas-core-release-unsigned.apk`** para que no pueda confundirse con una versión firmada para distribución pública.
- Los builds `debug` siguen utilizando el keystore debug estándar de Android.

## Secretos requeridos en GitHub (Settings → Secrets and variables → Actions)

El propietario del repositorio debe generar un keystore estable **fuera del repo** y nunca subirlo a Git:

```bash
keytool -genkeypair -v \
  -keystore atlas-release.jks \
  -alias atlascore \
  -keyalg RSA -keysize 4096 -validity 10000
```

Luego codifica el archivo en Base64 (sin saltos de línea) y cárgalo en GitHub Actions:

| Secreto | Descripción |
|---|---|
| `ATLAS_RELEASE_KEYSTORE_BASE64` | Contenido de `atlas-release.jks` codificado en Base64 (`base64 -w0 atlas-release.jks`). |
| `ATLAS_RELEASE_STORE_PASSWORD` | Contraseña del keystore. |
| `ATLAS_RELEASE_KEY_ALIAS` | Alias de la clave (p. ej. `atlascore`). |
| `ATLAS_RELEASE_KEY_PASSWORD` | Contraseña de la clave privada. |

Guarda una copia de seguridad cifrada del archivo `.jks` y de las contraseñas fuera del repositorio: Android no permite actualizar una app instalada si cambia la firma.

## Compilación local firmada

Exporta las variables en tu shell (sin guardarlas en archivos del repo):

```bash
export ATLAS_RELEASE_KEYSTORE=/ruta/segura/atlas-release.jks
export ATLAS_RELEASE_STORE_PASSWORD="..."
export ATLAS_RELEASE_KEY_ALIAS="atlascore"
export ATLAS_RELEASE_KEY_PASSWORD="..."
gradle :app:assembleRelease
```

Cuando los cuatro secretos existen, GitHub Actions genera `atlas-core-release-signed.apk` y elimina el keystore temporal en un paso `if: always()`.

## Verificación de la firma

```bash
apksigner verify --print-certs build-artifacts/atlas-core-release-signed.apk
```
