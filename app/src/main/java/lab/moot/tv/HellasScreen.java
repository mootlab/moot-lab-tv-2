package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Pagina Hellas Verona, tutto in una schermata:
 * classifica completa | situazione + prossime partite (con dove vederle) + ultimi risultati | notizie.
 */
public class HellasScreen extends Screen {

    private LinearLayout tableCol, midCol, newsCol;
    private long loadedAt, newsAt;
    private View first;

    public HellasScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Hellas Verona", "Classifica, calendario, dove vederla e notizie", Ui.ACCENT));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        tableCol = Ui.panel(a);
        cols.addView(tableCol, new LinearLayout.LayoutParams(dp(290), ViewGroup.LayoutParams.MATCH_PARENT));
        cols.addView(Ui.space(a, 12, 1));
        midCol = Ui.col(a);
        cols.addView(midCol, Ui.weight(1));
        cols.addView(Ui.space(a, 12, 1));
        newsCol = Ui.panel(a);
        cols.addView(newsCol, Ui.weight(1));
        main.addView(cols, Ui.weightV(1));
        tableCol.addView(empty("Carico la classifica…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        HellasData.Data c = HellasData.cached();
        if (c != null && loadedAt == 0) render(c);
        boolean live = c != null && c.live != null;
        if (System.currentTimeMillis() - loadedAt > (live ? 30_000 : 5 * 60_000)) {
            loadedAt = System.currentTimeMillis();
            HellasData.load(d -> { if (d != null) { render(d); setUpdated(d.at, true); } else setUpdated(0, false); });
        }
        if (System.currentTimeMillis() - newsAt > 5 * 60_000) { newsAt = System.currentTimeMillis(); loadNews(); }
    }

    @Override public void tick() { super.tick(); refresh(); }

    private void render(HellasData.Data d) {
        String id = d.me != null ? d.me.teamId : "";
        // ---- classifica
        tableCol.removeAllViews();
        tableCol.addView(SportViews.section(a, (d.liveTable ? "🔴 Classifica in diretta · " : "Classifica ") + d.league.name));
        tableCol.addView(SportViews.table(a, d.table, id, 20, 16));

        // ---- colonna centrale
        midCol.removeAllViews();
        LinearLayout card = Ui.panel(a);
        LinearLayout top = Ui.row(a);
        ImageView crest = Ui.image(a, 52, 52);
        crest.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (d.me != null) Img.load(crest, d.me.logo, 160);
        top.addView(crest);
        top.addView(Ui.space(a, 12, 1));
        LinearLayout t = Ui.col(a);
        if (d.me != null) {
            LinearLayout l1 = Ui.row(a);
            l1.addView(Ui.bold(a, d.me.rank + "°", 34, Ui.ACCENT));
            l1.addView(Ui.space(a, 10, 1));
            LinearLayout l1b = Ui.col(a);
            l1b.addView(Ui.bold(a, d.me.points + " punti · " + d.league.name, 15, Ui.TEXT));
            l1b.addView(Ui.text(a, d.me.played + " giocate · " + d.me.won + "V " + d.me.drawn + "N " + d.me.lost + "P · DR " + (d.me.gd > 0 ? "+" : "") + d.me.gd, 12, Ui.MUTED));
            l1.addView(l1b);
            t.addView(l1);
        }
        // forma ultime 5
        LinearLayout form = Ui.row(a);
        form.setPadding(0, dp(6), 0, 0);
        for (int i = d.last.size() - 1; i >= 0; i--) {
            String o = HellasData.outcome(d.last.get(i), id);
            int col = o.equals("V") ? Ui.GREEN : o.equals("P") ? Ui.YELLOW : o.equals("S") ? Ui.RED : Ui.FAINT;
            TextView b = Ui.badge(a, o, col, 0xFF000000);
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(4), 0);
            form.addView(b, p);
        }
        if (form.getChildCount() > 0) { form.addView(Ui.text(a, "  ultime partite", 11, Ui.FAINT)); t.addView(form); }
        top.addView(t, Ui.weightW(1));
        card.addView(top);
        TextView more = Ui.text(a, "OK per stadio, abbonati, scudetto e curiosità ›", 10, Ui.FAINT);
        more.setPadding(0, dp(6), 0, 0);
        card.addView(more);
        Ui.focusable(card, 14, Ui.SURFACE);
        card.setOnClickListener(v -> a.open(new HellasClubScreen(a)));
        midCol.addView(card);
        midCol.addView(Ui.space(a, 1, 10));

        // partita in corso
        if (d.live != null) {
            midCol.addView(SportViews.section(a, "In diretta"));
            midCol.addView(SportViews.matchRow(a, d.live, id));
        }

        midCol.addView(SportViews.section(a, "Prossime partite"));
        first = null;
        int n = 0, limit = d.live != null ? 1 : 2;
        for (Espn.Match m : d.next) {
            if (m == d.live) continue;
            if (n++ >= limit) break;
            View v = nextCard(m, id, d.league);
            midCol.addView(v);
            midCol.addView(Ui.space(a, 1, 6));
            if (first == null) first = v;
        }
        if (n == 0) midCol.addView(empty("Calendario non ancora disponibile"));

        midCol.addView(SportViews.section(a, "Ultimi risultati"));
        for (int i = 0; i < Math.min(5, d.last.size()); i++) {
            midCol.addView(SportViews.matchRow(a, d.last.get(i), id));
            midCol.addView(Ui.space(a, 1, 4));
        }
    }

    private View nextCard(Espn.Match m, String id, Espn.League l) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(8), dp(10), dp(8));
        Ui.focusable(c, 12, Ui.SURFACE);
        LinearLayout r = Ui.row(a);
        ImageView h = Ui.image(a, 24, 24); h.setScaleType(ImageView.ScaleType.FIT_CENTER); Img.load(h, m.home.logo, 72);
        ImageView w = Ui.image(a, 24, 24); w.setScaleType(ImageView.ScaleType.FIT_CENTER); Img.load(w, m.away.logo, 72);
        r.addView(h);
        r.addView(Ui.space(a, 8, 1));
        TextView names = Ui.oneLine(Ui.bold(a, m.home.shortName + "  –  " + m.away.shortName, 15, Ui.TEXT));
        r.addView(names, Ui.weightW(1));
        r.addView(w);
        c.addView(r);
        TextView when = Ui.oneLine(Ui.bold(a, Espn.when(m.time) + (m.venue.isEmpty() ? "" : "  ·  " + m.venue), 12, Espn.isToday(m.time) ? Ui.GREEN : Ui.ACCENT));
        when.setPadding(0, dp(5), 0, dp(2));
        c.addView(when);
        String tv = Espn.whereToWatch(l.code);
        boolean home = id.equals(m.home.id);
        if (!tv.isEmpty()) c.addView(Ui.oneLine(Ui.text(a, (home ? "🏟  Bentegodi   ·   " : "✈  Trasferta   ·   ") + "📺 " + tv, 11, home ? Ui.ACCENT : Ui.MUTED)));
        c.setOnClickListener(v -> a.open(new MatchScreen(a, m)));
        return c;
    }

    private void loadNews() {
        NewsScreen.Topic tp = NewsScreen.byName("Hellas");
        Net.POOL.execute(() -> {
            List<List<Rss.Item>> lists = new ArrayList<>();
            for (String f : tp.feeds) lists.add(Rss.parse(Net.sync("news-" + f, f, null, 5 * 60_000), f.contains("hellaslive") ? "HellasLive" : ""));
            List<Rss.Item> items = Rss.merge(lists, 6);
            Net.MAIN.post(() -> renderNews(items));
        });
    }

    private void renderNews(List<Rss.Item> items) {
        newsCol.removeAllViews();
        newsCol.addView(SportViews.section(a, "Notizie Hellas"));
        if (items.isEmpty()) { newsCol.addView(empty("Nessuna notizia recente")); return; }
        for (Rss.Item it : items) {
            LinearLayout row = Ui.col(a);
            row.setPadding(dp(8), dp(5), dp(8), dp(5));
            Ui.focusable(row, 8, Ui.SURFACE);
            row.addView(Ui.oneLine(Ui.bold(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 10, Ui.ACCENT)));
            boolean hasSum = it.summary.length() > 30;
            TextView t = Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), hasSum ? 2 : 3);
            t.setPadding(0, dp(2), 0, 0);
            row.addView(t);
            if (hasSum) {
                String sum = it.summary.replaceAll("L'articolo .* proviene da .*$", "").trim();
                TextView su = Ui.lines(Ui.text(a, sum, 11, Ui.MUTED), 2);
                su.setPadding(0, dp(2), 0, 0);
                row.addView(su);
            }
            row.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            newsCol.addView(row, Ui.weightV(1));
        }
    }
}
