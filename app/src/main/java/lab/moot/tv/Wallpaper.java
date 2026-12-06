package lab.moot.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * Sfondi "nerd" disegnati dall'app (nessuna immagine esterna): antracite, synthwave, spazio, circuito,
 * matrix, pixel. Vengono disegnati una volta sola e già scuriti, così le scritte restano leggibili.
 */
public class Wallpaper extends View {

    public static final String[] NAMES = {"Antracite", "Synthwave", "Spazio", "Circuito", "Matrix", "Pixel night", "Foto mia"};
    public static final int PHOTO = 6;
    private static Bitmap photo;
    private static String photoKey = "";
    private Bitmap cache;
    private int style;

    public Wallpaper(Context c) {
        super(c);
        style = current();
    }

    /** Anteprima di uno stile preciso (pagina Impostazioni). */
    public Wallpaper(Context c, int fixedStyle) {
        super(c);
        style = fixedStyle;
        fixed = true;
    }

    private boolean fixed;

    /** Scarica (una volta) la foto caricata dal telefono; "ver" cambia quando la foto viene sostituita. */
    private void loadPhoto() {
        String ver = Prefs.str("wallpaperAt", "0");
        if (photo != null && photoKey.equals(ver)) return;
        if (Config.WORKER_URL.isEmpty()) return;
        final String url = Config.WORKER_URL.replaceAll("/+$", "") + "/sfondo?key=" + Net.enc(Config.WORKER_KEY) + "&t=" + ver;
        Net.POOL.execute(() -> {
            try {
                java.net.HttpURLConnection con = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                con.setConnectTimeout(10000);
                con.setReadTimeout(20000);
                if (con.getResponseCode() != 200) return;
                byte[] data;
                try (java.io.InputStream in = con.getInputStream(); java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream()) {
                    byte[] buf = new byte[16384]; int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    data = bo.toByteArray();
                }
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap b = android.graphics.BitmapFactory.decodeByteArray(data, 0, data.length, o);
                if (b == null) return;
                Net.MAIN.post(() -> { photo = b; photoKey = ver; cache = null; invalidate(); });
            } catch (Exception ignored) { }
        });
    }

    public static int current() {
        try { return Integer.parseInt(Prefs.str("wallpaper", "0")); } catch (Exception e) { return 0; }
    }

    public static void next() {
        Prefs.put("wallpaper", String.valueOf((current() + 1) % NAMES.length));
    }

    public void reload() {
        if (fixed) return;
        int s = current();
        if (s != style || (s == PHOTO && !photoKey.equals(Prefs.str("wallpaperAt", "0")))) { style = s; cache = null; invalidate(); }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        cache = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        if (cache == null) {
            cache = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            Canvas c = new Canvas(cache);
            if (style == PHOTO) {
                loadPhoto();
                if (photo != null) {
                    // riempie lo schermo ritagliando al centro
                    float sc = Math.max((float) w / photo.getWidth(), (float) h / photo.getHeight());
                    float dw = photo.getWidth() * sc, dh = photo.getHeight() * sc;
                    c.drawBitmap(photo, null, new android.graphics.RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), new Paint(Paint.FILTER_BITMAP_FLAG));
                } else draw(c, w, h, 0);
            } else draw(c, w, h, style);
            // velo scuro per la leggibilità
            Paint veil = new Paint();
            veil.setShader(new LinearGradient(0, 0, 0, h, 0x66000000, 0xB3000000, Shader.TileMode.CLAMP));
            if (style != 0) c.drawRect(0, 0, w, h, veil);
            if (style == PHOTO && photo == null) { Bitmap tmp = cache; cache = null; canvas.drawBitmap(tmp, 0, 0, null); return; }
        }
        canvas.drawBitmap(cache, 0, 0, null);
    }

    private static void draw(Canvas c, int w, int h, int style) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(42);
        switch (style) {
            case 1: { // Synthwave: cielo, sole a strisce, griglia in prospettiva
                p.setShader(new LinearGradient(0, 0, 0, h * 0.62f, 0xFF12002B, 0xFF7A1D6E, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                for (int i = 0; i < 120; i++) { p.setShader(null); p.setColor(0x66FFFFFF); c.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.45f, r.nextFloat() * 1.6f + 0.4f, p); }
                float cx = w * 0.5f, cy = h * 0.56f, rad = h * 0.22f;
                p.setShader(new LinearGradient(0, cy - rad, 0, cy + rad, 0xFFFFD23F, 0xFFFF2E88, Shader.TileMode.CLAMP));
                c.drawCircle(cx, cy, rad, p);
                p.setShader(null);
                p.setColor(0xFF3A0B3F);
                for (int i = 0; i < 6; i++) { float y = cy + i * rad * 0.16f; c.drawRect(cx - rad, y, cx + rad, y + rad * 0.05f + i * 2, p); }
                float horizon = h * 0.62f;
                p.setShader(new LinearGradient(0, horizon, 0, h, 0xFF1A0230, 0xFF05000C, Shader.TileMode.CLAMP));
                c.drawRect(0, horizon, w, h, p);
                p.setShader(null);
                p.setColor(0xCCFF2E88);
                p.setStrokeWidth(2);
                for (int i = -14; i <= 14; i++) c.drawLine(cx + i * w * 0.02f, horizon, cx + i * w * 0.16f, h, p);
                for (int i = 1; i < 12; i++) { float t = (float) Math.pow(i / 12f, 2.2); float y = horizon + t * (h - horizon); c.drawLine(0, y, w, y, p); }
                break;
            }
            case 2: { // Spazio: stelle e nebulose
                c.drawColor(0xFF02030A);
                int[][] neb = {{(int) (w * 0.2f), (int) (h * 0.3f), 0x553A1C71}, {(int) (w * 0.75f), (int) (h * 0.65f), 0x44006B8F}, {(int) (w * 0.55f), (int) (h * 0.15f), 0x33D7263D}};
                for (int[] n : neb) {
                    p.setShader(new RadialGradient(n[0], n[1], h * 0.6f, n[2], 0x00000000, Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, w, h, p);
                }
                p.setShader(null);
                for (int i = 0; i < 700; i++) {
                    float s = r.nextFloat();
                    p.setColor(s > 0.97f ? 0xFFFFE9C4 : s > 0.9f ? 0xFFBFD7FF : 0xAAFFFFFF);
                    c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, s > 0.97f ? 2.2f : s * 1.3f + 0.3f, p);
                }
                // pianeta
                float px = w * 0.86f, py = h * 0.2f, pr = h * 0.09f;
                p.setShader(new RadialGradient(px - pr * 0.4f, py - pr * 0.4f, pr * 1.4f, 0xFF4FA3FF, 0xFF0A1A3A, Shader.TileMode.CLAMP));
                c.drawCircle(px, py, pr, p);
                break;
            }
            case 3: { // Circuito: tracce PCB
                c.drawColor(0xFF04120C);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3);
                for (int i = 0; i < 90; i++) {
                    p.setColor(r.nextFloat() > 0.85f ? 0xAAFFD23F : 0x6631C48D);
                    float x = (r.nextInt(48)) * w / 48f, y = (r.nextInt(27)) * h / 27f;
                    Path path = new Path();
                    path.moveTo(x, y);
                    for (int k = 0; k < 4; k++) {
                        float len = (r.nextInt(5) + 2) * w / 48f;
                        int dir = r.nextInt(4);
                        if (dir == 0) x += len; else if (dir == 1) x -= len; else if (dir == 2) y += len; else y -= len;
                        path.lineTo(x, y);
                    }
                    c.drawPath(path, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(x, y, 5, p);
                    p.setStyle(Paint.Style.STROKE);
                }
                p.setStyle(Paint.Style.FILL);
                break;
            }
            case 4: { // Matrix: colonne di caratteri
                c.drawColor(0xFF000500);
                p.setTypeface(android.graphics.Typeface.MONOSPACE);
                float fs = h / 34f;
                p.setTextSize(fs);
                String chars = "01アイウエオカキクケコサシスセソ<>/{}#$%MOOTLAB";
                for (float x = 0; x < w; x += fs * 0.9f) {
                    int len = r.nextInt(22) + 4;
                    float y0 = r.nextFloat() * h;
                    for (int k = 0; k < len; k++) {
                        int alpha = (int) (200 * (1 - k / (float) len));
                        p.setColor((k == 0 ? 0xCCFFFF : 0x22FF66) | (alpha << 24));
                        c.drawText(String.valueOf(chars.charAt(r.nextInt(chars.length()))), x, (y0 - k * fs + h) % h, p);
                    }
                }
                break;
            }
            case 5: { // Pixel night: montagne 8-bit e stelle quadrate
                p.setShader(new LinearGradient(0, 0, 0, h, 0xFF0B1030, 0xFF2B1B4A, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(null);
                int px = Math.max(6, w / 160);
                for (int i = 0; i < 160; i++) { p.setColor(r.nextFloat() > 0.8f ? 0xFFFFD23F : 0xCCFFFFFF); float x = r.nextInt(w / px) * px, y = r.nextInt((int) (h * 0.55f) / px) * px; c.drawRect(x, y, x + px * 0.8f, y + px * 0.8f, p); }
                p.setColor(0xFFF2F4F7);
                float mx = w * 0.8f, my = h * 0.18f;
                c.drawRect(mx, my, mx + px * 6, my + px * 6, p);
                int[] layers = {0xFF2F1F5C, 0xFF1E163F, 0xFF120D28};
                for (int L = 0; L < 3; L++) {
                    p.setColor(layers[L]);
                    float base = h * (0.55f + L * 0.12f);
                    int x = 0;
                    float y = base;
                    while (x < w) {
                        y += (r.nextInt(3) - 1) * px * (3 - L);
                        y = Math.max(h * 0.35f, Math.min(h * 0.9f, y));
                        c.drawRect(x, y, x + px * 2, h, p);
                        x += px * 2;
                    }
                }
                break;
            }
            default:
                c.drawColor(Ui.BG);
        }
    }
}
