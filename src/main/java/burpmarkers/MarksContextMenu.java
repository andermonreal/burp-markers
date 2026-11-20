package burpmarkers;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.core.Range;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.ui.contextmenu.ContextMenuEvent;
import burp.api.montoya.ui.contextmenu.ContextMenuItemsProvider;
import burp.api.montoya.ui.contextmenu.MessageEditorHttpRequestResponse;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import java.awt.Component;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Entradas del menú contextual (clic derecho → Extensions → burp-markers). */
final class MarksContextMenu implements ContextMenuItemsProvider
{
    private final MontoyaApi api;
    private final MarkStore store;

    MarksContextMenu(MontoyaApi api, MarkStore store)
    {
        this.api = api;
        this.store = store;
    }

    @Override
    public List<Component> provideMenuItems(ContextMenuEvent event)
    {
        Optional<MessageEditorHttpRequestResponse> editorOpt = event.messageEditorRequestResponse();
        if (editorOpt.isEmpty())
        {
            return List.of();
        }
        MessageEditorHttpRequestResponse editor = editorOpt.get();
        HttpRequestResponse rr = editor.requestResponse();
        if (rr == null || rr.request() == null)
        {
            return List.of();
        }

        Mark.Part part = editor.selectionContext() == MessageEditorHttpRequestResponse.SelectionContext.RESPONSE
                ? Mark.Part.RESPONSE
                : Mark.Part.REQUEST;
        byte[] bytes = part == Mark.Part.REQUEST
                ? rr.request().toByteArray().getBytes()
                : (rr.response() == null ? new byte[0] : rr.response().toByteArray().getBytes());
        String raw = Messages.bytesToRaw(bytes);
        Scope scope = Scope.of(rr.request());

        Optional<Range> sel = editor.selectionOffsets()
                .filter(r -> r.endIndexExclusive() > r.startIndexInclusive()
                        && r.endIndexExclusive() <= bytes.length);
        int selStart = sel.map(Range::startIndexInclusive).orElse(editor.caretPosition());
        int selEnd = sel.map(Range::endIndexExclusive).orElse(editor.caretPosition());
        Mark hit = findOverlapping(store.marksFor(scope, part), raw, selStart, selEnd);

        Component parent = api.userInterface().swingUtils().suiteFrame();
        List<Component> items = new ArrayList<>();

        JMenuItem add = new JMenuItem("Marcar selección");
        add.setEnabled(sel.isPresent());
        add.addActionListener(e -> {
            int s = sel.get().startIndexInclusive();
            int en = sel.get().endIndexExclusive();
            Charset cs = Messages.displayCharset(bytes);
            String shown = new String(bytes, s, en - s, cs);
            MarkDialog.Result r = MarkDialog.show(parent, "Nueva marca", shown, null, "");
            if (r != null)
            {
                store.add(Mark.fromSelection(scope, part, raw, s, en, r.color(), r.note()));
            }
        });
        items.add(add);

        JMenuItem edit = new JMenuItem("Editar marca");
        edit.setEnabled(hit != null);
        edit.addActionListener(e -> editMark(parent, store, hit));
        items.add(edit);

        JMenuItem remove = new JMenuItem("Quitar marca");
        remove.setEnabled(hit != null);
        remove.addActionListener(e -> store.remove(hit));
        items.add(remove);

        JMenuItem removeAll = new JMenuItem("Quitar todas las marcas de este endpoint");
        removeAll.setEnabled(store.hasMarks(scope));
        removeAll.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(parent,
                    "¿Quitar todas las marcas de " + scope.method() + " " + scope.path() + "?",
                    "burp-markers", JOptionPane.OK_CANCEL_OPTION);
            if (ok == JOptionPane.OK_OPTION)
            {
                store.removeAll(scope);
            }
        });
        items.add(removeAll);

        return items;
    }

    static void editMark(Component parent, MarkStore store, Mark mark)
    {
        MarkDialog.Result r = MarkDialog.show(parent, "Editar marca",
                Messages.rawToDisplay(mark.text), mark.color, mark.note);
        if (r != null)
        {
            mark.color = r.color();
            mark.note = r.note();
            store.updated();
        }
    }

    /** Marca cuya posición actual se solapa con la selección (o contiene el cursor). */
    static Mark findOverlapping(List<Mark> marks, String raw, int start, int end)
    {
        for (Mark m : marks)
        {
            int pos = MarkLocator.locate(raw, m);
            if (pos < 0)
            {
                continue;
            }
            int mEnd = pos + m.text.length();
            boolean overlaps = start == end
                    ? start >= pos && start <= mEnd
                    : start < mEnd && end > pos;
            if (overlaps)
            {
                return m;
            }
        }
        return null;
    }
}
