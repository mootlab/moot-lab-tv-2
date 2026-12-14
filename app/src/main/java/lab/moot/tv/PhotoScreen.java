package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Fotografia: corpi macchina, obiettivi, rumors, news ed eventi, tutto in italiano (le notizie straniere le traduce
 * il backend). In evidenza Sony Alpha e attacco E, per la A7 IV.
 */
public class PhotoScreen extends Screen {

    private static final int SKY = 0xFF38BDF8;
    private static final String[][] SECTIONS = {
            {"Foto: corpi macchina", "📷 Corpi macchina"}, {"Foto: obiettivi", "🔭 Obiettivi"},
            {"Foto: rumors", "🔮 Rumors · cosa sta per uscire"}, {"Foto: news", "📰 News, firmware e prove"},
            {"Foto: eventi", "📅 Mostre, festival e concorsi"}, {"Foto: droni e FPV", "🚁 Droni e FPV (DJI e altri) · anche rumors"},
            {"Foto: action cam", "🎥 Action cam (GoPro, Insta360, DJI Osmo) · anche rumors"},
    };
    private final LinearLayout[] boxes = new LinearLayout[SECTIONS.length];
    private View first;
    private long loadedAt;

    public PhotoScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📸 Fotografia", "Corpi macchina · obiettivi · rumors · news · droni e action cam · eventi — tutto in italiano, Sony Alpha in evidenza", SKY));
        LinearLayout pbar = Ui.row(a);
        pbar.addView(Ui.chip(a, "📦 La mia attrezzatura e firmware", v -> a.open(new GearScreen(a))));
        pbar.addView(Ui.space(a, 8, 1));
        pbar.addView(Ui.chip(a, "🚁 Droni e action cam a tutto schermo", v -> a.open(new TopicTabsScreen(a, "🚁 Droni e action cam", "Novità, prove e rumors tradotti in italiano", SKY,
                new String[][]{{"🚁 Droni e FPV", "Foto: droni e FPV", "DJI (Mini, Air, Mavic, Avata, Neo, Flip), FPV e gli altri marchi: novità, aggiornamenti e rumors su cosa sta per uscire."},
                        {"🎥 Action cam", "Foto: action cam", "GoPro, Insta360, DJI Osmo Action e Osmo 360: novità, prove e rumors."}}))));
        main.addView(pbar);
        main.addView(Ui.space(a, 1, 6));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        int[][] layout = {{0, 1}, {2, 3}, {5, 6, 4}};
        for (int c = 0; c < layout.length; c++) {
            LinearLayout col = Ui.col(a);
            for (int idx : layout[c]) {
                boxes[idx] = Ui.col(a);
                col.addView(SportViews.section(a, SECTIONS[idx][1]));
                col.addView(boxes[idx]);
                boxes[idx].addView(Ui.text(a, "Carico…", 11, Ui.FAINT));
                col.addView(Ui.space(a, 1, 8));
            }
            ScrollView sv = new ScrollView(a);
            sv.setVerticalScrollBarEnabled(false);
            sv.setFocusable(false);
            sv.addView(col);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            if (c > 0) lp.setMargins(dp(10), 0, 0, 0);
            cols.addView(sv, lp);
        }
        main.addView(cols, Ui.weightV(1));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 15 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        for (int i = 0; i < SECTIONS.length; i++) {
            final int k = i;
            Backend.api("/api/news?topic=" + Net.enc(SECTIONS[i][0]), 15 * 60_000, (o, saved) -> {
                List<Rss.Item> items = NewsScreen.fromJson(o);
                boxes[k].removeAllViews();
                if (items.isEmpty()) { boxes[k].addView(Ui.text(a, "Niente di nuovo in questi giorni", 11, Ui.FAINT)); return; }
                for (int n = 0; n < Math.min(k == 4 ? 8 : k >= 5 ? 7 : 6, items.size()); n++) boxes[k].addView(row(items.get(n)));
                setUpdated(o.optLong("at", saved), true);
            });
        }
    }

    private View row(Rss.Item it) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(8), dp(5), dp(8), dp(5));
        boolean sony = (it.title + " " + it.summary).toLowerCase().matches(".*(sony|alpha|a7|fe \\d|e-mount|attacco e).*");
        Ui.focusable(r, 8, sony ? 0xFF132433 : Ui.SURFACE);
        if (first == null) first = r;
        if (!it.image.isEmpty()) {
            ImageView th = Ui.image(a, 64, 48);
            th.setBackground(Ui.round(Ui.SURFACE_2, dp(5)));
            th.setClipToOutline(true);
            r.addView(th);
            Img.load(th, it.image, 160);
            r.addView(Ui.space(a, 8, 1));
        }
        LinearLayout t = Ui.col(a);
        t.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
        if (!it.summary.isEmpty() && !it.summary.startsWith(it.title)) t.addView(Ui.lines(Ui.text(a, it.summary, 10, Ui.MUTED), 2));
        TextView src = Ui.oneLine(Ui.text(a, (sony ? "Sony · " : "") + Ui.or(it.source, "") + " · " + Rss.ago(it.time), 9, SKY));
        t.addView(src);
        r.addView(t, Ui.weightW(1));
        r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(5));
        r.setLayoutParams(lp);
        return r;
    }
}
