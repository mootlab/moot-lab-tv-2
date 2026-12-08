package lab.moot.tv;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Rete con cache su disco: ogni risposta viene salvata; se la rete cade si mostra l'ultima versione buona
 * (con l'orario), invece della scritta "nessun dato".
 */
public final class Net {
    private Net() {}

    public static final ExecutorService POOL = Executors.newFixedThreadPool(6);
    public static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String UA = "Mozilla/5.0 (Linux; Android 11; MOOT LAB TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Safari/537.36";
    private static File cacheDir;

    public static void init(Context c) {
        cacheDir = new File(c.getCacheDir(), "net");
        //noinspection ResultOfMethodCallIgnored
        cacheDir.mkdirs();
    }

    public interface Cb<T> { void done(T value, boolean fresh, long savedAt); }

    public static final class Result {
        public final int code; public final String body; public final long ms;
        Result(int code, String body, long ms) { this.code = code; this.body = body; this.ms = ms; }
    }

    /** Host che passano dal backend (più affidabile dalla chiavetta + cache Cloudflare). */
    private static final String[] PROXY = {
            "site.api.espn.com", "site.web.api.espn.com", "a.espncdn.com", "api.coingecko.com",
            "api.open-meteo.com", "news.google.com", "www.ansa.it", "www.hellaslive.it", "www.hellas1903.it", "thesingletracks.com",
            "air-quality-api.open-meteo.com", "store-site-backend-static.epicgames.com", "ll.thespacedevs.com",
            "www.gamerpower.com", "webservices.ingv.it"
    };

    /** Diagnostica: ultimo esito per ogni sito (mostrato in Tutte le app > Diagnostica). */
    public static final java.util.concurrent.ConcurrentHashMap<String, String> DIAG = new java.util.concurrent.ConcurrentHashMap<>();

    static String host(String url) {
        try { return new URL(url).getHost(); } catch (Exception e) { return ""; }
    }

    /** URL equivalente via backend, o null se non previsto. */
    public static String proxied(String url) {
        if (!Backend.configured() || url == null) return null;
        String h = host(url);
        for (String p : PROXY) if (p.equals(h)) return Config.WORKER_URL.replaceAll("/+$", "") + "/p?u=" + enc(url) + "&key=" + enc(Config.WORKER_KEY);
        return null;
    }

    /** GET sincrono: prima tramite backend (se previsto), poi diretto. */
    public static Result get(String url, Map<String, String> headers, int timeoutMs) {
        String via = proxied(url);
        if (via != null) {
            Result r = getDirect(via, headers, timeoutMs);
            DIAG.put(host(url), (r.code >= 200 && r.code < 300 ? "OK" : "ERR " + r.code) + " via backend · " + r.ms + " ms");
            if (r.code >= 200 && r.code < 300) return r;
        }
        Result r = getDirect(url, headers, timeoutMs);
        DIAG.put(host(url) + (via != null ? " (diretto)" : ""), (r.code >= 200 && r.code < 300 ? "OK" : "ERR " + r.code) + " · " + r.ms + " ms" + (r.code < 0 ? " · " + r.body : ""));
        return r;
    }

    private static Result getDirect(String url, Map<String, String> headers, int timeoutMs) {
        long t0 = System.currentTimeMillis();
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(timeoutMs);
            con.setReadTimeout(timeoutMs);
            con.setInstanceFollowRedirects(true);
            con.setRequestProperty("User-Agent", UA);
            con.setRequestProperty("Accept-Language", "it-IT,it;q=0.9");
            if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) con.setRequestProperty(e.getKey(), e.getValue());
            int code = con.getResponseCode();
            InputStream in = code >= 400 ? con.getErrorStream() : con.getInputStream();
            String body = in == null ? "" : read(in, charsetOf(con.getContentType()));
            return new Result(code, body, System.currentTimeMillis() - t0);
        } catch (Exception e) {
            return new Result(-1, String.valueOf(e.getMessage()), System.currentTimeMillis() - t0);
        } finally {
            if (con != null) con.disconnect();
        }
    }

    private static Charset charsetOf(String ct) {
        try {
            if (ct != null) {
                int i = ct.toLowerCase().indexOf("charset=");
                if (i >= 0) return Charset.forName(ct.substring(i + 8).replace("\"", "").trim());
            }
        } catch (Exception ignored) { }
        return Charset.forName("UTF-8");
    }

    static String read(InputStream in, Charset cs) throws java.io.IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), cs);
    }

    /**
     * Restituisce subito la copia in cache (se c'è) e poi, se è più vecchia di maxAgeMs, scarica la nuova.
     * Il callback può quindi essere chiamato due volte: prima con i dati salvati, poi con quelli freschi.
     */
    public static void cached(String key, String url, Map<String, String> headers, long maxAgeMs, Cb<String> cb) {
        POOL.execute(() -> {
            File f = new File(cacheDir, Integer.toHexString(key.hashCode()) + ".c");
            String old = null;
            long saved = 0;
            if (f.exists()) {
                try {
                    old = read(new FileInputStream(f), Charset.forName("UTF-8"));
                    saved = f.lastModified();
                } catch (Exception ignored) { }
            }
            if (old != null) {
                final String o = old; final long s = saved;
                boolean stillFresh = System.currentTimeMillis() - saved < maxAgeMs;
                MAIN.post(() -> cb.done(o, stillFresh, s));
                if (stillFresh) return;
            }
            Result r = get(url, headers, 15000);
            if (r.code >= 200 && r.code < 300 && r.body != null && !r.body.isEmpty()) {
                try (FileOutputStream fo = new FileOutputStream(f)) {
                    fo.write(r.body.getBytes("UTF-8"));
                } catch (Exception ignored) { }
                long now = System.currentTimeMillis();
                MAIN.post(() -> cb.done(r.body, true, now));
            } else if (old == null) {
                MAIN.post(() -> cb.done(null, false, 0));
            }
        });
    }

    /**
     * Versione bloccante (solo da thread in background): cache se ancora valida, altrimenti scarica;
     * se la rete fallisce restituisce comunque l'ultima copia salvata.
     */
    public static String sync(String key, String url, Map<String, String> headers, long maxAgeMs) {
        File f = new File(cacheDir, Integer.toHexString(key.hashCode()) + ".c");
        String old = null;
        if (f.exists()) {
            try {
                old = read(new FileInputStream(f), Charset.forName("UTF-8"));
                if (System.currentTimeMillis() - f.lastModified() < maxAgeMs) return old;
            } catch (Exception ignored) { }
        }
        Result r = get(url, headers, 15000);
        if (r.code >= 200 && r.code < 300 && r.body != null && !r.body.isEmpty()) {
            try (FileOutputStream fo = new FileOutputStream(f)) {
                fo.write(r.body.getBytes("UTF-8"));
            } catch (Exception ignored) { }
            return r.body;
        }
        return old;
    }

    /** POST JSON sincrono (da chiamare fuori dal thread principale); null se fallisce. */
    public static String post(String url, String json) { return post(url, json, null); }

    public static String post(String url, String json, Map<String, String> headers) {
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("content-type", "application/json");
            c.setRequestProperty("user-agent", "MootLabTV/2");
            if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
            try (java.io.OutputStream o = c.getOutputStream()) { o.write(json.getBytes("UTF-8")); }
            if (c.getResponseCode() / 100 != 2) return null;
            return read(c.getInputStream(), Charset.forName("UTF-8"));
        } catch (Exception e) { return null; }
    }

    public static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }
}
