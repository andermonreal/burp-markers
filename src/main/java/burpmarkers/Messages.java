package burpmarkers;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Conversión entre los bytes de un mensaje HTTP y el texto que se muestra.
 *
 * <p>Las marcas trabajan con una cadena "byte a byte" (ISO-8859-1), donde cada carácter es
 * un byte y las posiciones coinciden con las que da Burp. Para mostrar el mensaje se decodifica
 * como UTF-8 si es válido (si no, como ISO-8859-1) y las posiciones se traducen.</p>
 */
final class Messages
{
    private Messages()
    {
    }

    static String bytesToRaw(byte[] bytes)
    {
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    /** Texto legible de una cadena "byte a byte" (por ejemplo, el texto de una marca). */
    static String rawToDisplay(String raw)
    {
        byte[] bytes = raw.getBytes(StandardCharsets.ISO_8859_1);
        return new String(bytes, displayCharset(bytes));
    }

    /** Charset con el que se muestra el mensaje: UTF-8 si los bytes son UTF-8 válido. */
    static Charset displayCharset(byte[] bytes)
    {
        try
        {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes));
            return StandardCharsets.UTF_8;
        }
        catch (CharacterCodingException e)
        {
            return StandardCharsets.ISO_8859_1;
        }
    }

    /** Posición en bytes → posición en caracteres del texto mostrado. */
    static int byteToChar(byte[] bytes, int byteOffset, Charset cs)
    {
        if (cs == StandardCharsets.ISO_8859_1)
        {
            return byteOffset;
        }
        return new String(bytes, 0, Math.min(byteOffset, bytes.length), cs).length();
    }

    /** Posición en caracteres del texto mostrado → posición en bytes. */
    static int charToByte(String display, int charOffset, Charset cs)
    {
        if (cs == StandardCharsets.ISO_8859_1)
        {
            return charOffset;
        }
        return display.substring(0, Math.min(charOffset, display.length())).getBytes(cs).length;
    }
}
