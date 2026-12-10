package lab.moot.tv;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** Il menù di una pizzeria, sezione per sezione, con 🥚 sulle pizze con l'uovo. */
public class PizzaMenuScreen extends Screen {

    private final JSONObject p;
    private View first;

    public PizzaMenuScreen(MainActivity a, JSONObject p) { super(a); this.p = p; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        JSONArray ph = p.optJSONArray("phones");
        main.addView(header("🍕 " + p.optString("name"), (ph != null && ph.length() > 0 ? "📞 " + ph.optString(0) + " · " : "") + p.optString("hours"), 0xFFE74C3C));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        LinearLayout cols = Ui.row(a);
        LinearLayout c1 = Ui.col(a), c2 = Ui.col(a);
        cols.addView(c1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cols.addView(Ui.space(a, 14, 1));
        cols.addView(c2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        sv.addView(cols);
        main.addView(sv, Ui.weightV(1));
        JSONArray m = p.optJSONArray("menu");
        int n = 0;
        for (int i = 0; m != null && i < m.length(); i++) {
            JSONObject sec = m.optJSONObject(i);
            JSONArray it = sec.optJSONArray("items");
            LinearLayout col = n <= countAll(m) / 2 ? c1 : c2;
            col.addView(SportViews.section(a, sec.optString("s")));
            for (int j = 0; it != null && j < it.length(); j++) {
                JSONArray x = it.optJSONArray(j);
                String ing = x.optString(2);
                LinearLayout r = Ui.row(a);
                r.setPadding(dp(10), dp(4), dp(10), dp(4));
                Ui.focusable(r, 8, Ui.SURFACE);
                if (first == null) first = r;
                LinearLayout t = Ui.col(a);
                boolean egg = ing.toLowerCase().contains("uov") || x.optString(0).toLowerCase().contains("carbonara");
                t.addView(Ui.oneLine(Ui.bold(a, x.optString(0) + (egg ? "  🥚" : ""), 13, Ui.TEXT)));
                if (!ing.isEmpty()) t.addView(Ui.lines(Ui.text(a, ing, 10, Ui.MUTED), 2));
                r.addView(t, Ui.weightW(1));
                r.addView(Ui.bold(a, x.optString(1) + " €", 13, Ui.ACCENT));
                col.addView(r);
                col.addView(Ui.space(a, 1, 3));
                n++;
            }
            if (!sec.optString("note").isEmpty()) col.addView(Ui.text(a, sec.optString("note"), 10, Ui.FAINT));
        }
        c2.addView(Ui.text(a, "\n🥚 = contiene uovo. Anche grana e parmigiano hanno un derivato dell'uovo. Mozzarella senza lattosio: chiedila al telefono.", 10, Ui.FAINT));
        return root;
    }

    private static int countAll(JSONArray m) {
        int c = 0;
        for (int i = 0; i < m.length(); i++) { JSONArray it = m.optJSONObject(i).optJSONArray("items"); c += it != null ? it.length() : 0; }
        return c;
    }

    @Override public View firstFocus() { return first; }
}
