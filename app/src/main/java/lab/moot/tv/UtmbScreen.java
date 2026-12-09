package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** UTMB: il mio UTMB Index, classifica mondiale (uomini/donne, per categoria, italiani), prossime gare con diretta, notizie. */
public class UtmbScreen extends Screen {

    private static final int ORANGE = 0xFFFF8A3D;
    private static final String[][] CATS = {{"general", "Generale"}, {"20k", "20K"}, {"50k", "50K"}, {"100k", "100K"}, {"100m", "100M"}, {"it", "🇮🇹 Italia"}};

    private LinearLayout left, center, right, table, catBar, sexBar;
    private JSONObject data;
    private String cat = "general", sex = "H";
    private long loadedAt;
    private View first;

    public UtmbScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("UTMB", "Il mio profilo e Chamonix 2027 · classifica mondiale UTMB Index · notizie", ORANGE));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.panel(a);
        center = Ui.panel(a);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        right = Ui.col(a);
        sv.addView(right);
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.95f));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(center, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.25f));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.05f));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico i dati UTMB…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/utmb", 10 * 60_000, (o, saved) -> {
            if (o == null) return;
            data = o;
            setUpdated(o.optLong("at", saved), true);
            renderLeft();
            Backend.api("/api/data?name=utmbme", 3 * 3600_000L, (m, s2) -> {
                if (m == null || m.optJSONObject("index") == null) return;
                mine = m;
                renderLeft();
            });
            renderCenter();
            renderRight();
        });
    }

    // ------------------------------------------------------------------ io + gare

    private JSONObject mine;

    private JSONObject me() {
        if (mine != null && mine.optJSONObject("index") != null) return mine;
        return data != null ? data.optJSONObject("me") : null;
    }

    private void renderLeft() {
        left.removeAllViews();
        JSONObject me = me();
        JSONObject idx = me != null ? me.optJSONObject("index") : null;
        left.addView(SportViews.section(a, "🏅 Il mio UTMB Index"));
        // nome cliccabile: apre gare per categoria, sorteggi e Chamonix
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(6), dp(4), dp(6), dp(4));
        Ui.focusable(top, 10, Ui.BG);
        first = top;
        int gen = idx != null ? Math.max(idx.optInt("general"), max(idx)) : 0;
        top.addView(Ui.light(a, gen > 0 ? String.valueOf(gen) : "–", 40, ORANGE));
        LinearLayout who = Ui.col(a);
        who.setPadding(dp(12), 0, 0, 0);
        who.addView(Ui.bold(a, (me != null ? Ui.or(me.optString("name"), "Cristian Soave") : "Cristian Soave") + " ›", 14, Ui.ACCENT));
        who.addView(Ui.text(a, "Le mie gare per categoria e i sorteggi" + (me != null && !me.optString("age").isEmpty() ? " · " + me.optString("age") : ""), 10, Ui.MUTED));
        top.addView(who, Ui.weightW(1));
        top.setOnClickListener(v -> a.open(new UtmbMeScreen(a, me(), data)));
        left.addView(top);
        LinearLayout chips = Ui.row(a);
        for (int i = 1; i < 5; i++) {
            int v = idx != null ? idx.optInt(CATS[i][0]) : 0;
            TextView t = Ui.badge(a, CATS[i][1] + " " + (v > 0 ? v : "–"), v > 0 ? 0xFF3A2A16 : Ui.SURFACE_2, v > 0 ? ORANGE : Ui.FAINT);
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, dp(4), dp(6), 0);
            chips.addView(t, p);
        }
        left.addView(chips);
        JSONArray res = me != null ? me.optJSONArray("results") : null;
        if (res != null && res.length() > 0) {
            left.addView(SportViews.section(a, "Le mie ultime gare"));
            for (int i = 0; i < Math.min(4, res.length()); i++) {
                JSONObject r = res.optJSONObject(i);
                String cat = r.optString("cat").toUpperCase(Locale.ROOT);
                left.addView(Ui.oneLine(Ui.bold(a, (cat.isEmpty() ? "" : cat + " · ") + r.optString("race"), 11, Ui.TEXT)));
                left.addView(Ui.oneLine(Ui.text(a, dateStr(r.optString("date")) + (r.optBoolean("dnf") ? " · ritirato" : " · " + r.optString("time") + (r.optInt("rank") > 0 ? " · " + r.optInt("rank") + "°" + (r.optInt("total") > 0 ? " su " + r.optInt("total") : "") : "")), 10, Ui.MUTED)));
            }
        }
        // Chamonix: countdown e idoneità in breve
        boolean[] ok = UtmbMeScreen.eligibility(me);
        long d = UtmbMeScreen.daysTo(UtmbMeScreen.WEEK);
        LinearLayout cham = Ui.row(a);
        cham.setGravity(Gravity.CENTER_VERTICAL);
        cham.setPadding(dp(8), dp(6), dp(8), dp(6));
        Ui.focusable(cham, 10, 0xFF2A2016);
        cham.addView(Ui.bold(a, d > 0 ? String.valueOf(d) : "🏁", 22, ORANGE));
        LinearLayout ct = Ui.col(a);
        ct.setPadding(dp(10), 0, 0, 0);
        ct.addView(Ui.oneLine(Ui.bold(a, "giorni a Chamonix · UTMB 22–28 ago 2027", 11, Ui.TEXT)));
        ct.addView(Ui.oneLine(Ui.text(a, "Sorteggio: OCC " + (ok[0] ? "✅" : "⛔") + "  CCC " + (ok[1] ? "✅" : "⛔") + "  UTMB " + (ok[2] ? "✅" : "⛔") + " · 💎 " + UtmbMeScreen.stones(me) + " · iscrizioni a gennaio", 10, Ui.MUTED)));
        cham.addView(ct, Ui.weightW(1));
        cham.setOnClickListener(v -> a.open(new UtmbMeScreen(a, me(), data)));
        left.addView(Ui.space(a, 1, 6));
        left.addView(cham);

        JSONArray races = data.optJSONArray("races");
        long now = System.currentTimeMillis();
        TextView play = Ui.oneLine(Ui.bold(a, "🎬 UTMB Play: video e documentari ›", 11, Ui.ACCENT));
        play.setPadding(dp(6), dp(4), dp(6), dp(2));
        Ui.focusable(play, 6, Ui.BG);
        play.setOnClickListener(v -> openLink("UTMB Play", "La piattaforma video gratuita di UTMB: imprese storiche, documentari e gare. Inquadra il QR per guardarla sul telefono.", data.optString("play", "https://utmb.world")));
        left.addView(play);
        left.addView(SportViews.section(a, "📅 Calendario UTMB World Series" + (races != null && races.length() > 0 ? " · " + races.length() + " gare" : "")));
        LinearLayout list = Ui.col(a);
        ScrollView rs = new ScrollView(a);
        rs.setFocusable(false);
        rs.setVerticalScrollBarEnabled(false);
        rs.addView(list);
        left.addView(rs, Ui.weightV(1));
        String lastMonth = "";
        for (int i = 0; races != null && i < races.length(); i++) {
            JSONObject r = races.optJSONObject(i);
            long t = parse(r.optString("date"));
            if (t > 0) {
                java.util.Calendar mc = java.util.Calendar.getInstance();
                mc.setTimeInMillis(t);
                String month = new java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.ITALY).format(mc.getTime());
                if (!month.equals(lastMonth)) {
                    lastMonth = month;
                    TextView mh = Ui.bold(a, month.substring(0, 1).toUpperCase(java.util.Locale.ITALY) + month.substring(1), 10, Ui.FAINT);
                    mh.setPadding(dp(6), dp(6), 0, dp(2));
                    list.addView(mh);
                }
            }
            boolean live = t > 0 && now >= t - 6 * 3600_000L && now <= t + 48 * 3600_000L;
            LinearLayout row = Ui.row(a);
            row.setPadding(dp(6), dp(3), dp(6), dp(3));
            Ui.focusable(row, 8, live ? 0xFF3A1E1E : Ui.BG);
            row.addView(Ui.bold(a, live ? "🔴 LIVE" : dateStr(r.optString("date")), 10, live ? Ui.RED : ORANGE), new LinearLayout.LayoutParams(dp(62), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout tx = Ui.col(a);
            tx.addView(Ui.oneLine(Ui.bold(a, r.optString("name"), 11, Ui.TEXT)));
            String place = r.optString("place");
            String extra = (r.optDouble("km", 0) > 0 ? " · " + Math.round(r.optDouble("km")) + " km" : "") + (r.optDouble("elev", 0) > 0 ? " · D+ " + Math.round(r.optDouble("elev")) : "");
            if ((!place.isEmpty() && !place.equals("null")) || !extra.isEmpty()) tx.addView(Ui.oneLine(Ui.text(a, (place.equals("null") ? "" : place) + extra, 9, Ui.FAINT)));
            row.addView(tx, Ui.weightW(1));
            final String nm = r.optString("name");
            row.setOnClickListener(v -> openLink(nm, (live ? "In corso: classifica e passaggi in diretta su UTMB Live." : "Gara del circuito UTMB World Series. Risultati in diretta su UTMB Live il giorno della gara."), data.optString("live", "https://live.utmb.world")));
            list.addView(row);
        }
        if (races == null || races.length() == 0) list.addView(Ui.text(a, "Calendario non disponibile ora", 11, Ui.FAINT));
    }

    // ------------------------------------------------------------------ classifica

    private void renderCenter() {
        center.removeAllViews();
        center.addView(SportViews.section(a, "🌍 Classifica mondiale UTMB Index"));
        sexBar = Ui.row(a);
        sexBar.addView(chip("Uomini", sex.equals("H"), () -> { sex = "H"; renderCenter(); }));
        sexBar.addView(Ui.space(a, 6, 1));
        sexBar.addView(chip("Donne", sex.equals("F"), () -> { sex = "F"; renderCenter(); }));
        Ui.equal(sexBar);
        center.addView(sexBar);
        catBar = Ui.row(a);
        catBar.setPadding(0, dp(6), 0, dp(6));
        // etichette corte con un pallino colorato per categoria, padding ridotto: così i numeri si leggono tutti
        String[][] shortL = {{"general", "Tutte"}, {"20k", "● 20K"}, {"50k", "● 50K"}, {"100k", "● 100K"}, {"100m", "● 100M"}, {"it", "🇮🇹 ITA"}};
        int[] colors = {0, 0xFF4CD964, 0xFF3FA9F5, 0xFFFF9F1C, 0xFFE74C3C, 0};
        for (int i = 0; i < CATS.length; i++) {
            final String[] c = CATS[i];
            TextView t = chip(c[1], cat.equals(c[0]), () -> { cat = c[0]; renderCenter(); });
            String lab = shortL[i][1];
            if (colors[i] != 0) {
                android.text.SpannableString sp = new android.text.SpannableString(lab);
                sp.setSpan(new android.text.style.ForegroundColorSpan(cat.equals(c[0]) ? 0xFF000000 : colors[i]), 0, 1, 0);
                t.setText(sp);
            } else t.setText(lab);
            t.setTextSize(11);
            t.setPadding(dp(3), dp(6), dp(3), dp(6));
            catBar.addView(t);
            if (i < CATS.length - 1) catBar.addView(Ui.space(a, 4, 1));
        }
        Ui.equal(catBar);
        center.addView(catBar);
        // classifica scorrevole: si scende col telecomando fino al 50°
        ScrollView ts = new ScrollView(a);
        ts.setFocusable(false);
        table = Ui.col(a);
        ts.addView(table);
        center.addView(ts, Ui.weightV(1));
        JSONObject rk = data.optJSONObject("ranking");
        JSONArray list = rk != null ? rk.optJSONArray(cat + "_" + sex) : null;
        if (list == null || list.length() == 0) { table.addView(Ui.text(a, "Classifica non disponibile ora", 12, Ui.FAINT)); return; }
        for (int i = 0; i < list.length(); i++) {
            JSONObject r = list.optJSONObject(i);
            boolean it = r.optString("nat").toUpperCase(Locale.ROOT).startsWith("IT");
            LinearLayout row = Ui.row(a);
            row.setPadding(dp(6), dp(3), dp(6), dp(3));
            Ui.focusable(row, 6, it ? 0xFF1E2A22 : Ui.BG);
            row.addView(Ui.bold(a, String.valueOf(i + 1), 12, i < 3 ? ORANGE : Ui.MUTED), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(Ui.text(a, flag(r.optString("nat")), 12, Ui.TEXT), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(Ui.oneLine(Ui.bold(a, r.optString("name"), 12, it ? Ui.GREEN : Ui.TEXT)), Ui.weightW(1));
            row.addView(Ui.text(a, r.optString("age"), 9, Ui.FAINT), new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(Ui.bold(a, String.valueOf(r.optInt("index")), 13, ORANGE));
            table.addView(row);
        }
    }

    private static int max(JSONObject idx) {
        int m = 0;
        for (int i = 1; i < CATS.length - 1; i++) m = Math.max(m, idx.optInt(CATS[i][0]));
        return m;
    }

    private String refocus;

    private TextView chip(String label, boolean on, Runnable r) {
        TextView t = Ui.chip(a, label, v -> { refocus = label; r.run(); });
        if (label.equals(refocus)) { refocus = null; t.post(t::requestFocus); }
        if (on) { t.setTextColor(0xFF000000); Ui.focusable(t, 18, ORANGE); }
        return t;
    }

    // ------------------------------------------------------------------ notizie

    private void renderRight() {
        right.removeAllViews();
        right.addView(SportViews.section(a, "📰 UTMB · ITRA · trail running"));
        JSONArray n = data.optJSONArray("news");
        if (n == null || n.length() == 0) { right.addView(Ui.text(a, "Notizie non disponibili ora", 12, Ui.FAINT)); return; }
        for (int i = 0; i < Math.min(14, n.length()); i++) {
            JSONObject x = n.optJSONObject(i);
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(8), dp(5), dp(8), dp(5));
            boolean mine = x.optString("source").contains("Singletracks");
            Ui.focusable(r, 10, mine ? 0xFF2A2416 : Ui.SURFACE);
            r.addView(Ui.lines(Ui.bold(a, x.optString("title"), 12, Ui.TEXT), 2));
            r.addView(Ui.oneLine(Ui.text(a, (mine ? "★ " : "") + x.optString("source") + " · " + Rss.ago(x.optLong("time")), 10, mine ? ORANGE : Ui.FAINT)));
            r.setOnClickListener(v -> {
                Rss.Item it = new Rss.Item();
                it.title = x.optString("title"); it.link = x.optString("link"); it.source = x.optString("source");
                it.summary = x.optString("summary"); it.image = x.optString("img"); it.time = x.optLong("time");
                a.open(new ArticleScreen(a, it));
            });
            right.addView(r);
            right.addView(Ui.space(a, 1, 5));
        }
    }

    // ------------------------------------------------------------------ utilità

    private void openLink(String title, String text, String link) {
        Rss.Item it = new Rss.Item();
        it.title = title; it.summary = text; it.link = link; it.source = "UTMB";
        a.open(new ArticleScreen(a, it));
    }

    private static long parse(String iso) {
        if (iso == null || iso.length() < 10) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
            return f.parse(iso.substring(0, 10)).getTime();
        } catch (Exception e) { return 0; }
    }

    private static String dateStr(String iso) {
        long t = parse(iso);
        if (t == 0) return iso == null ? "" : iso;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Espn.date(c);
    }

    static String flag(String code) {
        if (code == null) return "";
        String c = code.trim().toUpperCase(Locale.ROOT);
        if (c.length() == 3) {
            String[][] m = {{"ITA", "IT"}, {"FRA", "FR"}, {"ESP", "ES"}, {"USA", "US"}, {"GBR", "GB"}, {"CHE", "CH"}, {"SUI", "CH"}, {"DEU", "DE"}, {"GER", "DE"}, {"CHN", "CN"}, {"JPN", "JP"}, {"NOR", "NO"}, {"SWE", "SE"}, {"AUT", "AT"}, {"CAN", "CA"}, {"NZL", "NZ"}, {"AUS", "AU"}, {"POL", "PL"}, {"CZE", "CZ"}, {"ROU", "RO"}, {"MAR", "MA"}, {"NED", "NL"}, {"NLD", "NL"}, {"BEL", "BE"}, {"POR", "PT"}, {"PRT", "PT"}, {"MEX", "MX"}, {"ARG", "AR"}, {"BRA", "BR"}, {"KEN", "KE"}, {"RSA", "ZA"}, {"ZAF", "ZA"}};
            for (String[] p : m) if (p[0].equals(c)) { c = p[1]; break; }
        }
        if (c.length() != 2 || !Character.isLetter(c.charAt(0)) || !Character.isLetter(c.charAt(1))) return c;
        int a0 = 0x1F1E6 + (c.charAt(0) - 'A'), a1 = 0x1F1E6 + (c.charAt(1) - 'A');
        return new String(Character.toChars(a0)) + new String(Character.toChars(a1));
    }
}
