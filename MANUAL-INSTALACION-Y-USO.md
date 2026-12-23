# Manual de instalación y uso — Atlas Core

Atlas Core es una suite de optimización para Android **sin root**. Este manual te guía paso a paso, en lenguaje simple: cómo instalarla, cómo conectar Shizuku, qué hacer la primera vez, cómo usar los perfiles y el control granular, y cómo mantener tu teléfono seguro.

> **Regla de oro:** Atlas Core nunca aplica cambios sin que tú los confirmes. Todo ajuste es **reversible** y, antes de aplicar, la app guarda un *snapshot* (una foto de tu configuración actual) para poder volver atrás.

---

## Índice

1. [Antes de empezar](#1-antes-de-empezar)
2. [Instalación paso a paso](#2-instalación-paso-a-paso)
3. [Verificar la descarga con SHA-256](#3-verificar-la-descarga-con-sha-256-recomendado)
4. [Conectar Shizuku](#4-conectar-shizuku)
5. [Primer uso](#5-primer-uso)
6. [Perfiles: elige tu modo](#6-perfiles-elige-tu-modo)
7. [Control granular: ajuste por ajuste](#7-control-granular-ajuste-por-ajuste)
8. [Seguridad y privacidad](#8-seguridad-y-privacidad)
9. [Si algo sale mal: revertir](#9-si-algo-sale-mal-revertir)
10. [Preguntas frecuentes (FAQ)](#10-preguntas-frecuentes-faq)

---

## 1. Antes de empezar

Necesitas:

- Un teléfono o tablet con **Android 8.0 o superior**.
- Conexión a internet solo para descargar el APK.
- *(Opcional, pero recomendado)* La app **Shizuku**, para desbloquear los ajustes avanzados. Sin Shizuku, Atlas Core funciona en modo básico.
- **No necesitas root.** Nunca te pediremos desbloquear el bootloader ni modificar el sistema.

Atlas Core es una app *sideload* (se instala desde un archivo APK, no desde Google Play), firmada con clave de release. Por eso Android te pedirá un permiso especial la primera vez: es normal y lo explicamos abajo.

---

## 2. Instalación paso a paso

1. Entra a la página de la última versión:
   **[Releases de Atlas Core](https://github.com/Price627-SAS/atlas-core-android/releases/latest)**
2. En la sección **Assets**, descarga el archivo **`atlas-core-vX.Y.Z.apk`** (por ejemplo, `atlas-core-v4.0.4.apk`).
   - Descarga también `atlas-core-vX.Y.Z.apk.sha256` si quieres verificar el archivo (ver [sección 3](#3-verificar-la-descarga-con-sha-256-recomendado)).
3. Abre el archivo descargado desde la notificación de descarga o desde tu carpeta **Descargas**.
4. Si Android dice que tu navegador (o tu gestor de archivos) **no puede instalar apps desconocidas**, toca **Ajustes** y activa **«Permitir desde esta fuente»** para esa app. Luego vuelve atrás y abre el APK otra vez.
   - Este permiso solo autoriza a *esa* app a instalar; puedes desactivarlo después de instalar Atlas Core.
5. Toca **Instalar**. Si Play Protect muestra un aviso por ser una app fuera de Play Store, elige **«Instalar de todas formas»** solo si descargaste el APK desde el enlace oficial de arriba.
6. Al terminar, toca **Abrir**. Verás la pantalla de bienvenida de Atlas Core.

### Actualizar a una versión nueva

Descarga el APK nuevo desde Releases e instálalo encima del anterior: Android lo reconocerá como actualización (misma firma) y **conservará tus datos y perfiles**. No desinstales la versión anterior.

---

## 3. Verificar la descarga con SHA-256 (recomendado)

El SHA-256 es una «huella digital» del archivo: si coincide, el APK que descargaste es exactamente el publicado, sin modificaciones.

1. En la release, junto al APK verás el archivo `atlas-core-vX.Y.Z.apk.sha256` y, en la lista de Assets, el resumen `sha256:…` del propio APK.
2. Calcula el SHA-256 de tu APK descargado con cualquier app verificadora de hashes (o en tu computadora) y compáralo con ese valor.
3. Si **no coincide**, borra el archivo y descárgalo de nuevo desde el enlace oficial. No instales un APK cuyo hash no coincida.

---

## 4. Conectar Shizuku

**¿Qué es Shizuku?** Es una app puente que permite a otras apps usar permisos avanzados de Android **sin root**, de forma temporal y controlada por ti. Atlas Core lo usa para aplicar ajustes que Android no deja tocar a una app normal (por ejemplo, ciertos ajustes de rendimiento, red o pantalla). Sin Shizuku, Atlas Core sigue funcionando en modo básico, con menos ajustes disponibles.

### Pasos

1. Instala **Shizuku** desde su sitio oficial: [shizuku.rikka.app](https://shizuku.rikka.app/).
2. Abre Shizuku y sigue su asistente para **iniciar el servicio**:
   - **Con depuración inalámbrica (Android 11+):** la forma más fácil, sin computadora. Shizuku te guía para activar *Opciones de desarrollador → Depuración inalámbrica* y emparejar con un código.
   - **Con computadora (ADB):** conecta el teléfono por USB y ejecuta el comando que muestra Shizuku.
   - El servicio se detiene al reiniciar el teléfono; deberás volver a iniciarlo tras cada reinicio si quieres los ajustes avanzados.
3. Abre **Atlas Core**. En la pantalla principal verás el estado de Shizuku.
4. Toca **Conectar / Autorizar Shizuku**. Aparecerá un diálogo de Shizuku pidiendo permiso para Atlas Core: toca **Permitir**.
5. Listo: el indicador debe mostrar Shizuku **conectado**. A partir de ahí, los ajustes avanzados quedan disponibles.

> Tú controlas el permiso: puedes revocarlo en cualquier momento desde la app Shizuku, y Atlas Core dejará de tener acceso avanzado al instante.

---

## 5. Primer uso

Al abrir Atlas Core por primera vez:

1. **Bienvenida y modo:** elige tu nivel. Si es tu primera vez, empieza en **modo principiante**: verás listas simples, en lenguaje llano, solo con lo seguro y útil. Las herramientas avanzadas aparecen cuando cambias a modo avanzado.
2. **Estado del dispositivo:** la pantalla principal muestra el estado general (batería, memoria, red) y si Shizuku está conectado.
3. **Revisa antes de aplicar:** cada ajuste explica qué hace, qué riesgo tiene y cómo deshacerlo. Nada se aplica hasta que tocas **Aplicar** y confirmas.
4. **Snapshot automático:** antes del primer cambio, Atlas Core guarda un snapshot de tu configuración actual. Ese es tu punto de retorno (ver [sección 9](#9-si-algo-sale-mal-revertir)).
5. **Empieza suave:** aplica un perfil o unos pocos ajustes, usa el teléfono un rato y observa. Si te gusta, sigue; si no, revierte.

Consejo: no apliques todo de golpe. Un cambio a la vez te permite saber qué mejoró (o qué empeoró).

---

## 6. Perfiles: elige tu modo

Los **perfiles** son conjuntos de ajustes ya preparados para un objetivo. Aplicas uno con un toque (siempre con tu confirmación) y puedes cambiar o revertir cuando quieras.

| Perfil | Para qué sirve | Cuándo usarlo |
|---|---|---|
| **Batería / Ahorro** | Reduce consumo: limita actividad en segundo plano y baja el gasto innecesario. | Días largos sin cargador, viajes. |
| **Equilibrado** | El punto medio recomendado para el día a día: fluidez sin sacrificar batería. | Uso diario normal. |
| **Rendimiento** | Prioriza velocidad y respuesta del sistema. | Cuando notas lentitud o vas a exigir el teléfono. |
| **Juegos** | Prepara el teléfono para jugar: rendimiento, red y pantalla orientados a la partida, con HUD opcional. | Antes de una sesión de juego. |

Cómo usarlos:

1. Ve a la sección **Perfiles**.
2. Toca el perfil que quieres y lee el resumen de cambios que aplicará.
3. Toca **Aplicar** y confirma. Atlas Core guarda snapshot antes de cambiar nada.
4. Para volver, aplica otro perfil o usa **Revertir** para regresar a tu configuración anterior.

---

## 7. Control granular: ajuste por ajuste

Si quieres precisión, el **control granular** te deja activar o desactivar cada ajuste por separado, en lugar de aplicar un perfil completo. Es la forma recomendada de aprender qué hace cada cosa.

- Cada ajuste muestra: **qué hace**, **nivel de riesgo** y **cómo revertirlo**.
- Los ajustes que necesitan Shizuku lo indican claramente; si Shizuku no está conectado, aparecen desactivados con la explicación.
- Algunos ejemplos de áreas que puedes ajustar:
  - **Rendimiento y memoria:** procesos en segundo plano, animaciones, respuesta táctil.
  - **Batería:** ahorro, actividad en segundo plano, brillo y pantalla.
  - **Red y DNS privado:** Atlas Core te muestra el estado real del DNS privado (desactivado, automático o estricto) y solo lo cambia si tú lo configuras.
  - **Pantalla y HUD:** indicador flotante (HUD) con tamaño seguro según tu pantalla, útil en juegos.
  - **Privacidad:** permisos y ajustes que reducen exposición innecesaria.
- En **modo principiante** solo ves listas simples y seguras; en **modo avanzado** aparece el catálogo completo. Cambia de modo en los ajustes de la app cuando te sientas cómodo.

**Método recomendado:** activa un ajuste → úsalo unas horas → si mejora, déjalo; si no, desactívalo. Así construyes tu configuración ideal sin riesgos.

---

## 8. Seguridad y privacidad

- **Sin root y sin trucos:** Atlas Core no modifica particiones del sistema ni desbloquea nada. Todo lo que hace pasa por los mecanismos normales de Android y, para lo avanzado, por Shizuku con tu permiso.
- **Tú confirmas todo:** ningún cambio se aplica sin tu confirmación explícita, y cada ajuste explica su riesgo antes.
- **Reversible:** snapshots antes de aplicar y opción de revertir en cualquier momento.
- **Descarga solo oficial:** instala únicamente el APK de [Releases](https://github.com/Price627-SAS/atlas-core-android/releases) de este repositorio y, si puedes, verifica su SHA-256. Nunca instales «Atlas Core» de sitios de terceros.
- **Permiso de instalación:** tras instalar, puedes desactivar «Permitir desde esta fuente» en tu navegador para que ninguna otra descarga se instale por accidente.
- **Shizuku bajo tu control:** el servicio se detiene al reiniciar y el permiso se revoca desde la app Shizuku cuando quieras.
- **Datos locales:** la configuración y los snapshots se guardan en tu dispositivo. Revisa también [PRIVACY.md](PRIVACY.md) para el detalle de privacidad.
- **Actualizaciones:** dentro de la app, el actualizador comprueba si hay una versión nueva en GitHub Releases y te avisa; tú decides si descargar e instalar.

---

## 9. Si algo sale mal: revertir

¿Un ajuste no te gustó o algo se comporta raro? No pasa nada:

1. Abre Atlas Core y ve a **Snapshots / Historial**.
2. Elige el snapshot anterior al cambio (tienen fecha y hora).
3. Toca **Restaurar** y confirma. Tu configuración vuelve a como estaba.
4. Si el problema era un perfil, también puedes aplicar el perfil **Equilibrado** o revertir el perfil activo.

Si la app no abre o el teléfono se comporta muy mal tras un cambio (muy poco probable, porque no se toca el sistema): reinicia el teléfono — eso también detiene Shizuku — y luego restaura el snapshot.

---

## 10. Preguntas frecuentes (FAQ)

**¿Necesito root?**
No. Atlas Core está diseñado para funcionar sin root. Shizuku es opcional y solo amplía los ajustes disponibles.

**¿Es seguro instalar un APK fuera de Google Play?**
Instalar por sideload es un mecanismo normal de Android. La seguridad depende de la fuente: descarga solo desde las Releases oficiales de este repositorio y verifica el SHA-256.

**¿Por qué Android me pide «Permitir desde esta fuente»?**
Porque el APK no viene de Play Store. Es un permiso por app (tu navegador o gestor de archivos) y puedes desactivarlo después de instalar.

**¿Qué pasa si no instalo Shizuku?**
Atlas Core funciona en modo básico. Los ajustes que requieren permisos avanzados aparecerán desactivados con una explicación, y podrás conectar Shizuku más adelante.

**Reinicié el teléfono y Shizuku aparece desconectado. ¿Es normal?**
Sí. El servicio de Shizuku se detiene en cada reinicio; vuelve a iniciarlo desde la app Shizuku (con depuración inalámbrica toma menos de un minuto). Tus ajustes ya aplicados no se pierden por eso.

**¿Los perfiles gastan o ahorran batería?**
Depende del perfil: **Batería** ahorra, **Rendimiento** y **Juegos** priorizan velocidad y pueden gastar más mientras están activos. **Equilibrado** es el recomendado para diario.

**¿Puedo deshacer un perfil o un ajuste?**
Sí, todo es reversible: desactiva el ajuste, cambia de perfil o restaura un snapshot anterior.

**¿Cómo actualizo Atlas Core?**
Descarga el APK nuevo desde Releases e instálalo encima; tus datos se conservan. La app también te avisa cuando hay una versión nueva.

**¿Atlas Core recopila mis datos?**
La configuración y los snapshots viven en tu dispositivo. Consulta [PRIVACY.md](PRIVACY.md) para el detalle completo.

**Algo no funciona. ¿Dónde pido ayuda?**
Abre un *issue* en este repositorio: [Issues](https://github.com/Price627-SAS/atlas-core-android/issues). Incluye tu modelo de teléfono, versión de Android, versión de Atlas Core y qué ajuste o perfil aplicaste.

---

*Manual de Atlas Core — instalación y uso. Para novedades de cada versión, mira [CHANGELOG.md](CHANGELOG.md); para el proyecto en general, el [README](README.md).*
