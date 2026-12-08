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
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Nerd extra: fiere tech e comics, film e serie nerd più visti, Counter-Strike (giocatori online, aggiornamenti), partite ESL. */
public class NerdExtraScreen extends Screen {

    public static final String FAIRS = "fairs", MOVIES = "movies", CS = "cs", ESL = "esl";
    private static final int VIOLET = 0xFF8E7CFF;
    private final String kind;
    private LinearLayout left, right;
    private View first;
    private long loadedAt;

    public NerdExtraScreen(MainActivity a, String kind) { super(a); this.kind = kind; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        String[] h = kind.equals(FAIRS) ? new String[]{"🎪 Fiere tech e comics", "Le date delle fiere da segnare: elettronica, smartphone, PC, videogiochi e fumetti"}
                : kind.equals(MOVIES) ? new String[]{"🛸 Film e serie nerd", "Fantascienza e fantasy più visti in Italia e le uscite"}
                : kind.equals(CS) ? new String[]{"🔫 Counter-Strike", "Giocatori online adesso, stato dei server Steam, aggiornamenti e notizie"}
                : new String[]{"🏆 ESL e tornei CS", "Partite in corso e in arrivo (ESL Pro League, IEM, Major, BLAST…) e dove guardarle"};
        main.addView(header(h[0], h[1], VIOLET));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        left = Ui.col(a);
        right = Ui.col(a);
        cols.addView(scroll(left), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.2f));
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
        if (System.currentTimeMillis() - loadedAt < (kind.equals(CS) ? 5 : 20) * 60_000) return;
        loadedAt = System.currentTimeMillis();
        switch (kind) {
            case FAIRS: fairs(); break;
            case MOVIES: movies(); break;
            case CS: cs(); break;
            default: esl();
        }
    }

    private View card(String title, String sub, int color, int bg) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(7), dp(12), dp(7));
        Ui.focusable(c, 10, bg);
        c.addView(Ui.lines(Ui.bold(a, title, 14, color), 2));
        if (sub != null && !sub.isEmpty()) c.addView(Ui.lines(Ui.text(a, sub, 11, Ui.MUTED), 3));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));
        c.setLayoutParams(lp);
        if (first == null) first = c;
        return c;
    }

    private void news(LinearLayout p, String title, String... queries) {
        Net.POOL.execute(() -> {
            List<List<Rss.Item>> lists = new ArrayList<>();
            for (String q : queries) { String f = Rss.googleNews(q); lists.add(Rss.parse(Net.sync("news-" + f, f, null, 15 * 60_000), "")); }
            List<Rss.Item> items = Rss.merge(lists, 12);
            Net.MAIN.post(() -> {
                p.addView(SportViews.section(a, title));
                if (items.isEmpty()) p.addView(Ui.text(a, "Notizie non disponibili ora", 11, Ui.FAINT));
                for (Rss.Item it : items) {
                    View c = card(it.title, Ui.or(it.source, "") + " · " + Rss.ago(it.time), Ui.TEXT, Ui.SURFACE);
                    c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
                    p.addView(c);
                }
                setUpdated(System.currentTimeMillis(), true);
            });
        });
    }

    // ------------------------------------------------------------------ fiere

    /** {nome, anno, mese, giorno inizio, giorno fine, mese fine, dove, cosa, confermata} */
    private static final Object[][] FAIRS_LIST = {
            {"CES", 2027, 1, 6, 9, 1, "Las Vegas", "Elettronica di consumo: TV, PC, auto, smart home", true},
            {"MWC", 2027, 3, 1, 4, 3, "Barcellona", "Smartphone e telecomunicazioni", true},
            {"Google I/O", 2027, 5, 18, 20, 5, "Mountain View", "Android, AI e prodotti Google", false},
            {"Computex", 2027, 6, 1, 4, 6, "Taipei", "PC, schede video, processori, schede madri", false},
            {"Apple WWDC", 2027, 6, 7, 11, 6, "Cupertino", "iOS, macOS e novità Apple per sviluppatori", false},
            {"Gamescom", 2027, 8, 25, 29, 8, "Colonia", "La fiera dei videogiochi più grande d'Europa", false},
            {"IFA", 2027, 9, 3, 7, 9, "Berlino", "Elettronica di consumo ed elettrodomestici", false},
            {"Lucca Comics & Games", 2027, 10, 27, 31, 10, "Lucca", "Fumetti, giochi, videogiochi, cosplay", false},
            {"Milan Games Week & Cartoomics", 2027, 11, 26, 28, 11, "Milano (Rho Fiera)", "Videogiochi, creator e fumetti", false},
    };

    private void fairs() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        left.addView(SportViews.section(a, "📅 Calendario fiere 2027"));
        Calendar now = Calendar.getInstance();
        for (Object[] f : FAIRS_LIST) {
            Calendar s = Calendar.getInstance(), e = Calendar.getInstance();
            s.set((Integer) f[1], (Integer) f[2] - 1, (Integer) f[3], 0, 0);
            e.set((Integer) f[1], (Integer) f[5] - 1, (Integer) f[4], 23, 59);
            boolean live = !now.before(s) && !now.after(e), done = now.after(e);
            long days = (s.getTimeInMillis() - now.getTimeInMillis()) / 86_400_000L;
            String when = f[3] + "–" + f[4] + " " + new SimpleDateFormat("MMMM yyyy", Locale.ITALY).format(s.getTime()) + ((Boolean) f[8] ? "" : " (data stimata)");
            String st = live ? "● IN CORSO" : done ? "finita" : "tra " + days + " giorni";
            left.addView(card(f[0] + " · " + st, when + " · " + f[6] + "\n" + f[7], live ? Ui.RED : done ? Ui.FAINT : Ui.TEXT, live ? 0xFF2A1A1C : Ui.SURFACE));
        }
        TextView n = Ui.text(a, "Le date \"stimate\" seguono il calendario degli anni scorsi: le aggiorno appena gli organizzatori le annunciano.", 10, Ui.FAINT);
        n.setPadding(dp(4), dp(2), 0, 0);
        left.addView(n);
        news(right, "📰 Dalle fiere", "(CES OR MWC OR Computex OR Gamescom OR IFA OR \"Lucca Comics\" OR \"Games Week\") when:14d");
    }

    // ------------------------------------------------------------------ film nerd

    private void movies() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        Backend.api("/api/data?name=fun", 60 * 60_000, (o, s) -> {
            left.removeAllViews();
            left.addView(SportViews.section(a, "🔥 Fantascienza e fantasy più visti in Italia"));
            JSONArray n = o != null ? o.optJSONArray("nerd") : null;
            if (n == null || n.length() == 0) left.addView(Ui.text(a, "Classifica in arrivo (si aggiorna ogni 3 ore)", 11, Ui.FAINT));
            for (int i = 0; n != null && i < n.length(); i++) {
                String[] t = n.optString(i).split(" · ", 2);
                left.addView(card((i + 1) + ". " + t[0], t.length > 1 ? t[1] : "", i < 3 ? Ui.ACCENT : Ui.TEXT, Ui.SURFACE));
            }
            left.addView(Ui.text(a, "Popolarità in Italia su tutte le piattaforme (JustWatch)", 10, Ui.FAINT));
        });
        news(right, "📰 Uscite e box office nerd", "(Marvel OR \"Star Wars\" OR DC OR fantascienza OR fantasy OR anime) (film OR serie) when:7d", "(\"box office\" OR \"incassi\") (Marvel OR \"Star Wars\" OR fantascienza OR Dune OR Avatar) when:14d");
    }

    // ------------------------------------------------------------------ Counter-Strike

    private void cs() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        left.addView(SportViews.section(a, "👥 Giocatori online adesso"));
        final LinearLayout pl = Ui.col(a);
        left.addView(pl);
        final LinearLayout srv = Ui.col(a);
        left.addView(srv);
        if (!Config.GENITORI) csServers(srv);
        left.addView(SportViews.section(a, "🛠 Aggiornamenti ufficiali (Steam)"));
        final LinearLayout up = Ui.col(a);
        left.addView(up);
        Net.POOL.execute(() -> {
            String css = Net.sync("cs-pl-240", "https://api.steampowered.com/ISteamUserStats/GetNumberOfCurrentPlayers/v1/?appid=240", null, 5 * 60_000);
            String cs2 = Net.sync("cs-pl-730", "https://api.steampowered.com/ISteamUserStats/GetNumberOfCurrentPlayers/v1/?appid=730", null, 5 * 60_000);
            String st = Net.sync("steamstat", "https://crowbar.steamstat.us/gravity.json", null, 5 * 60_000);
            Net.MAIN.post(() -> {
                pl.removeAllViews();
                pl.addView(players("Counter-Strike: Source", css));
                pl.addView(players("Counter-Strike 2", cs2));
                try {
                    JSONObject j = new JSONObject(st);
                    JSONArray services = j.optJSONArray("services");
                    int bad = 0; String cm = "";
                    for (int i = 0; services != null && i < services.length(); i++) {
                        JSONArray x = services.optJSONArray(i);
                        if (x == null) continue;
                        String id = x.optString(0), status = x.optString(1), txt = x.optString(2);
                        if ("cms".equals(id)) cm = txt;
                        if ("major".equals(status)) bad++;
                    }
                    pl.addView(card(bad == 0 ? "✅ Server Steam regolari" : "⚠️ " + bad + " servizi Steam con problemi", cm.isEmpty() ? "" : "Server di connessione: " + cm, bad == 0 ? Ui.GREEN : Ui.ORANGE, Ui.SURFACE));
                } catch (Exception e) { pl.addView(Ui.text(a, "Stato server Steam non disponibile ora", 11, Ui.FAINT)); }
                setUpdated(System.currentTimeMillis(), true);
            });
        });
        gaming(up, null, "CS: aggiornamenti", 8);
        gaming(right, "📰 Notizie Counter-Strike (in italiano)", "Counter-Strike", 12);
    }

    /** Server CS2 italiani (nome con ITA/Italia) con giocatori e mappa, e i datacenter Valve vicini all'Italia con il carico. */
    private void csServers(LinearLayout box) {
        box.addView(SportViews.section(a, "🇮🇹 Server italiani di CS2"));
        TextView wait = Ui.text(a, "Cerco i server…", 11, Ui.FAINT);
        box.addView(wait);
        Backend.api("/api/csservers", 5 * 60_000, (o, s) -> {
            box.removeAllViews();
            box.addView(SportViews.section(a, "🇮🇹 Server italiani di CS2"));
            JSONArray sv = o != null ? o.optJSONArray("servers") : null;
            if (sv == null || sv.length() == 0) box.addView(Ui.text(a, o == null ? "Elenco non disponibile ora" : "Nessun server italiano online in questo momento", 11, Ui.FAINT));
            int on = 0, pl = 0;
            for (int i = 0; sv != null && i < sv.length(); i++) { if (sv.optJSONObject(i).optInt("players") > 0) on++; pl += sv.optJSONObject(i).optInt("players"); }
            if (sv != null && sv.length() > 0) box.addView(Ui.bold(a, sv.length() + " server online · " + on + " con gente · " + pl + " giocatori", 12, Ui.GREEN));
            for (int i = 0; sv != null && i < Math.min(15, sv.length()); i++) {
                JSONObject x = sv.optJSONObject(i);
                LinearLayout r = Ui.row(a);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(8), dp(4), dp(8), dp(4));
                Ui.focusable(r, 8, Ui.SURFACE);
                int p = x.optInt("players"), m = x.optInt("max");
                double fill = m > 0 ? p / (double) m : 0;
                LinearLayout t = Ui.col(a);
                t.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 12, Ui.TEXT)));
                t.addView(Ui.oneLine(Ui.text(a, "🗺 " + x.optString("map") + (x.optInt("bots") > 0 ? " · " + x.optInt("bots") + " bot" : "") + (x.optBoolean("secure") ? " · VAC" : ""), 10, Ui.MUTED)));
                r.addView(t, Ui.weightW(1));
                r.addView(Ui.bold(a, p + "/" + m, 13, p == 0 ? Ui.FAINT : fill >= 0.9 ? Ui.ORANGE : Ui.GREEN));
                LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, dp(4));
                box.addView(r, lp);
            }
            JSONArray dc = o != null ? o.optJSONArray("datacenters") : null;
            if (dc != null && dc.length() > 0) {
                box.addView(SportViews.section(a, "🛰 Server ufficiali Valve vicini all'Italia"));
                for (int i = 0; i < dc.length(); i++) {
                    JSONObject x = dc.optJSONObject(i);
                    String load = x.optString("load");
                    String cap = x.optString("capacity");
                    String l = load.equals("idle") ? "liberi" : load.equals("low") ? "carico basso" : load.equals("medium") ? "carico medio" : load.equals("high") ? "carico alto" : load.equals("full") ? "pieni" : load;
                    box.addView(Ui.text(a, (load.matches("high|full") ? "🟠 " : "🟢 ") + x.optString("name") + " · " + l + (cap.equals("full") || cap.isEmpty() ? "" : " · capacità " + cap), 11, Ui.TEXT));
                }
                JSONObject mm = o.optJSONObject("matchmaking");
                if (mm != null) box.addView(Ui.text(a, "🎯 Matchmaking: " + mm.optString("scheduler") + " · " + mm.optInt("online_players") + " in partita · " + mm.optInt("searching_players") + " in cerca · attesa media " + mm.optInt("search_seconds_avg") + " s", 11, Ui.MUTED));
            }
        });
    }

    /** Notizie tradotte in italiano dal server (titoli riscritti), dalla sezione Gaming. */
    private void gaming(LinearLayout p, String title, String key, int max) {
        Backend.api("/api/gaming", 15 * 60_000, (o, s) -> {
            JSONObject n = o != null ? o.optJSONObject("news") : null;
            JSONArray arr = n != null ? n.optJSONArray(key) : null;
            if (title != null) p.addView(SportViews.section(a, title));
            if (arr == null || arr.length() == 0) { p.addView(Ui.text(a, "Notizie non disponibili ora", 11, Ui.FAINT)); return; }
            for (int i = 0; i < Math.min(max, arr.length()); i++) {
                JSONObject x = arr.optJSONObject(i);
                Rss.Item it = new Rss.Item();
                it.title = x.optString("title"); it.link = x.optString("link"); it.source = x.optString("source"); it.time = x.optLong("time");
                View c = card(it.title, Ui.or(it.source, "") + " · " + Rss.ago(it.time), Ui.TEXT, Ui.SURFACE);
                c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
                p.addView(c);
            }
            setUpdated(System.currentTimeMillis(), true);
        });
    }

    /** I giochi dei tornei ESL (ESL FACEIT Group) con i giocatori online adesso su Steam. */
    private void eslGames(LinearLayout p) {
        p.addView(SportViews.section(a, "🎮 I giochi dei tornei ESL · giocatori online adesso"));
        final LinearLayout box = Ui.col(a);
        p.addView(box);
        final String[][] g = {{"730", "Counter-Strike 2", "ESL Pro League, IEM Katowice e Colonia"}, {"570", "Dota 2", "ESL One"},
                {"359550", "Rainbow Six Siege", "tornei ESL e FACEIT"}, {"578080", "PUBG: Battlegrounds", "tornei FACEIT"}};
        Net.POOL.execute(() -> {
            final int[] n = new int[g.length];
            for (int i = 0; i < g.length; i++) {
                try { n[i] = new JSONObject(Net.sync("pl-" + g[i][0], "https://api.steampowered.com/ISteamUserStats/GetNumberOfCurrentPlayers/v1/?appid=" + g[i][0], null, 5 * 60_000)).getJSONObject("response").optInt("player_count", -1); }
                catch (Exception e) { n[i] = -1; }
            }
            Net.MAIN.post(() -> {
                Integer[] ord = {0, 1, 2, 3};
                java.util.Arrays.sort(ord, (x, y) -> Integer.compare(n[y], n[x]));
                int rank = 1;
                for (int i : ord) box.addView(card((rank++) + ". " + g[i][1] + (n[i] >= 0 ? String.format(Locale.ITALY, " · %,d online", n[i]) : ""), g[i][2], Ui.ACCENT, Ui.SURFACE));
                box.addView(Ui.text(a, "Anche StarCraft II (ESL SC2 Masters), che non è su Steam.", 10, Ui.FAINT));
            });
        });
    }

    private View players(String name, String body) {
        int n = -1;
        try { n = new JSONObject(body).getJSONObject("response").optInt("player_count", -1); } catch (Exception ignored) { }
        return card(name, n >= 0 ? String.format(Locale.ITALY, "%,d giocatori online adesso", n) : "dato non disponibile", Ui.ACCENT, Ui.SURFACE);
    }

    // ------------------------------------------------------------------ ESL e tornei

    private void esl() {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        left.addView(Ui.bold(a, "📺 Dove guardarle: Twitch (canali ESL CS, BLAST, PGL) e YouTube · in italiano spesso in co-streaming su Twitch", 12, Ui.ACCENT));
        left.addView(Ui.space(a, 1, 6));
        Backend.api("/api/data?name=esports", 30 * 60_000, (o, s) -> {
            JSONArray m = o != null ? o.optJSONArray("matches") : null;
            left.removeViews(2, Math.max(0, left.getChildCount() - 2));
            if (m == null || m.length() == 0) { left.addView(Ui.text(a, "Calendario partite in arrivo (si aggiorna da GitHub ogni 3 ore)", 11, Ui.FAINT)); return; }
            setUpdated(o.optLong("at", s), true);
            SimpleDateFormat f = new SimpleDateFormat("EEE d MMM · HH:mm", Locale.ITALY);
            long now = System.currentTimeMillis();
            String lastDay = "";
            for (int i = 0; i < m.length(); i++) {
                JSONObject x = m.optJSONObject(i);
                long t = x.optLong("time");
                if (t < now - 4 * 3600_000L) continue;
                String day = new SimpleDateFormat("EEEE d MMMM", Locale.ITALY).format(new Date(t));
                if (!day.equals(lastDay)) { lastDay = day; left.addView(SportViews.section(a, day)); }
                boolean live = t <= now && t > now - 3 * 3600_000L;
                JSONArray st = x.optJSONArray("streams");
                String streams = st != null && st.length() > 0 ? " · twitch.tv/" + st.optString(0) : "";
                left.addView(card((live ? "● " : "") + x.optString("a") + "  vs  " + x.optString("b") + (x.optString("score").isEmpty() || !live ? "" : "  " + x.optString("score")),
                        (live ? "IN CORSO · " : f.format(new Date(t)) + " · ") + x.optString("event") + (x.optString("stage").isEmpty() ? "" : " · " + x.optString("stage").replaceAll(" - Bo\\d", "")) + (x.optInt("bo") > 0 ? " · Bo" + x.optInt("bo") : "") + streams,
                        live ? Ui.RED : Ui.TEXT, live ? 0xFF2A1A1C : Ui.SURFACE));
            }
        });
        eslGames(right);
        gaming(right, "📰 ESL, IEM e Major (in italiano)", "ESL e tornei", 12);
    }
}
