package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Locale;

/**
 * The Singletracks Control Center su tre colonne:
 * STATO (online, tempo di risposta, disponibilità 24 h, ultimi commenti) ·
 * PUBBLICO (utenti ora/oggi/7/30 gg/da sempre, ultimi 30 giorni, da dove arrivano) ·
 * CONTENUTI (ultimi articoli con foto, più letti, Google Search).
 */
public class SiteScreen extends Screen {

    private LinearLayout left, center, right;
    private long loadedAt;
    private View first;

    public SiteScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(Config.SITE_NAME + "  ·  thesingletracks.com", "Control Center", Ui.GREEN));
        LinearLayout sbar = Ui.row(a);
        rivalChip = Ui.chip(a, "🚀 Noi e la concorrenza", v -> a.open(new RivalsScreen(a)));
        sbar.addView(rivalChip);
        sbar.addView(Ui.space(a, 8, 1));
        sbar.addView(Ui.chip(a, "📰 Articoli concorrenza", v -> a.open(new TopicTabsScreen(a, "📰 Cosa pubblica la concorrenza", "Gli ultimi articoli dei siti di trail e corsa, italiani e stranieri (tradotti), con anteprima e nome del sito", Ui.GREEN,
                new String[][]{{"🇮🇹 Siti italiani", "Concorrenza: Italia", "Spirito Trail, Mountainblog, Running Passion, Sport Outdoor 24, Correre, Montagna.tv e altri: i titoli più recenti, così non ci scappa niente."},
                        {"🌍 Siti stranieri", "Concorrenza: estero", "iRunFar, Trail Runner, UltraRunning, Runner's World e altri: titoli e anteprime tradotti in italiano."}}))));
        sbar.addView(Ui.space(a, 8, 1));
        sbar.addView(Ui.chip(a, "📈 Statistiche visualizzazioni", v -> a.open(new VisitorsScreen(a))));
        if (!Config.GENITORI) {
            sbar.addView(Ui.space(a, 8, 1));
            sbar.addView(Ui.chip(a, "📝 Programmati e bozze", v -> a.open(new WpScreen(a))));
        }
        Ui.equal(sbar);
        main.addView(sbar);
        main.addView(Ui.space(a, 1, 6));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.col(a);
        center = Ui.col(a);
        right = Ui.panel(a);
        cols.addView(left, Ui.weight(1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(center, Ui.weight(1.15f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(right, Ui.weight(1.1f));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico…"));
        return root;
    }

    private View rivalChip;
    @Override public View firstFocus() { return first != null ? first : rivalChip; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            renderLeft(o);
            renderCenter(o);
            renderRight(o);
            setUpdated(o != null ? saved : 0, o != null);
        });
    }

    // ------------------------------------------------------------------ STATO

    private void renderLeft(JSONObject o) {
        left.removeAllViews();
        JSONObject site = o != null ? o.optJSONObject("site") : null;
        LinearLayout st = Ui.row(a);
        st.setPadding(dp(14), dp(12), dp(14), dp(12));
        Ui.focusable(st, 14, Ui.SURFACE);
        first = st;
        boolean up = site == null || site.optBoolean("up", true);
        st.addView(Ui.dot(a, site == null ? Ui.FAINT : up ? Ui.GREEN : Ui.RED, 16));
        st.addView(Ui.space(a, 12, 1));
        LinearLayout t = Ui.col(a);
        TextView big = Ui.bold(a, site == null ? "In attesa del backend" : up ? "ONLINE" : "OFFLINE", 22, site == null ? Ui.MUTED : up ? Ui.GREEN : Ui.RED);
        big.setIncludeFontPadding(true);
        t.addView(big);
        if (site != null) {
            String reason = site.optString("reason", "");
            String sub = (up ? "Risponde in " + site.optLong("ms") + " ms (" + speed(site.optLong("ms")) + ")" : reason) + " · controllato alle " + SiteScreen.hm(site.optLong("checkedAt"));
            t.addView(Ui.oneLine(Ui.text(a, sub, 11, Ui.MUTED)));
            if (up && !reason.isEmpty()) t.addView(Ui.oneLine(Ui.text(a, reason, 10, Ui.FAINT)));
        }
        st.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        st.addView(Ui.bold(a, "Centro di controllo ›", 11, Ui.ACCENT));
        st.setOnClickListener(v -> a.open(new SiteControlScreen(a)));
        left.addView(st);

        if (site == null) return;
        JSONArray checks = site.optJSONArray("checks");
        // tempo di risposta
        left.addView(SportViews.section(a, "Tempo di risposta · 24 ore"));
        Bars rt = new Bars(a).noValues();
        double[] ms = new double[288];
        int[] cols = new int[288];
        int n = checks != null ? checks.length() : 0;
        long sum = 0, cnt = 0, max = 0;
        for (int i = 0; i < 288; i++) {
            int k = n - 288 + i;
            JSONObject c = k >= 0 && checks != null ? checks.optJSONObject(k) : null;
            if (c == null) { ms[i] = 0; cols[i] = Ui.SURFACE_2; continue; }
            ms[i] = c.optBoolean("up") ? c.optDouble("ms") : 3000;
            cols[i] = !c.optBoolean("up") ? Ui.RED : c.optInt("ms") > 2500 ? Ui.ORANGE : c.optInt("ms") > 1200 ? Ui.YELLOW : Ui.GREEN;
            if (c.optBoolean("up")) { sum += c.optLong("ms"); cnt++; max = Math.max(max, c.optLong("ms")); }
        }
        rt.set(ms, new String[0], Ui.GREEN).colors(cols);
        left.addView(rt, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        left.addView(Ui.text(a, cnt > 0 ? "media " + (sum / cnt) + " ms (" + speed(sum / cnt) + ") · picco " + max + " ms (" + speed(max) + ")" : "", 10, Ui.FAINT));

        // disponibilità: 288 caselle fisse (5 minuti l'una) che si riempiono
        left.addView(SportViews.section(a, "Disponibilità · 24 h " + site.optString("uptime24h", "–") + "% · 7 gg " + site.optString("uptime7d", "–") + "%"));
        Bars upb = new Bars(a).noValues();
        double[] ones = new double[288];
        int[] uc = new int[288];
        for (int i = 0; i < 288; i++) {
            int k = n - 288 + i;
            JSONObject c = k >= 0 && checks != null ? checks.optJSONObject(k) : null;
            ones[i] = 1;
            uc[i] = c == null ? Ui.SURFACE_2 : c.optBoolean("up") ? Ui.GREEN : Ui.RED;
        }
        upb.set(ones, new String[0], Ui.GREEN).colors(uc);
        left.addView(upb, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(16)));
        JSONArray inc = site.optJSONArray("incidents");
        String last = inc != null && inc.length() > 0 ? "Ultimo problema: " + Rss.ago(inc.optJSONObject(0).optLong("start")) + " (" + inc.optJSONObject(0).optString("reason") + ")" : "Nessun problema registrato";
        TextView li = Ui.oneLine(Ui.text(a, last, 10, Ui.FAINT));
        li.setPadding(0, dp(4), 0, 0);
        left.addView(li);

        JSONObject wp = o.optJSONObject("wordpress");
        JSONArray com = wp != null ? wp.optJSONArray("latestComments") : null;
        if (com != null && com.length() > 0) {
            left.addView(SportViews.section(a, "Ultimi commenti · " + wp.optInt("comments") + " totali"));
            for (int i = 0; i < Math.min(2, com.length()); i++) {
                JSONObject c = com.optJSONObject(i);
                LinearLayout box = Ui.col(a);
                box.setPadding(dp(6), dp(3), dp(6), dp(3));
                Ui.focusable(box, 8, Ui.BG);
                box.addView(Ui.oneLine(Ui.bold(a, c.optString("author") + " · " + Rss.ago(c.optLong("date")), 10, Ui.ACCENT)));
                TextView ex = Ui.lines(Ui.text(a, Rss.clean(c.optString("excerpt")), 11, Ui.MUTED), 2);
                box.addView(ex);
                // OK sul commento: testo intero + QR per rispondere dal telefono
                box.setOnClickListener(v -> {
                    Rss.Item it = new Rss.Item();
                    it.title = "Commento di " + c.optString("author");
                    it.summary = Rss.clean(c.optString("excerpt")) + "\n\nInquadra il QR per rispondere dal telefono.";
                    it.link = c.optString("link", Config.SITE_URL);
                    it.source = "The Singletracks";
                    it.time = c.optLong("date");
                    a.open(new ArticleScreen(a, it));
                });
                left.addView(box);
                left.addView(Ui.space(a, 1, 3));
            }
        }
    }

    // ------------------------------------------------------------------ PUBBLICO

    private void renderCenter(JSONObject o) {
        center.removeAllViews();
        JSONObject ga = o != null ? o.optJSONObject("analytics") : null;
        boolean has = ga != null && ga.optJSONObject("today") != null;
        LinearLayout r1 = Ui.row(a), r2 = Ui.row(a);
        kpi(r1, "Utenti ora", ga == null || !ga.has("realtime") ? "–" : String.valueOf(ga.optInt("realtime")), "ultimi 30 min", Ui.GREEN);
        kpi(r1, "Oggi", val(ga, "today", "users"), "visualizz. " + val(ga, "today", "views"), Ui.TEXT);
        kpi(r1, "7 giorni", val(ga, "d7", "users"), "visualizz. " + val(ga, "d7", "views"), Ui.TEXT);
        kpi(r2, "30 giorni", val(ga, "d30", "users"), trend(ga), Ui.TEXT);
        JSONObject tot = ga != null ? ga.optJSONObject("total") : null;
        kpi(r2, "Utenti totali", val(ga, "total", "users"), tot != null ? "dal " + tot.optString("since") : "", Ui.ACCENT);
        kpi(r2, "Pagine viste totali", val(ga, "total", "views"), "articoli aperti in tutto", Ui.ACCENT);
        center.addView(r1, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        center.addView(Ui.space(a, 1, 6));
        center.addView(r2, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        if (!has) {
            TextView t = Ui.text(a, "Visitatori non ancora collegati: manca la chiave di Google Analytics (secret GA_SA_JSON su GitHub). "
                    + "Appena c'è, qui compaiono utenti in tempo reale, grafici e provenienza.", 12, Ui.MUTED);
            t.setPadding(dp(4), dp(14), dp(4), 0);
            t.setLineSpacing(0, 1.2f);
            center.addView(t);
            return;
        }
        JSONArray days = ga.optJSONArray("days");
        center.addView(SportViews.section(a, "Utenti · ultimi 30 giorni"));
        Bars db = new Bars(a).noValues();
        if (days != null && days.length() > 0) {
            double[] v = new double[days.length()];
            String[] l = new String[days.length()];
            for (int i = 0; i < days.length(); i++) {
                JSONObject d = days.optJSONObject(i);
                v[i] = d.optDouble("users");
                String ds = d.optString("d");
                l[i] = i % 5 == 0 && ds.length() == 8 ? ds.substring(6) + "/" + ds.substring(4, 6) : "";
            }
            db.set(v, l, Ui.GREEN);
        } else {
            JSONArray m = ga.optJSONArray("months");
            if (m != null) {
                double[] v = new double[m.length()];
                String[] l = new String[m.length()];
                for (int i = 0; i < m.length(); i++) { v[i] = m.optJSONObject(i).optDouble("users"); l[i] = m.optJSONObject(i).optString("ym").substring(4); }
                db.set(v, l, Ui.GREEN);
            }
        }
        center.addView(db, Ui.weightV(1));
        JSONArray ch = ga.optJSONArray("channels");
        if (ch != null && ch.length() > 0) {
            center.addView(SportViews.section(a, "Da dove arrivano · 30 giorni"));
            double total = 0;
            for (int i = 0; i < ch.length(); i++) total += ch.optJSONObject(i).optDouble("sessions");
            for (int i = 0; i < Math.min(4, ch.length()); i++) {
                JSONObject c = ch.optJSONObject(i);
                double share = total > 0 ? c.optDouble("sessions") / total : 0;
                LinearLayout r = Ui.row(a);
                r.setPadding(0, dp(2), 0, dp(2));
                r.addView(Ui.oneLine(Ui.text(a, c.optString("name"), 11, Ui.TEXT)), new LinearLayout.LayoutParams(dp(80), ViewGroup.LayoutParams.WRAP_CONTENT));
                View b = new View(a);
                b.setBackground(Ui.round(Ui.GREEN, dp(3)));
                View e = new View(a);
                r.addView(b, new LinearLayout.LayoutParams(0, dp(6), (float) Math.max(0.01, share)));
                r.addView(e, new LinearLayout.LayoutParams(0, dp(6), (float) Math.max(0.01, 1 - share)));
                r.addView(Ui.text(a, "  " + Math.round(share * 100) + "%", 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
                center.addView(r);
            }
        }
        String dv = shares(ga.optJSONArray("devices")), cy = shares(ga.optJSONArray("countries"));
        if (!dv.isEmpty()) center.addView(Ui.oneLine(Ui.text(a, dv, 11, Ui.MUTED)));
        if (!cy.isEmpty()) center.addView(Ui.oneLine(Ui.text(a, "🌍 " + cy, 11, Ui.MUTED)));
    }

    /** "📱 Smartphone 72% · 💻 PC 26%" */
    private static String shares(JSONArray arr) {
        if (arr == null || arr.length() == 0) return "";
        double tot = 0;
        for (int i = 0; i < arr.length(); i++) tot += arr.optJSONObject(i).optDouble("users");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append(o.optString("name")).append(" ").append(tot > 0 ? Math.round(o.optDouble("users") / tot * 100) : 0).append("%");
        }
        return sb.toString();
    }

    private void kpi(LinearLayout parent, String label, String value, String sub, int color) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(6), dp(10), dp(6));
        c.setBackground(Ui.round(Ui.SURFACE, dp(12)));
        c.addView(Ui.oneLine(Ui.text(a, label, 10, Ui.MUTED)));
        c.addView(Ui.oneLine(Ui.bold(a, value, 20, color)));
        c.addView(Ui.oneLine(Ui.text(a, sub, 9, sub.startsWith("▼") ? Ui.RED : sub.startsWith("▲") ? Ui.GREEN : Ui.FAINT)));
        LinearLayout.LayoutParams p = Ui.weight(1);
        p.setMargins(parent.getChildCount() == 0 ? 0 : dp(6), 0, 0, 0);
        parent.addView(c, p);
    }

    private static String val(JSONObject ga, String group, String key) {
        if (ga == null) return "–";
        JSONObject g = ga.optJSONObject(group);
        if (g == null) return "–";
        return String.format(Locale.ITALY, "%,d", g.optLong(key));
    }

    private static String trend(JSONObject ga) {
        if (ga == null) return "";
        JSONObject d = ga.optJSONObject("d30");
        if (d == null || d.optLong("prevUsers") <= 0) return "";
        double ch = (d.optLong("users") - d.optLong("prevUsers")) * 100.0 / d.optLong("prevUsers");
        return (ch >= 0 ? "▲ " : "▼ ") + String.format(Locale.ITALY, "%.0f%%", Math.abs(ch)) + " vs mese prima";
    }

    // ------------------------------------------------------------------ CONTENUTI

    private void renderRight(JSONObject o) {
        right.removeAllViews();
        JSONObject wp = o != null ? o.optJSONObject("wordpress") : null;
        JSONArray posts = wp != null ? wp.optJSONArray("latestPosts") : null;
        right.addView(SportViews.section(a, "Ultimi articoli · " + (wp != null ? wp.optInt("posts") : 0) + " pubblicati"));
        JSONObject ga = o != null ? o.optJSONObject("analytics") : null;
        JSONArray top = ga != null ? ga.optJSONArray("top") : null;
        JSONArray day = ga != null ? ga.optJSONArray("topToday") : null;
        if (day != null && day.length() > 0) {
            StringBuilder ds = new StringBuilder(), dl = new StringBuilder();
            for (int i = 0; i < day.length(); i++) {
                String s = (i + 1) + ".  " + day.optJSONObject(i).optString("title") + "  ·  " + day.optJSONObject(i).optInt("views");
                if (i < 3) ds.append(i > 0 ? "\n" : "").append(s);
                dl.append(i > 0 ? "\n" : "").append(s).append(" visite");
            }
            android.widget.TextView dt = Ui.lines(Ui.bold(a, "🚀 Più letti OGGI\n" + ds, 12, Ui.TEXT), 7);
            dt.setPadding(dp(10), dp(8), dp(10), dp(8));
            Ui.focusable(dt, 10, Ui.SURFACE_2);
            dt.setOnClickListener(v -> a.open(new BigTextScreen(a, "🚀 Gli articoli più letti oggi", "Si aggiorna durante la giornata", new String[][]{{"Oggi", dl.toString()}}, null)));
            right.addView(dt);
        }
        JSONObject seo = ga != null ? ga.optJSONObject("seo") : null;
        boolean seoOk = seo != null && !seo.has("error");
        int maxPosts = (top != null && top.length() > 0) ? (day != null && day.length() > 0 ? 2 : seoOk ? 3 : 4) : 6;
        if (posts != null && posts.length() > 0) {
            for (int i = 0; i < Math.min(maxPosts, posts.length()); i++) right.addView(post(posts.optJSONObject(i)));
        } else {
            // ripiego: feed RSS passando dal backend
            LinearLayout list = Ui.col(a);
            right.addView(list);
            Net.cached("site-feed", Config.SITE_FEED, null, 15 * 60_000, (body, fresh, saved) -> {
                List<Rss.Item> items = Rss.parse(body, Config.SITE_NAME);
                list.removeAllViews();
                for (int i = 0; i < Math.min(6, items.size()); i++) {
                    Rss.Item it = items.get(i);
                    JSONObject p = new JSONObject();
                    try { p.put("title", it.title).put("link", it.link).put("date", it.time).put("image", it.image); } catch (Exception ignored) { }
                    list.addView(post(p));
                }
            });
        }
        if (top != null && top.length() > 0) {
            right.addView(SportViews.section(a, "Più letti · 30 giorni"));
            for (int i = 0; i < Math.min(4, top.length()); i++) {
                JSONObject x = top.optJSONObject(i);
                LinearLayout r = Ui.row(a);
                r.setPadding(dp(4), dp(2), dp(4), dp(2));
                Ui.focusable(r, 6, Ui.BG);
                final String title = x.optString("title").replaceAll("\\s*[-|–]\\s*The Singletracks.*$", "");
                final String path = x.optString("path");
                r.setOnClickListener(v -> {
                    Rss.Item it = new Rss.Item();
                    it.title = title; it.source = "The Singletracks · più letti";
                    it.summary = Bars.compact(x.optDouble("views")) + " visualizzazioni negli ultimi 30 giorni.";
                    it.link = Config.SITE_URL.replaceAll("/+$", "") + (path.startsWith("/") ? path : "/" + path);
                    a.open(new ArticleScreen(a, it));
                });
                r.addView(Ui.bold(a, (i + 1) + "", 12, Ui.ACCENT), new LinearLayout.LayoutParams(dp(18), ViewGroup.LayoutParams.WRAP_CONTENT));
                r.addView(Ui.oneLine(Ui.text(a, x.optString("title").replaceAll("\\s*[-|–]\\s*The Singletracks.*$", ""), 12, Ui.TEXT)), Ui.weight(1));
                r.addView(Ui.text(a, Bars.compact(x.optDouble("views")), 11, Ui.MUTED));
                right.addView(r);
            }
        }
        if (seoOk) {
            right.addView(SportViews.section(a, "Google Search · " + seo.optString("period")));
            right.addView(Ui.oneLine(Ui.bold(a, seo.optInt("clicks") + " click · " + String.format(Locale.ITALY, "%,d", seo.optInt("impressions")) + " impressioni", 12, Ui.TEXT)));
            right.addView(Ui.oneLine(Ui.text(a, "CTR " + seo.optString("ctr") + "% · posizione media " + seo.optString("position"), 11, Ui.MUTED)));
            JSONArray q = seo.optJSONArray("queries");
            if (q != null && q.length() > 0) {
                StringBuilder sb = new StringBuilder("🔎 ");
                for (int i = 0; i < Math.min(3, q.length()); i++) { if (i > 0) sb.append(" · "); sb.append(q.optJSONObject(i).optString("q")); }
                right.addView(Ui.oneLine(Ui.text(a, sb.toString(), 11, Ui.FAINT)));
            }
            JSONArray op = seo.optJSONArray("opportunities");
            TextView radar = Ui.oneLine(Ui.bold(a, "🎯 Radar SEO: " + (op != null ? op.length() : 0) + " ricerche vicine alla prima pagina ›", 11, Ui.ACCENT));
            radar.setPadding(dp(6), dp(4), dp(6), dp(4));
            Ui.focusable(radar, 6, Ui.BG);
            radar.setOnClickListener(v -> a.open(new SeoScreen(a, seo)));
            right.addView(radar);
        }
    }

    private View post(JSONObject p) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(6), dp(4), dp(6), dp(4));
        Ui.focusable(r, 8, Ui.SURFACE);
        ImageView iv = Ui.image(a, 64, 40);
        iv.setBackground(Ui.round(Ui.SURFACE_2, dp(6)));
        iv.setClipToOutline(true);
        String img = p.optString("image");
        if (!img.isEmpty()) Img.load(iv, img, 200);
        r.addView(iv);
        r.addView(Ui.space(a, 8, 1));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.lines(Ui.bold(a, p.optString("title"), 12, Ui.TEXT), 2));
        t.addView(Ui.text(a, Rss.ago(p.optLong("date")), 10, Ui.FAINT));
        r.addView(t, Ui.weightW(1));
        r.setOnClickListener(v -> {
            Rss.Item it = new Rss.Item();
            it.title = p.optString("title");
            it.link = p.optString("link");
            it.time = p.optLong("date");
            it.image = img;
            it.summary = p.optString("excerpt");
            it.source = Config.SITE_NAME;
            a.open(new ArticleScreen(a, it));
        });
        return r;
    }

    static String hm(long t) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(t);
        return String.format(Locale.ROOT, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE));
    }

    /** Il tempo di risposta del sito a parole: sotto 0,3 s super, poi ottimo, buono, lento, insufficiente (oltre 2,5 s). */
    static String speed(long ms) {
        return ms < 300 ? "super" : ms < 700 ? "ottimo" : ms < 1200 ? "buono" : ms < 2500 ? "lento" : "insufficiente";
    }
}
