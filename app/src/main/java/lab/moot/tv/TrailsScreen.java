package lab.moot.tv;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 🏃 Calendario gare (The Singletracks): tutte le gare di trail raccolte, per giorno.
 * UTMB World Series in azzurro, gare in Veneto in grassetto, 📺 in diretta in cima, maratone Majors in oro.
 * OK su una gara: scheda grande con il QR del sito (e della diretta).
 */
public class TrailsScreen extends Screen {

    static final int UTMB = 0xFF3BA3FF, MAJOR = 0xFFF5C542, LIVE = 0xFFFF4D4D, ACC = 0xFF2ECC71;
    private JSONObject data;
    private LinearLayout chips, list;
    private String filter = "all";
    private View first;
    private long loadedAt;

    public TrailsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🏃 Calendario gare", "Trail di tutto il mondo · azzurro = UTMB World Series · grassetto = Veneto · 📺 in diretta", ACC));
        chips = Ui.row(a);
        chips.setPadding(0, 0, 0, dp(8));
        main.addView(chips);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        list = Ui.col(a);
        sv.addView(list);
        main.addView(sv, Ui.weightV(1));
        list.addView(Ui.text(a, "Carico le gare…", 16, Ui.MUTED));
        renderChips();
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/trails", 30 * 60_000L, (o, saved) -> {
            if (o == null) { if (data == null) { list.removeAllViews(); list.addView(Ui.text(a, "Calendario non disponibile ora.", 16, Ui.MUTED)); } return; }
            data = o;
            renderChips();
            render();
        });
    }

    private void renderChips() {
        chips.removeAllViews();
        int nLive = data != null && data.optJSONArray("live") != null ? data.optJSONArray("live").length() : 0;
        String[][] F = {{"all", "Tutte"}, {"live", "📺 In diretta" + (nLive > 0 ? " (" + nLive + ")" : "")}, {"utmb", "⭐ UTMB"}, {"veneto", "🟢 Veneto"}, {"italia", "🇮🇹 Italia"}, {"majors", "🏅 Majors"}};
        first = null;
        for (String[] f : F) {
            TextView c = Ui.chip(a, (f[0].equals(filter) ? "✓ " : "") + f[1], v -> { filter = f[0]; renderChips(); render(); });
            if (f[0].equals(filter)) { c.setTextColor(0xFF000000); Ui.focusable(c, 18, f[0].equals("live") ? LIVE : ACC); first = c; }
            chips.addView(c);
            chips.addView(Ui.space(a, 6, 1));
            if (first == null) first = c;
        }
    }

    private boolean keep(JSONObject r) {
        switch (filter) {
            case "live": return r.optBoolean("live");
            case "utmb": return r.optBoolean("utmb");
            case "veneto": return r.optBoolean("veneto");
            case "italia": return "Italia".equalsIgnoreCase(r.optString("country", "Italia")) && !"marathon".equals(r.optString("type"));
            case "majors": return "marathon".equals(r.optString("type"));
            default: return true;
        }
    }

    static String day(String iso) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.ITALY).parse(iso);
            return new SimpleDateFormat("EEEE d MMMM", Locale.ITALY).format(d);
        } catch (Exception e) { return iso; }
    }

    private void render() {
        list.removeAllViews();
        JSONArray it = data != null ? data.optJSONArray("items") : null;
        if (it == null || it.length() == 0) { list.addView(Ui.text(a, "Nessuna gara in calendario.", 16, Ui.MUTED)); return; }
        // 📺 in diretta sempre in cima (tranne nel filtro Majors)
        JSONArray live = data.optJSONArray("live");
        if (!"majors".equals(filter) && live != null && live.length() > 0 && !"live".equals(filter)) {
            list.addView(SportViews.section(a, "📺 In diretta adesso"));
            for (int i = 0; i < live.length(); i++) list.addView(row(live.optJSONObject(i)));
        }
        String lastDay = "";
        int shown = 0;
        for (int i = 0; i < it.length() && shown < 250; i++) {
            JSONObject r = it.optJSONObject(i);
            if (!keep(r)) continue;
            String d = r.optString("from");
            if (!d.equals(lastDay)) {
                lastDay = d;
                int days = r.optInt("days");
                list.addView(SportViews.section(a, day(d) + (days == 0 ? "  · oggi" : days == 1 ? "  · domani" : days > 1 && days < 8 ? "  · tra " + days + " giorni" : days < 0 ? "  · in corso" : "")));
            }
            list.addView(row(r));
            shown++;
        }
        if (shown == 0) list.addView(Ui.text(a, "Nessuna gara con questo filtro.", 16, Ui.MUTED));
        String at = data.optString("at", "");
        TextView foot = Ui.text(a, "Aggiornato " + (at.isEmpty() ? "–" : at.replace("T", " ").substring(0, Math.min(16, at.length()))) + " · fonti: UTMB, gotrail.run, ITRA, siti delle gare", 11, Ui.FAINT);
        foot.setPadding(0, dp(12), 0, dp(20));
        list.addView(foot);
    }

    private View row(JSONObject r) {
        boolean utmb = r.optBoolean("utmb"), major = r.optBoolean("major"), ven = r.optBoolean("veneto"), lv = r.optBoolean("live"), mar = "marathon".equals(r.optString("type"));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.focusable(row, 12, utmb ? 0xFF14263A : mar ? 0xFF2A2412 : Ui.SURFACE);
        View bar = new View(a);
        bar.setBackground(Ui.round(lv ? LIVE : utmb ? UTMB : mar ? MAJOR : ven ? ACC : 0xFF3A414C, dp(3)));
        row.addView(bar, new LinearLayout.LayoutParams(dp(6), dp(40)));
        row.addView(Ui.space(a, 10, 1));
        LinearLayout t = Ui.col(a);
        String badge = (lv ? "📺 LIVE  " : "") + (utmb ? (major ? "⭐ UTMB Major  " : "⭐ UTMB  ") : "") + (mar ? "🏅 Major  " : "");
        TextView name = Ui.oneLine(ven ? Ui.bold(a, badge + r.optString("name"), 17, utmb ? UTMB : Ui.TEXT) : Ui.text(a, badge + r.optString("name"), 17, utmb ? UTMB : mar ? MAJOR : Ui.TEXT));
        if (ven) name.setTypeface(Typeface.DEFAULT_BOLD);
        t.addView(name);
        String to = r.optString("to"), from = r.optString("from");
        String where = r.optString("town") + (r.optString("country").isEmpty() || "Italia".equals(r.optString("country")) ? (r.optString("region").isEmpty() ? "" : " (" + r.optString("region") + ")") : " · " + r.optString("country"));
        t.addView(Ui.oneLine(Ui.text(a, where + (r.optString("km").isEmpty() ? "" : "  ·  " + r.optString("km")) + (!to.equals(from) ? "  ·  fino a " + day(to) : ""), 13, Ui.MUTED)));
        row.addView(t, Ui.weightW(1));
        row.setOnClickListener(v -> open(r));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(6));
        row.setLayoutParams(lp);
        return row;
    }

    private void open(JSONObject r) {
        String from = r.optString("from"), to = r.optString("to");
        String when = day(from) + (to.equals(from) ? "" : " → " + day(to));
        String tags = (r.optBoolean("utmb") ? "⭐ UTMB World Series" + (r.optBoolean("major") ? " · Major (Running Stones doppie)" : "") + "\n" : "")
                + ("marathon".equals(r.optString("type")) ? "🏅 Abbott World Marathon Majors\n" : "")
                + (r.optBoolean("veneto") ? "🟢 In Veneto\n" : "") + (r.optBoolean("lessinia") ? "⛰ In Lessinia (avviso su Telegram)\n" : "") + (r.optBoolean("verona") ? "🏙 A Verona (avviso su Telegram)\n" : "");
        String live = r.optString("liveUrl");
        a.open(new BigTextScreen(a, r.optString("name"), when, new String[][]{
                {"📍 Dove", r.optString("town") + (r.optString("region").isEmpty() ? "" : ", " + r.optString("region")) + (r.optString("country").isEmpty() ? "" : " · " + r.optString("country"))},
                {"📏 Distanze", r.optString("km")},
                {"🏷", tags.trim()},
                {"📝", r.optString("note")},
                {"🔗 Sito", r.optString("url")},
                {"📺 Diretta", live}}, !live.isEmpty() && r.optBoolean("live") ? live : r.optString("url")));
    }
}
