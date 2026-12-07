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

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** F1, MotoGP e tennis: classifica generale a sinistra, prossime gare/tornei (dove e quando) a destra. */
public class RacingScreen extends Screen {

    private static final String[][] TABS = {{"f1", "🏎 Formula 1"}, {"motogp", "🏍 MotoGP"}, {"atp", "🎾 Tennis ATP"}, {"wta", "🎾 Tennis WTA"}};
    private String tab;
    private JSONObject data;
    private LinearLayout left, right;
    private final java.util.List<TextView> chips = new java.util.ArrayList<>();
    private long loadedAt;
    private View first;

    public RacingScreen(MainActivity a, String tab) { super(a); this.tab = tab; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        boolean tennis = tab.equals("atp") || tab.equals("wta");
        main.addView(header(tennis ? "🎾 Tennis" : "🏎 F1 e MotoGP", tennis ? "Classifiche ATP e WTA · tornei in corso e prossimi, dove vederli" : "Classifiche piloti e squadre · prossime gare, dove e quando", Ui.RED));
        LinearLayout bar = Ui.row(a);
        for (String[] t : TABS) {
            boolean isT = t[0].equals("atp") || t[0].equals("wta");
            if (isT != tennis) continue; // il tennis ha la sua pagina
            TextView c = Ui.chip(a, t[1], v -> { tab = t[0]; paint(); render(); });
            c.setTag(t[0]);
            chips.add(c);
            bar.addView(c);
            bar.addView(Ui.space(a, 8, 1));
        }
        main.addView(bar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView s1 = new ScrollView(a);
        s1.setFocusable(false);
        left = Ui.col(a);
        s1.addView(left);
        ScrollView s2 = new ScrollView(a);
        s2.setFocusable(false);
        right = Ui.col(a);
        s2.addView(right);
        cols.addView(s1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(s2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico classifiche e calendari…"));
        paint();
        return root;
    }

    private void paint() {
        for (TextView c : chips) {
            boolean on = tab.equals(c.getTag());
            c.setTextColor(on ? 0xFF000000 : Ui.TEXT);
            Ui.focusable(c, 18, on ? Ui.RED : Ui.SURFACE_2);
            if (on) first = c;
        }
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 15 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/sports", 30 * 60_000, (o, saved) -> {
            if (o == null) return;
            data = o;
            setUpdated(o.optLong("at", saved), true);
            render();
        });
    }

    private void render() {
        if (data == null) return;
        left.removeAllViews();
        right.removeAllViews();
        switch (tab) {
            case "f1": {
                JSONObject f = data.optJSONObject("f1");
                if (f == null) break;
                left.addView(SportViews.section(a, "Piloti " + f.optString("season")));
                table(left, f.optJSONArray("drivers"), true);
                right.addView(SportViews.section(a, "Costruttori"));
                table(right, f.optJSONArray("teams"), false);
                right.addView(SportViews.section(a, "📅 Prossimi GP" + (f.optString("calendarNote").isEmpty() ? "" : " · " + f.optString("calendarNote"))));
                right.addView(Ui.text(a, "📺 In Italia: Sky Sport F1 e NOW (tutte in diretta) · TV8 in chiaro (alcune in diretta, le altre in differita)", 11, Ui.MUTED));
                races(right, f.optJSONArray("races"));
                break;
            }
            case "motogp": {
                JSONObject m = data.optJSONObject("motogp");
                if (m == null) break;
                left.addView(SportViews.section(a, "Classifica piloti MotoGP " + m.optString("season")));
                table(left, m.optJSONArray("riders"), true);
                right.addView(SportViews.section(a, "📅 Prossimi GP"));
                right.addView(Ui.text(a, "📺 In Italia: Sky Sport MotoGP e NOW (tutte in diretta) · TV8 in chiaro (in differita, alcune in diretta)", 11, Ui.MUTED));
                races(right, m.optJSONArray("races"));
                break;
            }
            default: {
                JSONObject t = data.optJSONObject("tennis");
                JSONObject tour = t != null ? t.optJSONObject(tab) : null;
                if (tour == null) break;
                left.addView(SportViews.section(a, "Classifica " + tab.toUpperCase(Locale.ROOT) + (tour.optString("update").isEmpty() ? "" : " · " + day(tour.optString("update")))));
                JSONArray r = tour.optJSONArray("ranks");
                for (int i = 0; r != null && i < r.length(); i++) {
                    JSONObject x = r.optJSONObject(i);
                    int prev = x.optInt("prev"), pos = x.optInt("pos");
                    String mv = prev <= 0 || prev == pos ? "=" : prev > pos ? "▲" + (prev - pos) : "▼" + (pos - prev);
                    rowT(left, pos, x.optString("name"), x.optString("flag"), String.format(Locale.ITALY, "%,d", x.optInt("pts")), mv, mv.startsWith("▲") ? Ui.GREEN : mv.startsWith("▼") ? Ui.RED : Ui.FAINT);
                }
                right.addView(SportViews.section(a, "🏆 Tornei in corso e prossimi"));
                right.addView(Ui.text(a, "📺 In Italia: Sky Sport Tennis e NOW (ATP, WTA, Wimbledon) · Australian Open e Roland Garros su Eurosport, Discovery+ e HBO Max · Coppa Davis anche in chiaro", 11, Ui.MUTED));
                JSONArray ev = tour.optJSONArray("events");
                if (ev == null || ev.length() == 0) right.addView(Ui.text(a, "Nessun torneo in calendario in questi giorni (pausa di fine stagione)", 11, Ui.FAINT));
                for (int i = 0; ev != null && i < ev.length(); i++) {
                    JSONObject e = ev.optJSONObject(i);
                    LinearLayout c = Ui.col(a);
                    c.setPadding(dp(8), dp(5), dp(8), dp(5));
                    Ui.focusable(c, 8, Ui.SURFACE);
                    c.addView(Ui.oneLine(Ui.bold(a, (e.optBoolean("major") ? "★ " : "") + e.optString("name"), 12, Ui.TEXT)));
                    c.addView(Ui.oneLine(Ui.text(a, day(e.optString("date")) + (e.optString("end").isEmpty() ? "" : " → " + day(e.optString("end"))) + (e.optString("place").isEmpty() ? "" : " · " + e.optString("place")), 10, Ui.MUTED)));
                    right.addView(c);
                    right.addView(Ui.space(a, 1, 4));
                }
            }
        }
        if (left.getChildCount() == 0) left.addView(empty("Dati non disponibili ora"));
    }

    private void table(LinearLayout p, JSONArray list, boolean persons) {
        if (list == null || list.length() == 0) { p.addView(Ui.text(a, "Classifica non disponibile", 11, Ui.FAINT)); return; }
        for (int i = 0; i < list.length(); i++) {
            JSONObject x = list.optJSONObject(i);
            rowT(p, x.optInt("pos", i + 1), x.optString("name") + (persons && !x.optString("team").isEmpty() ? "  ·  " + x.optString("team") : ""), x.optString("flag"), String.valueOf(Math.round(x.optDouble("pts"))), "pt", Ui.FAINT);
        }
    }

    private void rowT(LinearLayout p, int pos, String name, String flag, String pts, String extra, int extraColor) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(8), dp(3), dp(8), dp(3));
        Ui.focusable(r, 6, Ui.SURFACE);
        r.addView(Ui.bold(a, String.valueOf(pos), 12, pos <= 3 ? Ui.ACCENT : Ui.MUTED), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.text(a, UtmbScreen.flag(flag), 12, Ui.TEXT), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.oneLine(Ui.bold(a, name, 12, Ui.TEXT)), Ui.weightW(1));
        r.addView(Ui.bold(a, pts, 12, Ui.TEXT));
        r.addView(Ui.text(a, "  " + extra, 10, extraColor), new LinearLayout.LayoutParams(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT));
        p.addView(r);
        p.addView(Ui.space(a, 1, 3));
    }

    private void races(LinearLayout p, JSONArray list) {
        if (list == null || list.length() == 0) { p.addView(Ui.text(a, "Calendario non ancora pubblicato", 11, Ui.FAINT)); return; }
        for (int i = 0; i < list.length(); i++) {
            JSONObject x = list.optJSONObject(i);
            LinearLayout c = Ui.row(a);
            c.setPadding(dp(8), dp(4), dp(8), dp(4));
            Ui.focusable(c, 8, i == 0 ? 0xFF2A1A1C : Ui.SURFACE);
            c.addView(Ui.bold(a, day(x.optString("date")), 11, i == 0 ? Ui.RED : Ui.ACCENT), new LinearLayout.LayoutParams(dp(74), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 12, Ui.TEXT)));
            String where = (x.optString("place") + (x.optString("country").isEmpty() ? "" : " · " + x.optString("country"))).replaceAll("^ · ", "");
            if (!where.trim().isEmpty()) t.addView(Ui.oneLine(Ui.text(a, where, 10, Ui.MUTED)));
            c.addView(t, Ui.weightW(1));
            p.addView(c);
            p.addView(Ui.space(a, 1, 3));
        }
    }

    private static String day(String iso) {
        if (iso == null || iso.length() < 10) return iso == null ? "" : iso;
        try {
            Calendar c = Calendar.getInstance();
            c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(iso.substring(0, 10)));
            return Espn.date(c);
        } catch (Exception e) { return iso.substring(0, 10); }
    }
}
