# Atlas Core — Especificación Maestra Definitiva (v2.6.0)

- **Nombre único:** Atlas Core
- **Paquete:** `com.atlascore.android`
- **Repositorio:** `Price627-SAS/atlas-core-android`
- **Versión:** `2.6.0` (`versionCode = 2600`)
- **Créditos:** Desarrollado por John · Price627-SAS. Co-creado con Lilith — arquitectura, IA y diseño.
- **Frase:** «Tu equipo, en su mejor punto.»
- **Compatibilidad:** `minSdk = 29` (Android 10), `compileSdk = 35` / `targetSdk = 35` (universal puro Kotlin/JVM compatible con `arm64-v8a`, `armeabi-v7a`, `x86_64`). *Nota CI:* AGP 8.7.3 soporta oficialmente hasta API 35; API 36 se sondea en GitHub Actions sin romper el build hasta migrar a AGP 8.9+.

## Cambios críticos v2.6.0
1. **Fix Shizuku `IllegalArgumentException: process hasn't exited`:** Nuevo `ProcessRunner` con 2 hilos daemon concurrentes para drenar `stdout`/`stderr` (buffer acotado 64 KB), 1 hilo waiter bloqueante llamando `process.waitFor()`, timeout con `destroyForcibly()`, y reintento seguro ante `IllegalArgumentException`/`IllegalThreadStateException` en `exitValue()`.
2. **Migración automática a Carbon oscuro:** `schemaVersion = 26` asegura `#0E1113` / `#161B1F` / `#34BFA4` por defecto al actualizar desde versiones anteriores, sincronizando barras del sistema (`enableEdgeToEdge`).
3. **Todo accionable y lenguaje claro:**
   - **Auditoría:** acciones reales por app (Standby Bucket `frequent`/`rare`, `RUN_IN_BACKGROUND ignore/allow`, congelar/habilitar reversible con confirmación).
   - **Módulos:** 10 contratos deduplicados con interruptor activar/desactivar real persistente + revocación + sonda de audio hardware.
   - **DNS por situación (10 perfiles):** latencia TCP real medida (DoT 853), aplicar/restaurar con confirmación, DNS redactado por defecto.
   - **Botones Liberar/Impulsar y mantenimiento:** Liberar RAM (`am kill-all`), `sm fstrim` (guardas térmicas ≤38 °C y batería ≥30% o carga), reiniciar Wi-Fi/datos (`svc`) con confirmación y «Restablecer cortina y navegación» (`pkill -TERM com.android.systemui` + modo navegación + rotación) con aviso de parpadeo.
   - **Gobernadores CPU/GPU/zRAM y Renderer HWUI:** lectura real honesta desde `/sys` / `/proc` / `SystemProperties` (sin prometer cambios de kernel sin root).
   - **Selector de protocolo granular + Modo Principiante/Avanzado + Botón «Explícamelo»** con IA local.
   - **Temas parejos:** 4 oscuros (Carbon, AMOLED, Bosque nocturno, Grafito) + 4 claros (Sinfonía Orgánica, Claro, Lab, Candy) + Material You dinámico.
   - **Compatibilidad universal OEM/GPU/ABI** visible en Sistema.

## Checklist de aceptación en teléfono real (v2.6.0)
- [ ] Escalas 0.1/0.2/0.5/1.0 aplican y verifican sin `IllegalArgumentException: process hasn't exited`
- [ ] Cambio de perfil y restauración al salir persisten tras cerrar/reabrir
- [ ] `sm fstrim` ejecuta bajo guarda térmica o devuelve causa real del sistema
- [ ] Compilación ART (`speed-profile`) ejecuta o devuelve salida real de `cmd package`
- [ ] Toggles de Herramientas (Wi-Fi scan, toques, luz cálida, blur, Hz) cambian estado verificable
- [ ] Módulos (10) activan/desactivan/revocan sin duplicados
- [ ] IA local explica tarjetas («Explícamelo») y delega Todo listo / perfiles
- [ ] Tema Carbon oscuro verdoso se mantiene en todas las secciones y barras del sistema
