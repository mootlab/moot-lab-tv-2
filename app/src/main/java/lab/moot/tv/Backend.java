package lab.moot.tv;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/** Collegamento al Worker Cloudflare (dati privati già aggregati) + controllo diretto del sito. */
public final class Backend {
    private Backend() {}

    public static boolean configured() {
        return !Config.WORKER_URL.isEmpty();
    }

    public interface JsonCb { void done(JSONObject o, long savedAt); }

    /** Stato completo: sito, analytics, strava, avvisi. Aggiornato dal Worker ogni 5 minuti. */
    public static void state(JsonCb cb) {
        if (!configured()) { cb.done(null, 0); return; }
        Map<String, String> h = new HashMap<>();
        h.put("X-App-Key", Config.WORKER_KEY);
        String url = Config.WORKER_URL.replaceAll("/+$", "") + "/api/state";
        Net.cached("worker-state", url, h, 55_000, (body, fresh, saved) -> {
            JSONObject o = null;
            try { if (body != null) o = new JSONObject(body); } catch (Exception ignored) { }
            cb.done(o, saved);
        });
    }

    public static final class Check { public boolean up; public int code; public long ms; public long at; public String error = ""; }

    public interface CheckCb { void done(Check c); }

    /** Controllo immediato dalla TV (in più rispetto al Worker): risposta HTTP e tempo. */
    public static void checkSite(CheckCb cb) {
        Net.POOL.execute(() -> {
            Net.Result r = Net.get(Config.SITE_URL + "?mootlab=" + (System.currentTimeMillis() / 60000), null, 12000);
            Check c = new Check();
            c.code = r.code;
            c.ms = r.ms;
            c.at = System.currentTimeMillis();
            c.up = r.code >= 200 && r.code < 400 && r.body != null && r.body.toLowerCase().contains("</html>");
            if (!c.up) c.error = r.code < 0 ? "Nessuna risposta" : (r.code >= 500 ? "Errore server " + r.code : "HTTP " + r.code);
            Net.MAIN.post(() -> cb.done(c));
        });
    }
}
