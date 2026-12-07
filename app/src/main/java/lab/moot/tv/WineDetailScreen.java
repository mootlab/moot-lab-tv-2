package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

/** Scheda di una bottiglia della cantina: storia, uve, gusto, abbinamenti, punteggi, quando berla e valore. */
public class WineDetailScreen extends Screen {

    private final JSONObject w;
    private View first;

    public WineDetailScreen(MainActivity a, JSONObject w) { super(a); this.w = w; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        int y = w.optInt("year");
        main.addView(header((y > 0 ? y + " · " : "") + w.optString("name"), w.optString("producer") + " · " + w.optString("region"), 0xFFC0392B));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout l = Ui.col(a), r = Ui.col(a);
        l.addView(block("📜 La storia", w.optString("story", w.optString("desc"))));
        l.addView(block("🍇 Uve", w.optString("grapes")));
        l.addView(block("👃 Al naso e in bocca", w.optString("taste")));
        r.addView(block("🍽 Con cosa berlo", w.optString("pairing", w.optString("food"))));
        r.addView(block("⭐ Punteggi", w.optString("score")));
        r.addView(block("⏳ Quando berlo", w.optString("drink") + (w.optString("peak").isEmpty() ? "" : "\nAl meglio: " + w.optString("peak"))));
        r.addView(block("🌡 Come servirlo", w.optString("serve")));
        r.addView(block("💶 Valore", w.optString("value") + (w.optString("valueNote").isEmpty() ? "" : "\n" + w.optString("valueNote"))));
        cols.addView(scroll(l), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(r), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        return root;
    }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.addView(l);
        return s;
    }

    @Override public View firstFocus() { return first; }

    private View block(String title, String body) {
        LinearLayout c = Ui.col(a);
        if (body == null || body.trim().isEmpty() || body.equals("—")) { c.setVisibility(View.GONE); return c; }
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        Ui.focusable(c, 12, 0xFF2A1518);
        c.addView(Ui.bold(a, title, 14, Ui.ACCENT));
        TextView t = Ui.text(a, body, 14, Ui.TEXT);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(4), 0, 0);
        c.addView(t);
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        c.setLayoutParams(lp);
        if (first == null) first = c;
        return c;
    }
}
