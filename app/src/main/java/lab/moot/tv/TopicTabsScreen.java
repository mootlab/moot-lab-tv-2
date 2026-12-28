package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Pagina di notizie a schede, scritte grandi come Verona Live. Ogni scheda è un argomento del server (già in italiano o
 * tradotto). A destra un riquadro di informazioni fisse per la scheda scelta.
 */
public class TopicTabsScreen extends Screen {

    private final String title, subtitle;
    private final int color;
    private final String[][] tabs;   // {etichetta, argomento del server, testo del riquadro a destra (o "")}
    private final TextView[] chips;
    private final List<List<Rss.Item>> data = new ArrayList<>();
    private LinearLayout list, side;
    private int cur;

    public TopicTabsScreen(MainActivity a, String title, String subtitle, int color, String[][] tabs) {
        super(a);
        this.title = title; this.subtitle = subtitle; this.color = color; this.tabs = tabs;
        chips = new TextView[tabs.length];
    }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(title, subtitle, color));
        LinearLayout bar = Ui.row(a);
        for (int i = 0; i < tabs.length; i++) {
            final int k = i;
            chips[i] = Ui.chip(a, tabs[i][0], v -> { cur = k; render(); });
            chips[i].setTextSize(15);
            bar.addView(chips[i]);
            bar.addView(Ui.space(a, 8, 1));
            data.add(null);
        }
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFocusable(false);
        hs.addView(bar);
        main.addView(hs);
        main.addView(Ui.space(a, 1, 10));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        list = Ui.col(a);
        side = Ui.col(a);
        cols.addView(scroll(list), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2.2f));
        cols.addView(Ui.space(a, 14, 1));
        cols.addView(scroll(side), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        load();
        render();
        return root;
    }

    private boolean live;
    private long loadedAt;
    /** Pagina in tempo reale: ricarica ogni 2 minuti e mostra 3 righe di testo. */
    public TopicTabsScreen live() { live = true; return this; }

    private void load() {
        loadedAt = System.currentTimeMillis();
        for (int i = 0; i < tabs.length; i++) {
            final int k = i;
            Backend.api("/api/news?topic=" + Net.enc(tabs[i][1]), live ? 60_000 : 30 * 60_000, (o, saved) -> {
                List<Rss.Item> old = data.get(k), now = NewsScreen.fromJson(o);
                boolean same = old != null && now != null && old.size() == now.size() && (now.isEmpty() || now.get(0).title.equals(old.get(0).title));
                if (live && o == null && old != null) return;
                data.set(k, now);
                if (k == cur) {
                    setUpdated(saved, o != null);
                    if (same) return;
                    int f = -1;
                    for (int c = 0; c < list.getChildCount(); c++) if (list.getChildAt(c).hasFocus()) f = c;
                    render();
                    if (f >= 0 && list.getChildCount() > 0) list.getChildAt(Math.min(f, list.getChildCount() - 1)).requestFocus();
                }
            });
        }
    }

    @Override public void tick() { super.tick(); if (live && System.currentTimeMillis() - loadedAt > 2 * 60_000) load(); }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.addView(l);
        return s;
    }

    @Override public View firstFocus() { return chips[cur]; }

    private void render() {
        for (int i = 0; i < chips.length; i++) chips[i].setTextColor(i == cur ? color : Ui.TEXT);
        list.removeAllViews();
        List<Rss.Item> items = data.get(cur);
        if (items == null) list.addView(empty("Carico le notizie…"));
        else if (items.isEmpty()) list.addView(empty("Nessuna notizia recente."));
        else for (int i = 0; i < Math.min(items.size(), live ? 45 : 25); i++) list.addView(row(items.get(i)));
        side.removeAllViews();
        if (tabs[cur].length > 2 && !tabs[cur][2].isEmpty()) {
            LinearLayout p = Ui.panel(a);
            p.addView(Ui.bold(a, tabs[cur][0], 18, color));
            p.addView(Ui.space(a, 1, 8));
            p.addView(Ui.text(a, tabs[cur][2], 15, Ui.TEXT));
            Ui.focusable(p, 14, Ui.SURFACE);
            side.addView(p);
        }
    }

    private View row(Rss.Item it) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.TOP);
        r.setPadding(dp(14), dp(11), dp(14), dp(11));
        Ui.focusable(r, 14, Ui.SURFACE);
        View bar = new View(a);
        bar.setBackgroundColor(color);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(5), ViewGroup.LayoutParams.MATCH_PARENT);
        bp.setMargins(0, 0, dp(12), 0);
        r.addView(bar, bp);
        LinearLayout t = Ui.col(a);
        t.addView(Ui.lines(Ui.bold(a, it.title, 17, Ui.TEXT), 3));
        if (!it.summary.isEmpty()) {
            TextView s = Ui.lines(Ui.text(a, it.summary, live ? 15 : 14, live ? 0xFFC8D6F3 : Ui.MUTED), live ? 3 : 2);
            s.setPadding(0, dp(4), 0, 0);
            t.addView(s);
        }
        TextView src = Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 12, color));
        src.setPadding(0, dp(5), 0, 0);
        t.addView(src);
        r.addView(t, Ui.weightW(1));
        if (it.image != null && it.image.startsWith("http")) {
            android.widget.ImageView iv = new android.widget.ImageView(a);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(Ui.round(Ui.SURFACE_2, dp(8)));
            iv.setClipToOutline(true);
            Img.load(iv, it.image, 360);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(150), dp(92));
            ip.setMargins(dp(12), 0, 0, 0);
            r.addView(iv, ip);
        }
        r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        r.setLayoutParams(lp);
        return r;
    }
}
