package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** 🏃 Tutte le attività: ogni riga si apre con dati, percorso e grafici (/api/runs). */
public class RunListScreen extends Screen {
    private final String who;
    private String kind;
    private LinearLayout body;
    private View first;
    private long loadedAt;

    public RunListScreen(MainActivity a, String who, String kind) { super(a); this.who = who; this.kind = kind; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("giulia".equals(who) ? "🏃 Le attività di Giulia" : "🏃 Tutte le attività", "Premi OK su una riga per aprire dati, percorso e grafici", 0xFF7CC0FF));
        LinearLayout bar = Ui.row(a);
        String[][] F = {{"", "Tutte"}, {"run", "🏃 Corsa"}, {"bike", "🚴 Bici"}, {"walk", "🚶 Camminate"}, {"gym", "🏋️ Palestra"}};
        for (String[] f : F) {
            View c = Ui.chip(a, f[1], v -> { kind = f[0]; load(); });
            if (f[0].equals(kind)) first = c;
            bar.addView(c);
            bar.addView(Ui.space(a, 8, 1));
        }
        if (!"giulia".equals(who)) bar.addView(Ui.chip(a, "📋 Copia per il coach", v -> a.open(new ActsScreen(a))));
        main.addView(bar);
        main.addView(Ui.space(a, 1, 10));
        ScrollView sc = new ScrollView(a);
        sc.setFocusable(false);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() { if (System.currentTimeMillis() - loadedAt > 5 * 60_000) load(); }

    private void load() {
        loadedAt = System.currentTimeMillis();
        String q = (who.isEmpty() ? "" : "&who=" + who) + (kind.isEmpty() ? "" : "&k=" + kind);
        Backend.api("/api/runs" + (q.isEmpty() ? "" : "?" + q.substring(1)), 5 * 60_000, (o, saved) -> { setUpdated(saved, o != null); paint(o == null ? null : o.optJSONArray("items")); });
    }

    private void paint(JSONArray L) {
        body.removeAllViews();
        if (L == null || L.length() == 0) { body.addView(empty("Ancora nessuna attività qui")); return; }
        for (int i = 0; i < Math.min(60, L.length()); i++) {
            JSONObject x = L.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(16), dp(9), dp(16), dp(9));
            Ui.focusable(r, 12, Ui.SURFACE);
            r.addView(Ui.text(a, x.optString("icon"), 22, Ui.TEXT));
            r.addView(Ui.space(a, 14, 1));
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 17, Ui.TEXT)));
            String d = x.optString("d");
            t.addView(Ui.oneLine(Ui.text(a, (d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(2, 4) : d) + " · " + x.optString("type"), 13, Ui.MUTED)));
            r.addView(t, Ui.weightW(1));
            String s = (x.isNull("km") ? "" : String.format(Locale.ITALY, "%.1f km   ", x.optDouble("km"))) + x.optInt("min") + " min"
                    + (!x.isNull("pace") ? "   " + x.optString("pace") + "/km" : !x.isNull("kmh") ? "   " + String.format(Locale.ITALY, "%.1f km/h", x.optDouble("kmh")) : "") + (x.isNull("hr") ? "" : "   ❤ " + x.optInt("hr"));
            r.addView(Ui.oneLine(Ui.bold(a, s, 16, 0xFFC8D6F3)));
            String id = x.optString("id");
            r.setOnClickListener(v -> a.open(new RunOpenScreen(a, id, who)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, dp(7));
            body.addView(r, lp);
        }
    }
}
