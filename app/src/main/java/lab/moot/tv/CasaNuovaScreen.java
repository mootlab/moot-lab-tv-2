package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🏡 Casa nuova sulla TV: conto alla rovescia e le liste (si modificano dal PC). */
public class CasaNuovaScreen extends Screen {
    private static final String[][] L = {{"lavori", "🔨 Lavori"}, {"trasloco", "📦 Trasloco"}, {"acquisti", "🛋 Da comprare"}, {"consegne", "🚚 Consegne"}, {"garanzie", "🧾 Garanzie"}, {"condominio", "🏢 Condominio"}, {"smart", "🏠 Casa smart"}, {"near", "📍 Vicino a casa"}};
    private LinearLayout top, cols;
    private View first;
    private long loadedAt;

    public CasaNuovaScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🏡 Casa nuova", "Trasloco, lavori, acquisti e garanzie · si aggiorna dal PC", 0xFFF39C12));
        top = Ui.row(a);
        main.addView(top);
        main.addView(Ui.space(a, 1, 10));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        cols = Ui.col(a);
        sv.addView(cols);
        main.addView(sv, Ui.weightV(1));
        cols.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/casanuova", 5 * 60_000, (o, saved) -> { setUpdated(saved, o != null); if (o != null) render(o); });
    }

    private View kpi(String k, String v, String s) {
        LinearLayout c = Ui.panel(a);
        c.addView(Ui.text(a, k, 11, Ui.MUTED));
        c.addView(Ui.bold(a, v, 24, Ui.TEXT));
        if (!s.isEmpty()) c.addView(Ui.text(a, s, 11, Ui.FAINT));
        return c;
    }

    private void render(JSONObject d) {
        top.removeAllViews();
        int days = d.optInt("days", Integer.MIN_VALUE);
        String move = d.isNull("days") ? "da decidere" : days > 0 ? days + " giorni" : days == 0 ? "OGGI 🎉" : "fatto ✔";
        String[][] k = {{"📅 Trasloco", move, d.optString("move")}, {"🛋 Speso", "€ " + d.optInt("spent"), "previsto € " + d.optInt("planned")}, {"🏢 Condominio", "€ " + d.optInt("condo") + "/anno", ""}};
        for (String[] x : k) { top.addView(kpi(x[0], x[1], x[2]), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1)); top.addView(Ui.space(a, 10, 1)); }
        cols.removeAllViews();
        JSONObject lists = d.optJSONObject("lists");
        LinearLayout row = null;
        int n = 0;
        for (String[] l : L) {
            JSONArray it = l[0].equals("near") ? d.optJSONArray("near") : lists != null ? lists.optJSONArray(l[0]) : null;
            if (it == null || it.length() == 0) continue;
            if (n++ % 3 == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); cols.addView(row); cols.addView(Ui.space(a, 1, 10)); }
            LinearLayout p = Ui.panel(a);
            Ui.focusable(p, 14, Ui.SURFACE);
            if (first == null) first = p;
            p.addView(Ui.bold(a, l[1], 15, Ui.ACCENT));
            for (int i = 0; i < Math.min(10, it.length()); i++) {
                JSONObject x = it.optJSONObject(i);
                String line;
                if (l[0].equals("near")) line = x.optString("label") + (x.optBoolean("none") ? " · non trovato" : " · " + x.optInt("m") + " m · 🚶 " + x.optInt("walk") + " min");
                else line = (x.optBoolean("done") ? "✅ " : "▫️ ") + x.optString("t") + (x.optInt("price") > 0 ? " · € " + x.optInt("price") : "") + (x.optString("end").isEmpty() ? "" : " · fino al " + x.optString("end"));
                p.addView(Ui.lines(Ui.text(a, line, 12, x.optBoolean("done") ? Ui.FAINT : Ui.TEXT), 2));
            }
            if (it.length() > 10) p.addView(Ui.text(a, "+ altre " + (it.length() - 10) + " sul PC", 11, Ui.FAINT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(5), 0, dp(5), 0);
            row.addView(p, lp);
        }
        if (n == 0) cols.addView(empty("Liste vuote: aggiungi le cose dal PC (Casa → Casa nuova)"));
        while (row != null && n % 3 != 0) { row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1)); n++; }
    }
}
