package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Scadenze (bollo, assicurazione, revisione, gomme…): dati privati sul backend, si modificano dal telefono
 * inquadrando il QR. Verde > 30 giorni, giallo ≤ 30, arancione ≤ 7, rosso = scaduta.
 */
public class DeadlinesScreen extends Screen {

    static final int[] COLORS = {Ui.GREEN, Ui.YELLOW, Ui.ORANGE, Ui.RED};
    private LinearLayout list, side;
    private long loadedAt;
    private View first;

    public DeadlinesScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Scadenze", "Bollo · assicurazione · revisione · gomme · e tutto il resto", Ui.YELLOW));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        list = Ui.col(a);
        sv.addView(list);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 14, 1));
        side = Ui.panel(a);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        cols.addView(side, new LinearLayout.LayoutParams(dp(230), ViewGroup.LayoutParams.WRAP_CONTENT));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Carico le scadenze…"));
        buildSide();
        return root;
    }

    private void buildSide() {
        side.addView(Ui.bold(a, "📱 Modifica dal telefono", 13, Ui.TEXT));
        ImageView qr = new ImageView(a);
        String url = Config.WORKER_URL.replaceAll("/+$", "") + "/scadenze?key=" + Config.WORKER_KEY;
        try { qr.setImageBitmap(Ui.qr(url, dp(170))); } catch (Exception ignored) { }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(170), dp(170));
        p.setMargins(0, dp(8), 0, dp(8));
        side.addView(qr, p);
        TextView t = Ui.text(a, "Inquadra il codice: aggiungi, segna come fatto (passa da sola alla scadenza successiva) o cambia una data.\n\nSe hai Telegram collegato ti avviso 30, 14, 7, 3 e 1 giorno prima.", 10, Ui.MUTED);
        t.setGravity(Gravity.CENTER);
        side.addView(t);
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            setUpdated(saved, o != null);
            render(o != null ? o.optJSONArray("deadlines") : null);
        });
    }

    static String when(JSONObject x) {
        int d = x.optInt("days");
        return d < 0 ? "scaduta da " + (-d) + (d == -1 ? " giorno" : " giorni") : d == 0 ? "OGGI" : d == 1 ? "domani" : "tra " + d + " giorni";
    }

    private void render(JSONArray arr) {
        list.removeAllViews();
        first = null;
        if (arr == null || arr.length() == 0) {
            list.addView(empty("Nessuna scadenza. Inquadra il QR a destra per aggiungerle."));
            return;
        }
        String lastYear = "";
        for (int i = 0; i < arr.length(); i++) {
            JSONObject x = arr.optJSONObject(i);
            String yr = x.optString("date").length() >= 4 ? x.optString("date").substring(0, 4) : "";
            if (!yr.equals(lastYear)) { lastYear = yr; list.addView(SportViews.section(a, "📅 " + yr)); }
            int lv = Math.max(0, Math.min(3, x.optInt("level")));
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(r, 12, lv == 3 ? 0xFF3A1E1E : Ui.SURFACE);
            if (first == null) first = r;
            View bar = new View(a);
            bar.setBackground(Ui.round(COLORS[lv], dp(3)));
            r.addView(bar, new LinearLayout.LayoutParams(dp(5), dp(36)));
            r.addView(Ui.space(a, 12, 1));
            LinearLayout t = Ui.col(a);
            String g = x.optString("group");
            t.addView(Ui.oneLine(Ui.bold(a, x.optString("title") + (g.isEmpty() ? "" : "  ·  " + g), 14, Ui.TEXT)));
            String note = x.optString("note");
            String date = x.optString("date");
            String it = date.length() == 10 ? date.substring(8) + "/" + date.substring(5, 7) + "/" + date.substring(0, 4) : date;
            t.addView(Ui.oneLine(Ui.text(a, it + (note.isEmpty() ? "" : "  ·  " + note), 11, Ui.MUTED)));
            r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            r.addView(Ui.bold(a, when(x), 14, COLORS[lv]));
            list.addView(r);
            list.addView(Ui.space(a, 1, 6));
        }
    }
}
