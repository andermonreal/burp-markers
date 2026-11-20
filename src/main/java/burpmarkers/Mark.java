package burpmarkers;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Una marca: un fragmento de una petición o respuesta señalado por el usuario.
 *
 * <p>El texto, el prefijo y el sufijo se guardan "byte a byte" (ISO-8859-1), de modo que
 * cada carácter corresponde exactamente a un byte del mensaje original.</p>
 */
public final class Mark
{
    public enum Part { REQUEST, RESPONSE }

    /** Caracteres de contexto que se guardan antes y después del texto marcado. */
    public static final int CONTEXT_LENGTH = 32;

    public final String id;
    public final String host;
    public final String method;
    public final String path;
    public final Part part;
    public final String text;
    public final String prefix;
    public final String suffix;
    public final long created;
    public MarkColor color;
    public String note;

    public Mark(String id, String host, String method, String path, Part part,
                String text, String prefix, String suffix, MarkColor color, String note, long created)
    {
        this.id = id;
        this.host = host;
        this.method = method;
        this.path = path;
        this.part = part;
        this.text = text;
        this.prefix = prefix;
        this.suffix = suffix;
        this.color = color;
        this.note = note == null ? "" : note;
        this.created = created;
    }

    /** Crea una marca a partir de una selección en un mensaje (cadena byte a byte). */
    public static Mark fromSelection(Scope scope, Part part, String message, int start, int end,
                                     MarkColor color, String note)
    {
        String text = message.substring(start, end);
        String prefix = message.substring(Math.max(0, start - CONTEXT_LENGTH), start);
        String suffix = message.substring(end, Math.min(message.length(), end + CONTEXT_LENGTH));
        return new Mark(UUID.randomUUID().toString(), scope.host(), scope.method(), scope.path(), part,
                text, prefix, suffix, color, note, System.currentTimeMillis());
    }

    public boolean matches(Scope scope, Part part)
    {
        return this.part == part
                && host.equals(scope.host())
                && method.equals(scope.method())
                && path.equals(scope.path());
    }

    Map<String, Object> toMap()
    {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("host", host);
        m.put("method", method);
        m.put("path", path);
        m.put("part", part.name());
        m.put("text", text);
        m.put("prefix", prefix);
        m.put("suffix", suffix);
        m.put("color", color.name());
        m.put("note", note);
        m.put("created", created);
        return m;
    }

    static Mark fromMap(Map<String, Object> m)
    {
        Object created = m.get("created");
        return new Mark(
                str(m, "id"), str(m, "host"), str(m, "method"), str(m, "path"),
                Part.valueOf(str(m, "part")),
                str(m, "text"), str(m, "prefix"), str(m, "suffix"),
                MarkColor.fromName(str(m, "color")), str(m, "note"),
                created instanceof Number n ? n.longValue() : 0L);
    }

    private static String str(Map<String, Object> m, String key)
    {
        Object v = m.get(key);
        return v == null ? "" : v.toString();
    }
}
