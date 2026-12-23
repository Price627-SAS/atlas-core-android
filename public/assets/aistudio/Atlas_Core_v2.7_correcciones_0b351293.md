# Atlas Core v2.7 — Correcciones de prueba real

1. Tema automático: Auto/Día/Noche debe seguir sistema y hora, persistir y aplicarse en todas secciones; Carbon oscuro por defecto si usuario lo elige. Temas 4 oscuros + 4 claros parejos.
2. Todo listo no debe imponer 0.5x ni borrar selección personalizada: respeta perfil/escala del usuario, solo aplica seguro idempotente y segunda pasada «ya está óptimo».
3. Funciones aparentemente OK pero sin efecto: verificación real antes/después obligatoria; si no cambia estado, marca fallo honesto, no OK.
4. Juegos: mostrar solo instalados como activables; catálogo no instalado separado y desactivado; GameManager solo paquetes existentes, sin ROLLED_BACK por paquete ausente; Aplicar/Restaurar/ART operativos en instalados.
5. Navegación lenta: Lazy lists, paginación, caché, IO fuera UI, estado granular, Baseline Profile/R8, FPS/jank medido.
6. Rojos previos: SystemUI, Wi-Fi throttle, fstrim reintento al enfriar, firma debug estable CI, escala 0.0x.
Versión 2.7.0, pruebas, sincroniza GitHub, Actions verde, tabla paridad y checklist teléfono.

Perfiles optimizados al máximo: no predomina 0.5x. Escalas por perfil 0.0x/0.1x/0.2x según objetivo, personalizable granular, Todo listo respeta selección y nunca impone 0.5x.

Optimización con herramientas: Android Studio Profiler/Perfetto, Macrobenchmark, Baseline Profile, R8/minify/shrink release, LeakCanary/StrictMode solo debug, pruebas instrumentadas/capturas paridad, IA externa solo código no privado con verificación Lilith, IA local aprendizaje dinámico. Entregar métricas antes/después arranque, navegación, scroll, RAM y tamaño APK.

Aclaración: Profiler/Perfetto/Macrobenchmark/LeakCanary/StrictMode/IA externa son apoyo para construir y auditar, no funciones dentro de la app. Baseline Profile y R8 son configuración de compilación. No agregar telemetría ni dependencias de depuración en release.

Coherencia absoluta de interfaz: mismo sistema visual en web y APK y en todas las secciones: Carbon oscuro verdoso por defecto, tarjetas, acento, tipografía, navegación 5 pestañas, cabecera Buscar/Todo listo, interruptores/chips/sliders consistentes, temas día/noche sin romper identidad, sin secciones azules claras inesperadas ni datos muestra en APK. Capturas comparativas web/APK por sección.
