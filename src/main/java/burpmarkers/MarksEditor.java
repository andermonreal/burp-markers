package burpmarkers;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.core.ByteArray;
import burp.api.montoya.core.ToolType;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import burp.api.montoya.ui.Selection;
import burp.api.montoya.ui.editor.extension.EditorCreationContext;
import burp.api.montoya.ui.editor.extension.ExtensionProvidedHttpRequestEditor;
import burp.api.montoya.ui.editor.extension.ExtensionProvidedHttpResponseEditor;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.JTextComponent;
import javax.swing.text.LayeredHighlighter;
import javax.swing.text.Position;
import javax.swing.text.View;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/**
 * Pestaña "Marks" del editor de mensajes. Muestra la petición o la respuesta con las marcas
 * recuadradas y una lista con todas las marcas del endpoint.
 */
final class MarksEditor implements ExtensionProvidedHttpRequestEditor, ExtensionProvidedHttpResponseEditor
{
    static final String CAPTION = "Marks";

    private final MontoyaApi api;
    private final MarkStore store;
    private final Mark.Part part;
    private final boolean alwaysEnabled;

    private final JPanel root = new JPanel(new BorderLayout());
    private final MarkedTextPane textPane = new MarkedTextPane();
    private final DefaultListModel<Located> listModel = new DefaultListModel<>();
    private final JList<Located> list = new JList<>(listModel);
    private final JLabel status = new JLabel();
    private final JButton markButton = new JButton("Marcar selección");
    private final JButton editButton = new JButton("Editar");
    private final JButton removeButton = new JButton("Quitar");

    /** Se mantiene en un campo porque el almacén solo guarda una referencia débil. */
    private final Runnable storeListener = () -> SwingUtilities.invokeLater(this::render);

    private HttpRequestResponse current;
    private byte[] bytes = new byte[0];
    private String raw = "";
    /** Mensaje decodificado, sin formatear. */
    private String decoded = "";
    /** Texto mostrado (formateado o no) y correspondencia de posiciones. */
    private PrettyText view = PrettyText.plain("");
    /** Formatear JSON en la pestaña Marks. Se comparte entre pestañas durante la sesión. */
    private static boolean formatJson = true;
    private final JCheckBox formatBox = new JCheckBox("Formatear JSON", formatJson);
    private Charset charset = java.nio.charset.StandardCharsets.UTF_8;

    /** Marca junto con su posición actual en el texto mostrado (-1 si no se encuentra). */
    record Located(Mark mark, int start, int end)
    {
        boolean found()
        {
            return start >= 0;
        }
    }

    MarksEditor(MontoyaApi api, MarkStore store, Mark.Part part, EditorCreationContext context)
    {
        this.api = api;
        this.store = store;
        this.part = part;
        // En Repeater la pestaña está siempre, para poder marcar desde ella.
        // En el resto de herramientas solo aparece si el endpoint tiene marcas.
        this.alwaysEnabled = context.toolSource().isFromTool(ToolType.REPEATER);
        buildUi();
        store.addListener(storeListener);
    }

    private void buildUi()
    {
        Font font = api.userInterface().currentEditorFont();
        textPane.setFont(font != null ? font : new Font(Font.MONOSPACED, Font.PLAIN, 13));
        textPane.setEditable(false);
        ToolTipManager.sharedInstance().registerComponent(textPane);
        ((DefaultHighlighter) textPane.getHighlighter()).setDrawsLayeredHighlights(true);

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer()
        {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                          boolean selected, boolean focus)
            {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, value, index, selected, focus);
                if (value instanceof Located loc)
                {
                    String text = MarkDialog.abbreviate(Messages.rawToDisplay(loc.mark().text), 50);
                    String note = loc.mark().note.isEmpty() ? "" : "  —  " + loc.mark().note;
                    String missing = loc.found() ? "" : "   (no encontrada en este mensaje)";
                    c.setText(text + note + missing);
                    c.setIcon(MarkDialog.swatch(loc.mark().color.color));
                    if (!loc.found() && !selected)
                    {
                        c.setForeground(Color.GRAY);
                    }
                }
                return c;
            }
        });
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting())
            {
                Located loc = list.getSelectedValue();
                if (loc != null && loc.found())
                {
                    scrollTo(loc);
                }
                updateButtons();
            }
        });

        markButton.addActionListener(e -> markSelection(false));
        formatBox.addActionListener(e -> {
            formatJson = formatBox.isSelected();
            render();
        });
        // Los mismos atajos que en Pretty y Raw, también dentro de la pestaña Marks.
        bindKey(MarkHotKeys.MARK, "burp-markers.mark", () -> markSelection(false));
        bindKey(MarkHotKeys.QUICK_MARK, "burp-markers.quick", () -> markSelection(true));
        editButton.addActionListener(e -> {
            Located loc = list.getSelectedValue();
            if (loc != null)
            {
                MarksContextMenu.editMark(root, store, loc.mark());
            }
        });
        removeButton.addActionListener(e -> {
            Located loc = list.getSelectedValue();
            if (loc != null)
            {
                store.remove(loc.mark());
            }
        });
        textPane.addCaretListener(e -> updateButtons());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        toolbar.add(markButton);
        toolbar.add(editButton);
        toolbar.add(removeButton);
        toolbar.add(formatBox);
        toolbar.add(status);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
        bottom.add(new JScrollPane(list), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(textPane), bottom);
        split.setResizeWeight(0.8);
        split.setDividerLocation(0.8);

        root.add(toolbar, BorderLayout.NORTH);
        root.add(split, BorderLayout.CENTER);
        api.userInterface().applyThemeToComponent(root);
        updateButtons();
    }

    // ---------------------------------------------------------------- Editor de Burp

    @Override
    public void setRequestResponse(HttpRequestResponse requestResponse)
    {
        current = requestResponse;
        render();
    }

    @Override
    public boolean isEnabledFor(HttpRequestResponse requestResponse)
    {
        if (alwaysEnabled)
        {
            return true;
        }
        return requestResponse != null && !store.marksFor(Scope.of(requestResponse.request()), part).isEmpty();
    }

    @Override
    public HttpRequest getRequest()
    {
        return current == null ? null : current.request();
    }

    @Override
    public HttpResponse getResponse()
    {
        return current == null ? null : current.response();
    }

    @Override
    public String caption()
    {
        return CAPTION;
    }

    @Override
    public Component uiComponent()
    {
        return root;
    }

    @Override
    public Selection selectedData()
    {
        int s = textPane.getSelectionStart();
        int e = textPane.getSelectionEnd();
        if (s == e)
        {
            return null;
        }
        int bs = Messages.charToByte(decoded, view.startToSource(s), charset);
        int be = Messages.charToByte(decoded, view.endToSource(e), charset);
        byte[] sub = java.util.Arrays.copyOfRange(bytes, bs, be);
        return Selection.selection(ByteArray.byteArray(sub), bs, be);
    }

    @Override
    public boolean isModified()
    {
        return false;
    }

    // ---------------------------------------------------------------- Lógica

    private Scope scope()
    {
        return current == null ? null : Scope.of(current.request());
    }

    private void render()
    {
        byte[] newBytes = new byte[0];
        if (current != null)
        {
            if (part == Mark.Part.REQUEST && current.request() != null)
            {
                newBytes = current.request().toByteArray().getBytes();
            }
            else if (part == Mark.Part.RESPONSE && current.response() != null)
            {
                newBytes = current.response().toByteArray().getBytes();
            }
        }
        bytes = newBytes;
        raw = Messages.bytesToRaw(bytes);
        charset = Messages.displayCharset(bytes);
        decoded = new String(bytes, charset);
        formatBox.setSelected(formatJson);
        view = PrettyText.of(decoded, formatJson);
        // Se sustituye \r por un espacio para conservar las posiciones sin mostrar caracteres raros.
        String display = view.text.replace('\r', ' ');

        int caret = textPane.getCaretPosition();
        DefaultStyledDocument doc = new DefaultStyledDocument();
        try
        {
            doc.insertString(0, display, null);
        }
        catch (BadLocationException ignored)
        {
            // No ocurre al insertar en la posición 0.
        }
        textPane.setDocument(doc);

        List<Located> located = new ArrayList<>();
        for (Mark m : store.marksFor(scope(), part))
        {
            int pos = MarkLocator.locate(raw, m);
            if (pos >= 0)
            {
                int ds = Messages.byteToChar(bytes, pos, charset);
                int de = Messages.byteToChar(bytes, pos + m.text.length(), charset);
                int cs = view.toView(ds);
                // Fin = detrás del último carácter marcado (no incluye saltos de línea insertados).
                int ce = de > ds ? view.toView(de - 1) + 1 : cs;
                located.add(new Located(m, cs, ce));
            }
            else
            {
                located.add(new Located(m, -1, -1));
            }
        }

        textPane.getHighlighter().removeAllHighlights();
        for (Located loc : located)
        {
            if (loc.found() && loc.end() > loc.start())
            {
                try
                {
                    textPane.getHighlighter().addHighlight(loc.start(), loc.end(), new BoxPainter(loc.mark().color.color));
                }
                catch (BadLocationException ignored)
                {
                    // Posición fuera del documento: se ignora.
                }
            }
        }
        textPane.located = located;

        listModel.clear();
        located.forEach(listModel::addElement);

        long found = located.stream().filter(Located::found).count();
        if (current == null || bytes.length == 0)
        {
            status.setText(part == Mark.Part.RESPONSE ? "Sin respuesta" : "Sin mensaje");
        }
        else if (located.isEmpty())
        {
            status.setText("Sin marcas · selecciona texto y pulsa «Marcar selección»");
        }
        else
        {
            status.setText(found + " de " + located.size() + " marcas visibles");
        }

        textPane.setCaretPosition(Math.min(caret, doc.getLength()));
        updateButtons();
    }

    private void markSelection(boolean quick)
    {
        int s = textPane.getSelectionStart();
        int e = textPane.getSelectionEnd();
        Scope scope = scope();
        if (s == e || scope == null)
        {
            Toolkit.getDefaultToolkit().beep();
            return;
        }
        int bs = Messages.charToByte(decoded, view.startToSource(s), charset);
        int be = Messages.charToByte(decoded, view.endToSource(e), charset);
        if (be <= bs)
        {
            Toolkit.getDefaultToolkit().beep();
            return;
        }
        if (quick)
        {
            store.add(Mark.fromSelection(scope, part, raw, bs, be, MarkDialog.lastColor(), ""));
            return;
        }
        String shown = new String(bytes, bs, be - bs, charset);
        MarkDialog.Result r = MarkDialog.show(root, "Nueva marca", shown, null, "");
        if (r != null)
        {
            store.add(Mark.fromSelection(scope, part, raw, bs, be, r.color(), r.note()));
        }
    }

    /** Asocia un atajo con formato de Burp ("Ctrl+Shift+M") a una acción dentro de la pestaña. */
    private void bindKey(String burpKeys, String actionName, Runnable action)
    {
        KeyStroke ks = KeyStroke.getKeyStroke(burpKeys.replace("Ctrl", "ctrl").replace("Shift", "shift")
                .replace("Alt", "alt").replace("+", " "));
        if (ks == null)
        {
            return;
        }
        root.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(ks, actionName);
        root.getActionMap().put(actionName, new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent e)
            {
                action.run();
            }
        });
    }

    private void scrollTo(Located loc)
    {
        try
        {
            Rectangle2D r = textPane.modelToView2D(loc.start());
            if (r != null)
            {
                textPane.scrollRectToVisible(r.getBounds());
            }
        }
        catch (BadLocationException ignored)
        {
            // Nada que hacer.
        }
    }

    private void updateButtons()
    {
        markButton.setEnabled(current != null && textPane.getSelectionStart() != textPane.getSelectionEnd());
        boolean selected = list.getSelectedValue() != null;
        editButton.setEnabled(selected);
        removeButton.setEnabled(selected);
    }

    // ---------------------------------------------------------------- Dibujo

    /** Área de texto que muestra la nota de una marca al pasar el ratón. */
    private static final class MarkedTextPane extends JTextPane
    {
        List<Located> located = List.of();

        @Override
        public String getToolTipText(MouseEvent event)
        {
            int pos = viewToModel2D(event.getPoint());
            for (Located loc : located)
            {
                if (loc.found() && pos >= loc.start() && pos < loc.end())
                {
                    String note = loc.mark().note.isEmpty() ? "(sin nota)" : loc.mark().note;
                    return "<html><b>" + escape(loc.mark().color.label) + "</b><br>" + escape(note) + "</html>";
                }
            }
            return null;
        }

        private static String escape(String s)
        {
            return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        }
    }

    /** Pinta un fondo translúcido y un recuadro grueso alrededor del texto marcado. */
    private static final class BoxPainter extends LayeredHighlighter.LayerPainter
    {
        private final Color border;
        private final Color fill;

        BoxPainter(Color color)
        {
            this.border = color;
            this.fill = new Color(color.getRed(), color.getGreen(), color.getBlue(), 60);
        }

        @Override
        public void paint(Graphics g, int p0, int p1, Shape bounds, JTextComponent c)
        {
            // No se usa: con setDrawsLayeredHighlights(true) se llama a paintLayer.
        }

        @Override
        public Shape paintLayer(Graphics g, int p0, int p1, Shape viewBounds, JTextComponent c, View view)
        {
            Rectangle r;
            try
            {
                Shape shape = view.modelToView(p0, Position.Bias.Forward, p1, Position.Bias.Backward, viewBounds);
                r = shape instanceof Rectangle rect ? rect : shape.getBounds();
            }
            catch (BadLocationException e)
            {
                return null;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try
            {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                g2.fillRoundRect(r.x - 2, r.y, r.width + 4, r.height, 6, 6);
                g2.setColor(border);
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(r.x - 2, r.y, r.width + 3, r.height - 1, 6, 6);
            }
            finally
            {
                g2.dispose();
            }
            return r;
        }
    }
}
