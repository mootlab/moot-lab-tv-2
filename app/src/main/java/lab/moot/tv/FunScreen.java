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

import java.util.Calendar;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Svago: film e serie più visti (Top 10 Netflix Italia ufficiale + classifiche per piattaforma), al cinema e in uscita
 * in streaming, film stasera in TV, Top Spotify Italia, idee di film per la famiglia secondo la stagione.
 */
public class FunScreen extends Screen {

    private static final int RED = 0xFFE50914;
    private LinearLayout body;
    private final TextView[] tabs = new TextView[5];
    private int tab;
    private View first;
    private long loadedAt;
    private JSONObject fun, epg;
    private List<Rss.Item> news;

    public FunScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🍿 Film, serie e musica", "Più visti in Italia · al cinema e in uscita · stasera in TV · Spotify · idee per la famiglia", RED));
        LinearLayout bar = Ui.row(a);
        String[] n = {"🔥 Più visti", "🎬 Cinema e uscite", "🌙 Film stasera in TV", "🎵 Spotify Italia", "👨‍👩‍👦 Idee famiglia"};
        for (int i = 0; i < n.length; i++) {
            final int k = i;
            tabs[i] = Ui.chip(a, n[i], v -> { tab = k; render(); });
            bar.addView(tabs[i]);
            bar.addView(Ui.space(a, 8, 1));
        }
        first = tabs[0];
        main.addView(bar);
        main.addView(Ui.space(a, 1, 10));
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFocusable(false);
        body = Ui.col(a);
        sv.addView(body);
        main.addView(sv, Ui.weightV(1));
        body.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 20 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/data?name=fun", 60 * 60_000, (o, s) -> { fun = o; setUpdated(o != null ? o.optLong("at", s) : s, o != null); render(); });
        Backend.api("/api/epg", 30 * 60_000, (o, s) -> { epg = o; if (tab == 2) render(); });
        Backend.api("/api/news?topic=" + Net.enc("Cinema & serie"), 15 * 60_000, (o, s) -> { news = NewsScreen.fromJson(o); if (tab == 1) render(); });
    }

    private void render() {
        body.removeAllViews();
        for (int i = 0; i < tabs.length; i++) tabs[i].setTextColor(i == tab ? Ui.ACCENT : Ui.TEXT);
        switch (tab) {
            case 0: top(); break;
            case 1: cinema(); break;
            case 2: tonight(); break;
            case 3: spotify(); break;
            default: family();
        }
    }

    static int platColor(String p) {
        String s = p.toLowerCase(Locale.ROOT);
        if (s.contains("netflix")) return 0xFFE50914;
        if (s.contains("prime") || s.contains("amazon")) return 0xFF00A8E1;
        if (s.contains("disney")) return 0xFF113CCF;
        if (s.contains("apple")) return 0xFF555555;
        if (s.contains("paramount")) return 0xFF0064FF;
        if (s.contains("now") || s.contains("sky")) return 0xFF6B21A8;
        if (s.contains("max") || s.contains("hbo")) return 0xFF002BE7;
        return Ui.SURFACE_2;
    }

    private LinearLayout panel(String title, String platform) {
        LinearLayout p = Ui.panel(a);
        LinearLayout h = Ui.row(a);
        h.setGravity(Gravity.CENTER_VERTICAL);
        if (platform != null) { h.addView(Ui.badge(a, platform, platColor(platform), 0xFFFFFFFF)); h.addView(Ui.space(a, 8, 1)); }
        h.addView(Ui.bold(a, title, 15, Ui.TEXT));
        p.addView(h);
        p.addView(Ui.space(a, 1, 6));
        return p;
    }

    private View item(int rank, String title, String sub) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(6), dp(3), dp(6), dp(3));
        Ui.focusable(r, 8, Ui.SURFACE);
        r.addView(Ui.bold(a, String.valueOf(rank), 13, rank <= 3 ? Ui.ACCENT : Ui.MUTED), new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout t = Ui.col(a);
        t.addView(Ui.oneLine(Ui.bold(a, title, 13, Ui.TEXT)));
        if (sub != null && !sub.isEmpty()) t.addView(Ui.oneLine(Ui.text(a, sub, 11, Ui.MUTED)));
        r.addView(t, Ui.weightW(1));
        return r;
    }

    private void grid(List<View> panels) {
        LinearLayout row = null;
        for (int i = 0; i < panels.size(); i++) {
            if (i % 3 == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); body.addView(row); body.addView(Ui.space(a, 1, 10)); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i % 3 > 0) lp.setMargins(dp(10), 0, 0, 0);
            row.addView(panels.get(i), lp);
        }
        int pad = panels.size() % 3;
        for (int k = pad; pad != 0 && k < 3; k++) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1); lp.setMargins(dp(10), 0, 0, 0); row.addView(new View(a), lp); }
    }

    private void top() {
        List<View> ps = new java.util.ArrayList<>();
        JSONObject nf = fun != null ? fun.optJSONObject("netflix") : null;
        JSONObject pl0 = fun != null ? fun.optJSONObject("platforms") : null;
        if (pl0 != null && pl0.has("Netflix")) nf = null; // c'è la classifica con i titoli italiani: uso quella
        if (nf != null) {
            for (String[] k : new String[][]{{"series", "Serie più viste in Italia"}, {"films", "Film più visti in Italia"}}) {
                LinearLayout p = panel(k[1], "Netflix");
                JSONArray l = nf.optJSONArray(k[0]);
                for (int i = 0; l != null && i < l.length(); i++) {
                    JSONObject x = l.optJSONObject(i);
                    p.addView(item(x.optInt("rank"), x.optString("title"), (x.optString("season").isEmpty() ? "" : x.optString("season") + " · ") + x.optInt("weeks") + (x.optInt("weeks") == 1 ? " settimana" : " settimane") + " in classifica"));
                }
                p.addView(Ui.text(a, "Classifica ufficiale Netflix, settimana del " + nf.optString("week"), 10, Ui.FAINT));
                ps.add(p);
            }
        }
        JSONObject pl = fun != null ? fun.optJSONObject("platforms") : null;
        if (pl != null) {
            for (Iterator<String> it = pl.keys(); it.hasNext(); ) {
                String k = it.next();
                if (k.equals("Netflix") && nf != null) continue;
                LinearLayout p = panel("Più visti in Italia", k);
                JSONArray l = pl.optJSONArray(k);
                for (int i = 0; l != null && i < l.length(); i++) {
                    String[] t = l.optString(i).split(" · ", 2);
                    p.addView(item(i + 1, t[0], t.length > 1 ? t[1] : null));
                }
                p.addView(Ui.text(a, "Popolarità in Italia (JustWatch), titoli italiani", 10, Ui.FAINT));
                ps.add(p);
            }
        }
        if (ps.isEmpty()) { body.addView(empty("Classifiche in arrivo: si aggiornano da GitHub ogni 3 ore.")); return; }
        grid(ps);
    }

    private void cinema() {
        if (news == null || news.isEmpty()) { body.addView(empty("Carico cinema e uscite…")); return; }
        TextView t = Ui.text(a, "Al cinema questa settimana, box office e cosa arriva su Netflix, Prime Video, Disney+, NOW e Apple TV+.", 12, Ui.MUTED);
        t.setPadding(dp(4), 0, 0, dp(8));
        body.addView(t);
        for (Rss.Item it : news) {
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(c, 10, Ui.SURFACE);
            String low = (it.title + " " + it.summary).toLowerCase(Locale.ROOT);
            LinearLayout h = Ui.row(a);
            h.setGravity(Gravity.CENTER_VERTICAL);
            for (String p : new String[]{"Netflix", "Prime Video", "Disney+", "Apple TV", "NOW", "Paramount+", "Cinema"}) {
                if (low.contains(p.toLowerCase(Locale.ROOT)) || (p.equals("Cinema") && (low.contains("al cinema") || low.contains("box office") || low.contains("in sala")))) {
                    h.addView(Ui.badge(a, p, p.equals("Cinema") ? 0xFF8E7CFF : platColor(p), 0xFFFFFFFF));
                    h.addView(Ui.space(a, 6, 1));
                }
            }
            h.addView(Ui.lines(Ui.bold(a, it.title, 14, Ui.TEXT), 2), Ui.weightW(1));
            c.addView(h);
            c.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 11, Ui.MUTED)));
            c.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            body.addView(c, lp);
        }
    }

    private void tonight() {
        JSONArray ch = epg != null ? epg.optJSONArray("channels") : null;
        if (ch == null) { body.addView(empty("Carico la guida TV…")); return; }
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 20); c.set(Calendar.MINUTE, 25); c.set(Calendar.SECOND, 0);
        long from = c.getTimeInMillis(), to = from + 110 * 60_000L;
        List<View> rows = new java.util.ArrayList<>();
        for (int i = 0; i < ch.length(); i++) {
            JSONObject x = ch.optJSONObject(i);
            String g = x.optString("g");
            JSONArray p = x.optJSONArray("p");
            for (int k = 0; p != null && k < p.length(); k++) {
                JSONArray e = p.optJSONArray(k);
                long st = e.optLong(0), en = e.optLong(1);
                if (st < from || st > to || en - st < 75 * 60_000L) continue;
                String cat = e.optString(3).toLowerCase(Locale.ROOT);
                boolean film = cat.contains("film") || cat.contains("movie") || g.equals("Sky Cinema") || (g.equals("Film e serie") && en - st >= 85 * 60_000L);
                if (!film) continue;
                LinearLayout r = Ui.row(a);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(10), dp(6), dp(10), dp(6));
                Ui.focusable(r, 8, Ui.SURFACE);
                r.addView(Ui.bold(a, new java.text.SimpleDateFormat("HH:mm", Locale.ITALY).format(new java.util.Date(st)), 13, Ui.ACCENT), new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
                r.addView(Ui.badge(a, x.optString("name"), g.startsWith("Sky") ? 0xFF1C3D7A : Ui.SURFACE_2, Ui.TEXT));
                r.addView(Ui.space(a, 10, 1));
                LinearLayout t = Ui.col(a);
                t.addView(Ui.oneLine(Ui.bold(a, e.optString(2), 14, Ui.TEXT)));
                if (!e.optString(4).isEmpty()) t.addView(Ui.lines(Ui.text(a, e.optString(4), 11, Ui.MUTED), 2));
                r.addView(t, Ui.weightW(1));
                rows.add(r);
                break;
            }
        }
        if (rows.isEmpty()) { body.addView(empty("Nessun film in prima serata trovato nella guida.")); return; }
        body.addView(Ui.text(a, "Film che iniziano tra le 20:25 e le 22:15, in chiaro e su Sky Cinema", 12, Ui.MUTED));
        for (View r : rows) { LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); lp.setMargins(0, dp(6), 0, 0); body.addView(r, lp); }
    }

    private void spotify() {
        JSONArray s = fun != null ? fun.optJSONArray("spotify") : null;
        if (s == null || s.length() == 0) { body.addView(empty("Classifica Spotify in arrivo.")); return; }
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        int per = (s.length() + 1) / 2;
        for (int c = 0; c < 2; c++) {
            LinearLayout p = panel(c == 0 ? "Top Spotify Italia · oggi" : "…", c == 0 ? "Spotify" : null);
            for (int i = c * per; i < Math.min(s.length(), (c + 1) * per); i++) {
                JSONObject x = s.optJSONObject(i);
                p.addView(item(x.optInt("rank"), x.optString("title"), x.optString("artist")));
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (c == 1) lp.setMargins(dp(10), 0, 0, 0);
            cols.addView(p, lp);
        }
        body.addView(cols);
        body.addView(Ui.text(a, "Ascolti giornalieri Spotify in Italia (kworb.net)", 10, Ui.FAINT));
    }

    /** {titolo, piattaforma o "", perché}: scelte per stagione, adatte a vedere con i bimbi. */
    private static final String[][][] FAMILY = {
            // 0 inverno (gen–feb)
            {{"Frozen – Il regno di ghiaccio", "Disney+", "neve e canzoni"}, {"Paddington", "", "dolcissimo, per tutti"}, {"Kung Fu Panda", "", "risate e coraggio"}, {"Ralph Spaccatutto", "Disney+", "videogiochi e amicizia"}, {"La bella e la bestia", "Disney+", "il classico"}},
            // 1 primavera (mar–mag)
            {{"Il mio vicino Totoro", "Netflix", "natura e magia, Studio Ghibli"}, {"Up", "Disney+", "avventura e casette volanti"}, {"Zootropolis", "Disney+", "giallo per bambini"}, {"Il re leone", "Disney+", "il cerchio della vita"}, {"Peter Rabbit", "", "in campagna"}},
            // 2 estate (giu–ago)
            {{"Luca", "Disney+", "estate in Liguria"}, {"Alla ricerca di Nemo", "Disney+", "mare e papà coraggiosi"}, {"Oceania", "Disney+", "isole e avventura"}, {"Cars", "Disney+", "motori"}, {"Madagascar", "", "risate"}},
            // 3 autunno (set–nov)
            {{"Coco", "Disney+", "musica e famiglia"}, {"Inside Out", "Disney+", "le emozioni"}, {"Hotel Transylvania", "", "Halloween per piccoli"}, {"Ratatouille", "Disney+", "cucina"}, {"Wall·E", "Disney+", "robot e pianeta"}},
            // 4 Natale (dicembre)
            {{"Klaus – I segreti del Natale", "Netflix", "animazione bellissima"}, {"Mamma, ho perso l'aereo", "Disney+", "il classico di Natale"}, {"Polar Express", "", "il treno di Natale"}, {"Il Grinch (2018)", "", "cartone per piccoli"}, {"Elf", "", "risate"}, {"Arthur Christmas", "", "come arrivano i regali"}},
    };

    private void family() {
        int m = Calendar.getInstance().get(Calendar.MONTH) + 1;
        int s = m == 12 ? 4 : m <= 2 ? 0 : m <= 5 ? 1 : m <= 8 ? 2 : 3;
        String[] names = {"d'inverno", "di primavera", "d'estate", "d'autunno", "di Natale"};
        LinearLayout p = panel("Idee per una serata in famiglia " + names[s], null);
        for (int i = 0; i < FAMILY[s].length; i++) {
            String[] f = FAMILY[s][i];
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(8), dp(5), dp(8), dp(5));
            Ui.focusable(r, 8, Ui.SURFACE);
            r.addView(Ui.bold(a, f[0], 15, Ui.TEXT), Ui.weightW(1));
            r.addView(Ui.text(a, f[2], 12, Ui.MUTED));
            r.addView(Ui.space(a, 10, 1));
            if (!f[1].isEmpty()) r.addView(Ui.badge(a, f[1], platColor(f[1]), 0xFFFFFFFF));
            p.addView(r);
        }
        p.addView(Ui.text(a, "Le piattaforme possono cambiare: se non lo trovi, cercalo su JustWatch.", 10, Ui.FAINT));
        body.addView(p);
    }
}
