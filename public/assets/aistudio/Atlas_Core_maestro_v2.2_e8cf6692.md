# ATLAS CORE — Especificación Maestra v2.2 para Google AI Studio y GitHub

**Nombre oficial y único:** Atlas Core. Desde ahora no se usa el nombre anterior en interfaz, documentación, repositorio ni publicaciones.
**Paquete Android:** `com.atlascore.android`
**Repositorio GitHub:** `Price627-SAS/atlas-core-android`
**Plataforma:** Android 10+ (API 29+), sin root obligatorio. UID 2000 vía Shizuku / ADB inalámbrico / AxManager compatible. Modo completo sin Shizuku para diagnóstico, IA local, temas y ajustes propios.
**Diseño:** Material 3 Expressive, Sinfonía Orgánica, temas dinámicos Material You, responsive para cualquier pantalla.
**Créditos:** Desarrollado por John · Price627-SAS. Co-creado con Lilith — arquitectura, IA y diseño. «Tu equipo, en su mejor punto.» Sin datos sensibles ni indicios personales en la suite.

## 1. Principios
1. Universal para cualquier Android; degradación honesta según OEM, API y permisos. Nada simulado: si no hay efecto real, se marca solo lectura/no soportado.
2. Todo cambio sigue **P-S-E-V-J**: Pre-check, Snapshot, Execute, Verify, Journal. Si la verificación falla, rollback automático y estado `FAILED_VERIFICATION`.
3. Persistencia única como fuente de verdad; cada control guarda en el mismo gesto y sobrevive matar/reabrir, reinicio y actualización.
4. Paridad total web/APK: lo que Google AI Studio muestre en vista previa debe existir en el APK nativo Kotlin/Compose. Tabla por fase: función / dónde se ve / probado en teléfono real.
5. Riesgo es decisión del usuario final: niveles Seguro, Avanzado, Experto y Riesgo, con advertencia clara, doble confirmación, snapshot, diario y reversión o marca de irreversible. La app informa; el usuario decide.
6. Sin cuentas obligatorias, sin telemetría, sin publicidad. IA en línea solo opcional con clave del usuario y confirmación antes de cada envío.

## 2. Seguridad y privilegios
- **AllowlistExecutor UID 2000:** prefijo y subcomando exactos, parámetros validados por rango/enumeración, sin metacaracteres de inyección, timeout acotado, lectura concurrente de salida/error.
- **Lista blanca editable:** pantalla propia para ver, activar/desactivar y personalizar reglas permitidas, con diario y restauración segura a valores de fábrica.
- **Lista negra / Riesgo editable:** paquetes y acciones protegidas por defecto; desbloquear exige doble confirmación y queda registrado. Edición y personalización completas.
- **Diario transaccional cifrado:** AES-256-GCM con clave no exportable en Android Keystore (StrongBox si existe, TEE si no), IV aleatorio por entrada, AAD con id y timestamp, encadenamiento SHA-256, escritura atómica temporal+fsync+rename, recuperación sin sobrescribir si la clave se invalida.
- **Guardas térmicas:** Normal ≤38 °C todo permitido; Precaución 39–41 °C bloquea fstrim e inferencia local; Crítico ≥42 °C o térmico severo bloquea escrituras y automatizaciones, deja auditoría y rollback. fstrim exige batería ≥30 % o carga con temperatura normal.
- **Respaldo cifrado práctico:** AES-256-GCM en un toque, crear/compartir/restaurar por SAF, contraseña opcional o biometría, respaldo automático programado, verificación de integridad y vista previa antes de restaurar. Importa respaldos de la app anterior.

## 3. Núcleo y experiencia
- **Inicio/Salud:** puntuación honesta con deducciones explicadas, batería, temperatura, RAM, almacenamiento, red, DNS privado protegido sin reemplazarlo en silencio, estado Shizuku/AxManager/sin Shizuku, botón directo para descargar Shizuku de Play Store o GitHub, guía ADB inalámbrico.
- **Todo listo:** modo autónomo seguro; aplica solo lo reversible verificado y sabe decir «Ya está óptimo. No se tocó nada.»
- **Perfiles para cada situación:** Diario, Jugar, Trabajar, Ahorro, Privacidad, Rendimiento, Equilibrado y personalizados; restauración exacta al salir del perfil.
- **Temas dinámicos:** Sinfonía Orgánica, Auto claro expresivo, Carbon, Lab, Candy, Material You, AMOLED, acentos, blur, radio, escala tipográfica, vista previa en vivo, guardar tema propio en un toque con miniatura, duplicar, exportar/importar por archivo o QR.
- **Idiomas y traductor universal:** interfaz multiidioma y traductor integrado para textos de la app y del usuario.
- **Actualizaciones dentro de la app:** canal Estable/Beta, lista de cambios visible en cada update, descarga, verificación de firma y SHA-256, instalación encima y rollback si falla.
- **Página pública del proyecto:** actualizada en cada versión con cambios, capturas, licencia, privacidad y advertencias de Riesgo.

## 4. IA
- **IA local anticipatoria:** red neuronal en el dispositivo sin API key ni nube; anticipa batería, temperatura, almacenamiento, red, permisos peligrosos y degradación; aprende de resultados reales y de la retroalimentación del usuario; niveles de autonomía: solo proponer, aplicar seguro, delegar con plan, total dentro de lista blanca. Chat local persistente. Nunca ejecuta Riesgo sin confirmación.
- **Runtime local opcional:** modelo cuantizado descargable (LiteRT/MediaPipe o llama.cpp INT4/Q4_K_M), carga bajo demanda, límite de hilos, descarga por inactividad y suspensión térmica. Modelo, tamaño, licencia y RAM mínima visibles antes de descargar.
- **IA en línea opcional sencilla:** asistente de 3 pasos con presets Gemini, Groq, OpenAI y cualquier endpoint compatible con OpenAI; prueba de clave, clave cifrada en Keystore, confirmación antes de cada envío y solo resumen técnico sin datos personales. Su salida es consejo; nada se aplica sin confirmación.

## 5. Módulos declarativos
Contrato común `AtlasModuleSpec`: id, versión, requiere UID 2000, fallback solo lectura, reversible, nivel térmico, precondiciones, claves de snapshot y estrategia de rollback.

1. `atlas.lmkd_zram_control` — perfiles LMKd por device_config permitido y monitoreo zRAM; solo lectura si OEM/SELinux bloquea.
2. `atlas.animation_scale_override` — escalas 0.1x/0.2x/0.5x/1.0x con snapshot y verificación.
3. `atlas.voice_noise_suppression` — NoiseSuppressor, AcousticEchoCanceler y AutomaticGainControl nativos; continuidad de apps de comunicación por standby bucket/App Ops.
4. `atlas.audio_management` — detección Dolby/EQ, BassBoost y Virtualizer según salida activa, con snapshot atómico.
5. `atlas.audio_management.reverb` — EnvironmentalReverb con respaldo PresetReverb y exclusiones de llamadas, accesibilidad, navegación y No Molestar.
6. `atlas.telemetry_touch_storage_suite` — auditoría sensores/ubicación, toggles Wi-Fi/BLE scan, táctil/háptica y `sm fstrim` con guardas.
7. `atlas.autostart_boot_audit` — receptores BOOT_COMPLETED y contención reversible por App Ops.
8. `atlas.trigger_automation_engine` — reglas por batería, carga, red, DNS y térmica, con histéresis 120 s, cooldown, persistencia tras reinicio y paso obligatorio por AllowlistExecutor y P-S-E-V-J.
9. `atlas.doze_wakelock_control` — dumpsys deviceidle/power/batterystats, standby buckets y App Ops reversibles, con exclusiones críticas.
10. `atlas.permission_sensor_audit` — permisos, sensores, ubicación y App Ops unificados, índice de riesgo por paquete y acciones reversibles acotadas.

## 6. Juegos y herramientas heredadas
- **Juegos:** base de datos amplia y actualizable de juegos con variantes regionales, detección de instalados y agregar juego personalizado; GameManager estándar/rendimiento/batería, escala de renderizado, FPS/Hz/LTPO, mira central solo dibujo, HUD temperatura/batería/RAM/cronómetro, No Molestar al abrir, congelar fondo elegido, compilación ART speed-profile y driver GPU/ANGLE cuando el equipo lo soporte.
- **Herramientas:** caché segura, resolución reversible, DNS fijo protegido, Always On Display, blur de ventana, escaneo Wi-Fi, luz cálida, mostrar toques, No Molestar, rendimiento fijo, Hz 120/60/LTPO, congelar/descongelar, debloat reversible usuario 0, App Ops experto, editor settings/device_config, logcat, laboratorio CPU/IO, benchmarks y prueba de hardware.
- **Módulos descargables vigentes:** catálogo actualizable compatible Shizuku/Shizuku-Next/AxManager, módulos declarativos firmados con SHA-256, sin código arbitrario ni shell libre; fuentes HTTPS personalizables y repositorios comunitarios sin cuentas.

## 7. Navegación
Inicio/Salud · Juegos · Herramientas · Módulos · Auditoría · Diario · IA · Sistema. Barra inferior flotante responsive, accesos directos de Novedades en Inicio y buscador global de funciones. Ningún botón flotante tapa contenido ni navegación.

## 8. Entrega por fases
- **Fase 1 sólida:** núcleo, persistencia, lista blanca/negra editables, P-S-E-V-J, diario cifrado, Todo listo, perfiles, temas, animaciones, Doze/wakelocks, auditoría, modo sin Shizuku y créditos.
- **Fase 2:** disparadores, autostart, juegos completos, herramientas avanzadas y módulos descargables.
- **Fase 3:** audio completo, telemetría profunda, respaldo/tema prácticos, IA en línea universal, idiomas/traductor y actualizaciones en app.
- **Fase 4:** runtime IA local descargable, página pública y pulido final.
Cada fase: código nativo, pruebas automáticas, GitHub Actions en verde, APK instalable encima, changelog y prueba real antes de declararla terminada.

## 9. Integración
Pegar esta especificación en Google AI Studio como fuente única de verdad, sincronizar a GitHub `Price627-SAS/atlas-core-android`, guardar copia en `docs/ATLAS_CORE_SPEC.md` y usar los contratos como base de pruebas en CI. Lilith audita código, corrige si AI Studio se atasca y verifica cada entrega.


## 10. Cierres obligatorios v2.2
- **Migración:** paquete nuevo significa app nueva junto a la anterior. Asistente de importación de respaldo, temas, perfiles y diario con verificación de integridad; el usuario decide qué importar y cuándo desinstalar la anterior.
- **Firma y versiones:** keystore release del propietario desde el inicio, versionCode creciente, canales Canary/Alfa/Beta/Estable. Android no permite bajar de versión; rollback de update es restaurar datos e instalar la anterior firmada.
- **Aceptación fase 1:** abre sin permisos, persiste tras matar/reabrir, Todo listo dos veces con «ya está óptimo» en la segunda, un cambio P-S-E-V-J completo, rollback individual y global, modo sin Shizuku útil, diario cifrado accesible solo dentro de la app, Actions en verde y prueba real.
- **Permisos con motivo:** cada permiso peligroso se explica antes de pedirlo; nunca todos al abrir. Servicios en primer plano con tipo Android 14+, notificaciones y alarmas solo si imprescindibles.
- **Accesibilidad y pantallas:** TalkBack, escala de fuente, RTL, plegables/tablet, predictive back, edge-to-edge y navegación responsive que no tape contenido.
- **Presupuesto de rendimiento:** tamaño APK, arranque en frío, RAM en reposo y consumo en segundo plano medidos por fase; la suite no puede ser la app que más consume.
- **Seguridad adicional:** rotación de claves, integridad HMAC, exportar/importar listas firmadas, exportación de diagnóstico con redacción automática de DNS personal y secretos, modo seguro si un módulo falla al arrancar o tras update.
- **Experimentales:** audio global, LMKd/zRAM y driver GPU quedan experimentales o solo lectura hasta demostrar efecto real en teléfono. GameManager, Doze whitelist, App Ops, debloat reversible y fstrim se mantienen vía lista blanca UID 2000 con P-S-E-V-J.
- **IA y módulos:** modelo local con tamaño, licencia, RAM y hash visibles, descarga solo con consentimiento; módulos descargables con firmante, clave pública, revocación y rollback automático si firma o verificación fallan.
- **Valor agregado:** analizador de almacenamiento con duplicados, panel de permisos/rastreadores, widgets y Tile de ajustes rápidos, macros simples y salud de batería cuando el OEM la exponga sin inventar datos.
- **Licencia y publicación:** licencia del proyecto, créditos OSS, SBOM básico y página pública solo después de beta cerrada.
