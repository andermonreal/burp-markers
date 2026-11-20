package burpmarkers;

/**
 * Vuelve a encontrar una marca dentro de un mensaje usando su texto y su contexto.
 *
 * <p>Se buscan todas las apariciones del texto marcado. Cada una se puntúa según cuántos
 * caracteres de contexto coinciden justo antes (prefijo) y justo después (sufijo).
 * Se elige la de mayor puntuación.</p>
 *
 * <p>Para textos cortos (por ejemplo, un {@code 1}) se exige que coincida algo de contexto;
 * si no, la marca aparecería en cualquier petición del mismo endpoint que contenga ese texto.</p>
 */
public final class MarkLocator
{
    /** Longitud a partir de la cual el texto se considera lo bastante distintivo por sí solo. */
    static final int DISTINCTIVE_LENGTH = 6;
    /** Contexto mínimo exigido para textos cortos. */
    static final int MIN_CONTEXT = 4;

    private MarkLocator()
    {
    }

    /** @return posición de inicio en {@code message}, o -1 si no se encuentra. */
    public static int locate(String message, String text, String prefix, String suffix)
    {
        if (message == null || text == null || text.isEmpty())
        {
            return -1;
        }

        int required = text.length() >= DISTINCTIVE_LENGTH
                ? 0
                : Math.min(MIN_CONTEXT, prefix.length() + suffix.length());

        int best = -1;
        int bestScore = -1;
        int from = 0;
        int idx;
        while ((idx = message.indexOf(text, from)) >= 0)
        {
            int score = commonSuffix(prefix, message, idx)
                    + commonPrefix(suffix, message, idx + text.length());
            if (score > bestScore)
            {
                bestScore = score;
                best = idx;
            }
            from = idx + 1;
        }
        return bestScore >= required ? best : -1;
    }

    public static int locate(String message, Mark mark)
    {
        return locate(message, mark.text, mark.prefix, mark.suffix);
    }

    /** Caracteres que coinciden entre el final de {@code prefix} y lo que hay antes de {@code pos}. */
    static int commonSuffix(String prefix, String message, int pos)
    {
        int n = 0;
        while (n < prefix.length() && pos - n - 1 >= 0
                && prefix.charAt(prefix.length() - n - 1) == message.charAt(pos - n - 1))
        {
            n++;
        }
        return n;
    }

    /** Caracteres que coinciden entre el inicio de {@code suffix} y lo que hay desde {@code pos}. */
    static int commonPrefix(String suffix, String message, int pos)
    {
        int n = 0;
        while (n < suffix.length() && pos + n < message.length()
                && suffix.charAt(n) == message.charAt(pos + n))
        {
            n++;
        }
        return n;
    }
}
