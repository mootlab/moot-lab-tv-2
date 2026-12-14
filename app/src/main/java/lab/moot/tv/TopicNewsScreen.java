package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.List;

/** Notizie di un solo argomento, a griglia con anteprima (es. L'Arena e VeronaSera). */
public class TopicNewsScreen extends Screen {
    private final String topic, title;
    private LinearLayout grid;
    private View first;
    private long loadedAt;

    public TopicNewsScreen(MainActivity a, String topic, String title) { super(a); this.topic = topic; this.title = title; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(title, "Le più recenti per prime · OK per leggere", Ui.ACCENT));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        grid = Ui.col(a);
        sv.addView(grid);
        main.addView(sv, Ui.weightV(1));
        grid.addView(empty("Carico le notizie…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 8 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/news?topic=" + Net.enc(topic), 8 * 60_000, (o, saved) -> { setUpdated(saved, o != null); render(NewsScreen.fromJson(o)); });
    }

    private void render(List<Rss.Item> its) {
        grid.removeAllViews();
        first = null;
        if (its == null || its.isEmpty()) { grid.addView(empty("Nessuna notizia ora")); return; }
        LinearLayout row = null;
        for (int i = 0; i < Math.min(24, its.size()); i++) {
            if (i % 3 == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); grid.addView(row); grid.addView(Ui.space(a, 1, 10)); }
            Rss.Item it = its.get(i);
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(8), dp(8), dp(8), dp(8));
            Ui.focusable(c, 12, Ui.SURFACE);
            if (first == null) first = c;
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.SURFACE_2);
            if (it.image != null && !it.image.isEmpty()) Img.load(iv, it.image, dp(300));
            else if (!it.link.contains("news.google.")) Og.image(it.link, u -> { if (u != null) { it.image = u; Img.load(iv, u, dp(300)); } });
            c.addView(iv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(130)));
            c.addView(Ui.space(a, 1, 6));
            c.addView(Ui.lines(Ui.bold(a, it.title, 13, Ui.TEXT), 3));
            c.addView(Ui.oneLine(Ui.text(a, it.source + (it.time > 0 ? " · " + Rss.ago(it.time) : ""), 10, Ui.MUTED)));
            c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(5), 0, dp(5), 0);
            row.addView(c, lp);
        }
    }
}
