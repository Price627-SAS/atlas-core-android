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
1. `atlas.lmkd_zram_control`
2. `atlas.animation_scale_override`
3. `atlas.voice_noise_suppression`
4. `atlas.audio_management`
5. `atlas.audio_management.reverb`
6. `atlas.telemetry_touch_storage_suite`
7. `atlas.autostart_boot_audit`
8. `atlas.trigger_automation_engine`
9. `atlas.doze_wakelock_control`
10. `atlas.permission_sensor_audit`

## 6. Juegos y herramientas heredadas
- Base de datos de juegos, GameManager, escala de renderizado, FPS/Hz/LTPO, mira central solo dibujo, HUD, DND, ART speed-profile, GPU/ANGLE experimental.
- Herramientas: caché segura, resolución, DNS protegido, AOD, blur, escaneo Wi-Fi, luz cálida, toques, DND, Hz, congelar/descongelar, debloat reversible, App Ops, settings/device_config, logcat, laboratorio CPU/IO, benchmarks, hardware y catálogo de módulos declarativos firmados SHA-256.

## 7. Navegación
Inicio/Salud · Juegos · Herramientas · Módulos · Auditoría · Diario · IA · Sistema.

## 8. Entrega por fases
- **Fase 1 sólida:** núcleo, persistencia, lista blanca/negra editables, P-S-E-V-J, diario cifrado, Todo listo, perfiles, temas, animaciones, Doze/wakelocks, auditoría, modo sin Shizuku y créditos.
- **Fase 2:** disparadores, autostart, juegos completos, herramientas avanzadas y módulos descargables.
- **Fase 3:** audio completo, telemetría profunda, respaldo/tema prácticos, IA en línea universal, idiomas/traductor y actualizaciones en app.
- **Fase 4:** runtime IA local descargable, página pública y pulido final.

## 9. Integración
Fuente única de verdad en `docs/ATLAS_CORE_SPEC.md` y sincronizada con `Price627-SAS/atlas-core-android`.

## 10. Cierres obligatorios v2.2
Migración, firma/versiones, aceptación fase 1, permisos con motivo, accesibilidad/pantallas, presupuesto de rendimiento, seguridad adicional, experimentales honestos, IA/módulos verificados, valor agregado y licencia/OSS/SBOM.
