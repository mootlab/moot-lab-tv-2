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
import java.util.Date;
import java.util.Locale;

/** WordPress di thesingletracks.com (dati riservati, letti da GitHub ogni ora): programmati, bozze, in revisione, commenti. */
public class WpScreen extends Screen {

    private LinearLayout top, left, right;
    private View first;
    private long loadedAt;

    public WpScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📝 WordPress · thesingletracks.com", "Articoli programmati, bozze, in revisione e commenti da approvare · aggiornato ogni ora", Ui.GREEN));
        top = Ui.row(a);
        main.addView(top);
        main.addView(Ui.space(a, 1, 10));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.col(a);
        right = Ui.col(a);
        cols.addView(scroll(left), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(right), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico…"));
        return root;
    }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.addView(l);
        return s;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/data?name=wp", 10 * 60_000, (o, saved) -> {
            setUpdated(o != null ? o.optLong("at", saved) : saved, o != null);
            render(o);
        });
    }

    private void render(JSONObject o) {
        top.removeAllViews();
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        if (o == null || !o.has("counts")) {
            left.addView(empty("Dati non ancora arrivati: GitHub li legge da WordPress ogni ora."));
            return;
        }
        if (!o.optBoolean("auth")) {
            left.addView(empty(o.optInt("code") == 0 ? "Il sito non ha risposto all'ultimo controllo: riprovo da solo tra poco."
                    : "WordPress ha rifiutato l'accesso (errore " + o.optInt("code") + "): controlla il nome utente e la password applicativa nei secret di GitHub."));
            return;
        }
        JSONObject c = o.optJSONObject("counts");
        top.addView(kpi("Pubblicati", c.optInt("publish"), Ui.GREEN));
        top.addView(kpi("Programmati", c.optInt("future"), Ui.ACCENT));
        top.addView(kpi("Bozze", c.optInt("draft"), Ui.TEXT));
        top.addView(kpi("In revisione", c.optInt("pending"), Ui.ORANGE));
        if (c.has("comments_hold")) top.addView(kpi("Commenti da approvare", c.optInt("comments_hold"), c.optInt("comments_hold") > 0 ? Ui.RED : Ui.MUTED));
        if (c.has("pages")) top.addView(kpi("Pagine", c.optInt("pages"), Ui.MUTED));
        if (c.has("media")) top.addView(kpi("Media", c.optInt("media"), Ui.MUTED));

        left.addView(SportViews.section(a, "🗓 In uscita (programmati)"));
        list(left, o.optJSONArray("scheduled"), true, "Nessun articolo programmato.");
        left.addView(SportViews.section(a, "⏳ In revisione"));
        list(left, o.optJSONArray("pending"), false, "Niente in revisione.");
        right.addView(SportViews.section(a, "✏️ Bozze (ultime modificate)"));
        list(right, o.optJSONArray("drafts"), false, "Nessuna bozza.");
        right.addView(SportViews.section(a, "✅ Ultimi pubblicati"));
        list(right, o.optJSONArray("recent"), false, "—");
    }

    private void list(LinearLayout into, JSONArray arr, boolean future, String none) {
        if (arr == null || arr.length() == 0) { into.addView(Ui.text(a, none, 12, Ui.MUTED)); into.addView(Ui.space(a, 1, 8)); return; }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject p = arr.optJSONObject(i);
            String date = future || p.optString("modified").isEmpty() ? p.optString("date") : p.optString("modified");
            long t = parse(date);
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(10), dp(7), dp(10), dp(7));
            Ui.focusable(r, 10, Ui.SURFACE);
            r.addView(Ui.lines(Ui.bold(a, p.optString("title"), 13, Ui.TEXT), 2));
            String when = t > 0 ? new SimpleDateFormat("EEE d MMM · HH:mm", Locale.ITALY).format(new Date(t)) : "";
            if (future && t > 0) {
                long h = (t - System.currentTimeMillis()) / 3_600_000L;
                when += h < 24 ? " · tra " + Math.max(0, h) + " ore" : " · tra " + (h / 24) + " giorni";
            } else if (!future && t > 0) when = (p.optString("link").isEmpty() ? "modificata " : "") + when;
            r.addView(Ui.text(a, when, 11, future ? Ui.ACCENT : Ui.MUTED));
            final String link = p.optString("link");
            if (!link.isEmpty()) r.setOnClickListener(v -> {
                Rss.Item it = new Rss.Item();
                it.title = p.optString("title"); it.link = link; it.source = "The Singletracks";
                a.open(new ArticleScreen(a, it));
            });
            if (first == null) first = r;
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(5));
            into.addView(r, lp);
        }
        into.addView(Ui.space(a, 1, 8));
    }

    private static long parse(String s) {
        try { return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ITALY).parse(s).getTime(); } catch (Exception e) { return 0; }
    }

    private View kpi(String label, int n, int color) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(14), dp(8), dp(14), dp(8));
        Ui.focusable(c, 12, Ui.SURFACE);
        c.addView(Ui.bold(a, String.valueOf(n), 24, color));
        c.addView(Ui.text(a, label, 11, Ui.MUTED));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(0, 0, dp(8), 0);
        c.setLayoutParams(lp);
        if (first == null) first = c;
        return c;
    }
}
