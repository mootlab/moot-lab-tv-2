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

import java.util.Locale;

/**
 * ⛽ Un carburante in grande: prezzo di oggi, grafico dei giorni passati, distributori più economici vicino a casa
 * e in provincia (scritti grandi, leggibili dal divano) e, sotto, il petrolio con le notizie.
 */
public class FuelScreen extends Screen {

    private static final int FUEL = 0xFF2ECC71;
    private static final String[][] K = {{"benzina", "Benzina"}, {"diesel", "Diesel"}, {"gpl", "GPL"}, {"metano", "Metano"}};
    private String kind;
    private LinearLayout body, tabs;
    private View first;
    private JSONObject data;

    public FuelScreen(MainActivity a, String kind) { super(a); this.kind = kind; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("⛽ Carburanti a Verona", "Prezzi MIMIT delle 8 di oggi · grafico dei giorni passati · distributori vicino a casa (37132)", FUEL));
        tabs = Ui.row(a);
        main.addView(tabs);
        main.addView(Ui.space(a, 1, 8));
        ScrollView sc = new ScrollView(a);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico…"));
        paintTabs();
        return root;
    }

    private void paintTabs() {
        tabs.removeAllViews();
        for (String[] k : K) {
            TextView c = Ui.chip(a, (k[0].equals(kind) ? "● " : "") + k[1], v -> { kind = k[0]; paintTabs(); render(); });
            if (k[0].equals(kind)) first = c;
            tabs.addView(c);
            tabs.addView(Ui.space(a, 8, 1));
        }
        if (!Config.GENITORI && !Privacy.guest()) tabs.addView(Ui.chip(a, "🔌 Auto elettrica: conviene?", v -> a.open(new EvScreen(a))));
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/fuel", 30 * 60_000, (o, saved) -> {
            if (o == null) return;
            data = o;
            setUpdated(o.optLong("at", saved), true);
            render();
        });
    }

    static String eur(double v) { return String.format(Locale.ITALY, "%.3f €", v); }

    private void render() {
        if (data == null) return;
        body.removeAllViews();
        JSONObject f = data.optJSONObject("fuel");
        JSONObject x = f != null ? f.optJSONObject(kind) : null;
        if (x == null) { body.addView(empty("Prezzo non disponibile ora")); return; }
        String unit = "metano".equals(kind) ? " €/kg" : " €/l";

        LinearLayout top = Ui.row(a);
        top.addView(big("Self, mediana Verona", x.isNull("self") ? "–" : eur(x.optDouble("self")), unit.trim(), Ui.TEXT), Ui.weightW(1));
        top.addView(Ui.space(a, 10, 1));
        top.addView(big("Servito", x.isNull("servito") ? "–" : eur(x.optDouble("servito")), "", Ui.MUTED), Ui.weightW(1));
        top.addView(Ui.space(a, 10, 1));
        top.addView(big("Il più economico", eur(x.optDouble("min")), "in provincia", Ui.GREEN), Ui.weightW(1));
        body.addView(top);

        // grafico dei giorni passati
        JSONArray h = data.optJSONArray("hist");
        int n = 0;
        double[] v = new double[h != null ? h.length() : 0];
        String firstD = "", lastD = "";
        for (int i = 0; h != null && i < h.length(); i++) {
            JSONObject d = h.optJSONObject(i);
            if (d.isNull(kind) || !d.has(kind)) continue;
            v[n++] = d.optDouble(kind);
            if (firstD.isEmpty()) firstD = d.optString("d");
            lastD = d.optString("d");
        }
        LinearLayout ch = Ui.panel(a);
        Ui.focusable(ch, 14, Ui.SURFACE);
        ch.addView(Ui.bold(a, "📈 Come sta andando", 18, Ui.TEXT));
        if (n >= 2) {
            double[] w = java.util.Arrays.copyOf(v, n);
            Spark sp = new Spark(a);
            sp.set(w, 0xFF2ECC71);
            ch.addView(sp, new LinearLayout.LayoutParams(-1, dp(130)));
            double delta = (w[n - 1] - w[0]) * 100;
            double mn = w[0], mx = w[0];
            for (double q : w) { mn = Math.min(mn, q); mx = Math.max(mx, q); }
            ch.addView(Ui.text(a, "Dal " + it(firstD) + " al " + it(lastD) + ": " + String.format(Locale.ITALY, "%+.1f centesimi al litro", delta) + " · minimo " + eur(mn) + " · massimo " + eur(mx), 15, delta > 0 ? Ui.ORANGE : Ui.GREEN));
        } else ch.addView(Ui.text(a, "Il grafico si riempie da solo: salvo un punto al giorno (finora " + n + "). Tra qualche giorno vedi la curva.", 15, Ui.MUTED));
        addBlock(ch);

        // distributori, grandi
        JSONArray near = x.optJSONArray("near");
        if (near != null && near.length() > 0) {
            body.addView(SportViews.section(a, "📍 Più economici vicino a casa · entro 7 km"));
            for (int i = 0; i < near.length(); i++) addBlock(station(near.optJSONObject(i), i == 0));
        }
        JSONArray ch2 = x.optJSONArray("cheapest");
        if (ch2 != null && ch2.length() > 0) {
            body.addView(SportViews.section(a, "🏆 Più economici in tutta la provincia"));
            for (int i = 0; i < ch2.length(); i++) addBlock(station(ch2.optJSONObject(i), false));
        }

        // petrolio
        JSONObject oil = data.optJSONObject("oil");
        if (oil != null) {
            body.addView(SportViews.section(a, "🛢 Petrolio (Brent) e notizie"));
            LinearLayout p = Ui.panel(a);
            Ui.focusable(p, 14, Ui.SURFACE);
            p.addView(Ui.bold(a, String.format(Locale.ITALY, "Brent %.1f $ al barile  ·  ≈ %.1f €", oil.optDouble("brent"), oil.optDouble("brentEur")), 20, Ui.TEXT));
            p.addView(Ui.text(a, "1 mese " + pct(oil, "ch1m") + "  ·  3 mesi " + pct(oil, "ch3m") + "  ·  1 anno " + pct(oil, "ch1y"), 15, Ui.MUTED));
            JSONArray s = oil.optJSONArray("series");
            if (s != null && s.length() > 2) {
                double[] w = new double[s.length()];
                for (int i = 0; i < s.length(); i++) w[i] = s.optJSONArray(i).optDouble(1);
                Spark sp = new Spark(a);
                sp.set(w, 0xFFF39C12);
                p.addView(sp, new LinearLayout.LayoutParams(-1, dp(90)));
            }
            p.addView(Ui.text(a, oil.optString("note"), 15, Ui.TEXT));
            addBlock(p);
            JSONArray nw = oil.optJSONArray("news");
            for (int i = 0; nw != null && i < Math.min(6, nw.length()); i++) {
                JSONObject it = nw.optJSONObject(i);
                TextView t = Ui.lines(Ui.text(a, "📰 " + it.optString("title") + "  · " + it.optString("source"), 15, Ui.TEXT), 2);
                t.setPadding(dp(12), dp(8), dp(12), dp(8));
                Ui.focusable(t, 10, Ui.SURFACE);
                final Rss.Item ri = new Rss.Item();
                ri.title = it.optString("title"); ri.link = it.optString("link"); ri.source = it.optString("source");
                t.setOnClickListener(vv -> a.open(new ArticleScreen(a, ri)));
                addBlock(t);
            }
        }
        body.addView(Ui.text(a, "Prezzi comunicati dai distributori al Ministero (MIMIT) alle 8 di oggi.", 12, Ui.FAINT));
    }

    private static String pct(JSONObject o, String k) { return o.isNull(k) || !o.has(k) ? "–" : String.format(Locale.ITALY, "%+.1f%%", o.optDouble(k)); }
    private static String it(String d) { return d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : d; }

    private View station(JSONObject s, boolean best) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(10), dp(14), dp(10));
        Ui.focusable(r, 12, best ? 0xFF14261F : Ui.SURFACE);
        r.addView(Ui.bold(a, eur(s.optDouble("price")), 24, Ui.GREEN), new LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.oneLine(Ui.bold(a, s.optString("name").trim(), 19, Ui.TEXT)));
        c.addView(Ui.oneLine(Ui.text(a, s.optString("addr") + ", " + s.optString("city"), 16, Ui.MUTED)));
        r.addView(c, Ui.weightW(1));
        if (s.has("km")) r.addView(Ui.bold(a, String.format(Locale.ITALY, "%.1f km", s.optDouble("km")), 18, Ui.ACCENT));
        return r;
    }

    private View big(String label, String v, String sub, int color) {
        LinearLayout b = Ui.col(a);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        b.setBackground(Ui.round(Ui.SURFACE, dp(14)));
        b.addView(Ui.text(a, label, 15, Ui.MUTED));
        b.addView(Ui.bold(a, v, 32, color));
        if (!sub.isEmpty()) b.addView(Ui.text(a, sub, 13, Ui.FAINT));
        return b;
    }

    private void addBlock(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, 0);
        body.addView(v, lp);
    }
}
