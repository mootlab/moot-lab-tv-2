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
import java.util.Locale;

/**
 * Guida TV dei canali in chiaro: "Stasera" (prima serata di ogni canale) e "Adesso" (in onda e a seguire).
 * Selezionando un canale, a destra compare la programmazione della giornata. Dati aggiornati da GitHub ogni 3 ore.
 */
public class TvGuideScreen extends Screen {

    private static final int GOLD = 0xFFFFC857;
    private LinearLayout list, right;
    private final java.util.List<TextView> modeChips = new java.util.ArrayList<>();
    private int mode = 0; // 0 stasera, 1 adesso
    private int filter = 0; // 0 tutti, 1 chiaro, 2 Sky, 3 film, 4 sport

    /** I programmi di punta di Sky (e TV8) da mettere in evidenza: inizio del titolo, minuscolo. */
    private static final String[] SKY_SHOWS = {"masterchef", "pechino express", "x factor", "hell's kitchen", "italia's got talent", "alessandro borghese",
            "4 ristoranti", "cucine da incubo", "gomorra", "the white lotus", "the last of us", "house of the dragon", "call my agent",
            "a casa tutti bene", "e poi c'è cattelan", "bake off", "celebrity chef", "masterchef all stars", "pechino express"};

    /** Prima Fila non ha una guida pubblica: mostro le prime TV di Sky Cinema dalla guida e le uscite annunciate. */
    private void primaFila() {
        right.removeAllViews();
        right.addView(SportViews.section(a, "🎟 Prima Fila e prime visioni"));
        right.addView(Ui.text(a, "Sky non pubblica il palinsesto di Prima Fila (i film a noleggio cambiano ogni settimana): qui trovi le prime TV di Sky Cinema delle prossime 36 ore e le novità annunciate.", 11, Ui.MUTED));
        JSONArray ch = data != null ? data.optJSONArray("channels") : null;
        int n = 0;
        long now = System.currentTimeMillis();
        for (int i = 0; ch != null && i < ch.length(); i++) {
            JSONObject c = ch.optJSONObject(i);
            if (!c.optString("g").equals("Sky Cinema")) continue;
            JSONArray p = c.optJSONArray("p");
            for (int k = 0; p != null && k < p.length(); k++) {
                JSONArray x = p.optJSONArray(k);
                String d = (x.optString(4) + " " + x.optString(2)).toLowerCase(Locale.ITALY);
                if (x.optLong(1) < now || !(d.contains("prima tv") || d.contains("prima visione") || d.contains("in prima"))) continue;
                LinearLayout r = Ui.col(a);
                r.setPadding(dp(8), dp(5), dp(8), dp(5));
                Ui.focusable(r, 8, Ui.SURFACE);
                r.addView(Ui.oneLine(Ui.bold(a, x.optString(2), 13, Ui.TEXT)));
                r.addView(Ui.oneLine(Ui.text(a, Espn.when(x.optLong(0)) + " · " + c.optInt("n") + " " + c.optString("name"), 11, GOLD)));
                right.addView(r);
                right.addView(Ui.space(a, 1, 4));
                n++;
            }
        }
        if (n == 0) right.addView(Ui.text(a, "Nessuna prima TV segnalata nella guida delle prossime 36 ore.", 11, Ui.FAINT));
        final LinearLayout box = Ui.col(a);
        right.addView(box);
        Net.POOL.execute(() -> {
            String f = Rss.googleNews("(\"Prima Fila\" OR \"Sky Cinema\" OR \"Sky Primafila\") (film OR prima visione OR novità) when:14d");
            java.util.List<Rss.Item> it = Rss.parse(Net.sync("news-" + f, f, null, 30 * 60_000), "");
            Net.MAIN.post(() -> {
                box.addView(SportViews.section(a, "📰 Novità Sky Cinema e Prima Fila"));
                for (int i = 0; i < Math.min(8, it.size()); i++) {
                    Rss.Item x = it.get(i);
                    TextView t = Ui.lines(Ui.text(a, "• " + x.title, 12, Ui.TEXT), 2);
                    t.setPadding(0, dp(3), 0, dp(3));
                    Ui.focusable(t, 6, Ui.BG);
                    t.setOnClickListener(v -> a.open(new ArticleScreen(a, x)));
                    box.addView(t);
                }
            });
        });
    }
    private final java.util.List<TextView> filterChips = new java.util.ArrayList<>();

    private boolean keep(String g) {
        boolean pay = g.startsWith("Sky") || g.startsWith("Eurosport");
        switch (filter) {
            case 1: return !pay;
            case 2: return g.startsWith("Sky");
            case 3: return g.equals("Film e serie") || g.equals("Sky Cinema");
            case 4: return g.equals("Sport") || g.equals("Sky Sport") || g.startsWith("Eurosport");
            default: return true;
        }
    }
    private JSONObject data;
    private long loadedAt;
    private View first;

    public TvGuideScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Guida TV", "OK su un canale per la giornata · a destra OK su un programma per la scheda · 🍿 Prossimamente per le uscite", GOLD));
        LinearLayout bar = Ui.row(a);
        String[] modes = {"🌙 Stasera in TV", "▶ In onda adesso"};
        for (int i = 0; i < modes.length; i++) {
            final int m = i;
            TextView t = Ui.chip(a, modes[i], v -> { mode = m; paintModes(); render(); });
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(8), 0);
            bar.addView(t, p);
            modeChips.add(t);
        }
        bar.addView(Ui.space(a, 12, 1));
        String[] fl = {"Tutti", "📺 In chiaro", "📡 Sky", "🎬 Film", "⚽ Sport"};
        for (int i = 0; i < fl.length; i++) {
            final int f = i;
            TextView t = Ui.chip(a, fl[i], v -> { filter = f; paintModes(); render(); });
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            bar.addView(t, p);
            filterChips.add(t);
        }
        bar.addView(Ui.chip(a, "🎟 Prime TV", v -> primaFila()));
        bar.addView(Ui.space(a, 6, 1));
        bar.addView(Ui.chip(a, "🍿 Prossimamente", v -> a.open(new UpcomingScreen(a))));
        android.widget.HorizontalScrollView hb = new android.widget.HorizontalScrollView(a);
        hb.setHorizontalScrollBarEnabled(false);
        hb.setFocusable(false);
        hb.addView(bar);
        main.addView(hb);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        list = Ui.col(a);
        ScrollView ls = new ScrollView(a);
        ls.setFocusable(false);
        ls.setVerticalScrollBarEnabled(false);
        ls.addView(list);
        cols.addView(ls, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.7f));
        cols.addView(Ui.space(a, 12, 1));
        right = Ui.col(a);
        ScrollView rs = new ScrollView(a);
        rs.setFocusable(false);
        rs.setVerticalScrollBarEnabled(false);
        rs.addView(right);
        cols.addView(rs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        main.addView(cols, Ui.weightV(1));
        // dopo le 23 ha più senso "adesso"
        if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 23 || Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < 6) mode = 1;
        paintModes();
        list.addView(empty("Carico la guida TV…"));
        return root;
    }

    @Override public View firstFocus() { return first != null ? first : modeChips.get(mode); }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 15 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/epg", 30 * 60_000, (o, saved) -> {
            if (o == null) return;
            data = o;
            setUpdated(o.optLong("at", saved), true);
            render();
        });
        Backend.api("/api/tvshows", 6 * 3600_000L, (o, saved) -> {
            if (o == null) return;
            shows = o.optJSONArray("shows");
            if (data != null) render();
        });
    }

    private JSONArray shows;

    /** la scheda del programma il cui nome comincia come il titolo in guida */
    private JSONObject showFor(String title) {
        String t = title.toLowerCase(Locale.ITALY);
        for (int i = 0; shows != null && i < shows.length(); i++) {
            JSONObject s = shows.optJSONObject(i);
            if (t.startsWith(s.optString("q"))) return s;
            JSONArray alt = s.optJSONArray("alt");
            for (int k = 0; alt != null && k < alt.length(); k++) if (t.startsWith(alt.optString(k))) return s;
        }
        return null;
    }

    /** "tra X giorni inizia…" e i programmi che seguiamo, cliccabili */
    private void ourShows() {
        if (shows == null || shows.length() == 0) return;
        list.addView(SportViews.section(a, "⭐ I programmi che seguiamo · OK per la scheda"));
        LinearLayout row = Ui.row(a);
        for (int i = 0; i < shows.length(); i++) {
            JSONObject s = shows.optJSONObject(i);
            String st = s.optString("state");
            TextView c = Ui.chip(a, s.optString("emoji") + " " + s.optString("title").replace("Alessandro Borghese – ", "") + (st.equals("in onda") ? " ●" : ""), v -> a.open(new ShowScreen(a, s, data)));
            if (first == null) first = c;
            row.addView(c);
            row.addView(Ui.space(a, 6, 1));
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        list.addView(hs);
        for (int i = 0; i < shows.length(); i++) {
            JSONObject s = shows.optJSONObject(i);
            String cd = s.optString("countdown");
            if (cd.isEmpty() && !s.optString("startNote").isEmpty() && "annunciata".equals(s.optString("state"))) cd = s.optString("title") + ": " + s.optString("startNote");
            if (cd.isEmpty()) continue;
            TextView t = Ui.oneLine(Ui.bold(a, "📅 " + cd.substring(0, 1).toUpperCase(Locale.ITALY) + cd.substring(1), 13, 0xFFFFE08A));
            t.setPadding(dp(8), dp(3), dp(8), dp(3));
            list.addView(t);
        }
        list.addView(Ui.space(a, 1, 6));
    }

    private void paintModes() {
        for (int i = 0; i < modeChips.size(); i++) {
            TextView t = modeChips.get(i);
            t.setTextColor(i == mode ? 0xFF000000 : Ui.TEXT);
            Ui.focusable(t, 18, i == mode ? GOLD : Ui.SURFACE_2);
        }
        for (int i = 0; i < filterChips.size(); i++) {
            TextView t = filterChips.get(i);
            t.setTextColor(i == filter ? 0xFF000000 : Ui.TEXT);
            Ui.focusable(t, 18, i == filter ? 0xFF4FA3FF : Ui.SURFACE_2);
        }
    }

    private static String hm(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    /** Programma di prima serata: il primo che inizia tra le 20:25 e le 22:00 di oggi. */
    private static JSONArray primeTime(JSONArray p) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 20); c.set(Calendar.MINUTE, 25); c.set(Calendar.SECOND, 0);
        long from = c.getTimeInMillis();
        c.set(Calendar.HOUR_OF_DAY, 22); c.set(Calendar.MINUTE, 0);
        long to = c.getTimeInMillis();
        for (int i = 0; i < p.length(); i++) {
            JSONArray x = p.optJSONArray(i);
            if (x.optLong(0) >= from && x.optLong(0) <= to) return x;
        }
        // se nessuno inizia in quella finestra, quello in onda alle 21:15
        c.set(Calendar.HOUR_OF_DAY, 21); c.set(Calendar.MINUTE, 15);
        long at = c.getTimeInMillis();
        for (int i = 0; i < p.length(); i++) {
            JSONArray x = p.optJSONArray(i);
            if (x.optLong(0) <= at && x.optLong(1) > at) return x;
        }
        return null;
    }

    private static int nowIndex(JSONArray p) {
        long now = System.currentTimeMillis();
        for (int i = 0; i < p.length(); i++) {
            JSONArray x = p.optJSONArray(i);
            if (x.optLong(0) <= now && x.optLong(1) > now) return i;
        }
        return -1;
    }

    private void render() {
        list.removeAllViews();
        first = null;
        JSONArray ch = data != null ? data.optJSONArray("channels") : null;
        if (ch == null || ch.length() == 0) {
            list.addView(empty("Guida TV in preparazione: si aggiorna da GitHub ogni 3 ore"));
            return;
        }
        if (mode == 0 && (filter == 0 || filter == 2)) ourShows();
        // ---- in primo piano su Sky: i programmi da seguire nelle prossime 36 ore, in ordine di orario
        if (filter == 0 || filter == 2) {
            java.util.List<Object[]> hl = new java.util.ArrayList<>();
            long now = System.currentTimeMillis();
            for (int i = 0; i < ch.length(); i++) {
                JSONObject c = ch.optJSONObject(i);
                JSONArray p = c.optJSONArray("p");
                for (int k = 0; p != null && k < p.length(); k++) {
                    JSONArray x = p.optJSONArray(k);
                    if (x.optLong(1) < now) continue;
                    String t = x.optString(2).toLowerCase(Locale.ITALY);
                    for (String show : SKY_SHOWS) if (t.startsWith(show)) { hl.add(new Object[]{x.optLong(0), x.optString(2), c.optInt("n"), c.optString("name"), x.optLong(0) <= now}); break; }
                }
            }
            java.util.Collections.sort(hl, (q, w) -> Long.compare((Long) q[0], (Long) w[0]));
            if (!hl.isEmpty()) {
                list.addView(SportViews.section(a, "⭐ In primo piano su Sky e TV8"));
                java.util.Set<String> seen = new java.util.HashSet<>();
                int n = 0;
                for (Object[] h : hl) {
                    if (!seen.add(h[1] + "|" + h[2]) || n >= 8) continue;
                    n++;
                    LinearLayout r = Ui.row(a);
                    r.setGravity(Gravity.CENTER_VERTICAL);
                    r.setPadding(dp(8), dp(5), dp(8), dp(5));
                    Ui.focusable(r, 8, 0xFF2A2412);
                    if (first == null) first = r;
                    boolean on = (Boolean) h[4];
                    r.addView(Ui.bold(a, on ? "● ORA" : Espn.when((Long) h[0]), 12, on ? Ui.RED : GOLD), new LinearLayout.LayoutParams(dp(120), ViewGroup.LayoutParams.WRAP_CONTENT));
                    r.addView(Ui.oneLine(Ui.bold(a, (String) h[1], 13, Ui.TEXT)), Ui.weightW(1));
                    r.addView(Ui.text(a, "canale " + h[2] + " · " + h[3], 11, Ui.MUTED));
                    final JSONObject sh = showFor((String) h[1]);
                    if (sh != null) r.setOnClickListener(v -> a.open(new ShowScreen(a, sh, data)));
                    list.addView(r);
                    list.addView(Ui.space(a, 1, 3));
                }
            }
        }
        String lastGroup = "";
        for (int i = 0; i < ch.length(); i++) {
            JSONObject c = ch.optJSONObject(i);
            JSONArray p = c.optJSONArray("p");
            if (p == null || p.length() == 0) continue;
            String g = c.optString("g");
            if (!keep(g)) continue;
            if (!g.equals(lastGroup)) { lastGroup = g; list.addView(SportViews.section(a, shortGroup(g))); }
            list.addView(row(c, p));
            list.addView(Ui.space(a, 1, 3));
        }
        if (right.getChildCount() == 0) {
            right.addView(SportViews.section(a, "Programmazione"));
            right.addView(Ui.text(a, "Scegli un canale a sinistra per vedere tutta la giornata.", 12, Ui.MUTED));
        }
    }

    private View row(JSONObject c, JSONArray p) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(8), dp(5), dp(8), dp(5));
        Ui.focusable(r, 8, Ui.SURFACE);
        if (first == null) first = r;
        TextView num = Ui.bold(a, String.valueOf(c.optInt("n")), 13, GOLD);
        num.setGravity(Gravity.CENTER);
        r.addView(num, new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.oneLine(Ui.bold(a, c.optString("name"), 13, Ui.TEXT)), new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout t = Ui.col(a);
        if (mode == 0) {
            JSONArray x = primeTime(p);
            if (x != null) {
                t.addView(Ui.oneLine(Ui.bold(a, hm(x.optLong(0)) + "  " + x.optString(2), 13, Ui.TEXT)));
                String cat = x.optString(3);
                int idx = indexOf(p, x);
                JSONArray nx = idx >= 0 && idx + 1 < p.length() ? p.optJSONArray(idx + 1) : null;
                String sub = (cat.isEmpty() ? "" : cat + " · ") + (nx != null ? "poi " + hm(nx.optLong(0)) + " " + nx.optString(2) : "");
                if (!sub.isEmpty()) t.addView(Ui.oneLine(Ui.text(a, sub, 10, Ui.MUTED)));
            } else t.addView(Ui.text(a, "Programmazione serale non disponibile", 11, Ui.FAINT));
        } else {
            int k = nowIndex(p);
            if (k >= 0) {
                JSONArray x = p.optJSONArray(k);
                t.addView(Ui.oneLine(Ui.bold(a, x.optString(2), 13, Ui.TEXT)));
                LinearLayout bar = Ui.row(a);
                bar.setBackground(Ui.round(Ui.SURFACE_2, dp(2)));
                long a0 = x.optLong(0), b0 = x.optLong(1), now = System.currentTimeMillis();
                int pct = (int) Math.max(2, Math.min(100, (now - a0) * 100 / Math.max(1, b0 - a0)));
                View fill = new View(a);
                fill.setBackground(Ui.round(GOLD, dp(2)));
                bar.addView(fill, new LinearLayout.LayoutParams(0, dp(4), pct));
                if (pct < 100) bar.addView(new View(a), new LinearLayout.LayoutParams(0, dp(4), 100 - pct));
                LinearLayout.LayoutParams bp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
                bp.setMargins(0, dp(3), 0, dp(2));
                t.addView(bar, bp);
                JSONArray nx = k + 1 < p.length() ? p.optJSONArray(k + 1) : null;
                t.addView(Ui.oneLine(Ui.text(a, hm(a0) + "–" + hm(b0) + (nx != null ? "  ·  poi " + hm(nx.optLong(0)) + " " + nx.optString(2) : ""), 10, Ui.MUTED)));
            } else t.addView(Ui.text(a, "In onda: non disponibile", 11, Ui.FAINT));
        }
        r.addView(t, Ui.weightW(1));
        r.setOnFocusChangeListener((v, has) -> { if (has) day(c, p); });
        r.setOnClickListener(v -> day(c, p));
        return r;
    }

    /** Nomi dei gruppi corti e chiari: "Film · Sky Cinema", "Sport · Sky", … */
    private static String shortGroup(String g) {
        switch (g) {
            case "Sky Cinema": return "🎬 Film · Sky Cinema";
            case "Film e serie": return "🎬 Film e serie · in chiaro";
            case "Sky Sport": return "⚽ Sport · Sky";
            case "Sport": return "⚽ Sport · in chiaro e DAZN";
            case "Sky": return "📡 Sky · intrattenimento";
            default:
                if (g.startsWith("Eurosport")) return "⚽ Sport · Eurosport";
                if (g.startsWith("Sky")) return "📡 " + g;
                return "📺 " + g;
        }
    }

    private static int indexOf(JSONArray p, JSONArray x) {
        for (int i = 0; i < p.length(); i++) if (p.optJSONArray(i).optLong(0) == x.optLong(0)) return i;
        return -1;
    }

    /** A destra: la programmazione di oggi (dalle 6) e di stanotte del canale scelto. */
    private void day(JSONObject c, JSONArray p) {
        right.removeAllViews();
        right.addView(SportViews.section(a, c.optInt("n") + " · " + c.optString("name")));
        Calendar start = Calendar.getInstance();
        if (start.get(Calendar.HOUR_OF_DAY) < 6) start.add(Calendar.DAY_OF_MONTH, -1);
        start.set(Calendar.HOUR_OF_DAY, 6); start.set(Calendar.MINUTE, 0); start.set(Calendar.SECOND, 0);
        long from = start.getTimeInMillis(), to = from + 24 * 3600_000L, now = System.currentTimeMillis();
        JSONArray prime = primeTime(p);
        for (int i = 0; i < p.length(); i++) {
            JSONArray x = p.optJSONArray(i);
            long a0 = x.optLong(0), b0 = x.optLong(1);
            if (b0 < from || a0 > to) continue;
            boolean onAir = a0 <= now && b0 > now, past = b0 <= now, isPrime = prime != null && a0 == prime.optLong(0);
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(6), dp(4), dp(6), dp(4));
            if (onAir) r.setBackground(Ui.round(0xFF2A2412, dp(6)));
            r.addView(Ui.bold(a, hm(a0), 12, onAir ? GOLD : past ? Ui.FAINT : Ui.MUTED), new LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout tx = Ui.col(a);
            tx.addView(Ui.lines(Ui.bold(a, (onAir ? "● " : isPrime ? "🌙 " : "") + x.optString(2), 12, past ? Ui.FAINT : Ui.TEXT), 2));
            String desc = x.optString(4);
            if (!desc.isEmpty() && !past) tx.addView(Ui.lines(Ui.text(a, desc, 10, Ui.MUTED), onAir || isPrime ? 3 : 1));
            r.addView(tx, Ui.weightW(1));
            if (!past) {
                // la scheda del programma: OK per leggerla in grande
                Ui.focusable(r, 6, onAir ? 0xFF2A2412 : Ui.BG);
                final String tt = x.optString(2), cat = x.optString(3), when = hm(a0) + "–" + hm(b0) + " · " + c.optInt("n") + " " + c.optString("name");
                final String dd = desc.isEmpty() ? "Nessuna descrizione nella guida." : desc;
                r.setOnClickListener(v -> a.open(new BigTextScreen(a, "📺 " + tt, when, new String[][]{{cat.isEmpty() ? "Il programma" : cat, dd}}, null)));
            }
            right.addView(r);
        }
    }
}
