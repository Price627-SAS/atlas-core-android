# Política de Privacidad — Atlas Core

Última actualización: 2026-12-25 (v4.2.5)  
Responsable: **Price627-SAS** (`com.atlascore.android`)  
Repositorio oficial: `https://github.com/Price627-SAS/atlas-core-android`

## 1. Principio general: sin telemetría ni servidores propios

- **Sin cuentas obligatorias** ni registro de usuario.
- **Sin publicidad, sin rastreadores, sin analítica y sin telemetría**.
- Todos los registros (perfiles, reglas, benchmarks, conversaciones locales, diario cifrado AES-256-GCM y preferencias) se almacenan **localmente en tu dispositivo** (DataStore / Android Keystore en APK, `localStorage` en el espejo web).
- **Claves de API de Lilith IA**: en Android se cifran en reposo con **Android Keystore (AES-256-GCM)** bajo alias propio y jamás se escriben en texto plano, logs, diario ni respaldos; en el espejo web viven **únicamente en memoria RAM de sesión** (`session Map`) y nunca se guardan en `localStorage`.
- `android:allowBackup="false"` evita copias automáticas en la nube de los datos sensibles.

## 2. Declaración de permisos en el APK (uno por uno)

| Permiso | Uso exacto | Envío fuera del dispositivo |
|---|---|---|
| `QUERY_ALL_PACKAGES` / `<queries>` | Detectar juegos instalados, restos reales en almacenamiento y Shizuku/Dhizuku para aplicar perfiles por paquete. | No |
| `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` / `READ_MEDIA_AUDIO` / SAF (`OPEN_DOCUMENT_TREE`) | Solo cuando el usuario abre el limpiador o autoriza una carpeta específica para detectar duplicados o archivos pesados (nunca fotos/documentos personales se seleccionan automáticamente). | No |
| `ACCESS_NETWORK_STATE` | Leer tipo de conexión (Wi-Fi / datos / VPN) y si existe DNS privado activo. | No |
| `moe.shizuku.manager.permission.API_V23` | Enlazar con Shizuku (UID 2000) solo cuando el usuario lo autoriza. | No |
| `WRITE_SECURE_SETTINGS` | Opcional: mantener ajustes seguros tras reiniciar (se concede manualmente vía ADB/Shizuku). | No |
| `SYSTEM_ALERT_WINDOW` | Opcional: mostrar el HUD flotante y la Mira Táctica sobre juegos. | No |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Mantener el HUD o el Firewall VPN local activos durante la sesión de juego. | No |
| `POST_NOTIFICATIONS` | Mostrar la notificación silenciosa de control mientras el HUD/VPN están activos. | No |
| `RECEIVE_BOOT_COMPLETED` | Restaurar estado seguro tras reiniciar si una sesión quedó pendiente de rollback. | No |
| `READ_SYNC_SETTINGS` / `WRITE_SYNC_SETTINGS` | Consultar y pausar/restaurar sincronización durante perfiles de juego. | No |
| `PACKAGE_USAGE_STATS` | Opcional: detectar app en primer plano cuando Accesibilidad no está activa. | No |
| `WAKE_LOCK` / `ACCESS_WIFI_STATE` | Adquirir `WIFI_MODE_FULL_LOW_LATENCY` solo durante una partida activa. | No |
| `ACCESS_NOTIFICATION_POLICY` | Opcional: activar/restaurar No Molestar (DND) en sesiones de juego. | No |
| `INTERNET` | **Solo bajo acción explícita y confirmada del usuario**: comprobar nuevas versiones en GitHub Releases (`api.github.com`), consultar `docs/modules.json` o enviar prompts a la API IA elegida (Gemini/Groq/OpenAI-compatible) si configuró su propia clave. | Solo hacia el destino elegido por el usuario |

## 3. Servicio de Accesibilidad (`GameDetectorAccessibilityService`)

- Configurado con `canRetrieveWindowContent="false"`.
- Solo observa el nombre de paquete en primer plano para activar/revertir el perfil de juego. No lee texto en pantalla, contraseñas ni notificaciones.

## 4. VPN local (`GameFirewallVpnService`)

- Crea una interfaz VPN **estrictamente local** (`10.0.0.2/32`) para restringir conectividad de fondo durante partidas. No enruta tráfico hacia servidores externos.

## 5. Enmascaramiento y exportaciones de diagnóstico

- El host de DNS privado se muestra enmascarado por defecto (`•••••.•••`).
- Las exportaciones del diario, la prueba de diagnóstico y la tabla de paridad **redactan automáticamente** dominios DNS privados, posibles claves/tokens y rutas personales antes de compartir.
- No se incluyen IMEI, Android ID, dirección IP pública ni ubicación.

## 6. Contacto

Para dudas o reportes de privacidad/seguridad, abre un *issue* en el repositorio oficial `Price627-SAS/atlas-core-android`.
