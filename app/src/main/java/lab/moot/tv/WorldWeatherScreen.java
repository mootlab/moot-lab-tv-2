package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Meteo delle altre località: le nostre, il mondo (con ora locale) e un capoluogo per ogni regione italiana. */
public class WorldWeatherScreen extends Screen {

    private static final Object[][] PLACES = {
            // nome, lat, lon, sezione
            {"Verona", 45.438, 10.992, 0}, {"Lucca", 43.843, 10.505, 0}, {"San Giorgio (Lessinia)", 45.647, 11.050, 0},
            {"Bosco Chiesanuova", 45.620, 11.031, 0}, {"Livigno", 46.538, 10.136, 0},
            {"New York", 40.713, -74.006, 1}, {"Boston", 42.360, -71.059, 1}, {"Londra", 51.507, -0.128, 1},
            {"Berlino", 52.520, 13.405, 1}, {"Sydney", -33.869, 151.209, 1},
            {"Valle d'Aosta · Aosta", 45.737, 7.320, 2}, {"Piemonte · Torino", 45.070, 7.687, 2}, {"Liguria · Genova", 44.407, 8.934, 2},
            {"Lombardia · Milano", 45.464, 9.190, 2}, {"Trentino-AA · Trento", 46.068, 11.121, 2}, {"Veneto · Venezia", 45.441, 12.316, 2},
            {"Friuli VG · Trieste", 45.650, 13.777, 2}, {"Emilia-R. · Bologna", 44.494, 11.343, 2}, {"Toscana · Firenze", 43.770, 11.256, 2},
            {"Umbria · Perugia", 43.111, 12.389, 2}, {"Marche · Ancona", 43.617, 13.519, 2}, {"Lazio · Roma", 41.903, 12.496, 2},
            {"Abruzzo · L'Aquila", 42.350, 13.399, 2}, {"Molise · Campobasso", 41.561, 14.668, 2}, {"Campania · Napoli", 40.852, 14.268, 2},
            {"Puglia · Bari", 41.117, 16.872, 2}, {"Basilicata · Potenza", 40.640, 15.806, 2}, {"Calabria · Catanzaro", 38.910, 16.587, 2},
            {"Sicilia · Palermo", 38.116, 13.361, 2}, {"Sardegna · Cagliari", 39.224, 9.121, 2},
    };
    private static final String[] SECTIONS = {"📍 Le nostre località", "🌍 Nel mondo", "🇮🇹 Regioni italiane"};

    private LinearLayout body;
    private long loadedAt;
    private View first;

    public WorldWeatherScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Meteo nel mondo", "Le nostre località, le città del mondo con l'ora locale, un capoluogo per regione", 0xFF4FA3FF));
        body = Ui.col(a);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(body);
        main.addView(sv, Ui.weightV(1));
        body.addView(empty("Carico il meteo…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        StringBuilder la = new StringBuilder(), lo = new StringBuilder();
        for (int i = 0; i < PLACES.length; i++) {
            if (i > 0) { la.append(','); lo.append(','); }
            la.append(PLACES[i][1]); lo.append(PLACES[i][2]);
        }
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + la + "&longitude=" + lo
                + "&current=temperature_2m,weather_code,is_day,wind_speed_10m&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=3";
        Net.POOL.execute(() -> {
            String body = Net.sync("world-weather", url, null, 15 * 60_000L);
            Net.MAIN.post(() -> render(body));
        });
    }

    private void render(String json) {
        body.removeAllViews();
        first = null;
        JSONArray arr = null;
        try { arr = new JSONArray(json); } catch (Exception e) { /* una sola località restituisce un oggetto */ }
        if (arr == null) { body.addView(empty("Meteo non disponibile ora")); return; }
        setUpdated(System.currentTimeMillis(), true);
        for (int s = 0; s < SECTIONS.length; s++) {
            body.addView(SportViews.section(a, SECTIONS[s]));
            LinearLayout row = null;
            int n = 0;
            for (int i = 0; i < PLACES.length; i++) {
                if ((int) PLACES[i][3] != s) continue;
                if (n % 5 == 0) {
                    row = Ui.row(a);
                    LinearLayout.LayoutParams rp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rp.setMargins(0, 0, 0, dp(8));
                    body.addView(row, rp);
                }
                JSONObject o = arr.optJSONObject(i);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                cp.setMargins(0, 0, n % 5 == 4 ? 0 : dp(8), 0);
                row.addView(card((String) PLACES[i][0], o, s == 1), cp);
                n++;
            }
            while (row != null && n % 5 != 0) { row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1)); n++; }
        }
    }

    private View card(String name, JSONObject o, boolean world) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.focusable(c, 12, Ui.SURFACE);
        if (first == null) first = c;
        c.addView(Ui.oneLine(Ui.bold(a, name, 12, Ui.TEXT)));
        if (o == null) { c.addView(Ui.text(a, "non disponibile", 10, Ui.FAINT)); return c; }
        JSONObject cur = o.optJSONObject("current");
        JSONObject d = o.optJSONObject("daily");
        if (world) {
            Calendar lc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            lc.add(Calendar.SECOND, o.optInt("utc_offset_seconds"));
            c.addView(Ui.text(a, String.format(Locale.ROOT, "🕒 %02d:%02d ora locale", lc.get(Calendar.HOUR_OF_DAY), lc.get(Calendar.MINUTE)), 10, Ui.MUTED));
        }
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        int code = cur != null ? cur.optInt("weather_code") : 0;
        top.addView(Ui.text(a, Weather.icon(code, cur == null || cur.optInt("is_day", 1) == 1), 24, Ui.TEXT));
        top.addView(Ui.space(a, 6, 1));
        top.addView(Ui.light(a, cur != null ? Math.round(cur.optDouble("temperature_2m")) + "°" : "–", 26, Ui.TEXT));
        c.addView(top);
        c.addView(Ui.oneLine(Ui.text(a, Weather.desc(code), 10, Ui.MUTED)));
        if (d != null) {
            JSONArray mx = d.optJSONArray("temperature_2m_max"), mn = d.optJSONArray("temperature_2m_min"), pr = d.optJSONArray("precipitation_probability_max"), wc = d.optJSONArray("weather_code");
            String[] lab = {"Oggi", "Domani"};
            for (int i = 0; i < 2 && mx != null && i < mx.length(); i++) {
                TextView t = Ui.oneLine(Ui.text(a, lab[i] + "  " + Weather.icon(wc != null ? wc.optInt(i) : 0, true) + " " + Math.round(mn.optDouble(i)) + "° / " + Math.round(mx.optDouble(i)) + "°"
                        + (pr != null && pr.optInt(i) >= 30 ? "  💧" + pr.optInt(i) + "%" : ""), 10, i == 0 ? Ui.TEXT : Ui.MUTED));
                c.addView(t);
            }
        }
        return c;
    }
}
