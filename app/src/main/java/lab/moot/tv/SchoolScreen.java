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
    private boolean monthMode;
    private JSONObject last;
    private java.util.List<Rss.Item> news;
    static final String[] GG = {"", "Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì"};

    public SchoolScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🏫 Scuola", "Menù della mensa · chiusure e ponti · 📚 Impara per Edo", Ui.GREEN));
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
            last = o != null ? o.optJSONObject("school") : null;
            render(last);
        });
        Backend.api("/api/news?topic=" + Net.enc("Scuola"), 30 * 60_000, (o, saved) -> { news = NewsScreen.fromJson(o); if (last != null) render(last); });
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
        // scelta: settimana o mese intero
        LinearLayout tabs = Ui.row(a);
        android.widget.TextView tw = Ui.chip(a, (monthMode ? "" : "● ") + "🍽 Oggi e settimana", v -> { monthMode = false; render(last); });
        android.widget.TextView tm = Ui.chip(a, (monthMode ? "● " : "") + "📅 Tutto il mese e cosa mangia", v -> { monthMode = true; render(last); });
        tabs.addView(tw);
        tabs.addView(Ui.space(a, 8, 1));
        tabs.addView(tm);
        tabs.addView(Ui.space(a, 8, 1));
        tabs.addView(Ui.chip(a, "📚 Impara (bandiere, numeri…)", v -> a.open(new StudyScreen(a))));
        left.addView(tabs);
        first = monthMode ? tm : tw;
        left.addView(Ui.space(a, 1, 8));
        if (monthMode) { renderMonth(s); return; }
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
        addNews();
    }

    private void addNews() {
        right.addView(SportViews.section(a, "📰 Notizie sulla scuola"));
        if (news == null) { right.addView(Ui.text(a, "Carico…", 11, Ui.MUTED)); return; }
        if (news.isEmpty()) { right.addView(Ui.text(a, "Niente di nuovo", 11, Ui.MUTED)); return; }
        for (int i = 0; i < Math.min(6, news.size()); i++) {
            Rss.Item it = news.get(i);
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(10), dp(6), dp(10), dp(6));
            Ui.focusable(r, 10, Ui.SURFACE);
            r.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
            r.addView(Ui.oneLine(Ui.text(a, it.source, 10, Ui.MUTED)));
            r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            right.addView(r);
            right.addView(Ui.space(a, 1, 4));
        }
    }

    private void renderMonth(JSONObject s) {
        JSONObject m = s.optJSONObject("month");
        if (m == null) return;
        JSONArray days = m.optJSONArray("days");
        String today = s.optJSONObject("today") != null ? s.optJSONObject("today").optString("date") : "";
        left.addView(SportViews.section(a, "📅 Il mese · " + m.optInt("schoolDays") + " giorni di mensa"));
        for (int i = 0; days != null && i < days.length(); i++) {
            JSONObject x = days.optJSONObject(i);
            JSONObject mm = x.optJSONObject("menu");
            if (mm == null && x.optString("why").isEmpty()) continue;
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(10), dp(4), dp(10), dp(4));
            Ui.focusable(r, 10, x.optString("date").equals(today) ? 0xFF1E3A28 : Ui.SURFACE);
            r.addView(Ui.bold(a, it(x.optString("date")), 12, Ui.MUTED), new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
            String txt = mm != null ? mm.optString("p") + (mm.optString("s").isEmpty() ? "" : "  ·  " + mm.optString("s")) + "  ·  " + mm.optString("c") : "🏖 " + x.optString("why");
            r.addView(Ui.oneLine(Ui.text(a, txt, 12, mm != null ? Ui.TEXT : Ui.YELLOW)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            left.addView(r);
            left.addView(Ui.space(a, 1, 3));
        }
        right.addView(SportViews.section(a, "📊 Cosa mangia questo mese"));
        JSONObject c = m.optJSONObject("count");
        if (c == null) return;
        java.util.Iterator<String> it = c.keys();
        while (it.hasNext()) {
            String g = it.next();
            JSONArray items = c.optJSONArray(g);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONArray x = items.optJSONArray(i);
                if (i > 0) sb.append("  ·  ");
                sb.append(x.optString(0)).append(" ").append(x.optInt(1));
            }
            LinearLayout box = Ui.panel(a);
            box.setPadding(dp(12), dp(6), dp(12), dp(6));
            box.addView(Ui.bold(a, g, 13, Ui.TEXT));
            box.addView(Ui.text(a, sb.toString(), 12, Ui.MUTED));
            right.addView(box);
            right.addView(Ui.space(a, 1, 6));
        }
        right.addView(Ui.text(a, "Numero di giorni in cui compare nel menù del mese.", 10, Ui.MUTED));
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
