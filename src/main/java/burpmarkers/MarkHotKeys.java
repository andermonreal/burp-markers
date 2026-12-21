package burpmarkers;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.ui.hotkey.HotKey;
import burp.api.montoya.ui.hotkey.HotKeyContext;
import burp.api.montoya.ui.hotkey.HotKeyEvent;
import burp.api.montoya.ui.hotkey.HotKeyHandler;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Toolkit;

/**
 * Atajos de teclado en los editores de mensajes de Burp (Pretty, Raw…):
 * <ul>
 *   <li>{@value #MARK}: marcar la selección (pide color y nota).</li>
 *   <li>{@value #QUICK_MARK}: marca rápida con el último color, sin diálogo.</li>
 * </ul>
 */
final class MarkHotKeys
{
    static final String MARK = "Ctrl+Shift+M";
    static final String QUICK_MARK = "Ctrl+Shift+Q";

    private MarkHotKeys()
    {
    }

    /** @return {@code true} si Burp ha aceptado los atajos. */
    static boolean register(MontoyaApi api, MarkStore store)
    {
        boolean a = register(api, "burp-markers: marcar selección", MARK, handler(api, store, false));
        boolean b = register(api, "burp-markers: marca rápida", QUICK_MARK, handler(api, store, true));
        return a && b;
    }

    private static HotKeyHandler handler(MontoyaApi api, MarkStore store, boolean quick)
    {
        return (HotKeyEvent event) -> {
            var sel = event.messageEditorRequestResponse().flatMap(EditorSelection::of);
            // Burp puede invocar el atajo fuera del hilo de Swing: el diálogo se abre en él.
            SwingUtilities.invokeLater(() -> {
                if (sel.isEmpty() || !sel.get().hasSelection())
                {
                    Toolkit.getDefaultToolkit().beep();
                    return;
                }
                Component parent = api.userInterface().swingUtils().suiteFrame();
                sel.get().mark(parent, store, quick);
            });
        };
    }

    private static boolean register(MontoyaApi api, String name, String keys, HotKeyHandler handler)
    {
        try
        {
            // API actual (Burp 2025.x en adelante): el atajo aparece con nombre.
            api.userInterface().registerHotKeyHandler(HotKeyContext.HTTP_MESSAGE_EDITOR,
                    HotKey.hotKey(name, keys), handler);
            return true;
        }
        catch (Throwable modern)
        {
            try
            {
                // Versiones anteriores de Burp.
                api.userInterface().registerHotKeyHandler(HotKeyContext.HTTP_MESSAGE_EDITOR, keys, handler);
                return true;
            }
            catch (Throwable legacy)
            {
                api.logging().logToError("No se pudo registrar el atajo " + keys + ": " + legacy);
                return false;
            }
        }
    }
}
