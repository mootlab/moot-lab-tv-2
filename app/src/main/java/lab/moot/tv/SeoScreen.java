package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** Radar SEO: ricerche in posizione 5–15 (le più facili da portare in prima pagina), ricerche principali e pagine top. */
public class SeoScreen extends Screen {

    private final JSONObject seo;

    public SeoScreen(MainActivity a, JSONObject seo) { super(a); this.seo = seo; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Radar SEO · The Singletracks", "Google Search Console · " + seo.optString("period"), Ui.GREEN));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.panel(a), right = Ui.panel(a);
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        main.addView(cols, Ui.weightV(1));

        left.addView(SportViews.section(a, "🎯 Opportunità: posizione 5–15"));
        TextView hint = Ui.text(a, "Queste ricerche ti trovano già, ma in fondo alla prima pagina o in seconda. Migliora l'articolo che risponde (titolo con la parola cercata, paragrafo più completo, link da altri tuoi articoli) per salire.", 10, Ui.MUTED);
        hint.setPadding(0, 0, 0, dp(6));
        left.addView(hint);
        JSONArray op = seo.optJSONArray("opportunities");
        if (op == null || op.length() == 0) left.addView(Ui.text(a, "Nessuna opportunità con abbastanza impressioni questo mese.", 12, Ui.FAINT));
        header3(left, "Ricerca", "Impr.", "Click", "Pos.");
        for (int i = 0; op != null && i < op.length(); i++) rowQ(left, op.optJSONObject(i), i == 0);

        right.addView(SportViews.section(a, "🔎 Ricerche principali"));
        header3(right, "Ricerca", "Impr.", "Click", "Pos.");
        JSONArray q = seo.optJSONArray("queries");
        for (int i = 0; q != null && i < Math.min(8, q.length()); i++) rowQ(right, q.optJSONObject(i), false);
        right.addView(SportViews.section(a, "📄 Pagine da Google"));
        JSONArray pg = seo.optJSONArray("pages");
        for (int i = 0; pg != null && i < Math.min(6, pg.length()); i++) {
            JSONObject p = pg.optJSONObject(i);
            String path = p.optString("url").replaceAll("^https?://[^/]+", "");
            right.addView(Ui.oneLine(Ui.text(a, p.optInt("clicks") + " click · pos. " + p.optString("position") + " · " + (path.isEmpty() ? "/" : path), 11, Ui.TEXT)));
        }
        return root;
    }

    private void header3(LinearLayout p, String a1, String b, String c, String d) {
        LinearLayout r = Ui.row(a);
        r.addView(Ui.text(a, a1, 10, Ui.FAINT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        for (String s : new String[]{b, c, d}) r.addView(Ui.text(a, s, 10, Ui.FAINT), new LinearLayout.LayoutParams(dp(54), ViewGroup.LayoutParams.WRAP_CONTENT));
        p.addView(r);
    }

    private View firstRow;

    private void rowQ(LinearLayout p, JSONObject x, boolean first) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(4), dp(3), dp(4), dp(3));
        Ui.focusable(r, 6, Ui.SURFACE);
        if (firstRow == null) firstRow = r;
        r.addView(Ui.oneLine(Ui.bold(a, x.optString("q"), 12, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.addView(Ui.text(a, String.format(Locale.ITALY, "%,d", x.optInt("impressions")), 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(54), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.text(a, String.valueOf(x.optInt("clicks")), 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(54), ViewGroup.LayoutParams.WRAP_CONTENT));
        double pos = x.optDouble("position", 0);
        r.addView(Ui.bold(a, pos > 0 ? String.format(Locale.ITALY, "%.1f", pos) : "–", 11, pos <= 3 ? Ui.GREEN : pos <= 10 ? Ui.ACCENT : Ui.ORANGE), new LinearLayout.LayoutParams(dp(54), ViewGroup.LayoutParams.WRAP_CONTENT));
        p.addView(r);
        p.addView(Ui.space(a, 1, 3));
    }

    @Override public View firstFocus() { return firstRow; }
}
