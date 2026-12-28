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
 * 💶 Il mio stipendio in AOUI: netto stimato al mese, cosa cambia col nuovo contratto, quanto posso crescere
 * restando OTS magazziniere o passando di area, e i rami di carriera con i requisiti. Solo nella nostra app.
 * Il calcolo diventa preciso quando Cri manda la prima busta paga (valori in D1 "salary_cfg").
 */
public class SalaryScreen extends Screen {

    private static final int C = 0xFF4FD1C5, RED = 0xFFFF5A5A;
    private String tab;
    private LinearLayout body, tabs;
    private View first;
    private JSONObject data;

    public SalaryScreen(MainActivity a, String tab) { super(a); this.tab = tab; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("💶 Stipendio, contratto e carriera", "Netto stimato · nuovo contratto · quanto posso crescere · che strade ci sono in ospedale", C));
        tabs = Ui.row(a);
        main.addView(tabs);
        main.addView(Ui.space(a, 1, 8));
        ScrollView sc = new ScrollView(a);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Faccio i conti…"));
        paintTabs();
        return root;
    }

    private void paintTabs() {
        tabs.removeAllViews();
        String[][] T = {{"netto", "💶 Il mio netto"}, {"contratto", "📑 Il mio contratto"}, {"crescita", "📈 Quanto posso crescere"}, {"carriera", "🧭 Strade in ospedale"}, {"benefit", "🎁 Benefit e tutele"}};
        for (String[] t : T) {
            TextView c = Ui.chip(a, (t[0].equals(tab) ? "● " : "") + t[1], v -> { tab = t[0]; paintTabs(); render(); });
            if (t[0].equals(tab)) first = c;
            tabs.addView(c);
            tabs.addView(Ui.space(a, 8, 1));
        }
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/stipendio", 30 * 60_000, (o, saved) -> {
            if (o == null || o.optJSONObject("now") == null) return;
            data = o;
            setUpdated(o.optLong("at", saved), true);
            render();
        });
    }

    private static String e(double v) { return String.format(Locale.ITALY, "%,.0f €", v); }

    private void render() {
        if (data == null) return;
        body.removeAllViews();
        switch (tab) {
            case "contratto": contract(); break;
            case "crescita": growth(); break;
            case "carriera": paths(); break;
            case "benefit": benefits(); break;
            default: net();
        }
    }

    private void net() {
        JSONObject n = data.optJSONObject("now"), af = data.optJSONObject("after"), c = data.optJSONObject("contract");
        LinearLayout row = Ui.row(a);
        boolean nw = data.optBoolean("newActive");
        JSONObject od = data.optJSONObject("old");
        row.addView(box(nw ? "Netto al mese da febbraio 2027" : "Netto al mese, oggi", "~" + e(n.optDouble("month")), "lordo " + e(n.optDouble("monthLordo")) + " al mese · 13 mensilità", Ui.GREEN), Ui.weightW(1));
        row.addView(Ui.space(a, 10, 1));
        if (nw && od != null) row.addView(box("Rispetto al contratto vecchio", "+" + c.optInt("plusMonthNet") + " €", "netti al mese (prima ~" + e(od.optDouble("month")) + ")", C), Ui.weightW(1));
        else row.addView(box("Col nuovo contratto (2027)", "~" + e(af.optDouble("month")), "+" + c.optInt("plusMonthNet") + " € netti al mese", C), Ui.weightW(1));
        row.addView(Ui.space(a, 10, 1));
        JSONObject nx = data.optJSONObject("next");
        if (nx != null) {
            View b3 = box("🔮 Col contratto 2028-30 (stima)", "~" + e(nx.optDouble("month")), "+" + nx.optInt("plus") + " € al mese · " + nx.optString("from"), 0xFFFFE08A);
            final String nt = nx.optString("note");
            b3.setOnClickListener(v -> a.open(new BigTextScreen(a, "🔮 Contratto 2028-2030", "Quanto potresti prendere in più (stima)", new String[][]{{"In breve", "Circa " + e(nx.optDouble("month")) + " netti al mese, cioè +" + nx.optInt("plus") + " € rispetto a febbraio 2027, senza contare i differenziali."}, {"Da dove viene", nt}}, null)));
            row.addView(b3, Ui.weightW(1));
        } else row.addView(box("Netto in un anno", "~" + e(n.optDouble("net")), "lordo " + e(n.optDouble("gross")) + " con premio", 0xFFFFE08A), Ui.weightW(1));
        add(row);
        LinearLayout t = block();
        t.addView(Ui.bold(a, "📋 Da lordo a netto, in un anno (stima)", 19, Ui.TEXT));
        t.addView(line("Lordo (tabellare × 13 + premio)", e(n.optDouble("gross"))));
        t.addView(line("− Contributi pensione (circa 9%)", e(n.optDouble("contrib"))));
        if (n.optInt("cut") > 0) t.addView(line("− Riduzione TFR dipendenti pubblici (2%)", e(n.optDouble("cut"))));
        t.addView(line("− IRPEF (dopo le detrazioni)", e(n.optDouble("irpef"))));
        t.addView(line("− Addizionali Veneto e Verona", e(n.optDouble("add"))));
        if (n.optDouble("bonus") > 0) t.addView(line("+ Bonus cuneo fiscale", e(n.optDouble("bonus"))));
        t.addView(line("= Netto", e(n.optDouble("net"))));
        t.addView(Ui.text(a, "Trattenute totali circa " + String.format(Locale.ITALY, "%.1f%%", n.optDouble("taxRate")) + " del lordo. Senza il premio annuo il netto è circa " + e(data.optJSONObject("nowNoPremio").optDouble("month")) + " al mese.", 15, Ui.MUTED));
        add(t);
        LinearLayout p = block();
        p.addView(Ui.bold(a, data.optBoolean("fromPayslip") ? "✅ Calcolo corretto con la tua busta paga" : "⏳ È una stima", 18, data.optBoolean("fromPayslip") ? Ui.GREEN : Ui.ORANGE));
        JSONArray notes = data.optJSONArray("notes");
        for (int i = 0; notes != null && i < notes.length(); i++) p.addView(Ui.lines(Ui.text(a, "• " + notes.optString(i), 15, Ui.MUTED), 3));
        p.addView(Ui.text(a, "Quando arriva la prima busta paga AOUI, mandamela: correggo tutto e diventa preciso.", 15, Ui.TEXT));
        add(p);
    }

    private void contract() {
        JSONObject c = data.optJSONObject("contract"), st = c.optJSONObject("status");
        LinearLayout s = block();
        s.addView(Ui.bold(a, "📑 " + c.optString("name"), 20, Ui.TEXT));
        s.addView(Ui.lines(Ui.bold(a, st.optString("text"), 18, st.optInt("step") >= 4 ? Ui.GREEN : 0xFFFFE08A), 3));
        if (!st.optString("convocation").isEmpty()) s.addView(Ui.lines(Ui.bold(a, "📅 " + st.optString("convocation"), 18, RED), 3));
        s.addView(Ui.space(a, 1, 6));
        JSONArray ms = c.optJSONArray("milestones");
        for (int i = 0; ms != null && i < ms.length(); i++) {
            JSONObject m = ms.optJSONObject(i);
            String d = m.optString("d");
            s.addView(Ui.text(a, (m.optBoolean("done") ? "✅ " : "⬜ ") + (d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) + " · " : "") + m.optString("t"), 16, m.optBoolean("done") ? Ui.TEXT : Ui.MUTED));
        }
        add(s);
        LinearLayout m = block();
        m.addView(Ui.bold(a, st.optInt("step") >= 3 ? "💶 Per te: entri già con lo stipendio nuovo" : "💶 Per te, se e quando firmano", 19, Ui.TEXT));
        TextView big = Ui.bold(a, "+" + c.optInt("plusMonthNet") + " € netti al mese", 30, Ui.GREEN);
        m.addView(big);
        m.addView(Ui.text(a, "Dal " + c.optString("from") + " · +" + e(c.optDouble("plusYearGross")) + " lordi in un anno sul tabellare", 15, Ui.MUTED));
        m.addView(Ui.lines(Ui.text(a, c.optString("arrears"), 15, Ui.MUTED), 3));
        add(m);
        LinearLayout b = block();
        b.addView(Ui.bold(a, "🎁 Cosa porta il contratto (oltre all'aumento)", 18, Ui.TEXT));
        JSONArray bn = c.optJSONArray("benefits");
        for (int i = 0; bn != null && i < bn.length(); i++) b.addView(Ui.lines(Ui.text(a, "• " + bn.optString(i), 15, Ui.TEXT), 3));
        add(b);
        body.addView(SportViews.section(a, "📰 Notizie solo sul tuo contratto (comparto sanità, non medici e dirigenti)"));
        JSONArray nw = c.optJSONArray("news");
        for (int i = 0; nw != null && i < nw.length(); i++) {
            JSONObject x = nw.optJSONObject(i);
            TextView t = Ui.lines(Ui.text(a, "📰 " + x.optString("title") + "  · " + x.optString("source"), 16, Ui.TEXT), 2);
            t.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(t, 10, Ui.SURFACE);
            final Rss.Item ri = new Rss.Item();
            ri.title = x.optString("title"); ri.link = x.optString("link"); ri.source = x.optString("source");
            t.setOnClickListener(v -> a.open(new ArticleScreen(a, ri)));
            add(t);
        }
        if (nw == null || nw.length() == 0) body.addView(Ui.text(a, "Nessuna notizia recente.", 15, Ui.FAINT));
        body.addView(Ui.text(a, "Quando cambia qualcosa (certificazione, data della firma, firma definitiva) ti scrivo su Telegram.", 13, Ui.FAINT));
    }

    private void growth() {
        JSONObject g = data.optJSONObject("growth");
        LinearLayout gr = block();
        gr.addView(Ui.bold(a, "📈 Quanto posso arrivare a prendere · OK per il grafico", 20, C));
        JSONObject tp = g.optJSONObject("top");
        if (tp != null) gr.addView(Ui.lines(Ui.text(a, "Fino a circa " + top(tp, "stay") + " restando nel tuo ruolo · " + top(tp, "ass") + " da assistente · " + top(tp, "inc") + " da assistente con un incarico (netti al mese, a soldi di oggi).", 16, Ui.TEXT), 3));
        gr.setOnClickListener(v -> a.open(new GrowthScreen(a, data)));
        if (first == null) first = gr;
        add(gr);
        LinearLayout h = block();
        h.addView(Ui.bold(a, "📈 Restando OTS magazziniere", 19, Ui.TEXT));
        h.addView(Ui.lines(Ui.text(a, String.format(Locale.ITALY, "Ogni differenziale economico vale circa %s lordi l'anno (≈ +%d € netti al mese) e di solito arriva ogni %d anni, fino a %d. In più gli aumenti dei contratti futuri.", e(g.optDouble("depValue")), g.optInt("depMonthNet"), g.optInt("depEvery"), g.optInt("depMax")), 16, Ui.MUTED), 3));
        h.addView(Ui.lines(Ui.text(a, "Passando all'area degli assistenti (ipotesi: dopo 5 anni): circa +" + g.optInt("assMonthNet") + " € netti al mese subito, poi i suoi differenziali (più alti).", 16, Ui.MUTED), 3));
        add(h);
        LinearLayout t = block();
        LinearLayout hd = Ui.row(a);
        hd.addView(Ui.bold(a, "Anno", 15, Ui.MUTED), new LinearLayout.LayoutParams(dp(90), ViewGroup.LayoutParams.WRAP_CONTENT));
        hd.addView(Ui.bold(a, "Restando OTS (netto/mese)", 15, Ui.MUTED), Ui.weightW(1));
        hd.addView(Ui.bold(a, "Da assistente (netto/mese)", 15, Ui.MUTED), Ui.weightW(1));
        hd.addView(Ui.bold(a, "Assistente + incarico", 15, Ui.MUTED), Ui.weightW(1));
        t.addView(hd);
        JSONArray ys = g.optJSONArray("years");
        for (int i = 0; ys != null && i < ys.length(); i++) {
            JSONObject y = ys.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setPadding(0, dp(3), 0, dp(3));
            r.addView(Ui.bold(a, String.valueOf(y.optInt("y")), 17, Ui.TEXT), new LinearLayout.LayoutParams(dp(90), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.text(a, e(y.optDouble("stayMonth")) + (y.optInt("dep") > 0 ? "  (" + y.optInt("dep") + " diff.)" : ""), 17, Ui.TEXT), Ui.weightW(1));
            r.addView(Ui.text(a, y.isNull("assMonth") ? "–" : e(y.optDouble("assMonth")), 17, y.isNull("assMonth") ? Ui.FAINT : Ui.GREEN), Ui.weightW(1));
            r.addView(Ui.text(a, y.isNull("incMonth") ? "–" : e(y.optDouble("incMonth")), 17, y.isNull("incMonth") ? Ui.FAINT : 0xFFFFE08A), Ui.weightW(1));
            t.addView(r);
        }
        t.addView(Ui.lines(Ui.text(a, g.optString("note", "Cifre di oggi, senza notti, festivi o straordinari."), 13, Ui.FAINT), 4));
        add(t);
    }

    /** 🎁 Benefit, premi e tutele: ✅ sicuro · 🔎 da verificare in AOUI · ❌ non c'è. OK su una voce per leggerla in grande. */
    private void benefits() {
        JSONObject bd = data.optJSONObject("benefits");
        if (bd == null) { body.addView(empty("Benefit non disponibili")); return; }
        LinearLayout i0 = block();
        i0.addView(Ui.lines(Ui.bold(a, "Cosa hai lavorando nella sanità pubblica, e cosa c'è in AOUI. " + bd.optString("legend") + ". OK su una voce per leggerla tutta.", 16, Ui.TEXT), 4));
        add(i0);
        JSONArray gs = bd.optJSONArray("groups");
        for (int g = 0; gs != null && g < gs.length(); g++) {
            JSONObject gr = gs.optJSONObject(g);
            body.addView(SportViews.section(a, gr.optString("name")));
            JSONArray it = gr.optJSONArray("items");
            for (int i = 0; it != null && i < it.length(); i++) {
                JSONObject x = it.optJSONObject(i);
                String st = x.optString("state");
                String mark = st.equals("ok") ? "✅" : st.equals("no") ? "❌" : "🔎";
                int col = st.equals("ok") ? Ui.GREEN : st.equals("no") ? RED : Ui.ORANGE;
                LinearLayout b = block();
                LinearLayout h = Ui.row(a);
                h.setGravity(Gravity.CENTER_VERTICAL);
                h.addView(Ui.bold(a, Ui.emo(x.optString("icon")) + " " + x.optString("title"), 19, Ui.TEXT), Ui.weightW(1));
                h.addView(Ui.bold(a, mark, 20, col));
                b.addView(h);
                b.addView(Ui.lines(Ui.text(a, x.optString("short"), 16, Ui.MUTED), 3));
                JSONArray d = x.optJSONArray("detail");
                int n = d == null ? 0 : d.length();
                final String[][] bl = new String[n + 1][];
                bl[0] = new String[]{"In breve", x.optString("short")};
                for (int j = 0; j < n; j++) { JSONArray y = d.optJSONArray(j); bl[j + 1] = new String[]{y.optString(0), y.optString(1)}; }
                final String tt = Ui.emo(x.optString("icon")) + " " + x.optString("title"), sub = mark + " " + (st.equals("ok") ? "sicuro (contratto o legge)" : st.equals("no") ? "non c'è" : "c'è, ma cifre e regole le decide l'AOUI");
                b.setOnClickListener(v -> a.open(new BigTextScreen(a, tt, sub, bl, null)));
                add(b);
            }
        }
        JSONArray acts = bd.optJSONArray("acts");
        if (acts != null && acts.length() > 0) {
            body.addView(SportViews.section(a, "📰 Dalle delibere AOUI (welfare e contratto)"));
            for (int i = 0; i < acts.length(); i++) {
                JSONObject x = acts.optJSONObject(i);
                LinearLayout b = block();
                b.addView(Ui.lines(Ui.bold(a, x.optString("kind") + " n. " + x.optString("n") + " del " + x.optString("date"), 15, C), 1));
                b.addView(Ui.lines(Ui.text(a, x.optString("title"), 16, Ui.TEXT), 3));
                final String tt = x.optString("kind") + " n. " + x.optString("n"), sub = "del " + x.optString("date"), tx = x.optString("title"), pdf = x.optString("pdf");
                b.setOnClickListener(v -> a.open(new BigTextScreen(a, "📰 " + tt, sub, new String[][]{{"Oggetto", tx}, {"Cosa vuol dire per te", "Scrivimi in chat e la leggiamo insieme: ti dico se c'è un premio, un'agevolazione o un cambiamento che vi riguarda."}}, pdf)));
                add(b);
            }
        }
        body.addView(Ui.text(a, "Informazioni dal contratto nazionale e da fonti pubbliche. Le controllo e aggiorno ogni mese; con la prima busta paga metto le cifre vere.", 13, Ui.FAINT));
    }

    private void paths() {
        JSONArray ps = data.optJSONArray("paths");
        LinearLayout i0 = block();
        i0.addView(Ui.lines(Ui.bold(a, "Cosa puoi diventare, dalla strada più vicina alla più lontana. ✅ = basta il tuo diploma · 🎓 = serve la laurea. Premi OK su una strada per leggerla tutta in grande.", 16, Ui.TEXT), 4));
        add(i0);
        JSONObject pr = data.optJSONObject("profile");
        if (pr != null) {
            LinearLayout b0 = block();
            b0.addView(Ui.bold(a, "🧰 Da dove parti", 19, C));
            StringBuilder sb = new StringBuilder(pr.optString("role").isEmpty() ? "Il tuo ruolo di partenza" : "👷 " + pr.optString("role"));
            JSONArray ti = pr.optJSONArray("titles");
            for (int i = 0; ti != null && i < ti.length(); i++) sb.append("\n🎓 ").append(ti.optString(i));
            if (!pr.optString("experience").isEmpty()) sb.append("\n🏭 ").append(pr.optString("experience"));
            JSONArray sk = pr.optJSONArray("skills");
            StringBuilder ss = new StringBuilder();
            for (int i = 0; sk != null && i < sk.length(); i++) ss.append(i > 0 ? ", " : "").append(sk.optString(i));
            if (ss.length() > 0) sb.append("\n🛠 Sai fare: ").append(ss);
            b0.addView(Ui.lines(Ui.text(a, sb.toString(), 16, Ui.MUTED), 6));
            final String txt = sb.toString();
            b0.setOnClickListener(v -> a.open(new BigTextScreen(a, "🧰 Da dove parti", "Titoli, esperienza e competenze", new String[][]{{null, txt}}, null)));
            add(b0);
        }
        for (int i = 0; ps != null && i < ps.length(); i++) {
            JSONObject p = ps.optJSONObject(i);
            String col = p.optString("col");
            int cc = col.equals("ok") ? Ui.GREEN : col.equals("warn") ? Ui.ORANGE : RED;
            boolean dip = "diploma".equals(p.optString("can"));
            LinearLayout b = block();
            LinearLayout h = Ui.row(a);
            h.setGravity(Gravity.CENTER_VERTICAL);
            h.addView(Ui.bold(a, (dip ? "✅ " : "🎓 ") + Ui.emo(p.optString("icon")) + " " + p.optString("title"), 19, Ui.TEXT), Ui.weightW(1));
            h.addView(Ui.bold(a, p.optString("state"), 15, cc));
            b.addView(h);
            b.addView(Ui.text(a, p.optString("area") + (dip ? " · basta il diploma" : " · serve la laurea"), 14, C));
            b.addView(Ui.lines(Ui.text(a, p.optString("how"), 16, Ui.MUTED), 3));
            b.addView(Ui.lines(Ui.bold(a, "Serve: " + p.optString("need"), 16, Ui.TEXT), 3));
            b.addView(Ui.text(a, "OK per leggere tutto ›", 13, Ui.FAINT));
            JSONArray d = p.optJSONArray("detail");
            int n = d == null ? 0 : d.length();
            final String[][] bl = new String[n + 3][];
            bl[0] = new String[]{"In breve", p.optString("how")};
            for (int j = 0; j < n; j++) { JSONArray x = d.optJSONArray(j); bl[j + 1] = new String[]{x.optString(0), x.optString(1)}; }
            bl[n + 1] = new String[]{"Serve", p.optString("need")};
            bl[n + 2] = new String[]{"Quando", p.optString("state") + (dip ? " · ✅ basta il tuo diploma" : " · 🎓 serve la laurea")};
            final String tt = Ui.emo(p.optString("icon")) + " " + p.optString("title"), sub = p.optString("area");
            b.setOnClickListener(v -> a.open(new BigTextScreen(a, tt, sub, bl, null)));
            add(b);
        }
        body.addView(Ui.text(a, "Requisiti generali dal contratto nazionale: i dettagli li fissa ogni bando o regolamento aziendale (lo cerco e aggiorno).", 13, Ui.FAINT));
    }

    private String top(JSONObject tp, String k) {
        JSONObject x = tp.optJSONObject(k);
        return x == null ? "–" : e(x.optDouble("v")) + " (" + x.optInt("y") + ")";
    }

    private View line(String k, String v) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(Ui.text(a, k, 17, Ui.TEXT), Ui.weightW(1));
        r.addView(Ui.bold(a, v, 18, Ui.TEXT));
        return r;
    }

    private LinearLayout block() {
        LinearLayout b = Ui.panel(a);
        Ui.focusable(b, 14, Ui.SURFACE);
        return b;
    }

    private View box(String label, String v, String sub, int color) {
        LinearLayout b = Ui.col(a);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(10), dp(10), dp(10), dp(10));
        Ui.focusable(b, 14, Ui.SURFACE);
        b.addView(Ui.text(a, label, 15, Ui.MUTED));
        b.addView(Ui.bold(a, v, 30, color));
        b.addView(Ui.lines(Ui.text(a, sub, 13, Ui.FAINT), 2));
        return b;
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, 0);
        body.addView(v, lp);
    }
}
