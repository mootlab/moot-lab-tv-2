package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Salvaschermo: sfondo (quello della Home, la foto mia o nero), ora grande, meteo e i prossimi impegni.
 * Il blocco si sposta piano ogni minuto per non segnare lo schermo; di notte si abbassa la luce. Qualsiasi tasto lo chiude.
 */
public class ScreensaverScreen extends Screen {

    static final int[] MINUTES = {0, 5, 10, 15, 30, 60};

    /** Spento finché non lo accendiamo noi dalle Impostazioni. */
    static int minutes() { try { return Integer.parseInt(Prefs.str("saverMin", "0")); } catch (Exception e) { return 0; } }
    static String bg() { String b = Prefs.str("saverBg", "home"); return Privacy.guest() && "album".equals(b) ? "home" : b; } // 👥 niente foto di famiglia agli ospiti

    private FrameLayout root;
    private LinearLayout box;
    private TextView clock, date, weather, air, alert, agenda;
    private View dim;
    private int pos;
    private final android.widget.ImageView[] slides = new android.widget.ImageView[2];
    private final List<String> photos = new ArrayList<>();
    private final java.util.Map<String, String> labels = new java.util.HashMap<>();
    private TextView albumLabel;
    private int slideIdx, front;
    private final Runnable slideTimer = this::nextSlide;

    static int slideSeconds() { try { return Integer.parseInt(Prefs.str("saverSlide", "20")); } catch (Exception e) { return 20; } }

    /** Foto successiva dell'album: la carico dietro e poi dissolvo. */
    private void nextSlide() {
        if (photos.isEmpty() || root == null || !root.isAttachedToWindow() && slideIdx > 0) return;
        String id = photos.get(slideIdx++ % photos.size());
        String url = Config.WORKER_URL.replaceAll("/+$", "") + "/album/" + id + "?key=" + Net.enc(Config.WORKER_KEY);
        Img.get(url, 1280, (bmp, lm) -> {
            if (bmp != null) {
                final int W = root.getWidth() > 0 ? root.getWidth() : 1920, H = root.getHeight() > 0 ? root.getHeight() : 1080;
                final boolean fitOnly = "fit".equals(Prefs.str("saverFit", "fill"));
                Net.POOL.execute(() -> {
                    android.graphics.Bitmap comp = compose(bmp, W, H, fitOnly);
                    Net.MAIN.post(() -> {
                        if (root == null) return;
                        android.widget.ImageView back = slides[1 - front], fr = slides[front];
                        back.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
                        back.setImageBitmap(comp != null ? comp : bmp);
                        back.animate().alpha(1f).setDuration(1500).start();
                        fr.animate().alpha(0f).setDuration(1500).withEndAction(() -> fr.setImageDrawable(null)).start();
                        front = 1 - front;
                        int sw = bmp.getWidth(), sh = bmp.getHeight();
                        float rs = sw / (float) sh, rd = W / (float) H;
                        band = !fitOnly && Math.abs(rs - rd) / rd < 0.12f ? 0 : Math.round((W - sw * Math.min(Math.min(W / (float) sw, H / (float) sh), 2f)) / 2f);
                        placeBox();
                        if (albumLabel != null) { String lb = labels.get(id); albumLabel.setText(lb == null ? "" : lb); albumLabel.setVisibility(lb == null ? View.GONE : View.VISIBLE); }
                    });
                });
            }
            root.removeCallbacks(slideTimer);
            root.postDelayed(slideTimer, slideSeconds() * 1000L);
        });
    }

    /**
     * Prepara la foto per lo schermo: le orizzontali quasi 16:9 a tutto schermo (taglio minimo); tutte le altre intere,
     * con dietro la stessa foto molto sfocata e scurita al posto delle bande nere. Mai ingrandite più di 2 volte.
     */
    static android.graphics.Bitmap compose(android.graphics.Bitmap src, int W, int H, boolean fitOnly) { return compose(src, W, H, fitOnly, false); }

    static android.graphics.Bitmap compose(android.graphics.Bitmap src, int W, int H, boolean fitOnly, boolean hq) {
        try {
            int sw = src.getWidth(), sh = src.getHeight();
            float rs = sw / (float) sh, rd = W / (float) H;
            android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(W, H, hq ? android.graphics.Bitmap.Config.ARGB_8888 : android.graphics.Bitmap.Config.RGB_565);
            android.graphics.Canvas c = new android.graphics.Canvas(out);
            android.graphics.Paint pf = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
            if (!fitOnly && Math.abs(rs - rd) / rd < 0.12f) { // quasi la forma dello schermo: riempio
                float sc = Math.max(W / (float) sw, H / (float) sh);
                float dw = sw * sc, dh = sh * sc;
                c.drawBitmap(src, null, new android.graphics.RectF((W - dw) / 2, (H - dh) / 2, (W + dw) / 2, (H + dh) / 2), pf);
                return out;
            }
            // sfondo: la stessa foto rimpicciolita molto e riallargata (sfocata), poi scurita
            float sb = Math.max(W / (float) sw, H / (float) sh);
            android.graphics.Bitmap tiny = android.graphics.Bitmap.createScaledBitmap(src, Math.max(4, sw / 24), Math.max(4, sh / 24), true);
            android.graphics.Bitmap tiny2 = android.graphics.Bitmap.createScaledBitmap(tiny, Math.max(2, tiny.getWidth() / 2), Math.max(2, tiny.getHeight() / 2), true);
            float bw = sw * sb * 1.1f, bh = sh * sb * 1.1f;
            c.drawBitmap(tiny2, null, new android.graphics.RectF((W - bw) / 2, (H - bh) / 2, (W + bw) / 2, (H + bh) / 2), pf);
            c.drawColor(0x8C000000);
            if (tiny2 != tiny) tiny2.recycle();
            tiny.recycle();
            // la foto intera al centro
            float sc = Math.min(Math.min(W / (float) sw, H / (float) sh), 2f);
            float dw = sw * sc, dh = sh * sc;
            android.graphics.Paint sh0 = new android.graphics.Paint();
            sh0.setColor(0x66000000);
            c.drawRect((W - dw) / 2 + 10, (H - dh) / 2 + 10, (W + dw) / 2 + 10, (H + dh) / 2 + 10, sh0);
            c.drawBitmap(src, null, new android.graphics.RectF((W - dw) / 2, (H - dh) / 2, (W + dw) / 2, (H + dh) / 2), pf);
            return out;
        } catch (Throwable e) { return null; }
    }

    /** Larghezza (px) della fascia libera ai lati della foto attuale: 0 se la foto riempie lo schermo. */
    private int band = 0;

    /**
     * Dove mettere il riquadro: se la foto ha fasce libere ai lati (verticali o "quadrate"), al centro di una fascia,
     * fuori dalla foto; altrimenti in un angolo, mai al centro. Si sposta ogni 2 minuti (niente segni sullo schermo).
     */
    private void placeBox() {
        if (box == null) return;
        int minute = Calendar.getInstance().get(Calendar.MINUTE);
        int bw = box.getWidth() > 0 ? box.getWidth() : dp(240);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) box.getLayoutParams();
        if (band >= bw + dp(16)) {
            boolean left = (minute / 2) % 2 == 0;
            lp.gravity = (left ? Gravity.START : Gravity.END) | Gravity.CENTER_VERTICAL;
            int mx = Math.max(dp(8), (band - bw) / 2);
            lp.setMargins(left ? mx : 0, 0, left ? 0 : mx, 0);
        } else {
            int[] g = {Gravity.BOTTOM | Gravity.START, Gravity.BOTTOM | Gravity.END, Gravity.TOP | Gravity.END, Gravity.TOP | Gravity.START};
            pos = (minute / 2) % g.length;
            lp.gravity = g[pos];
            int m = dp(24);
            lp.setMargins(m, m, m, m);
        }
        box.setLayoutParams(lp);
    }

    public ScreensaverScreen(MainActivity a) { super(a); }

    /** Stile scelto in Impostazioni: "classic" (questo) o "clock" (🌌 Orologio con le nuvole colorate). */
    static String style() { return Prefs.str("saverStyle", "classic"); }
    static ScreensaverScreen create(MainActivity a) { String st = style(); return "clock".equals(st) ? new ClockSaverScreen(a) : "photos".equals(st) && !Privacy.guest() ? new PhotoShowScreen(a) : new ScreensaverScreen(a); }

    @Override
    protected View build() {
        root = new FrameLayout(a);
        root.setBackgroundColor(0xFF000000);
        String b = bg();
        if ("album".equals(b)) {
            for (int i = 0; i < 2; i++) {
                android.widget.ImageView iv = new android.widget.ImageView(a);
                iv.setScaleType("fit".equals(Prefs.str("saverFit", "fill")) ? android.widget.ImageView.ScaleType.FIT_CENTER : android.widget.ImageView.ScaleType.CENTER_CROP);
                iv.setAlpha(0f);
                slides[i] = iv;
                root.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            }
            View shade = new View(a);
            shade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x00000000, 0x00000000, 0x88000000}));
            root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
            albumLabel = Ui.bold(a, "", 18, 0xEEFFFFFF);
            albumLabel.setShadowLayer(dp(6), 0, dp(2), 0xCC000000);
            albumLabel.setVisibility(View.GONE);
            FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL);
            alp.setMargins(0, dp(22), 0, 0);
            root.addView(albumLabel, alp);
            Backend.api("/api/album", 10 * 60_000, (o, s2) -> {
                org.json.JSONArray ps = o != null ? o.optJSONArray("photos") : null;
                photos.clear();
                labels.clear();
                for (int i = 0; ps != null && i < ps.length(); i++) {
                    org.json.JSONObject p = ps.optJSONObject(i);
                    photos.add(p.optString("id"));
                    String al = p.optString("album", ""), cp = p.optString("cap", "");
                    if (!al.isEmpty() && !"casa".equals(p.optString("alb"))) labels.put(p.optString("id"), "📷 " + al + (cp.isEmpty() ? "" : " · " + cp));
                    else if (!cp.isEmpty()) labels.put(p.optString("id"), cp);
                }
                java.util.Collections.shuffle(photos);
                nextSlide();
            });
        } else if (!"black".equals(b)) {
            Wallpaper w = "photo".equals(b) ? new Wallpaper(a, Wallpaper.PHOTO) : new Wallpaper(a);
            root.addView(w, new FrameLayout.LayoutParams(-1, -1));
            View shade = new View(a);
            shade.setBackgroundColor(0x55000000);
            root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        }
        box = Ui.col(a);
        box.setPadding(dp(14), dp(9), dp(14), dp(10)); // metà di prima: disturba meno le foto
        box.setBackground(Ui.round(0x38000000, dp(14))); // più trasparente: la foto si vede attraverso
        clock = Ui.light(a, "", 50, 0xFFFFFFFF);
        date = Ui.text(a, "", 13, 0xFFE0E4EA);
        weather = Ui.bold(a, "", 12, 0xFFFFFFFF);
        weather.setPadding(0, dp(5), 0, 0);
        air = Ui.text(a, "", 11, 0xFFE0E4EA);
        air.setPadding(0, dp(3), 0, 0);
        alert = Ui.bold(a, "", 11, Ui.YELLOW);
        alert.setPadding(0, dp(3), 0, 0);
        alert.setVisibility(View.GONE);
        agenda = Ui.text(a, "", 11, 0xFFD0D6DE);
        agenda.setPadding(0, dp(5), 0, 0);
        box.addView(clock);
        box.addView(date);
        box.addView(weather);
        box.addView(air);
        box.addView(alert);
        box.addView(agenda);
        root.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START));
        // ombra morbida sulle scritte (leggibili anche su foto chiare) e, dopo 10 secondi, una leggera sfumata
        for (TextView tv : new TextView[]{clock, date, weather, air, alert, agenda}) tv.setShadowLayer(dp(5), 0, dp(1), 0xE6000000);
        box.postDelayed(() -> { if (box != null) box.animate().alpha(0.82f).setDuration(4000).start(); }, 10_000);
        dim = new View(a);
        dim.setBackgroundColor(0xFF000000);
        dim.setAlpha(0f);
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        root.setFocusable(true);
        return root;
    }

    @Override public View firstFocus() { return root; }

    @Override
    public void onHide() {
        super.onHide();
        if (root != null) root.removeCallbacks(slideTimer);
        for (android.widget.ImageView iv : slides) if (iv != null) iv.setImageDrawable(null);
    }

    @Override
    public void tick() {
        Calendar c = Calendar.getInstance();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.ITALY).format(c.getTime()));
        String d = new SimpleDateFormat("EEEE d MMMM", Locale.ITALY).format(c.getTime());
        date.setText(d.substring(0, 1).toUpperCase(Locale.ITALY) + d.substring(1));
        int h = c.get(Calendar.HOUR_OF_DAY);
        boolean night = Prefs.bool("saverNight", true) && (h >= 23 || h < 7);
        dim.setAlpha(night ? 0.55f : 0f);
        weather.setVisibility(Prefs.bool("saverWeather", true) && !night ? View.VISIBLE : View.GONE);
        air.setVisibility(Prefs.bool("saverAir", true) && !night && air.length() > 0 ? View.VISIBLE : View.GONE);
        alert.setVisibility(Prefs.bool("saverWeather", true) && alert.length() > 0 ? View.VISIBLE : View.GONE);
        agenda.setVisibility(Prefs.bool("saverAgenda", true) && !night && !Privacy.guest() ? View.VISIBLE : View.GONE); // agenda di casa: mai agli ospiti
        placeBox();
        refresh();
    }

    private long loadedAt;

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Net.cached("weather", Weather.url(), null, 15 * 60_000, (body, fresh, saved) -> {
            Weather w = Weather.parse(body);
            if (w == null) return;
            String t = Weather.icon(w.curCode, w.isDay) + "  " + Math.round(w.curTemp) + "°  " + Weather.desc(w.curCode);
            if (!w.days.isEmpty()) {
                Calendar now = Calendar.getInstance();
                String today = String.format(Locale.ROOT, "%04d-%02d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
                for (Weather.Day d : w.days) if (d.date.equals(today)) { t += "   ↑" + Math.round(d.max) + "° ↓" + Math.round(d.min) + "°" + (d.prob >= 40 ? "  ☔ " + Math.round(d.prob) + "%" : ""); break; }
            }
            weather.setText(t);
        });
        Backend.api("/api/calendar", 30 * 60_000, (o, s) -> { if (o != null) agenda.setText(agenda(o)); });
        // qualità dell'aria e pollini di adesso (graminacee e ulivo in evidenza)
        String aq = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=" + Config.LAT + "&longitude=" + Config.LON
                + "&current=european_aqi,pm10,grass_pollen,olive_pollen,birch_pollen,alder_pollen,ragweed_pollen,mugwort_pollen&timezone=Europe%2FRome";
        Net.cached("air", aq, null, 20 * 60_000, (body, fresh, saved) -> {
            try {
                JSONObject c = new JSONObject(body).getJSONObject("current");
                int aqi = (int) Math.round(c.optDouble("european_aqi"));
                String q = aqi <= 20 ? "buona" : aqi <= 40 ? "discreta" : aqi <= 60 ? "moderata" : aqi <= 80 ? "scadente" : aqi <= 100 ? "molto scadente" : "pessima";
                StringBuilder sb = new StringBuilder("🍃 Aria " + q + " (AQI " + aqi + ")");
                double gr = num(c, "grass_pollen"), ol = num(c, "olive_pollen");
                double other = Math.max(Math.max(num(c, "birch_pollen"), num(c, "alder_pollen")), Math.max(num(c, "ragweed_pollen"), num(c, "mugwort_pollen")));
                if (gr >= 10 || ol >= 10) sb.append("\n🌾 In fiore: ").append(gr >= 10 ? "graminacee " + level(gr, 50, 150) : "").append(gr >= 10 && ol >= 10 ? " · " : "").append(ol >= 10 ? "ulivo " + level(ol, 50, 200) : "");
                else sb.append("  ·  🌾 Graminacee e ulivo: niente");
                if (other >= 10) sb.append("  ·  altri pollini ").append(level(other, 50, 100));
                air.setText(sb);
                air.setTextColor(aqi > 60 || gr >= 50 || ol >= 50 ? Ui.ORANGE : 0xFFE0E4EA);
            } catch (Exception ignored) { }
        });
        // allerte meteo (Protezione civile / MeteoAlarm, dal backend)
        Backend.state((o, s) -> {
            JSONObject al = o != null ? o.optJSONObject("alerts") : null;
            org.json.JSONArray items = al != null ? al.optJSONArray("items") : null;
            if (items == null || items.length() == 0) { alert.setText(""); return; }
            JSONObject it = items.optJSONObject(0);
            String lv = it.optString("level", "yellow");
            alert.setText("⚠️ Allerta " + (lv.equals("red") ? "rossa" : lv.equals("orange") ? "arancione" : "gialla") + ": " + it.optString("event") + (items.length() > 1 ? " (+" + (items.length() - 1) + ")" : ""));
            alert.setTextColor(lv.equals("red") ? Ui.RED : lv.equals("orange") ? Ui.ORANGE : Ui.YELLOW);
        });
    }

    private static double num(JSONObject c, String k) { double v = c.optDouble(k, 0); return Double.isNaN(v) ? 0 : v; }

    private static String level(double v, int mid, int high) { return v >= high ? "alto" : v >= mid ? "medio" : "basso"; }

    /** I prossimi 4 impegni entro 7 giorni: compleanni, eventi, turni di oggi e domani, scadenze vicine. */
    static String agenda(JSONObject o) {
        List<String[]> out = new ArrayList<>();
        Calendar c = Calendar.getInstance();
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        for (int i = 0; i < 7; i++) {
            String day = iso.format(c.getTime());
            String md = day.substring(5);
            String when = i == 0 ? "Oggi" : i == 1 ? "Domani" : new SimpleDateFormat("EEE d", Locale.ITALY).format(c.getTime());
            JSONArray b = o.optJSONArray("birthdays");
            for (int k = 0; b != null && k < b.length(); k++) {
                JSONObject x = b.optJSONObject(k);
                if (!md.equals(x.optString("md"))) continue;
                int y = x.optInt("year");
                boolean ann = "anniversary".equals(x.optString("kind"));
                out.add(new String[]{day, when + " · " + (ann ? "💍 " : "🎂 ") + x.optString("name") + (y > 0 ? " (" + (c.get(Calendar.YEAR) - y) + ")" : "")});
            }
            JSONArray e = o.optJSONArray("events");
            for (int k = 0; e != null && k < e.length(); k++) if (day.equals(e.optJSONObject(k).optString("date"))) out.add(new String[]{day, when + " · " + e.optJSONObject(k).optString("title")});
            JSONObject sh = o.optJSONObject("shifts");
            JSONObject days = sh != null ? sh.optJSONObject("days") : null;
            if (i < 2 && days != null && !days.optString(day).isEmpty()) out.add(new String[]{day, when + " · 👩‍⚕️ " + sh.optString("who", "Giulia") + " " + days.optString(day)});
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        JSONArray dl = o.optJSONArray("deadlines");
        for (int k = 0; dl != null && k < dl.length(); k++) {
            JSONObject x = dl.optJSONObject(k);
            int days = x.optInt("days", 999);
            if (days >= 0 && days <= 14) out.add(new String[]{x.optString("next"), "⏰ " + x.optString("title") + (days == 0 ? " · oggi" : " · tra " + days + " giorni")});
        }
        java.util.Collections.sort(out, (p, q) -> p[0].compareTo(q[0]));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(4, out.size()); i++) sb.append(i > 0 ? "\n" : "").append(out.get(i)[1]);
        return sb.toString();
    }
}
