# Atlas Core — Aplicación definitiva

Genera la app Android nativa definitiva en Kotlin + Jetpack Compose, paquete `com.atlascore.android`, repositorio `Price627-SAS/atlas-core-android`, sincronizando a GitHub con Actions en verde y artefacto `atlas-core-debug.apk`. La vista web es espejo; el APK es la verdad. Nada simulado: cada función con efecto real verificable, solo lectura marcada o experimental. Sin datos personales, sin cuentas obligatorias, sin telemetría oculta.

## Corrección inmediata
Atlas Core ya abre y Shizuku autoriza UID 2000, pero las escalas fallan con ROLLED_BACK/BLOCKED_ALLOWLIST. Ejecuta por shell Shizuku `settings put global window_animation_scale`, `transition_animation_scale` y `animator_duration_scale`; verifica con `settings get global`; allowlist exacta para valores 0.1/0.2/0.5/1.0; diario con causa exacta; perfil activo coherente con escala real; hostname DNS redactado por defecto. Sube versión en cada entrega.

## Regla de interfaz para cada función
Toda función configurable se presenta como tarjeta con: interruptor activar/desactivar, título, descripción clara de qué hace, valor actual real, parámetro normal, parámetro óptimo recomendado, nivel Seguro/Normal/Avanzado/Riesgo, requisitos Shizuku/root/permiso, botón aplicar, botón restaurar, estado verificado y entrada en diario. Confirmación antes/después en Avanzado/Riesgo, doble confirmación en Riesgo, snapshot, P-S-E-V-J, rollback individual y global. Todo persiste tras matar/reabrir. Buscador global de funciones y filtros por nivel/categoría/estado.

## Navegación
Inicio/Salud, Optimizar, Juegos, Herramientas, IA, Listas, Auditoría, Diario, Sistema. Barra inferior responsive que no tape contenido, FAB Todo listo sin cubrir tarjetas, Material 3 Expressive día/noche, Material You dinámico, temas Sinfonía Orgánica, Carbon, Lab, Candy, AMOLED, acentos, blur, radio, tipografía, vista previa en vivo, guardar tema propio en un toque con miniatura, duplicar/exportar/importar. Animaciones fluidas, TalkBack, escala de fuente, RTL, plegables/tablet, predictive back, edge-to-edge.

## Inicio y Todo listo
Salud real: batería, temperatura, RAM, almacenamiento, red, DNS redactado, Shizuku/AxManager, privilegio, salud 0-100 explicada. Todo listo autónomo/desatendido: diagnostica, aplica solo seguro reversible, verifica, segunda pasada «Ya está óptimo. No se tocó nada.», reporte breve. Perfiles Diario, Jugar, Ahorro, Equilibrado, Trabajo, Estudio, Viaje, Noche, Personalizado; cada perfil con interruptores por función, parámetros y restauración exacta al salir.

## Funciones heredadas que deben sumarse
Juegos: biblioteca detectable y base actualizable con buscador, agregar juego personalizado, perfil por juego, GameManager modo rendimiento/ahorro/estándar, resolución reversible, Hz, crosshair overlay, No Molestar, congelar fondo, compilación ART, driver GPU opt-in experimental, HUD FPS/temperatura cuando sea real.
Herramientas: caché segura, trim/fstrim, resolución/DPI reversible, DNS privado protegido, Always On Display, blur, escaneo Wi-Fi, luz cálida, mostrar toques, rendimiento fijo, Hz 60/90/120/LTPO, congelar/descongelar, debloat reversible usuario 0, App Ops experto, editor settings/device_config, logcat, laboratorio CPU/IO, benchmarks, prueba de hardware, analizador de almacenamiento/duplicados, permisos/rastreadores, widgets y Tile QS, macros.
Sistema: Doze whitelist, wakelocks, autostart BOOT_COMPLETED, batería/ahorro, datos segundo plano, notificaciones, accesibilidad, pantalla, audio/EQ experimental, red, almacenamiento, memoria LMKd/zRAM experimental solo lectura hasta demostrar efecto, actualizaciones del sistema informativas.
Módulos descargables declarativos firmados SHA-256, catálogo HTTPS actualizable, sin código arbitrario ni shell libre, revocación y rollback si firma falla. Compatibilidad Shizuku/Shizuku-Next/AxManager detectada; sin Shizuku modo útil de diagnóstico, IA local, temas y ajustes propios, con botones Play Store/GitHub y guía ADB inalámbrico.

## Niveles
Básicas/seguras: Todo listo, perfiles, temas, animaciones, caché, auditoría, respaldo.
Normales: Doze whitelist, Hz, resolución, juegos, congelar, App Ops guiado.
Avanzadas: debloat reversible, settings/device_config, ART, driver GPU, macros, módulos.
Riesgo: lista negra editable con cambios irreversibles marcados, doble confirmación, advertencia clara; el riesgo lo decide el usuario final. Lista blanca y negra editables, exportables/importables firmadas, anti-inyección.

## IA neuronal integrada
IA local sin API key por defecto: red neuronal ligera en el dispositivo con aprendizaje dinámico local, memoria por equipo, anticipación, recomendaciones con motivo, autonomía por niveles Solo avisar / Aplicar seguro / Autónomo total con confirmación en riesgo. Aprende de uso, temperatura, batería, juegos, perfiles y resultados P-S-E-V-J; nunca ejecuta fuera de allowlist; explica antes/después; chat persistente que responde, actúa y delega a módulos. Runtime descargable opcional con tamaño, licencia, RAM y hash visibles, descarga solo con consentimiento. IA online opcional simple en tres pasos: elegir Gemini/Groq/OpenAI/compatible, pegar clave cifrada en Keystore, probar; confirmación antes de cada envío, sin datos personales.

## Datos, respaldo y actualizaciones
Fuente única persistente, diario cifrado AES-256-GCM Keystore con cadena SHA-256, rotación de claves/HMAC, respaldo cifrado práctico AES-256-GCM con importar/exportar en un toque, migración desde app anterior, idiomas y traductor de interfaz, changelog por versión, actualización dentro de la app con firma/SHA-256 e instalar encima, canales Canary/Alfa/Beta/Estable, modo seguro si un módulo falla, diagnóstico exportable redactado, créditos John · Price627-SAS y Lilith, frase «Tu equipo, en su mejor punto.», licencia y créditos OSS.

## Entrega por fases sin perder funciones
Fase A: corrección ejecución, tarjetas con interruptores/descripción/parámetros, temas día/noche, perfiles completos. Fase B: juegos y herramientas heredadas. Fase C: IA neuronal dinámica y chat delegable. Fase D: módulos descargables, respaldo, idiomas, updates, pulido final. Cada fase: versión nueva, pruebas, Actions verde, tabla paridad web/APK, criterios de aceptación en teléfono real y lista de lo que falta. No declares terminada una función si en el APK no se ve, no persiste o no tiene efecto verificable.
# Atlas Core — Expansión total adicional

Suma todo esto al MD definitivo sin quitar nada. Cada función como tarjeta con interruptor, descripción, valor real, parámetro normal, parámetro óptimo, nivel, requisitos, aplicar, restaurar, verificación P-S-E-V-J y diario.

## Automatización y disparadores
Reglas por hora, batería, carga, temperatura, Wi-Fi/red, Bluetooth, ubicación aproximada con permiso, app/juego abierto, pantalla encendida/apagada, auriculares, modo avión, reinicio. Acciones: perfil, Todo listo, congelar, Hz, brillo, No Molestar, macro. Historial de disparos, pausa global, prueba de regla, evitar bucles.

## Batería y energía
Salud/ciclos cuando OEM lo exponga sin inventar, consumo por app, wakelocks, Doze, standby buckets, optimización por app, carga adaptativa informativa, alertas temperatura, perfiles por porcentaje, estadísticas de pantalla encendida, recomendaciones IA.

## Pantalla, tacto y audio
Brillo adaptativo/manual, Hz por app, resolución/DPI, escala fuente, contraste, colores, luz cálida, Always On Display, timeout, rotación, gestos, sensibilidad táctil cuando exista, mostrar toques, crosshair, volumen por canal, EQ experimental, balance, mono, vibración/háptica.

## Red y conectividad
Wi-Fi escaneo/señal, datos móviles, DNS privado protegido y redactado, VPN estado, proxy, Bluetooth, NFC, hotspot, avión, preferencia 5G/4G cuando shell lo permita, ping/latencia/velocidad, consumo por app, firewall por App Ops/datos segundo plano.

## Apps y privacidad
Gestor completo: buscar, tamaño, caché, permisos, rastreadores, autostart, segundo plano, congelar/descongelar, debloat reversible, App Ops, clonar informativo, exportar lista, respaldo de configuración, permisos peligrosos con línea de tiempo, sensores cámara/micrófono/ubicación, portapapeles, accesibilidad activa, administradores de dispositivo, VPN activa, certificados.

## Almacenamiento y archivos
Analizador visual, grandes archivos, duplicados, caché por app, descargas, papelera, trim/fstrim, limpieza segura con vista previa, respaldo cifrado programado, importar/exportar temas/perfiles/listas/diario.

## Rendimiento y laboratorio
CPU/GPU/RAM/IO en vivo, temperatura sensores, thermal throttling, benchmarks comparables, compilación ART por app/global, shader cache, GameManager, driver GPU/ANGLE experimental, LMKd/zRAM solo lectura, procesos, servicios, logcat filtrado, prueba hardware pantalla/táctil/sensores/cámara/altavoz/micrófono/vibración.

## Seguridad y riesgo
Lista blanca/negra editables firmadas, Risk con doble confirmación, snapshot antes, rollback, modo seguro, bloqueo con biometría opcional, ocultar valores sensibles, diagnóstico redactado, verificación firma módulos/updates, SBOM y créditos OSS.

## IA y personalización
IA local neuronal con aprendizaje dinámico, memoria por equipo, predicción de perfil, detección anomalías, explicación en lenguaje simple, chat que responde/actúa/delega, autonomía por niveles, IA online opcional cualquier API, idiomas/traductor, temas Material 3 Expressive día/noche Material You, iconos adaptativos, widgets, Tile QS, accesos directos, pantalla de inicio personalizable con tarjetas reordenables.

## Calidad
Buscador global, favoritos, recientes, deshacer, historial, exportar reporte, pruebas unitarias/instrumentadas, accesibilidad, rendimiento medido, paridad web/APK, changelog, actualización en app, beta cerrada antes de público.

# Atlas Core — Todo y más, checklist exhaustiva

No omitas ninguna categoría. Si Android sin root no permite efecto global, implementa lectura real, alternativa parcial honesta o experimental marcado; nunca simules.

## Identidad, migración y publicación
Nombre único Atlas Core, paquete com.atlascore.android, repo atlas-core-android, créditos John/Lilith, frase, licencia, OSS, SBOM, privacidad, página pública tras beta, migración/importación, firma release, canales, changelog, updates en app, rollback datos, modo seguro.

## Arranque y persistencia
Abre sin permisos, sin crash, pantalla recuperable, fuente única, todo persiste, respaldo cifrado un toque, importar/exportar, temas/perfiles/listas/diario, redacción secretos/DNS.

## Interfaz
Material 3 Expressive día/noche, Material You, diversidad colores, adaptativo teléfono/tablet/plegable, tarjetas interruptor/descripción/valor real/normal/óptimo/nivel/aplicar/restaurar, buscador, favoritos, recientes, reordenar inicio, widgets, Tile QS, accesos, TalkBack, RTL, fuente, predictive back.

## IA
Neuronal local aprendizaje dinámico, memoria equipo, anticipación, anomalías, predicción perfil, chat responde/actúa/delega, autonomía niveles, runtime descargable consentido, online opcional cualquier API/Gemini, confirmación envío, sin datos personales.

## Optimización
Todo listo idempotente, perfiles todos, animaciones, caché, trim/fstrim, ART, shader, procesos, servicios, RAM, LMKd/zRAM lectura, thermal, benchmarks, laboratorio, hardware test, logcat.

## Juegos
Base actualizable/buscador/personalizado, perfil por juego, GameManager, Hz, resolución, crosshair, HUD, No Molestar, congelar fondo, driver GPU/ANGLE experimental, red latencia, temperatura.

## Apps
Gestor, tamaño/caché, permisos/rastreadores, App Ops, autostart, standby, congelar, debloat reversible, datos fondo, notificaciones, accesibilidad, administradores, certificados, VPN, sensores.

## Energía/red/pantalla/audio
Batería salud/ciclos si OEM, wakelocks, Doze, consumo, carga, brillo, Hz app, DPI, AOD, tacto, háptica, EQ experimental, Wi-Fi/datos/DNS/VPN/proxy/Bluetooth/NFC/hotspot/ping/velocidad.

## Automatización/macros/módulos
Disparadores hora/batería/carga/temp/red/app/pantalla/auriculares/reinicio, macros, módulos declarativos firmados catálogo HTTPS, Shizuku/AxManager, sin Shizuku útil, botones descarga/guía.

## Seguridad/riesgo
Allowlist UID 2000, lista blanca/negra editables firmadas, Risk doble confirmación, snapshot, P-S-E-V-J, diario Keystore AES-GCM SHA-256, HMAC/rotación, biometría opcional, diagnóstico redactado.

## Calidad/entrega
Pruebas, Actions verde, artefacto APK, paridad web/APK, aceptación teléfono, versión nueva, lista faltantes, fases A-D sin perder funciones, no declarar terminado sin efecto verificable.
# Atlas Core — Lo que faltaba (adenda obligatoria al MD Todo y más)

Pega esta adenda junto a `ATLAS-CORE-TODO-Y-MAS.md`. No quita nada: cierra los huecos que quedaron al resumir la especificación maestra v2.2 y las funciones heredadas. Cada punto es criterio de aceptación, no adorno. Si una función no se ve en el APK, no persiste tras matar/reabrir o no tiene efecto verificable, no está terminada.

## 1. Navegación y perfiles que faltaban
- Sección propia **Módulos** en la navegación (catálogo, instalados, actualizaciones, revocados), además de Inicio/Salud, Optimizar, Juegos, Herramientas, IA, Listas, Auditoría, Diario y Sistema.
- Accesos directos de **Novedades** en Inicio: lo nuevo de la versión, con salto directo a cada función.
- Perfiles **Privacidad** y **Rendimiento** sumados a Diario, Jugar, Ahorro, Equilibrado, Trabajo, Estudio, Viaje, Noche y Personalizado. Cada perfil restaura exactamente el estado anterior al salir.

## 2. Ejecución segura exacta (AllowlistExecutor)
- Ejecutor UID 2000 con prefijo y subcomando exactos, parámetros validados por rango/enumeración, sin metacaracteres de inyección, timeout acotado y lectura concurrente de salida/error.
- Shizuku con **carga diferida**: el arranque nunca depende de Shizuku; si no corre, la app abre en modo útil sin Shizuku y lo dice.
- Compatibilidad por fabricante con degradación honesta: Honor/MagicOS, Samsung, Xiaomi, Pixel y Motorola. Lo que un OEM bloquee se marca solo lectura/no soportado, nunca se simula.

## 3. Guardas térmicas con números
- Normal ≤38 °C: todo permitido. Precaución 39–41 °C: bloquea fstrim e inferencia local pesada. Crítico ≥42 °C o térmico severo: bloquea escrituras y automatizaciones; deja auditoría y rollback.
- fstrim exige batería ≥30 % o carga con temperatura normal.
- Disparadores con **histéresis 120 s y cooldown**, persistentes tras reinicio, paso obligatorio por AllowlistExecutor y P-S-E-V-J, sin bucles.

## 4. Diario y respaldo con detalle criptográfico
- Diario cifrado AES-256-GCM, clave no exportable en Android Keystore (StrongBox si existe, TEE si no), IV aleatorio por entrada, AAD con id y timestamp, encadenamiento SHA-256, escritura atómica temporal+fsync+rename, recuperación sin sobrescribir si la clave se invalida.
- Deshacer **último cambio** y **deshacer todo** desde el diario, además de rollback individual/global.
- Respaldo cifrado práctico por SAF: crear/compartir/restaurar en un toque, contraseña opcional o biometría, respaldo automático programado, verificación de integridad y **vista previa antes de restaurar**. Importa respaldos de la app anterior.
- Exportar/importar tema propio también por **QR**, además de archivo.

## 5. Módulos declarativos con contrato
- Contrato común `AtlasModuleSpec`: id, versión, requiere UID 2000, fallback solo lectura, reversible, nivel térmico, precondiciones, claves de snapshot y estrategia de rollback.
- Los 10 módulos de la maestra con nombre y alcance: LMKd/zRAM, escalas de animación, supresión de ruido de voz, gestión de audio, reverb, telemetría/tacto/almacenamiento, auditoría de autostart, motor de disparadores, Doze/wakelocks y auditoría de permisos/sensores.
- Audio real y acotado: NoiseSuppressor, AcousticEchoCanceler y AutomaticGainControl nativos; detección Dolby/EQ, BassBoost y Virtualizer según salida activa con snapshot atómico; EnvironmentalReverb con respaldo PresetReverb y exclusiones de llamadas, accesibilidad, navegación y No Molestar. Experimental hasta demostrar efecto en teléfono.
- Doze/wakelocks con dumpsys deviceidle/power/batterystats, standby buckets y App Ops reversibles, con exclusiones críticas de mensajería, telefonía y accesibilidad activa.
- Catálogo con fuentes HTTPS personalizables y repositorios comunitarios sin cuentas; firmante, clave pública, revocación y rollback automático si firma o verificación fallan. Sin código arbitrario ni shell libre.

## 6. IA que aprende de verdad
- Anticipación por tendencia: historial local de instantáneas para estimar drenaje de batería y ritmo de llenado de almacenamiento, además de temperatura, red, permisos peligrosos nuevos y degradación.
- Retroalimentación visible «Esto ayudó» / «No ayudó» que entrena la IA local en el equipo; pesos solo en ese teléfono, borrables.
- Registro de error exportable y diagnóstico solo lectura exportable con redacción automática de DNS personal y secretos.

## 7. Juegos completos
- Base de juegos con variantes regionales, detección de instalados y agregar juego personalizado.
- GameManager estándar/rendimiento/batería con escala de renderizado y FPS; HUD de temperatura, batería, RAM y cronómetro cuando sea real.

## 8. Calidad, permisos y entrega verificable
- Presupuesto de rendimiento medido por fase: tamaño de APK, arranque en frío, RAM en reposo y consumo en segundo plano. La suite no puede ser la app que más consume.
- Cada permiso peligroso se explica antes de pedirlo; nunca todos al abrir. Servicios en primer plano con tipo Android 14+, notificaciones y alarmas exactas solo si imprescindibles.
- Repo con `gradlew` incluido, versionCode creciente, firma release del propietario desde el inicio (sin pedir claves en chat), copia de la especificación en `docs/ATLAS_CORE_SPEC.md` y contratos como base de pruebas en CI.
- Tabla de paridad por fase: función / dónde se ve en el APK / probado en teléfono real sí-no. La vista web es espejo; el APK es la verdad.
- Criterios de aceptación de la fase 1: abre sin permisos, persiste tras matar/reabrir, Todo listo dos veces con «ya está óptimo» en la segunda, un cambio P-S-E-V-J completo, rollback individual y global, modo sin Shizuku útil, diario cifrado accesible solo dentro de la app, Actions en verde y prueba real antes de declarar terminada la fase.
# Atlas Core v2.6 — Accionable y operativo

Corrige en teléfono real: muchas tarjetas solo muestran información y varias funciones fallan al instante con ROLLED_BACK exit=-1 IllegalArgumentException: process hasn't exited en settings, sm fstrim y cmd package compile.

## Bug crítico Shizuku
Reescribe el ejecutor UID 2000: lanza proceso, lee stdout/stderr en hilos concurrentes, espera con waitFor(timeout), solo llama exitValue tras terminar, destruye al vencer plazo, devuelve exit/stdout/stderr reales. Nunca marques fallo por consultar salida antes de tiempo. Pruebas unitarias con proceso lento, salida grande y timeout. Escalas 0.1/0.2/0.5/1.0, fstrim y ART deben aplicar/verificar o dar causa real del sistema, no error interno.

## Todo accionable
Cada función con interruptor o botón operativo, descripción, valor real, normal, óptimo, nivel, aplicar, restaurar, verificación y diario. Nada solo informativo salvo lectura marcada: auditoría con acciones por app, módulos con activar/desactivar real, IA con delegación ejecutable, juegos con GameManager/ART/HUD operativos, herramientas con toggles que cambien estado verificable, listas editables funcionales, respaldo/temas/idiomas/updates operables. Si OEM bloquea, estado honesto y alternativa.

## Visual
Carbon oscuro verdoso por defecto en todas las secciones, no azul claro al navegar. Material 3 Expressive día/noche y Material You conservando identidad web. Sin datos muestra, módulos deduplicados, DNS redactado.

## Entrega
Versión 2.6.0, pruebas, sincroniza GitHub, Actions verde, artefacto nuevo, tabla Web/APK/Teléfono y checklist: escala, perfil, fstrim, ART, toggle herramienta, módulo, IA delega, tema persiste.

## Compatibilidad Android
Mantén minSdk 29 (Android 10). Sube compileSdk y targetSdk a 36 si el SDK de Actions lo soporta; si no, deja 35 y documenta bloqueo. Instala plataformas;android-36 y build-tools compatibles en workflow. Verifica instalación y arranque en Android 17 real sin perder Android 10-15. Degradación honesta por API/OEM en cada tarjeta.

## Máxima compatibilidad universal
Compatibilidad para cualquier teléfono Android 10+ razonablemente posible: ABIs arm64-v8a, armeabi-v7a y x86_64 en APK universal o splits; detección CPU/GPU/SoC/fabricante/API y adaptadores OEM Honor/MagicOS, Samsung/One UI, Xiaomi/HyperOS, Pixel, Motorola, Oppo/Realme, Vivo y genérico. Incluye código, recursos, reglas y módulos declarativos necesarios dentro de la app para habilitar funciones sin root; módulos descargables firmados para ampliar compatibilidad. GPU Adreno/Mali/PowerVR/Xclipse detectada con rutas seguras y experimental marcado. Sin prometer kernel/root: degradación honesta, alternativa parcial y verificación real por equipo. Matriz de compatibilidad visible en Sistema y pruebas por API/ABI/OEM.

## Selector de protocolo por área/función
Sin root, cada tarjeta permite elegir protocolo: modo Solo lectura/Seguro/Normal/Avanzado/Riesgo, ejecución Manual/Automático/Disparador/IA local, privilegio Sin Shizuku/Shizuku-AxManager/ADB, parámetros Normal/Óptimo/Personalizado y alcance Global/Perfil/Juego/App cuando Android lo permita. Riesgo con doble confirmación. Persistir elección, mostrar protocolo activo, restaurar snapshot y registrar en diario. Límites kernel/OEM con alternativa parcial honesta.

## Activación granular, por modos y perfiles
El usuario activa cada protocolo por su cuenta de tres formas combinables: granular por función/tarjeta con interruptor y parámetros; por modo Solo lectura/Seguro/Normal/Avanzado/Riesgo; y por perfil Diario/Jugar/Ahorro/Equilibrado/Trabajo/Estudio/Viaje/Noche/Privacidad/Rendimiento/Personalizado. Dominios: red, procesador, memoria, temperatura, zRAM/LMKd, gobernador equivalente sin root, pantalla, batería, almacenamiento, audio, privacidad, automatización e IA. Precedencia clara: granular manual manda sobre perfil, Riesgo siempre confirma, snapshot/restaurar, persistencia y diario P-S-E-V-J.

## Temas parejos y personalización total
Igual número de temas claros y oscuros, cada tema con variante día/noche. Carbon oscuro verdoso por defecto. Material 3 Expressive y Material You con semilla de color, acento, fondo, superficie, radio, blur, tipografía, densidad, iconos, navegación, tarjetas reordenables, vista previa en vivo, guardar tema propio en un toque con miniatura/QR, duplicar/exportar/importar. Persistencia tras matar/reabrir y contraste accesible.

## Protocolos de red Android integrados
Tarjetas accionables granulares/modo/perfil para IPv4/IPv6 estado, TCP/UDP/QUIC diagnóstico, HTTP/HTTPS/TLS/WebSocket/gRPC informativo, DNS/DoT privado protegido y DoH por app cuando exista, mDNS, Wi-Fi 802.11/WPA2/WPA3/Direct/hotspot estado, 4G/5G/VoLTE/VoWiFi/APN lectura, DHCP/ICMP ping/latencia, VPN WireGuard/OpenVPN/IKEv2 estado, Bluetooth BLE/NFC, FCM/MQTT/SIP-RTP estado. Sin root solo cambios permitidos por Android/Shizuku; resto lectura honesta, parámetros normal/óptimo, aplicar/restaurar/verificar/diario.

## DNS por situación/perfil
Perfiles DNS accionables granulares/modo/perfil con latencia real medida, aplicar/restaurar/verificar/diario y confirmación antes de sobrescribir DNS privado existente: Privacidad NextDNS personalizado, Velocidad Cloudflare 1.1.1.1, Seguridad Quad9 9.9.9.9, Sin anuncios AdGuard 94.140.14.14, Familia OpenDNS, Compatibilidad Google 8.8.8.8, Jugar menor latencia medida, Trabajo seguro, Viaje Wi-Fi público, Automático operador. DoT hostname cuando aplique, DNS redactado en UI/exportes.

Corrección DNS: activación por perfil y granular por tarjeta; no por modo genérico.

## Gobernadores CPU/GPU/RAM/ZRAM
Tarjetas por perfil y granulares: CPU performance/powersave/ondemand/conservative/interactive/schedutil/userspace lectura real si disponible; GPU performance/powersave/simple_ondemand/msm-adreno-tz/devfreq según Adreno/Mali/Xclipse; RAM LMKd/presión/standby/Doze/caché; ZRAM lz4/zstd/lzo/lzo-rle, tamaño y swappiness lectura. Sin root no prometer cambio kernel: protocolo equivalente accionable con GameManager, Hz, animaciones, fondo contenido, thermal guard, aplicar/restaurar/verificar/diario y experimental marcado.

## Modos de renderizado GPU
Tarjetas por perfil y granulares: HWUI, Vulkan, OpenGL ES, ANGLE, Skia Graphite/Ganesh lectura, driver GPU sistema/actualizado opt-in experimental por app, forzar GPU/capas/MSAA 4x/perfil GPU/overdraw diagnóstico cuando Android/Shizuku lo permita. Valor real, normal/óptimo, aplicar/restaurar/verificar/diario, sin prometer cambio global sin root.

## Lenguaje claro para usuario
Toda tarjeta explica en español simple: qué es, para qué sirve, qué pasa si lo activas, qué pasa si lo apagas, valor actual, normal, óptimo, riesgo y cómo revertir. Término técnico entre paréntesis, glosario tocable, ejemplos cotidianos, antes/después, semáforo seguro/precaución/riesgo, modo Principiante por defecto y Avanzado opcional, botón «Explícamelo» con IA local, confirmaciones sin jerga. Nada de siglas sin explicación.

## Botones Liberar/Impulsar
Botones claros por perfil y granulares: Impulsar CPU/GPU, Liberar RAM, Optimizar ZRAM lectura/protocolo equivalente, Reiniciar Wi-Fi/datos con confirmación, Limpiar caché segura, Dalvik/ART caché solo cuando Android lo permita sin prometer borrado global, temporales con vista previa, fstrim. Antes/después medido, guardas térmicas, no matar apps esenciales, snapshot/diario/restaurar, lenguaje simple y resultado honesto si OEM bloquea.

## Rendimiento y navegación fluida
Presupuesto medido: arranque frío, navegación entre secciones y scroll sin tirones. LazyColumn/LazyGrid con keys estables, paginación auditoría/apps, caché de lecturas, trabajo pesado en IO/default nunca en UI, evitar auditoría completa al abrir, estado granular para no recomponer toda la pantalla, imágenes/iconos ligeros, Baseline Profile, R8/minify en release, animaciones Material 3 sin bloquear, skeleton breve solo si hace falta, métricas FPS/jank en laboratorio.

## Restablecer cortina/navegación sin reiniciar
Botón «Restablecer cortina y navegación» por perfil/granular: con Shizuku reinicia SystemUI de forma controlada si Android/OEM lo permite, restaura modo navegación/gestos, brillo/rotación si quedaron trabados, confirma antes, avisa parpadeo breve y pérdida temporal de notificaciones en pantalla, verifica respuesta y registra diario. Si OEM bloquea, guía alternativa sin reiniciar teléfono.

## Checklist final no olvidar
Onboarding lenguaje claro, permisos uno por uno, accesibilidad TalkBack/fuente/RTL, widgets/Tile QS/accesos, modo seguro, diagnóstico redactado, respaldo cifrado, idiomas/traductor, changelog/updates en app, matriz compatibilidad API/ABI/OEM, privacidad sin telemetría, licencia/OSS/SBOM, beta cerrada, firma release pendiente JDK, pruebas teléfono real y tabla paridad.
