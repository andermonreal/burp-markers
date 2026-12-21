package burpmarkers;

/**
 * Texto mostrado en la pestaña Marks, opcionalmente con el cuerpo JSON formateado (como Pretty).
 *
 * <p>Formatear añade y quita espacios, así que se guarda la correspondencia entre posiciones
 * del texto original y del formateado. Las marcas se siguen localizando sobre el mensaje original;
 * esta clase solo traduce posiciones para pintarlas y para leer la selección.</p>
 */
final class PrettyText
{
    private static final String INDENT = "  ";

    final String text;
    /** Posición en el original → posición en el texto mostrado (longitud original + 1). */
    private final int[] toView;
    /** Posición mostrada → posición original, o -1 si es un espacio insertado (longitud mostrada + 1). */
    private final int[] toSource;

    private PrettyText(String text, int[] toView, int[] toSource)
    {
        this.text = text;
        this.toView = toView;
        this.toSource = toSource;
    }

    /** Sin formatear: las posiciones coinciden. */
    static PrettyText plain(String source)
    {
        int[] id = new int[source.length() + 1];
        for (int i = 0; i < id.length; i++)
        {
            id[i] = i;
        }
        return new PrettyText(source, id, id.clone());
    }

    /** Formatea el cuerpo si es JSON; si no, o si no se puede, devuelve el texto tal cual. */
    static PrettyText of(String source, boolean format)
    {
        if (!format)
        {
            return plain(source);
        }
        int bodyStart = bodyStart(source);
        if (bodyStart < 0)
        {
            return plain(source);
        }
        int first = bodyStart;
        while (first < source.length() && Character.isWhitespace(source.charAt(first)))
        {
            first++;
        }
        if (first >= source.length() || (source.charAt(first) != '{' && source.charAt(first) != '['))
        {
            return plain(source);
        }
        PrettyText pretty = formatJson(source, bodyStart);
        return pretty != null ? pretty : plain(source);
    }

    private static int bodyStart(String s)
    {
        int crlf = s.indexOf("\r\n\r\n");
        int lf = s.indexOf("\n\n");
        if (crlf >= 0 && (lf < 0 || crlf <= lf))
        {
            return crlf + 4;
        }
        return lf >= 0 ? lf + 2 : -1;
    }

    /** Formateo léxico: solo toca espacios fuera de cadenas, así nunca cambia el contenido. */
    private static PrettyText formatJson(String s, int bodyStart)
    {
        StringBuilder out = new StringBuilder(s.length() + s.length() / 4);
        int[] toView = new int[s.length() + 1];
        IntList toSource = new IntList(s.length() * 2);

        for (int i = 0; i < bodyStart; i++)
        {
            toView[i] = out.length();
            out.append(s.charAt(i));
            toSource.add(i);
        }

        int depth = 0;
        boolean inString = false;
        boolean escape = false;
        for (int i = bodyStart; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if (inString)
            {
                toView[i] = out.length();
                out.append(c);
                toSource.add(i);
                if (escape)
                {
                    escape = false;
                }
                else if (c == '\\')
                {
                    escape = true;
                }
                else if (c == '"')
                {
                    inString = false;
                }
                continue;
            }
            if (Character.isWhitespace(c))
            {
                // Se descarta: apunta a donde irá el siguiente carácter.
                toView[i] = out.length();
                continue;
            }
            switch (c)
            {
                case '"' ->
                {
                    inString = true;
                    copy(out, toView, toSource, s, i);
                }
                case '{', '[' ->
                {
                    copy(out, toView, toSource, s, i);
                    int next = nextNonSpace(s, i + 1);
                    char closing = c == '{' ? '}' : ']';
                    if (next < s.length() && s.charAt(next) == closing)
                    {
                        // Vacío: {} o [] en la misma línea.
                        for (int k = i + 1; k < next; k++)
                        {
                            toView[k] = out.length();
                        }
                        copy(out, toView, toSource, s, next);
                        i = next;
                    }
                    else
                    {
                        depth++;
                        newline(out, toSource, depth);
                    }
                }
                case '}', ']' ->
                {
                    depth--;
                    if (depth < 0)
                    {
                        return null;
                    }
                    newline(out, toSource, depth);
                    copy(out, toView, toSource, s, i);
                }
                case ',' ->
                {
                    copy(out, toView, toSource, s, i);
                    newline(out, toSource, depth);
                }
                case ':' ->
                {
                    copy(out, toView, toSource, s, i);
                    out.append(' ');
                    toSource.add(-1);
                }
                default -> copy(out, toView, toSource, s, i);
            }
        }
        if (inString || depth != 0)
        {
            return null;
        }
        toView[s.length()] = out.length();
        toSource.add(s.length());
        return new PrettyText(out.toString(), toView, toSource.toArray());
    }

    private static void copy(StringBuilder out, int[] toView, IntList toSource, String s, int i)
    {
        toView[i] = out.length();
        out.append(s.charAt(i));
        toSource.add(i);
    }

    private static void newline(StringBuilder out, IntList toSource, int depth)
    {
        out.append('\n');
        toSource.add(-1);
        for (int d = 0; d < depth; d++)
        {
            out.append(INDENT);
            toSource.add(-1);
            toSource.add(-1);
        }
    }

    private static int nextNonSpace(String s, int from)
    {
        int i = from;
        while (i < s.length() && Character.isWhitespace(s.charAt(i)))
        {
            i++;
        }
        return i;
    }

    // ---------------------------------------------------------------- Traducción de posiciones

    int toView(int sourcePos)
    {
        return toView[Math.max(0, Math.min(sourcePos, toView.length - 1))];
    }

    /** Inicio de una selección: primer carácter original dentro de ella. */
    int startToSource(int viewPos)
    {
        int p = Math.max(0, Math.min(viewPos, toSource.length - 1));
        while (p < toSource.length - 1 && toSource[p] < 0)
        {
            p++;
        }
        return toSource[p];
    }

    /** Fin (exclusivo) de una selección: justo detrás del último carácter original dentro de ella. */
    int endToSource(int viewPos)
    {
        int p = Math.max(0, Math.min(viewPos, toSource.length - 1)) - 1;
        while (p >= 0 && toSource[p] < 0)
        {
            p--;
        }
        return p < 0 ? 0 : toSource[p] + 1;
    }

    private static final class IntList
    {
        private int[] data;
        private int size;

        IntList(int capacity)
        {
            data = new int[Math.max(16, capacity)];
        }

        void add(int v)
        {
            if (size == data.length)
            {
                data = java.util.Arrays.copyOf(data, size * 2);
            }
            data[size++] = v;
        }

        int[] toArray()
        {
            return java.util.Arrays.copyOf(data, size);
        }
    }
}
