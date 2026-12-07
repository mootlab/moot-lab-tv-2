package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** I siti più visitati al mondo (classifica Tranco, aggiornata ogni giorno) con chi sale e chi scende in una settimana. */
public class TopSitesScreen extends Screen {

    private LinearLayout cols;
    private View first;
    private long loadedAt;

    public TopSitesScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🌐 Siti più visitati al mondo", "Classifica Tranco aggiornata ogni giorno · ▲▼ = posizioni guadagnate o perse in 7 giorni · esclusi i server tecnici", 0xFF8E7CFF));
        cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        cols.addView(empty("Carico la classifica…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/data?name=topsites", 60 * 60_000, (o, saved) -> {
            JSONArray s = o != null ? o.optJSONArray("sites") : null;
            if (s == null || s.length() == 0) return;
            setUpdated(o.optLong("at", saved), true);
            cols.removeAllViews();
            first = null;
            int per = (s.length() + 1) / 2;
            for (int c = 0; c < 2; c++) {
                LinearLayout col = Ui.col(a);
                for (int i = c * per; i < Math.min(s.length(), (c + 1) * per); i++) col.addView(row(s.optJSONObject(i)));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                if (c == 1) lp.setMargins(dp(12), 0, 0, 0);
                cols.addView(col, lp);
            }
        });
    }

    private View row(JSONObject x) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(10), dp(3), dp(10), dp(3));
        Ui.focusable(r, 8, Ui.SURFACE);
        if (first == null) first = r;
        r.addView(Ui.bold(a, String.valueOf(x.optInt("rank")), 14, x.optInt("rank") <= 3 ? Ui.ACCENT : Ui.MUTED), new LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout t = Ui.row(a);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 13, Ui.TEXT)));
        t.addView(Ui.space(a, 8, 1));
        t.addView(Ui.oneLine(Ui.text(a, x.optString("domain") + (x.optString("cat").isEmpty() ? "" : " · " + x.optString("cat")), 11, Ui.FAINT)));
        r.addView(t, Ui.weightW(1));
        TextView ch;
        if (x.isNull("change")) ch = Ui.bold(a, "nuovo", 11, Ui.ACCENT);
        else {
            int d = x.optInt("change");
            ch = Ui.bold(a, d > 0 ? "▲ " + d : d < 0 ? "▼ " + (-d) : "=", 12, d > 0 ? Ui.GREEN : d < 0 ? Ui.RED : Ui.FAINT);
        }
        r.addView(ch);
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(3));
        r.setLayoutParams(lp);
        return r;
    }
}
