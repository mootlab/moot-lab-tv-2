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

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Partita in diretta: tabellone con stemmi, minuto, stadio e città, cronaca (gol, gialli, rossi, cambi)
 * e statistiche a barre. Durante la partita si aggiorna ogni 30 secondi.
 */
public class MatchScreen extends Screen {

    private final Espn.Match base;
    private ImageView homeLogo, awayLogo;
    private TextView homeName, awayName, homeForm, awayForm, score, minute, info, tv;
    private LinearLayout events, stats;
    private long loadedAt;
    private boolean live, done;

    public MatchScreen(MainActivity a, Espn.Match m) { super(a); this.base = m; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(Ui.or(base.league, "Partita"), "Si aggiorna da solo ogni 30 secondi durante la partita", Ui.ACCENT));

        // ---- tabellone
        LinearLayout board = Ui.row(a);
        board.setGravity(Gravity.CENTER);
        board.setPadding(dp(16), dp(12), dp(16), dp(12));
        board.setBackground(Ui.round(Ui.SURFACE, dp(18)));
        LinearLayout h = side(true);
        board.addView(h, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout mid = Ui.col(a);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        score = Ui.bold(a, "– : –", 56, Ui.TEXT);
        score.setGravity(Gravity.CENTER);
        minute = Ui.bold(a, "", 18, Ui.MUTED);
        minute.setGravity(Gravity.CENTER);
        mid.addView(score);
        mid.addView(minute);
        board.addView(mid, new LinearLayout.LayoutParams(dp(200), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout w = side(false);
        board.addView(w, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        main.addView(board);

        info = Ui.lines(Ui.text(a, "", 13, Ui.MUTED), 2);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, dp(8), 0, dp(2));
        main.addView(info);
        tv = Ui.oneLine(Ui.text(a, "", 12, Ui.FAINT));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(0, 0, 0, dp(8));
        main.addView(tv);

        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        events = Ui.panel(a);
        cols.addView(events, Ui.weight(1.2f));
        cols.addView(Ui.space(a, 12, 1));
        stats = Ui.panel(a);
        cols.addView(stats, Ui.weight(1));
        main.addView(cols, Ui.weightV(1));

        fill(base);
        return root;
    }

    private LinearLayout side(boolean home) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView logo = Ui.image(a, 58, 58);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // nome per intero: va a capo invece di tagliarsi, e si rimpicciolisce se è molto lungo
        TextView n = Ui.bold(a, "", 17, Ui.TEXT);
        n.setMaxLines(2);
        n.setIncludeFontPadding(true);
        n.setGravity(Gravity.CENTER);
        n.setPadding(dp(4), dp(6), dp(4), dp(2));
        TextView f = Ui.text(a, "", 12, Ui.MUTED);
        f.setGravity(Gravity.CENTER);
        f.setIncludeFontPadding(true);
        c.addView(logo);
        c.addView(n, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        c.addView(f, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (home) { homeLogo = logo; homeName = n; homeForm = f; } else { awayLogo = logo; awayName = n; awayForm = f; }
        return c;
    }

    private void fill(Espn.Match m) {
        Img.load(homeLogo, m.home.logo, 220);
        Img.load(awayLogo, m.away.logo, 220);
        setName(homeName, m.home.name.isEmpty() ? m.home.shortName : m.home.name);
        setName(awayName, m.away.name.isEmpty() ? m.away.shortName : m.away.name);
        live = m.live();
        done = m.done();
        if (m.live() || m.done()) score.setText(m.home.score + " : " + m.away.score);
        else score.setText(Espn.hour(m.time));
        if (m.live()) { minute.setText("● LIVE  " + m.detail); minute.setTextColor(Ui.RED); }
        else if (m.done()) { minute.setText("Finale"); minute.setTextColor(Ui.MUTED); }
        else { minute.setText(Espn.when(m.time)); minute.setTextColor(Ui.ACCENT); }
        String where = m.venue;
        info.setText((where.isEmpty() ? "" : "🏟  " + where + "   ·   ") + "Inizio " + Espn.when(m.time));
        String t = Espn.whereToWatch(m.leagueCode);
        tv.setText(t.isEmpty() ? "" : "📺  " + t);
    }

    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        long age = System.currentTimeMillis() - loadedAt;
        long nowT = System.currentTimeMillis();
        boolean soon = base.time > 0 && nowT >= base.time - 15 * 60_000L && nowT <= base.time + 3 * 3600_000L && !done;
        if (loadedAt != 0 && age < (live || soon ? 30_000 : 10 * 60_000)) return;
        loadedAt = System.currentTimeMillis();
        final String code = base.leagueCode;
        Net.POOL.execute(() -> {
            // tabellone del giorno: punteggio, minuto e dettagli (gol/cartellini)
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(base.time > 0 ? base.time : System.currentTimeMillis());
            String day = Espn.ymd(c);
            Espn.League l = Espn.league(code);
            String sb = Net.sync("sb-live-" + code + "-" + day, Espn.scoreboardUrl(l, day), null, 25_000);
            Espn.Match fresh = null;
            JSONArray details = null;
            try {
                JSONArray ev = new JSONObject(sb).optJSONArray("events");
                for (int i = 0; ev != null && i < ev.length(); i++) {
                    JSONObject e = ev.getJSONObject(i);
                    if (base.id.equals(e.optString("id"))) {
                        fresh = Espn.parseEvent(e);
                        JSONObject comp = e.getJSONArray("competitions").getJSONObject(0);
                        details = comp.optJSONArray("details");
                    }
                }
            } catch (Exception ignored) { }
            String sum = Net.sync("sum-" + base.id, Espn.summaryUrl(code, base.id), null, 25_000);
            JSONObject so = null;
            try { so = sum != null ? new JSONObject(sum) : null; } catch (Exception ignored) { }
            final Espn.Match fm = fresh;
            final JSONArray fd = details;
            final JSONObject fs = so;
            Net.MAIN.post(() -> {
                if (fm != null) { fm.league = base.league; fm.leagueCode = base.leagueCode; fill(fm); }
                renderVenue(fs);
                renderExtras(fs);
                renderEvents(fd, fs, fm != null ? fm : base);
                renderStats(fs);
                setUpdated(System.currentTimeMillis(), true);
            });
        });
    }

    private static void setName(TextView t, String name) {
        t.setText(name);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, name.length() > 24 ? 14 : name.length() > 16 ? 15 : 17);
    }

    /** Forma (ultime 5) e arbitro dal riepilogo ESPN, quando ci sono. */
    private void renderExtras(JSONObject s) {
        if (s == null) return;
        JSONArray l5 = s.optJSONArray("lastFiveGames");
        for (int i = 0; l5 != null && i < l5.length(); i++) {
            JSONObject t = l5.optJSONObject(i);
            String id = t.optJSONObject("team") != null ? t.optJSONObject("team").optString("id") : "";
            JSONArray ev = t.optJSONArray("events");
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("Ultime 5: ");
            for (int k = 0; ev != null && k < ev.length(); k++) {
                String r = ev.optJSONObject(k).optString("gameResult");
                String it = r.equals("W") ? "V" : r.equals("L") ? "P" : r.equals("D") ? "N" : r;
                int st = sb.length();
                sb.append(it).append(" ");
                sb.setSpan(new android.text.style.ForegroundColorSpan(r.equals("W") ? Ui.GREEN : r.equals("L") ? Ui.RED : Ui.MUTED), st, st + it.length(), 0);
            }
            if (ev == null || ev.length() == 0) continue;
            if (id.equals(base.home.id)) homeForm.setText(sb); else if (id.equals(base.away.id)) awayForm.setText(sb);
        }
        JSONObject gi = s.optJSONObject("gameInfo");
        JSONArray off = gi != null ? gi.optJSONArray("officials") : null;
        if (off != null && off.length() > 0) {
            String ref = off.optJSONObject(0).optString("displayName", off.optJSONObject(0).optString("fullName"));
            if (!ref.isEmpty() && !info.getText().toString().contains("Arbitro")) info.setText(info.getText() + "   ·   🧑‍⚖️ Arbitro " + ref);
        }
    }

    private void renderVenue(JSONObject s) {
        if (s == null) return;
        JSONObject gi = s.optJSONObject("gameInfo");
        JSONObject v = gi != null ? gi.optJSONObject("venue") : null;
        if (v == null) return;
        JSONObject ad = v.optJSONObject("address");
        String city = ad != null ? ad.optString("city", "") : "";
        String att = gi.optInt("attendance", 0) > 0 ? "   ·   👥 " + String.format(Locale.ITALY, "%,d", gi.optInt("attendance")) + " spettatori" : "";
        info.setText("🏟  " + v.optString("fullName") + (city.isEmpty() ? "" : ", " + city) + "   ·   Inizio " + Espn.when(base.time) + att);
    }

    /** Cronaca: preferisce keyEvents del riepilogo, altrimenti i "details" del tabellone. */
    private void renderEvents(JSONArray details, JSONObject s, Espn.Match m) {
        events.removeAllViews();
        events.addView(SportViews.section(a, "Cronaca"));
        List<String[]> rows = new ArrayList<>(); // minuto, icona, testo, lato (h/a)
        JSONArray ke = s != null ? s.optJSONArray("keyEvents") : null;
        if (ke != null && ke.length() > 0) {
            for (int i = 0; i < ke.length(); i++) {
                JSONObject e = ke.optJSONObject(i);
                if (e == null) continue;
                String type = e.optJSONObject("type") != null ? e.optJSONObject("type").optString("text", "") : "";
                String icon = icon(type);
                if (icon == null) continue;
                String min = e.optJSONObject("clock") != null ? e.optJSONObject("clock").optString("displayValue", "") : "";
                String who = "";
                JSONArray parts = e.optJSONArray("participants");
                if (parts != null && parts.length() > 0) {
                    JSONObject at = parts.optJSONObject(0).optJSONObject("athlete");
                    if (at != null) who = at.optString("displayName");
                    if (type.toLowerCase(Locale.ROOT).contains("substitution") && parts.length() > 1) {
                        JSONObject out = parts.optJSONObject(1).optJSONObject("athlete");
                        if (out != null) who = "↑ " + who + "  ↓ " + out.optString("displayName");
                    }
                }
                if (who.isEmpty()) who = e.optString("shortText", e.optString("text", type));
                String teamId = e.optJSONObject("team") != null ? e.optJSONObject("team").optString("id") : "";
                rows.add(new String[]{min, icon, who, teamId.equals(m.away.id) ? "a" : "h"});
            }
        } else if (details != null) {
            for (int i = 0; i < details.length(); i++) {
                JSONObject e = details.optJSONObject(i);
                if (e == null) continue;
                String type = e.optJSONObject("type") != null ? e.optJSONObject("type").optString("text", "") : "";
                if (e.optBoolean("redCard")) type = "Red Card";
                else if (e.optBoolean("yellowCard")) type = "Yellow Card";
                else if (e.optBoolean("scoringPlay")) type = "Goal";
                String icon = icon(type);
                if (icon == null) continue;
                String min = e.optJSONObject("clock") != null ? e.optJSONObject("clock").optString("displayValue", "") : "";
                String who = "";
                JSONArray ath = e.optJSONArray("athletesInvolved");
                if (ath != null && ath.length() > 0) who = ath.optJSONObject(0).optString("displayName");
                if (e.optBoolean("penaltyKick")) who += " (rigore)";
                if (e.optBoolean("ownGoal")) who += " (autogol)";
                String teamId = e.optJSONObject("team") != null ? e.optJSONObject("team").optString("id") : "";
                rows.add(new String[]{min, icon, who, teamId.equals(m.away.id) ? "a" : "h"});
            }
        }
        if (rows.isEmpty()) {
            events.addView(empty(m.live() || m.done() ? "Nessun gol o cartellino per ora" : "La cronaca comparirà al calcio d'inizio"));
            return;
        }
        // per ogni gol: squadra e risultato dopo il gol (es. "CRE · 0-1"), così si capisce chi ha segnato
        String hA = m.home.abbr.isEmpty() ? m.home.shortName : m.home.abbr, aA = m.away.abbr.isEmpty() ? m.away.shortName : m.away.abbr;
        int gh = 0, ga = 0;
        for (String[] r : rows) {
            boolean away = r[3].equals("a");
            String team = away ? aA : hA;
            if (r[1].equals("⚽")) {
                if (away) ga++; else gh++;
                r[2] = r[2] + "  ·  " + team + "  " + gh + "-" + ga;
            } else r[2] = r[2] + "  ·  " + team;
        }
        // più recenti in alto, al massimo 12
        int shown = 0;
        for (int i = rows.size() - 1; i >= 0 && shown < 12; i--, shown++) {
            String[] r = rows.get(i);
            LinearLayout row = Ui.row(a);
            row.setPadding(dp(4), dp(3), dp(4), dp(3));
            boolean away = r[3].equals("a");
            TextView min = Ui.bold(a, r[0], 12, Ui.ACCENT);
            min.setGravity(Gravity.CENTER);
            TextView ic = Ui.text(a, r[1], 15, Ui.TEXT);
            TextView who = Ui.oneLine(Ui.text(a, r[2], 13, Ui.TEXT));
            who.setGravity(away ? Gravity.END : Gravity.START);
            if (!away) {
                row.addView(min, new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
                row.addView(ic);
                row.addView(Ui.space(a, 8, 1));
                row.addView(who, Ui.weightW(1));
            } else {
                row.addView(who, Ui.weightW(1));
                row.addView(Ui.space(a, 8, 1));
                row.addView(ic);
                row.addView(min, new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            events.addView(row);
        }
    }

    private static String icon(String type) {
        String t = type.toLowerCase(Locale.ROOT);
        if (t.contains("own goal")) return "⚽";
        if (t.contains("goal") || t.contains("gol") || t.contains("penalty - scored")) return "⚽";
        if (t.contains("red") || t.contains("rosso")) return "🟥";
        if (t.contains("yellow") || t.contains("giallo")) return "🟨";
        if (t.contains("substitution") || t.contains("sostituz")) return "🔄";
        if (t.contains("var")) return "📺";
        return null;
    }

    private static final String[][] STAT_NAMES = {
            {"possessionPct", "Possesso palla", "%"}, {"totalShots", "Tiri", ""}, {"shotsOnTarget", "Tiri in porta", ""},
            {"wonCorners", "Calci d'angolo", ""}, {"foulsCommitted", "Falli", ""}, {"offsides", "Fuorigioco", ""},
            {"yellowCards", "Ammonizioni", ""}, {"redCards", "Espulsioni", ""}, {"saves", "Parate", ""},
    };

    private void renderStats(JSONObject s) {
        stats.removeAllViews();
        stats.addView(SportViews.section(a, "Statistiche partita"));
        JSONObject box = s != null ? s.optJSONObject("boxscore") : null;
        JSONArray teams = box != null ? box.optJSONArray("teams") : null;
        if (teams == null || teams.length() < 2 || !(live || done)) {
            stats.addView(empty("Le statistiche arrivano durante la partita"));
            return;
        }
        JSONObject th = teams.optJSONObject(0), ta = teams.optJSONObject(1);
        if (th != null && "away".equals(th.optString("homeAway"))) { JSONObject x = th; th = ta; ta = x; }
        int count = 0;
        for (String[] st : STAT_NAMES) {
            double hv = stat(th, st[0]), av = stat(ta, st[0]);
            if (Double.isNaN(hv) || Double.isNaN(av)) continue;
            stats.addView(bar(st[1], hv, av, st[2]));
            count++;
        }
        if (count == 0) stats.addView(empty("Le statistiche arrivano durante la partita"));
    }

    private static double stat(JSONObject team, String name) {
        if (team == null) return Double.NaN;
        JSONArray a = team.optJSONArray("statistics");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && name.equals(o.optString("name"))) {
                try { return Double.parseDouble(o.optString("displayValue").replace("%", "").replace(",", ".")); } catch (Exception e) { return Double.NaN; }
            }
        }
        return Double.NaN;
    }

    private View bar(String label, double h, double w, String unit) {
        LinearLayout c = Ui.col(a);
        c.setPadding(0, dp(3), 0, dp(3));
        LinearLayout top = Ui.row(a);
        top.addView(Ui.bold(a, fmt(h) + unit, 12, Ui.TEXT));
        TextView l = Ui.text(a, label, 11, Ui.MUTED);
        l.setGravity(Gravity.CENTER);
        top.addView(l, Ui.weightW(1));
        top.addView(Ui.bold(a, fmt(w) + unit, 12, Ui.TEXT));
        c.addView(top);
        LinearLayout b = Ui.row(a);
        double tot = h + w;
        float hp = tot <= 0 ? 0.5f : (float) (h / tot);
        View hv = new View(a);
        hv.setBackground(Ui.round(Ui.ACCENT, dp(3)));
        View av = new View(a);
        av.setBackground(Ui.round(Ui.BLUE, dp(3)));
        b.addView(hv, new LinearLayout.LayoutParams(0, dp(5), Math.max(0.02f, hp)));
        b.addView(Ui.space(a, 3, 1));
        b.addView(av, new LinearLayout.LayoutParams(0, dp(5), Math.max(0.02f, 1 - hp)));
        b.setPadding(0, dp(3), 0, 0);
        c.addView(b);
        return c;
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.ITALY, "%.1f", v);
    }
}
