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

/** Atlante: piantina politica del mondo con nazioni e capitali, zoom per continente ed elenco da sfogliare. */
public class AtlasScreen extends Screen {

    private static final String TOPO = "https://cdn.jsdelivr.net/npm/world-atlas@2/countries-110m.json";
    // nome, lon min, lon max, lat min, lat max, regioni restcountries (vuoto = tutte)
    private static final Object[][] AREAS = {
            {"🌍 Mondo", -180, 180, -58, 84, ""},
            {"Europa", -25, 45, 34, 71, "Europe"},
            {"Asia", 25, 150, -11, 58, "Asia"},
            {"Africa", -20, 55, -36, 38, "Africa"},
            {"Nord e Centro America", -170, -52, 6, 75, "North America"},
            {"Sud America", -85, -32, -56, 14, "South America"},
            {"Oceania", 110, 180, -48, 2, "Oceania"},
    };
    private AtlasMapView map;
    private LinearLayout list, info;
    private final TextView[] chips = new TextView[AREAS.length];
    private final List<AtlasMapView.Country> all = new ArrayList<>();
    private int area = 1; // si parte dall'Europa
    private View first;

    public AtlasScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🗺 Nazioni e capitali", "Piantina politica · scegli un continente · scorri l'elenco per evidenziare la nazione e la sua capitale", 0xFF3498DB));
        LinearLayout bar = Ui.row(a);
        for (int i = 0; i < AREAS.length; i++) {
            final int k = i;
            chips[i] = Ui.chip(a, (String) AREAS[i][0], v -> { area = k; paint(); fill(); });
            bar.addView(chips[i]);
            if (i < AREAS.length - 1) bar.addView(Ui.space(a, 6, 1));
        }
        Ui.equal(bar);
        first = chips[1];
        main.addView(bar);
        main.addView(Ui.space(a, 1, 6));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout mapBox = Ui.col(a);
        map = new AtlasMapView(a);
        mapBox.addView(map, Ui.weightV(1));
        info = Ui.row(a);
        info.setPadding(dp(4), dp(6), dp(4), 0);
        mapBox.addView(info);
        cols.addView(mapBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 10, 1));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        list = Ui.col(a);
        sv.addView(list);
        cols.addView(sv, new LinearLayout.LayoutParams(dp(250), ViewGroup.LayoutParams.MATCH_PARENT));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Carico la mappa…"));
        paint();
        load();
        return root;
    }

    @Override public View firstFocus() { return first; }

    private void paint() { for (int i = 0; i < chips.length; i++) chips[i].setTextColor(i == area ? Ui.ACCENT : Ui.TEXT); }

    private void load() {
        Net.POOL.execute(() -> {
            String topo = Net.sync("atlas-topo", TOPO, null, 30L * 86_400_000L);
            Net.MAIN.post(() -> { if (topo != null) map.setTopo(topo); });
        });
        Backend.api("/api/world", 7L * 86_400_000L, (o, saved) -> {
            JSONArray l = o != null ? o.optJSONArray("list") : null;
            if (l == null) { if (all.isEmpty()) { list.removeAllViews(); list.addView(empty("Elenco non disponibile ora")); } return; }
            all.clear();
            for (int i = 0; i < l.length(); i++) {
                JSONObject x = l.optJSONObject(i);
                AtlasMapView.Country c = new AtlasMapView.Country();
                c.name = x.optString("n"); c.cap = x.optString("cap"); c.flag = x.optString("flag"); c.region = x.optString("region"); c.sub = x.optString("sub");
                c.lat = x.optDouble("lat"); c.lon = x.optDouble("lon");
                c.clat = x.optDouble("clat", c.lat); c.clon = x.optDouble("clon", c.lon);
                if (Double.isNaN(c.clat) || Double.isNaN(c.clon)) { c.clat = c.lat; c.clon = c.lon; }
                c.area = x.optLong("area"); c.pop = x.optLong("pop");
                all.add(c);
            }
            map.setCountries(all);
            fill();
        });
    }

    private void fill() {
        Object[] ar = AREAS[area];
        map.setView(((Number) ar[1]).doubleValue(), ((Number) ar[2]).doubleValue(), ((Number) ar[3]).doubleValue(), ((Number) ar[4]).doubleValue(), area == 0);
        map.select(null);
        list.removeAllViews();
        String reg = (String) ar[5];
        int n = 0;
        AtlasMapView.Country firstC = null;
        for (AtlasMapView.Country c : all) {
            if (!reg.isEmpty()) {
                boolean ok;
                if (reg.equals("South America")) ok = "South America".equals(c.sub);
                else if (reg.equals("North America")) ok = "Americas".equals(c.region) && !"South America".equals(c.sub);
                else ok = reg.equals(c.region);
                if (!ok) continue;
            }
            n++;
            if (firstC == null) firstC = c;
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(10), dp(5), dp(10), dp(5));
            Ui.focusable(r, 8, Ui.SURFACE);
            r.addView(Ui.oneLine(Ui.bold(a, c.flag + "  " + c.name, 13, Ui.TEXT)));
            r.addView(Ui.oneLine(Ui.text(a, "🏛 " + (c.cap.isEmpty() ? "—" : c.cap), 11, Ui.MUTED)));
            r.setOnFocusChangeListener((v, has) -> { if (has) choose(c); });
            r.setOnClickListener(v -> choose(c));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(4));
            list.addView(r, lp);
        }
        info.removeAllViews();
        info.addView(Ui.text(a, n + " nazioni · ⬇ scorri l'elenco a destra per evidenziarle sulla mappa", 12, Ui.MUTED));
    }

    private void choose(AtlasMapView.Country c) {
        map.select(c);
        info.removeAllViews();
        info.addView(Ui.bold(a, c.flag + " " + c.name, 17, Ui.ACCENT));
        info.addView(Ui.space(a, 14, 1));
        info.addView(Ui.bold(a, "Capitale: " + (c.cap.isEmpty() ? "—" : c.cap), 15, Ui.TEXT));
        info.addView(Ui.space(a, 14, 1));
        String more = (c.pop > 0 ? fmt(c.pop) + " abitanti · " : "") + (c.area > 0 ? fmt(c.area) + " km²" : "");
        info.addView(Ui.oneLine(Ui.text(a, more, 13, Ui.MUTED)));
    }

    private static String fmt(long v) {
        if (v >= 1_000_000) return String.format(Locale.ITALY, "%.1f mln", v / 1e6);
        return String.format(Locale.ITALY, "%,d", v);
    }
}
