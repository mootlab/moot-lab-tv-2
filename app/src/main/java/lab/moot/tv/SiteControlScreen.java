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
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The Singletracks · Centro di controllo: salute tecnica del sito, provenienza dei visitatori,
 * anno in corso, più letti oggi e la Redazione (settimana, programmati, bozze, commenti da moderare).
 */
public class SiteControlScreen extends Screen {

    private LinearLayout health, traffic, desk;
    private View first;
    private long loadedAt;

    public SiteControlScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Centro di controllo · The Singletracks", "Salute tecnica · visitatori · redazione", Ui.GREEN));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        health = Ui.panel(a);
        traffic = Ui.panel(a);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        desk = Ui.col(a);
        sv.addView(desk);
        cols.addView(health, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(traffic, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.15f));
        main.addView(cols, Ui.weightV(1));
        health.addView(empty("Controllo il sito…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            setUpdated(saved, o != null);
            Backend.api("/api/sitehealth", 30 * 60_000, (h, s2) -> renderHealth(o, h));
            renderTraffic(o != null ? o.optJSONObject("analytics") : null);
        });
        if (Config.GENITORI) {
            desk.removeAllViews();
            desk.addView(SportViews.section(a, "📝 Redazione"));
            desk.addView(Ui.text(a, "Bozze, articoli programmati e commenti si vedono solo sulla TV di Cri. Qui trovi lo stato del sito e le visite.", 11, Ui.MUTED));
        } else Backend.api("/api/editorial", 5 * 60_000, (e, s3) -> renderDesk(e));
    }

    // ------------------------------------------------------------------ salute tecnica

    private void renderHealth(JSONObject st, JSONObject h) {
        health.removeAllViews();
        health.addView(SportViews.section(a, "🩺 Salute tecnica"));
        JSONObject site = st != null ? st.optJSONObject("site") : null;
        boolean up = site == null || site.optBoolean("up", true);
        line("Sito raggiungibile", site == null ? "–" : up ? "Online · " + site.optLong("ms") + " ms" : "OFFLINE", site == null ? 0 : up ? 1 : -1);
        String ssl = h != null ? h.optString("sslExpires", "") : "";
        long sd = days(ssl);
        line("Certificato HTTPS", ssl.isEmpty() || ssl.equals("null") ? "valido (scadenza n.d.)" : "valido · scade tra " + sd + " gg", ssl.isEmpty() || ssl.equals("null") ? 0 : sd > 14 ? 1 : sd > 0 ? 0 : -1);
        line("WordPress REST API", h == null ? "–" : h.optBoolean("rest") ? "Operativa" : "Non risponde", h == null ? 0 : h.optBoolean("rest") ? 1 : -1);
        line("Feed RSS", h == null ? "–" : h.optBoolean("rss") ? "Operativo" : "Non risponde", h == null ? 0 : h.optBoolean("rss") ? 1 : -1);
        JSONObject ga = st != null ? st.optJSONObject("analytics") : null;
        line("Google Analytics", ga != null && !ga.has("error") ? "Collegato" : "Non collegato", ga != null && !ga.has("error") ? 1 : -1);
        String v = h != null ? h.optString("wpVersion", "") : "", latest = h != null ? h.optString("wpLatest", "") : "";
        if (!v.isEmpty() && !v.equals("null"))
            line("Versione WordPress", v + (latest.isEmpty() || latest.equals("null") ? "" : v.equals(latest) ? " · aggiornato" : " · disponibile " + latest), latest.isEmpty() || v.equals(latest) ? 1 : 0);
        else line("Versione WordPress", "nascosta dal tema", 0);
        String dom = h != null ? h.optString("domainExpires", "") : "";
        long dd = days(dom);
        line("Dominio", dom.isEmpty() || dom.equals("null") ? "–" : "rinnovo tra " + dd + " gg (" + date(dom) + ")", dom.isEmpty() || dom.equals("null") ? 0 : dd > 30 ? 1 : dd > 0 ? 0 : -1);
        JSONObject sp = h != null ? h.optJSONObject("speed") : null;
        if (sp != null) line("Velocità (mobile, Google)", sp.optInt("score") + "/100 · LCP " + sp.optString("lcp"), sp.optInt("score") >= 80 ? 1 : sp.optInt("score") >= 50 ? 0 : -1);
        else line("Velocità (mobile, Google)", "in misurazione…", 0);
        line("Ultimo backup", "da verificare (serve il plugin di backup)", 0);
        TextView n = Ui.text(a, "Controlli ogni 6 ore; online/offline ogni 5 minuti con avviso Telegram.", 9, Ui.FAINT);
        n.setPadding(0, dp(6), 0, 0);
        health.addView(n);
    }

    private void line(String label, String value, int state) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(6), dp(4), dp(6), dp(4));
        Ui.focusable(r, 6, Ui.BG);
        if (first == null) first = r;
        r.addView(Ui.dot(a, state > 0 ? Ui.GREEN : state < 0 ? Ui.RED : Ui.ORANGE, 9));
        r.addView(Ui.space(a, 8, 1));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.oneLine(Ui.bold(a, label, 12, Ui.TEXT)));
        t.addView(Ui.oneLine(Ui.text(a, value, 10, Ui.MUTED)));
        r.addView(t, Ui.weightW(1));
        health.addView(r);
    }

    // ------------------------------------------------------------------ visitatori

    private void renderTraffic(JSONObject ga) {
        traffic.removeAllViews();
        traffic.addView(SportViews.section(a, "🌍 Da dove arrivano · 30 giorni"));
        JSONArray src = ga != null ? ga.optJSONArray("sources") : null;
        if (src == null || src.length() == 0) traffic.addView(Ui.text(a, "Dati in arrivo al prossimo aggiornamento di Analytics", 11, Ui.FAINT));
        double tot = 0;
        for (int i = 0; src != null && i < src.length(); i++) tot += src.optJSONObject(i).optDouble("sessions");
        for (int i = 0; src != null && i < src.length(); i++) {
            JSONObject x = src.optJSONObject(i);
            int pct = tot > 0 ? (int) Math.round(x.optDouble("sessions") * 100 / tot) : 0;
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, dp(3), 0, dp(3));
            r.addView(Ui.oneLine(Ui.text(a, x.optString("name"), 12, Ui.TEXT)), new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout bar = Ui.row(a);
            View f = new View(a);
            f.setBackground(Ui.round(Ui.GREEN, dp(3)));
            View e = new View(a);
            bar.addView(f, new LinearLayout.LayoutParams(0, dp(6), Math.max(1, pct)));
            bar.addView(e, new LinearLayout.LayoutParams(0, dp(6), Math.max(1, 100 - pct)));
            r.addView(bar, Ui.weightW(1));
            r.addView(Ui.bold(a, pct + "%", 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
            traffic.addView(r);
        }
        JSONObject y = ga != null ? ga.optJSONObject("year") : null;
        if (y != null && y.optLong("users") > 0) {
            traffic.addView(SportViews.section(a, "📆 Anno " + y.optInt("year")));
            long u = y.optLong("users"), pu = y.optLong("prevUsers");
            traffic.addView(Ui.oneLine(Ui.bold(a, String.format(Locale.ITALY, "%,d utenti · %,d pagine viste", u, y.optLong("views")), 13, Ui.TEXT)));
            if (pu > 0) traffic.addView(Ui.oneLine(Ui.text(a, String.format(Locale.ITALY, "anno scorso (intero): %,d utenti · %,d pagine", pu, y.optLong("prevViews")), 10, Ui.MUTED)));
        }
        JSONArray today = ga != null ? ga.optJSONArray("topToday") : null;
        traffic.addView(SportViews.section(a, "🔥 Più letti oggi"));
        if (today == null || today.length() == 0) traffic.addView(Ui.text(a, "Ancora nessun dato oggi", 11, Ui.FAINT));
        for (int i = 0; today != null && i < today.length(); i++) {
            JSONObject x = today.optJSONObject(i);
            final String title = x.optString("title").replaceAll("\\s*[-|–]\\s*The Singletracks.*$", ""), path = x.optString("path");
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(4), dp(2), dp(4), dp(2));
            Ui.focusable(r, 6, Ui.BG);
            r.addView(Ui.bold(a, (i + 1) + "", 12, Ui.ACCENT), new LinearLayout.LayoutParams(dp(18), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.oneLine(Ui.text(a, title, 12, Ui.TEXT)), Ui.weightW(1));
            r.addView(Ui.text(a, String.valueOf(x.optInt("views")), 11, Ui.MUTED));
            r.setOnClickListener(v -> {
                Rss.Item it = new Rss.Item();
                it.title = title; it.source = "The Singletracks · più letti oggi";
                it.link = Config.SITE_URL.replaceAll("/+$", "") + (path.startsWith("/") ? path : "/" + path);
                a.open(new ArticleScreen(a, it));
            });
            traffic.addView(r);
        }
    }

    // ------------------------------------------------------------------ redazione

    private void renderDesk(JSONObject e) {
        desk.removeAllViews();
        desk.addView(SportViews.section(a, "📝 Redazione"));
        if (e == null) { desk.addView(Ui.text(a, "Dati non disponibili ora", 11, Ui.FAINT)); return; }
        boolean auth = e.optBoolean("auth");
        LinearLayout k = Ui.row(a);
        k.addView(kpi("Programmati", auth ? String.valueOf(e.optInt("scheduledTotal")) : "–"), Ui.weightW(1));
        k.addView(Ui.space(a, 6, 1));
        k.addView(kpi("Bozze", auth ? String.valueOf(e.optInt("draftsTotal")) : "–"), Ui.weightW(1));
        k.addView(Ui.space(a, 6, 1));
        k.addView(kpi("Da moderare", auth ? String.valueOf(e.optInt("pendingTotal")) : "–"), Ui.weightW(1));
        desk.addView(k);
        // settimana: pubblicati + programmati, giorno per giorno
        desk.addView(SportViews.section(a, "🗓 La settimana"));
        java.util.List<JSONObject> week = new java.util.ArrayList<>();
        JSONArray pub = e.optJSONArray("published"), sch = e.optJSONArray("scheduled");
        for (int i = 0; pub != null && i < pub.length(); i++) week.add(pub.optJSONObject(i));
        for (int i = 0; sch != null && i < sch.length(); i++) week.add(sch.optJSONObject(i));
        java.util.Collections.sort(week, (x, y) -> x.optString("date").compareTo(y.optString("date")));
        if (week.isEmpty()) desk.addView(Ui.text(a, "Nessun articolo questa settimana", 11, Ui.FAINT));
        for (JSONObject x : week) {
            boolean planned = "programmato".equals(x.optString("status"));
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(6), dp(4), dp(6), dp(4));
            Ui.focusable(r, 8, Ui.SURFACE);
            r.addView(Ui.bold(a, dayLabel(x.optString("date")), 11, planned ? Ui.ACCENT : Ui.GREEN), new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.oneLine(Ui.text(a, x.optString("title"), 12, Ui.TEXT)), Ui.weightW(1));
            r.addView(Ui.badge(a, planned ? "PROGRAMMATO" : "PUBBLICATO", planned ? 0xFF3A3420 : 0xFF1C2A20, planned ? Ui.ACCENT : Ui.GREEN));
            desk.addView(r);
            desk.addView(Ui.space(a, 1, 3));
        }
        if (!auth) {
            TextView t = Ui.text(a, "Per vedere programmati, bozze e commenti da moderare serve una \"password per le applicazioni\" di WordPress (Utenti → Profilo → Password applicazioni): mettila su GitHub come WP_USER e WP_APP_PASSWORD.", 10, Ui.MUTED);
            t.setPadding(0, dp(8), 0, 0);
            desk.addView(t);
            return;
        }
        JSONArray dr = e.optJSONArray("drafts");
        if (dr != null && dr.length() > 0) {
            desk.addView(SportViews.section(a, "✏️ Bozze recenti"));
            for (int i = 0; i < dr.length(); i++) desk.addView(Ui.oneLine(Ui.text(a, "• " + dr.optJSONObject(i).optString("title"), 11, Ui.TEXT)));
        }
        JSONArray pc = e.optJSONArray("pending");
        if (pc != null && pc.length() > 0) {
            desk.addView(SportViews.section(a, "💬 Commenti da moderare"));
            for (int i = 0; i < pc.length(); i++) {
                JSONObject c = pc.optJSONObject(i);
                desk.addView(Ui.oneLine(Ui.bold(a, c.optString("author"), 11, Ui.ACCENT)));
                desk.addView(Ui.lines(Ui.text(a, c.optString("text"), 10, Ui.MUTED), 2));
            }
        }
    }

    private View kpi(String label, String value) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(6), dp(6), dp(6), dp(6));
        c.setBackground(Ui.round(Ui.SURFACE, dp(10)));
        c.addView(Ui.bold(a, value, 20, Ui.TEXT));
        c.addView(Ui.oneLine(Ui.text(a, label, 10, Ui.MUTED)));
        return c;
    }

    // ------------------------------------------------------------------ date

    private static long parse(String iso) {
        if (iso == null || iso.length() < 10 || iso.equals("null")) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(iso.length() >= 19 ? iso.substring(0, 19) : iso.substring(0, 10) + "T00:00:00").getTime();
        } catch (Exception e) { return 0; }
    }

    private static long days(String iso) { long t = parse(iso); return t == 0 ? 0 : (t - System.currentTimeMillis()) / 86_400_000L; }

    private static String date(String iso) { long t = parse(iso); return t == 0 ? "" : new SimpleDateFormat("dd/MM/yyyy", Locale.ITALY).format(new Date(t)); }

    private static String dayLabel(String iso) {
        long t = parse(iso);
        if (t == 0) return "";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Espn.date(c);
    }
}
