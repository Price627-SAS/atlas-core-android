# Política de Privacidad — Atlas Core

Última actualización: 2026-12-26 (v4.2.8)  
Responsable: **Price627-SAS** (`com.atlascore.android`)  
Repositorio oficial: `https://github.com/Price627-SAS/atlas-core-android`

## 1. Principio general: sin telemetría ni servidores propios

- **Sin cuentas obligatorias** ni registro de usuario.
- **Sin publicidad, sin rastreadores, sin analítica y sin telemetría**.
- **Sin grabación de audio ni envío de conversaciones**: Atlas Core no solicita permiso de micrófono (`RECORD_AUDIO`) ni incluye servicios de chat externo.
- Todos los registros (perfiles, reglas, historial de limpieza, benchmarks, diario cifrado AES-256-GCM y preferencias) se almacenan **localmente en tu dispositivo** (DataStore / Android Keystore en APK, `localStorage` en el espejo web).
- `android:allowBackup="false"` evita copias automáticas en la nube de los datos sensibles.

## 2. Declaración de permisos en el APK (uno por uno)

| Permiso | Uso exacto | Cuándo se solicita | Envío fuera del dispositivo |
|---|---|---|---|
| `QUERY_ALL_PACKAGES` / `<queries>` | Detectar juegos instalados, restos reales en almacenamiento y los puentes oficiales Shizuku/Dhizuku para aplicar perfiles por paquete. | Instalación | No |
| `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` / `READ_MEDIA_AUDIO` / SAF (`OPEN_DOCUMENT_TREE`) | Solo cuando el usuario abre **Limpiar** o autoriza una carpeta específica para localizar archivos temporales, duplicados o archivos pesados (fotos y documentos personales quedan protegidos y jamás se preseleccionan). | Solo bajo acción en Limpiar | No |
| `MANAGE_EXTERNAL_STORAGE` (Acceso a todos los archivos, Android 11+) | Opcional y justificado únicamente si el usuario desea inspeccionar carpetas de almacenamiento compartido fuera de las rutas internas de la app. | Solo si el usuario abre el acceso en Limpiar | No |
| `ACCESS_NETWORK_STATE` | Leer tipo de conexión (Wi-Fi / datos / VPN) y si existe DNS privado activo. | Instalación | No |
| `moe.shizuku.manager.permission.API_V23` | Enlazar con Shizuku (UID 2000) solo cuando el usuario instala y autoriza Shizuku. | Al tocar Autorizar Shizuku | No |
| `com.rosan.dhizuku.permission.API` | Enlazar opcionalmente con Dhizuku cuando el usuario autoriza la gestión delegada de apps. | Al tocar Autorizar Dhizuku | No |
| `WRITE_SECURE_SETTINGS` | Opcional: conservar ajustes seguros de sistema (escala, animaciones) tras reiniciar; solo mediante ADB o Shizuku. | Manual vía ADB/Shizuku | No |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Abrir directamente el diálogo del sistema para permitir ejecución sin restricciones de batería cuando el usuario lo solicita. | Al tocar «Sin restricciones» en Sistema | No |
| `SYSTEM_ALERT_WINDOW` | Opcional: mostrar el HUD flotante y la Mira Táctica sobre juegos. | Solo al activar HUD flotante | No |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Mantener el HUD o el Firewall VPN local activos durante la sesión de juego. | Al iniciar HUD o Firewall | No |
| `POST_NOTIFICATIONS` | Mostrar la notificación silenciosa de control mientras el HUD o el Firewall están activos (Android 13+). | Al activar servicio en primer plano | No |
| `RECEIVE_BOOT_COMPLETED` | Restaurar estado seguro tras reiniciar si una sesión de juego o modo banco quedó pendiente de reversión. | Instalación | No |
| `READ_SYNC_SETTINGS` / `WRITE_SYNC_SETTINGS` | Consultar y pausar/restaurar sincronización durante perfiles de juego. | Instalación | No |
| `PACKAGE_USAGE_STATS` | Opcional: detectar app en primer plano cuando Accesibilidad no está activa. | Acceso manual en Ajustes | No |
| `WAKE_LOCK` / `ACCESS_WIFI_STATE` | Adquirir `WIFI_MODE_FULL_LOW_LATENCY` solo durante una partida activa. | Instalación | No |
| `ACCESS_NOTIFICATION_POLICY` | Opcional: activar y restaurar No Molestar (DND) en sesiones de juego o estudio. | Acceso manual en Ajustes | No |
| `INTERNET` | **Solo bajo acción explícita del usuario**: comprobar nuevas versiones en GitHub Releases (`api.github.com`) o abrir la descarga oficial de Shizuku/Dhizuku. | Solo bajo acción manual | Solo hacia GitHub |

## 3. Servicio de Accesibilidad (`GameDetectorAccessibilityService`)

- Configurado con `canRetrieveWindowContent="false"`.
- Solo observa el nombre de paquete en primer plano para activar/revertir el perfil de juego. No lee texto en pantalla, contraseñas ni notificaciones.

## 4. VPN local (`GameFirewallVpnService`)

- Crea una interfaz VPN **estrictamente local** (`10.0.0.2/32`) para restringir conectividad de fondo durante partidas. No enruta tráfico hacia servidores externos.

## 5. Enmascaramiento y exportaciones de diagnóstico

- El host de DNS privado se muestra enmascarado por defecto (`•••••.•••`).
- Las exportaciones del diario, diagnóstico y comparativa **redactan automáticamente** dominios DNS privados y rutas personales antes de compartir.
- No se incluyen IMEI, Android ID, dirección IP pública ni ubicación.

## 6. Contacto

Para dudas o reportes de privacidad/seguridad, abre un *issue* en el repositorio oficial `Price627-SAS/atlas-core-android`.
