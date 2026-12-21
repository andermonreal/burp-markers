package burpmarkers;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;

/** Punto de entrada de la extensión. */
public final class BurpMarkers implements BurpExtension
{
    public static final String NAME = "burp-markers";

    @Override
    public void initialize(MontoyaApi api)
    {
        api.extension().setName(NAME);

        MarkStore store = new MarkStore(api);

        api.userInterface().registerContextMenuItemsProvider(new MarksContextMenu(api, store));
        api.userInterface().registerHttpRequestEditorProvider(
                context -> new MarksEditor(api, store, Mark.Part.REQUEST, context));
        api.userInterface().registerHttpResponseEditorProvider(
                context -> new MarksEditor(api, store, Mark.Part.RESPONSE, context));

        boolean hotKeys = MarkHotKeys.register(api, store);

        api.logging().logToOutput(NAME + " cargada. " + store.size() + " marcas guardadas"
                + (store.projectScoped ? " en este proyecto." : " en las preferencias de Burp (Community)."));
        if (hotKeys)
        {
            api.logging().logToOutput("Atajos: " + MarkHotKeys.MARK + " marcar selección · "
                    + MarkHotKeys.QUICK_MARK + " marca rápida.");
        }
    }
}
