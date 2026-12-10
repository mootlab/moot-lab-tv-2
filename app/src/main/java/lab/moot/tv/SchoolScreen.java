package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Scuola: cosa si mangia oggi e il prossimo giorno, il menù della settimana, chiusure e ponti.
 * I dati arrivano da /api/calendar ("school"); si aggiornano mandando al bot la foto del menù o del calendario.
 */
public class SchoolScreen extends Screen {

    private LinearLayout left, right;
    private long loadedAt;
    private View first;
    static final String[] GG = {"", "Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì"};

    public SchoolScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Scuola", "Menù della mensa · chiusure e ponti", Ui.GREEN));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView sl = new ScrollView(a);
        sl.setFocusable(false);
        left = Ui.col(a);
        sl.addView(left);
        cols.addView(sl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 14, 1));
        ScrollView sr = new ScrollView(a);
        sr.setFocusable(false);
        right = Ui.col(a);
        sr.addView(right);
        cols.addView(sr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico la scuola…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/calendar", 5 * 60_000, (o, saved) -> {
            setUpdated(saved, o != null);
            render(o != null ? o.optJSONObject("school") : null);
        });
    }

    static String it(String d) { return d != null && d.length() == 10 ? Integer.parseInt(d.substring(8)) + "/" + Integer.parseInt(d.substring(5, 7)) : ""; }

    private LinearLayout dayCard(String title, JSONObject x, int accent) {
        LinearLayout c = Ui.panel(a);
        c.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(c, 14, Ui.SURFACE);
        if (first == null) first = c;
        c.addView(Ui.bold(a, title + "  ·  " + it(x.optString("date")), 13, accent));
        JSONObject m = x.optJSONObject("menu");
        if (m != null) {
            c.addView(Ui.bold(a, "🍝  " + m.optString("p"), 20, Ui.TEXT));
            if (!m.optString("s").isEmpty()) c.addView(Ui.text(a, "🍗  " + m.optString("s"), 16, Ui.TEXT));
            if (!m.optString("c").isEmpty()) c.addView(Ui.text(a, "🥗  " + m.optString("c"), 13, Ui.MUTED));
        } else {
            String why = x.optString("why");
            c.addView(Ui.bold(a, "🏖  Scuola chiusa" + (why.isEmpty() ? "" : ": " + why), 18, Ui.YELLOW));
        }
        return c;
    }

    private void render(JSONObject s) {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        if (s == null) {
            left.addView(empty("Manda al bot Telegram la foto del menù (didascalia \"menu\") e del calendario scolastico (didascalia \"scuola\")."));
            return;
        }
        JSONObject today = s.optJSONObject("today"), next = s.optJSONObject("next");
        String hours = s.optString("hours");
        left.addView(Ui.bold(a, "🏫  " + s.optString("who") + (hours.isEmpty() ? "" : "  ·  " + hours) + "  ·  menù settimana " + s.optInt("menuWeek") + " di " + s.optInt("weeks"), 15, Ui.TEXT));
        left.addView(Ui.space(a, 1, 8));
        if (today != null) left.addView(dayCard("OGGI", today, Ui.GREEN));
        left.addView(Ui.space(a, 1, 10));
        if (next != null) left.addView(dayCard("PROSSIMO GIORNO DI SCUOLA", next, Ui.BLUE));
        left.addView(Ui.space(a, 1, 12));
        week(left, s.optJSONArray("week"), "Questa settimana", today != null ? today.optString("date") : "");
        week(left, s.optJSONArray("nextWeek"), "Settimana prossima", "");

        right.addView(SportViews.section(a, "🏖 Chiusure, ponti e vacanze"));
        JSONArray up = s.optJSONArray("upcoming");
        long now = System.currentTimeMillis();
        for (int i = 0; up != null && i < up.length(); i++) {
            JSONObject u = up.optJSONObject(i);
            String from = u.optString("from"), to = u.optString("to");
            long days = 0;
            try { days = Math.round((new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ITALY).parse(from).getTime() - now) / 86400000.0); } catch (Exception ignored) { }
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(r, 12, Ui.SURFACE);
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, (u.optBoolean("closed") ? "🏖  " : "📌  ") + u.optString("name"), 14, Ui.TEXT)));
            t.addView(Ui.oneLine(Ui.text(a, it(from) + (to.equals(from) ? "" : " → " + it(to)), 11, Ui.MUTED)));
            r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            r.addView(Ui.bold(a, days <= 0 ? "ora" : "tra " + days + " gg", 13, days <= 7 ? Ui.YELLOW : Ui.MUTED));
            right.addView(r);
            right.addView(Ui.space(a, 1, 6));
        }
        right.addView(Ui.text(a, "\nNuovo menù o calendario? Mandane la foto al bot: si aggiorna qui e sul pannello da solo.", 11, Ui.MUTED));
    }

    private void week(LinearLayout into, JSONArray w, String title, String today) {
        if (w == null) return;
        into.addView(SportViews.section(a, "🍽 " + title));
        for (int i = 0; i < w.length(); i++) {
            JSONObject x = w.optJSONObject(i);
            JSONObject m = x.optJSONObject("menu");
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(12), dp(6), dp(12), dp(6));
            Ui.focusable(r, 10, x.optString("date").equals(today) ? 0xFF1E3A28 : Ui.SURFACE);
            r.addView(Ui.bold(a, GG[i + 1] + " " + it(x.optString("date")), 13, Ui.MUTED), new LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT));
            String txt = m != null ? m.optString("p") + (m.optString("s").isEmpty() ? "" : "  ·  " + m.optString("s")) : "🏖 " + (x.optString("why").isEmpty() ? "chiusa" : x.optString("why"));
            r.addView(Ui.oneLine(Ui.text(a, txt, 13, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            into.addView(r);
            into.addView(Ui.space(a, 1, 4));
        }
        into.addView(Ui.space(a, 1, 8));
    }
}
