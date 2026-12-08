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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Tsunami, alluvioni e cicloni: mappa del mondo con gli allarmi GDACS (ONU/UE) e i terremoti USGS che possono dare tsunami,
 * gli ultimi avvisi del centro tsunami del Pacifico (NOAA) e le notizie su fiumi in piena e alluvioni in Italia.
 */
public class WaterHazardScreen extends Screen {

    private static final int SEA = 0xFF38BDF8;
    private WorldMapView map;
    private LinearLayout detail, world, italy;
    private View first;
    private long loadedAt;

    public WaterHazardScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🌊 Tsunami e alluvioni", "Allarmi nel mondo (GDACS, NOAA, USGS) · fiumi in piena e alluvioni in Italia", SEA));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));

        LinearLayout left = Ui.col(a);
        map = new WorldMapView(a);
        map.setBackground(Ui.round(0xFF0E1620, dp(12)));
        left.addView(map, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(280)));
        left.addView(Ui.space(a, 1, 8));
        detail = Ui.panel(a);
        left.addView(detail, Ui.weightV(1));
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.45f));
        cols.addView(Ui.space(a, 10, 1));

        ScrollView s1 = new ScrollView(a);
        s1.setFocusable(false);
        world = Ui.col(a);
        s1.addView(world);
        cols.addView(s1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        cols.addView(Ui.space(a, 10, 1));
        ScrollView s2 = new ScrollView(a);
        s2.setFocusable(false);
        italy = Ui.col(a);
        s2.addView(italy);
        cols.addView(s2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.95f));

        world.addView(empty("Carico gli allarmi nel mondo…"));
        legend();
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 15 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        Calendar c = Calendar.getInstance();
        String to = f.format(c.getTime());
        c.add(Calendar.DAY_OF_MONTH, -10);
        String from = f.format(c.getTime());
        final String gdacs = "https://www.gdacs.org/gdacsapi/api/events/geteventlist/SEARCH?eventlist=FL;TC;EQ&alertlevel=green;orange;red&fromdate=" + from + "&todate=" + to;
        Net.POOL.execute(() -> {
            String g = Net.sync("gdacs", gdacs, null, 15 * 60_000);
            String u = Net.sync("usgs-week", "https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/4.5_week.geojson", null, 10 * 60_000);
            String p = Net.sync("ptwc", "https://www.tsunami.gov/events/xml/PHEBAtom.xml", null, 15 * 60_000);
            Net.MAIN.post(() -> renderWorld(g, u, p));
        });
        Backend.api("/api/news?topic=" + Net.enc("Allerta: alluvioni e fiumi"), 30 * 60_000, (o, s) -> renderItaly(NewsScreen.fromJson(o)));
    }

    // ------------------------------------------------------------------ mondo

    private static final class Ev { String type, name, text, alert, link, when; double lat, lon; long t; int score; }

    private void renderWorld(String gdacs, String usgs, String ptwc) {
        List<Ev> evs = new ArrayList<>();
        // terremoti con possibile tsunami (USGS)
        try {
            JSONArray fs = new JSONObject(usgs).getJSONArray("features");
            for (int i = 0; i < fs.length(); i++) {
                JSONObject x = fs.getJSONObject(i), pr = x.getJSONObject("properties");
                if (pr.optInt("tsunami") != 1) continue;
                JSONArray co = x.getJSONObject("geometry").getJSONArray("coordinates");
                Ev e = new Ev();
                e.type = "TS"; e.lat = co.optDouble(1); e.lon = co.optDouble(0); e.t = pr.optLong("time");
                e.name = String.format(Locale.ITALY, "Terremoto M %.1f · %s", pr.optDouble("mag"), pr.optString("place"));
                e.text = "Terremoto in mare: l'USGS segnala possibile tsunami. Controlla gli avvisi ufficiali del centro tsunami; spesso l'onda è piccola o assente.";
                String al = pr.optString("alert", "");
                e.alert = "red".equals(al) ? "Red" : "orange".equals(al) ? "Orange" : pr.optDouble("mag") >= 7 ? "Orange" : "Green";
                e.link = pr.optString("url");
                e.score = 300 + (int) (pr.optDouble("mag") * 10);
                evs.add(e);
            }
        } catch (Exception ignored) { }
        // alluvioni, cicloni, terremoti forti (GDACS)
        try {
            JSONArray fs = new JSONObject(gdacs).getJSONArray("features");
            for (int i = 0; i < fs.length(); i++) {
                JSONObject x = fs.getJSONObject(i), pr = x.getJSONObject("properties");
                String type = pr.optString("eventtype");
                String al = pr.optString("alertlevel", "Green");
                if ("EQ".equals(type) && "Green".equalsIgnoreCase(al)) continue; // i terremoti piccoli sono già nella sezione terremoti
                JSONArray co = x.getJSONObject("geometry").optJSONArray("coordinates");
                if (co == null) continue;
                Ev e = new Ev();
                e.type = type; e.lat = co.optDouble(1); e.lon = co.optDouble(0);
                e.alert = al;
                String nm = pr.optString("eventname");
                String country = pr.optString("country");
                e.name = label(type) + (nm.isEmpty() || "null".equals(nm) ? "" : " " + nm) + (country.isEmpty() || "null".equals(country) ? "" : " · " + country);
                JSONObject sv = pr.optJSONObject("severitydata");
                e.text = sv != null ? sv.optString("severitytext") : pr.optString("description");
                JSONObject url = pr.optJSONObject("url");
                e.link = url != null ? url.optString("report") : "https://www.gdacs.org";
                e.when = pr.optString("fromdate");
                e.t = parseIso(e.when);
                e.score = rank(al) * 100 + ("TC".equals(type) ? 20 : "FL".equals(type) ? 15 : 5);
                evs.add(e);
            }
        } catch (Exception ignored) { }
        java.util.Collections.sort(evs, (p, q) -> p.score != q.score ? q.score - p.score : Long.compare(q.t, p.t));

        List<WorldMapView.Dot> dots = new ArrayList<>();
        for (int i = evs.size() - 1; i >= 0; i--) {
            Ev e = evs.get(i);
            dots.add(new WorldMapView.Dot(e.lat, e.lon, 4.6 + rank(e.alert) * 0.7, color(e)));
        }
        map.setDots(dots);

        world.removeAllViews();
        first = null;
        setUpdated(System.currentTimeMillis(), true);
        // avvisi del centro tsunami del Pacifico (NOAA)
        world.addView(SportViews.section(a, "🌊 Avvisi tsunami (NOAA)"));
        List<Rss.Item> pt = ptwc != null ? Rss.parse(ptwc, "NOAA") : new ArrayList<>();
        long weekAgo = System.currentTimeMillis() - 7 * 86_400_000L;
        int nt = 0;
        for (Rss.Item it : pt) {
            if (it.time > 0 && it.time < weekAgo) continue;
            if (nt++ >= 3) break;
            LinearLayout r = row(Ui.SURFACE);
            r.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
            r.addView(Ui.oneLine(Ui.text(a, "Centro tsunami del Pacifico · " + Rss.ago(it.time), 10, SEA)));
            r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            world.addView(r);
            world.addView(Ui.space(a, 1, 5));
        }
        if (nt == 0) world.addView(Ui.text(a, "✅ Nessun avviso tsunami negli ultimi 7 giorni.", 11, Ui.GREEN));

        world.addView(SportViews.section(a, "🌍 Allarmi nel mondo · ultimi 10 giorni"));
        int n = 0;
        for (Ev e : evs) {
            if (n++ >= 30) break;
            LinearLayout r = row(Ui.SURFACE);
            LinearLayout top = Ui.row(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(Ui.bold(a, icon(e.type), 16, Ui.TEXT), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
            top.addView(Ui.oneLine(Ui.bold(a, e.name, 12, Ui.TEXT)), Ui.weightW(1));
            r.addView(top);
            r.addView(Ui.oneLine(Ui.text(a, "Allerta " + it(e.alert) + (e.t > 0 ? " · " + Rss.ago(e.t) : ""), 10, color(e))));
            final WorldMapView.Dot dot = new WorldMapView.Dot(e.lat, e.lon, 4.6 + rank(e.alert) * 0.7, color(e));
            r.setOnFocusChangeListener((v, has) -> { if (has) { map.select(dot); show(e); } });
            r.setOnClickListener(v -> a.open(new WebScreen(a, "GDACS", e.link)));
            world.addView(r);
            world.addView(Ui.space(a, 1, 5));
        }
        if (evs.isEmpty()) world.addView(Ui.text(a, "Dati non disponibili ora, riprovo tra poco.", 11, Ui.FAINT));
        if (!evs.isEmpty()) show(evs.get(0));
    }

    private void show(Ev e) {
        detail.removeAllViews();
        detail.addView(Ui.bold(a, icon(e.type) + " " + e.name, 15, Ui.TEXT));
        detail.addView(Ui.bold(a, "Allerta " + it(e.alert) + " · " + meaning(e.alert), 12, color(e)));
        if (e.text != null && !e.text.isEmpty() && !"null".equals(e.text)) detail.addView(Ui.text(a, e.text, 12, Ui.MUTED));
        detail.addView(Ui.space(a, 1, 6));
        detail.addView(Ui.text(a, advice(e.type), 11, Ui.FAINT));
    }

    private void legend() {
        detail.removeAllViews();
        detail.addView(Ui.bold(a, "Come leggere la mappa", 14, Ui.TEXT));
        detail.addView(Ui.text(a, "🌊 tsunami · 🌀 ciclone/uragano · 💧 alluvione · 🔴 terremoto forte\nColore = gravità per le persone secondo GDACS (sistema di allerta di ONU e Commissione europea): verde poche conseguenze, arancione danni importanti, rosso serve aiuto internazionale.", 11, Ui.MUTED));
    }

    // ------------------------------------------------------------------ Italia

    private void renderItaly(List<Rss.Item> items) {
        italy.removeAllViews();
        italy.addView(SportViews.section(a, "🇮🇹 Fiumi, alluvioni e mareggiate in Italia"));
        int n = 0;
        for (Rss.Item it : items) {
            if (n++ >= 14) break;
            boolean veneto = it.title.matches("(?is).*(verona|adige|veneto|vicenza|padova|garda|brenta|piave|lessinia).*");
            LinearLayout r = row(veneto ? 0xFF14283A : Ui.SURFACE);
            r.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
            r.addView(Ui.oneLine(Ui.text(a, (veneto ? "📍 vicino a noi · " : "") + it.source + " · " + Rss.ago(it.time), 10, veneto ? SEA : Ui.FAINT)));
            r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            italy.addView(r);
            italy.addView(Ui.space(a, 1, 5));
        }
        if (n == 0) italy.addView(Ui.text(a, "✅ Nessuna notizia di piene o alluvioni negli ultimi giorni.", 11, Ui.GREEN));
        italy.addView(Ui.space(a, 1, 6));
        LinearLayout links = Ui.row(a);
        links.addView(Ui.chip(a, "Allerte Protezione civile", v -> a.open(new WebScreen(a, "Allerte meteo-idro", "https://mappe.protezionecivile.gov.it/it/mappe-rischi/bollettino-di-criticita"))));
        links.addView(Ui.space(a, 6, 1));
        links.addView(Ui.chip(a, "Fiumi del Veneto (ARPAV)", v -> a.open(new WebScreen(a, "ARPAV idrometri", "https://www.arpa.veneto.it/dati-ambientali/dati-in-diretta/meteo-idro-nivo/variabili_idro"))));
        italy.addView(links);
        TextView tip = Ui.text(a, "In caso di allerta: non scendere in cantine e garage, stai lontano da argini, sottopassi e ponti sui fiumi in piena, sali ai piani alti e segui le indicazioni del Comune.", 10, Ui.FAINT);
        tip.setPadding(0, dp(8), 0, 0);
        italy.addView(tip);
    }

    // ------------------------------------------------------------------ utilità

    private LinearLayout row(int bg) {
        LinearLayout r = Ui.col(a);
        r.setPadding(dp(9), dp(6), dp(9), dp(6));
        Ui.focusable(r, 10, bg);
        if (first == null) first = r;
        return r;
    }

    private static int rank(String al) { return "red".equalsIgnoreCase(al) ? 3 : "orange".equalsIgnoreCase(al) ? 2 : 1; }

    private static int color(Ev e) {
        if ("TS".equals(e.type)) return "Red".equalsIgnoreCase(e.alert) ? 0xFFE74C3C : SEA;
        return "Red".equalsIgnoreCase(e.alert) ? 0xFFE74C3C : "Orange".equalsIgnoreCase(e.alert) ? 0xFFF39C12 : 0xFF2ECC71;
    }

    private static String it(String al) { return "Red".equalsIgnoreCase(al) ? "rossa" : "Orange".equalsIgnoreCase(al) ? "arancione" : "verde"; }

    private static String meaning(String al) {
        return "Red".equalsIgnoreCase(al) ? "conseguenze gravi, serve aiuto internazionale" : "Orange".equalsIgnoreCase(al) ? "danni importanti possibili" : "conseguenze limitate";
    }

    private static String label(String t) {
        switch (t) {
            case "FL": return "Alluvione";
            case "TC": return "Ciclone";
            case "EQ": return "Terremoto";
            default: return t;
        }
    }

    private static String icon(String t) {
        switch (t) {
            case "TS": return "🌊";
            case "FL": return "💧";
            case "TC": return "🌀";
            case "EQ": return "🔴";
            default: return "⚠";
        }
    }

    private static String advice(String t) {
        switch (t) {
            case "TS": return "Se sei al mare e senti un terremoto forte o il mare si ritira all'improvviso: allontanati subito dalla costa verso un punto alto, senza aspettare l'allarme. In Italia gli avvisi li dà il Centro allerta tsunami dell'INGV.";
            case "TC": return "Cicloni, uragani e tifoni portano vento fortissimo, piogge e mareggiate: se hai un viaggio in quella zona controlla voli e avvisi della Farnesina (Viaggiare Sicuri).";
            case "FL": return "Le alluvioni grandi si vedono dai satelliti: GDACS stima le persone coinvolte. Se hai un viaggio in zona controlla Viaggiare Sicuri.";
            default: return "Terremoto forte: per i dettagli guarda la sezione Terremoti nel mondo.";
        }
    }

    private static long parseIso(String s) {
        if (s == null || s.length() < 10) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat(s.length() >= 19 ? "yyyy-MM-dd'T'HH:mm:ss" : "yyyy-MM-dd", Locale.ROOT);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(s.length() >= 19 ? s.substring(0, 19) : s.substring(0, 10)).getTime();
        } catch (Exception e) { return 0; }
    }
}
