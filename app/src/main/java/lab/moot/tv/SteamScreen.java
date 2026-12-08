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

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Il mio Steam: profilo, a cosa sto giocando, ultime 2 settimane e giochi con più ore. */
public class SteamScreen extends Screen {

    private static final int STEAM = 0xFF66C0F4;
    private LinearLayout left, mid, right;
    private View first;
    private long loadedAt;

    public SteamScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🎮 Il mio Steam", "Profilo · giocati nelle ultime 2 settimane · giochi con più ore", STEAM));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        left = Ui.panel(a);
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.85f));
        cols.addView(Ui.space(a, 10, 1));
        mid = col(cols, 1.1f);
        cols.addView(Ui.space(a, 10, 1));
        right = col(cols, 1.1f);
        left.addView(empty("Carico il profilo Steam…"));
        return root;
    }

    private LinearLayout col(LinearLayout cols, float w) {
        ScrollView s = new ScrollView(a);
        s.setFocusable(false);
        LinearLayout c = Ui.col(a);
        s.addView(c);
        cols.addView(s, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w));
        return c;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/steam", 10 * 60_000, (o, s) -> { if (o != null) render(o); });
    }

    private void render(JSONObject o) {
        left.removeAllViews(); mid.removeAllViews(); right.removeAllViews();
        first = null;
        if (!o.optString("error").isEmpty()) {
            left.addView(Ui.bold(a, "Steam non collegato", 16, Ui.TEXT));
            left.addView(Ui.text(a, o.optString("error") + ".\nServe la chiave Web API di Steam nei secret di GitHub (STEAM_KEY).", 12, Ui.MUTED));
            return;
        }
        setUpdated(o.optLong("at"), true);
        // profilo
        ImageView av = new ImageView(a);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        av.setBackground(Ui.round(Ui.SURFACE_2, dp(10)));
        av.setClipToOutline(true);
        Img.load(av, o.optString("avatar"), 256);
        left.addView(av, new LinearLayout.LayoutParams(dp(96), dp(96)));
        left.addView(Ui.bold(a, o.optString("name"), 20, Ui.TEXT));
        String playing = o.optString("playing");
        int st = o.optInt("state");
        left.addView(Ui.bold(a, !playing.isEmpty() ? "🎮 Sta giocando a " + playing : st > 0 ? "🟢 Online" : "⚫ Offline" + (o.optLong("lastOff") > 0 ? " · visto " + Rss.ago(o.optLong("lastOff")) : ""), 12, !playing.isEmpty() ? Ui.GREEN : st > 0 ? STEAM : Ui.MUTED));
        left.addView(Ui.space(a, 1, 8));
        kv("Livello Steam", o.isNull("level") ? "–" : String.valueOf(o.optInt("level")));
        kv("Giochi", String.valueOf(o.optInt("count")));
        kv("Ore totali", o.optInt("totalHours") + " h");
        kv("Mai avviati", String.valueOf(o.optInt("never")));
        if (!o.isNull("friends")) kv("Amici", String.valueOf(o.optInt("friends")));
        if (o.optLong("created") > 0) {
            kv("Account dal", new SimpleDateFormat("d MMMM yyyy", Locale.ITALY).format(new Date(o.optLong("created"))));
            double yrs = (System.currentTimeMillis() - o.optLong("created")) / (365.25 * 86_400_000.0);
            kv("Anni su Steam", String.format(Locale.ITALY, "%.1f anni", yrs));
        }
        if (o.optBoolean("private")) left.addView(Ui.text(a, "⚠ Il profilo o i dettagli dei giochi sono privati: su Steam metti Profilo → Privacy → Dettagli di gioco: Pubblico.", 10, Ui.YELLOW));

        mid.addView(SportViews.section(a, "🕹 Ultime 2 settimane"));
        JSONArray rc = o.optJSONArray("recent");
        if (rc == null || rc.length() == 0) mid.addView(Ui.text(a, "Niente giocato nelle ultime 2 settimane.", 12, Ui.FAINT));
        for (int i = 0; rc != null && i < rc.length(); i++) {
            JSONObject g = rc.optJSONObject(i);
            mid.addView(game(g, String.format(Locale.ITALY, "%.1f h in 2 settimane · %d h in tutto", g.optDouble("h2w"), g.optInt("h"))));
        }
        right.addView(SportViews.section(a, "🏆 Giochi con più ore"));
        JSONArray tp = o.optJSONArray("top");
        for (int i = 0; tp != null && i < tp.length(); i++) {
            JSONObject g = tp.optJSONObject(i);
            right.addView(game(g, g.optInt("h") + " ore" + (g.optLong("last") > 0 ? " · ultima volta " + Rss.ago(g.optLong("last")) : "")));
        }
    }

    private void kv(String k, String v) {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(3), 0, dp(3));
        r.addView(Ui.text(a, k, 12, Ui.MUTED), Ui.weightW(1));
        r.addView(Ui.bold(a, v, 13, Ui.TEXT));
        left.addView(r);
    }

    private View game(JSONObject g, String sub) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(6), dp(5), dp(8), dp(5));
        Ui.focusable(r, 10, Ui.SURFACE);
        if (first == null) first = r;
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Img.load(iv, g.optString("img"), 320);
        r.addView(iv, new LinearLayout.LayoutParams(dp(92), dp(43)));
        LinearLayout t = Ui.col(a);
        t.setPadding(dp(10), 0, 0, 0);
        t.addView(Ui.oneLine(Ui.bold(a, g.optString("name"), 13, Ui.TEXT)));
        t.addView(Ui.oneLine(Ui.text(a, sub, 10, Ui.MUTED)));
        r.addView(t, Ui.weightW(1));
        LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, dp(6));
        r.setLayoutParams(p);
        return r;
    }
}
