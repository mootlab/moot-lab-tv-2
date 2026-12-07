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
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Gli altri sport: MMA, boxe e kickboxing (eventi e dove vederli) · ciclismo (Giro, Tour, Vuelta, classiche, gravel, con
 * la corsa in corso sulla linea partenza→arrivo) · basket e volley con le squadre di Verona · padel e ping pong.
 */
public class OtherSportScreen extends Screen {

    public static final String FIGHT = "fight", CYCLING = "cycling", BALL = "ball", RACKET = "racket", MOTORS = "motors";
    private final String kind;
    private LinearLayout left, right;
    private View first;
    private long loadedAt;

    public OtherSportScreen(MainActivity a, String kind) { super(a); this.kind = kind; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        String[] h = kind.equals(FIGHT) ? new String[]{"🥊 MMA · Boxe · Kickboxing", "Prossimi eventi UFC e incontri annunciati · dove vederli"}
                : kind.equals(CYCLING) ? new String[]{"🚴 Ciclismo e gravel", "Grandi giri, classiche, mondiali · dove si corre oggi e dove vederlo"}
                : kind.equals(BALL) ? new String[]{"🏀 Basket · 🏐 Volley", "Serie A di basket e SuperLega · Tezenis Verona e Rana Verona in evidenza"}
                : kind.equals(MOTORS) ? new String[]{"🏁 Motori", "F1 e MotoGP · rally, endurance, Nürburgring, Superbike, Formula E, Dakar"}
                : new String[]{"🏓 Padel e ping pong", "Premier Padel, tennistavolo · per il tennis apri la pagina Tennis"};
        main.addView(header(h[0], h[1], 0xFFFC4C02));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.col(a);
        right = Ui.col(a);
        cols.addView(scroll(left), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(right), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico…"));
        return root;
    }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.addView(l);
        return s;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 15 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        switch (kind) {
            case FIGHT: fight(); break;
            case CYCLING: cycling(); break;
            case BALL: ball(); break;
            case MOTORS: motors(); break;
            default: racket();
        }
    }

    // ------------------------------------------------------------------ pezzi comuni

    private View card(String title, String sub, int color) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(7), dp(12), dp(7));
        Ui.focusable(c, 10, Ui.SURFACE);
        c.addView(Ui.lines(Ui.bold(a, title, 14, color), 2));
        if (sub != null && !sub.isEmpty()) c.addView(Ui.lines(Ui.text(a, sub, 11, Ui.MUTED), 3));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));
        c.setLayoutParams(lp);
        if (first == null) first = c;
        return c;
    }

    private void tv(LinearLayout p, String text) {
        TextView t = Ui.text(a, "📺 " + text, 12, Ui.ACCENT);
        t.setPadding(dp(4), dp(2), 0, dp(8));
        p.addView(t);
    }

    /** Notizie da Google News nella colonna indicata (la TV le scarica direttamente). */
    private void news(LinearLayout p, String title, String... queries) {
        Net.POOL.execute(() -> {
            List<List<Rss.Item>> lists = new ArrayList<>();
            for (String q : queries) { String f = Rss.googleNews(q); lists.add(Rss.parse(Net.sync("news-" + f, f, null, 15 * 60_000), "")); }
            List<Rss.Item> items = Rss.merge(lists, 12);
            Net.MAIN.post(() -> {
                p.addView(SportViews.section(a, title));
                if (items.isEmpty()) p.addView(Ui.text(a, "Notizie non disponibili ora", 11, Ui.FAINT));
                for (Rss.Item it : items) {
                    View c = card(it.title, Ui.or(it.source, "") + " · " + Rss.ago(it.time), Ui.TEXT);
                    c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
                    p.addView(c);
                }
                setUpdated(System.currentTimeMillis(), true);
            });
        });
    }

    private static String day(Calendar c) { return new SimpleDateFormat("EEE d MMM", Locale.ITALY).format(c.getTime()); }

    private static Calendar date(int y, int m, int d) { Calendar c = Calendar.getInstance(); c.set(y, m - 1, d, 12, 0, 0); return c; }

    // ------------------------------------------------------------------ combattimenti

    private void fight() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        left.addView(SportViews.section(a, "🥊 UFC · prossimi eventi"));
        tv(left, "UFC in Italia: Discovery+ / HBO Max ed Eurosport (Warner Bros. Discovery) · eventi americani di notte, tra sabato e domenica");
        final LinearLayout ufc = Ui.col(a);
        left.addView(ufc);
        Net.cached("ufc-cal", "https://site.api.espn.com/apis/site/v2/sports/mma/ufc/scoreboard", null, 60 * 60_000, (body, fresh, saved) -> {
            ufc.removeAllViews();
            try {
                JSONObject o = new JSONObject(body);
                JSONArray cal = o.optJSONArray("leagues").optJSONObject(0).optJSONArray("calendar");
                SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ROOT);
                in.setTimeZone(TimeZone.getTimeZone("UTC"));
                SimpleDateFormat out = new SimpleDateFormat("EEE d MMM · HH:mm", Locale.ITALY);
                int n = 0;
                long now = System.currentTimeMillis() - 12 * 3600_000L;
                for (int i = 0; cal != null && i < cal.length() && n < 10; i++) {
                    JSONObject e = cal.optJSONObject(i);
                    java.util.Date d = in.parse(e.optString("startDate").substring(0, 16));
                    if (d.getTime() < now) continue;
                    ufc.addView(card(e.optString("label"), out.format(d) + " (ora italiana, main card più tardi)", Ui.TEXT));
                    n++;
                }
                if (n == 0) ufc.addView(Ui.text(a, "Nessun evento in calendario", 11, Ui.FAINT));
            } catch (Exception e) { ufc.addView(Ui.text(a, "Calendario UFC non disponibile ora", 11, Ui.FAINT)); }
        });
        left.addView(SportViews.section(a, "Dove vedere gli altri"));
        left.addView(card("🥊 Boxe", "Grandi riunioni (Matchroom, Riyadh Season, Queensberry) di solito su DAZN; i titoli importanti hanno sempre un articolo \"dove vederlo\" nelle notizie a destra.", Ui.TEXT));
        left.addView(card("🦵 Kickboxing e Muay Thai", "ONE Championship e GLORY: in streaming (app ufficiali, YouTube, DAZN per alcuni eventi).", Ui.TEXT));
        left.addView(card("🥋 Altre MMA", "PFL e Cage Warriors: app ufficiali e DAZN per alcuni eventi.", Ui.TEXT));
        news(right, "📰 Incontri annunciati e risultati", "(UFC OR MMA) when:7d", "(boxe OR pugilato) (titolo OR mondiale OR incontro OR match) when:10d", "(kickboxing OR \"Muay Thai\" OR \"ONE Championship\" OR GLORY) when:14d", "\"dove vederlo\" (UFC OR boxe OR pugilato) when:14d");
    }

    // ------------------------------------------------------------------ ciclismo

    /** {nome, inizio, fine, partenza, arrivo, km, tipo, tv} */
    private static final Object[][] RACES = {
            {"Milano-Sanremo", date(2027, 3, 20), date(2027, 3, 20), "Milano", "Sanremo", "≈290 km", "Monumento", "Rai Sport e Rai 2, Eurosport"},
            {"Giro delle Fiandre", date(2027, 4, 4), date(2027, 4, 4), "Fiandre", "Oudenaarde", "≈270 km", "Monumento", "Eurosport, Discovery+ e HBO Max"},
            {"Liegi-Bastogne-Liegi", date(2027, 4, 25), date(2027, 4, 25), "Liegi", "Liegi", "≈255 km", "Monumento", "Eurosport, Rai Sport"},
            {"Giro d'Italia", date(2027, 5, 8), date(2027, 5, 30), "Trieste", "Roma", "3.419 km · 21 tappe", "Grande giro", "Rai 2 e Rai Sport (in chiaro), Eurosport, Discovery+ e HBO Max"},
            {"Tour de France", date(2027, 7, 2), date(2027, 7, 25), "Edimburgo", "Parigi", "3.479 km · 21 tappe", "Grande giro", "Rai 2 e Rai Sport (in chiaro), Eurosport, Discovery+ e HBO Max"},
            {"Mondiali (strada e gravel)", date(2027, 8, 24), date(2027, 9, 5), "Alta Savoia – Monte Bianco (Francia)", "Alta Savoia – Monte Bianco (Francia)", "Super Mondiali: 20 discipline", "Mondiali", "Rai Sport e Rai 2"},
            {"Vuelta a España", date(2027, 9, 4), date(2027, 9, 26), "Spagna", "Spagna", "21 tappe", "Grande giro", "Eurosport, Discovery+ e HBO Max"},
            {"Il Lombardia", date(2027, 10, 9), date(2027, 10, 9), "Lombardia", "Lombardia", "≈250 km", "Monumento", "Rai Sport e Rai 2, Eurosport"},
    };

    private void cycling() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        Calendar now = Calendar.getInstance();
        left.addView(SportViews.section(a, "🚴 Calendario 2027"));
        for (Object[] r : RACES) {
            Calendar s = (Calendar) r[1], e = (Calendar) r[2];
            boolean live = !now.before(s) && !now.after(e);
            boolean done = now.after(e);
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(c, 10, live ? 0xFF2A1A10 : Ui.SURFACE);
            if (first == null) first = c;
            LinearLayout h = Ui.row(a);
            h.addView(Ui.bold(a, (String) r[0], 15, done ? Ui.FAINT : live ? Ui.ORANGE : Ui.TEXT), Ui.weightW(1));
            h.addView(Ui.badge(a, (String) r[6], Ui.SURFACE_2, Ui.MUTED));
            c.addView(h);
            String when = s.equals(e) ? day(s) : day(s) + " → " + day(e);
            c.addView(Ui.text(a, when + " · " + r[3] + (r[3].equals(r[4]) ? "" : " → " + r[4]) + " · " + r[5], 12, Ui.MUTED));
            if (live && !s.equals(e)) {
                // dove siamo: linea partenza → arrivo con il giorno di gara
                long tot = e.getTimeInMillis() - s.getTimeInMillis(), el = now.getTimeInMillis() - s.getTimeInMillis();
                float f = Math.max(0f, Math.min(1f, el / (float) tot));
                int dayN = (int) (el / 86_400_000L) + 1, days = (int) (tot / 86_400_000L) + 1;
                c.addView(Ui.bold(a, "In corso · giorno " + dayN + " di " + days + " (" + Math.round(f * 100) + "% della corsa)", 13, Ui.ORANGE));
                LinearLayout line = Ui.row(a);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.addView(Ui.text(a, (String) r[3], 11, Ui.TEXT));
                LinearLayout bar = Ui.row(a);
                bar.setGravity(Gravity.CENTER_VERTICAL);
                View done1 = new View(a); done1.setBackgroundColor(Ui.ORANGE);
                View dot = Ui.dot(a, 0xFFFFFFFF, 12);
                View rest = new View(a); rest.setBackgroundColor(Ui.SURFACE_2);
                bar.addView(done1, new LinearLayout.LayoutParams(0, dp(4), Math.max(0.001f, f)));
                bar.addView(dot);
                bar.addView(rest, new LinearLayout.LayoutParams(0, dp(4), Math.max(0.001f, 1 - f)));
                LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(14), 1);
                bl.setMargins(dp(8), 0, dp(8), 0);
                line.addView(bar, bl);
                line.addView(Ui.text(a, (String) r[4], 11, Ui.TEXT));
                c.addView(line);
            }
            c.addView(Ui.text(a, "📺 " + r[7], 11, Ui.ACCENT));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            left.addView(c, lp);
        }
        TextView note = Ui.text(a, "Tappe, altimetrie e classifiche del giorno: OK sulle notizie a destra o sul sito ufficiale della corsa.", 11, Ui.FAINT);
        note.setPadding(dp(4), 0, 0, dp(6));
        left.addView(note);
        LinearLayout links = Ui.row(a);
        links.addView(Ui.chip(a, "Giro: percorso", v -> a.open(new WebScreen(a, "Giro d'Italia", "https://www.giroditalia.it/percorso/"))));
        links.addView(Ui.space(a, 8, 1));
        links.addView(Ui.chip(a, "Tour: percorso", v -> a.open(new WebScreen(a, "Tour de France", "https://www.letour.fr/it/percorso-generale"))));
        left.addView(links);
        news(right, "📰 Ciclismo e gravel", "(ciclismo OR \"Giro d'Italia\" OR \"Tour de France\" OR Vuelta OR Pogacar OR Vingegaard) when:3d", "(gravel OR \"Unbound\" OR \"UCI Gravel\") when:14d", "(ciclismo classifica tappa) when:2d");
    }

    // ------------------------------------------------------------------ basket e volley

    private void ball() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        left.addView(SportViews.section(a, "🏀 Basket · Serie A (LBA) 2026-27"));
        left.addView(card("Tezenis Verona", "Neopromossa in Serie A: partite all'AGSM Forum. Regular season dal 27 settembre 2026 al 9 maggio 2027, poi i playoff.", Ui.ACCENT));
        tv(left, "Serie A di basket: Sky Sport Basket e NOW (due partite a giornata) · tutte su LBA TV");
        LinearLayout bl = Ui.row(a);
        bl.addView(Ui.chip(a, "Classifica Serie A", v -> a.open(new WebScreen(a, "Classifica LBA", "https://www.legabasket.it/lba/classifica"))));
        bl.addView(Ui.space(a, 8, 1));
        bl.addView(Ui.chip(a, "NBA", v -> a.open(new SportScreen(a))));
        left.addView(bl);
        left.addView(SportViews.section(a, "🏐 Volley · SuperLega"));
        left.addView(card("Rana Verona", "La squadra di Verona in SuperLega maschile: partite al Pala AGSM AIM.", Ui.ACCENT));
        tv(left, "SuperLega e Serie A1 femminile: Rai Sport e VBTV (streaming della Lega)");
        LinearLayout vl = Ui.row(a);
        vl.addView(Ui.chip(a, "Classifica SuperLega", v -> a.open(new WebScreen(a, "Classifica SuperLega", "https://www.legavolley.it/classifica/?IdCampionato=1"))));
        vl.addView(Ui.space(a, 8, 1));
        vl.addView(Ui.chip(a, "Serie A1 femminile", v -> a.open(new WebScreen(a, "Classifica A1 femminile", "https://www.legavolleyfemminile.it/classifica/"))));
        left.addView(vl);
        news(right, "📰 Verona e i campionati", "(\"Tezenis Verona\" OR \"Scaligera Basket\") when:14d", "(\"Rana Verona\" OR \"Verona Volley\") when:14d", "(\"Serie A\" basket OR LBA) when:3d", "(SuperLega OR \"volley femminile\" OR \"Serie A1\" volley) when:3d");
    }

    // ------------------------------------------------------------------ motori

    private void motors() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        left.addView(SportViews.section(a, "🏆 Campionati principali"));
        View f1 = card("🏎 Formula 1", "Classifica finale 2026 e calendario 2027 (24 GP, si parte in Bahrain il 14 marzo)", Ui.ACCENT);
        f1.setOnClickListener(v -> a.open(new RacingScreen(a, "f1")));
        left.addView(f1);
        View mg = card("🏍 MotoGP", "Classifica e prossimi GP", Ui.ACCENT);
        mg.setOnClickListener(v -> a.open(new RacingScreen(a, "motogp")));
        left.addView(mg);
        left.addView(card("🚗 Rally (WRC)", "Mondiale rally: da gennaio con il Monte-Carlo, poi Svezia, Kenya, Sardegna… Date e risultati nelle notizie.", Ui.TEXT));
        left.addView(card("⏱ Endurance (WEC) e 24 Ore di Le Mans", "Mondiale endurance con la Ferrari in lotta; la 24 Ore di Le Mans a giugno.", Ui.TEXT));
        left.addView(card("🌲 24 Ore del Nürburgring", "La corsa più folle nell'\"Inferno verde\": di solito tra maggio e giugno.", Ui.TEXT));
        left.addView(card("🏍 Superbike (WorldSBK)", "Mondiale delle moto derivate dalla serie.", Ui.TEXT));
        tv(left, "Superbike: Sky Sport MotoGP e NOW, gare anche su TV8 · Per WRC, WEC, Nürburgring e Formula E controlla \"dove vederlo\" nelle notizie");
        left.addView(card("⚡ Formula E e 🏜 Dakar", "Monoposto elettriche; la Dakar, il raid nel deserto, a gennaio.", Ui.TEXT));
        news(right, "📰 Motori", "(WRC OR rally) when:7d", "(WEC OR \"Le Mans\" OR endurance) when:10d", "(Nürburgring OR Nurburgring) when:30d", "(Superbike OR WorldSBK) when:7d", "(\"Formula E\" OR Dakar) when:10d", "\"dove vederlo\" (rally OR WEC OR Superbike OR Dakar) when:20d");
    }

    // ------------------------------------------------------------------ padel e ping pong

    private void racket() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        left.addView(SportViews.section(a, "🎾 Tennis"));
        View t = card("Classifiche ATP/WTA e tornei", "OK per aprire la pagina del tennis", Ui.ACCENT);
        t.setOnClickListener(v -> a.open(new RacingScreen(a, "atp")));
        left.addView(t);
        left.addView(SportViews.section(a, "🏓 Padel"));
        left.addView(card("Premier Padel", "Il circuito mondiale: tappe da febbraio a dicembre, con un Major a Roma. Date e risultati nelle notizie a destra.", Ui.TEXT));
        tv(left, "Padel: Premier Padel in streaming sulla sua app e sulle piattaforme partner");
        left.addView(SportViews.section(a, "🏓 Tennistavolo"));
        left.addView(card("WTT e Mondiali", "World Table Tennis (Grand Smash, Champions) e Mondiali ITTF: in streaming su WTT TV / YouTube.", Ui.TEXT));
        news(right, "📰 Padel e ping pong", "(padel OR \"Premier Padel\") when:7d", "(tennistavolo OR \"ping pong\" OR \"World Table Tennis\") when:14d");
    }
}
