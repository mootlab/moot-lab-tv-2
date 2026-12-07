package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Una ricetta da cucinare guardando la TV: a sinistra gli ingredienti (uovo e lattosio in ROSSO grassetto),
 * a destra un passo alla volta a caratteri grandi, con ◀ ▶ del telecomando. Per le mie ricette anche i consigli.
 */
public class RecipeScreen extends Screen {

    private final JSONObject r;
    private int step;
    private TextView stepTitle, stepText, stepTip;
    private View next;
    private JSONArray steps;

    public RecipeScreen(MainActivity a, JSONObject r) { super(a); this.r = r; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        String meta = Ui.or(r.optString("source"), "Le mie ricette") + (r.optInt("time") > 0 ? " · " + r.optInt("time") + " min" : "")
                + (r.optString("serves").isEmpty() ? "" : " · " + r.optString("serves")) + (r.optString("difficulty").isEmpty() ? "" : " · " + r.optString("difficulty"));
        main.addView(header(r.optString("title"), meta, KitchenScreen.ORANGE));
        // avviso grande in cima se c'è uovo o lattosio
        if (!Config.GENITORI) {
            TextView al = KitchenScreen.allergyLine(a, r, 18);
            boolean bad = al.getCurrentTextColor() == KitchenScreen.ALLERGY;
            al.setPadding(dp(14), dp(8), dp(14), dp(8));
            al.setBackground(Ui.round(bad ? KitchenScreen.ALLERGY_BG : 0xFF15281C, dp(10)));
            main.addView(al, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            main.addView(Ui.space(a, 1, 10));
        }
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        // ingredienti
        LinearLayout ing = Ui.panel(a);
        ing.addView(Ui.bold(a, r.optBoolean("safe") ? "🛒 Lista della spesa" : "🧺 Ingredienti", 16, Ui.TEXT));
        ing.addView(Ui.space(a, 1, 6));
        JSONArray list = r.optJSONArray("ingredients");
        if (list == null || list.length() == 0) ing.addView(Ui.text(a, "Ingredienti non letti dalla pagina: aprila qui sotto e controlla tu uovo e lattosio.", 13, Ui.MUTED));
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject x = list.optJSONObject(i);
            String t = x != null ? x.optString("t") : list.optString(i);
            String e = x != null ? x.optString("egg") : "", m = x != null ? x.optString("milk") : "";
            boolean hit = !Config.GENITORI && ("si".equals(e) || "si".equals(m));
            boolean maybe = !Config.GENITORI && !hit && (!e.isEmpty() || !m.isEmpty());
            String tagTxt = "";
            if (hit || maybe) {
                tagTxt = ("si".equals(e) ? "  UOVO" : "forse".equals(e) ? "  uovo?" : "") + ("si".equals(m) ? "  LATTOSIO" : "forse".equals(m) ? "  lattosio?" : "");
            }
            TextView tv = hit || maybe ? Ui.bold(a, "• " + t + tagTxt, 15, KitchenScreen.ALLERGY) : Ui.text(a, "• " + t, 15, Ui.TEXT);
            tv.setPadding(0, dp(3), 0, dp(3));
            ing.addView(tv);
        }
        if (!r.optString("note").isEmpty()) {
            TextView nt = Ui.text(a, "⚠️ " + r.optString("note"), 12, Ui.ACCENT);
            nt.setPadding(0, dp(10), 0, 0);
            ing.addView(nt);
        }
        ScrollView is = new ScrollView(a);
        is.setVerticalScrollBarEnabled(false);
        is.addView(ing);
        is.setFocusable(true);
        Ui.focusable(is, 14, Ui.SURFACE);
        cols.addView(is, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 14, 1));
        // passi
        LinearLayout st = Ui.panel(a);
        steps = r.optJSONArray("steps");
        stepTitle = Ui.bold(a, "", 14, KitchenScreen.ORANGE);
        st.addView(stepTitle);
        stepText = Ui.text(a, "", 26, Ui.TEXT);
        stepText.setLineSpacing(0, 1.15f);
        stepText.setPadding(0, dp(8), 0, dp(8));
        ScrollView ss = new ScrollView(a);
        ss.setVerticalScrollBarEnabled(false);
        ss.setFocusable(false);
        LinearLayout inner = Ui.col(a);
        inner.addView(stepText);
        stepTip = Ui.text(a, "", 16, Ui.ACCENT);
        inner.addView(stepTip);
        ss.addView(inner);
        st.addView(ss, Ui.weightV(1));
        LinearLayout nav = Ui.row(a);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.addView(Ui.chip(a, "◀  Passo prima", v -> { if (step > 0) { step--; show(); } }));
        nav.addView(Ui.space(a, 10, 1));
        TextView nx = Ui.chip(a, "Passo dopo  ▶", v -> { if (steps != null && step < steps.length() - 1) { step++; show(); } });
        next = nx;
        nav.addView(nx);
        nav.addView(Ui.space(a, 10, 1));
        String link = r.optString("link");
        if (!link.isEmpty()) nav.addView(Ui.chip(a, "🌐 Pagina originale", v -> a.open(new WebScreen(a, r.optString("title"), link))));
        st.addView(nav);
        cols.addView(st, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.7f));
        main.addView(cols, Ui.weightV(1));
        show();
        return root;
    }

    @Override public View firstFocus() { return next; }

    private void show() {
        int n = steps == null ? 0 : steps.length();
        if (n == 0) {
            stepTitle.setText("Procedimento");
            stepText.setText("Il procedimento non è stato letto: apri la pagina originale.");
            stepTip.setText("");
            return;
        }
        Object o = steps.opt(step);
        String txt = o instanceof JSONObject ? ((JSONObject) o).optString("text") : String.valueOf(o);
        String tip = o instanceof JSONObject ? ((JSONObject) o).optString("tip") : "";
        stepTitle.setText("PASSO " + (step + 1) + " DI " + n);
        stepText.setText(txt);
        stepTip.setText(tip.isEmpty() ? "" : "💡 " + tip);
    }
}
