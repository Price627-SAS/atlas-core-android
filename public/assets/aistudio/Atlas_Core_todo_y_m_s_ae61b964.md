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
