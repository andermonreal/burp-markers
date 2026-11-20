package burpmarkers;

import burp.api.montoya.http.HttpService;
import burp.api.montoya.http.message.requests.HttpRequest;

/**
 * Ámbito al que pertenece una marca: host, método y ruta (sin query string).
 * Así la marca sigue apareciendo aunque cambien los parámetros, las cabeceras o el cuerpo.
 */
public record Scope(String host, String method, String path)
{
    public static Scope of(HttpRequest request)
    {
        if (request == null)
        {
            return null;
        }
        HttpService service = request.httpService();
        String host = service == null ? "" : service.host() + ":" + service.port();
        String path;
        try
        {
            path = request.pathWithoutQuery();
        }
        catch (RuntimeException e)
        {
            path = "";
        }
        return new Scope(host, request.method(), path == null ? "" : path);
    }
}
