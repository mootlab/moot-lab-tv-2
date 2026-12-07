package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Sport: un campionato per volta. A sinistra partite (ieri, oggi, prossimi giorni) con loghi e punteggi live,
 * a destra la classifica completa. Si aggiorna ogni minuto se ci sono partite in corso.
 */
public class SportScreen extends Screen {

    private int league = 0;
    private LinearLayout matchesCol, tableCol;
    private final List<TextView> tabs = new ArrayList<>();
    private long loadedAt;
    private boolean anyLive;
    private int token = 0;

    public SportScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Sport", "Risultati, partite e classifiche", Ui.BLUE));
        LinearLayout bar = Ui.row(a);
        for (int i = 0; i < Espn.LEAGUES.length; i++) {
            final int idx = i;
            Espn.League l = Espn.LEAGUES[i];
            TextView t = Ui.chip(a, l.flag + " " + l.name, v -> { league = idx; loadedAt = 0; render(); refresh(); });
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            bar.addView(t, p);
            tabs.add(t);
        }
        // classifiche generali e calendari di F1, MotoGP e tennis
        for (String[] x : new String[][]{{"f1", "🏆 Classifica F1"}, {"motogp", "🏍 MotoGP"}, {"atp", "🎾 Tennis"}}) {
            TextView t = Ui.chip(a, x[1], v -> a.open(new RacingScreen(a, x[0])));
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            bar.addView(t, p);
        }
        android.widget.HorizontalScrollView hb = new android.widget.HorizontalScrollView(a);
        hb.setHorizontalScrollBarEnabled(false);
        hb.setFocusable(false);
        hb.setClipToPadding(false);
        hb.setPadding(dp(4), dp(4), dp(4), dp(4));
        hb.addView(bar);
        main.addView(hb);
        main.addView(Ui.space(a, 1, 10));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        matchesCol = Ui.col(a);
        android.widget.ScrollView ms = new android.widget.ScrollView(a);
        ms.setVerticalScrollBarEnabled(false);
        ms.setClipToPadding(false);
        ms.setFocusable(false);
        ms.addView(matchesCol);
        cols.addView(ms, Ui.weight(1.25f));
        cols.addView(Ui.space(a, 12, 1));
        tableCol = Ui.panel(a);
        cols.addView(tableCol, Ui.weight(1));
        main.addView(cols, Ui.weightV(1));
        render();
        return root;
    }

    @Override public View firstFocus() { return tabs.get(league); }

    private void render() {
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).setTextColor(i == league ? Ui.ACCENT : Ui.TEXT);
        matchesCol.removeAllViews();
        matchesCol.addView(empty("Carico le partite…"));
        tableCol.removeAllViews();
    }

    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        long age = System.currentTimeMillis() - loadedAt;
        if (loadedAt != 0 && age < (anyLive ? 60_000 : 10 * 60_000)) return;
        loadedAt = System.currentTimeMillis();
        final int my = ++token;
        final Espn.League l = Espn.LEAGUES[league];
        Net.POOL.execute(() -> {
            // tutta la finestra in una sola richiesta: 3 giorni fa → 10 giorni avanti, divisa per giorno
            Calendar from = Calendar.getInstance();
            from.add(Calendar.DAY_OF_MONTH, -3);
            Calendar to = Calendar.getInstance();
            to.add(Calendar.DAY_OF_MONTH, 10);
            String range = Espn.ymd(from) + "-" + Espn.ymd(to);
            Calendar now = Calendar.getInstance();
            String today = Espn.ymd(now);
            List<Espn.Match> all = Espn.parseScoreboard(Net.sync("sbr-" + l.code + "-" + range, Espn.scoreboardUrl(l, range), null, anyLive ? 30_000 : 3 * 60_000), l.name);
            java.util.Collections.sort(all, (x, y) -> Long.compare(x.time, y.time));
            List<String> labels = new ArrayList<>();
            List<List<Espn.Match>> days = new ArrayList<>();
            boolean live = false;
            String cur = null;
            Calendar c = Calendar.getInstance();
            for (Espn.Match m : all) {
                c.setTimeInMillis(m.time);
                String d = Espn.ymd(c);
                if (!d.equals(cur)) {
                    cur = d;
                    labels.add(Espn.date(c) + (d.equals(today) ? " (oggi)" : ""));
                    days.add(new ArrayList<>());
                }
                days.get(days.size() - 1).add(m);
                if (m.live()) live = true;
            }
            List<Espn.Row> rows = l.soccer() || l.code.equals("nba")
                    ? Espn.parseStandings(Net.sync("st-" + l.code, Espn.standingsUrl(l), null, 20 * 60_000))
                    : new ArrayList<>();
            final boolean fLive = live;
            Net.MAIN.post(() -> {
                if (my != token) return;
                anyLive = fLive;
                show(l, labels, days, rows);
                setUpdated(System.currentTimeMillis(), true);
            });
        });
    }

    private void show(Espn.League l, List<String> labels, List<List<Espn.Match>> days, List<Espn.Row> rows) {
        matchesCol.removeAllViews();
        if (days.isEmpty()) {
            matchesCol.addView(empty("Nessuna partita tra 3 giorni fa e i prossimi 10"));
        }
        int shown = 0;
        String hl = HellasData.cached() != null && HellasData.cached().me != null ? HellasData.cached().me.teamId : null;
        for (int d = 0; d < days.size(); d++) {
            matchesCol.addView(SportViews.section(a, labels.get(d)));
            for (Espn.Match m : days.get(d)) {
                if (l.soccer()) {
                    matchesCol.addView(SportViews.matchRow(a, m, hl));
                } else {
                    matchesCol.addView(eventRow(m));
                }
                matchesCol.addView(Ui.space(a, 1, 3));
                shown++;
            }
        }
        tableCol.removeAllViews();
        if (!rows.isEmpty()) {
            tableCol.addView(SportViews.section(a, "Classifica " + l.name));
            float rowDp = rows.size() > 20 ? 14 : 16;
            tableCol.addView(SportViews.table(a, rows, hl, 20, rowDp));
        } else {
            tableCol.addView(SportViews.section(a, l.name));
            tableCol.addView(empty("Classifica non disponibile per questa competizione"));
        }
    }

    /** Per sport non di squadra o eventi (F1): nome evento e orario. */
    private View eventRow(Espn.Match m) {
        if (m.home.name.isEmpty() || m.away.name.isEmpty()) {
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(8), dp(6), dp(8), dp(6));
            Ui.focusable(r, 8, Ui.SURFACE);
            TextView t = Ui.oneLine(Ui.bold(a, m.eventName, 13, Ui.TEXT));
            r.addView(t, Ui.weightW(1));
            r.addView(Ui.text(a, m.done() ? "Concluso" : m.live() ? "● LIVE" : Espn.when(m.time), 12, m.live() ? Ui.RED : Ui.MUTED));
            return r;
        }
        return SportViews.matchRow(a, m, null);
    }
}
