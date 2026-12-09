package lab.moot.tv;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Dati calcio/sport dai JSON pubblici di ESPN (non ufficiali: documentati dalla comunità su GitHub).
 * Tutto passa dalla cache di Net, quindi se ESPN non risponde resta visibile l'ultimo dato.
 */
public final class Espn {
    private Espn() {}

    public static final class League {
        public final String sport, code, name, flag;
        League(String sport, String code, String name, String flag) { this.sport = sport; this.code = code; this.name = name; this.flag = flag; SPORT_OF.put(code, sport); }
        public boolean soccer() { return sport.equals("soccer"); }
    }

    /** codice competizione → sport ESPN (per aprire la diretta della partita giusta). */
    static final java.util.Map<String, String> SPORT_OF = new java.util.HashMap<>();

    public static final League[] LEAGUES = {
            new League("soccer", "ita.1", "Serie A", "🇮🇹"),
            new League("soccer", "ita.2", "Serie B", "🇮🇹"),
            new League("soccer", "eng.1", "Premier", "🇬🇧"),
            new League("soccer", "eng.2", "Championship", "🇬🇧"),
            new League("soccer", "esp.1", "LaLiga", "🇪🇸"),
            new League("soccer", "uefa.champions", "Champions", "🇪🇺"),
            new League("soccer", "ger.1", "Bundesliga", "🇩🇪"),
            new League("basketball", "nba", "NBA", "🇺🇸"),
            new League("racing", "f1", "Formula 1", "🏁"),
    };

    public static String scoreboardUrl(League l, String yyyymmdd) {
        return "https://site.api.espn.com/apis/site/v2/sports/" + l.sport + "/" + l.code + "/scoreboard?lang=it&region=it"
                + (yyyymmdd != null ? "&dates=" + yyyymmdd : "");
    }

    public static String standingsUrl(League l) {
        return "https://site.web.api.espn.com/apis/v2/sports/" + l.sport + "/" + l.code + "/standings?lang=it&region=it";
    }

    public static String teamScheduleUrl(League l, String teamId, boolean fixtures) {
        return "https://site.api.espn.com/apis/site/v2/sports/" + l.sport + "/" + l.code + "/teams/" + teamId + "/schedule?lang=it&region=it"
                + (fixtures ? "&fixture=true" : "");
    }

    public static final class Team { public String id = "", name = "", shortName = "", abbr = "", logo = "", score = ""; public boolean winner; }

    public static final class Match {
        public String id = "", state = "pre", detail = "", venue = "", league = "", eventName = "", leagueCode = "";
        public long time;
        public Team home = new Team(), away = new Team();
        public boolean live() { return "in".equals(state); }
        public boolean done() { return "post".equals(state); }
        /** Doveva già iniziare ma la fonte non l'ha ancora aggiornata: la trattiamo "come live" e ricontrolliamo spesso. */
        public boolean stale() { return "pre".equals(state) && time > 0 && System.currentTimeMillis() > time + 5 * 60_000L && System.currentTimeMillis() < time + 4 * 3600_000L; }
        public String staleLabel() { return System.currentTimeMillis() < time + 125 * 60_000L ? "in corso" : "risultato in arrivo"; }
    }

    public static final class Row {
        public int rank, played, won, drawn, lost, gd, points;
        public String teamId = "", name = "", logo = "", note = "", noteColor = "";
    }

    public static List<Match> parseScoreboard(String json, String leagueName) {
        List<Match> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONArray ev = new JSONObject(json).optJSONArray("events");
            if (ev == null) return out;
            for (int i = 0; i < ev.length(); i++) {
                Match m = parseEvent(ev.getJSONObject(i));
                if (m != null) { m.league = leagueName; m.leagueCode = codeOf(leagueName); out.add(m); }
            }
        } catch (Exception ignored) { }
        return out;
    }

    static String codeOf(String leagueName) {
        for (League l : LEAGUES) if (l.name.equals(leagueName)) return l.code;
        return "";
    }

    public static League league(String code) {
        for (League l : LEAGUES) if (l.code.equals(code)) return l;
        return new League("soccer", code, code, "");
    }

    public static String summaryUrl(String leagueCode, String eventId) {
        String sp = SPORT_OF.containsKey(leagueCode) ? SPORT_OF.get(leagueCode) : "soccer";
        return "https://site.api.espn.com/apis/site/v2/sports/" + sp + "/" + leagueCode + "/summary?event=" + eventId + "&lang=it&region=it";
    }

    public static Match parseEvent(JSONObject e) {
        try {
            Match m = new Match();
            m.id = e.optString("id");
            m.eventName = e.optString("shortName", e.optString("name"));
            m.time = iso(e.optString("date"));
            JSONObject comp = e.getJSONArray("competitions").getJSONObject(0);
            JSONObject status = e.optJSONObject("status");
            if (status == null) status = comp.optJSONObject("status");
            if (status != null) {
                JSONObject type = status.optJSONObject("type");
                if (type != null) {
                    m.state = type.optString("state", "pre");
                    m.detail = type.optString("shortDetail", type.optString("detail", ""));
                }
            }
            JSONObject venue = comp.optJSONObject("venue");
            if (venue != null) m.venue = venue.optString("fullName", "");
            JSONArray cs = comp.optJSONArray("competitors");
            if (cs != null) {
                for (int k = 0; k < cs.length(); k++) {
                    JSONObject c = cs.getJSONObject(k);
                    Team t = new Team();
                    JSONObject team = c.optJSONObject("team");
                    if (team == null) team = c.optJSONObject("athlete");
                    if (team != null) {
                        t.id = team.optString("id");
                        t.name = team.optString("displayName", team.optString("fullName", ""));
                        t.shortName = team.optString("shortDisplayName", t.name);
                        t.abbr = team.optString("abbreviation", "");
                        t.logo = team.optString("logo", "");
                        if (t.logo.isEmpty()) {
                            JSONArray logos = team.optJSONArray("logos");
                            if (logos != null && logos.length() > 0) t.logo = logos.getJSONObject(0).optString("href");
                        }
                        JSONObject flag = team.optJSONObject("flag");
                        if (t.logo.isEmpty() && flag != null) t.logo = flag.optString("href");
                    }
                    Object sc = c.opt("score");
                    if (sc instanceof JSONObject) t.score = ((JSONObject) sc).optString("displayValue", "");
                    else if (sc != null) t.score = String.valueOf(sc);
                    t.winner = c.optBoolean("winner", false);
                    if ("away".equals(c.optString("homeAway"))) m.away = t; else if (k == 0 || "home".equals(c.optString("homeAway"))) m.home = t; else m.away = t;
                }
            }
            return m;
        } catch (Exception ex) {
            return null;
        }
    }

    public static List<Row> parseStandings(String json) {
        List<Row> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONObject o = new JSONObject(json);
            JSONObject st = o.optJSONObject("standings");
            if (st == null) {
                JSONArray ch = o.optJSONArray("children");
                if (ch != null && ch.length() > 0) st = ch.getJSONObject(0).optJSONObject("standings");
            }
            if (st == null) return out;
            JSONArray entries = st.getJSONArray("entries");
            for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.getJSONObject(i);
                Row r = new Row();
                JSONObject t = e.getJSONObject("team");
                r.teamId = t.optString("id");
                r.name = t.optString("shortDisplayName", t.optString("displayName"));
                JSONArray logos = t.optJSONArray("logos");
                if (logos != null && logos.length() > 0) r.logo = logos.getJSONObject(0).optString("href");
                JSONObject note = e.optJSONObject("note");
                if (note != null) { r.note = note.optString("description"); r.noteColor = note.optString("color"); }
                JSONArray stats = e.optJSONArray("stats");
                if (stats != null) {
                    for (int k = 0; k < stats.length(); k++) {
                        JSONObject s = stats.getJSONObject(k);
                        String n = s.optString("name");
                        int v = (int) Math.round(s.optDouble("value", 0));
                        switch (n) {
                            case "rank": r.rank = v; break;
                            case "gamesPlayed": r.played = v; break;
                            case "wins": r.won = v; break;
                            case "ties": r.drawn = v; break;
                            case "losses": r.lost = v; break;
                            case "pointDifferential": r.gd = v; break;
                            case "points": r.points = v; break;
                            default: break;
                        }
                    }
                }
                out.add(r);
            }
            // ordina per posizione (ESPN a volte non le restituisce in ordine)
            java.util.Collections.sort(out, (a, b) -> {
                int ra = a.rank > 0 ? a.rank : 999, rb = b.rank > 0 ? b.rank : 999;
                if (ra != rb) return Integer.compare(ra, rb);
                return Integer.compare(b.points, a.points);
            });
            for (int i = 0; i < out.size(); i++) if (out.get(i).rank <= 0) out.get(i).rank = i + 1;
        } catch (Exception ignored) { }
        return out;
    }

    public static List<Match> parseSchedule(String json, String leagueName) {
        List<Match> out = new ArrayList<>();
        if (json == null) return out;
        try {
            JSONArray ev = new JSONObject(json).optJSONArray("events");
            if (ev == null) return out;
            for (int i = 0; i < ev.length(); i++) {
                Match m = parseEvent(ev.getJSONObject(i));
                if (m != null) { m.league = leagueName; m.leagueCode = codeOf(leagueName); out.add(m); }
            }
        } catch (Exception ignored) { }
        return out;
    }

    public static long iso(String s) {
        if (s == null || s.isEmpty()) return 0;
        String[] f = {"yyyy-MM-dd'T'HH:mm'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"};
        for (String p : f) {
            try {
                SimpleDateFormat df = new SimpleDateFormat(p, Locale.ROOT);
                df.setTimeZone(TimeZone.getTimeZone("UTC"));
                Date d = df.parse(s);
                if (d != null) return d.getTime();
            } catch (Exception ignored) { }
        }
        return Rss.date(s);
    }

    public static String ymd(Calendar c) {
        return String.format(Locale.ROOT, "%04d%02d%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private static final String[] DOW = {"", "dom", "lun", "mar", "mer", "gio", "ven", "sab"};

    /** Giorno esplicito: "dom 6/12". */
    public static String date(Calendar c) {
        return DOW[c.get(Calendar.DAY_OF_WEEK)] + " " + c.get(Calendar.DAY_OF_MONTH) + "/" + (c.get(Calendar.MONTH) + 1);
    }

    /** "dom 6/12 · 15:00"; se è oggi "Oggi · 19:00" (gli altri giorni sempre con la data). */
    public static String when(long t) {
        if (t <= 0) return "";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return (isToday(t) ? "Oggi" : date(c)) + " · " + String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    public static boolean isToday(long t) {
        Calendar c = Calendar.getInstance(), n = Calendar.getInstance();
        c.setTimeInMillis(t);
        return c.get(Calendar.YEAR) == n.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == n.get(Calendar.DAY_OF_YEAR);
    }

    public static String hour(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    /** Dove vederla in Italia: regole dei contratti in vigore (stagione 2026/27). */
    public static String whereToWatch(String leagueCode) {
        switch (leagueCode) {
            case "ita.1": return "DAZN · 3 gare a giornata anche su Sky";
            case "ita.2": return "DAZN · LaB Channel (Prime Video / OneFootball)";
            default: return "";
        }
    }
}
