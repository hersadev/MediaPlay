# Ruta del anillo

App de Android con widget para la pantalla de inicio. Apuntas los kilómetros que caminas y avanzas por un viaje de unos 2.860 km desde la Comarca hasta el Monte del Destino, con premios por el camino.

Funciona sin conexión y sin cuentas: todos los datos se guardan en el teléfono.

## Qué hace

- **Kilómetros**: los mismos botones que el widget, +0,5, +1 y +5, y uno para deshacer. Puedes deshacer varias entradas seguidas. Si mantienes pulsado un botón de km, puedes escribir otra cantidad o apuntarla en un día pasado (hasta un año atrás).
- **21 zonas**, cada una con su paisaje dibujado y un caminante encapuchado que avanza por él. Las distancias son aproximadas.
- **Llegada estimada** a la siguiente zona, según tu ritmo de los últimos 14 días. Empieza a calcularse a partir del tercer día de camino.
- **Zona nueva**: al entrar en una zona se abre una pantalla con su paisaje y su descripción, aunque hayas llegado sumando desde el widget. Durante ese día también se ve un aviso.
- **Día y noche**: el paisaje sigue la posición real del sol en tu ciudad, con amanecer, atardecer, estrellas y luna.
- **17 premios** que puedes editar, mover, añadir o borrar, y canjear con un botón. Pueden salir en el orden de la lista o en orden sorpresa. Los marcados como 📍 fijos (de serie, el de Rivendel y el gran premio final) no se barajan.
- **Tema** claro, oscuro o como el sistema.
- **Copia de seguridad**: guarda y restaura todo en un archivo `.json`. También puede hacerse sola: eliges una carpeta y la app guarda allí una copia al día y conserva las de los últimos 7 días.

### Widget

- En tamaño 4×2 muestra el paisaje, la zona, los km, la barra de progreso y los botones +0,5, +1 y +5, más uno para deshacer lo último que sumaste.
- Si hoy has caminado, una etiqueta indica los km de hoy. Si no, no aparece. A medianoche se borra sola.
- En 4×3 o más grande añade la zona X de 21 con los km que faltan para la siguiente, el premio que puedes canjear (si hay alguno) y un aviso si llevas 14 días sin caminar.
- Al tocar el paisaje se abre la app.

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
