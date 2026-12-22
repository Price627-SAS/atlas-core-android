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
