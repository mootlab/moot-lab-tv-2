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

import java.util.Locale;

/** Il nostro garage: le bici con modello, km e stato della manutenzione. Si modifica dal telefono (QR). */
public class GarageScreen extends Screen {

    private static final int BLUE = 0xFF4FA3FF;
    private LinearLayout list;
    private long loadedAt;
    private View first;

    public GarageScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🔧 Il mio garage", "Le bici, i km e la manutenzione · i km arrivano da Strava", BLUE));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        list = Ui.col(a);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2.2f));
        cols.addView(Ui.space(a, 12, 1));
        LinearLayout side = Ui.panel(a);
        side.addView(SportViews.section(a, "📱 Modifica dal telefono"));
        side.addView(Ui.text(a, "Inquadra il QR: aggiungi bici, modello, taglia e segna i lavori fatti (catena, freni, copertoni, tagliando).", 11, Ui.MUTED));
        ImageView qr = new ImageView(a);
        try { qr.setImageBitmap(Ui.qr(Config.WORKER_URL.replaceAll("/+$", "") + "/impostazioni/garage?key=" + Config.WORKER_KEY, dp(150))); } catch (Exception ignored) { }
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(150), dp(150));
        qp.setMargins(0, dp(10), 0, dp(10));
        qp.gravity = Gravity.CENTER_HORIZONTAL;
        side.addView(qr, qp);
        side.addView(SportViews.section(a, "Legenda"));
        side.addView(Ui.text(a, "🟢 tutto ok   🟠 tra poco   🔴 da fare", 11, Ui.TEXT));
        side.addView(Ui.space(a, 1, 6));
        side.addView(Ui.text(a, "Intervalli indicativi: lubrificare la catena ogni ~250 km (prima col fango), pastiglie ~1.500 km, catena ~3.000 km, copertoni ~4.000 km, lattice ogni 4 mesi, tagliando ogni 5.000 km o una volta l'anno.", 10, Ui.FAINT));
        cols.addView(side, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Carico il garage…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            setUpdated(saved, o != null);
            render(o != null ? o.optJSONArray("garage") : null, o != null && o.optJSONObject("strava") != null ? o.optJSONObject("strava").optJSONObject("bike") : null);
        });
    }

    private void render(JSONArray g, JSONObject bike) {
        list.removeAllViews();
        first = null;
        if (g == null || g.length() == 0) {
            LinearLayout c = Ui.panel(a);
            c.addView(Ui.bold(a, "Il garage è vuoto", 16, Ui.TEXT));
            c.addView(Ui.text(a, "Inquadra il QR qui a destra e aggiungi la tua bici: nome, modello, taglia. Se la colleghi alla bici di Strava i km si aggiornano da soli dopo ogni uscita.", 12, Ui.MUTED));
            JSONArray sb = bike != null ? bike.optJSONArray("bikes") : null;
            if (sb != null && sb.length() > 0) {
                c.addView(Ui.space(a, 1, 8));
                c.addView(Ui.text(a, "Su Strava vedo già:", 11, Ui.FAINT));
                for (int i = 0; i < sb.length(); i++) {
                    JSONObject x = sb.optJSONObject(i);
                    c.addView(Ui.text(a, "🚲 " + x.optString("name") + " · " + String.format(Locale.ITALY, "%,d km", x.optInt("km")), 12, Ui.TEXT));
                }
            }
            Ui.focusable(c, 12, Ui.SURFACE);
            first = c;
            list.addView(c);
            return;
        }
        for (int i = 0; i < g.length(); i++) {
            list.addView(card(g.optJSONObject(i)));
            list.addView(Ui.space(a, 1, 10));
        }
    }

    private View card(JSONObject b) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        Ui.focusable(c, 14, Ui.SURFACE);
        if (first == null) first = c;
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout who = Ui.col(a);
        who.addView(Ui.oneLine(Ui.bold(a, "🚲 " + b.optString("name"), 17, Ui.TEXT)));
        String sub = join(b.optString("model"), b.optString("type"), b.optString("year"), b.optString("size").isEmpty() ? "" : "taglia " + b.optString("size"));
        if (!sub.isEmpty()) who.addView(Ui.oneLine(Ui.text(a, sub, 11, Ui.MUTED)));
        top.addView(who, Ui.weightW(1));
        LinearLayout kmc = Ui.col(a);
        kmc.setGravity(Gravity.END);
        kmc.addView(Ui.light(a, String.format(Locale.ITALY, "%,d km", b.optInt("km")), 26, Ui.ACCENT));
        kmc.addView(Ui.text(a, b.optBoolean("linked") ? "da Strava" : "a mano + uscite", 9, Ui.FAINT));
        top.addView(kmc);
        c.addView(top);
        int due = b.optInt("due"), soon = b.optInt("soon");
        TextView st = Ui.bold(a, due > 0 ? "🔴 " + due + (due == 1 ? " lavoro da fare" : " lavori da fare") : soon > 0 ? "🟠 " + soon + " in arrivo" : "🟢 Tutto in ordine", 12, due > 0 ? Ui.RED : soon > 0 ? Ui.ORANGE : Ui.GREEN);
        st.setPadding(0, dp(4), 0, dp(4));
        c.addView(st);
        JSONArray items = b.optJSONArray("items");
        LinearLayout grid = Ui.row(a);
        grid.setGravity(Gravity.TOP);
        LinearLayout c1 = Ui.col(a), c2 = Ui.col(a);
        grid.addView(c1, Ui.weightW(1));
        grid.addView(Ui.space(a, 14, 1));
        grid.addView(c2, Ui.weightW(1));
        for (int i = 0; items != null && i < items.length(); i++) (i % 2 == 0 ? c1 : c2).addView(item(items.optJSONObject(i)));
        c.addView(grid);
        JSONArray log = b.optJSONArray("log");
        if (log != null && log.length() > 0) {
            StringBuilder sb = new StringBuilder("📒 Ultimi lavori: ");
            for (int i = 0; i < Math.min(3, log.length()); i++) {
                JSONObject l = log.optJSONObject(i);
                if (i > 0) sb.append("  ·  ");
                sb.append(l.optString("what")).append(" (").append(date(l.optString("date"))).append(", ").append(l.optInt("km")).append(" km)");
            }
            TextView t = Ui.lines(Ui.text(a, sb.toString(), 10, Ui.MUTED), 2);
            t.setPadding(0, dp(6), 0, 0);
            c.addView(t);
        }
        if (!b.optString("notes").isEmpty()) {
            TextView n = Ui.lines(Ui.text(a, "📝 " + b.optString("notes"), 10, Ui.FAINT), 2);
            n.setPadding(0, dp(3), 0, 0);
            c.addView(n);
        }
        return c;
    }

    private View item(JSONObject x) {
        LinearLayout r = Ui.col(a);
        r.setPadding(0, dp(4), 0, dp(3));
        String s = x.optString("status");
        int col = "due".equals(s) ? Ui.RED : "soon".equals(s) ? Ui.ORANGE : Ui.GREEN;
        LinearLayout line = Ui.row(a);
        line.addView(Ui.oneLine(Ui.text(a, x.optString("what"), 11, Ui.TEXT)), Ui.weightW(1));
        String left;
        if (!x.isNull("leftKm")) {
            int lk = x.optInt("leftKm");
            left = lk > 0 ? "tra " + String.format(Locale.ITALY, "%,d", lk) + " km" : "da fare";
        } else if (!x.isNull("leftDays")) {
            int ld = x.optInt("leftDays");
            left = ld > 0 ? "tra " + ld + " gg" : "da fare";
        } else left = "mai segnato";
        line.addView(Ui.bold(a, left, 10, col));
        r.addView(line);
        // barra di usura
        LinearLayout bar = Ui.row(a);
        bar.setBackground(Ui.round(Ui.SURFACE_2, dp(3)));
        int pct = Math.max(2, Math.min(100, x.optInt("pct")));
        View fill = new View(a);
        fill.setBackground(Ui.round(col, dp(3)));
        bar.addView(fill, new LinearLayout.LayoutParams(0, dp(5), pct));
        if (pct < 100) bar.addView(new View(a), new LinearLayout.LayoutParams(0, dp(5), 100 - pct));
        LinearLayout.LayoutParams bp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(5));
        bp.setMargins(0, dp(3), 0, 0);
        r.addView(bar, bp);
        if (x.optBoolean("done")) r.addView(Ui.oneLine(Ui.text(a, "ultimo: " + date(x.optString("lastDate")) + " a " + x.optInt("lastKm") + " km", 9, Ui.FAINT)));
        return r;
    }

    private static String date(String iso) {
        if (iso == null || iso.length() < 10) return "";
        return Integer.parseInt(iso.substring(8, 10)) + "/" + Integer.parseInt(iso.substring(5, 7)) + "/" + iso.substring(2, 4);
    }

    private static String join(String... p) {
        StringBuilder sb = new StringBuilder();
        for (String s : p) if (s != null && !s.isEmpty() && !s.equals("null")) { if (sb.length() > 0) sb.append(" · "); sb.append(s); }
        return sb.toString();
    }
}
