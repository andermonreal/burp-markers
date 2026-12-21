package burpmarkers;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Diálogo para elegir color y nota al crear o editar una marca. */
final class MarkDialog
{
    record Result(MarkColor color, String note)
    {
    }

    private static MarkColor lastColor = MarkColor.ROJO;

    private MarkDialog()
    {
    }

    /** Último color elegido en el diálogo: lo usa la marca rápida. */
    static MarkColor lastColor()
    {
        return lastColor;
    }

    /** @return el resultado, o {@code null} si el usuario cancela. */
    static Result show(Component parent, String title, String markedText, MarkColor color, String note)
    {
        JComboBox<MarkColor> colorBox = new JComboBox<>(MarkColor.values());
        colorBox.setSelectedItem(color != null ? color : lastColor);
        colorBox.setRenderer(new DefaultListCellRenderer()
        {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus)
            {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof MarkColor mc)
                {
                    l.setIcon(swatch(mc.color));
                }
                return l;
            }
        });

        JTextField noteField = new JTextField(note == null ? "" : note, 32);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;

        c.gridx = 0;
        c.gridy = 0;
        panel.add(new JLabel("Texto:"), c);
        c.gridx = 1;
        JLabel preview = new JLabel(abbreviate(markedText, 60));
        preview.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
        panel.add(preview, c);

        c.gridx = 0;
        c.gridy = 1;
        panel.add(new JLabel("Color:"), c);
        c.gridx = 1;
        panel.add(colorBox, c);

        c.gridx = 0;
        c.gridy = 2;
        panel.add(new JLabel("Nota:"), c);
        c.gridx = 1;
        panel.add(noteField, c);

        SwingUtilities.invokeLater(noteField::requestFocusInWindow);
        int option = JOptionPane.showConfirmDialog(parent, panel, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (option != JOptionPane.OK_OPTION)
        {
            return null;
        }
        MarkColor chosen = (MarkColor) colorBox.getSelectedItem();
        lastColor = chosen;
        return new Result(chosen, noteField.getText().trim());
    }

    static String abbreviate(String s, int max)
    {
        String one = s.replace("\r", "").replace("\n", "⏎");
        return one.length() <= max ? one : one.substring(0, max - 1) + "…";
    }

    static Icon swatch(Color color)
    {
        return new Icon()
        {
            public void paintIcon(Component c, Graphics g, int x, int y)
            {
                g.setColor(color);
                g.fillRect(x, y, 12, 12);
                g.setColor(color.darker());
                g.drawRect(x, y, 11, 11);
            }

            public int getIconWidth() { return 12; }

            public int getIconHeight() { return 12; }
        };
    }
}
