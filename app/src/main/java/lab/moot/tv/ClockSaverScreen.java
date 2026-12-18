package lab.moot.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * 🌌 Salvaschermo "Orologio": nuvole colorate che si muovono piano, data, ora grande con cifre sottili,
 * meteo di adesso a casa (icona vera, gradi, massima e minima) e in basso i prezzi crypto.
 * Il colore segue l'ora e il tempo (alba e tramonto caldi, notte scura, pioggia grigio-blu).
 * Si sceglie in ⚙️ Impostazioni → Salvaschermo → Stile; all'inizio resta quello classico.
 */
public class ClockSaverScreen extends ScreensaverScreen {

    private FrameLayout root;
    private LinearLayout box;
    private TextView date, clock, weather, crypto, alert;
    private View dim;
    private Aurora aurora;
    private long loaded;

    public ClockSaverScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        root = new FrameLayout(a);
        root.setBackgroundColor(0xFF0A0B2E);
        aurora = new Aurora(a);
        root.addView(aurora, new FrameLayout.LayoutParams(-1, -1));
        box = Ui.col(a);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        date = Ui.bold(a, "", 24, 0xFFFFFFFF);
        clock = Ui.light(a, "", 150, 0xFFFFFFFF);
        clock.setIncludeFontPadding(false);
        weather = Ui.bold(a, "", 22, 0xFFFFFFFF);
        alert = Ui.bold(a, "", 18, Ui.YELLOW);
        alert.setVisibility(View.GONE);
        for (TextView t : new TextView[]{date, clock, weather, alert}) { t.setGravity(Gravity.CENTER); t.setShadowLayer(dp(6), 0, dp(1), 0x66000000); }
        box.addView(date);
        box.addView(clock);
        box.addView(weather);
        box.addView(alert);
        root.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        crypto = Ui.bold(a, "", 16, 0xFFFFFFFF);
        crypto.setShadowLayer(dp(4), 0, dp(1), 0x66000000);
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        cp.bottomMargin = dp(36);
        root.addView(crypto, cp);
        dim = new View(a);
        dim.setBackgroundColor(0xFF000000);
        dim.setAlpha(0f);
        root.addView(dim, new FrameLayout.LayoutParams(-1, -1));
        root.setFocusable(true);
        return root;
    }

    @Override public View firstFocus() { return root; }

    @Override
    public void onHide() { super.onHide(); if (aurora != null) aurora.stop(); }

    @Override
    public void tick() {
        Calendar c = Calendar.getInstance();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.ITALY).format(c.getTime()));
        date.setText(new SimpleDateFormat("EEEE d MMMM", Locale.ITALY).format(c.getTime()));
        int h = c.get(Calendar.HOUR_OF_DAY);
        boolean night = Prefs.bool("saverNight", true) && (h >= 23 || h < 7);
        dim.setAlpha(night ? 0.45f : 0f);
        // l'orologio si sposta di pochissimo ogni minuto: niente segni sullo schermo
        int m = c.get(Calendar.MINUTE);
        box.setTranslationX((float) Math.sin(m * 0.7) * dp(18));
        box.setTranslationY((float) Math.cos(m * 0.9) * dp(14));
        aurora.mood(h, c.get(Calendar.MONTH) + 1, code, day);
        refresh();
    }

    private int code = 0;
    private boolean day = true;

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loaded < 10 * 60_000) return;
        loaded = System.currentTimeMillis();
        Net.cached("weather", Weather.url(), null, 15 * 60_000, (body, fresh, saved) -> {
            Weather w = Weather.parse(body);
            if (w == null) return;
            code = w.curCode; day = w.isDay;
            String t = Weather.icon(w.curCode, w.isDay) + "  " + Math.round(w.curTemp) + "°";
            Calendar now = Calendar.getInstance();
            String today = String.format(Locale.ROOT, "%04d-%02d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
            for (Weather.Day d : w.days) if (d.date.equals(today)) { t += "    Max " + Math.round(d.max) + "°   Min " + Math.round(d.min) + "°"; break; }
            weather.setText(t);
        });
        String url = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,solana&vs_currencies=eur";
        java.util.Map<String, String> hd = null;
        if (!Config.COINGECKO_DEMO_KEY.isEmpty()) { hd = new java.util.HashMap<>(); hd.put("x-cg-demo-api-key", Config.COINGECKO_DEMO_KEY); }
        Net.cached("crypto3", url, hd, 10 * 60_000, (body, fresh, saved) -> {
            try {
                JSONObject o = new JSONObject(body);
                crypto.setText("₿ " + k(o.getJSONObject("bitcoin").optDouble("eur")) + "      Ξ " + k(o.getJSONObject("ethereum").optDouble("eur")) + "      ◎ " + k(o.getJSONObject("solana").optDouble("eur")));
            } catch (Exception ignored) { }
        });
        // solo gli avvisi di sicurezza (allerte meteo): niente cose private
        Backend.state((o, s) -> {
            JSONObject al = o != null ? o.optJSONObject("alerts") : null;
            org.json.JSONArray items = al != null ? al.optJSONArray("items") : null;
            if (items == null || items.length() == 0) { alert.setVisibility(View.GONE); return; }
            JSONObject it = items.optJSONObject(0);
            String lv = it.optString("level", "yellow");
            alert.setText("⚠️ Allerta " + (lv.equals("red") ? "rossa" : lv.equals("orange") ? "arancione" : "gialla") + ": " + it.optString("event"));
            alert.setTextColor(lv.equals("red") ? Ui.RED : lv.equals("orange") ? Ui.ORANGE : Ui.YELLOW);
            alert.setVisibility(View.VISIBLE);
        });
    }

    private static String k(double v) {
        if (Double.isNaN(v)) return "–";
        return v >= 1000 ? String.format(Locale.ITALY, "%.1fk", v / 1000).replace(",0k", "k") : String.format(Locale.ITALY, "%.2f", v);
    }

    /** Nuvole di colore morbide: disegnate in piccolo e ingrandite (sfocate "gratis"), circa 12 fotogrammi al secondo. */
    static final class Aurora extends View {
        private final Bitmap small = Bitmap.createBitmap(192, 108, Bitmap.Config.ARGB_8888);
        private final Canvas sc = new Canvas(small);
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), up = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Rect src = new Rect(0, 0, 192, 108), dst = new Rect();
        private int base = 0xFF2A2FD8;
        private int[] blobs = {0xFF4B3BFF, 0xFF1E40C8, 0xFF6A3DF0, 0xFF3355FF};
        private boolean running = true;

        Aurora(Context c) { super(c); }

        void stop() { running = false; }

        void mood(int h, int month, int code, boolean isDay) {
            int sunset = month <= 2 || month >= 11 ? 17 : month <= 4 || month >= 9 ? 19 : 20;
            int sunrise = month <= 2 || month >= 11 ? 7 : month <= 4 || month >= 9 ? 6 : 5;
            boolean wet = code == 3 || code == 45 || code == 48 || code >= 51;
            if (h >= sunset + 2 || h < sunrise) { base = 0xFF0A0B2E; blobs = new int[]{0xFF2A1F7A, 0xFF1B2F8A, 0xFF3A1460, 0xFF162466}; }
            else if (h == sunrise || h == sunset || h == sunset + 1) { base = 0xFF3A2A8A; blobs = new int[]{0xFFE0607E, 0xFFF39A5A, 0xFF6C3BD1, 0xFFB04C9E}; }
            else if (wet) { base = 0xFF2B3A67; blobs = new int[]{0xFF3E4F86, 0xFF52618F, 0xFF2D3D73, 0xFF46598F}; }
            else { base = 0xFF2A2FD8; blobs = new int[]{0xFF4B3BFF, 0xFF1E40C8, 0xFF6A3DF0, 0xFF3355FF}; }
        }

        @Override
        protected void onDraw(Canvas c) {
            double t = System.currentTimeMillis() / 9000.0;
            sc.drawColor(base);
            for (int i = 0; i < blobs.length; i++) {
                float x = (float) (96 + 80 * Math.sin(t * (0.7 + i * 0.23) + i * 1.7));
                float y = (float) (54 + 44 * Math.cos(t * (0.5 + i * 0.19) + i * 2.3));
                float r = 70 + 18 * (float) Math.sin(t + i);
                p.setShader(new RadialGradient(x, y, r, blobs[i], blobs[i] & 0x00FFFFFF, Shader.TileMode.CLAMP));
                sc.drawCircle(x, y, r, p);
            }
            dst.set(0, 0, getWidth(), getHeight());
            c.drawBitmap(small, src, dst, up);
            if (running && isAttachedToWindow()) postInvalidateDelayed(80);
        }
    }
}
