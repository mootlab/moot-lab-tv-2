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
        main.addView(header("UTMB", "Classifica mondiale UTMB Index · il tuo profilo · gare e diretta · notizie", ORANGE));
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
            renderCenter();
            renderRight();
        });
    }

    // ------------------------------------------------------------------ io + gare

    private void renderLeft() {
        left.removeAllViews();
        JSONObject me = data.optJSONObject("me");
        JSONObject idx = me != null ? me.optJSONObject("index") : null;
        left.addView(SportViews.section(a, "🏅 Il mio UTMB Index"));
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        int gen = idx != null ? idx.optInt("general") : 0;
        TextView big = Ui.light(a, gen > 0 ? String.valueOf(gen) : "–", 44, ORANGE);
        top.addView(big);
        LinearLayout who = Ui.col(a);
        who.setPadding(dp(12), 0, 0, 0);
        who.addView(Ui.bold(a, me != null ? Ui.or(me.optString("name"), "Cristian Soave") : "Cristian Soave", 14, Ui.TEXT));
        who.addView(Ui.text(a, "Index generale" + (me != null && !me.optString("age").isEmpty() ? " · categoria " + me.optString("age") : ""), 10, Ui.MUTED));
        top.addView(who, Ui.weightW(1));
        left.addView(top);
        LinearLayout chips = Ui.row(a);
        for (int i = 1; i < 5; i++) {
            int v = idx != null ? idx.optInt(CATS[i][0]) : 0;
            TextView t = Ui.badge(a, CATS[i][1] + " " + (v > 0 ? v : "–"), v > 0 ? 0xFF3A2A16 : Ui.SURFACE_2, v > 0 ? ORANGE : Ui.FAINT);
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, dp(6), dp(6), 0);
            chips.addView(t, p);
        }
        left.addView(chips);
        JSONArray res = me != null ? me.optJSONArray("results") : null;
        if (res != null && res.length() > 0) {
            left.addView(SportViews.section(a, "Le mie gare"));
            for (int i = 0; i < Math.min(3, res.length()); i++) {
                JSONObject r = res.optJSONObject(i);
                left.addView(Ui.oneLine(Ui.bold(a, r.optString("race"), 11, Ui.TEXT)));
                left.addView(Ui.oneLine(Ui.text(a, dateStr(r.optString("date")) + " · " + r.optString("time") + (r.optInt("rank") > 0 ? " · " + r.optInt("rank") + "°" + (r.optInt("total") > 0 ? " su " + r.optInt("total") : "") : ""), 10, Ui.MUTED)));
            }
        }
        TextView prof = Ui.oneLine(Ui.bold(a, "Profilo completo e punteggi gara ›", 11, Ui.ACCENT));
        prof.setPadding(dp(6), dp(4), dp(6), dp(4));
        Ui.focusable(prof, 6, Ui.BG);
        first = prof;
        prof.setOnClickListener(v -> openLink("Il mio profilo UTMB", "Tutti i risultati e i punteggi UTMB Index gara per gara (serve l'accesso al tuo account UTMB).", me != null ? me.optString("link") : "https://utmb.world"));
        left.addView(prof);

        // diretta e video, poi tutto il calendario (scorre col telecomando)
        JSONArray races = data.optJSONArray("races");
        long now = System.currentTimeMillis();
        boolean liveNow = false;
        for (int i = 0; races != null && i < races.length(); i++) {
            long t = parse(races.optJSONObject(i).optString("date"));
            if (t > 0 && now >= t - 6 * 3600_000L && now <= t + 48 * 3600_000L) liveNow = true;
        }
        TextView liveBtn = Ui.oneLine(Ui.bold(a, (liveNow ? "🔴 " : "📺 ") + "Risultati in diretta: UTMB Live ›", 11, liveNow ? Ui.RED : Ui.ACCENT));
        liveBtn.setPadding(dp(6), dp(6), dp(6), dp(2));
        Ui.focusable(liveBtn, 6, Ui.BG);
        liveBtn.setOnClickListener(v -> openLink("UTMB Live", "Classifiche, passaggi e video in diretta delle gare UTMB World Series.", data.optString("live", "https://live.utmb.world")));
        left.addView(liveBtn);
        TextView play = Ui.oneLine(Ui.bold(a, "🎬 UTMB Play: video e documentari ›", 11, Ui.ACCENT));
        play.setPadding(dp(6), dp(2), dp(6), dp(2));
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
        center.addView(sexBar);
        catBar = Ui.row(a);
        catBar.setPadding(0, dp(6), 0, dp(6));
        for (String[] c : CATS) {
            catBar.addView(chip(c[1], cat.equals(c[0]), () -> { cat = c[0]; renderCenter(); }));
            catBar.addView(Ui.space(a, 5, 1));
        }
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
