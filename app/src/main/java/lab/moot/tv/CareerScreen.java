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

    private static long dayNo(String iso) {
        try { java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US); f.setTimeZone(java.util.TimeZone.getTimeZone("UTC")); return f.parse(iso).getTime() / 86400000L; } catch (Exception e) { return 0; }
    }

    private static String eur(double v) { return "€ " + String.format(java.util.Locale.ITALY, "%,d", Math.round(v)); }

    /** 👫 Cri e Giulia vicini: tra quanto va in pensione ciascuno (anticipata e vecchiaia) e chi va prima. */
    private void bothBlock(LinearLayout holder, JSONObject c, JSONObject g) {
        holder.removeAllViews();
        JSONArray cc = c.optJSONArray("countdown"), gc = g.optJSONArray("countdown");
        if (cc == null || gc == null || cc.length() == 0 || gc.length() == 0) return;
        LinearLayout box = Ui.panel(a);
        Ui.focusable(box, 14, 0xFF1A2230);
        JSONObject ca = cc.optJSONObject(0), ga = gc.optJSONObject(0);
        boolean criFirst = ca.optString("date").compareTo(ga.optString("date")) <= 0;
        double gap = Math.abs(dayNo(ca.optString("date")) - dayNo(ga.optString("date"))) / 365.25;
        box.addView(Ui.bold(a, "👫 Chi va prima in pensione: " + (criFirst ? c.optString("name") : g.optString("name")) + (gap >= 0.1 ? String.format(java.util.Locale.ITALY, ", circa %.1f anni prima", gap) : ""), 18, 0xFFF5C542));
        LinearLayout row = Ui.row(a);
        StringBuilder big = new StringBuilder();
        for (JSONObject P : new JSONObject[]{c, g}) {
            LinearLayout col = Ui.col(a);
            col.setPadding(0, dp(6), dp(16), 0);
            String nm = ("giulia".equals(P.optString("who")) ? "👩 " : "👨 ") + P.optString("name");
            col.addView(Ui.bold(a, nm, 17, Ui.TEXT));
            JSONArray L = P.optJSONArray("countdown");
            big.append(nm).append("\n");
            for (int i = 0; L != null && i < L.length(); i++) {
                JSONObject x = L.optJSONObject(i);
                col.addView(Ui.text(a, x.optString("label"), 13, Ui.MUTED));
                col.addView(Ui.bold(a, "tra " + x.optString("leftTxt"), 19, i == 0 ? Ui.GREEN : 0xFFF5C542));
                col.addView(Ui.text(a, "il " + it(x.optString("date")) + " a " + x.optInt("age") + " anni · " + x.optInt("pct") + "% fatto", 12, Ui.FAINT));
                big.append(x.optString("label")).append(": tra ").append(x.optString("leftTxt")).append(", il ").append(it(x.optString("date"))).append(" a ").append(x.optInt("age")).append(" anni\n");
            }
            big.append("\n");
            row.addView(col, Ui.weightW(1));
        }
        box.addView(row);
        final String txt = big.toString().trim();
        box.setOnClickListener(v -> a.open(new BigTextScreen(a, "👫 Cri e Giulia: la pensione", "Stime con le regole di oggi e gli aumenti previsti", new String[][]{{"Conti alla rovescia", txt}, {"Attenzione", "Supponiamo di lavorare senza pause da oggi in poi. Le date vere le dà il simulatore INPS \"La mia pensione futura\"."}}, null)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(10));
        holder.addView(box, lp);
    }

    /** 💰 Montante INPS (il salvadanaio della pensione) e importo indicativo. OK per leggere in grande. */
    private void montBlock(JSONObject I, String name) {
        if (I == null) return;
        LinearLayout b = Ui.panel(a);
        Ui.focusable(b, 14, Ui.SURFACE);
        b.addView(Ui.bold(a, "💰 Il salvadanaio della pensione · " + name, 17, COL));
        b.addView(Ui.bold(a, eur(I.optDouble("montante")), 30, Ui.GREEN));
        b.addView(Ui.text(a, "montante INPS al " + it(I.optString("to")) + " · " + I.optInt("weeksRight") + " settimane per il diritto, " + I.optInt("weeksCalc") + " per l'importo", 13, Ui.MUTED));
        JSONArray est = I.optJSONArray("est");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; est != null && i < est.length(); i++) {
            JSONObject x = est.optJSONObject(i);
            String l = x.optString("label") + " (" + x.optInt("age") + " anni): circa " + eur(x.optDouble("monthGross")) + " lordi al mese";
            b.addView(Ui.text(a, l, 15, Ui.TEXT));
            sb.append(l).append(" · montante stimato ").append(eur(x.optDouble("montante"))).append(", coefficiente ").append(String.valueOf(x.optDouble("coef")).replace('.', ',')).append("%\n");
        }
        b.addView(Ui.text(a, "OK per la spiegazione in grande ›", 12, Ui.ACCENT));
        JSONArray F = I.optJSONArray("funds");
        StringBuilder fs = new StringBuilder();
        for (int i = 0; F != null && i < F.length(); i++) fs.append(F.optJSONObject(i).optString("name")).append(": ").append(F.optJSONObject(i).optInt("weeks")).append(" settimane\n");
        final String[][] bl = {
                {"Cos'è il montante", "È il salvadanaio della pensione: tutti i contributi versati, rivalutati ogni anno. Nel sistema contributivo la pensione = montante × un coefficiente che cresce con l'età in cui si va."},
                {"Oggi", eur(I.optDouble("montante")) + " al " + it(I.optString("to")) + "\n" + fs.toString().trim() + (I.optDouble("yearContrib", 0) > 0 ? "\nOgni anno si aggiungono circa " + eur(I.optDouble("yearContrib")) + " (33% dello stipendio lordo)." : "")},
                {"Quanto potrebbe prendere", sb.toString().trim()},
                {"Attenzione", I.optString("note")}};
        b.setOnClickListener(v -> a.open(new BigTextScreen(a, "💰 Pensione di " + name, "Montante e stima dell'importo", bl, null)));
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
        // 👫 chi va prima: i due conti alla rovescia uno accanto all'altro
        final LinearLayout both = Ui.row(a);
        body.addView(both);
        final JSONObject me = o;
        final String other = "cri".equals(who) ? "giulia" : "cri";
        Backend.api("/api/career?who=" + other, 30 * 60_000, (o2, s2) -> { if (o2 != null) bothBlock(both, "cri".equals(who) ? me : o2, "cri".equals(who) ? o2 : me); });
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
        montBlock(o.optJSONObject("inps"), o.optString("name"));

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
        yt.addView(Ui.lines(Ui.text(a, "* stima, non ancora nell'estratto INPS. " + o.optString("weeksNote"), 11, Ui.FAINT), 4));
        R.addView(yt);
        LinearLayout.LayoutParams pl = Ui.weightW(3);
        pl.setMargins(0, 0, dp(10), 0);
        cols.addView(L, pl);
        cols.addView(R, Ui.weightW(2));
        body.addView(cols);
        first.post(first::requestFocus);
    }
}
