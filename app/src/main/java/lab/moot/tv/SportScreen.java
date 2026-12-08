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

    private static final java.util.concurrent.ExecutorService DAYS = java.util.concurrent.Executors.newFixedThreadPool(6);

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
            if (l.sport.equals("racing")) continue; // la F1 ha la sua pagina (classifiche e calendario anche a campionato finito)
            TextView t = Ui.chip(a, l.flag + " " + l.name, v -> { league = idx; loadedAt = 0; render(); refresh(); });
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            bar.addView(t, p);
            tabs.add(t);
        }
        {   // Serie C (ESPN non la copre: classifiche lette da GitHub)
            TextView t = Ui.chip(a, "🇮🇹 Serie C", v -> a.open(new SerieCScreen(a)));
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            bar.addView(t, p);
        }
        // classifiche generali e calendari di F1, MotoGP e tennis
        for (String[] x : new String[][]{{"f1", "🏎 Formula 1"}, {"motogp", "🏍 MotoGP"}, {"atp", "🎾 Tennis"}}) {
            TextView t = Ui.chip(a, x[1], v -> a.open(new RacingScreen(a, x[0])));
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            bar.addView(t, p);
        }
        for (String[] x : new String[][]{{OtherSportScreen.RACKET, "🏓 Padel · ping pong"}, {OtherSportScreen.FIGHT, "🥊 MMA · Boxe · Kick"}, {OtherSportScreen.CYCLING, "🚴 Ciclismo"}, {OtherSportScreen.BALL, "🏀 Basket · 🏐 Volley"}}) {
            TextView t = Ui.chip(a, x[1], v -> a.open(new OtherSportScreen(a, x[0])));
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
            // giorno per giorno, in parallelo: risultati degli ultimi 4 giorni e partite dei prossimi 14
            // (la richiesta "a intervallo di date" di ESPN non è affidabile per tutti i campionati)
            String today = Espn.ymd(Calendar.getInstance());
            List<String> keys = new ArrayList<>();
            List<java.util.concurrent.Future<String>> fut = new ArrayList<>();
            List<Calendar> cals = new ArrayList<>();
            for (int i = -4; i <= 14; i++) {
                Calendar c = Calendar.getInstance();
                c.add(Calendar.DAY_OF_MONTH, i);
                String day = Espn.ymd(c);
                long maxAge = i == 0 ? (anyLive ? 30_000 : 60_000) : i < 0 ? 3 * 3600_000L : 30 * 60_000L;
                cals.add(c);
                keys.add(day);
                fut.add(DAYS.submit(() -> Net.sync("sb-" + l.code + "-" + day, Espn.scoreboardUrl(l, day), null, maxAge)));
            }
            List<String> labels = new ArrayList<>();
            List<List<Espn.Match>> days = new ArrayList<>();
            boolean live = false;
            int past = 0, next = 0;
            for (int i = 0; i < fut.size(); i++) {
                String body = null;
                try { body = fut.get(i).get(25, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception ignored) { }
                List<Espn.Match> ms = Espn.parseScoreboard(body, l.name);
                if (ms.isEmpty()) continue;
                boolean isPast = keys.get(i).compareTo(today) < 0;
                if (isPast) past++; else next++;
                java.util.Collections.sort(ms, (x, y) -> Long.compare(x.time, y.time));
                String d = keys.get(i);
                labels.add((isPast ? "✅ " : d.equals(today) ? "🔴 " : "📅 ") + Espn.date(cals.get(i)) + (d.equals(today) ? " (oggi)" : ""));
                days.add(ms);
                for (Espn.Match m : ms) if (m.live()) live = true;
            }
            // dei giorni passati tengo solo gli ultimi 2 con partite (l'ultima giornata), senza esagerare
            while (past > 2) { labels.remove(0); days.remove(0); past--; }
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
            matchesCol.addView(empty("Nessuna partita negli ultimi 4 giorni e nei prossimi 14 (pausa del campionato?)"));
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
