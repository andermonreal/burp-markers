package burpmarkers;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.core.BurpSuiteEdition;
import burp.api.montoya.persistence.PersistedObject;
import burp.api.montoya.persistence.Preferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Almacén de marcas con persistencia.
 *
 * <ul>
 *   <li>Burp Professional: se guardan en el proyecto ({@code extensionData}), así que cada
 *       proyecto (cada cliente o auditoría) tiene sus propias marcas.</li>
 *   <li>Burp Community: no hay proyectos en disco, así que se guardan en las preferencias del
 *       usuario y se comparten entre sesiones.</li>
 * </ul>
 */
public final class MarkStore
{
    private static final String KEY = "burp-markers.marks";

    private interface Storage
    {
        String load();

        void save(String value);
    }

    private final List<Mark> marks = new ArrayList<>();
    /** Referencias débiles: un editor que Burp descarta no queda retenido aquí. */
    private final Set<Runnable> listeners = Collections.newSetFromMap(new WeakHashMap<>());
    private final Storage storage;
    private final MontoyaApi api;
    public final boolean projectScoped;

    public MarkStore(MontoyaApi api)
    {
        this.api = api;
        BurpSuiteEdition edition = api.burpSuite().version().edition();
        if (edition == BurpSuiteEdition.COMMUNITY_EDITION)
        {
            Preferences prefs = api.persistence().preferences();
            storage = new Storage()
            {
                public String load() { return prefs.getString(KEY); }

                public void save(String value) { prefs.setString(KEY, value); }
            };
            projectScoped = false;
        }
        else
        {
            PersistedObject data = api.persistence().extensionData();
            storage = new Storage()
            {
                public String load() { return data.getString(KEY); }

                public void save(String value) { data.setString(KEY, value); }
            };
            projectScoped = true;
        }
        load();
    }

    private void load()
    {
        String json = storage.load();
        if (json == null || json.isBlank())
        {
            return;
        }
        try
        {
            for (Map<String, Object> m : Json.parse(json))
            {
                marks.add(Mark.fromMap(m));
            }
        }
        catch (RuntimeException e)
        {
            api.logging().logToError("No se pudieron cargar las marcas guardadas: " + e.getMessage());
        }
    }

    private void persistAndNotify()
    {
        List<Map<String, Object>> list = new ArrayList<>();
        synchronized (this)
        {
            for (Mark m : marks)
            {
                list.add(m.toMap());
            }
        }
        storage.save(Json.write(list));
        List<Runnable> copy;
        synchronized (listeners)
        {
            copy = new ArrayList<>(listeners);
        }
        copy.forEach(Runnable::run);
    }

    public synchronized List<Mark> marksFor(Scope scope, Mark.Part part)
    {
        List<Mark> out = new ArrayList<>();
        if (scope == null)
        {
            return out;
        }
        for (Mark m : marks)
        {
            if (m.matches(scope, part))
            {
                out.add(m);
            }
        }
        return out;
    }

    public synchronized boolean hasMarks(Scope scope)
    {
        if (scope == null)
        {
            return false;
        }
        for (Mark m : marks)
        {
            if (m.matches(scope, Mark.Part.REQUEST) || m.matches(scope, Mark.Part.RESPONSE))
            {
                return true;
            }
        }
        return false;
    }

    public synchronized int size()
    {
        return marks.size();
    }

    public void add(Mark mark)
    {
        synchronized (this)
        {
            marks.add(mark);
        }
        persistAndNotify();
    }

    public void remove(Mark mark)
    {
        synchronized (this)
        {
            marks.removeIf(m -> m.id.equals(mark.id));
        }
        persistAndNotify();
    }

    public void removeAll(Scope scope)
    {
        synchronized (this)
        {
            marks.removeIf(m -> m.matches(scope, Mark.Part.REQUEST) || m.matches(scope, Mark.Part.RESPONSE));
        }
        persistAndNotify();
    }

    /** Llamar tras cambiar el color o la nota de una marca existente. */
    public void updated()
    {
        persistAndNotify();
    }

    /** El listener se guarda con referencia débil: quien lo registra debe mantenerlo en un campo. */
    public void addListener(Runnable listener)
    {
        synchronized (listeners)
        {
            listeners.add(listener);
        }
    }
}
