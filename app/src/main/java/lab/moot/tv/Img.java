package lab.moot.tv;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Caricamento immagini leggero: ridimensiona in decodifica e tiene in memoria al massimo ~24 MB. */
public final class Img {
    private Img() {}

    private static final LruCache<String, Bitmap> MEM = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };

    public interface BitmapCb { void done(Bitmap b, long lastModified); }

    public static void load(ImageView iv, String url, int maxPx) {
        if (url == null || url.isEmpty()) { iv.setTag(null); iv.setImageDrawable(null); return; } // niente immagine vecchia rimasta
        if (!url.equals(iv.getTag())) iv.setImageDrawable(null); // immagine diversa: tolgo subito quella vecchia
        iv.setTag(url);
        Bitmap hit = MEM.get(url);
        if (hit != null) { iv.setImageBitmap(hit); return; }
        fetch(url, maxPx, false, (b, lm) -> {
            if (b != null && url.equals(iv.getTag())) iv.setImageBitmap(b);
        });
    }

    /** Svuota la cache in memoria (app in background o sistema a corto di RAM). */
    public static void clear() { MEM.evictAll(); }

    /** Scarica sempre di nuovo (webcam), aggiungendo un parametro per evitare cache intermedie. */
    public static void fresh(String url, int maxPx, BitmapCb cb) {
        fetch(url, maxPx, true, cb);
    }

    /** Scarica una foto e la restituisce (senza tenerla nella cache in memoria: per il salvaschermo). */
    public static void get(String url, int maxPx, BitmapCb cb) { fetch(url, maxPx, false, cb); }

    private static void fetch(String url, int maxPx, boolean noCache, BitmapCb cb) {
        Net.POOL.execute(() -> {
            Bitmap out = null;
            long lm = 0;
            HttpURLConnection con = null;
            String via = Net.proxied(url);
            for (int attempt = 0; attempt < 2 && out == null; attempt++) {
            if (attempt == 0 && via == null) continue;
            try {
                String u = attempt == 0 ? via : url;
                if (noCache && attempt == 1) u = url + (url.contains("?") ? "&" : "?") + "_t=" + (System.currentTimeMillis() / 30000);
                con = (HttpURLConnection) new URL(u).openConnection();
                con.setConnectTimeout(12000);
                con.setReadTimeout(15000);
                con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 11) MOOT LAB TV");
                if (noCache) con.setUseCaches(false);
                if (con.getResponseCode() < 300) {
                    lm = con.getLastModified();
                    InputStream in = con.getInputStream();
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    in.close();
                    byte[] data = bo.toByteArray();
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(data, 0, data.length, o);
                    int s = 1;
                    while (o.outWidth / (s * 2) >= maxPx || o.outHeight / (s * 2) >= maxPx) s *= 2;
                    BitmapFactory.Options o2 = new BitmapFactory.Options();
                    o2.inSampleSize = s;
                    out = BitmapFactory.decodeByteArray(data, 0, data.length, o2);
                    if (out != null && !noCache) MEM.put(url, out);
                }
            } catch (Exception ignored) {
            } finally {
                if (con != null) con.disconnect();
            }
            }
            final Bitmap fb = out; final long flm = lm;
            Net.MAIN.post(() -> cb.done(fb, flm));
        });
    }
}
