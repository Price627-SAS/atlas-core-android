# Política de Privacidad — Atlas Core

Última actualización: 2026-12-28 (v4.2.9)  
Responsable: **Price627-SAS** (`com.atlascore.android`)  
Repositorio oficial: `https://github.com/Price627-SAS/atlas-core-android`

## 1. Principio general: local y sin telemetría

- **Sin inicio de sesión con Google**, sin cuentas obligatorias y sin registro de usuario.
- **Sin servicios de IA externa, sin claves de API de terceros ni envío de conversaciones** fuera del dispositivo. Todas las reglas de asistencia y ajuste adaptativo funcionan 100 % en local.
- **Sin publicidad, sin rastreadores, sin analítica y sin telemetría**.
- **Sin grabación de audio**: Atlas Core no solicita permiso de micrófono (`RECORD_AUDIO`).
- Todos los registros (perfiles, reglas, historial de limpieza, benchmarks, diario cifrado AES-256-GCM y preferencias) se almacenan **localmente en tu dispositivo** (DataStore / Android Keystore en Android; `localStorage` en la vista previa web).
- `android:allowBackup="false"` evita copias automáticas en la nube de los datos locales.

## 2. Declaración exacta de permisos en el APK (`AndroidManifest.xml`)

| Permiso | Uso real | Cuándo se solicita | Salida de datos |
|---|---|---|---|
| `QUERY_ALL_PACKAGES` / `<queries>` | Detectar juegos instalados, carpetas residuales reales y los puentes oficiales Shizuku/Dhizuku para aplicar perfiles por paquete. | Instalación | No |
| `ACCESS_NETWORK_STATE` | Leer tipo de conexión (Wi-Fi / datos / VPN) y si existe DNS privado activo. | Instalación | No |
| `KILL_BACKGROUND_PROCESSES` | Cerrar procesos en segundo plano autorizados al usar el optimizador de memoria RAM (con verificación de permiso y manejo honesto de errores). | Instalación (permiso normal) | No |
| `moe.shizuku.manager.permission.API_V23` | Enlazar con Shizuku (UID 2000) solo cuando el usuario instala y autoriza Shizuku. | Al tocar Autorizar Shizuku | No |
| `com.rosan.dhizuku.permission.API` | Enlazar opcionalmente con Dhizuku cuando el usuario autoriza la gestión delegada de apps. | Al tocar Autorizar Dhizuku | No |
| `WRITE_SECURE_SETTINGS` | Opcional: conservar ajustes seguros de sistema (escala, animaciones) tras reiniciar; solo mediante ADB o Shizuku. | Manual vía ADB/Shizuku | No |
| `SYSTEM_ALERT_WINDOW` | Opcional: mostrar el HUD flotante y la Mira Táctica sobre juegos. | Solo al activar HUD flotante | No |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Mantener el HUD flotante (`AtlasOverlayService`) o el Cortafuegos VPN local (`GameFirewallVpnService`) activos en primer plano mientras el usuario los habilita. | Al iniciar HUD o Cortafuegos | No |
| `POST_NOTIFICATIONS` | Mostrar la notificación silenciosa con botón «Detener» mientras el HUD o el Cortafuegos están activos (Android 13+). | Al activar servicio en primer plano | No |
| `RECEIVE_BOOT_COMPLETED` | Restaurar preferencias locales tras reiniciar y reaplicar resolución/DPI guardados **únicamente con Safe-Guard** (confirmación y reversión automática si no se confirma o falla). | Instalación | No |
| `READ_SYNC_SETTINGS` / `WRITE_SYNC_SETTINGS` | Consultar y pausar/restaurar sincronización automática durante sesiones de juego. | Instalación | No |
| `PACKAGE_USAGE_STATS` | Opcional: detectar la app en primer plano cuando Accesibilidad no está activa. | Acceso manual en Ajustes | No |
| `WAKE_LOCK` / `ACCESS_WIFI_STATE` | Adquirir bloqueo Wi-Fi de baja latencia (`WIFI_MODE_FULL_LOW_LATENCY`) solo durante una partida activa. | Instalación | No |
| `ACCESS_NOTIFICATION_POLICY` | Opcional: activar y restaurar No Molestar (DND) en sesiones de juego o estudio. | Acceso manual en Ajustes | No |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Abrir directamente el diálogo del sistema para permitir ejecución sin restricciones de batería cuando el usuario lo solicita. | Al tocar «Sin restricciones» en Sistema | No |
| `INTERNET` | **Solo bajo acción explícita del usuario** para comprobar actualizaciones y verificar el catálogo firmado (detalle en la sección 3). | Solo bajo acción manual | Sí, solo destinos listados abajo |
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | Compatibilidad en Android 10–12 para analizar carpetas autorizadas dentro de **Limpiar**. | Solo bajo acción en Limpiar | No |
| `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion="29"`) | Compatibilidad en Android 10 para mover a papelera o restaurar archivos en la ubicación original autorizada. | Solo bajo acción en Limpiar | No |
| `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` / `READ_MEDIA_AUDIO` | Analizar medios en Android 13+ únicamente cuando el usuario abre **Limpiar** (fotos y documentos personales están protegidos y nunca se preseleccionan). | Solo bajo acción en Limpiar | No |
| `MANAGE_EXTERNAL_STORAGE` | Opcional en Android 11+: inspeccionar y restaurar archivos en carpetas compartidas fuera del espacio interno de la app. | Solo si el usuario concede el permiso en Limpiar | No |

## 3. Qué datos salen del dispositivo (únicas conexiones de red)

Atlas Core **no envía telemetría, uso, diagnóstico ni datos personales**. Las únicas conexiones HTTPS posibles son bajo acción explícita del usuario:

1. **Comprobación de actualizaciones** (`UpdateChecker`): consulta pública de solo lectura a `https://api.github.com/repos/Price627-SAS/atlas-core-android/releases?per_page=30` (enlaces abiertos solo si pertenecen a `https://github.com/`).
2. **Catálogo firmado de módulos** (`DefaultModuleCatalog`): descarga bajo demanda desde `https://raw.githubusercontent.com/Price627-SAS/atlas-core-android/main/docs/modules.json` (verificada con firma criptográfica y anti-rollback; si falla o no hay red, se usa el catálogo local incluido).
3. **Enlaces externos oficiales** (abiertos por el navegador solo si el usuario los pulsa): repositorio oficial en GitHub y páginas oficiales de Shizuku/Dhizuku en GitHub o Google Play.

## 4. Servicio de Accesibilidad (`GameDetectorAccessibilityService`)

- Configurado con `canRetrieveWindowContent="false"`.
- Solo observa el nombre de paquete en primer plano para activar/revertir perfiles de juego. No lee texto en pantalla, contraseñas ni notificaciones, y nunca se inyecta en juegos.

## 5. Cortafuegos VPN local (`GameFirewallVpnService`)

- Crea una interfaz VPN **estrictamente local en el dispositivo**: dual-stack IPv4 (`10.0.0.2/32`, ruta `0.0.0.0/0`, DNS local `10.0.0.1`) e IPv6 (`fd00:0:0:1::2/128`, ruta `::/0`, DNS local `fd00:0:0:1::1`).
- Solo incluye las apps secundarias elegidas por el usuario; nunca enruta tráfico hacia servidores externos y nunca modifica juegos.
- Si el dispositivo o red no permite capturar IPv6, la app lo informa de manera honesta como bloqueo parcial con posible fuga IPv6.

## 6. Enmascaramiento y exportaciones de diagnóstico

- El host de DNS privado se muestra enmascarado por defecto (`•••••.•••`).
- Las exportaciones del diario y diagnóstico **redactan automáticamente** claves, tokens, dominios DNS privados y rutas personales antes de compartir.
- No se incluyen IMEI, Android ID, dirección IP pública ni ubicación.

## 7. Contacto

Para dudas o reportes de privacidad/seguridad, abre un *issue* en el repositorio oficial `Price627-SAS/atlas-core-android`.
