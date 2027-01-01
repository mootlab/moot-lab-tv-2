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

/** Verona Live: incidenti, code, chiusure, cantieri e trasporti quasi in diretta; in evidenza il tragitto casa → Borgo Trento. */
public class TrafficScreen extends Screen {

    private LinearLayout list, side;
    private JSONArray quakes;
    private long loadedAt;
    private View first;

    private static final Object[][] WORKS = BigWorkScreen.WORKS;

    /** Piccolo riquadro con il conto alla rovescia dei grandi lavori, secondo i termini annunciati. */
    private View works() {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.bold(a, "⏳ Grandi lavori", 12, Ui.MUTED));
        java.util.Calendar now = java.util.Calendar.getInstance();
        for (int wi = 0; wi < 4; wi++) { // le altre si aprono da "altre opere"
            Object[] w = WORKS[wi];
            final int idx = wi;
            java.util.Calendar t = java.util.Calendar.getInstance();
            t.set((Integer) w[1], (Integer) w[2] - 1, (Integer) w[3], 23, 59);
            long days = (t.getTimeInMillis() - now.getTimeInMillis()) / 86_400_000L;
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(10), dp(5), dp(10), dp(5));
            Ui.focusable(c, 10, Ui.SURFACE);
            c.setOnClickListener(v -> a.open(new BigWorkScreen(a, idx)));
            c.addView(Ui.oneLine(Ui.bold(a, (String) w[0] + " ›", 12, Ui.TEXT)));
            c.addView(Ui.oneLine(Ui.bold(a, days >= 0 ? "mancano " + days + " giorni" : "scadenza superata da " + (-days) + " giorni", 13, days < 0 ? Ui.RED : days < 120 ? Ui.ORANGE : Ui.ACCENT)));
            c.addView(Ui.oneLine(Ui.text(a, (String) w[4], 10, Ui.FAINT)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(8), 0, 0, 0);
            row.addView(c, lp);
        }
        row.addView(Ui.space(a, 8, 1));
        row.addView(Ui.chip(a, "altre opere ›", v -> a.open(new BigWorkScreen(a, 4))));
        return row;
    }

    public TrafficScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackground(Ui.page());
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Verona Live", "Incidenti · code · strade chiuse · cantieri · autobus — ultime 48 ore, aggiornato ogni 4 minuti", Ui.RED));
        LinearLayout tbar = Ui.row(a);
        tbar.addView(Ui.chip(a, "📰 L'Arena e VeronaSera", v -> a.open(new TopicNewsScreen(a, "Arena e VeronaSera", "📰 Notizie di Verona · L'Arena e VeronaSera"))));
        tbar.addView(Ui.space(a, 8, 1));
        tbar.addView(Ui.chip(a, "💊 Farmacie di turno", v -> a.open(new PharmacyScreen(a))));
        tbar.addView(Ui.space(a, 8, 1));
        tbar.addView(Ui.chip(a, "🍽 Cibo e negozi", v -> a.open(new PizzaScreen(a))));
        tbar.addView(Ui.space(a, 8, 1));
        tbar.addView(Ui.chip(a, "🧭 Utili in città", v -> a.open(new CityScreen(a, "smog"))));
        if (!Config.GENITORI) {
            tbar.addView(Ui.space(a, 8, 1));
            tbar.addView(Ui.chip(a, "🚌 Al lavoro", v -> a.open(new CityScreen(a, "work"))));
        }
        Ui.equal(tbar);
        main.addView(tbar);
        main.addView(Ui.space(a, 1, 6));
        main.addView(works());
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        list = Ui.col(a);
        sv.addView(list);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        side = Ui.panel(a);
        cols.addView(side, new LinearLayout.LayoutParams(dp(250), ViewGroup.LayoutParams.WRAP_CONTENT));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Carico la viabilità…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 2 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/traffic", 3 * 60_000, (o, saved) -> {
            setUpdated(o != null ? o.optLong("at", saved) : saved, o != null);
            quakes = o != null ? o.optJSONArray("quakes") : null;
            render(o != null ? o.optJSONArray("items") : null);
        });
    }

    private void render(JSONArray items) {
        list.removeAllViews();
        side.removeAllViews();
        first = null;
        if (items == null || items.length() == 0) { list.addView(empty("Nessuna segnalazione nelle ultime ore 👍")); renderSide(null); return; }
        // in alto solo le cose fresche (ultime 3 ore), prima quelle sul mio tragitto; il resto scende sotto
        long fresh = System.currentTimeMillis() - 3 * 3600_000L;
        list.addView(SportViews.section(a, "⚡ In tempo reale · ultime 3 ore"));
        int nf = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it.optLong("time") < fresh || it.optBoolean("route") != (pass == 0)) continue;
                list.addView(row(it, it.optBoolean("route")));
                nf++;
            }
        if (nf == 0) {
            TextView ok = Ui.bold(a, "✅ Nessun incidente o coda segnalati nelle ultime 3 ore", 13, Ui.GREEN);
            ok.setPadding(dp(10), dp(4), 0, dp(8));
            list.addView(ok);
        }
        list.addView(SportViews.section(a, "📍 Verona e provincia · ultime 48 ore"));
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it.optLong("time") < fresh) list.addView(row(it, false));
        }
        renderSide(items);
    }

    private View row(JSONObject it, boolean mine) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.TOP);
        r.setPadding(dp(10), dp(7), dp(10), dp(7));
        String k = it.optString("kind");
        if (mine) r.setTag("route");
        int bg = mine ? 0xFF3A2A16 : k.equals("incidente") ? 0xFF2E1C1C : Ui.SURFACE;
        Ui.focusable(r, 10, bg);
        if (first == null) first = r;
        r.addView(Ui.text(a, it.optString("icon", "📰"), 18, Ui.TEXT), new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.lines(Ui.bold(a, it.optString("title"), 13, Ui.TEXT), 2));
        t.addView(Ui.oneLine(Ui.text(a, (it.optBoolean("route") ? "🛵 sul tuo tragitto · " : "") + it.optString("source") + " · " + Rss.ago(it.optLong("time")), 10, Ui.MUTED)));
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.setOnClickListener(v -> {
            Rss.Item x = new Rss.Item();
            x.title = it.optString("title"); x.link = it.optString("link"); x.source = it.optString("source");
            x.summary = it.optString("summary"); x.time = it.optLong("time");
            a.open(new ArticleScreen(a, x));
        });
        LinearLayout w = Ui.col(a);
        w.addView(r);
        w.addView(Ui.space(a, 1, 5));
        return w;
    }

    private void renderSide(JSONArray items) {
        // meteo di Verona (CAP 37132) + allerte
        LinearLayout wbox = Ui.col(a);
        side.addView(wbox);
        Net.cached("weather", Weather.url(), null, 10 * 60_000, (body, fresh, saved) -> {
            Weather w = Weather.parse(body);
            if (w == null) return;
            wbox.removeAllViews();
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.addView(Ui.light(a, Weather.icon(w.curCode, w.isDay) + " " + Weather.fmt(w.curTemp) + "°", 24, Ui.TEXT));
            LinearLayout t = Ui.col(a);
            t.setPadding(dp(10), 0, 0, 0);
            t.addView(Ui.oneLine(Ui.bold(a, "Verona · " + Weather.desc(w.curCode), 11, Ui.TEXT)));
            String mm = "";
            if (!w.days.isEmpty()) { Weather.Day d = w.days.size() > 1 ? w.days.get(1) : w.days.get(0); mm = Weather.fmt(d.min) + "° / " + Weather.fmt(d.max) + "° · "; }
            t.addView(Ui.oneLine(Ui.text(a, mm + "vento " + Math.round(w.curWind) + " km/h", 10, Ui.MUTED)));
            r.addView(t, Ui.weightW(1));
            wbox.addView(r);
        });
        Backend.state((o, saved) -> {
            JSONObject al = o != null ? o.optJSONObject("alerts") : null;
            JSONArray list = al != null ? al.optJSONArray("items") : null;
            if (list != null && list.length() > 0) {
                TextView at = Ui.lines(Ui.bold(a, "⚠ " + al.optString("headline"), 10, Ui.ORANGE), 2);
                at.setPadding(0, dp(4), 0, 0);
                wbox.addView(at);
            }
        });
        // terremoti vicino a Verona
        side.addView(SportViews.section(a, "🌍 Terremoti entro 80 km · 3 giorni"));
        if (quakes == null || quakes.length() == 0) side.addView(Ui.bold(a, "✓ Nessuna scossa", 12, Ui.GREEN));
        for (int i = 0; quakes != null && i < Math.min(3, quakes.length()); i++) {
            JSONObject q = quakes.optJSONObject(i);
            double m = q.optDouble("mag");
            TextView t = Ui.oneLine(Ui.bold(a, String.format(java.util.Locale.ITALY, "M %.1f", m) + " · " + q.optInt("km") + " km · " + Rss.ago(q.optLong("time")), 11, m >= 3 ? Ui.RED : m >= 2 ? Ui.ORANGE : Ui.MUTED));
            side.addView(t);
            side.addView(Ui.oneLine(Ui.text(a, q.optString("place"), 9, Ui.FAINT)));
        }
        side.addView(SportViews.section(a, "Ultime 24 ore"));
        String[][] kinds = {{"incidente", "🚨 Incidenti"}, {"chiusura", "🚫 Chiusure"}, {"coda", "🐢 Code"}, {"cantiere", "🚧 Cantieri"}, {"trasporti", "🚌 Bus e treni"}, {"evento", "🎪 Eventi"}};
        long day = System.currentTimeMillis() - 86_400_000L;
        for (String[] k : kinds) {
            int n = 0;
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it.optString("kind").equals(k[0]) && it.optLong("time") >= day) n++;
            }
            LinearLayout r = Ui.row(a);
            r.setPadding(0, dp(3), 0, dp(3));
            r.addView(Ui.text(a, k[1], 13, Ui.TEXT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            r.addView(Ui.bold(a, String.valueOf(n), 14, n == 0 ? Ui.FAINT : k[0].equals("incidente") ? Ui.RED : Ui.ACCENT));
            side.addView(r);
        }
        TextView n = Ui.text(a, "Fonti: giornali locali, ANAS, A4, comunicati di Comune e trasporti. Per il traffico in tempo reale sulla mappa usa l'app Luceverde (ACI · Comune di Verona).", 10, Ui.FAINT);
        n.setPadding(0, dp(10), 0, 0);
        side.addView(n);
    }
}
