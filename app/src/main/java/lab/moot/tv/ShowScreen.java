package lab.moot.tv;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 📺 Scheda di un programma: di cosa parla, conduttori, edizione, quando inizia e finisce, ultima puntata,
 * dove girano le esterne (se passano da Verona lo scrive), le prossime messe in onda dalla guida e le notizie.
 */
public class ShowScreen extends Screen {

    private final JSONObject s, epg;
    private LinearLayout b;
    private View first;

    public ShowScreen(MainActivity a, JSONObject show, JSONObject epg) { super(a); this.s = show; this.epg = epg; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(s.optString("emoji") + " " + s.optString("title"), s.optString("edition") + " · " + s.optString("channel"), 0xFFFFC233));
        ScrollView sc = new ScrollView(a);
        b = Ui.col(a);
        sc.addView(b);
        main.addView(sc, Ui.weightV(1));

        String st = s.optString("state");
        String when = st.equals("in onda") ? "🟢 In onda" + (s.optString("day").isEmpty() ? "" : " · " + s.optString("day"))
                : st.equals("in arrivo") ? "📅 " + cap(s.optString("countdown")) + " (" + it(s.optString("start")) + ")"
                : st.equals("finita") ? "✅ Stagione finita il " + it(s.optString("end"))
                : "📅 " + Ui.or(s.optString("startNote"), "Data non ancora annunciata");
        block("Quando", when + (s.optString("start").isEmpty() || st.equals("in arrivo") ? "" : "\nIniziata il " + it(s.optString("start")))
                + (s.optString("end").isEmpty() || st.equals("finita") ? "" : "\nFinale il " + it(s.optString("end")))
                + (s.optInt("episodes") > 0 ? "\n" + s.optInt("episodes") + " puntate" : "")
                + (s.optString("last").isEmpty() ? "" : "\nUltima puntata: " + s.optString("last")));
        block("Chi c'è", s.optString("hosts"));
        block("Di cosa parla", s.optString("about"));
        if (!s.optString("outdoor").isEmpty()) block("📍 Esterne e location", s.optString("outdoor"));

        // prossime messe in onda dalla guida
        List<Object[]> next = new ArrayList<>();
        JSONArray ch = epg != null ? epg.optJSONArray("channels") : null;
        long now = System.currentTimeMillis();
        String q = s.optString("q");
        for (int i = 0; ch != null && i < ch.length(); i++) {
            JSONObject c = ch.optJSONObject(i);
            JSONArray p = c.optJSONArray("p");
            for (int k = 0; p != null && k < p.length(); k++) {
                JSONArray x = p.optJSONArray(k);
                if (x.optLong(1) < now || !x.optString(2).toLowerCase(Locale.ITALY).startsWith(q)) continue;
                next.add(new Object[]{x.optLong(0), x.optString(2), c.optInt("n") + " " + c.optString("name")});
            }
        }
        Collections.sort(next, (x, y) -> Long.compare((Long) x[0], (Long) y[0]));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(6, next.size()); i++) sb.append(i > 0 ? "\n" : "").append("• ").append(Espn.when((Long) next.get(i)[0])).append("  ").append(next.get(i)[1]).append("  ·  ").append(next.get(i)[2]);
        block("📺 Prossime messe in onda", sb.length() > 0 ? sb.toString() : "Nessuna nella guida delle prossime ore.");

        final LinearLayout news = Ui.col(a);
        b.addView(news);
        String nq = s.optString("news");
        if (!nq.isEmpty()) Net.POOL.execute(() -> {
            String f = Rss.googleNews(nq + " when:30d");
            List<Rss.Item> it = Rss.parse(Net.sync("news-" + f, f, null, 60 * 60_000), "");
            Net.MAIN.post(() -> {
                news.addView(SportViews.section(a, "📰 Notizie"));
                for (int i = 0; i < Math.min(8, it.size()); i++) {
                    Rss.Item x = it.get(i);
                    TextView t = Ui.lines(Ui.text(a, "• " + x.title + (x.source.isEmpty() ? "" : "  · " + x.source), 17, Ui.TEXT), 2);
                    t.setPadding(dp(10), dp(6), dp(10), dp(6));
                    Ui.focusable(t, 8, Ui.BG);
                    t.setOnClickListener(v -> a.open(new ArticleScreen(a, x)));
                    news.addView(t);
                }
                if (it.isEmpty()) news.addView(Ui.text(a, "Nessuna notizia recente.", 15, Ui.FAINT));
            });
        });
        return root;
    }

    private void block(String title, String text) {
        if (text == null || text.trim().isEmpty()) return;
        LinearLayout p = Ui.panel(a);
        Ui.focusable(p, 14, Ui.SURFACE);
        p.addView(Ui.bold(a, title, 20, 0xFFFFC233));
        p.addView(Ui.text(a, text, 19, Ui.TEXT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(8));
        b.addView(p, lp);
        if (first == null) first = p;
    }

    private static String cap(String x) { return x.isEmpty() ? x : x.substring(0, 1).toUpperCase(Locale.ITALY) + x.substring(1); }
    private static String it(String d) { return d != null && d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : ""; }

    @Override public View firstFocus() { return first; }
}
