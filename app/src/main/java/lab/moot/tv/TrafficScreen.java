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
    private long loadedAt;
    private View first;

    public TrafficScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Verona Live", "Incidenti · code · strade chiuse · cantieri · autobus — ultime 48 ore, aggiornato ogni 4 minuti", Ui.RED));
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
            render(o != null ? o.optJSONArray("items") : null);
        });
    }

    private void render(JSONArray items) {
        list.removeAllViews();
        side.removeAllViews();
        first = null;
        if (items == null || items.length() == 0) { list.addView(empty("Nessuna segnalazione nelle ultime ore 👍")); renderSide(null); return; }
        int route = 0;
        for (int i = 0; i < items.length(); i++) if (items.optJSONObject(i).optBoolean("route")) route++;
        if (route > 0) {
            list.addView(SportViews.section(a, "🛵 Sul tuo tragitto (casa → Borgo Trento)"));
            for (int i = 0; i < items.length(); i++) if (items.optJSONObject(i).optBoolean("route")) list.addView(row(items.optJSONObject(i), true));
            list.addView(SportViews.section(a, "📍 Verona e provincia"));
        }
        for (int i = 0; i < items.length(); i++) if (!items.optJSONObject(i).optBoolean("route")) list.addView(row(items.optJSONObject(i), false));
        renderSide(items);
    }

    private View row(JSONObject it, boolean mine) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.TOP);
        r.setPadding(dp(10), dp(7), dp(10), dp(7));
        String k = it.optString("kind");
        int bg = mine ? 0xFF3A2A16 : k.equals("incidente") ? 0xFF2E1C1C : Ui.SURFACE;
        Ui.focusable(r, 10, bg);
        if (first == null) first = r;
        r.addView(Ui.text(a, it.optString("icon", "📰"), 18, Ui.TEXT), new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.lines(Ui.bold(a, it.optString("title"), 13, Ui.TEXT), 2));
        t.addView(Ui.oneLine(Ui.text(a, it.optString("source") + " · " + Rss.ago(it.optLong("time")), 10, Ui.MUTED)));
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
