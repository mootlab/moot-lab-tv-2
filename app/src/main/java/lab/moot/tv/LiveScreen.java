package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * "Oggi nello sport", stile Sky TG24: tutti i campionati della giornata in una schermata,
 * le competizioni con partite in corso in alto, aggiornamento automatico ogni 45 secondi.
 */
public class LiveScreen extends Screen {

    /** Competizioni seguite (sport, codice ESPN, nome, bandiera). */
    private static final Espn.League[] ALL = {
            // ⚽ calcio
            Espn.league("ita.2"), Espn.league("ita.1"), Espn.league("eng.1"), Espn.league("esp.1"),
            Espn.league("ger.1"), Espn.league("uefa.champions"),
            new Espn.League("soccer", "fra.1", "Ligue 1", "🇫🇷"),
            new Espn.League("soccer", "uefa.europa", "Europa League", "🇪🇺"),
            new Espn.League("soccer", "uefa.europa.conf", "Conference League", "🇪🇺"),
            new Espn.League("soccer", "ita.coppa_italia", "Coppa Italia", "🇮🇹"),
            new Espn.League("soccer", "ned.1", "Eredivisie", "🇳🇱"),
            new Espn.League("soccer", "por.1", "Liga Portugal", "🇵🇹"),
            new Espn.League("soccer", "usa.1", "MLS", "🇺🇸"),
            new Espn.League("soccer", "fifa.world", "Mondiali", "🌍"),
            // 🏀 basket
            Espn.league("nba"),
            new Espn.League("basketball", "wnba", "WNBA", "🇺🇸"),
            new Espn.League("basketball", "mens-college-basketball", "NCAA basket", "🇺🇸"),
            // 🏈 football americano
            new Espn.League("football", "nfl", "NFL", "🇺🇸"),
            new Espn.League("football", "college-football", "NCAA football", "🇺🇸"),
            // ⚾ baseball
            new Espn.League("baseball", "mlb", "MLB", "🇺🇸"),
            // 🏒 hockey
            new Espn.League("hockey", "nhl", "NHL", "🇺🇸"),
            // 🏎 motori
            Espn.league("f1"),
            new Espn.League("racing", "irl", "IndyCar", "🇺🇸"),
            // 🥊 MMA
            new Espn.League("mma", "ufc", "UFC", "🥊"),
    };

    private static final String[][] SPORTS = {{"", "Tutti"}, {"soccer", "⚽ Calcio"}, {"basketball", "🏀 Basket"}, {"football", "🏈 Football"},
            {"baseball", "⚾ Baseball"}, {"hockey", "🏒 Hockey"}, {"racing", "🏎 Motori"}, {"mma", "🥊 MMA"}};
    private static final java.util.concurrent.ExecutorService FETCH = java.util.concurrent.Executors.newFixedThreadPool(6);
    private String sport = "";
    private final List<TextView> sportChips = new ArrayList<>();

    private LinearLayout c1, c2, c3;
    private TextView filter;
    private boolean onlyLive;
    private long loadedAt;
    private boolean anyLive;
    private int token;

    public LiveScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Live · oggi nello sport", "Tutte le partite di oggi · si aggiorna da solo · OK su una partita per la diretta", Ui.RED));
        LinearLayout bar = Ui.row(a);
        filter = Ui.chip(a, "Mostra: tutte", v -> { onlyLive = !onlyLive; filter.setText(onlyLive ? "Mostra: solo in corso" : "Mostra: tutte"); loadedAt = 0; refresh(); });
        bar.addView(filter);
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "Classifiche", v -> a.open(new SportScreen(a))));
        bar.addView(Ui.space(a, 16, 1));
        // uno sport alla volta, per non mescolare tutto
        for (String[] sp : SPORTS) {
            TextView t = Ui.chip(a, sp[1], v -> { sport = sp[0]; paintSports(); loadedAt = 0; refresh(); });
            t.setTag(sp[0]);
            sportChips.add(t);
            bar.addView(t);
            bar.addView(Ui.space(a, 6, 1));
        }
        android.widget.HorizontalScrollView hb = new android.widget.HorizontalScrollView(a);
        hb.setHorizontalScrollBarEnabled(false);
        hb.setFocusable(false);
        hb.setClipToPadding(false);
        hb.setPadding(dp(4), dp(4), dp(4), dp(4));
        hb.addView(bar);
        main.addView(hb);
        paintSports();
        main.addView(Ui.space(a, 1, 8));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        c1 = Ui.col(a); c2 = Ui.col(a); c3 = Ui.col(a);
        cols.addView(c1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(c2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(c3, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        sv.addView(cols);
        main.addView(sv, Ui.weightV(1));
        c1.addView(empty("Carico le partite di oggi…"));
        return root;
    }

    @Override public View firstFocus() { return filter; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        long age = System.currentTimeMillis() - loadedAt;
        if (loadedAt != 0 && age < (anyLive ? 45_000 : 5 * 60_000)) return;
        loadedAt = System.currentTimeMillis();
        final int my = ++token;
        final boolean live = onlyLive;
        Net.POOL.execute(() -> {
            String day = Espn.ymd(Calendar.getInstance());
            List<Block> blocks = new ArrayList<>();
            boolean any = false;
            // scarica tutte le competizioni dello sport scelto in parallelo
            List<Espn.League> chosen = new ArrayList<>();
            for (Espn.League l : ALL) if (sport.isEmpty() || l.sport.equals(sport)) chosen.add(l);
            List<java.util.concurrent.Future<String>> fut = new ArrayList<>();
            for (Espn.League l : chosen) fut.add(FETCH.submit(() -> Net.sync("sb-" + l.code + "-" + day, Espn.scoreboardUrl(l, day), null, 40_000)));
            for (int li = 0; li < chosen.size(); li++) {
                Espn.League l = chosen.get(li);
                String body = null;
                try { body = fut.get(li).get(20, java.util.concurrent.TimeUnit.SECONDS); } catch (Exception ignored) { }
                List<Espn.Match> ms = Espn.parseScoreboard(body, l.name);
                List<Espn.Match> keep = new ArrayList<>();
                int nLive = 0;
                for (Espn.Match m : ms) {
                    m.leagueCode = l.code;
                    if (m.live()) nLive++;
                    if (m.stale()) any = true; // ricontrolla spesso finché arriva il risultato
                    if (!live || m.live()) keep.add(m);
                }
                if (nLive > 0) any = true;
                if (!keep.isEmpty()) {
                    Collections.sort(keep, (x, y) -> {
                        int px = x.live() ? 0 : x.done() ? 2 : 1, py = y.live() ? 0 : y.done() ? 2 : 1;
                        return px != py ? Integer.compare(px, py) : Long.compare(x.time, y.time);
                    });
                    blocks.add(new Block(l, keep, nLive));
                }
            }
            Collections.sort(blocks, (x, y) -> Integer.compare(y.live, x.live));
            final boolean fAny = any;
            Net.MAIN.post(() -> {
                if (my != token) return;
                anyLive = fAny;
                render(blocks);
                setUpdated(System.currentTimeMillis(), true);
            });
        });
    }

    private void paintSports() {
        for (TextView t : sportChips) {
            boolean on = sport.equals(t.getTag());
            t.setTextColor(on ? 0xFF000000 : Ui.TEXT);
            Ui.focusable(t, 18, on ? Ui.RED : Ui.SURFACE_2);
        }
    }

    private static final class Block {
        final Espn.League l; final List<Espn.Match> ms; final int live;
        Block(Espn.League l, List<Espn.Match> ms, int live) { this.l = l; this.ms = ms; this.live = live; }
    }

    private void render(List<Block> blocks) {
        c1.removeAllViews(); c2.removeAllViews(); c3.removeAllViews();
        if (blocks.isEmpty()) { c1.addView(empty(onlyLive ? "Nessuna partita in corso in questo momento" : sport.isEmpty() ? "Oggi nessuna partita nelle competizioni seguite" : "Oggi nessun evento per questo sport (fuori stagione o giorno di pausa)")); return; }
        int[] h = new int[3];
        LinearLayout[] cols = {c1, c2, c3};
        String hl = HellasData.cached() != null && HellasData.cached().me != null ? HellasData.cached().me.teamId : null;
        for (Block b : blocks) {
            int k = h[0] <= h[1] && h[0] <= h[2] ? 0 : h[1] <= h[2] ? 1 : 2;
            cols[k].addView(block(b, hl));
            cols[k].addView(Ui.space(a, 1, 10));
            h[k] += 2 + b.ms.size();
        }
    }

    private View block(Block b, String hl) {
        LinearLayout p = Ui.panel(a);
        p.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout head = Ui.row(a);
        head.addView(Ui.text(a, b.l.flag, 14, Ui.TEXT));
        head.addView(Ui.space(a, 6, 1));
        head.addView(Ui.oneLine(Ui.bold(a, b.l.name.toUpperCase(java.util.Locale.ROOT), 12, Ui.TEXT)), Ui.weight(1));
        if (b.live > 0) head.addView(Ui.badge(a, "● " + b.live + " LIVE", Ui.RED, 0xFFFFFFFF));
        head.setPadding(0, 0, 0, dp(6));
        p.addView(head);
        for (Espn.Match m : b.ms) {
            if (m.home.name.isEmpty() || m.away.name.isEmpty()) {
                // F1 e simili: evento singolo
                LinearLayout r = Ui.row(a);
                r.setPadding(dp(4), dp(4), dp(4), dp(4));
                Ui.focusable(r, 6, Ui.SURFACE);
                r.addView(Ui.oneLine(Ui.text(a, m.eventName, 12, Ui.TEXT)), Ui.weight(1));
                r.addView(Ui.text(a, m.live() ? "● LIVE" : m.done() ? "Concluso" : Espn.hour(m.time), 11, m.live() ? Ui.RED : Ui.MUTED));
                p.addView(r);
                continue;
            }
            p.addView(row(m, hl));
        }
        return p;
    }

    private View row(Espn.Match m, String hl) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(4), dp(3), dp(4), dp(3));
        Ui.focusable(r, 6, m.live() ? 0xFF2A1A1C : Ui.SURFACE);
        String st = m.live() ? SportViews.shortStatus(m.detail) : m.done() ? "FIN" : m.stale() ? Espn.hour(m.time) + "\n" + m.staleLabel() : Espn.hour(m.time);
        TextView s = Ui.lines(Ui.bold(a, st, m.stale() ? 9 : 10, m.live() ? Ui.RED : m.stale() ? Ui.ORANGE : Ui.FAINT), 2);
        r.addView(s, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout teams = Ui.col(a);
        teams.addView(teamLine(m.home, hl, m));
        teams.addView(teamLine(m.away, hl, m));
        r.addView(teams, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (!m.leagueCode.isEmpty() && "soccer".equals(Espn.league(m.leagueCode).sport)) r.setOnClickListener(v -> a.open(new MatchScreen(a, m)));
        return r;
    }

    private View teamLine(Espn.Team t, String hl, Espn.Match m) {
        LinearLayout l = Ui.row(a);
        ImageView logo = Ui.image(a, 14, 14);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Img.load(logo, t.logo, 48);
        l.addView(logo);
        l.addView(Ui.space(a, 5, 1));
        boolean me = hl != null && hl.equals(t.id);
        TextView n = Ui.oneLine(me ? Ui.bold(a, t.shortName, 12, Ui.ACCENT) : Ui.text(a, t.shortName, 12, m.done() && !t.winner ? Ui.MUTED : Ui.TEXT));
        l.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (m.live() || m.done()) l.addView(Ui.bold(a, t.score, 12, m.live() ? Ui.RED : Ui.TEXT));
        return l;
    }
}
