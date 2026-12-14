package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 📦 La mia attrezzatura: ultimo firmware (in verde), se il mio è aggiornato, pesi e regole dei droni. */
public class GearScreen extends Screen {
    private LinearLayout left, right;
    private View first;

    public GearScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📦 La mia attrezzatura", "Firmware più recenti · la tua versione si scrive dal PC (Fotografia)", 0xFF5DADE2));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView s1 = new ScrollView(a); s1.setFocusable(false); left = Ui.col(a); s1.addView(left);
        ScrollView s2 = new ScrollView(a); s2.setFocusable(false); right = Ui.col(a); s2.addView(right);
        cols.addView(s1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 14, 1));
        cols.addView(s2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() { Backend.api("/api/gear", 3600_000, (o, s) -> { setUpdated(s, o != null); render(o); }); }

    private static String it(String iso) { return iso.length() == 10 ? iso.substring(8) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4) : iso; }

    private void render(JSONObject g) {
        left.removeAllViews(); right.removeAllViews(); first = null;
        if (g == null) { left.addView(empty("Dati non disponibili")); return; }
        JSONArray l = g.optJSONArray("list");
        for (int i = 0; l != null && i < l.length(); i++) {
            JSONObject x = l.optJSONObject(i);
            LinearLayout p = Ui.panel(a);
            Ui.focusable(p, 14, Ui.SURFACE);
            if (first == null) first = p;
            p.addView(Ui.bold(a, x.optString("icon") + "  " + x.optString("name") + (x.has("grams") ? "  ·  " + x.optInt("grams") + " g (" + x.optString("cls") + ")" : ""), 17, Ui.TEXT));
            p.addView(Ui.text(a, x.optString("kind"), 12, Ui.MUTED));
            if (!x.optString("fw").isEmpty()) p.addView(Ui.bold(a, "Ultimo firmware " + x.optString("fw") + " del " + it(x.optString("fwDate")), 14, Ui.GREEN));
            else p.addView(Ui.text(a, "Ultimo firmware: guarda nell'app", 14, Ui.MUTED));
            String st = x.optString("status");
            p.addView(Ui.bold(a, st.equals("aggiornato") ? "🟢 Il tuo è aggiornato (" + x.optString("mine") + ")" : st.equals("da aggiornare") ? "🔴 Da aggiornare: hai la " + x.optString("mine") : "⚪ " + st, 13, st.equals("da aggiornare") ? 0xFFFF6B6B : Ui.TEXT));
            JSONArray tips = x.optJSONArray("tips");
            for (int j = 0; tips != null && j < tips.length(); j++) p.addView(Ui.lines(Ui.text(a, "💡 " + tips.optString(j), 12, Ui.MUTED), 2));
            left.addView(p);
            left.addView(Ui.space(a, 1, 8));
        }
        right.addView(Ui.bold(a, "🛸 Regole per i droni", 17, Ui.ACCENT));
        JSONArray r = g.optJSONArray("rules");
        for (int j = 0; r != null && j < r.length(); j++) { right.addView(Ui.space(a, 1, 6)); right.addView(Ui.lines(Ui.text(a, r.optString(j), 13, Ui.TEXT), 4)); }
        right.addView(Ui.space(a, 1, 10));
        right.addView(Ui.text(a, "🗺 Prima di volare controlla sempre la mappa d-flight dal telefono", 13, Ui.ACCENT));
    }
}
