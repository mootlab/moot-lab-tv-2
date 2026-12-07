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
 * Borsa: un unico riquadro con tutte le azioni (prima le mie), poi crypto, materie prime, indici/valute
 * e le IPO in arrivo. Verde = in salita oggi, rosso = in discesa.
 */
public class MarketsScreen extends Screen {

    private LinearLayout stocks, side;
    private long loadedAt;
    private View first;

    public MarketsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Borsa", "Azioni con circa 15 minuti di ritardo · non è un consiglio d'investimento", 0xFF2ECC71));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.panel(a);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        stocks = Ui.col(a);
        sv.addView(stocks);
        left.addView(sv, Ui.weightV(1));
        ScrollView sv2 = new ScrollView(a);
        sv2.setFocusable(false);
        side = Ui.col(a);
        sv2.addView(side);
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.35f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(sv2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        stocks.addView(empty("Carico i mercati…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 2 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.markets((o, saved) -> {
            if (o == null) { if (stocks.getChildCount() <= 1) { stocks.removeAllViews(); stocks.addView(empty("Mercati non disponibili ora")); } return; }
            setUpdated(o.optLong("at", saved), true);
            render(o);
        });
    }

    private List<JSONObject> of(JSONArray items, String... cats) {
        List<JSONObject> out = new ArrayList<>();
        for (String c : cats) for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (c.equals(it.optString("cat"))) out.add(it);
        }
        return out;
    }

    private void render(JSONObject o) {
        JSONArray items = o.optJSONArray("items");
        stocks.removeAllViews();
        side.removeAllViews();
        first = null;
        // ---- tutte le azioni in un unico riquadro
        List<JSONObject> st = of(items, "mie", "usa");
        int up = 0, down = 0;
        for (JSONObject x : st) { double c = x.optDouble("change", 0); if (c > 0.05) up++; else if (c < -0.05) down++; }
        stocks.addView(SportViews.section(a, "📊 Azioni · oggi " + up + " in salita, " + down + " in discesa"));
        head(stocks);
        for (JSONObject x : st) stocks.addView(row(x, true));
        // ---- colonna destra
        block("₿ Crypto (in euro)", of(items, "crypto"));
        block("🪙 Materie prime", of(items, "materia"));
        block("🌾 Alimenti di base", of(items, "cibo"));
        block("📈 Indici e valute", of(items, "indice", "valuta"));
        ipos(o.optJSONArray("ipos"));
    }

    private void head(LinearLayout p) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(8), 0, dp(8), dp(2));
        r.addView(Ui.text(a, "Titolo", 10, Ui.FAINT), Ui.weightW(1));
        r.addView(Ui.text(a, "Prezzo", 10, Ui.FAINT), new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.text(a, "Oggi", 10, Ui.FAINT), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.text(a, "1 mese", 10, Ui.FAINT), new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
        p.addView(r);
    }

    private View row(JSONObject it, boolean big) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(8), dp(big ? 5 : 3), dp(8), dp(big ? 5 : 3));
        boolean mine = "mie".equals(it.optString("cat"));
        Ui.focusable(r, 8, mine ? 0xFF1C2620 : Ui.SURFACE);
        if (first == null) first = r;
        boolean has = it.has("price");
        double ch = it.optDouble("change", 0);
        int col = !has ? Ui.FAINT : ch > 0.05 ? Ui.GREEN : ch < -0.05 ? Ui.RED : Ui.MUTED;
        LinearLayout name = Ui.row(a);
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.addView(Ui.oneLine(Ui.bold(a, (mine ? "★ " : "") + it.optString("name"), big ? 13 : 12, Ui.TEXT)));
        if (it.optBoolean("live")) { name.addView(Ui.space(a, 6, 1)); name.addView(Ui.text(a, "●", 9, Ui.GREEN)); }
        LinearLayout nameCol = Ui.col(a);
        nameCol.addView(name);
        if (!it.optString("unit").isEmpty()) nameCol.addView(Ui.oneLine(Ui.text(a, "al " + it.optString("unit"), 10, Ui.FAINT)));
        r.addView(nameCol, Ui.weightW(1));
        r.addView(Ui.oneLine(Ui.bold(a, has ? price(it) : "–", big ? 13 : 12, Ui.TEXT)), new LinearLayout.LayoutParams(dp(104), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.oneLine(Ui.bold(a, has ? (ch >= 0 ? "▲ " : "▼ ") + String.format(Locale.ITALY, "%.1f%%", Math.abs(ch)) : "", 12, col)), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        JSONArray sp = it.optJSONArray("spark");
        LinearLayout m = Ui.row(a);
        m.setGravity(Gravity.CENTER_VERTICAL);
        if (sp != null && sp.length() > 1) {
            double[] v = new double[sp.length()];
            for (int i = 0; i < v.length; i++) v[i] = sp.optDouble(i);
            double pm = (v[v.length - 1] - v[0]) / v[0] * 100;
            int mc = pm >= 0 ? Ui.GREEN : Ui.RED;
            m.addView(new Spark(a).set(v, mc), new LinearLayout.LayoutParams(dp(54), dp(20)));
            m.addView(Ui.space(a, 6, 1));
            m.addView(Ui.text(a, (pm >= 0 ? "+" : "") + String.format(Locale.ITALY, "%.0f%%", pm), 10, mc));
        }
        r.addView(m, new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout w = Ui.col(a);
        w.addView(r);
        w.addView(Ui.space(a, 1, 3));
        return w;
    }

    private void block(String title, List<JSONObject> list) {
        if (list.isEmpty()) return;
        side.addView(SportViews.section(a, title));
        for (JSONObject x : list) side.addView(rowSmall(x));
    }

    private View rowSmall(JSONObject it) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(8), dp(3), dp(8), dp(3));
        Ui.focusable(r, 8, Ui.SURFACE);
        boolean has = it.has("price");
        double ch = it.optDouble("change", 0);
        int col = !has ? Ui.FAINT : ch > 0.05 ? Ui.GREEN : ch < -0.05 ? Ui.RED : Ui.MUTED;
        r.addView(Ui.oneLine(Ui.bold(a, it.optString("name"), 12, Ui.TEXT)), Ui.weightW(1));
        r.addView(Ui.oneLine(Ui.text(a, has ? price(it) : "–", 12, Ui.TEXT)));
        r.addView(Ui.space(a, 8, 1));
        r.addView(Ui.bold(a, has ? (ch >= 0 ? "▲" : "▼") + String.format(Locale.ITALY, "%.1f%%", Math.abs(ch)) : "", 11, col), new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout w = Ui.col(a);
        w.addView(r);
        w.addView(Ui.space(a, 1, 3));
        return w;
    }

    private void ipos(JSONArray list) {
        side.addView(SportViews.section(a, "🚀 IPO in arrivo (nuove quotazioni)"));
        if (list == null || list.length() == 0) { side.addView(Ui.text(a, "Nessuna IPO annunciata nei prossimi giorni", 11, Ui.FAINT)); }
        for (int i = 0; list != null && i < Math.min(8, list.length()); i++) {
            JSONObject x = list.optJSONObject(i);
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(8), dp(4), dp(8), dp(4));
            Ui.focusable(r, 8, Ui.SURFACE);
            r.addView(Ui.oneLine(Ui.bold(a, x.optString("name") + (x.optString("ticker").isEmpty() ? "" : " (" + x.optString("ticker") + ")"), 12, Ui.TEXT)));
            String sub = x.optString("status") + (x.optString("date").isEmpty() ? "" : " · " + x.optString("date"))
                    + (x.optString("price").isEmpty() ? "" : " · $" + x.optString("price")) + (x.optString("exchange").isEmpty() ? "" : " · " + x.optString("exchange"));
            r.addView(Ui.oneLine(Ui.text(a, sub, 10, Ui.MUTED)));
            side.addView(r);
            side.addView(Ui.space(a, 1, 3));
        }
        TextView n = Ui.text(a, "Di solito un privato può comprare solo dal primo giorno di quotazione, a prezzi spesso molto volatili. Informazioni, non consigli.", 9, Ui.FAINT);
        n.setPadding(0, dp(4), 0, 0);
        side.addView(n);
    }

    private static String price(JSONObject it) {
        double p = it.optDouble("price");
        String cur = it.optString("currency");
        String sym = cur.equals("EUR") ? "€" : cur.equals("USD") ? "$" : "";
        if (it.optString("sym").equals("EURUSD=X")) return String.format(Locale.ITALY, "%.4f", p);
        if (it.optString("cat").equals("indice")) return String.format(Locale.ITALY, "%,.0f", p);
        String u = it.optString("unit");
        String num = String.format(Locale.ITALY, p >= 1000 ? "%,.0f" : p < 1 ? "%,.3f" : "%,.2f", p);
        if (!u.isEmpty()) return num + " €";
        return sym + num;
    }
}
