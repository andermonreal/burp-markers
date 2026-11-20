package burpmarkers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Serializador JSON mínimo para una lista de objetos planos (valores de texto, números,
 * booleanos o null). Evita añadir dependencias al JAR de la extensión.
 */
final class Json
{
    private Json()
    {
    }

    static String write(List<Map<String, Object>> list)
    {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++)
        {
            if (i > 0)
            {
                sb.append(',');
            }
            sb.append('{');
            int j = 0;
            for (Map.Entry<String, Object> e : list.get(i).entrySet())
            {
                if (j++ > 0)
                {
                    sb.append(',');
                }
                writeString(sb, e.getKey());
                sb.append(':');
                Object v = e.getValue();
                if (v == null)
                {
                    sb.append("null");
                }
                else if (v instanceof Number || v instanceof Boolean)
                {
                    sb.append(v);
                }
                else
                {
                    writeString(sb, v.toString());
                }
            }
            sb.append('}');
        }
        return sb.append(']').toString();
    }

    private static void writeString(StringBuilder sb, String s)
    {
        sb.append('"');
        for (int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            switch (c)
            {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default ->
                {
                    if (c < 0x20 || c > 0x7E)
                    {
                        sb.append(String.format("\\u%04x", (int) c));
                    }
                    else
                    {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    static List<Map<String, Object>> parse(String json)
    {
        return new Parser(json).parseList();
    }

    private static final class Parser
    {
        private final String s;
        private int i;

        Parser(String s)
        {
            this.s = s;
        }

        List<Map<String, Object>> parseList()
        {
            List<Map<String, Object>> out = new ArrayList<>();
            ws();
            expect('[');
            ws();
            if (peek() == ']')
            {
                i++;
                return out;
            }
            while (true)
            {
                ws();
                out.add(parseObject());
                ws();
                char c = next();
                if (c == ']')
                {
                    return out;
                }
                if (c != ',')
                {
                    throw error("se esperaba ',' o ']'");
                }
            }
        }

        Map<String, Object> parseObject()
        {
            Map<String, Object> m = new LinkedHashMap<>();
            expect('{');
            ws();
            if (peek() == '}')
            {
                i++;
                return m;
            }
            while (true)
            {
                ws();
                String key = parseString();
                ws();
                expect(':');
                ws();
                m.put(key, parseValue());
                ws();
                char c = next();
                if (c == '}')
                {
                    return m;
                }
                if (c != ',')
                {
                    throw error("se esperaba ',' o '}'");
                }
            }
        }

        Object parseValue()
        {
            char c = peek();
            if (c == '"')
            {
                return parseString();
            }
            if (s.startsWith("null", i))
            {
                i += 4;
                return null;
            }
            if (s.startsWith("true", i))
            {
                i += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", i))
            {
                i += 5;
                return Boolean.FALSE;
            }
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0)
            {
                i++;
            }
            if (start == i)
            {
                throw error("valor no válido");
            }
            String num = s.substring(start, i);
            return num.matches("-?\\d+") ? (Object) Long.parseLong(num) : (Object) Double.parseDouble(num);
        }

        String parseString()
        {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (true)
            {
                char c = next();
                if (c == '"')
                {
                    return sb.toString();
                }
                if (c != '\\')
                {
                    sb.append(c);
                    continue;
                }
                char e = next();
                switch (e)
                {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' ->
                    {
                        if (i + 4 > s.length())
                        {
                            throw error("escape \\u incompleto");
                        }
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4;
                    }
                    default -> throw error("escape no válido");
                }
            }
        }

        private void ws()
        {
            while (i < s.length() && Character.isWhitespace(s.charAt(i)))
            {
                i++;
            }
        }

        private char peek()
        {
            if (i >= s.length())
            {
                throw error("fin inesperado");
            }
            return s.charAt(i);
        }

        private char next()
        {
            char c = peek();
            i++;
            return c;
        }

        private void expect(char c)
        {
            if (next() != c)
            {
                throw error("se esperaba '" + c + "'");
            }
        }

        private IllegalArgumentException error(String msg)
        {
            return new IllegalArgumentException("JSON no válido en la posición " + i + ": " + msg);
        }
    }
}
