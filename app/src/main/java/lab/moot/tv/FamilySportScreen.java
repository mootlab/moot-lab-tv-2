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

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Versione genitori: "Il mio sport". Profilo Strava di papà (camminate, bici, palestra…), stato di forma
 * e, a destra, le notizie di sport. Finché Strava non è collegato mostra il QR per collegarlo.
 */
public class FamilySportScreen extends Screen {

    private static final int ORANGE = 0xFFFC4C02;
    private LinearLayout left, right;
    private long loadedAt;
    private View first;

    public FamilySportScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Il mio sport", "Camminate, bici, palestra · da Strava · e le notizie di sport", ORANGE));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.col(a);
        ScrollView ls = new ScrollView(a);
        ls.setFocusable(false);
        ls.setVerticalScrollBarEnabled(false);
        ls.addView(left);
        cols.addView(ls, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.4f));
        cols.addView(Ui.space(a, 12, 1));
        right = Ui.col(a);
        ScrollView rs = new ScrollView(a);
        rs.setFocusable(false);
        rs.setVerticalScrollBarEnabled(false);
        rs.addView(right);
        cols.addView(rs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico le attività…"));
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
            JSONObject s = o != null ? o.optJSONObject("strava") : null;
            renderLeft(s != null && s.optJSONObject("allSports") != null ? s : null);
        });
        Backend.api("/api/news?topic=Sport", 10 * 60_000, (o, s) -> renderNews(NewsScreen.fromJson(o)));
    }

    // ------------------------------------------------------------------ attività

    private void renderLeft(JSONObject s) {
        left.removeAllViews();
        first = null;
        if (s == null) { connect(); return; }
        JSONObject al = s.optJSONObject("allSports");
        JSONObject ath = s.optJSONObject("athlete");
        String nm = ath != null ? ath.optString("name") : "";
        // stato di forma
        LinearLayout st = Ui.panel(a);
        Ui.focusable(st, 14, Ui.SURFACE);
        first = st;
        int week = al.optInt("week"), avg = al.optInt("avg4");
        String status = al.optString("status");
        int col = week >= 150 ? Ui.GREEN : week >= 75 ? Ui.ACCENT : Ui.ORANGE;
        st.addView(Ui.text(a, (nm.isEmpty() ? "" : nm + " · ") + "stato di forma", 11, Ui.MUTED));
        st.addView(Ui.bold(a, status, 22, col));
        st.addView(Ui.text(a, "Questa settimana " + week + " minuti di movimento (consigliati almeno 150) · media delle 4 settimane prima: " + avg + " min", 11, Ui.TEXT));
        // barra verso i 150 minuti
        LinearLayout bar = Ui.row(a);
        bar.setBackground(Ui.round(Ui.SURFACE_2, dp(4)));
        int pct = Math.max(2, Math.min(100, week * 100 / 150));
        View fill = new View(a);
        fill.setBackground(Ui.round(col, dp(4)));
        bar.addView(fill, new LinearLayout.LayoutParams(0, dp(8), pct));
        if (pct < 100) bar.addView(new View(a), new LinearLayout.LayoutParams(0, dp(8), 100 - pct));
        LinearLayout.LayoutParams bp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        bp.setMargins(0, dp(6), 0, dp(4));
        st.addView(bar, bp);
        if (!al.isNull("daysSince")) {
            int d = al.optInt("daysSince");
            st.addView(Ui.text(a, d == 0 ? "Ultima attività: oggi 👏" : d == 1 ? "Ultima attività: ieri" : "Ultima attività: " + d + " giorni fa", 10, Ui.FAINT));
        }
        left.addView(st);
        left.addView(Ui.space(a, 1, 8));
        // numeri del mese
        JSONObject m = al.optJSONObject("last30"), p = al.optJSONObject("prev30"), y = al.optJSONObject("year");
        LinearLayout k = Ui.row(a);
        k.addView(kpi("Ultimi 30 giorni", m.optInt("n") + " attività", hours(m.optInt("min")) + " · " + fmt(m.optDouble("km")) + " km"), Ui.weightW(1));
        k.addView(Ui.space(a, 8, 1));
        int dn = m.optInt("min") - p.optInt("min");
        k.addView(kpi("Rispetto al mese prima", (dn >= 0 ? "+" : "−") + hours(Math.abs(dn)), dn >= 0 ? "più movimento 💪" : "un po' meno"), Ui.weightW(1));
        k.addView(Ui.space(a, 8, 1));
        k.addView(kpi("Da gennaio", y.optInt("n") + " attività", fmt(y.optDouble("km")) + " km · " + hours(y.optInt("min"))), Ui.weightW(1));
        left.addView(k);
        // per sport
        left.addView(SportViews.section(a, "Cosa ha fatto negli ultimi 30 giorni"));
        JSONArray per = al.optJSONArray("per");
        if (per == null || per.length() == 0) left.addView(Ui.text(a, "Nessuna attività negli ultimi 30 giorni", 11, Ui.FAINT));
        for (int i = 0; per != null && i < per.length(); i++) {
            JSONObject x = per.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(8), dp(5), dp(8), dp(5));
            Ui.focusable(r, 8, Ui.SURFACE);
            r.addView(Ui.text(a, x.optString("icon"), 18, Ui.TEXT), new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.bold(a, x.optString("name"), 13, Ui.TEXT), Ui.weightW(1));
            String km = x.optDouble("km") > 0 ? " · " + fmt(x.optDouble("km")) + " km" : "";
            r.addView(Ui.text(a, x.optInt("n") + (x.optInt("n") == 1 ? " volta" : " volte") + " · " + hours(x.optInt("min")) + km, 12, Ui.MUTED));
            left.addView(r);
            left.addView(Ui.space(a, 1, 3));
        }
        // settimane
        left.addView(SportViews.section(a, "Minuti di movimento, settimana per settimana"));
        JSONArray w = al.optJSONArray("weeks");
        LinearLayout chart = Ui.row(a);
        chart.setGravity(Gravity.BOTTOM);
        int max = 150;
        for (int i = 0; w != null && i < w.length(); i++) max = Math.max(max, w.optInt(i));
        for (int i = 0; w != null && i < w.length(); i++) {
            LinearLayout c = Ui.col(a);
            c.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            int v = w.optInt(i);
            TextView lab = Ui.text(a, String.valueOf(v), 9, Ui.FAINT);
            lab.setGravity(Gravity.CENTER);
            c.addView(lab);
            View b = new View(a);
            b.setBackground(Ui.round(i == w.length() - 1 ? ORANGE : v >= 150 ? Ui.GREEN : 0xFF3A4150, dp(3)));
            c.addView(b, new LinearLayout.LayoutParams(dp(22), Math.max(dp(2), dp(70) * v / max)));
            TextView wl = Ui.text(a, i == w.length() - 1 ? "ora" : "-" + (w.length() - 1 - i) + "s", 9, Ui.FAINT);
            wl.setGravity(Gravity.CENTER);
            c.addView(wl);
            chart.addView(c, Ui.weightW(1));
        }
        left.addView(chart, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(105)));
        // ultime attività
        left.addView(SportViews.section(a, "Ultime attività"));
        JSONArray last = al.optJSONArray("last");
        for (int i = 0; last != null && i < last.length(); i++) {
            JSONObject x = last.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(8), dp(4), dp(8), dp(4));
            Ui.focusable(r, 8, Ui.SURFACE);
            r.addView(Ui.text(a, x.optString("icon"), 15, Ui.TEXT), new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 12, Ui.TEXT)));
            String det = day(x.optString("date")) + " · " + x.optString("type") + " · " + hours(x.optInt("min"))
                    + (x.optDouble("km") > 0 ? " · " + fmt(x.optDouble("km")) + " km" : "")
                    + (x.optInt("elev") > 20 ? " · " + x.optInt("elev") + " m D+" : "")
                    + (x.optInt("hr") > 0 ? " · ❤ " + x.optInt("hr") : "");
            t.addView(Ui.oneLine(Ui.text(a, det, 10, Ui.MUTED)));
            r.addView(t, Ui.weightW(1));
            left.addView(r);
            left.addView(Ui.space(a, 1, 3));
        }
    }

    /** Strava non ancora collegato: QR per collegarlo dal telefono di papà. */
    private void connect() {
        LinearLayout c = Ui.panel(a);
        Ui.focusable(c, 14, Ui.SURFACE);
        first = c;
        c.addView(Ui.bold(a, "Collega Strava", 18, ORANGE));
        c.addView(Ui.text(a, "Inquadra il QR col telefono, entra con il tuo account Strava e premi \"Autorizza\". Da quel momento qui compaiono camminate, giri in bici e palestra, con lo stato di forma. Si guarda soltanto: dalla TV non si può modificare niente.", 12, Ui.TEXT));
        ImageView qr = new ImageView(a);
        try { qr.setImageBitmap(Ui.qr(Config.WORKER_URL.replaceAll("/+$", "") + "/strava/connect?key=" + Config.WORKER_KEY, dp(170))); } catch (Exception ignored) { }
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(170), dp(170));
        qp.setMargins(0, dp(12), 0, dp(8));
        qp.gravity = Gravity.CENTER_HORIZONTAL;
        c.addView(qr, qp);
        c.addView(Ui.text(a, "Nessun account? Si crea gratis dall'app Strava. Anche senza orologio: basta avviare la registrazione dal telefono quando si cammina o si va in bici.", 10, Ui.FAINT));
        left.addView(c);
    }

    // ------------------------------------------------------------------ notizie di sport

    private void renderNews(List<Rss.Item> items) {
        right.removeAllViews();
        right.addView(SportViews.section(a, "📰 Notizie di sport"));
        if (items.isEmpty()) { right.addView(Ui.text(a, "Notizie non disponibili ora", 11, Ui.FAINT)); return; }
        for (int i = 0; i < Math.min(20, items.size()); i++) {
            Rss.Item it = items.get(i);
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(6), dp(5), dp(6), dp(5));
            Ui.focusable(r, 8, Ui.SURFACE);
            if (!it.image.isEmpty()) {
                ImageView iv = Ui.image(a, 88, 56);
                iv.setBackground(Ui.round(Ui.SURFACE_2, dp(6)));
                iv.setClipToOutline(true);
                Img.load(iv, it.image, 300);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(88), dp(56));
                ip.setMargins(0, 0, dp(8), 0);
                r.addView(iv, ip);
            }
            LinearLayout t = Ui.col(a);
            t.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
            t.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 10, ORANGE)));
            r.addView(t, Ui.weightW(1));
            r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            right.addView(r);
            right.addView(Ui.space(a, 1, 4));
        }
    }

    // ------------------------------------------------------------------ utilità

    private View kpi(String label, String value, String sub) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(6), dp(10), dp(6));
        c.setBackground(Ui.round(Ui.SURFACE_2, dp(12)));
        c.addView(Ui.oneLine(Ui.text(a, label, 10, Ui.MUTED)));
        c.addView(Ui.oneLine(Ui.bold(a, value, 16, Ui.TEXT)));
        c.addView(Ui.oneLine(Ui.text(a, sub, 10, Ui.FAINT)));
        return c;
    }

    private static String hours(int min) {
        if (min < 60) return min + " min";
        return (min / 60) + " h " + (min % 60 > 0 ? String.format(Locale.ROOT, "%02d", min % 60) : "");
    }

    private static String fmt(double v) {
        return v >= 100 ? String.format(Locale.ITALY, "%,.0f", v) : String.format(Locale.ITALY, "%.1f", v);
    }

    private static String day(String iso) {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            Calendar c = Calendar.getInstance();
            c.setTime(f.parse(iso));
            return Espn.date(c);
        } catch (Exception e) { return ""; }
    }
}
