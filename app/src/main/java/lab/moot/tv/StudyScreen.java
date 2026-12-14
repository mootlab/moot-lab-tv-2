package lab.moot.tv;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 📚 Studio di Edo: una scheda grande alla volta (bandiere, capitali, pianeti, lettere, numeri, tabelline, regioni). */
public class StudyScreen extends Screen {
    private static final String[][] TABS = {{"bandiere", "🏳️ Bandiere"}, {"mondo", "🗺 Capitali"}, {"pianeti", "🪐 Pianeti"}, {"lettere", "🔤 Lettere"}, {"numeri", "🔢 Numeri"}, {"tabelline", "✖️ Tabelline"}, {"regioni", "🇮🇹 Regioni"}};
    private JSONObject d;
    private String tab = "bandiere";
    private int i;
    private boolean show;
    private LinearLayout stage;
    private TextView count, first;

    public StudyScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📚 Studio di Edo", "Prima indovina ad alta voce, poi premi OK per scoprire · ◀ ▶ per cambiare", 0xFFFFD23F));
        LinearLayout bar = Ui.row(a);
        for (String[] t : TABS) {
            TextView c = Ui.chip(a, t[1], v -> { tab = t[0]; i = 0; show = false; paint(); });
            if (first == null) first = c;
            bar.addView(c);
            bar.addView(Ui.space(a, 8, 1));
        }
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setFocusable(false);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(bar);
        main.addView(hs);
        stage = Ui.col(a);
        stage.setGravity(Gravity.CENTER);
        main.addView(stage, Ui.weightV(1));
        LinearLayout nav = Ui.row(a);
        nav.setGravity(Gravity.CENTER);
        nav.addView(Ui.chip(a, "  ◀  ", v -> { i--; show = false; paint(); }));
        nav.addView(Ui.space(a, 12, 1));
        nav.addView(Ui.chip(a, "👀 Scopri", v -> { show = !show; paint(); }));
        nav.addView(Ui.space(a, 12, 1));
        nav.addView(Ui.chip(a, "  ▶  ", v -> { i++; show = false; paint(); }));
        nav.addView(Ui.space(a, 12, 1));
        nav.addView(Ui.chip(a, "🎲 A caso", v -> { i = (int) (Math.random() * 1000); show = false; paint(); }));
        main.addView(nav);
        count = Ui.text(a, "", 12, Ui.FAINT);
        count.setGravity(Gravity.CENTER);
        main.addView(count);
        stage.addView(empty("Carico le schede…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (d != null) return;
        Backend.api("/api/studio", 24 * 3600_000L, (o, saved) -> { if (o != null) { d = o; paint(); } });
    }

    private static int mod(int x, int n) { return ((x % n) + n) % n; }

    private TextView big(String s, float sp, int color) {
        TextView t = Ui.bold(a, s, sp, color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void paint() {
        if (d == null) return;
        stage.removeAllViews();
        int n = 1;
        if (tab.equals("bandiere") || tab.equals("mondo")) {
            JSONArray f = d.optJSONArray("flags"); n = f.length();
            JSONArray x = f.optJSONArray(mod(i, n));
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Img.load(iv, "https://flagcdn.com/w320/" + x.optString(0) + ".png", dp(320));
            stage.addView(iv, new LinearLayout.LayoutParams(dp(300), dp(190)));
            if (show) {
                stage.addView(big(x.optString(1), 40, Ui.TEXT));
                if (tab.equals("mondo")) stage.addView(big("Capitale: " + x.optString(2), 24, Ui.ACCENT));
                stage.addView(big("🌍 " + x.optString(3) + " · " + x.optString(4), 17, Ui.MUTED));
            } else stage.addView(big("?", 44, Ui.FAINT));
        } else if (tab.equals("pianeti")) {
            JSONArray f = d.optJSONArray("planets"); n = f.length();
            JSONArray x = f.optJSONArray(mod(i, n));
            View ball = new View(a);
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFFFFFFF, (int) Long.parseLong("FF" + x.optString(3).substring(1), 16), 0xFF111111});
            g.setShape(GradientDrawable.OVAL);
            g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            int sz = dp((int) (70 + x.optDouble(4, 1) * 45));
            g.setGradientRadius(sz * 0.8f);
            g.setGradientCenter(0.35f, 0.35f);
            ball.setBackground(g);
            stage.addView(ball, new LinearLayout.LayoutParams(sz, sz));
            stage.addView(big(x.optString(0) + " " + x.optString(1), 40, Ui.TEXT));
            stage.addView(big(x.optString(2), 20, Ui.MUTED));
        } else if (tab.equals("lettere")) {
            JSONArray f = d.optJSONArray("letters"); n = f.length();
            JSONArray x = f.optJSONArray(mod(i, n));
            stage.addView(big(x.optString(0) + "  " + x.optString(0).toLowerCase(), 110, Ui.TEXT));
            stage.addView(big(show ? x.optString(2) + " " + x.optString(1) : "Cosa inizia con " + x.optString(0) + "?", 40, show ? Ui.ACCENT : Ui.MUTED));
        } else if (tab.equals("numeri")) {
            JSONArray f = d.optJSONArray("numbers"); n = f.length();
            int k = mod(i, n);
            stage.addView(big(String.valueOf(k), 110, Ui.TEXT));
            StringBuilder dots = new StringBuilder();
            for (int j = 0; j < k; j++) dots.append(j == 10 ? "\n🟡" : "🟡");
            stage.addView(big(dots.toString(), 26, Ui.TEXT));
            stage.addView(big(f.optString(k), 36, Ui.ACCENT));
        } else if (tab.equals("tabelline")) {
            n = 10; int t = mod(i, n) + 1;
            stage.addView(big("Tabellina del " + t, 34, Ui.ACCENT));
            LinearLayout grid = Ui.row(a);
            for (int c = 0; c < 2; c++) {
                LinearLayout col = Ui.col(a);
                for (int r = 1; r <= 5; r++) { int k = c * 5 + r; col.addView(big(t + " × " + k + " = " + (show ? String.valueOf(t * k) : "?"), 28, Ui.TEXT)); }
                grid.addView(col);
                grid.addView(Ui.space(a, 50, 1));
            }
            stage.addView(grid);
        } else if (tab.equals("regioni")) {
            JSONArray f = d.optJSONArray("regions"); n = f.length();
            JSONArray x = f.optJSONArray(mod(i, n));
            stage.addView(big(x.optString(0), 52, Ui.TEXT));
            if (show) { stage.addView(big("Capoluogo: " + x.optString(1), 30, Ui.ACCENT)); stage.addView(big(x.optString(2), 20, Ui.MUTED)); }
            else stage.addView(big("Qual è il capoluogo?", 28, Ui.MUTED));
        }
        count.setText((mod(i, n) + 1) + " di " + n);
    }
}
