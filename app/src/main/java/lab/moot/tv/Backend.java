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

    /** Servizi down (Worker, cache 3 minuti). */
    public static void down(JsonCb cb) {
        if (!configured()) { cb.done(null, 0); return; }
        Map<String, String> h = new HashMap<>();
        h.put("X-App-Key", Config.WORKER_KEY);
        Net.cached("worker-down", Config.WORKER_URL.replaceAll("/+$", "") + "/api/down", h, 55_000, (body, fresh, saved) -> {
            JSONObject o = null;
            try { if (body != null) o = new JSONObject(body); } catch (Exception ignored) { }
            cb.done(o, saved);
        });
    }

    /** Chiamata generica a un endpoint privato del Worker (es. "/api/traffic"). */
    public static void api(String path, long maxAgeMs, JsonCb cb) {
        if (!configured()) { cb.done(null, 0); return; }
        Map<String, String> h = new HashMap<>();
        h.put("X-App-Key", Config.WORKER_KEY);
        Net.cached("worker" + path, Config.WORKER_URL.replaceAll("/+$", "") + path, h, maxAgeMs, (body, fresh, saved) -> {
            JSONObject o = null;
            try { if (body != null) o = new JSONObject(body); } catch (Exception ignored) { }
            cb.done(o, saved);
        });
    }

    /** POST JSON a un endpoint privato del Worker; risposta sul thread principale (null se fallisce). */
    public static void post(String path, JSONObject body, JsonCb cb) {
        if (!configured()) { cb.done(null, 0); return; }
        Net.POOL.execute(() -> {
            Map<String, String> h = new HashMap<>();
            h.put("X-App-Key", Config.WORKER_KEY);
            String r = Net.post(Config.WORKER_URL.replaceAll("/+$", "") + path, body.toString(), h);
            JSONObject o = null;
            try { if (r != null) o = new JSONObject(r); } catch (Exception ignored) { }
            final JSONObject res = o;
            Net.MAIN.post(() -> cb.done(res, System.currentTimeMillis()));
        });
    }

    /** Borsa (Worker, cache 5 minuti). */
    public static void markets(JsonCb cb) {
        if (!configured()) { cb.done(null, 0); return; }
        Map<String, String> h = new HashMap<>();
        h.put("X-App-Key", Config.WORKER_KEY);
        Net.cached("worker-markets", Config.WORKER_URL.replaceAll("/+$", "") + "/api/markets", h, 110_000, (body, fresh, saved) -> {
            JSONObject o = null;
            try { if (body != null) o = new JSONObject(body); } catch (Exception ignored) { }
            cb.done(o, saved);
        });
    }

    public static final class Check { public boolean up; public int code; public long ms; public long at; public String error = ""; }

    public interface CheckCb { void done(Check c); }

    /**
     * Stato del sito: usa il controllo del backend (da Cloudflare, ogni 5 minuti, affidabile);
     * se il backend non c'è o il dato è vecchio, controlla direttamente dalla TV.
     */
    public static void siteStatus(CheckCb cb) {
        state((o, saved) -> {
            JSONObject s = o != null ? o.optJSONObject("site") : null;
            if (s != null && System.currentTimeMillis() - s.optLong("checkedAt") < 12 * 60_000L) {
                Check c = new Check();
                c.up = s.optBoolean("up");
                c.code = s.optInt("code");
                c.ms = s.optLong("ms");
                c.at = s.optLong("checkedAt");
                c.error = s.optString("reason", "");
                cb.done(c);
            } else if (!configured() || saved > 0) {
                checkSite(cb);
            }
        });
    }

    /** Controllo immediato dalla TV (in più rispetto al Worker): risposta HTTP e tempo. */
    public static void checkSite(CheckCb cb) {
        Net.POOL.execute(() -> {
            Net.Result r = Net.get(Config.SITE_URL + "?mootlab=" + (System.currentTimeMillis() / 60000), null, 12000);
            Check c = new Check();
            c.code = r.code;
            c.ms = r.ms;
            c.at = System.currentTimeMillis();
            // il sito è online se il server risponde (anche 403/429 = protezione anti-bot attiva)
            c.up = r.code >= 200 && r.code < 500 && r.code != 404;
            if (!c.up) c.error = r.code < 0 ? "Nessuna risposta" : (r.code >= 500 ? "Errore server " + r.code : "HTTP " + r.code);
            Net.MAIN.post(() -> cb.done(c));
        });
    }
}
