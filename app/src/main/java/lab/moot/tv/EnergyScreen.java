package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Locale;

/**
 * Bollette: le mie tariffe bloccate (Octopus luce e gas) confrontate ogni giorno con il prezzo all'ingrosso,
 * per capire se il prezzo fisso conviene ancora. Il confronto è sulla sola materia prima: rete, oneri e tasse sono uguali per tutti.
 */
public class EnergyScreen extends Screen {

    private LinearLayout box;
    private View first;
    private long loadedAt;

    public EnergyScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("💡 Luce, gas e acqua", "Le mie tariffe bloccate confrontate con il mercato di oggi", 0xFFF5C542));
        LinearLayout ebar = Ui.row(a);
        ebar.addView(Ui.chip(a, "🚧 Lavori e interruzioni vicino a casa (Acque Veronesi, Megareti, AGSM AIM)", v -> a.open(new UtilityWorksScreen(a))));
        main.addView(ebar);
        main.addView(Ui.space(a, 1, 8));
        box = Ui.row(a);
        box.setGravity(Gravity.TOP);
        main.addView(box, Ui.weightV(1));
        box.addView(empty("Carico le tariffe…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    private static String e(double v, int dec) { return String.format(Locale.ITALY, "%." + dec + "f €", v); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/energy", 30 * 60_000, (o, saved) -> {
            if (o == null || !o.has("mine")) return;
            setUpdated(saved, true);
            box.removeAllViews();
            first = null;
            JSONObject mine = o.optJSONObject("mine");
            // ---- luce
            JSONObject pw = mine.optJSONObject("power");
            JSONObject mk = o.optJSONObject("power");
            LinearLayout l = panel("⚡ Luce", pw);
            if (pw != null) {
                double my = pw.optDouble("price");
                l.addView(line("Il mio prezzo (fisso 12 mesi)", e(my, 4) + "/kWh", Ui.TEXT));
                l.addView(line("Costi fissi di vendita", e(pw.optDouble("fee"), 0) + "/anno (" + e(pw.optDouble("fee") / 12, 2) + "/mese)", Ui.MUTED));
                if (mk != null && !mk.isNull("avg30")) {
                    double m30 = mk.optDouble("avg30") / 1000, m1 = mk.optDouble("last24") / 1000;
                    l.addView(line("Mercato all'ingrosso, media 30 giorni", e(m30, 4) + "/kWh", Ui.TEXT));
                    l.addView(line("Mercato all'ingrosso, ultime 24 ore", e(m1, 4) + "/kWh", Ui.MUTED));
                    verdict(l, my, m30, "kWh", 100);
                }
                usage(l, pw.optDouble("kwhYear", 0), my, pw.optDouble("fee"), "kWh");
            } else if (mk != null && !mk.isNull("avg30")) { // versione dei miei: solo il mercato
                l.addView(line("Mercato all'ingrosso, media 30 giorni", e(mk.optDouble("avg30") / 1000, 4) + "/kWh", Ui.TEXT));
                l.addView(line("Mercato all'ingrosso, ultime 24 ore", e(mk.optDouble("last24") / 1000, 4) + "/kWh", Ui.MUTED));
                l.addView(Ui.lines(Ui.text(a, "Se in bolletta pagate la materia prima molto sopra questo valore (+ 2-3 cent di margine), conviene guardare un'altra offerta.", 12, Ui.FAINT), 4));
            }
            box.addView(l, lp(0));
            // ---- gas
            JSONObject gs = mine.optJSONObject("gas");
            JSONObject ttf = o.optJSONObject("ttf");
            LinearLayout g = panel("🔥 Gas", gs);
            if (gs != null) {
                double my = gs.optDouble("price");
                g.addView(line("Il mio prezzo (fisso 12 mesi)", e(my, 3) + "/Smc", Ui.TEXT));
                g.addView(line("Costi fissi di vendita", e(gs.optDouble("fee"), 0) + "/anno (" + e(gs.optDouble("fee") / 12, 2) + "/mese)", Ui.MUTED));
                if (ttf != null && !ttf.isNull("value")) {
                    double smc = ttf.optDouble("value") * 0.010573; // 1 Smc ≈ 10,57 kWh
                    g.addView(line("Mercato all'ingrosso (TTF) oggi", e(smc, 3) + "/Smc", Ui.TEXT));
                    verdict(g, my, smc, "Smc", 100);
                }
                usage(g, gs.optDouble("smcYear", 0), my, gs.optDouble("fee"), "Smc");
            } else if (ttf != null && !ttf.isNull("value")) {
                g.addView(line("Mercato all'ingrosso (TTF) oggi", e(ttf.optDouble("value") * 0.010573, 3) + "/Smc", Ui.TEXT));
                g.addView(Ui.lines(Ui.text(a, "Il prezzo del gas in bolletta (materia prima) di solito sta 5-15 cent sopra questo valore.", 12, Ui.FAINT), 4));
            }
            box.addView(g, lp(1));
            // ---- acqua
            JSONObject wt = mine.optJSONObject("water");
            LinearLayout w = panel("💧 Acqua", wt);
            w.addView(Ui.text(a, wt != null ? wt.optString("note") : "A Verona l'acqua la gestisce Acque Veronesi: tariffa a scaglioni, più consumi più costa il metro cubo.", 12, Ui.MUTED));
            TextView n = Ui.text(a, "Il confronto riguarda solo la materia prima: in bolletta si aggiungono trasporto, oneri di sistema, accise e IVA, uguali con ogni fornitore. Il prezzo all'ingrosso cambia ogni giorno, il tuo resta fermo per 12 mesi.", 11, Ui.FAINT);
            n.setPadding(0, dp(12), 0, 0);
            w.addView(n);
            box.addView(w, lp(2));
        });
    }

    private LinearLayout.LayoutParams lp(int i) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (i > 0) p.setMargins(dp(12), 0, 0, 0);
        return p;
    }

    private LinearLayout panel(String title, JSONObject x) {
        LinearLayout p = Ui.panel(a);
        Ui.focusable(p, 14, Ui.SURFACE);
        if (first == null) first = p;
        p.addView(Ui.bold(a, title, 18, Ui.TEXT));
        if (x != null && !x.optString("supplier").isEmpty()) p.addView(Ui.text(a, x.optString("supplier") + (x.optString("offer").isEmpty() ? "" : " · " + x.optString("offer")), 12, Ui.ACCENT));
        p.addView(Ui.space(a, 1, 8));
        return p;
    }

    private View line(String k, String v, int col) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(Ui.text(a, k, 12, Ui.MUTED), Ui.weightW(1));
        r.addView(Ui.bold(a, v, 13, col));
        return r;
    }

    /** Conviene ancora il fisso? Differenza per 100 unità sulla sola materia prima. */
    private void verdict(LinearLayout p, double mine, double market, String unit, int per) {
        double diff = (market - mine) * per;
        TextView t = Ui.bold(a, diff >= 0
                ? String.format(Locale.ITALY, "✅ Il tuo fisso conviene: risparmi circa %.2f € ogni %d %s rispetto al mercato", diff, per, unit)
                : String.format(Locale.ITALY, "ℹ️ Oggi il mercato è più basso di %.2f € ogni %d %s: valuta alla scadenza dei 12 mesi", -diff, per, unit), 13, diff >= 0 ? Ui.GREEN : Ui.ORANGE);
        t.setPadding(0, dp(8), 0, 0);
        p.addView(t);
    }

    private void usage(LinearLayout p, double year, double price, double fee, String unit) {
        TextView t;
        if (year > 0) t = Ui.text(a, String.format(Locale.ITALY, "Con %,.0f %s l'anno: materia prima + vendita ≈ %,.0f €/anno (%,.0f €/mese), più rete, oneri e tasse.", year, unit, year * price + fee, (year * price + fee) / 12), 12, Ui.TEXT);
        else t = Ui.text(a, "Dimmi i consumi annui (" + unit + ", li trovi in bolletta) e calcolo la spesa al mese.", 11, Ui.FAINT);
        t.setPadding(0, dp(8), 0, 0);
        p.addView(t);
    }
}
