package burpmarkers;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.ui.contextmenu.ContextMenuEvent;
import burp.api.montoya.ui.contextmenu.ContextMenuItemsProvider;

import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import java.awt.Component;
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
        Optional<EditorSelection> selOpt = event.messageEditorRequestResponse().flatMap(EditorSelection::of);
        if (selOpt.isEmpty())
        {
            return List.of();
        }
        EditorSelection sel = selOpt.get();
        Scope scope = sel.scope();
        Mark hit = findOverlapping(store.marksFor(scope, sel.part()), sel.raw(), sel.start(), sel.end());

        Component parent = api.userInterface().swingUtils().suiteFrame();
        List<Component> items = new ArrayList<>();

        JMenuItem add = new JMenuItem("Marcar selección   (" + MarkHotKeys.MARK + ")");
        add.setEnabled(sel.hasSelection());
        add.addActionListener(e -> sel.mark(parent, store, false));
        items.add(add);

        JMenuItem quick = new JMenuItem("Marca rápida, último color   (" + MarkHotKeys.QUICK_MARK + ")");
        quick.setEnabled(sel.hasSelection());
        quick.addActionListener(e -> sel.mark(parent, store, true));
        items.add(quick);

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
