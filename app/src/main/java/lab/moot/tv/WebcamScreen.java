package lab.moot.tv;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;

/** Griglia 5×4 di webcam che si aggiornano da sole ogni 2 minuti; OK = schermo intero. */
public class WebcamScreen extends Screen {

    private final ImageView[] imgs = new ImageView[Cams.ALL.length];
    private final TextView[] ages = new TextView[Cams.ALL.length];
    private long loadedAt;
    private View first;

    public WebcamScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Webcam", "Verona · Caorle · montagna · Garda · nel mondo — anteprime aggiornate ogni 2 minuti · OK per ingrandire", 0xFF22D3EE));
        LinearLayout grid = Ui.col(a);
        int cols = 5;
        LinearLayout row = null;
        for (int i = 0; i < Cams.ALL.length; i++) {
            if (i % cols == 0) {
                row = Ui.row(a);
                grid.addView(row, Ui.weightV(1));
                if (i > 0) ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(8);
            }
            View tile = tile(i);
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.setMargins(i % cols == 0 ? 0 : dp(4), 0, i % cols == cols - 1 ? 0 : dp(4), 0);
            row.addView(tile, p);
            if (first == null) first = tile;
        }
        // completa l'ultima riga
        while (row != null && row.getChildCount() < cols) row.addView(new View(a), Ui.weight(1));
        main.addView(grid, Ui.weightV(1));
        return root;
    }

    private View tile(int i) {
        Cams.Cam c = Cams.ALL[i];
        FrameLayout f = new FrameLayout(a);
        Ui.focusable(f, 10, Ui.SURFACE);
        f.setClipToOutline(true);
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout label = Ui.col(a);
        label.setPadding(dp(8), dp(14), dp(8), dp(6));
        label.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xE6000000, 0x00000000}));
        label.addView(Ui.oneLine(Ui.bold(a, c.name, 12, Ui.TEXT)));
        TextView age = Ui.oneLine(Ui.text(a, c.area, 10, Ui.MUTED));
        label.addView(age);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        f.addView(label, lp);
        if (c.type == Cams.SKYLINE) {
            TextView live = Ui.badge(a, "LIVE", Ui.RED, 0xFFFFFFFF);
            FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bl.gravity = Gravity.TOP | Gravity.END;
            bl.setMargins(0, dp(6), dp(6), 0);
            f.addView(live, bl);
        }
        imgs[i] = iv;
        ages[i] = age;
        f.setOnClickListener(v -> a.open(new CamViewer(a, i)));
        return f;
    }

    @Override public View firstFocus() { return first; }

    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 2 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        for (int i = 0; i < Cams.ALL.length; i++) {
            final int k = i;
            Cams.Cam c = Cams.ALL[i];
            Cams.imageUrl(c, url -> {
                if (url == null) { ages[k].setText(c.area + " · non disponibile"); return; }
                Img.fresh(url, 480, (b, lm) -> {
                    if (b != null) imgs[k].setImageBitmap(b);
                    ages[k].setText(c.area + age(lm));
                    ages[k].setTextColor(lm > 0 && System.currentTimeMillis() - lm > 3 * 3600_000L ? Ui.ORANGE : Ui.MUTED);
                });
            });
        }
        setUpdated(loadedAt, true);
    }

    static String age(long lm) {
        if (lm <= 0) {
            Calendar n = Calendar.getInstance();
            return String.format(Locale.ROOT, " · agg. %02d:%02d", n.get(Calendar.HOUR_OF_DAY), n.get(Calendar.MINUTE));
        }
        long min = (System.currentTimeMillis() - lm) / 60000;
        if (min > 48 * 60) return " · foto vecchia (" + (min / 1440) + " gg)";
        if (min > 180) return " · foto di " + (min / 60) + " h fa";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(lm);
        return String.format(Locale.ROOT, " · %02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    /** Webcam a schermo intero: ← → per cambiare, OK sulle Skyline apre il video ufficiale. */
    static class CamViewer extends Screen {
        private int idx;
        private ImageView iv;
        private TextView title, info;
        private long loadedAt;

        CamViewer(MainActivity a, int idx) { super(a); this.idx = idx; }

        @Override
        protected View build() {
            FrameLayout f = new FrameLayout(a);
            f.setBackgroundColor(0xFF000000);
            iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setFocusable(true);
            iv.setOnKeyListener((v, code, ev) -> {
                if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { idx = (idx + 1) % Cams.ALL.length; loadedAt = 0; refresh(); return true; }
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) { idx = (idx - 1 + Cams.ALL.length) % Cams.ALL.length; loadedAt = 0; refresh(); return true; }
                if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) {
                    Cams.Cam c = Cams.ALL[idx];
                    if (c.type == Cams.SKYLINE) a.open(new WebScreen(a, c.name, c.url));
                    return true;
                }
                return false;
            });
            f.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout bar = Ui.col(a);
            bar.setPadding(dp(Ui.SAFE_H), dp(30), dp(Ui.SAFE_H), dp(Ui.SAFE_V));
            bar.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xCC000000, 0x00000000}));
            title = Ui.bold(a, "", 22, Ui.TEXT);
            info = Ui.text(a, "", 12, Ui.MUTED);
            bar.addView(title);
            bar.addView(info);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.BOTTOM;
            f.addView(bar, lp);
            return f;
        }

        @Override public View firstFocus() { return iv; }
        @Override public void tick() { super.tick(); refresh(); }

        @Override
        public void refresh() {
            if (System.currentTimeMillis() - loadedAt < 60_000) return;
            loadedAt = System.currentTimeMillis();
            Cams.Cam c = Cams.ALL[idx];
            final int my = idx;
            title.setText(c.name + "  ·  " + c.area);
            info.setText("Carico…");
            Cams.imageUrl(c, url -> {
                if (url == null) { info.setText("Immagine non disponibile"); return; }
                Img.fresh(url, 1920, (b, lm) -> {
                    if (my != idx) return;
                    if (b != null) iv.setImageBitmap(b);
                    String hint = c.type == Cams.SKYLINE ? "   ·   OK = video in diretta" : "";
                    info.setText("Fonte: " + c.credit + age(lm) + "   ·   ← → altre webcam" + hint);
                });
            });
        }
    }
}
