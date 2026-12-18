package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 📜 Storico lavoro e pensione: anni lavorati, contributi anno per anno, stima indicativa della pensione. Cri e Giulia. */
public class CareerScreen extends Screen {

    private static final int COL = 0xFF4FD1C5;
    private LinearLayout body;
    private String who = "cri";
    private View first;

    public CareerScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📜 Storico lavoro e pensione", "Anni lavorati, contributi anno per anno e quando si potrebbe andare in pensione (stima)", COL));
        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico lo storico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() { load(); }

    private void load() {
        Backend.api("/api/career?who=" + who, 30 * 60_000, (o, s) -> { setUpdated(s, o != null); paint(o); });
    }

    private static String it(String d) { return d != null && d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : ""; }

    private LinearLayout kpi(String label, String value, String sub, int col) {
        LinearLayout c = Ui.panel(a);
        c.addView(Ui.text(a, label, 12, Ui.MUTED));
        c.addView(Ui.bold(a, value, 24, col));
        if (sub != null && !sub.isEmpty()) c.addView(Ui.lines(Ui.text(a, sub, 12, Ui.MUTED), 3));
        return c;
    }

    /** 👩 Il lavoro di Giulia (o di chi ha la scheda "job" in D1): dove, cosa fa, che contratto, notizie. OK per leggere in grande. */
    private void jobBlock(JSONObject j) {
        if (j == null) return;
        LinearLayout b = Ui.panel(a);
        Ui.focusable(b, 14, Ui.SURFACE);
        b.addView(Ui.bold(a, "💼 " + j.optString("where"), 19, COL));
        b.addView(Ui.lines(Ui.text(a, j.optString("role") + (j.optString("hours").isEmpty() ? "" : " · " + j.optString("hours")), 15, Ui.TEXT), 2));
        b.addView(Ui.lines(Ui.text(a, "📑 " + j.optString("ccnl"), 14, Ui.MUTED), 2));
        JSONArray f = j.optJSONArray("facts");
        if (f != null && f.length() > 0) b.addView(Ui.lines(Ui.bold(a, "• " + f.optString(0), 14, 0xFFFFE08A), 2));
        b.addView(Ui.text(a, "OK per leggere tutto in grande ›", 12, Ui.ACCENT));
        java.util.List<String[]> bl = new java.util.ArrayList<>();
        bl.add(new String[]{"Dove lavora", j.optString("where") + "\n" + j.optString("employer")});
        bl.add(new String[]{"Che struttura è", j.optString("kind")});
        bl.add(new String[]{"Cosa fa", j.optString("role") + (j.optString("hours").isEmpty() ? "" : "\n" + j.optString("hours"))});
        bl.add(new String[]{"Il suo contratto", j.optString("ccnl")});
        StringBuilder sb = new StringBuilder();
        for (int i = 0; f != null && i < f.length(); i++) sb.append(i > 0 ? "\n\n" : "").append("• ").append(f.optString(i));
        bl.add(new String[]{"Da sapere", sb.toString()});
        JSONArray n = j.optJSONArray("news");
        StringBuilder ns = new StringBuilder();
        for (int i = 0; n != null && i < Math.min(6, n.length()); i++) ns.append(i > 0 ? "\n" : "").append(n.optJSONObject(i).optBoolean("signed") ? "✍️ " : "📰 ").append(n.optJSONObject(i).optString("title"));
        if (ns.length() > 0) bl.add(new String[]{"Notizie sul contratto della sanità privata", ns.toString()});
        final String t = "💼 " + j.optString("where");
        b.setOnClickListener(v -> a.open(new BigTextScreen(a, t, j.optString("role"), bl.toArray(new String[0][]), null)));
        body.addView(b);
        body.addView(Ui.space(a, 1, 10));
    }

    private void paint(JSONObject o) {
        body.removeAllViews();
        LinearLayout tabs = Ui.row(a);
        View tc = Ui.chip(a, ("cri".equals(who) ? "● " : "") + "👨 Cri", v -> { who = "cri"; load(); });
        View tg = Ui.chip(a, ("giulia".equals(who) ? "● " : "") + "👩 Giulia", v -> { who = "giulia"; load(); });
        tabs.addView(tc);
        tabs.addView(Ui.space(a, 8, 1));
        tabs.addView(tg);
        body.addView(tabs);
        body.addView(Ui.space(a, 1, 10));
        first = "cri".equals(who) ? tc : tg;
        if (o == null) { body.addView(empty("Dati non disponibili")); first.post(first::requestFocus); return; }
        jobBlock(o.optJSONObject("job"));
        if (o.optBoolean("empty")) {
            body.addView(empty("Per " + o.optString("name") + " serve l'estratto conto contributivo INPS (dal sito INPS con SPID): si carica dal PC, in Lavoro › Storico lavoro e pensione."));
            first.post(first::requestFocus);
            return;
        }
        // in alto: i numeri grandi
        LinearLayout row = Ui.row(a);
        int in = o.optInt("startIn", -1);
        LinearLayout k1 = kpi("Anni di lavoro", o.optString("totYearsTxt"), o.optInt("totWeeks") + " settimane di contributi", COL);
        LinearLayout k2 = in > 0 ? kpi("🏥 AOUI Borgo Trento", "tra " + in + " giorni", "dal " + it(o.optString("aouiFrom")), Ui.ORANGE)
                : kpi("🏥 In AOUI da", o.isNull("aouiSpan") ? "oggi" : o.optString("aouiSpan"), "dal " + it(o.optString("aouiFrom")), Ui.GREEN);
        JSONObject P = o.optJSONObject("pension");
        JSONObject pn = P != null ? P.optJSONObject("now") : null;
        JSONObject an = pn != null ? pn.optJSONObject("anticipata") : null;
        LinearLayout k3 = kpi("🧓 Pensione anticipata (stima)", an != null ? an.optString("date").substring(0, 4) : "—", an != null ? "a " + an.optInt("age") + " anni con le regole di oggi" : "", Ui.TEXT);
        for (LinearLayout k : new LinearLayout[]{k1, k2, k3}) {
            LinearLayout.LayoutParams p = Ui.weightW(1);
            p.setMargins(0, 0, dp(10), 0);
            row.addView(k, p);
        }
        body.addView(row);
        body.addView(Ui.space(a, 1, 10));

        // ⏳ conto alla rovescia: anticipata e vecchiaia, grandi; OK per la spiegazione in grande
        JSONArray cd = o.optJSONArray("countdown");
        if (cd != null && cd.length() > 0) {
            LinearLayout cr = Ui.row(a);
            for (int i = 0; i < cd.length(); i++) {
                JSONObject x = cd.optJSONObject(i);
                LinearLayout b = Ui.col(a);
                b.setPadding(dp(14), dp(10), dp(14), dp(10));
                Ui.focusable(b, 14, i == 0 ? 0xFF14261F : Ui.SURFACE);
                b.addView(Ui.bold(a, x.optString("label"), 17, i == 0 ? Ui.GREEN : COL));
                b.addView(Ui.bold(a, "tra " + x.optString("leftTxt"), 24, Ui.TEXT));
                b.addView(Ui.text(a, "il " + it(x.optString("date")) + " · a " + x.optInt("age") + " anni · " + String.format(java.util.Locale.ITALY, "%,d giorni", x.optInt("days")), 14, Ui.MUTED));
                // barra di quanto è già fatto
                FrameLayout bar = new FrameLayout(a);
                bar.setBackground(Ui.round(0xFF22303F, dp(5)));
                View fill = new View(a);
                fill.setBackground(Ui.round(i == 0 ? Ui.GREEN : COL, dp(5)));
                bar.addView(fill, new FrameLayout.LayoutParams(0, dp(10)));
                final int pct = x.optInt("pct");
                bar.post(() -> { ViewGroup.LayoutParams lp = fill.getLayoutParams(); lp.width = bar.getWidth() * pct / 100; fill.setLayoutParams(lp); });
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(10));
                blp.setMargins(0, dp(6), 0, dp(2));
                b.addView(bar, blp);
                b.addView(Ui.text(a, pct + "% del percorso già fatto", 13, Ui.FAINT));
                final String label = x.optString("label"), what = x.optString("what"), when = "Il " + it(x.optString("date")) + ", a " + x.optInt("age") + " anni, con " + x.optInt("contribY") + " anni di contributi.\nMancano " + x.optString("leftTxt") + ".";
                JSONObject tr = x.optJSONObject("todayRules");
                final String today = tr != null ? "Con le regole di oggi, senza gli aumenti futuri: il " + it(tr.optString("date")) + " a " + tr.optInt("age") + " anni." : "";
                b.setOnClickListener(v -> a.open(new BigTextScreen(a, "⏳ " + label, what, new String[][]{{"Quando", when}, {"Regole di oggi", today}, {"Attenzione", "È una stima: suppone di lavorare senza interruzioni e usa gli aumenti previsti di età e contributi (aspettativa di vita). Non è il calcolo INPS; le regole le aggiorna il guardiano ogni mese."}}, null)));
                LinearLayout.LayoutParams p = Ui.weightW(1);
                p.setMargins(0, 0, dp(10), 0);
                cr.addView(b, p);
            }
            body.addView(cr);
            body.addView(Ui.space(a, 1, 10));
        }

        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout L = Ui.col(a), R = Ui.col(a);
        // linea del tempo
        LinearLayout tl = Ui.panel(a);
        Ui.focusable(tl, 14, Ui.SURFACE);
        tl.addView(Ui.bold(a, "🧭 I lavori", 17, COL));
        JSONArray per = o.optJSONArray("periods");
        for (int i = per == null ? -1 : per.length() - 1; i >= 0; i--) {
            JSONObject p = per.optJSONObject(i);
            String span = p.optString("span");
            tl.addView(Ui.space(a, 1, 6));
            tl.addView(Ui.bold(a, p.optString("icon") + "  " + p.optString("employer") + (p.optBoolean("current") ? "  · adesso" : ""), 16, Ui.TEXT));
            tl.addView(Ui.lines(Ui.text(a, p.optString("role") + (p.optString("where").isEmpty() ? "" : " · " + p.optString("where")), 12, Ui.MUTED), 2));
            tl.addView(Ui.text(a, it(p.optString("from")) + " → " + (p.isNull("to") ? (p.optBoolean("started") ? "oggi" : "…") : it(p.optString("to"))) + (span.isEmpty() || "null".equals(span) ? "" : "  ·  " + span) + (p.optInt("regWeeks") > 0 ? "  ·  " + p.optInt("regWeeks") + " settimane" : ""), 13, Ui.TEXT));
        }
        L.addView(tl);
        L.addView(Ui.space(a, 1, 10));
        // pensione
        LinearLayout pc = Ui.panel(a);
        Ui.focusable(pc, 14, Ui.SURFACE);
        pc.addView(Ui.bold(a, "🧓 Pensione: stima indicativa", 17, COL));
        if (P == null) pc.addView(Ui.text(a, "Manca la data di nascita (si aggiunge dal PC)", 13, Ui.MUTED));
        else {
            JSONObject pf = P.optJSONObject("future");
            String[][] rows = {{"anticipata", "🏁 Anticipata"}, {"vecchiaia", "🎂 Vecchiaia"}, {"contributiva", "⏩ Anticipata contributiva"}};
            pc.addView(Ui.text(a, "                                       regole di oggi        con aumenti futuri stimati", 11, Ui.FAINT));
            for (String[] r : rows) {
                JSONObject x = pn != null ? pn.optJSONObject(r[0]) : null, y = pf != null ? pf.optJSONObject(r[0]) : null;
                if (x == null && y == null) continue;
                LinearLayout rr = Ui.row(a);
                rr.addView(Ui.bold(a, r[1], 14, Ui.TEXT), new LinearLayout.LayoutParams(dp(230), -2));
                rr.addView(Ui.text(a, x != null ? it(x.optString("date")) + " (" + x.optInt("age") + " anni)" : "—", 14, Ui.TEXT), new LinearLayout.LayoutParams(dp(200), -2));
                rr.addView(Ui.text(a, y != null ? it(y.optString("date")) + " (" + y.optInt("age") + " anni)" : "—", 14, Ui.MUTED));
                pc.addView(rr);
            }
            pc.addView(Ui.space(a, 1, 6));
            pc.addView(Ui.lines(Ui.text(a, "⚠️ Stima, non è il calcolo INPS: suppone di lavorare senza interruzioni. Regole: " + P.optString("source") + " · aggiornate al " + it(P.optString("rulesAt")) + ". " + P.optString("futureNote"), 11, Ui.FAINT), 5));
        }
        L.addView(pc);
        // anno per anno
        LinearLayout yt = Ui.panel(a);
        Ui.focusable(yt, 14, Ui.SURFACE);
        yt.addView(Ui.bold(a, "📊 Anno per anno", 17, COL));
        JSONArray T = o.optJSONArray("table");
        for (int i = T == null ? -1 : T.length() - 1; i >= 0; i--) {
            JSONObject r = T.optJSONObject(i);
            LinearLayout rr = Ui.row(a);
            rr.addView(Ui.bold(a, String.valueOf(r.optInt("y")), 13, Ui.TEXT), new LinearLayout.LayoutParams(dp(56), -2));
            rr.addView(Ui.text(a, r.optInt("weeks") + (r.optBoolean("est") ? "*" : "") + " sett.", 13, Ui.TEXT), new LinearLayout.LayoutParams(dp(80), -2));
            rr.addView(Ui.text(a, r.optString("totTxt"), 13, Ui.MUTED), new LinearLayout.LayoutParams(dp(150), -2));
            rr.addView(Ui.oneLine(Ui.text(a, r.optString("who"), 12, Ui.FAINT)));
            yt.addView(rr);
        }
        yt.addView(Ui.text(a, "* stima, non ancora nell'estratto INPS", 11, Ui.FAINT));
        R.addView(yt);
        LinearLayout.LayoutParams pl = Ui.weightW(3);
        pl.setMargins(0, 0, dp(10), 0);
        cols.addView(L, pl);
        cols.addView(R, Ui.weightW(2));
        body.addView(cols);
        first.post(first::requestFocus);
    }
}
