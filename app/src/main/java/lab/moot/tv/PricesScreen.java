package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** Prezzi di tutti i giorni: carburanti a Verona (MIMIT, prezzi delle 8 di oggi) e costi da tenere d'occhio (mutui, inflazione, gas). */
public class PricesScreen extends Screen {

    private static final int FUEL = 0xFF2ECC71;
    private LinearLayout fuel, costs;
    private View first;
    private long loadedAt;

    public PricesScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("⛽ Prezzi e costi", "Carburanti in provincia di Verona (dati ufficiali MIMIT) · mutui, inflazione, gas · aggiornati più volte al giorno", FUEL));
        LinearLayout bar = Ui.row(a);
        TextView b = Ui.chip(a, "📈 Borsa e crypto", v -> a.open(new MarketsScreen(a)));
        first = b;
        bar.addView(b);
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "📈 Diesel in grande", v -> a.open(new FuelScreen(a, "diesel"))));
        if (!Config.GENITORI && !Privacy.guest()) {
            bar.addView(Ui.space(a, 8, 1));
            bar.addView(Ui.chip(a, "🔌 Auto elettrica: conviene?", v -> a.open(new EvScreen(a))));
            bar.addView(Ui.space(a, 8, 1));
            bar.addView(Ui.chip(a, "💡 Luce, gas e acqua di casa", v -> a.open(new EnergyScreen(a))));
        }
        main.addView(bar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        fuel = Ui.panel(a);
        costs = Ui.panel(a);
        cols.addView(fuel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(costs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        fuel.addView(empty("Carico i prezzi…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    static String eur(double v) { return String.format(Locale.ITALY, "%.3f €", v); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/data?name=prices", 60 * 60_000, (o, saved) -> {
            if (o == null || !o.has("at")) return;
            setUpdated(o.optLong("at", saved), true);
            renderFuel(o.optJSONObject("fuel"));
            if (o.optBoolean("fuelStale") && o.optLong("fuelAt") > 0)
                fuel.addView(Ui.text(a, "⚠️ Prezzi di oggi non arrivati dal Ministero: questi sono gli ultimi buoni (" + new java.text.SimpleDateFormat("dd/MM", java.util.Locale.ITALY).format(new java.util.Date(o.optLong("fuelAt"))) + ").", 11, Ui.ORANGE));
            renderCosts(o.optJSONArray("costs"));
        });
    }

    private void renderFuel(JSONObject f) {
        fuel.removeAllViews();
        fuel.addView(Ui.bold(a, "⛽ Carburanti · provincia di Verona", 16, Ui.TEXT));
        if (f == null || f.length() == 0) { fuel.addView(Ui.text(a, "Prezzi non disponibili ora.", 12, Ui.FAINT)); return; }
        LinearLayout tiles = Ui.row(a);
        String[][] K = {{"benzina", "Benzina"}, {"diesel", "Diesel"}, {"gpl", "GPL"}, {"metano", "Metano (€/kg)"}};
        for (int i = 0; i < K.length; i++) {
            JSONObject x = f.optJSONObject(K[i][0]);
            if (x == null) continue;
            LinearLayout t = Ui.col(a);
            t.setPadding(dp(10), dp(8), dp(10), dp(8));
            Ui.focusable(t, 12, Ui.SURFACE_2);
            final String kk = K[i][0];
            t.setOnClickListener(v -> a.open(new FuelScreen(a, kk)));
            t.addView(Ui.text(a, K[i][1] + "  ›", 12, Ui.MUTED));
            t.addView(Ui.bold(a, x.isNull("self") ? "–" : eur(x.optDouble("self")), 20, Ui.TEXT));
            t.addView(Ui.text(a, "self · servito " + (x.isNull("servito") ? "–" : eur(x.optDouble("servito"))), 11, Ui.FAINT));
            t.addView(Ui.bold(a, "min " + eur(x.optDouble("min")), 11, Ui.GREEN));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (tiles.getChildCount() > 0) lp.setMargins(dp(8), 0, 0, 0);
            tiles.addView(t, lp);
        }
        fuel.addView(Ui.space(a, 1, 6));
        fuel.addView(tiles);
        for (String k : new String[]{"benzina", "diesel"}) {
            JSONObject x = f.optJSONObject(k);
            JSONArray ch = x != null ? x.optJSONArray("near") : null;
            boolean near = ch != null && ch.length() > 0;
            if (!near) ch = x != null ? x.optJSONArray("cheapest") : null;
            if (ch == null) continue;
            fuel.addView(Ui.space(a, 1, 8));
            fuel.addView(Ui.bold(a, (near ? "Più economici vicino a casa (37132, entro 7 km): " : "Dove costa meno in provincia: ") + k, 13, Ui.ACCENT));
            final String kk = k;
            for (int i = 0; i < ch.length(); i++) {
                JSONObject s = ch.optJSONObject(i);
                LinearLayout r = Ui.row(a);
                r.setPadding(dp(4), dp(2), dp(4), dp(2));
                Ui.focusable(r, 8, Ui.SURFACE);
                r.setOnClickListener(v -> a.open(new FuelScreen(a, kk)));
                r.addView(Ui.bold(a, eur(s.optDouble("price")), 12, Ui.GREEN), new LinearLayout.LayoutParams(dp(80), ViewGroup.LayoutParams.WRAP_CONTENT));
                if (s.has("km")) r.addView(Ui.text(a, String.format(Locale.ITALY, "%.1f km", s.optDouble("km")), 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
                r.addView(Ui.oneLine(Ui.text(a, s.optString("name").trim() + " · " + s.optString("addr") + ", " + s.optString("city"), 12, Ui.TEXT)), Ui.weightW(1));
                fuel.addView(r);
            }
        }
        fuel.addView(Ui.text(a, "Mediana dei prezzi comunicati al Ministero alle 8 di oggi · OK su un prezzo o un distributore per vederli in grande, con il grafico.", 10, Ui.FAINT));
    }

    private void renderCosts(JSONArray c) {
        costs.removeAllViews();
        costs.addView(Ui.bold(a, "📊 Costi da tenere d'occhio", 16, Ui.TEXT));
        if (c == null || c.length() == 0) { costs.addView(Ui.text(a, "Dati non disponibili ora.", 12, Ui.FAINT)); return; }
        for (int i = 0; i < c.length(); i++) {
            JSONObject x = c.optJSONObject(i);
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(10), dp(6), dp(10), dp(6));
            Ui.focusable(r, 10, Ui.SURFACE_2);
            LinearLayout h = Ui.row(a);
            h.addView(Ui.bold(a, x.optString("name"), 14, Ui.TEXT), Ui.weightW(1));
            String unit = x.optString("unit");
            h.addView(Ui.bold(a, String.format(Locale.ITALY, "%.2f", x.optDouble("value")).replaceAll(",?0+$", "") + " " + unit, 15, Ui.ACCENT));
            r.addView(h);
            String cmp = "";
            if (!x.isNull("prev")) { double d = x.optDouble("value") - x.optDouble("prev"); cmp += (d > 0 ? "▲ " : d < 0 ? "▼ " : "= ") + String.format(Locale.ITALY, "%+.2f", d) + " dall'ultima rilevazione"; }
            if (!x.isNull("yearAgo")) cmp += " · un anno fa " + String.format(Locale.ITALY, "%.2f", x.optDouble("yearAgo")) + " " + unit;
            r.addView(Ui.text(a, x.optString("note") + (cmp.isEmpty() ? "" : "\n" + cmp) + " · " + x.optString("date"), 11, Ui.MUTED));
            final String nm = x.optString("name"), val = h.getChildCount() > 1 ? ((android.widget.TextView) h.getChildAt(1)).getText().toString() : "", det = x.optString("note") + (cmp.isEmpty() ? "" : "\n" + cmp) + "\nDato del " + x.optString("date");
            r.setOnClickListener(v -> a.open(new BigTextScreen(a, "📊 " + nm, "Costi da tenere d'occhio", new String[][]{{nm, val}, {"Cosa vuol dire", det}}, null)));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(6), 0, 0);
            costs.addView(r, lp);
        }
    }
}
