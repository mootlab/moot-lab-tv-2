package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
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
        main.addView(header("🔧 Il mio garage", "La bici al centro, intorno la manutenzione · i km arrivano da Strava", BLUE));
        list = Ui.col(a);
        main.addView(list, Ui.weightV(1));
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
        if (sel >= g.length()) sel = 0;
        if (g.length() > 1) {
            LinearLayout chips = Ui.row(a);
            for (int i = 0; i < g.length(); i++) {
                final int k = i;
                TextView t = Ui.chip(a, "🚲 " + g.optJSONObject(i).optString("name"), v -> { sel = k; loadedAt = 0; refresh(); });
                t.setTextColor(i == sel ? Ui.ACCENT : Ui.TEXT);
                chips.addView(t);
                chips.addView(Ui.space(a, 8, 1));
            }
            list.addView(chips);
            list.addView(Ui.space(a, 1, 6));
        }
        list.addView(workshop(g.optJSONObject(sel)), Ui.weightV(1));
    }

    private int sel;

    private static final String[][] ICONS = {{"lube", "🛢"}, {"pads", "🛑"}, {"chain", "⛓"}, {"tyres", "🛞"}, {"sealant", "💧"}, {"service", "🔧"},
            {"cassette", "⚙️"}, {"cables", "🔌"}, {"bolts", "🔩"}, {"fit", "📐"}};

    private static String icon(String k) { for (String[] x : ICONS) if (x[0].equals(k)) return x[1]; return "•"; }

    private static int color(JSONObject x) {
        String s = x.optString("status");
        return !x.optBoolean("done") && x.isNull("leftKm") ? Ui.FAINT : "due".equals(s) ? Ui.RED : "soon".equals(s) ? Ui.ORANGE : Ui.GREEN;
    }

    /** La bici disegnata al centro e le celle della manutenzione tutto intorno. */
    private View workshop(JSONObject b) {
        LinearLayout box = Ui.col(a);
        JSONArray items = b.optJSONArray("items");
        // ordine fisso delle celle: a sinistra trasmissione e ruote, a destra freni, cavi e controlli
        String[] left = {"lube", "chain", "cassette", "tyres", "sealant"}, right = {"pads", "cables", "bolts", "service", "fit"};
        java.util.Map<String, JSONObject> by = new java.util.HashMap<>();
        for (int i = 0; items != null && i < items.length(); i++) by.put(items.optJSONObject(i).optString("k"), items.optJSONObject(i));

        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout lc = Ui.col(a), rc = Ui.col(a), mid = Ui.col(a);
        for (String k : left) if (by.containsKey(k)) lc.addView(cell(by.get(k)));
        for (String k : right) if (by.containsKey(k)) rc.addView(cell(by.get(k)));

        // centro: nome, modello, km, disegno, stato
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        mid.addView(Ui.bold(a, (b.optBoolean("dream") ? "✨ " : "🚲 ") + b.optString("name"), 22, Ui.TEXT));
        String sub = join(b.optString("model"), b.optString("type"), b.optString("year"), b.optString("size").isEmpty() ? "" : "taglia " + b.optString("size"));
        if (!sub.isEmpty()) mid.addView(Ui.text(a, sub, 12, Ui.MUTED));
        BikeView bike = new BikeView(a);
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject x = items.optJSONObject(i);
            if (x.optBoolean("done")) bike.setState(x.optString("k"), color(x));
        }
        mid.addView(bike, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout kp = Ui.row(a);
        kp.setGravity(Gravity.CENTER);
        kp.addView(Ui.light(a, String.format(Locale.ITALY, "%,d km", b.optInt("km")), 30, Ui.ACCENT));
        String since = b.optString("since");
        kp.addView(Ui.text(a, "   " + (b.optBoolean("linked") ? "da Strava" : "km a mano + uscite") + (since.length() >= 10 ? " · in garage dal " + date(since) : ""), 11, Ui.FAINT));
        mid.addView(kp);
        int due = b.optInt("due"), soon = b.optInt("soon");
        mid.addView(Ui.bold(a, b.optBoolean("dream") ? "Bici dei sogni: il garage è pronto per quando arriva" : due > 0 ? "🔴 " + due + (due == 1 ? " lavoro da fare" : " lavori da fare") : soon > 0 ? "🟠 " + soon + " in arrivo" : "🟢 Tutto in ordine",
                13, b.optBoolean("dream") ? 0xFFE3B341 : due > 0 ? Ui.RED : soon > 0 ? Ui.ORANGE : Ui.GREEN));

        row.addView(lc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(Ui.space(a, 10, 1));
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.7f));
        row.addView(Ui.space(a, 10, 1));
        row.addView(rc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        box.addView(row, Ui.weightV(1));

        // sotto: ultimi lavori, note e QR per segnare i lavori dal telefono
        LinearLayout foot = Ui.row(a);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout info = Ui.col(a);
        JSONArray log = b.optJSONArray("log");
        StringBuilder sb = new StringBuilder("📒 Ultimi lavori: ");
        if (log == null || log.length() == 0) sb.append("nessuno ancora");
        for (int i = 0; log != null && i < Math.min(4, log.length()); i++) {
            JSONObject l = log.optJSONObject(i);
            if (i > 0) sb.append("  ·  ");
            sb.append(l.optString("what")).append(" (").append(date(l.optString("date"))).append(", ").append(l.optInt("km")).append(" km)");
        }
        info.addView(Ui.lines(Ui.text(a, sb.toString(), 11, Ui.MUTED), 2));
        if (!b.optString("notes").isEmpty()) info.addView(Ui.lines(Ui.text(a, "📝 " + b.optString("notes"), 11, Ui.FAINT), 2));
        foot.addView(info, Ui.weightW(1));
        foot.addView(Ui.text(a, "📱 Segna un lavoro\ndal telefono  ", 11, Ui.MUTED));
        ImageView qr = new ImageView(a);
        try { qr.setImageBitmap(Ui.qr(Config.WORKER_URL.replaceAll("/+$", "") + "/impostazioni/garage?key=" + Config.WORKER_KEY, dp(84))); } catch (Exception ignored) { }
        foot.addView(qr, new LinearLayout.LayoutParams(dp(84), dp(84)));
        foot.setPadding(dp(10), dp(6), dp(10), dp(6));
        Ui.focusable(foot, 12, Ui.SURFACE);
        box.addView(foot);
        return box;
    }

    /** Una cella della manutenzione: icona, nome, quanto manca, barra di usura, ultimo intervento. */
    private View cell(JSONObject x) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(7), dp(10), dp(7));
        Ui.focusable(c, 12, Ui.SURFACE);
        if (first == null) first = c;
        int col = color(x);
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.text(a, icon(x.optString("k")) + " ", 16, Ui.TEXT));
        top.addView(Ui.oneLine(Ui.bold(a, x.optString("what"), 12, Ui.TEXT)), Ui.weightW(1));
        c.addView(top);
        String left;
        if (!x.optBoolean("done") && x.isNull("leftKm")) left = x.optInt("everyDays") > 0 ? "ogni " + (x.optInt("everyDays") >= 365 ? (x.optInt("everyDays") / 365) + (x.optInt("everyDays") >= 730 ? " anni" : " anno") : x.optInt("everyDays") + " giorni") + " · da segnare" : "da segnare";
        else if (!x.isNull("leftKm")) { int lk = x.optInt("leftKm"); left = lk > 0 ? "tra " + String.format(Locale.ITALY, "%,d", lk) + " km" : "da fare ora"; }
        else { int ld = x.optInt("leftDays"); left = ld > 0 ? "tra " + ld + " giorni" : "da fare ora"; }
        String every = x.optInt("every") > 0 ? " · ogni " + String.format(Locale.ITALY, "%,d", x.optInt("every")) + " km" : "";
        c.addView(Ui.oneLine(Ui.bold(a, left + (x.optBoolean("done") ? "" : every), 11, col)));
        LinearLayout bar = Ui.row(a);
        bar.setBackground(Ui.round(Ui.SURFACE_2, dp(3)));
        int pct = Math.max(2, Math.min(100, x.optInt("pct")));
        View fill = new View(a);
        fill.setBackground(Ui.round(col, dp(3)));
        bar.addView(fill, new LinearLayout.LayoutParams(0, dp(5), pct));
        if (pct < 100) bar.addView(new View(a), new LinearLayout.LayoutParams(0, dp(5), 100 - pct));
        LinearLayout.LayoutParams bp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(5));
        bp.setMargins(0, dp(4), 0, dp(2));
        c.addView(bar, bp);
        c.addView(Ui.oneLine(Ui.text(a, x.optBoolean("done") ? "ultimo: " + date(x.optString("lastDate")) + " a " + x.optInt("lastKm") + " km" : "mai fatto", 9, Ui.FAINT)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));
        c.setLayoutParams(lp);
        return c;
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
