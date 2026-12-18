package lab.moot.tv;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Raccoglie in un colpo solo classifica, prossime partite e ultimi risultati dell'Hellas. */
public final class HellasData {
    private HellasData() {}

    public static final class Data {
        public Espn.League league;
        public Espn.Row me;
        public List<Espn.Row> table = new ArrayList<>();
        public List<Espn.Match> next = new ArrayList<>();
        public List<Espn.Match> last = new ArrayList<>();
        public Espn.Match live;
        public boolean liveTable;
        public long at;
    }

    public interface Cb { void done(Data d); }

    private static Data memo;

    public static Data cached() { return memo; }

    /** Partita "calda": in corso, oppure da 15 minuti prima del calcio d'inizio a 3 ore dopo (ESPN a volte tarda a dire "in corso"). */
    public static boolean hot() {
        Data c = memo;
        if (c == null) return false;
        if (c.live != null) return true;
        long now = System.currentTimeMillis();
        for (Espn.Match m : c.next) if (m.time > 0 && now >= m.time - 15 * 60_000L && now <= m.time + 3 * 3600_000L) return true;
        return false;
    }

    public static void load(Cb cb) {
        Net.POOL.execute(() -> {
            Data d = compute();
            if (d != null) memo = d;
            Data out = d != null ? d : memo;
            Net.MAIN.post(() -> cb.done(out));
        });
    }

    private static Espn.League league(String code) {
        for (Espn.League l : Espn.LEAGUES) if (l.code.equals(code)) return l;
        return new Espn.League("soccer", code, code, "");
    }

    private static Data compute() {
        Data d = new Data();
        String teamId = null;
        for (String code : Config.TEAM_LEAGUES) {
            Espn.League l = league(code);
            List<Espn.Row> rows = Espn.parseStandings(Net.sync("st-" + code, Espn.standingsUrl(l), null, 5 * 60_000));
            for (Espn.Row r : rows) {
                String n = r.name.toLowerCase(Locale.ROOT);
                if (n.contains(Config.TEAM_MATCH) && !n.contains("virtus")) { d.me = r; teamId = r.teamId; break; }
            }
            if (teamId != null) { d.league = l; d.table = rows; break; }
        }
        if (teamId == null) return null;

        long now = System.currentTimeMillis();
        // calendario completo (passate + future)
        List<Espn.Match> all = new ArrayList<>();
        // durante la partita il calendario della squadra ha già punteggio e minuto: lo rileggo ogni 30 secondi
        long schTtl = hot() ? 30_000 : 30 * 60_000;
        all.addAll(Espn.parseSchedule(Net.sync("sch-" + teamId, Espn.teamScheduleUrl(d.league, teamId, false), null, schTtl), d.league.name));
        all.addAll(Espn.parseSchedule(Net.sync("fix-" + teamId, Espn.teamScheduleUrl(d.league, teamId, true), null, schTtl), d.league.name));

        List<String> ids = new ArrayList<>();
        for (Espn.Match m : all) {
            if (ids.contains(m.id)) continue;
            ids.add(m.id);
            if (m.live()) d.live = m;
            if (m.done()) d.last.add(m);
            else if (m.time > now - 3 * 3600_000L) d.next.add(m);
        }
        // Se il calendario non restituisce le future, cerca giorno per giorno nelle prossime 3 settimane
        if (d.next.size() < 2) {
            Calendar c = Calendar.getInstance();
            for (int i = 0; i < 21 && d.next.size() < 3; i++) {
                String day = Espn.ymd(c);
                String body = Net.sync("sb-" + d.league.code + "-" + day, Espn.scoreboardUrl(d.league, day), null, i == 0 ? 2 * 60_000 : 60 * 60_000);
                for (Espn.Match m : Espn.parseScoreboard(body, d.league.name)) {
                    boolean mine = teamId.equals(m.home.id) || teamId.equals(m.away.id);
                    if (mine && !ids.contains(m.id) && !m.done()) { d.next.add(m); ids.add(m.id); if (m.live()) d.live = m; }
                }
                c.add(Calendar.DAY_OF_MONTH, 1);
            }
        }
        // Partita in corso o imminente: punteggio aggiornato ogni minuto dal tabellone di oggi
        for (Espn.Match m : new ArrayList<>(d.next)) {
            if (Math.abs(m.time - now) < 3 * 3600_000L) {
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(m.time);
                String day = Espn.ymd(c);
                String body = Net.sync("sb-live-" + d.league.code + "-" + day, Espn.scoreboardUrl(d.league, day), null, 20_000);
                for (Espn.Match x : Espn.parseScoreboard(body, d.league.name)) {
                    boolean same = x.id.equals(m.id) || (x.home.id.equals(m.home.id) && x.away.id.equals(m.away.id));
                    if (same) {
                        d.next.remove(m);
                        if (x.done()) d.last.add(x); else { d.next.add(x); if (x.live()) d.live = x; }
                    }
                }
            }
        }
        if (d.live == null) for (Espn.Match m : d.next) if (m.live()) { d.live = m; break; }
        // Classifica "in diretta": durante le partite di oggi applico i punteggi attuali alla classifica
        if (d.live != null && d.table != null) {
            String body = Net.sync("sb-live-" + d.league.code + "-" + Espn.ymd(Calendar.getInstance()), Espn.scoreboardUrl(d.league, Espn.ymd(Calendar.getInstance())), null, 20_000);
            boolean changed = false;
            for (Espn.Match x : Espn.parseScoreboard(body, d.league.name)) {
                if (!x.live()) continue;
                int hs = num(x.home.score), as = num(x.away.score);
                for (Espn.Row r : d.table) {
                    boolean isH = r.teamId.equals(x.home.id), isA = r.teamId.equals(x.away.id);
                    if (!isH && !isA) continue;
                    int mine = isH ? hs : as, other = isH ? as : hs;
                    r.played++; r.gd += mine - other;
                    r.points += mine > other ? 3 : mine == other ? 1 : 0;
                    if (mine > other) r.won++; else if (mine == other) r.drawn++; else r.lost++;
                    changed = true;
                }
            }
            if (changed) {
                Collections.sort(d.table, (p, q) -> p.points != q.points ? q.points - p.points : q.gd - p.gd);
                for (int i = 0; i < d.table.size(); i++) d.table.get(i).rank = i + 1;
                d.liveTable = true;
                for (Espn.Row r : d.table) if (r.teamId.equals(teamId)) d.me = r;
            }
        }
        Collections.sort(d.next, (x, y) -> Long.compare(x.time, y.time));
        Collections.sort(d.last, (x, y) -> Long.compare(y.time, x.time));
        if (d.last.size() > 5) d.last = new ArrayList<>(d.last.subList(0, 5));
        if (d.next.size() > 4) d.next = new ArrayList<>(d.next.subList(0, 4));
        d.at = now;
        return d;
    }

    private static int num(String s) { try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; } }

    /** "V", "P", "S" dal punto di vista dell'Hellas. */
    public static String outcome(Espn.Match m, String teamId) {
        try {
            boolean home = teamId.equals(m.home.id);
            int a = Integer.parseInt(m.home.score.trim()), b = Integer.parseInt(m.away.score.trim());
            int mine = home ? a : b, other = home ? b : a;
            return mine > other ? "V" : mine == other ? "P" : "S";
        } catch (Exception e) {
            return "-";
        }
    }
}
