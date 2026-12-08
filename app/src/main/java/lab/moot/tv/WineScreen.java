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

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Vino: la mia cantina (si aggiorna dalla chat), quando berle e quanto valgono, annate, vini da investimento, vini 2021, notizie. */
public class WineScreen extends Screen {

    private static final int WINE = 0xFFC0392B, WINE_BG = 0xFF2A1518;
    private LinearLayout body;
    private JSONObject data;
    private List<Rss.Item> news;
    private int tab;
    private View first;
    private long loadedAt;
    private final TextView[] tabs = new TextView[5];

    public WineScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🍷 Vino", Config.GENITORI ? "Annate · vini da investimento · notizie" : "La mia cantina · annate · da investimento · vini del 2021 · notizie", WINE));
        LinearLayout bar = Ui.row(a);
        String[] names = {"🍾 La mia cantina", "📅 Annate", "📈 Da investimento", "👶 Vini del 2021", "📰 Notizie"};
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            tabs[i] = Ui.chip(a, names[i], v -> { tab = k; render(); });
            bar.addView(tabs[i]);
            bar.addView(Ui.space(a, 8, 1));
        }
        first = tabs[0];
        if (Config.GENITORI) { // genitori: niente la mia cantina e niente i vini dell'anno di Edoardo
            tabs[0].setVisibility(View.GONE);
            tabs[3].setVisibility(View.GONE);
            tab = 1;
            first = tabs[1];
        }
        main.addView(bar);
        main.addView(Ui.space(a, 1, 10));
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFocusable(false);
        body = Ui.col(a);
        sv.addView(body);
        main.addView(sv, Ui.weightV(1));
        body.addView(empty("Apro la cantina…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/wine", 5 * 60_000, (o, saved) -> { if (o != null) { data = o; setUpdated(saved, true); render(); } });
        Backend.api("/api/news?topic=" + Net.enc("Vino"), 10 * 60_000, (o, saved) -> { news = NewsScreen.fromJson(o); if (tab == 4) render(); });
    }

    private void render() {
        body.removeAllViews();
        for (int i = 0; i < tabs.length; i++) tabs[i].setTextColor(i == tab ? Ui.ACCENT : Ui.TEXT);
        if (data == null) { body.addView(empty("Apro la cantina…")); return; }
        JSONObject g = data.optJSONObject("guide");
        switch (tab) {
            case 0: cellar(data.optJSONArray("cellar")); break;
            case 1: vintages(g); break;
            case 2: invest(g); break;
            case 3: birth(g); break;
            default: newsList();
        }
    }

    // ------------------------------------------------------------------ cantina

    private static int[] years(String s) {
        Matcher m = Pattern.compile("(19|20)\\d{2}").matcher(s == null ? "" : s);
        int a = 0, b = 0;
        while (m.find()) { int y = Integer.parseInt(m.group()); if (a == 0) a = y; else b = y; }
        if (b == 0) { b = a; a = 0; }
        return new int[]{a, b};
    }

    /** Momento di beva rispetto ad oggi: testo e colore. */
    private static Object[] status(JSONObject w) {
        int now = Calendar.getInstance().get(Calendar.YEAR);
        if (w.optInt("year") == 0 && w.optString("drink").contains("anni")) return new Object[]{"Dimmi l'annata e ti dico quando berlo", Ui.MUTED};
        int[] d = years(w.optString("drink")), p = years(w.optString("peak"));
        if (d[1] > 0 && now > d[1]) return new Object[]{"⚠️ Bevilo presto: è oltre la finestra ideale", Ui.RED};
        if (d[1] > 0 && now >= d[1] - 1) return new Object[]{"⏰ Ultimi anni buoni: da bere entro il " + d[1], Ui.ORANGE};
        if (d[0] > 0 && now < d[0]) return new Object[]{"⏳ Aspetta: pronto dal " + d[0], Ui.YELLOW};
        if (p[0] > 0 && now >= p[0] && (p[1] == 0 || now <= p[1])) return new Object[]{"🍷 Al massimo adesso (" + w.optString("peak") + ")", Ui.GREEN};
        if (p[0] > 0 && now < p[0]) return new Object[]{"✅ Si può bere, ma dà il meglio dal " + p[0], Ui.GREEN};
        return new Object[]{"✅ Pronto da bere", Ui.GREEN};
    }

    private static double[] range(String v) {
        Matcher m = Pattern.compile("(\\d[\\d.]*)").matcher(v == null ? "" : v);
        double a = -1, b = -1;
        while (m.find()) { double x = Double.parseDouble(m.group(1).replace(".", "")); if (a < 0) a = x; else if (b < 0) b = x; }
        return new double[]{Math.max(0, a), b < 0 ? Math.max(0, a) : b};
    }

    private void cellar(JSONArray c) {
        int n = c == null ? 0 : c.length();
        double lo = 0, hi = 0; int bottles = 0;
        for (int i = 0; i < n; i++) { JSONObject w = c.optJSONObject(i); int q = Math.max(1, w.optInt("qty", 1)); double[] r = range(w.optString("value")); lo += r[0] * q; hi += r[1] * q; bottles += q; }
        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.bold(a, bottles + (bottles == 1 ? " bottiglia" : " bottiglie"), 18, Ui.TEXT));
        head.addView(Ui.space(a, 14, 1));
        if (hi > 0) head.addView(Ui.badge(a, String.format(Locale.ITALY, "Valore stimato %,.0f–%,.0f €", lo, hi), WINE, 0xFFFFFFFF));
        head.addView(Ui.space(a, 14, 1));
        head.addView(Ui.text(a, "Per aggiungere o togliere una bottiglia (quando la bevi) scrivimelo in chat.", 11, Ui.MUTED), Ui.weightW(1));
        body.addView(head);
        body.addView(Ui.space(a, 1, 10));
        if (n == 0) { body.addView(empty("Cantina vuota: dimmi in chat cosa hai e di che anno.")); return; }
        LinearLayout row = null;
        for (int i = 0; i < n; i++) {
            if (i % 2 == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); body.addView(row); body.addView(Ui.space(a, 1, 10)); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i % 2 == 1) lp.setMargins(dp(10), 0, 0, 0);
            row.addView(bottle(c.optJSONObject(i)), lp);
        }
        if (n % 2 == 1) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1); lp.setMargins(dp(10), 0, 0, 0); row.addView(new View(a), lp); }
    }

    private View bottle(JSONObject w) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(14), dp(10), dp(14), dp(12));
        Ui.focusable(c, 14, WINE_BG);
        int y = w.optInt("year");
        LinearLayout t = Ui.row(a);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.addView(Ui.bold(a, y > 0 ? String.valueOf(y) : "annata ?", 22, Ui.ACCENT));
        t.addView(Ui.space(a, 12, 1));
        LinearLayout nm = Ui.col(a);
        nm.addView(Ui.lines(Ui.bold(a, w.optString("name"), 16, Ui.TEXT), 2));
        nm.addView(Ui.oneLine(Ui.text(a, w.optString("producer") + " · " + w.optString("region"), 12, Ui.MUTED)));
        t.addView(nm, Ui.weightW(1));
        if (w.optInt("qty", 1) > 1) t.addView(Ui.badge(a, "× " + w.optInt("qty"), Ui.SURFACE_2, Ui.TEXT));
        c.addView(t);
        Object[] st = status(w);
        TextView s = Ui.bold(a, (String) st[0], 14, (Integer) st[1]);
        s.setPadding(0, dp(8), 0, dp(4));
        c.addView(s);
        c.addView(line("Da bere", w.optString("drink") + (w.optString("peak").isEmpty() ? "" : " · al meglio " + w.optString("peak"))));
        c.addView(line("Valore", w.optString("value") + (w.optString("valueNote").isEmpty() ? "" : "  (" + w.optString("valueNote") + ")")));
        if (!w.optString("serve").isEmpty()) c.addView(line("Servire", w.optString("serve")));
        if (!w.optString("food").isEmpty()) c.addView(line("Con", w.optString("food")));
        TextView d = Ui.lines(Ui.text(a, w.optString("desc"), 12, Ui.MUTED), 4);
        d.setPadding(0, dp(6), 0, 0);
        c.addView(d);
        c.addView(Ui.text(a, "OK per storia, gusto, abbinamenti e punteggi ›", 10, Ui.FAINT));
        c.setOnClickListener(v -> a.open(new WineDetailScreen(a, w)));
        return c;
    }

    private View line(String k, String v) {
        LinearLayout r = Ui.row(a);
        r.addView(Ui.text(a, k, 12, Ui.FAINT), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.lines(Ui.text(a, v, 12, Ui.TEXT), 2), Ui.weightW(1));
        return r;
    }

    // ------------------------------------------------------------------ guida

    private LinearLayout card() {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        Ui.focusable(c, 12, Ui.SURFACE);
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        c.setLayoutParams(lp);
        return c;
    }

    private void note(JSONObject g) {
        if (g == null) return;
        TextView t = Ui.text(a, g.optString("note"), 11, Ui.FAINT);
        t.setPadding(dp(4), dp(4), 0, dp(10));
        body.addView(t);
    }

    private void vintages(JSONObject g) {
        JSONArray v = g == null ? null : g.optJSONArray("vintages");
        for (int i = 0; v != null && i < v.length(); i++) {
            JSONObject x = v.optJSONObject(i);
            LinearLayout c = card();
            c.addView(Ui.bold(a, x.optString("wine"), 16, Ui.TEXT));
            c.addView(Ui.bold(a, "★ Grandi annate: " + x.optString("top"), 14, Ui.GREEN));
            c.addView(Ui.text(a, "Buone: " + x.optString("good"), 13, Ui.TEXT));
            c.addView(Ui.text(a, "Deboli: " + x.optString("weak"), 13, Ui.MUTED));
            c.addView(Ui.text(a, x.optString("note"), 12, Ui.MUTED));
            body.addView(c);
        }
        note(g);
    }

    private void invest(JSONObject g) {
        JSONArray v = g == null ? null : g.optJSONArray("invest");
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.col(a), right = Ui.panel(a);
        for (int i = 0; v != null && i < v.length(); i++) {
            JSONObject x = v.optJSONObject(i);
            LinearLayout c = card();
            LinearLayout h = Ui.row(a);
            h.addView(Ui.bold(a, x.optString("wine"), 15, Ui.TEXT), Ui.weightW(1));
            h.addView(Ui.bold(a, x.optString("price"), 13, Ui.ACCENT));
            c.addView(h);
            c.addView(Ui.text(a, x.optString("why"), 12, Ui.MUTED));
            c.addView(Ui.bold(a, "Annate da cercare: " + x.optString("years"), 12, Ui.GREEN));
            left.addView(c);
        }
        right.addView(Ui.bold(a, "Come investire bene", 15, Ui.TEXT));
        JSONArray tips = g == null ? null : g.optJSONArray("investTips");
        for (int i = 0; tips != null && i < tips.length(); i++) {
            TextView t = Ui.text(a, "• " + tips.optString(i), 12, Ui.TEXT);
            t.setPadding(0, dp(6), 0, 0);
            right.addView(t);
        }
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.8f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        body.addView(cols);
        note(g);
    }

    private void birth(JSONObject g) {
        TextView intro = Ui.text(a, "Bottiglie dell'anno di nascita, da aprire ai 18 anni (o al matrimonio 😄). Verde = si trova già, giallo = in uscita.", 13, Ui.MUTED);
        intro.setPadding(dp(4), 0, 0, dp(10));
        body.addView(intro);
        JSONArray v = g == null ? null : g.optJSONArray("birth");
        for (int i = 0; v != null && i < v.length(); i++) {
            JSONObject x = v.optJSONObject(i);
            String st = x.optString("status");
            boolean out = st.toLowerCase(Locale.ITALY).startsWith("già") || st.toLowerCase(Locale.ITALY).startsWith("uscit");
            LinearLayout c = card();
            LinearLayout h = Ui.row(a);
            h.addView(Ui.bold(a, x.optString("wine"), 16, Ui.TEXT), Ui.weightW(1));
            h.addView(Ui.badge(a, st, out ? 0xFF1E5B34 : 0xFF6B5310, 0xFFFFFFFF));
            c.addView(h);
            c.addView(Ui.text(a, x.optString("note"), 12, Ui.MUTED));
            c.addView(Ui.text(a, "Da bere: " + x.optString("drink"), 12, Ui.TEXT));
            body.addView(c);
        }
        note(g);
    }

    private void newsList() {
        if (news == null || news.isEmpty()) { body.addView(empty("Carico le notizie sul vino…")); return; }
        for (Rss.Item it : news) {
            LinearLayout c = card();
            c.addView(Ui.lines(Ui.bold(a, it.title, 15, Ui.TEXT), 2));
            c.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 11, Ui.MUTED)));
            c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            body.addView(c);
        }
    }
}
