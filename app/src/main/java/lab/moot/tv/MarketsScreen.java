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

/** Borsa: crypto, big tech USA, indici, euro/dollaro e oro, con variazione del giorno e grafico di un mese. */
public class MarketsScreen extends Screen {

    private static final int COLS = 5;
    private LinearLayout body;
    private long loadedAt;
    private View first;

    public MarketsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Borsa", "Crypto · azioni USA · indici · valute · oro — azioni con circa 15 minuti di ritardo", 0xFF2ECC71));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        body = Ui.col(a);
        sv.addView(body);
        main.addView(sv, Ui.weightV(1));
        body.addView(empty("Carico i mercati…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 2 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.markets((o, saved) -> {
            if (o == null) { body.removeAllViews(); body.addView(empty("Mercati non disponibili ora")); return; }
            setUpdated(o.optLong("at", saved), true);
            render(o.optJSONArray("items"));
        });
    }

    private static final String[][] SECTIONS = {{"crypto", "₿ Crypto (in euro)"}, {"usa", "🇺🇸 Azioni USA"}, {"indice", "📈 Indici"}, {"valuta", "💱 Valute e materie prime"}};

    private void render(JSONArray items) {
        body.removeAllViews();
        first = null;
        if (items == null) return;
        for (String[] sec : SECTIONS) {
            java.util.List<JSONObject> list = new java.util.ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                String c = it.optString("cat");
                if (c.equals(sec[0]) || (sec[0].equals("valuta") && c.equals("materia"))) list.add(it);
            }
            if (list.isEmpty()) continue;
            body.addView(SportViews.section(a, sec[1]));
            LinearLayout row = null;
            for (int i = 0; i < list.size(); i++) {
                if (i % COLS == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); body.addView(row); body.addView(Ui.space(a, 1, 6)); }
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                p.setMargins(i % COLS == 0 ? 0 : dp(6), 0, 0, 0);
                row.addView(tile(list.get(i)), p);
            }
            int rest = list.size() % COLS;
            if (rest != 0) for (int k = rest; k < COLS; k++) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 1, 1); p.setMargins(dp(6), 0, 0, 0); row.addView(new View(a), p); }
        }
    }

    private View tile(JSONObject it) {
        LinearLayout t = Ui.col(a);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        Ui.focusable(t, 12, Ui.SURFACE);
        if (first == null) first = t;
        boolean has = it.has("price");
        double ch = it.optDouble("change", 0);
        int col = !has ? Ui.FAINT : ch > 0.05 ? Ui.GREEN : ch < -0.05 ? Ui.RED : Ui.MUTED;
        LinearLayout top = Ui.row(a);
        top.addView(Ui.oneLine(Ui.bold(a, it.optString("name"), 12, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (it.optBoolean("live")) top.addView(Ui.text(a, "● aperta", 9, Ui.GREEN));
        t.addView(top);
        t.addView(Ui.oneLine(Ui.bold(a, has ? price(it) : "–", 17, Ui.TEXT)));
        t.addView(Ui.oneLine(Ui.bold(a, has ? (ch >= 0 ? "▲ +" : "▼ ") + String.format(Locale.ITALY, "%.2f", ch) + "% oggi" : "non disponibile", 11, col)));
        JSONArray sp = it.optJSONArray("spark");
        if (sp != null && sp.length() > 1) {
            double[] v = new double[sp.length()];
            for (int i = 0; i < v.length; i++) v[i] = sp.optDouble(i);
            int mc = v[v.length - 1] >= v[0] ? Ui.GREEN : Ui.RED;
            Spark s = new Spark(a).set(v, mc);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30));
            lp.topMargin = dp(4);
            t.addView(s, lp);
            double m = (v[v.length - 1] - v[0]) / v[0] * 100;
            t.addView(Ui.oneLine(Ui.text(a, "1 mese: " + (m >= 0 ? "+" : "") + String.format(Locale.ITALY, "%.1f", m) + "%", 9, Ui.FAINT)));
        }
        return t;
    }

    private static String price(JSONObject it) {
        double p = it.optDouble("price");
        String cur = it.optString("currency");
        String sym = cur.equals("EUR") ? "€ " : cur.equals("USD") ? "$ " : "";
        if (it.optString("sym").equals("EURUSD=X")) return String.format(Locale.ITALY, "%.4f", p);
        if (it.optString("cat").equals("indice")) return String.format(Locale.ITALY, "%,.0f", p);
        return sym + String.format(Locale.ITALY, p >= 1000 ? "%,.0f" : "%,.2f", p);
    }
}
