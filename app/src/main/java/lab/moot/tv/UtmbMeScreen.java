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

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Pattern;

/** Il mio profilo UTMB: gare divise per categoria (20K, 50K, 100K, 100M), idoneità ai sorteggi di Chamonix, countdown e notizie. */
public class UtmbMeScreen extends Screen {

    static final int ORANGE = 0xFFFF8A3D;
    static final String[][] CATS = {{"20k", "20K", "fino a 44 km-sforzo"}, {"50k", "50K", "45–74 km-sforzo"}, {"100k", "100K", "75–114 km-sforzo"}, {"100m", "100M", "oltre 155 km-sforzo"}};
    /** HOKA UTMB Mont-Blanc 2027: settimana 22–28 agosto, partenza UTMB mercoledì 25 agosto. */
    static final String WEEK = "2027-08-22", UTMB_START = "2027-08-25";
    private static final Pattern CHAMONIX = Pattern.compile("(?i)mont.?blanc|chamonix|utmb|\\bccc\\b|\\bocc\\b|sorteggio|lottery|running stone");

    private final JSONObject me, all;
    private View first;

    public UtmbMeScreen(MainActivity a, JSONObject me, JSONObject all) { super(a); this.me = me != null ? me : new JSONObject(); this.all = all; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        String name = Ui.or(me.optString("name"), "Cristian Soave");
        main.addView(header(name, "Le mie gare per categoria · idoneità ai sorteggi UTMB · Chamonix 2027", ORANGE));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));

        // colonna 1: categorie e gare
        ScrollView s1 = new ScrollView(a);
        s1.setFocusable(false);
        LinearLayout c1 = Ui.col(a);
        s1.addView(c1);
        cols.addView(s1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.25f));
        cols.addView(Ui.space(a, 10, 1));
        LinearLayout c2 = Ui.panel(a);
        cols.addView(c2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        cols.addView(Ui.space(a, 10, 1));
        ScrollView s3 = new ScrollView(a);
        s3.setFocusable(false);
        LinearLayout c3 = Ui.col(a);
        s3.addView(c3);
        cols.addView(s3, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.95f));

        JSONObject idx = me.optJSONObject("index");
        JSONArray res = me.optJSONArray("results");
        for (String[] c : CATS) {
            int v = idx != null ? idx.optInt(c[0]) : 0;
            LinearLayout box = Ui.col(a);
            box.setPadding(dp(10), dp(8), dp(10), dp(8));
            Ui.focusable(box, 12, v > 0 ? 0xFF2A2016 : Ui.SURFACE);
            if (first == null) first = box;
            LinearLayout top = Ui.row(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(Ui.bold(a, c[1], 20, v > 0 ? ORANGE : Ui.FAINT));
            TextView sub = Ui.text(a, "  " + c[2], 10, Ui.FAINT);
            top.addView(sub, Ui.weightW(1));
            top.addView(Ui.light(a, v > 0 ? String.valueOf(v) : "–", 26, v > 0 ? ORANGE : Ui.FAINT));
            box.addView(top);
            int n = 0;
            for (int i = 0; res != null && i < res.length(); i++) {
                JSONObject r = res.optJSONObject(i);
                if (!c[0].equals(r.optString("cat"))) continue;
                n++;
                box.addView(raceRow(r));
            }
            if (n == 0) box.addView(Ui.text(a, v > 0 ? "Indice presente, gare non elencate nel profilo pubblico" : "Nessuna gara in questa categoria", 10, Ui.FAINT));
            c1.addView(box);
            c1.addView(Ui.space(a, 1, 8));
        }
        // gare senza categoria (es. DNF o gare non Index)
        for (int i = 0; res != null && i < res.length(); i++) {
            JSONObject r = res.optJSONObject(i);
            String k = r.optString("cat");
            if (!k.equals("20k") && !k.equals("50k") && !k.equals("100k") && !k.equals("100m")) c1.addView(raceRow(r));
        }

        // colonna 2: idoneità + countdown
        c2.addView(SportViews.section(a, "🎟 Posso partecipare al sorteggio?"));
        boolean[] ok = eligibility(me);
        String[][] finals = {{"OCC", "57 km · indice 20K, 50K, 100K o 100M"}, {"CCC", "101 km · indice 50K, 100K o 100M"}, {"UTMB", "176 km · indice 100K o 100M"}};
        for (int i = 0; i < 3; i++) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(4), 0, dp(4));
            row.addView(Ui.bold(a, ok[i] ? "✅" : "⛔", 16, Ui.TEXT), new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout tx = Ui.col(a);
            tx.addView(Ui.bold(a, finals[i][0] + (ok[i] ? " · indice ok" : " · manca l'indice giusto"), 13, ok[i] ? Ui.GREEN : Ui.MUTED));
            tx.addView(Ui.text(a, finals[i][1], 10, Ui.FAINT));
            row.addView(tx, Ui.weightW(1));
            c2.addView(row);
        }
        String valid = validity(me);
        c2.addView(Ui.text(a, valid, 10, valid.startsWith("⚠") ? Ui.YELLOW : Ui.MUTED));
        c2.addView(Ui.space(a, 1, 6));
        int stones = stones(me);
        c2.addView(Ui.bold(a, stones > 0 ? "💎 Running Stones stimate: " + stones + " → puoi entrare nel sorteggio" : "💎 Nessuna Running Stone trovata negli ultimi 24 mesi", 12, stones > 0 ? Ui.GREEN : Ui.YELLOW));
        c2.addView(Ui.text(a, "Serve almeno 1 Running Stone: si prende finendo una gara \"by UTMB\" del circuito World Series (20K = 1, 50K = 2, 100K = 3, 100M = 4; il doppio nelle Major) negli ultimi 24 mesi. Più pietre = più probabilità di essere estratto. Conto stimato dalle tue gare: il numero ufficiale è su MyUTMB.", 10, Ui.MUTED));
        c2.addView(SportViews.section(a, "⛰ Chamonix 2027"));
        long d = daysTo(WEEK), u = daysTo(UTMB_START);
        LinearLayout cd = Ui.row(a);
        cd.setGravity(Gravity.CENTER_VERTICAL);
        cd.addView(Ui.light(a, d > 0 ? String.valueOf(d) : "🏁", 44, ORANGE));
        LinearLayout ct = Ui.col(a);
        ct.setPadding(dp(10), 0, 0, 0);
        ct.addView(Ui.bold(a, d > 0 ? "giorni alla settimana UTMB" : "settimana UTMB in corso o finita", 12, Ui.TEXT));
        ct.addView(Ui.text(a, "22–28 agosto 2027 · UTMB parte il 25 agosto" + (u > 0 ? " (tra " + u + " giorni)" : ""), 10, Ui.MUTED));
        cd.addView(ct, Ui.weightW(1));
        c2.addView(cd);
        c2.addView(Ui.space(a, 1, 6));
        JSONObject lot = all != null ? all.optJSONObject("lottery") : null;
        JSONArray steps = lot != null ? lot.optJSONArray("steps") : null;
        if (steps != null && steps.length() > 0) {
            LinearLayout lb = Ui.col(a);
            lb.setPadding(dp(6), dp(4), dp(6), dp(4));
            Ui.focusable(lb, 10, Ui.BG);
            lb.addView(Ui.bold(a, "📅 " + lot.optString("title", "Iscrizioni e sorteggio"), 12, ORANGE));
            StringBuilder big = new StringBuilder();
            String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
            for (int i = 0; i < steps.length(); i++) {
                JSONObject st = steps.optJSONObject(i);
                boolean past = st.optString("to", st.optString("date")).compareTo(today) < 0;
                boolean now = !past && st.optString("date").compareTo(today) <= 0;
                String line = (past ? "✔ " : now ? "🟢 " : "• ") + st.optString("when") + " — " + st.optString("what");
                lb.addView(Ui.text(a, line, 11, past ? Ui.FAINT : now ? Ui.GREEN : Ui.TEXT));
                big.append(line).append("\n");
            }
            if (!lot.optString("note").isEmpty()) { lb.addView(Ui.lines(Ui.text(a, lot.optString("note"), 10, Ui.MUTED), 3)); big.append("\n").append(lot.optString("note")); }
            final String bt = big.toString(), title = lot.optString("title", "Iscrizioni e sorteggio");
            lb.setOnClickListener(v -> a.open(new BigTextScreen(a, "📅 " + title, "Ti avviso anche su Telegram al mattino", new String[][]{{null, bt}}, "https://my.utmb.world")));
            c2.addView(lb);
        } else c2.addView(Ui.text(a, "📅 Iscrizioni e sorteggio: le date escono di solito a dicembre/gennaio. Di solito la preiscrizione resta aperta circa 10 giorni, poi l'estrazione e la conferma entro metà febbraio.", 10, Ui.MUTED));
        c2.addView(Ui.text(a, "🚴 Nel 2027 Chamonix ospita anche i Mondiali di ciclismo UCI: il programma delle gare è stato adattato.", 10, Ui.FAINT));
        TextView link = Ui.oneLine(Ui.bold(a, "Le mie Running Stones su MyUTMB ›", 11, Ui.ACCENT));
        link.setPadding(dp(6), dp(6), dp(6), dp(4));
        Ui.focusable(link, 6, Ui.BG);
        link.setOnClickListener(v -> open("MyUTMB", "Accedi al tuo account per vedere le Running Stones e preiscriverti al sorteggio quando apre a gennaio.", "https://my.utmb.world"));
        c2.addView(link);

        // colonna 3: notizie Chamonix/UTMB
        c3.addView(SportViews.section(a, "📰 Notizie UTMB Mont-Blanc"));
        JSONArray n = all != null ? all.optJSONArray("news") : null;
        int shown = 0;
        for (int pass = 0; pass < 2 && shown < 10; pass++)
            for (int i = 0; n != null && i < n.length() && shown < 10; i++) {
                JSONObject x = n.optJSONObject(i);
                boolean hit = CHAMONIX.matcher(x.optString("title") + " " + x.optString("summary")).find();
                if ((pass == 0) != hit) continue;
                c3.addView(newsRow(x, hit));
                c3.addView(Ui.space(a, 1, 5));
                shown++;
            }
        if (shown == 0) c3.addView(Ui.text(a, "Notizie non disponibili ora", 11, Ui.FAINT));
        return root;
    }

    @Override public View firstFocus() { return first; }

    private View raceRow(JSONObject r) {
        LinearLayout row = Ui.col(a);
        row.setPadding(dp(4), dp(4), dp(4), dp(2));
        String when = dateStr(r.optString("date"));
        row.addView(Ui.oneLine(Ui.bold(a, Ui.or(r.optString("race"), r.optString("event")) + (r.optString("event").isEmpty() || r.optString("event").equals(r.optString("race")) ? "" : " · " + r.optString("event")), 12, Ui.TEXT)));
        StringBuilder sb = new StringBuilder(when);
        if (r.optDouble("km", 0) > 0) sb.append(" · ").append(Math.round(r.optDouble("km"))).append(" km");
        if (r.optDouble("elev", 0) > 0) sb.append(" · D+ ").append(Math.round(r.optDouble("elev")));
        if (r.optBoolean("dnf")) sb.append(" · ritirato");
        else {
            if (!r.optString("time").isEmpty()) sb.append(" · ").append(r.optString("time"));
            if (r.optInt("rank") > 0) sb.append(" · ").append(r.optInt("rank")).append("°").append(r.optInt("total") > 0 ? " su " + r.optInt("total") : "");
            if (r.optInt("index") > 0) sb.append(" · punti ").append(r.optInt("index"));
        }
        row.addView(Ui.oneLine(Ui.text(a, sb.toString(), 10, r.optBoolean("dnf") ? Ui.RED : Ui.MUTED)));
        return row;
    }

    private View newsRow(JSONObject x, boolean hit) {
        LinearLayout r = Ui.col(a);
        r.setPadding(dp(8), dp(5), dp(8), dp(5));
        Ui.focusable(r, 10, hit ? 0xFF2A2016 : Ui.SURFACE);
        r.addView(Ui.lines(Ui.bold(a, x.optString("title"), 12, Ui.TEXT), 2));
        r.addView(Ui.oneLine(Ui.text(a, x.optString("source") + " · " + Rss.ago(x.optLong("time")), 10, hit ? ORANGE : Ui.FAINT)));
        r.setOnClickListener(v -> {
            Rss.Item it = new Rss.Item();
            it.title = x.optString("title"); it.link = x.optString("link"); it.source = x.optString("source");
            it.summary = x.optString("summary"); it.image = x.optString("img"); it.time = x.optLong("time");
            a.open(new ArticleScreen(a, it));
        });
        return r;
    }

    private void open(String title, String text, String link) {
        Rss.Item it = new Rss.Item();
        it.title = title; it.summary = text; it.link = link; it.source = "UTMB";
        a.open(new ArticleScreen(a, it));
    }

    // ------------------------------------------------------------------ regole

    /** OCC, CCC, UTMB: serve un indice valido nella categoria giusta. */
    static boolean[] eligibility(JSONObject me) {
        JSONObject idx = me != null ? me.optJSONObject("index") : null;
        boolean k20 = has(idx, "20k"), k50 = has(idx, "50k"), k100 = has(idx, "100k"), m100 = has(idx, "100m");
        return new boolean[]{k20 || k50 || k100 || m100, k50 || k100 || m100, k100 || m100};
    }

    /** Stima delle Running Stones: gare "by UTMB" finite negli ultimi 24 mesi (le Major valgono doppio, qui non distinte). */
    static int stones(JSONObject me) {
        JSONArray res = me != null ? me.optJSONArray("results") : null;
        Calendar lim = Calendar.getInstance();
        lim.add(Calendar.MONTH, -24);
        int n = 0;
        for (int i = 0; res != null && i < res.length(); i++) {
            JSONObject r = res.optJSONObject(i);
            if (r.optBoolean("dnf") || parse(r.optString("date")) < lim.getTimeInMillis()) continue;
            if (!r.optString("event").matches("(?is).*(by utmb|utmb world series|world series major|utmb mont-blanc).*")) continue;
            String c = r.optString("cat");
            n += c.equals("20k") ? 1 : c.equals("50k") ? 2 : c.equals("100k") ? 3 : c.equals("100m") ? 4 : 0;
        }
        return n;
    }

    private static boolean has(JSONObject idx, String k) { return idx != null && idx.optInt(k) > 0; }

    /** L'indice vale se c'è una gara finita negli ultimi 24 mesi. */
    static String validity(JSONObject me) {
        JSONArray res = me != null ? me.optJSONArray("results") : null;
        long last = 0;
        for (int i = 0; res != null && i < res.length(); i++) {
            JSONObject r = res.optJSONObject(i);
            if (r.optBoolean("dnf")) continue;
            last = Math.max(last, parse(r.optString("date")));
        }
        if (last == 0) return "Indice valido se hai finito una gara negli ultimi 24 mesi.";
        Calendar exp = Calendar.getInstance();
        exp.setTimeInMillis(last);
        exp.add(Calendar.MONTH, 24);
        String until = new SimpleDateFormat("d MMMM yyyy", Locale.ITALY).format(exp.getTime());
        return exp.getTimeInMillis() < System.currentTimeMillis()
                ? "⚠ Ultima gara finita più di 24 mesi fa: l'indice potrebbe non valere più."
                : "Ultima gara finita: " + dateStr(res == null ? "" : latest(res)) + " · indice valido fino al " + until + " circa.";
    }

    private static String latest(JSONArray res) {
        String best = "";
        for (int i = 0; i < res.length(); i++) {
            JSONObject r = res.optJSONObject(i);
            if (!r.optBoolean("dnf") && r.optString("date").compareTo(best) > 0) best = r.optString("date");
        }
        return best;
    }

    static long daysTo(String iso) {
        long t = parse(iso);
        Calendar now = Calendar.getInstance();
        now.set(Calendar.HOUR_OF_DAY, 0); now.set(Calendar.MINUTE, 0); now.set(Calendar.SECOND, 0); now.set(Calendar.MILLISECOND, 0);
        return Math.round((t - now.getTimeInMillis()) / 86_400_000.0);
    }

    static long parse(String iso) {
        if (iso == null || iso.length() < 10) return 0;
        try { return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(iso.substring(0, 10)).getTime(); } catch (Exception e) { return 0; }
    }

    static String dateStr(String iso) {
        long t = parse(iso);
        if (t == 0) return iso == null ? "" : iso;
        return new SimpleDateFormat("d MMM yyyy", Locale.ITALY).format(new java.util.Date(t));
    }
}
