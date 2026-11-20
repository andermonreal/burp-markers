# burp-markers

Extensión de Burp Suite para **marcar de forma persistente** el payload o el campo vulnerable dentro de las peticiones y respuestas del Repeater.

Sustituye el flujo de "captura de pantalla + Flameshot + recuadro rojo": seleccionas el texto, lo marcas, y la marca se queda guardada en el proyecto de Burp. Cuando vuelves a abrir la petición, el payload sigue señalado.

> **Estado:** en desarrollo. Este README describe el funcionamiento previsto de la primera versión (v0.1). Las instrucciones de instalación y uso se irán ajustando según se implemente.

## Características (v0.1)

- Marcar cualquier texto seleccionado en una petición o respuesta (un campo JSON, un parámetro, un payload).
- Color por marca y nota opcional (por ejemplo, "error SQL en la respuesta").
- Pestaña **Marks** en el editor de peticiones y respuestas, con las marcas resaltadas en un recuadro.
- Las marcas se guardan en el proyecto de Burp y sobreviven al cerrar y reabrir.
- Funciona en Repeater, y también en Proxy, Intruder y Logger donde Burp ofrezca el editor.

## Requisitos

- Burp Suite Community o Professional **2023.1 o superior** (API Montoya).
- Para compilar desde el código fuente: JDK 17 o superior y Gradle (el repo incluirá el wrapper `gradlew`).

## Instalación

### Opción A: usar el JAR compilado

1. Descarga `burp-markers.jar` desde la sección **Releases** del repositorio (cuando exista).
2. Abre Burp Suite.
3. Ve a **Extensions → Installed → Add**.
4. En *Extension type* elige **Java**.
5. En *Extension file (.jar)* selecciona `burp-markers.jar` y pulsa **Next**.
6. Si todo ha ido bien, aparecerá en la lista como cargada, sin errores en la pestaña *Errors*.

### Opción B: compilar desde el código fuente

```bash
git clone https://github.com/andermonreal/burp-markers.git
cd burp-markers
./gradlew jar
```

El JAR queda en `build/libs/burp-markers.jar`. Después, sigue los pasos 2 a 6 de la opción A.

## Guía de uso

### 1. Marcar un texto

1. Abre una petición en el Repeater (o en cualquier otra herramienta con editor de mensajes).
2. Selecciona el texto que quieres señalar, por ejemplo el valor de un campo JSON:
   `"id": "1' OR 1=1--"`.
3. Clic derecho → **burp-markers → Marcar selección**.
4. Elige un color y, si quieres, escribe una nota.

La marca queda guardada en el proyecto.

### 2. Ver las marcas

1. En el editor de la petición, abre la pestaña **Marks**, junto a *Pretty*, *Raw* y *Hex*.
2. El texto marcado aparece resaltado con un recuadro del color elegido.
3. Pasa el ratón por encima para ver la nota.

> **Importante:** Burp no permite pintar sobre su editor nativo. El resaltado se ve en la pestaña **Marks**, no en *Pretty* o *Raw*. Si Burp recuerda *Marks* como la última pestaña seleccionada, las siguientes peticiones se abrirán ahí.

### 3. Quitar o cambiar una marca

- Clic derecho sobre el texto marcado → **burp-markers → Quitar marca** o **Editar marca**.

### 4. Marcar en la respuesta

El procedimiento es el mismo en el editor de respuesta. Sirve para señalar la evidencia: el error del servidor, el payload reflejado, etc.

## Cómo funciona por dentro

Cada marca guarda:

| Campo | Descripción |
|-------|-------------|
| Texto marcado | El fragmento exacto seleccionado |
| Contexto | Unos caracteres antes y después, para localizarlo sin ambigüedad |
| Ámbito | Host, método y ruta de la petición |
| Color y nota | Los que elegiste al marcar |

La extensión **no guarda posiciones**, sino contenido y contexto. Así, la marca se vuelve a encontrar aunque cambies otras partes de la petición. Se pierde solo si modificas el propio texto marcado.

Las marcas se almacenan con la persistencia de extensiones de Burp, por lo que **van ligadas al proyecto**. Un proyecto temporal no las conserva al cerrarse.

## Limitaciones conocidas

- El resaltado solo se ve en la pestaña **Marks**.
- El Repeater no expone un identificador estable por pestaña, así que las marcas se asocian a la petición (host, método, ruta y contenido) y no a la pestaña.
- Si el texto marcado aparece varias veces en la misma petición, se usa el contexto para distinguirlo.

## Hoja de ruta

- [ ] Panel con todas las marcas del proyecto y salto a cada petición.
- [ ] Colores predefinidos por tipo de vulnerabilidad (SQLi, XSS, IDOR…).
- [ ] Ruta JSON del campo marcado (`$.user.id`).
- [ ] Exportar la petición marcada como imagen o HTML para el informe.

## Aviso

Esta herramienta es para uso en auditorías autorizadas y entornos de laboratorio.

## Licencia

Pendiente de definir.
