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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Terremoti nel mondo (USGS): mappa con i sismi della settimana sopra magnitudo 4.5 e i più significativi del mese,
 * con scala spiegata e l'allerta danni PAGER (verde → rosso) per capire se hanno fatto danni gravi.
 */
public class WorldQuakeScreen extends Screen {

    private WorldMapView map;
    private LinearLayout list, detail;
    private View first;
    private long loadedAt;

    public WorldQuakeScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🌍 Terremoti nel mondo", "USGS · settimana sopra magnitudo 4.5 e i più importanti del mese · colore = danni stimati", 0xFFFF8A3D));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.col(a);
        map = new WorldMapView(a);
        map.setBackground(Ui.round(0xFF10141B, dp(12)));
        left.addView(map, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));
        left.addView(Ui.space(a, 1, 8));
        detail = Ui.panel(a);
        left.addView(detail, Ui.weightV(1));
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.6f));
        cols.addView(Ui.space(a, 12, 1));
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFocusable(false);
        list = Ui.col(a);
        sv.addView(list);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Carico i terremoti nel mondo…"));
        legend();
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    static String scale(double m) {
        if (m < 4) return "Lieve: avvertito appena, niente danni";
        if (m < 5) return "Leggero: avvertito da tutti, danni rari";
        if (m < 6) return "Moderato: danni a edifici fragili vicino all'epicentro";
        if (m < 7) return "Forte: danni seri nel raggio di decine di km";
        if (m < 8) return "Molto forte: danni gravi su vaste aree";
        return "Enorme: devastante, possibile tsunami";
    }

    static int alertColor(String al, double m) {
        switch (al) {
            case "red": return 0xFFE74C3C;
            case "orange": return 0xFFF39C12;
            case "yellow": return 0xFFF5C542;
            case "green": return 0xFF2ECC71;
            default: return m >= 7 ? 0xFFE74C3C : m >= 6 ? 0xFFF39C12 : m >= 5 ? 0xFFF5C542 : 0xFF8FA3B8;
        }
    }

    static String alertText(String al) {
        switch (al) {
            case "red": return "🔴 Allerta ROSSA: danni gravi e molte vittime probabili";
            case "orange": return "🟠 Allerta ARANCIONE: danni importanti e vittime possibili";
            case "yellow": return "🟡 Allerta GIALLA: alcuni danni e feriti possibili";
            case "green": return "🟢 Allerta VERDE: danni e vittime improbabili";
            default: return "Stima danni non ancora disponibile (o in mare aperto)";
        }
    }

    private void legend() {
        detail.removeAllViews();
        detail.addView(Ui.bold(a, "Come leggere la scala", 14, Ui.TEXT));
        for (double m : new double[]{4.5, 5.5, 6.5, 7.5, 8.5}) detail.addView(Ui.text(a, String.format(Locale.ITALY, "M %.0f–%.0f · ", m - 0.5, m + 0.5) + scale(m), 12, Ui.MUTED));
        detail.addView(Ui.text(a, "Ogni punto in più di magnitudo = circa 32 volte più energia.", 11, Ui.FAINT));
    }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Net.POOL.execute(() -> {
            String w = Net.sync("usgs-week", "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/4.5_week.geojson", null, 10 * 60_000);
            String s = Net.sync("usgs-sig", "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/significant_month.geojson", null, 10 * 60_000);
            Net.MAIN.post(() -> render(w, s));
        });
    }

    private void render(String week, String sig) {
        List<JSONObject> all = new ArrayList<>();
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (String body : new String[]{sig, week}) {
            try {
                JSONArray f = new JSONObject(body).optJSONArray("features");
                for (int i = 0; f != null && i < f.length(); i++) { JSONObject x = f.optJSONObject(i); if (ids.add(x.optString("id"))) all.add(x); }
            } catch (Exception ignored) { }
        }
        list.removeAllViews();
        first = null;
        if (all.isEmpty()) { list.addView(empty("USGS non risponde, riprovo tra poco.")); return; }
        setUpdated(System.currentTimeMillis(), true);
        // ordine: prima per allerta/potenza, poi per data
        java.util.Collections.sort(all, (p, q) -> {
            JSONObject a1 = p.optJSONObject("properties"), b1 = q.optJSONObject("properties");
            return Double.compare(b1.optInt("sig") + b1.optDouble("mag") * 10, a1.optInt("sig") + a1.optDouble("mag") * 10);
        });
        List<WorldMapView.Dot> dots = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            JSONObject x = all.get(i), pr = x.optJSONObject("properties");
            JSONArray c = x.optJSONObject("geometry").optJSONArray("coordinates");
            dots.add(new WorldMapView.Dot(c.optDouble(1), c.optDouble(0), pr.optDouble("mag"), alertColor(pr.optString("alert"), pr.optDouble("mag"))));
        }
        map.setDots(dots);
        int n = 0;
        for (JSONObject x : all) {
            if (n++ >= 40) break;
            JSONObject pr = x.optJSONObject("properties");
            JSONArray c = x.optJSONObject("geometry").optJSONArray("coordinates");
            double m = pr.optDouble("mag");
            String al = pr.optString("alert", "");
            if ("null".equals(al)) al = "";
            int col = alertColor(al, m);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(10), dp(7), dp(10), dp(7));
            Ui.focusable(r, 10, Ui.SURFACE);
            TextView mag = Ui.bold(a, String.format(Locale.ITALY, "%.1f", m), 20, col);
            r.addView(mag, new LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, pr.optString("place"), 13, Ui.TEXT)));
            t.addView(Ui.oneLine(Ui.text(a, Rss.ago(pr.optLong("time")) + (pr.optInt("tsunami") == 1 ? " · 🌊 tsunami" : "") + (al.isEmpty() ? "" : " · allerta " + it(al)), 11, Ui.MUTED)));
            r.addView(t, Ui.weightW(1));
            final String alf = al;
            final WorldMapView.Dot dot = new WorldMapView.Dot(c.optDouble(1), c.optDouble(0), m, col);
            r.setOnFocusChangeListener((v, has) -> { if (has) { map.select(dot); show(pr, c, alf); } });
            r.setOnClickListener(v -> a.open(new WebScreen(a, "USGS", pr.optString("url"))));
            list.addView(r);
            list.addView(Ui.space(a, 1, 6));
            if (first == null) first = r;
        }
    }

    private static String it(String al) { return al.equals("red") ? "rossa" : al.equals("orange") ? "arancione" : al.equals("yellow") ? "gialla" : "verde"; }

    private void show(JSONObject pr, JSONArray c, String al) {
        detail.removeAllViews();
        double m = pr.optDouble("mag");
        detail.addView(Ui.bold(a, String.format(Locale.ITALY, "M %.1f · ", m) + pr.optString("place"), 16, Ui.TEXT));
        detail.addView(Ui.text(a, new java.text.SimpleDateFormat("EEEE d MMMM, HH:mm", Locale.ITALY).format(new java.util.Date(pr.optLong("time"))) + " (ora italiana) · profondità " + Math.round(c.optDouble(2)) + " km", 12, Ui.MUTED));
        detail.addView(Ui.bold(a, scale(m), 13, Ui.TEXT));
        detail.addView(Ui.bold(a, alertText(al), 13, alertColor(al, m)));
        String extra = (pr.optInt("felt") > 0 ? pr.optInt("felt") + " persone l'hanno segnalato · " : "")
                + (pr.optDouble("mmi", 0) > 0 ? String.format(Locale.ITALY, "intensità stimata %.0f/12 Mercalli · ", pr.optDouble("mmi")) : "")
                + (pr.optInt("tsunami") == 1 ? "possibile tsunami, segui le autorità locali" : "");
        if (!extra.isEmpty()) detail.addView(Ui.text(a, extra, 12, Ui.MUTED));
        detail.addView(Ui.text(a, c.optDouble(2) < 70 ? "Superficiale: in superficie si sente di più." : "Profondo: in superficie arriva più attenuato.", 11, Ui.FAINT));
    }
}
