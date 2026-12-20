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
    private static final String[][] TABS = {{"bandiere", "🏳️ Bandiere"}, {"mondo", "🗺 Capitali"}, {"pianeti", "🪐 Pianeti"}, {"lettere", "🔤 Lettere"}, {"numeri", "🔢 Numeri"}, {"tabelline", "✖️ Tabelline"}, {"regioni", "🇮🇹 Regioni"}, {"conta", "🧮 Conta"}, {"somme", "➕ Somme"}, {"iniziale", "🔠 Con che lettera?"}, {"maggiore", "⚖️ Chi è più grande?"}, {"montagne", "🏔 Montagne del mondo"}};
    private int stars;
    private static final String[][] WORDS = {{"🐶", "CANE"}, {"🐱", "GATTO"}, {"🍎", "MELA"}, {"⚽", "PALLA"}, {"🚂", "TRENO"}, {"☀️", "SOLE"}, {"🐟", "PESCE"}, {"🏠", "CASA"}, {"🌙", "LUNA"}, {"🦁", "LEONE"}, {"🚀", "RAZZO"}, {"🍇", "UVA"}, {"🐘", "ELEFANTE"}, {"🦊", "VOLPE"}, {"🐝", "APE"}, {"🚗", "AUTO"}, {"🍓", "FRAGOLA"}, {"🐻", "ORSO"}, {"🌳", "ALBERO"}, {"🦓", "ZEBRA"}};
    private static final String[] THINGS = {"🍎", "⭐", "🐟", "🚗", "🎈", "🐞", "⚽", "🍓"};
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
            TextView c = Ui.chip(a, t[1], v -> { if (t[0].equals("montagne")) { a.open(new CardsScreen(a, "montagne")); return; } tab = t[0]; i = 0; show = false; paint(); });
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

    /** Giochini per la prima elementare: 3 risposte grandi, una stella per ogni risposta giusta. */
    private void quiz() {
        java.util.Random r = new java.util.Random(tab.hashCode() * 31L + i * 7919L);
        String question; int right; String[] opts = new String[3];
        if (tab.equals("conta")) {
            int k = 1 + r.nextInt(10); String th = THINGS[r.nextInt(THINGS.length)];
            StringBuilder b = new StringBuilder(); for (int j = 0; j < k; j++) b.append(j == 5 ? "\n" + th : th);
            stage.addView(big(b.toString(), 44, Ui.TEXT));
            question = "Quanti sono?"; right = k;
            fill(opts, r, k, 1, 10);
        } else if (tab.equals("somme")) {
            int x = 1 + r.nextInt(5), y = 1 + r.nextInt(5); String th = THINGS[r.nextInt(THINGS.length)];
            StringBuilder b = new StringBuilder(); for (int j = 0; j < x; j++) b.append(th); b.append("  ➕  "); for (int j = 0; j < y; j++) b.append(th);
            stage.addView(big(b.toString(), 34, Ui.TEXT));
            stage.addView(big(x + " + " + y + " = ?", 54, Ui.ACCENT));
            question = "Quanto fa?"; right = x + y;
            fill(opts, r, right, 2, 10);
        } else if (tab.equals("iniziale")) {
            String[] w = WORDS[r.nextInt(WORDS.length)];
            stage.addView(big(w[0], 110, Ui.TEXT));
            stage.addView(big(show ? w[1] : "_" + w[1].substring(1).replaceAll(".", " _"), 40, Ui.ACCENT));
            question = "Con che lettera inizia?"; right = w[1].charAt(0);
            String abc = "ABCDEFGILMNOPRSTUVZ"; java.util.LinkedHashSet<Character> set = new java.util.LinkedHashSet<>(); set.add(w[1].charAt(0));
            while (set.size() < 3) set.add(abc.charAt(r.nextInt(abc.length())));
            java.util.List<Character> l = new java.util.ArrayList<>(set); java.util.Collections.shuffle(l, r);
            for (int j = 0; j < 3; j++) opts[j] = String.valueOf(l.get(j));
        } else {
            int x = r.nextInt(21), y; do { y = r.nextInt(21); } while (y == x);
            stage.addView(big(x + "      " + y, 110, Ui.TEXT));
            question = "Tocca il numero più grande"; right = Math.max(x, y);
            opts[0] = String.valueOf(x); opts[1] = String.valueOf(y); opts[2] = null;
        }
        stage.addView(big(question, 28, Ui.MUTED));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        final int ok = right;
        final boolean letter = tab.equals("iniziale");
        for (String o : opts) {
            if (o == null) continue;
            TextView c = Ui.chip(a, "   " + o + "   ", v -> {
                boolean good = letter ? o.charAt(0) == (char) ok : o.equals(String.valueOf(ok));
                if (good) { stars++; count.setText("🎉 Bravo Edo!   ⭐ " + stars); show = true; v.postDelayed(() -> { i++; show = false; paint(); }, 1300); }
                else count.setText("😊 Quasi! Riprova   ⭐ " + stars);
            });
            c.setTextSize(30);
            row.addView(c);
            row.addView(Ui.space(a, 24, 1));
        }
        stage.addView(Ui.space(a, 1, 10));
        stage.addView(row);
        if (row.getChildCount() > 0) row.getChildAt(0).post(() -> row.getChildAt(0).requestFocus());
        count.setText("⭐ " + stars + " stelle");
    }

    private static void fill(String[] opts, java.util.Random r, int right, int lo, int hi) {
        java.util.LinkedHashSet<Integer> set = new java.util.LinkedHashSet<>(); set.add(right);
        while (set.size() < 3) { int v = right + r.nextInt(5) - 2; if (v >= lo && v <= hi) set.add(v); else set.add(lo + r.nextInt(hi - lo + 1)); }
        java.util.List<Integer> l = new java.util.ArrayList<>(set); java.util.Collections.shuffle(l, r);
        for (int j = 0; j < 3; j++) opts[j] = String.valueOf(l.get(j));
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
        if (tab.equals("conta") || tab.equals("somme") || tab.equals("iniziale") || tab.equals("maggiore")) { quiz(); return; }
        count.setText((mod(i, n) + 1) + " di " + n);
    }
}
