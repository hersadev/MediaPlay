# Ruta del anillo

App de Android con widget para la pantalla de inicio. Apuntas los kilómetros que caminas y avanzas por un viaje de unos 2.860 km desde la Comarca hasta el Monte del Destino, con premios por el camino.

Funciona sin conexión y sin cuentas: todos los datos se guardan en el teléfono.

## Qué hace

La app tiene cinco pestañas abajo:

- **Camino**: el paisaje, la zona, el compañero de hoy y los botones de km. Es lo que se usa cada día.
- **Premios**: la lista de premios. La pestaña dice cuántos hay para canjear.
- **Ruta**: las 21 zonas, los hitos de la zona actual y el diario de entradas.
- **Personajes**: tu nombre, quién eres y los compañeros de viaje.
- **Ajustes**: actualizaciones, pasos, avisos, aspecto, copias de seguridad y reiniciar el viaje. Si hay una versión nueva, la pestaña lo marca.

- **Kilómetros**: los mismos botones que el widget, +0,5, +1 y +5, y uno para deshacer. Puedes deshacer varias entradas seguidas. Si mantienes pulsado un botón de km, puedes escribir otra cantidad o apuntarla en un día pasado (hasta un año atrás).
- **21 zonas**, cada una con su paisaje dibujado y un caminante que avanza por él. Las distancias son aproximadas.
- **53 hitos** dentro de las zonas: nunca pasan más de 50 km sin que ocurra algo. Al pasar por uno se abre una pantalla con su nombre y su historia, y la app dice cuántos km faltan para el siguiente.
- **Tu personaje**: puedes ser el caminante encapuchado, elegir uno de los 16 personajes en una cuadrícula con sus retratos o crear el tuyo con «Crear el mío». Para el tuyo eliges silueta (hobbit, mago, montaraz, elfo, enano, guerrero o dama), color de la ropa, de los detalles y del pelo, pelo corto o largo, qué lleva en la cabeza, barba y objeto, con una vista previa que cambia al momento. Lleva tu nombre si lo has puesto y viaja en la copia de seguridad. Se dibuja en la app y en el widget.
- **Tu nombre** (opcional): los compañeros te llaman por él en una de cada dos frases, y también lo usan los avisos y las felicitaciones.
- **Compañeros de viaje**: cada 5 días más o menos (también 3, 7, 10 o nunca), alguien se une a tu camino durante 24 horas. Se elige al azar entre los que encajan en ese tramo del viaje, y nunca es tu propio personaje (ni otra versión de la misma persona: si eres Gandalf, tampoco te visita Gandalf el Blanco). Camina a tu lado en el paisaje y sus frases salen en la app y en el widget. Cambia de frase cada 4 horas de día. De 23:00 a 9:00 descansa: no habla y esas horas no cuentan, así que no se gasta ninguna frase de noche. Cada personaje tiene 16 frases y en cada visita dice unas 4, barajadas al azar, así que de una visita a otra cambian. Una de cada dos habla de la zona en la que estáis, si tiene algo que decir de ella. Y si durante la visita entras en una zona nueva, vuelves tras 3 días o más o haces un día largo (5 km o más, o vez y media lo que sueles andar), reacciona a eso hasta su siguiente cambio de frase.
- **Pasos de Health Connect** (opcional): si otra app cuenta tus pasos (Google Fit, Samsung Health, Fitbit…), Ruta del anillo los lee y los suma como km, desde el día en que lo activas. Puedes elegir la zancada: corta, normal o larga (1.500, 1.300 o 1.150 pasos por km). Los km de pasos llevan 👣 en el historial y se pueden deshacer. Con permiso para leer en segundo plano, los lee más o menos cada hora, así el widget va al día. La primera vez que sumas km a mano con los pasos activados, la app avisa de que un paseo que ya contó el móvil se sumaría dos veces.
- **Avisos amables** (opcional): si llevas 2 días sin caminar, una notificación con un mensaje del camino a la hora que elijas (18:00 por defecto). Se repite a los 4 y a los 7 días y luego cada semana. Si hay compañero, el aviso te lo da él. También avisa cuando llega un compañero.
- **Bienvenida al volver**: si vuelves a caminar tras 3 días o más, la app te recibe con una bienvenida, sin reproches.
- **Llegada estimada** a la siguiente zona, según tu ritmo de los últimos 14 días. Empieza a calcularse a partir del tercer día de camino.
- **Zona nueva**: al entrar en una zona se abre una pantalla con su paisaje y su descripción, aunque hayas llegado sumando desde el widget. Durante ese día también se ve un aviso.
- **Día y noche**: el paisaje sigue la posición real del sol en tu ciudad, con amanecer, atardecer, estrellas y luna.
- **17 premios** que puedes editar, mover, añadir o borrar, y canjear con un botón. Pueden salir en el orden de la lista o en orden sorpresa. Los marcados como 📍 fijos (de serie, el de Rivendel y el gran premio final) no se barajan.
- **Tema** claro, oscuro o como el sistema.
- **Copia de seguridad**: guarda y restaura todo en un archivo `.json`. También puede hacerse sola: eliges una carpeta y la app guarda allí una copia al día y conserva las de los últimos 7 días.

### Widget

- En tamaño 4×2 muestra el paisaje, la zona, los km, la barra de progreso y los botones +0,5, +1 y +5, más uno para deshacer lo último que sumaste hoy. Los km de otros días solo se deshacen desde la app.
- Si hoy has caminado, una etiqueta junto al nombre de la zona indica los km de hoy. Si no, no aparece. A medianoche se borra sola.
- «Zona nueva» y «Premio» salen en una etiqueta en el panel de abajo, para no tapar el paisaje. En el 4×2 más bajo, si ahí no cabe, sale arriba.
- En 4×3 o más grande añade la zona X de 21 con los km que faltan para la siguiente, el premio que puedes canjear (si hay alguno) y, si llevas 2 días sin caminar, un aviso amable: «Tu caminante te espera en…».
- Dibuja a tu personaje y al compañero del día, si hay alguno, y muestra su frase.
- El paisaje se dibuja justo encima de los textos de abajo, así que nunca queda tapado. Con frase del compañero, debajo solo queda la línea de los km que faltan.
- Al tocar el paisaje se abre la app.
- Con TalkBack, el paisaje dice la zona, los km, los de hoy y el compañero, y cada botón dice qué hace.
- **Widget mini** (2×1 o 4×1, «Ruta del anillo (mini)» en la lista de widgets): solo la zona, los km y la barra del viaje. En 2×1 enseña los km sin el total.

### Pasos y permisos

- Health Connect viene con Android 14 y posteriores. En Android 8 a 13 hay que instalarlo desde Google Play, y la app ofrece abrir la tienda.
- La app solo pide **leer pasos**. Si el teléfono lo permite (Android 15 o un Health Connect reciente), pide también leerlos en segundo plano: así suma los pasos a medianoche y antes del aviso de la tarde, aunque no abras la app. Si no, los suma al abrirla.
- Los pasos se leen solo en el teléfono y no se envían a ningún sitio. La copia de seguridad guarda qué pasos se han sumado ya, para no sumarlos dos veces al restaurarla.

## Compilar

Necesitas JDK 17 y el SDK de Android (plataforma 35). Con Android Studio basta con abrir la carpeta.

Desde la terminal:

```bash
./gradlew assembleRelease
```

El APK queda en `app/build/outputs/apk/release/`.

### Firma

Para instalar versiones nuevas sin perder los datos, el APK tiene que firmarse siempre con la misma clave. La configuración se lee de `keystore.properties`, en la raíz del proyecto:

```properties
storeFile=ruta.jks
storePassword=…
keyAlias=ruta
keyPassword=…
```

Ni `keystore.properties` ni el `.jks` se suben al repositorio. Guárdalos en un lugar seguro: si los pierdes, para instalar una versión nueva tendrás que desinstalar la anterior. Antes de hacerlo, haz una copia de seguridad desde la app.

## Instalar en el móvil

1. Pasa el APK al teléfono (por cable, Google Drive, correo…).
2. Ábrelo y permite instalar apps de esa fuente cuando Android lo pida.
3. Para añadir el widget, mantén pulsada la pantalla de inicio, entra en *Widgets* y busca *Ruta del anillo*.

## Actualizaciones

Cada vez que se abre, la app consulta la última release de este repositorio en GitHub. Si hay una versión más nueva, muestra un aviso con el botón *Actualizar ahora*: descarga el APK y abre el instalador de Android, que pide confirmación. También puedes buscar a mano en *Actualizaciones → Buscar actualizaciones*.

- La primera vez, Android pide permiso para que la app instale actualizaciones.
- Los kilómetros y los premios se conservan, porque todas las versiones van firmadas con la misma clave.

Para publicar una versión nueva, con los cambios ya en un commit:

```bash
./publicar.sh "Qué cambia en esta versión"
```

El script sube la versión, pasa los tests, genera el APK firmado, hace commit y push y crea la release con el APK `ruta-del-anillo-<versionCode>.apk`, que es el nombre que busca la app. Necesita la clave de firma y la herramienta [`gh`](https://cli.github.com) con sesión iniciada.

## Nota

Proyecto personal, sin ánimo de lucro, inspirado en el viaje de *El Señor de los Anillos* de J. R. R. Tolkien. No tiene relación con los titulares de sus derechos.
