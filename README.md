# burp-markers

Extensión de Burp Suite para **marcar de forma persistente** el payload o el campo vulnerable dentro de las peticiones y respuestas del Repeater.

Sustituye el flujo de "captura de pantalla + Flameshot + recuadro rojo": seleccionas el texto, lo marcas y la marca se queda guardada. Cuando vuelves a abrir la petición, el payload sigue recuadrado.

![Pestaña Marks con dos payloads marcados](docs/marks-tab.png)

## Características (v0.2)

- Marcar cualquier texto seleccionado en una petición o respuesta: un campo JSON, un parámetro, un payload, un error del servidor.
- Color por marca, asociado a una severidad, y nota opcional.
- Atajos de teclado: **Ctrl+Shift+M** para marcar con color y nota, y **Ctrl+Shift+Q** para una marca rápida sin diálogo.
- Pestaña **Marks** en el editor de mensajes, con las marcas recuadradas, el JSON formateado como en *Pretty* y una lista de todas las marcas del endpoint.
- Las marcas se guardan y sobreviven al cerrar y reabrir Burp.
- Funciona en Repeater, Proxy, Intruder, Logger y cualquier herramienta con editor de mensajes.

## Instalación rápida

**No hace falta descargar el código ni compilar nada.** Cada versión publicada incluye el archivo `burp-markers.jar` listo para usar.

1. Ve a la [última Release](https://github.com/andermonreal/burp-markers/releases/latest) y descarga **`burp-markers.jar`** (en el apartado *Assets*).
2. Abre Burp Suite y ve a **Extensions → Installed → Add**.
3. En *Extension type* elige **Java**.
4. En *Extension file (.jar)* selecciona el `burp-markers.jar` descargado y pulsa **Next**.
5. Comprueba que en la pestaña *Output* aparece `burp-markers cargada…` y que la pestaña *Errors* está vacía.

Listo: ya puedes marcar con **Ctrl+Shift+M**.

**Requisito:** Burp Suite Professional o Community **2023.1 o superior**. No necesitas instalar Java aparte: Burp ya trae el suyo.

### Actualizar a una versión nueva

1. Descarga el nuevo `burp-markers.jar` de [Releases](https://github.com/andermonreal/burp-markers/releases/latest).
2. En **Extensions → Installed**, selecciona burp-markers y pulsa **Remove**.
3. Añade el nuevo JAR con **Add**, como en la instalación.

Las marcas no se pierden: están guardadas en el proyecto de Burp (o en sus preferencias, en Community), no en el JAR.

## Compilar desde el código (opcional)

Solo si quieres modificar la extensión o compilarla tú. Necesitas **JDK 17 o superior**. Gradle no hace falta, porque el repositorio incluye el wrapper `gradlew`.

```bash
git clone https://github.com/andermonreal/burp-markers.git
cd burp-markers
./gradlew jar
```

En Windows, usa `gradlew.bat jar`. El JAR queda en `build/libs/burp-markers.jar` y se carga en Burp igual que en la instalación rápida.

Si `gradlew` muestra `JAVA_HOME is not set and no 'java' command could be found`, falta el JDK. En Ubuntu o Debian:

```bash
sudo apt install openjdk-21-jdk-headless
```

Para recargar la extensión tras recompilar, en **Extensions → Installed** desmarca y vuelve a marcar la casilla *Loaded* de burp-markers.

## Guía de uso

### 1. Marcar un texto

1. Abre una petición en el Repeater.
2. Selecciona el texto que quieres señalar, por ejemplo el valor de un campo JSON: `1' OR 1=1-- -`.
3. Pulsa un atajo:

| Atajo | Acción |
|-------|--------|
| **Ctrl+Shift+M** | Marcar selección: pide color y nota |
| **Ctrl+Shift+Q** | Marca rápida: usa el último color elegido y no pide nota (puedes añadirla luego con *Editar*) |

Los atajos funcionan en *Pretty*, *Raw* y dentro de la propia pestaña **Marks**.

Otras formas de marcar:
- Clic derecho → **Extensions → burp-markers → Marcar selección** (o **Marca rápida**).
- En la pestaña **Marks**: selecciona el texto y pulsa el botón **Marcar selección**.

> Si alguno de los atajos choca con otro de Burp o de tu sistema, abre un *issue* en el repositorio para cambiarlo.

### 2. Ver las marcas

1. En el editor de la petición, abre la pestaña **Marks**, junto a *Pretty*, *Raw* y *Hex*.
2. Cada texto marcado aparece con un recuadro y un fondo del color elegido.
3. Si el cuerpo es JSON, se muestra formateado como en *Pretty*. Para ver el mensaje tal cual, desmarca **Formatear JSON**.
4. Pasa el ratón por encima de una marca para ver su severidad y su nota.
5. En la lista inferior aparecen todas las marcas del endpoint. Haz clic en una para desplazarte hasta ella.

Dónde aparece la pestaña **Marks**:

| Herramienta | Cuándo aparece |
|-------------|----------------|
| Repeater | Siempre, para poder marcar desde ella |
| Proxy, Logger, Intruder, etc. | Solo si el endpoint tiene marcas, así se ve de un vistazo qué peticiones tienen hallazgos |

> **Importante:** Burp no permite que una extensión pinte sobre su editor nativo. El resaltado se ve en la pestaña **Marks**, no en *Pretty* o *Raw*. Como Marks formatea el JSON igual que *Pretty*, puedes trabajar directamente en ella. Burp suele recordar la última pestaña seleccionada, así que si la dejas activa, las siguientes peticiones se abrirán ahí.

### 3. Editar o quitar una marca

- En la pestaña **Marks**: selecciona la marca en la lista y pulsa **Editar** o **Quitar**.
- En el editor normal: coloca el cursor sobre el texto marcado (o selecciónalo), clic derecho → **Extensions → burp-markers → Editar marca** o **Quitar marca**.
- Para limpiar un endpoint entero: **Extensions → burp-markers → Quitar todas las marcas de este endpoint**.

### 4. Marcar en la respuesta

El procedimiento es el mismo en el editor de respuesta. Sirve para señalar la evidencia: el error del servidor, el payload reflejado, un token filtrado, etc.

### Colores

| Color | Severidad sugerida |
|-------|--------------------|
| Rojo | Crítico |
| Naranja | Alto |
| Amarillo | Medio |
| Verde | Bajo |
| Azul | Informativo |
| Morado | Otro |

## Cómo funciona por dentro

Cada marca guarda:

| Campo | Descripción |
|-------|-------------|
| Ámbito | Host y puerto, método y ruta sin query string |
| Parte | Petición o respuesta |
| Texto marcado | El fragmento exacto seleccionado |
| Contexto | Hasta 32 caracteres antes y después, para localizarlo sin ambigüedad |
| Color y nota | Los que elegiste al marcar |

La extensión **no guarda posiciones**, sino contenido y contexto. Al abrir un mensaje busca todas las apariciones del texto y elige la que mejor encaja con el contexto guardado. Por eso:

- La marca sigue apareciendo aunque cambies otras partes de la petición (cabeceras, cookies, otros parámetros).
- Se pierde solo si modificas el propio texto marcado. En ese caso aparece en gris en la lista como *no encontrada en este mensaje*.
- Si el texto marcado se repite (por ejemplo, un `1` en varios campos), se recuadra el que tenga el contexto correcto. Para textos muy cortos se exige que coincida parte del contexto, para no marcar coincidencias al azar.

Como la marca va ligada al endpoint y no a la pestaña del Repeater (Burp no expone un identificador estable por pestaña), aparecerá en cualquier petición a ese mismo endpoint que contenga el texto marcado.

### Dónde se guardan

| Edición | Almacenamiento |
|---------|----------------|
| Professional | Dentro del **proyecto de Burp**. Cada proyecto (cada auditoría) tiene sus propias marcas. Un proyecto temporal las pierde al cerrarse. |
| Community | En las **preferencias de Burp** del usuario, porque Community no guarda proyectos en disco. Las marcas se comparten entre sesiones. |

## Estructura del código

| Clase | Función |
|-------|---------|
| `BurpMarkers` | Punto de entrada: registra el menú contextual y la pestaña Marks |
| `MarksContextMenu` | Entradas del clic derecho |
| `MarkHotKeys` | Atajos de teclado en Pretty y Raw |
| `EditorSelection` | Selección del editor de Burp, compartida por el menú y los atajos |
| `PrettyText` | Formateo del JSON en la pestaña Marks, manteniendo las posiciones originales |
| `MarksEditor` | Pestaña Marks: texto con recuadros, lista y botones |
| `MarkStore` | Almacén de marcas y persistencia |
| `MarkLocator` | Vuelve a encontrar una marca a partir de su texto y su contexto |
| `Mark`, `Scope`, `MarkColor` | Modelo de datos |
| `Json`, `Messages` | Serialización y conversión de bytes y posiciones (UTF-8) |

## Hoja de ruta

- [ ] Panel global con todas las marcas del proyecto y salto a cada petición.
- [ ] Ruta JSON del campo marcado (`$.user.id`).
- [ ] Exportar la petición marcada como imagen o HTML para el informe.

## Aviso

Esta herramienta es para uso en auditorías autorizadas y entornos de laboratorio.

## Licencia

Pendiente de definir.
