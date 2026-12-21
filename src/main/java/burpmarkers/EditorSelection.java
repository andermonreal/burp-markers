package burpmarkers;

import burp.api.montoya.core.Range;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.ui.contextmenu.MessageEditorHttpRequestResponse;

import java.awt.Component;
import java.nio.charset.Charset;
import java.util.Optional;

/**
 * Estado de un editor de mensajes de Burp (Pretty, Raw…) en el momento de una acción:
 * mensaje, parte, ámbito y selección. Lo comparten el menú contextual y los atajos de teclado.
 */
record EditorSelection(Scope scope, Mark.Part part, byte[] bytes, String raw,
                       int start, int end, boolean hasSelection)
{
    /** @return el estado del editor, o vacío si no hay una petición utilizable. */
    static Optional<EditorSelection> of(MessageEditorHttpRequestResponse editor)
    {
        if (editor == null)
        {
            return Optional.empty();
        }
        HttpRequestResponse rr = editor.requestResponse();
        if (rr == null || rr.request() == null)
        {
            return Optional.empty();
        }
        Mark.Part part = editor.selectionContext() == MessageEditorHttpRequestResponse.SelectionContext.RESPONSE
                ? Mark.Part.RESPONSE
                : Mark.Part.REQUEST;
        byte[] bytes = part == Mark.Part.REQUEST
                ? rr.request().toByteArray().getBytes()
                : (rr.response() == null ? new byte[0] : rr.response().toByteArray().getBytes());

        Optional<Range> sel = editor.selectionOffsets()
                .filter(r -> r.endIndexExclusive() > r.startIndexInclusive()
                        && r.startIndexInclusive() >= 0
                        && r.endIndexExclusive() <= bytes.length);
        int caret = Math.max(0, Math.min(editor.caretPosition(), bytes.length));
        int start = sel.map(Range::startIndexInclusive).orElse(caret);
        int end = sel.map(Range::endIndexExclusive).orElse(caret);
        return Optional.of(new EditorSelection(Scope.of(rr.request()), part, bytes,
                Messages.bytesToRaw(bytes), start, end, sel.isPresent()));
    }

    /**
     * Crea una marca con la selección actual.
     *
     * @param quick si es {@code true}, usa el último color y no pide nota (sin diálogo).
     * @return {@code true} si se ha creado la marca.
     */
    boolean mark(Component parent, MarkStore store, boolean quick)
    {
        if (!hasSelection || scope == null)
        {
            return false;
        }
        if (quick)
        {
            store.add(Mark.fromSelection(scope, part, raw, start, end, MarkDialog.lastColor(), ""));
            return true;
        }
        Charset cs = Messages.displayCharset(bytes);
        String shown = new String(bytes, start, end - start, cs);
        MarkDialog.Result r = MarkDialog.show(parent, "Nueva marca", shown, null, "");
        if (r == null)
        {
            return false;
        }
        store.add(Mark.fromSelection(scope, part, raw, start, end, r.color(), r.note()));
        return true;
    }
}
