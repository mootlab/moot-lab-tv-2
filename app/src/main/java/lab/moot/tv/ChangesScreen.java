package lab.moot.tv;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🎉 Novità: le ultime modifiche a MOOT LAB, con dove trovarle. I testi arrivano dal Worker ("changelog" in D1). */
public class ChangesScreen extends Screen {

    private LinearLayout body;
    private View first;

    public ChangesScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🎉 Novità", "Cosa è cambiato di recente e dove lo trovi", 0xFFC084FC));
        ScrollView sc = new ScrollView(a);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico le novità…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/changes", 30 * 60_000, (o, s) -> {
            setUpdated(s, o != null);
            body.removeAllViews();
            first = null;
            JSONArray L = o != null ? o.optJSONArray("list") : null;
            if (L == null || L.length() == 0) { body.addView(empty("Nessuna novità")); return; }
            for (int i = 0; i < L.length(); i++) {
                JSONObject x = L.optJSONObject(i);
                LinearLayout p = Ui.panel(a);
                Ui.focusable(p, 14, Ui.SURFACE);
                String d = x.optString("date");
                p.addView(Ui.text(a, d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : d, 12, Ui.MUTED));
                p.addView(Ui.bold(a, x.optString("title"), 19, Ui.TEXT));
                if (!x.optString("text").isEmpty()) p.addView(Ui.lines(Ui.text(a, x.optString("text"), 14, Ui.TEXT), 6));
                if (!x.optString("where").isEmpty()) p.addView(Ui.text(a, "📍 " + x.optString("where"), 13, Ui.ACCENT));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, 0, 0, dp(10));
                body.addView(p, lp);
                if (first == null) first = p;
            }
            if (first != null) first.post(first::requestFocus);
        });
    }
}
