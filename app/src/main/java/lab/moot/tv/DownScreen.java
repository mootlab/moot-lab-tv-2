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
 * "È down?": stato dei servizi più usati. Due fonti: pagine di stato ufficiali (Cloudflare, Discord, Strava…)
 * e un test diretto dal server Cloudflare (Netflix, YouTube, WhatsApp…). Si aggiorna ogni 3 minuti.
 */
public class DownScreen extends Screen {

    private static final int COLS = 5;
    private LinearLayout body;
    private long loadedAt;
    private View first;

    public DownScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("È down?", "Pagine di stato ufficiali + test diretto dal server · ogni 3 minuti", Ui.ORANGE));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        body = Ui.col(a);
        sv.addView(body);
        main.addView(sv, Ui.weightV(1));
        body.addView(empty("Controllo i servizi…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.down((o, saved) -> {
            if (o == null) { body.removeAllViews(); body.addView(empty("Controllo non disponibile (serve il backend)")); return; }
            setUpdated(o.optLong("at", saved), true);
            render(o);
        });
    }

    private static int color(int level) {
        return level >= 2 ? Ui.RED : level == 1 ? Ui.ORANGE : level == 0 ? Ui.GREEN : Ui.FAINT;
    }

    private void render(JSONObject o) {
        body.removeAllViews();
        first = null;
        JSONArray items = o.optJSONArray("items");
        int n = o.optInt("problems");
        LinearLayout banner = Ui.row(a);
        banner.setPadding(dp(16), dp(10), dp(16), dp(10));
        Ui.focusable(banner, 14, n == 0 ? 0xFF16352A : 0xFF3A1E1E);
        first = banner;
        banner.addView(Ui.bold(a, n == 0 ? "✓  Tutto funziona" : "⚠  " + n + (n == 1 ? " servizio con problemi" : " servizi con problemi"), 18, n == 0 ? Ui.GREEN : Ui.RED));
        banner.addView(Ui.space(a, 16, 1));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it.optInt("level") >= 1) { if (sb.length() > 0) sb.append(" · "); sb.append(it.optString("name")); }
        }
        banner.addView(Ui.oneLine(Ui.text(a, sb.length() > 0 ? sb.toString() : "Nessun problema segnalato o rilevato", 12, Ui.TEXT)),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        body.addView(banner);
        body.addView(Ui.space(a, 1, 10));

        LinearLayout row = null;
        int c = 0;
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (c % COLS == 0) {
                row = Ui.row(a);
                row.setGravity(Gravity.TOP);
                body.addView(row);
                body.addView(Ui.space(a, 1, 6));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            p.setMargins(c % COLS == 0 ? 0 : dp(6), 0, 0, 0);
            row.addView(tile(it), p);
            c++;
        }
        while (row != null && c % COLS != 0) { row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1)); c++; }
        TextView note = Ui.text(a, "\"ufficiale\" = pagina di stato dell'azienda · \"test\" = il nostro server prova ad aprire il sito. "
                + "Se qui è tutto verde ma a casa non va, il problema è probabilmente la tua connessione o il tuo operatore.", 10, Ui.FAINT);
        note.setPadding(dp(4), dp(4), dp(4), 0);
        body.addView(note);
    }

    private View tile(JSONObject it) {
        int lv = it.optInt("level");
        LinearLayout t = Ui.col(a);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        Ui.focusable(t, 10, lv >= 2 ? 0xFF3A1E1E : lv == 1 ? 0xFF3A2E16 : Ui.SURFACE);
        LinearLayout top = Ui.row(a);
        top.addView(Ui.dot(a, color(lv), 9));
        top.addView(Ui.space(a, 6, 1));
        top.addView(Ui.oneLine(Ui.bold(a, it.optString("name"), 12, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        top.addView(Ui.text(a, it.optString("kind"), 8, Ui.FAINT));
        t.addView(top);
        t.addView(Ui.oneLine(Ui.text(a, it.optString("text"), 10, lv >= 1 ? color(lv) : Ui.MUTED)));
        return t;
    }
}
