package lab.moot.tv;

import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🚗 Viaggi in auto: Toscana e Caorle, tratte, consigli d'orario e traffico delle ultime ore. */
public class TripsScreen extends Screen {
    private LinearLayout cols;
    private View first;
    private long loadedAt;

    public TripsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🚗 Viaggi in auto", "Da Verona · consigli per oggi · traffico dalle notizie delle ultime 30 ore", 0xFF60A5FA));
        cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        cols.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/trips", 10 * 60_000, (o, saved) -> { setUpdated(saved, o != null); if (o != null) render(o.optJSONObject("trips")); });
    }

    private void render(JSONObject trips) {
        cols.removeAllViews();
        if (trips == null) { cols.addView(empty("Percorsi non disponibili")); return; }
        java.util.Iterator<String> it = trips.keys();
        while (it.hasNext()) {
            JSONObject t = trips.optJSONObject(it.next());
            ScrollView sv = new ScrollView(a);
            sv.setFocusable(false);
            LinearLayout p = Ui.panel(a);
            sv.addView(p);
            int min = t.optInt("min");
            p.addView(Ui.bold(a, t.optString("name"), 20, Ui.TEXT));
            p.addView(Ui.text(a, t.optInt("km") + " km · " + (min / 60) + " h " + String.format(java.util.Locale.ITALY, "%02d", min % 60) + " senza traffico", 14, Ui.ACCENT));
            p.addView(Ui.space(a, 1, 8));
            JSONArray legs = t.optJSONArray("legs");
            for (int i = 0; legs != null && i < legs.length(); i++) { JSONArray l = legs.optJSONArray(i); p.addView(Ui.lines(Ui.text(a, "🛣 " + l.optString(0) + " · " + l.optString(1) + " · " + l.optInt(2) + " km", 12, Ui.MUTED), 2)); }
            JSONObject tips = t.optJSONObject("tips");
            for (String k : new String[]{"go", "back"}) {
                p.addView(Ui.space(a, 1, 8));
                p.addView(Ui.bold(a, k.equals("go") ? "Andata" : "Ritorno", 14, Ui.TEXT));
                JSONArray a1 = tips != null ? tips.optJSONArray(k) : null;
                for (int i = 0; a1 != null && i < a1.length(); i++) { JSONArray x = a1.optJSONArray(i); p.addView(Ui.lines(Ui.text(a, x.optString(0) + " " + x.optString(1), 13, Ui.TEXT), 3)); }
            }
            JSONArray news = t.optJSONArray("news");
            p.addView(Ui.space(a, 1, 8));
            p.addView(Ui.bold(a, news != null && news.length() > 0 ? "🔴 Sul percorso adesso" : "🟢 Nessuna notizia di code o incidenti", 14, Ui.TEXT));
            for (int i = 0; news != null && i < news.length(); i++) {
                JSONObject n = news.optJSONObject(i);
                LinearLayout r = Ui.col(a);
                r.setPadding(dp(8), dp(4), dp(8), dp(4));
                Ui.focusable(r, 8, Ui.SURFACE_2);
                if (first == null) first = r;
                r.addView(Ui.lines(Ui.text(a, "⚠️ " + n.optString("title"), 12, Ui.TEXT), 2));
                Rss.Item ri = new Rss.Item();
                ri.title = n.optString("title"); ri.link = n.optString("link"); ri.source = n.optString("source");
                r.setOnClickListener(v -> a.open(new ArticleScreen(a, ri)));
                p.addView(r);
            }
            ImageView qr = new ImageView(a);
            try { qr.setImageBitmap(Ui.qr(t.optString("maps"), dp(120))); } catch (Exception ignored) { }
            qr.setBackgroundColor(0xFFFFFFFF);
            qr.setPadding(dp(5), dp(5), dp(5), dp(5));
            LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(dp(130), dp(130));
            ql.setMargins(0, dp(10), 0, 0);
            p.addView(qr, ql);
            p.addView(Ui.text(a, "📱 Inquadra: Google Maps col traffico in diretta", 11, Ui.FAINT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            lp.setMargins(dp(6), 0, dp(6), 0);
            cols.addView(sv, lp);
        }
        if (first == null && cols.getChildCount() > 0) { first = cols.getChildAt(0); first.setFocusable(true); }
    }
}
