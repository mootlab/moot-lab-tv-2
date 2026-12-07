package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cielo di Verona in diretta (dati ADS-B aperti di adsb.lol, come Flightradar): aerei ed elicotteri nel raggio di
 * 60 km dall'aeroporto Catullo, con rotta, quota e codice squawk; elicotteri in evidenza (elisoccorso), emergenze
 * 7700/7600/7500 in tutto il mondo. Partenze e arrivi ufficiali dal sito dell'aeroporto.
 */
public class FlightsScreen extends Screen {

    private static final double VRN_LAT = 45.3957, VRN_LON = 10.8885; // aeroporto Valerio Catullo
    private static final String[] HEMS_TYPES = {"EC35", "H135", "EC45", "H145", "B429", "A109", "A169", "A139", "AW139", "AW169", "EC30", "AS65"};
    private Radar radar;
    private LinearLayout list, side;
    private View first;
    private long loadedAt;
    private final Map<String, String> routes = new HashMap<>();

    public FlightsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("✈️ Voli su Verona", "Aerei ed elicotteri in diretta entro 60 km dal Catullo · emergenze nel mondo · si aggiorna ogni 20 secondi", 0xFF4FA3FF));
        LinearLayout bar = Ui.row(a);
        TextView dep = Ui.chip(a, "🛫 Partenze e 🛬 arrivi (sito aeroporto)", v -> a.open(new WebScreen(a, "Aeroporto di Verona", "https://www.aeroportoverona.it/it_it/voli/partenze")));
        first = dep;
        bar.addView(dep);
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "🌍 Mappa completa", v -> a.open(new WebScreen(a, "Mappa voli", "https://adsb.lol/?lat=45.40&lon=10.89&zoom=9"))));
        main.addView(bar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        radar = new Radar(a);
        radar.setBackground(Ui.round(0xFF0B1220, dp(14)));
        cols.addView(radar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.05f));
        cols.addView(Ui.space(a, 12, 1));
        list = Ui.col(a);
        ScrollView ls = new ScrollView(a);
        ls.setVerticalScrollBarEnabled(false);
        ls.setFocusable(false);
        ls.addView(list);
        cols.addView(ls, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        cols.addView(Ui.space(a, 12, 1));
        side = Ui.col(a);
        ScrollView ss = new ScrollView(a);
        ss.setVerticalScrollBarEnabled(false);
        ss.setFocusable(false);
        ss.addView(side);
        cols.addView(ss, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.85f));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Cerco gli aerei sopra Verona…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    static boolean heli(JSONObject x) {
        String t = x.optString("t").toUpperCase(Locale.ROOT);
        if ("A7".equals(x.optString("category"))) return true;
        for (String h : HEMS_TYPES) if (t.equals(h)) return true;
        return false;
    }

    static String squawkText(String sq) {
        switch (sq) {
            case "7700": return "🚨 7700 EMERGENZA";
            case "7600": return "📻 7600 radio guasta";
            case "7500": return "⚠️ 7500 dirottamento";
            default: return sq.isEmpty() ? "" : "squawk " + sq;
        }
    }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 20_000) return;
        loadedAt = System.currentTimeMillis();
        Net.POOL.execute(() -> {
            String near = Net.sync("adsb-vrn", "https://api.adsb.lol/v2/point/" + VRN_LAT + "/" + VRN_LON + "/32", null, 15_000);
            StringBuilder em = new StringBuilder("[");
            for (String sq : new String[]{"7700", "7600", "7500"}) {
                String b = Net.sync("adsb-sq" + sq, "https://api.adsb.lol/v2/sqk/" + sq, null, 60_000);
                try { JSONArray ac = new JSONObject(b).optJSONArray("ac"); for (int i = 0; ac != null && i < ac.length(); i++) em.append(em.length() > 1 ? "," : "").append(ac.optJSONObject(i)); } catch (Exception ignored) { }
            }
            em.append("]");
            // rotte (da dove a dove) per i voli in zona che non conosco ancora
            try {
                JSONArray ac = new JSONObject(near).optJSONArray("ac");
                JSONArray planes = new JSONArray();
                for (int i = 0; ac != null && i < ac.length(); i++) {
                    JSONObject x = ac.optJSONObject(i);
                    String cs = x.optString("flight").trim();
                    if (cs.isEmpty() || routes.containsKey(cs) || !x.has("lat")) continue;
                    planes.put(new JSONObject().put("callsign", cs).put("lat", x.optDouble("lat")).put("lng", x.optDouble("lon")));
                }
                if (planes.length() > 0) {
                    String r = Net.post("https://api.adsb.lol/api/0/routeset", new JSONObject().put("planes", planes).toString());
                    JSONArray rs = r != null ? new JSONArray(r) : null;
                    for (int i = 0; rs != null && i < rs.length(); i++) {
                        JSONObject x = rs.optJSONObject(i);
                        JSONArray ap = x.optJSONArray("_airports");
                        String txt = "";
                        if (ap != null && ap.length() >= 2) txt = ap.optJSONObject(0).optString("location") + " → " + ap.optJSONObject(ap.length() - 1).optString("location");
                        else if (!x.optString("_airport_codes_iata").isEmpty() && !"unknown".equals(x.optString("_airport_codes_iata"))) txt = x.optString("_airport_codes_iata").replace("-", " → ");
                        routes.put(x.optString("callsign"), txt);
                    }
                }
            } catch (Exception ignored) { }
            final String emj = em.toString();
            Net.MAIN.post(() -> render(near, emj));
        });
    }

    private void render(String near, String emj) {
        list.removeAllViews();
        side.removeAllViews();
        List<JSONObject> ac = new ArrayList<>();
        try { JSONArray arr = new JSONObject(near).optJSONArray("ac"); for (int i = 0; arr != null && i < arr.length(); i++) if (arr.optJSONObject(i).has("lat")) ac.add(arr.optJSONObject(i)); } catch (Exception ignored) { }
        setUpdated(System.currentTimeMillis(), !ac.isEmpty());
        java.util.Collections.sort(ac, (p, q) -> Double.compare(dist(p), dist(q)));
        radar.set(ac);
        // elicotteri prima
        List<JSONObject> hs = new ArrayList<>(), pl = new ArrayList<>();
        for (JSONObject x : ac) (heli(x) ? hs : pl).add(x);
        list.addView(SportViews.section(a, "🚁 Elicotteri in zona (" + hs.size() + ")"));
        if (hs.isEmpty()) list.addView(Ui.text(a, "Nessun elicottero in volo vicino a Verona adesso. L'elisoccorso compare qui quando decolla (se ha il transponder ADS-B acceso).", 11, Ui.FAINT));
        for (JSONObject x : hs) list.addView(row(x, true));
        list.addView(SportViews.section(a, "✈️ Aerei in zona (" + pl.size() + ")"));
        if (pl.isEmpty()) list.addView(Ui.text(a, "Nessun aereo nel raggio di 60 km in questo momento.", 11, Ui.FAINT));
        for (JSONObject x : pl) list.addView(row(x, false));
        // emergenze nel mondo
        side.addView(SportViews.section(a, "🚨 Emergenze in volo nel mondo"));
        int n = 0;
        try {
            JSONArray em = new JSONArray(emj);
            for (int i = 0; i < em.length(); i++) {
                JSONObject x = em.optJSONObject(i);
                LinearLayout c = Ui.col(a);
                c.setPadding(dp(10), dp(6), dp(10), dp(6));
                Ui.focusable(c, 8, 0xFF3A1414);
                c.addView(Ui.bold(a, squawkText(x.optString("squawk")), 13, Ui.RED));
                c.addView(Ui.oneLine(Ui.bold(a, Ui.or(x.optString("flight").trim(), x.optString("r")) + " · " + x.optString("t"), 12, Ui.TEXT)));
                c.addView(Ui.oneLine(Ui.text(a, String.format(Locale.ITALY, "%.2f, %.2f · %s piedi", x.optDouble("lat"), x.optDouble("lon"), x.optString("alt_baro")), 11, Ui.MUTED)));
                side.addView(c);
                side.addView(Ui.space(a, 1, 5));
                n++;
            }
        } catch (Exception ignored) { }
        if (n == 0) side.addView(Ui.bold(a, "✅ Nessun aereo in emergenza in questo momento", 12, Ui.GREEN));
        side.addView(Ui.space(a, 1, 10));
        side.addView(Ui.bold(a, "Codici squawk", 13, Ui.TEXT));
        side.addView(Ui.text(a, "7700 emergenza generale · 7600 radio guasta · 7500 dirottamento · 2000/7000 volo normale senza codice assegnato.", 11, Ui.MUTED));
        side.addView(Ui.space(a, 1, 8));
        side.addView(Ui.text(a, "Dati aperti ADS-B (adsb.lol): gli aerei militari e alcuni elicotteri possono non comparire.", 10, Ui.FAINT));
    }

    private double dist(JSONObject x) {
        double dLat = x.optDouble("lat") - VRN_LAT, dLon = (x.optDouble("lon") - VRN_LON) * Math.cos(Math.toRadians(VRN_LAT));
        return Math.sqrt(dLat * dLat + dLon * dLon) * 111.0;
    }

    private View row(JSONObject x, boolean h) {
        LinearLayout r = Ui.col(a);
        r.setPadding(dp(10), dp(6), dp(10), dp(6));
        String sq = x.optString("squawk");
        boolean emerg = sq.equals("7700") || sq.equals("7600") || sq.equals("7500");
        Ui.focusable(r, 8, emerg ? 0xFF3A1414 : h ? 0xFF2A2412 : Ui.SURFACE);
        String cs = x.optString("flight").trim();
        String name = Ui.or(cs, x.optString("r"));
        LinearLayout top = Ui.row(a);
        top.addView(Ui.oneLine(Ui.bold(a, (h ? "🚁 " : "✈️ ") + name + (x.optString("r").isEmpty() || name.equals(x.optString("r")) ? "" : " · " + x.optString("r")), 13, emerg ? Ui.RED : h ? Ui.ACCENT : Ui.TEXT)), Ui.weightW(1));
        top.addView(Ui.text(a, String.format(Locale.ITALY, "%.0f km", dist(x)), 11, Ui.MUTED));
        r.addView(top);
        String route = routes.get(cs);
        String alt = "ground".equals(x.optString("alt_baro")) ? "a terra" : x.optInt("alt_baro") > 0 ? String.format(Locale.ITALY, "%,d m", Math.round(x.optInt("alt_baro") * 0.3048)) : "";
        String vs = x.optInt("baro_rate") > 500 ? " ↗ sale" : x.optInt("baro_rate") < -500 ? " ↘ scende" : "";
        r.addView(Ui.oneLine(Ui.text(a, (route != null && !route.isEmpty() ? route + " · " : "") + x.optString("t") + " · " + alt + vs
                + (x.has("gs") ? String.format(Locale.ITALY, " · %.0f km/h", x.optDouble("gs") * 1.852) : "") + (sq.isEmpty() ? "" : " · " + squawkText(sq)), 11, emerg ? Ui.RED : Ui.MUTED)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(4));
        r.setLayoutParams(lp);
        return r;
    }

    /** Radar: Verona al centro, cerchi ogni 20 km, aerei orientati secondo la rotta. */
    static final class Radar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<JSONObject> ac = new ArrayList<>();
        Radar(Context c) { super(c); }
        void set(List<JSONObject> l) { ac.clear(); ac.addAll(l); invalidate(); }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, R = Math.min(w, h) / 2 * 0.92f;
            float kmPx = R / 60f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, w / 600));
            p.setColor(0xFF1E3A5F);
            for (int k = 1; k <= 3; k++) c.drawCircle(cx, cy, kmPx * 20 * k, p);
            c.drawLine(cx - R, cy, cx + R, cy, p);
            c.drawLine(cx, cy - R, cx, cy + R, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(Math.max(18, w / 40));
            p.setColor(0xFF4FA3FF);
            c.drawCircle(cx, cy, Math.max(4, w / 120), p);
            c.drawText("Verona ✈ Catullo", cx + w / 80, cy - w / 80, p);
            p.setColor(0xFF2B4A70);
            for (int k = 1; k <= 3; k++) c.drawText((20 * k) + " km", cx + 4, cy - kmPx * 20 * k + p.getTextSize(), p);
            p.setColor(0xFF556B8A);
            c.drawText("Lago di Garda", cx - kmPx * 32, cy - kmPx * 4, p);
            c.drawText("Lessinia", cx + kmPx * 8, cy - kmPx * 26, p);
            for (JSONObject x : ac) {
                double dx = (x.optDouble("lon") - VRN_LON) * Math.cos(Math.toRadians(VRN_LAT)) * 111.0, dy = (x.optDouble("lat") - VRN_LAT) * 111.0;
                float px = cx + (float) dx * kmPx, py = cy - (float) dy * kmPx;
                if (Math.hypot(px - cx, py - cy) > R) continue;
                String sq = x.optString("squawk");
                boolean em = sq.equals("7700") || sq.equals("7600") || sq.equals("7500");
                boolean hel = heli(x);
                p.setColor(em ? 0xFFE74C3C : hel ? 0xFFFFD23F : 0xFFE6EEF8);
                float s = Math.max(9, w / 70);
                c.save();
                c.translate(px, py);
                c.rotate((float) x.optDouble("track", 0));
                Path pa = new Path();
                pa.moveTo(0, -s); pa.lineTo(s * 0.6f, s * 0.8f); pa.lineTo(0, s * 0.4f); pa.lineTo(-s * 0.6f, s * 0.8f); pa.close();
                c.drawPath(pa, p);
                c.restore();
                p.setTextSize(Math.max(15, w / 55));
                c.drawText(Ui.or(x.optString("flight").trim(), x.optString("r")), px + s, py + s, p);
            }
        }
    }
}
