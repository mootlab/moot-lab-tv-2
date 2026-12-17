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
 * 🔌 Auto elettrica: conviene? Il conto fatto con il diesel di oggi, i nostri km e il consumo vero dai pieni
 * (che arrivano dal PC o da Telegram: "pieno 50 1,689 km 123400"). Le impostazioni si cambiano dal PC.
 */
public class EvScreen extends Screen {

    private static final int EV = 0xFF60A5FA;
    private LinearLayout body;
    private View first;

    public EvScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🔌 Auto elettrica: conviene?", "Diesel di oggi contro corrente di casa e colonnine · i numeri si cambiano dal PC (Benzina e auto elettrica)", EV));
        ScrollView sc = new ScrollView(a);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Faccio i conti…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/fuel", 10 * 60_000, (o, saved) -> {
            if (o == null || o.optJSONObject("ev") == null) return;
            setUpdated(o.optLong("at", saved), true);
            render(o);
        });
    }

    private static String e0(double v) { return String.format(Locale.ITALY, "%,.0f €", v); }
    private static String e2(double v) { return String.format(Locale.ITALY, "%.2f €", v); }

    private void render(JSONObject o) {
        body.removeAllViews();
        first = null;
        JSONObject ev = o.optJSONObject("ev"), c = ev.optJSONObject("cfg"), p = ev.optJSONObject("per100"), y = ev.optJSONObject("year"), m = ev.optJSONObject("perMonth");
        double pay = ev.optDouble("payback", -1);
        LinearLayout v = block(pay >= 0 && pay <= 9 ? 0xFF14261F : 0xFF2A2412);
        v.addView(Ui.bold(a, ev.optString("verdict"), 22, pay >= 0 && pay <= 9 ? Ui.GREEN : Ui.ORANGE));
        v.addView(Ui.text(a, String.format(Locale.ITALY, "%,d km all'anno %s · diesel %.1f l/100 km %s a %.3f €/l", ev.optInt("kmYear"), ev.optBoolean("kmFromLog") ? "(dai tuoi pieni)" : "(stima)", ev.optDouble("l100"), ev.optBoolean("l100FromLog") ? "(consumo vero dai pieni)" : "(stima)", ev.optDouble("dieselPrice")), 15, Ui.MUTED));

        LinearLayout row = Ui.row(a);
        row.addView(box("Ogni 100 km · diesel", e2(p.optDouble("diesel")), "", 0xFFFF7B7B), Ui.weightW(1));
        row.addView(Ui.space(a, 10, 1));
        row.addView(box("Ogni 100 km · elettrica", e2(p.optDouble("evMix")), "casa " + e2(p.optDouble("evHome")) + " · colonnina " + e2(p.optDouble("evPublic")), Ui.GREEN), Ui.weightW(1));
        row.addView(Ui.space(a, 10, 1));
        row.addView(box("Al mese", e0(m.optDouble("diesel")) + " → " + e0(m.optDouble("ev")), "solo carburante / corrente", Ui.ACCENT), Ui.weightW(1));
        add(row);

        LinearLayout t = block(Ui.SURFACE);
        t.addView(Ui.bold(a, "📋 Un anno, voce per voce", 19, Ui.TEXT));
        t.addView(line("Carburante / corrente", e0(y.optDouble("fuelDiesel")), e0(y.optDouble("fuelEv"))));
        t.addView(line("Manutenzione (tagliandi, olio, freni, frizione)", e0(y.optDouble("maintDiesel")), e0(y.optDouble("maintEv"))));
        t.addView(line("Bollo (Veneto)", e0(y.optDouble("bolloDiesel")), "0 € per " + c.optInt("bolloEvYears") + " anni"));
        t.addView(Ui.space(a, 1, 6));
        t.addView(Ui.bold(a, "Risparmio all'anno: " + e0(y.optDouble("saving")) + "   ·   in 5 anni " + e0(ev.optDouble("in5")) + "   ·   in 10 anni " + e0(ev.optDouble("in10")), 18, Ui.GREEN));
        t.addView(Ui.text(a, "Senza contare la differenza di prezzo dell'auto (" + e0(c.optDouble("extraPrice")) + ") e la wallbox (" + e0(c.optDouble("wallbox")) + "): con quelle rientri in " + (pay >= 0 ? String.format(Locale.ITALY, "%.1f anni", pay) : "mai, con questi numeri") + ".", 15, Ui.MUTED));
        if (!ev.isNull("breakEven8")) t.addView(Ui.text(a, String.format(Locale.ITALY, "Per rientrare in 8 anni servirebbero circa %,d km all'anno.", ev.optInt("breakEven8")), 15, Ui.MUTED));
        add(t);

        // i miei pieni
        JSONObject st = o.optJSONObject("stats");
        JSONArray log = o.optJSONArray("log");
        LinearLayout lg = block(Ui.SURFACE);
        lg.addView(Ui.bold(a, "⛽ I miei pieni", 19, Ui.TEXT));
        if (st != null) lg.addView(Ui.text(a, "Ultimi 12 mesi: " + e0(st.optDouble("spent12")) + " · " + String.format(Locale.ITALY, "%.0f litri", st.optDouble("liters12"))
                + (st.isNull("l100") ? " · per il consumo vero servono due pieni con i km" : String.format(Locale.ITALY, " · consumo vero %.1f l/100 km", st.optDouble("l100"))), 15, Ui.MUTED));
        for (int i = 0; log != null && i < Math.min(8, log.length()); i++) {
            JSONObject x = log.optJSONObject(i);
            String d = x.optString("d");
            lg.addView(Ui.text(a, (d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : d) + "   " + (x.isNull("eur") ? "" : e2(x.optDouble("eur")))
                    + (x.isNull("l") ? "" : String.format(Locale.ITALY, " · %.1f l", x.optDouble("l"))) + (x.isNull("ppl") ? "" : String.format(Locale.ITALY, " · %.3f €/l", x.optDouble("ppl")))
                    + (x.isNull("km") ? "" : String.format(Locale.ITALY, " · %,d km", x.optInt("km"))), 16, Ui.TEXT));
        }
        if (log == null || log.length() == 0) lg.addView(Ui.text(a, "Nessun pieno ancora.", 15, Ui.FAINT));
        lg.addView(Ui.space(a, 1, 6));
        lg.addView(Ui.bold(a, "Quando fai il pieno scrivi al bot:  pieno 50 1,689 km 123400", 16, 0xFFFFE08A));
        lg.addView(Ui.text(a, "Euro, prezzo al litro e contachilometri: bastano anche solo gli euro. Oppure dal PC → Benzina e auto elettrica.", 14, Ui.FAINT));
        add(lg);

        JSONArray notes = ev.optJSONArray("notes");
        LinearLayout n = block(Ui.SURFACE);
        n.addView(Ui.bold(a, "ℹ️ Cosa c'è nel conto e cosa no", 17, Ui.TEXT));
        for (int i = 0; notes != null && i < notes.length(); i++) n.addView(Ui.lines(Ui.text(a, "• " + notes.optString(i), 15, Ui.MUTED), 4));
        add(n);
    }

    private View line(String what, String d, String e) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(4), 0, dp(4));
        r.addView(Ui.text(a, what, 16, Ui.TEXT), Ui.weightW(1));
        r.addView(Ui.bold(a, d, 17, 0xFFFF7B7B), new LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.bold(a, e, 17, Ui.GREEN), new LinearLayout.LayoutParams(dp(190), ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private LinearLayout block(int bg) {
        LinearLayout b = Ui.panel(a);
        Ui.focusable(b, 14, bg);
        if (first == null) first = b;
        return b;
    }

    private View box(String label, String v, String sub, int color) {
        LinearLayout b = Ui.col(a);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        Ui.focusable(b, 14, Ui.SURFACE);
        if (first == null) first = b;
        b.addView(Ui.text(a, label, 15, Ui.MUTED));
        b.addView(Ui.bold(a, v, 28, color));
        if (!sub.isEmpty()) b.addView(Ui.text(a, sub, 13, Ui.FAINT));
        return b;
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, 0);
        body.addView(v, lp);
    }
}
