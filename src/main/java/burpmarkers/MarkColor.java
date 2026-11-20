package burpmarkers;

import java.awt.Color;

/** Paleta de colores. Cada color se asocia a una severidad para facilitar el informe. */
public enum MarkColor
{
    ROJO(new Color(0xE5, 0x39, 0x35), "Rojo · Crítico"),
    NARANJA(new Color(0xFB, 0x8C, 0x00), "Naranja · Alto"),
    AMARILLO(new Color(0xF9, 0xC8, 0x00), "Amarillo · Medio"),
    VERDE(new Color(0x43, 0xA0, 0x47), "Verde · Bajo"),
    AZUL(new Color(0x1E, 0x88, 0xE5), "Azul · Informativo"),
    MORADO(new Color(0x8E, 0x24, 0xAA), "Morado · Otro");

    public final Color color;
    public final String label;

    MarkColor(Color color, String label)
    {
        this.color = color;
        this.label = label;
    }

    public static MarkColor fromName(String name)
    {
        try
        {
            return valueOf(name);
        }
        catch (RuntimeException e)
        {
            return ROJO;
        }
    }

    @Override
    public String toString()
    {
        return label;
    }
}
