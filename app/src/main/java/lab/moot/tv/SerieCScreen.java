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

import java.util.List;
import java.util.Locale;

/** Serie C: le classifiche dei tre gironi affiancate (in evidenza le squadre veronesi) e le notizie della categoria. */
public class SerieCScreen extends Screen {

    private static final int C = 0xFF0EA5E9;
    private LinearLayout tables, news;
    private View first;
    private long loadedAt;

    public SerieCScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🇮🇹 Serie C", "Classifiche dei tre gironi · in giallo le veronesi · notizie della categoria", C));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        tables = Ui.row(a);
        tables.setGravity(Gravity.TOP);
        ScrollView st = new ScrollView(a);
        st.setVerticalScrollBarEnabled(false);
        st.setFocusable(false);
        st.addView(tables);
        cols.addView(st, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3f));
        cols.addView(Ui.space(a, 12, 1));
        news = Ui.col(a);
        ScrollView sn = new ScrollView(a);
        sn.setVerticalScrollBarEnabled(false);
        sn.setFocusable(false);
        sn.addView(news);
        cols.addView(sn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        main.addView(cols, Ui.weightV(1));
        tables.addView(empty("Carico le classifiche…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/data?name=seriec", 30 * 60_000, (o, saved) -> {
            setUpdated(o != null ? o.optLong("at", saved) : saved, o != null);
            renderTables(o);
        });
        Backend.api("/api/news?topic=" + Net.enc("Serie C"), 15 * 60_000, (o, saved) -> renderNews(NewsScreen.fromJson(o)));
    }

    private static boolean local(String t) {
        String s = t.toLowerCase(Locale.ITALY);
        return s.contains("verona") || s.contains("legnago");
    }

    private void renderTables(JSONObject o) {
        tables.removeAllViews();
        JSONArray gs = o != null ? o.optJSONArray("groups") : null;
        if (gs == null || gs.length() == 0) { tables.addView(empty("Classifiche non ancora arrivate: si aggiornano ogni 3 ore.")); return; }
        for (int g = 0; g < gs.length(); g++) {
            JSONObject gr = gs.optJSONObject(g);
            JSONArray t = gr.optJSONArray("table");
            LinearLayout col = Ui.col(a);
            col.addView(SportViews.section(a, gr.optString("name")));
            LinearLayout head = Ui.row(a);
            head.setPadding(dp(6), 0, dp(6), dp(2));
            head.addView(Ui.text(a, "", 10, Ui.FAINT), Ui.weightW(1));
            for (String h : new String[]{"G", "DR", "Pt"}) head.addView(Ui.bold(a, h, 10, Ui.FAINT), new LinearLayout.LayoutParams(dp(h.equals("Pt") ? 30 : 26), ViewGroup.LayoutParams.WRAP_CONTENT));
            col.addView(head);
            int n = t != null ? t.length() : 0;
            for (int i = 0; i < n; i++) {
                JSONObject r = t.optJSONObject(i);
                String team = r.optString("team");
                int pos = r.optInt("pos");
                // zone: 1ª promossa · 2ª-10ª playoff · 16ª-19ª playout · 20ª retrocessa (indicative)
                int zone = pos == 1 ? Ui.GREEN : pos <= 10 ? C : pos >= n ? Ui.RED : pos >= n - 4 ? Ui.ORANGE : Ui.FAINT;
                LinearLayout row = Ui.row(a);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(6), dp(3), dp(6), dp(3));
                Ui.focusable(row, 6, local(team) ? 0xFF2A2610 : Ui.SURFACE);
                if (first == null) first = row;
                row.addView(Ui.bold(a, String.valueOf(pos), 11, zone), new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT));
                TextView nm = Ui.oneLine(Ui.bold(a, team + (r.optBoolean("pen") ? " *" : ""), 12, local(team) ? Ui.ACCENT : Ui.TEXT));
                row.addView(nm, Ui.weightW(1));
                row.addView(Ui.text(a, String.valueOf(r.optInt("g")), 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
                int gd = r.optInt("gd");
                row.addView(Ui.text(a, (gd > 0 ? "+" : "") + gd, 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
                row.addView(Ui.bold(a, String.valueOf(r.optInt("pts")), 12, Ui.TEXT), new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT));
                LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, dp(2));
                col.addView(row, lp);
            }
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (g > 0) cp.setMargins(dp(10), 0, 0, 0);
            tables.addView(col, cp);
        }
    }

    private void renderNews(List<Rss.Item> items) {
        news.removeAllViews();
        news.addView(SportViews.section(a, "📰 Notizie"));
        news.addView(Ui.text(a, "Numero: 🟢 promossa · 🔵 playoff · 🟠 playout · 🔴 retrocessa · * penalizzazione", 10, Ui.FAINT));
        news.addView(Ui.space(a, 1, 6));
        if (items.isEmpty()) { news.addView(Ui.text(a, "Nessuna notizia al momento.", 11, Ui.FAINT)); return; }
        for (int i = 0; i < Math.min(items.size(), 15); i++) {
            Rss.Item it = items.get(i);
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(8), dp(6), dp(8), dp(6));
            Ui.focusable(c, 8, local(it.title) ? 0xFF2A2610 : Ui.SURFACE);
            c.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 3));
            c.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 10, C)));
            c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(5));
            news.addView(c, lp);
        }
    }
}
