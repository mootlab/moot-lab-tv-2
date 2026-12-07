package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Notizie stile Google News: una notizia principale grande + 10 compatte su due colonne, tutte visibili senza scorrere.
 * Feed diretti degli editori quando esistono, Google News per i temi locali. Doppioni eliminati.
 */
public class NewsScreen extends Screen {

    static final class Topic {
        final String name; final String[] feeds; final int color;
        Topic(String name, int color, String... feeds) { this.name = name; this.color = color; this.feeds = feeds; }
    }

    private static final Topic[] DEFINED = {
            new Topic("Sport", 0xFFFC4C02,
                    Rss.googleNews("(\"Serie A\" OR \"Formula 1\" OR MotoGP OR Sinner OR ciclismo) when:1d"),
                    "https://www.ansa.it/sito/notizie/sport/sport_rss.xml"),
            new Topic("Cucina", 0xFFE67E22,
                    Rss.googleNews("(ricetta OR ricette) when:7d"),
                    Rss.googleNews("(cucina OR chef OR ristoranti) (Verona OR Veneto OR italiana) when:7d")),
            new Topic("Verona", Ui.ACCENT,
                    Rss.googleNews("site:larena.it when:2d"),
                    Rss.googleNews("site:veronasera.it when:2d"),
                    Rss.googleNews("(site:daily.verona.network OR site:telenuovo.it OR site:veronaoggi.it OR site:verona-in.it) when:3d"),
                    Rss.googleNews("Verona (comune OR Tommasi OR traffico OR cantiere OR filobus OR quartiere) when:3d"),
                    "https://www.ansa.it/veneto/notizie/veneto_rss.xml"),
            new Topic("Italia", 0xFF4FA3FF,
                    "https://www.ansa.it/sito/notizie/topnews/topnews_rss.xml",
                    "https://news.google.com/rss?hl=it&gl=IT&ceid=IT:it"),
            new Topic("Mondo", 0xFF8E7CFF,
                    "https://www.ansa.it/sito/notizie/mondo/mondo_rss.xml",
                    Rss.googleNews("esteri when:1d")),
            new Topic("Hellas", Ui.BLUE,
                    "https://www.hellas1903.it/feed/",
                    Rss.googleNews("\"Hellas Verona\" when:7d"),
                    Rss.googleNews("Verona (site:hellaslive.it OR site:hellasverona.it OR site:sport.sky.it) when:14d")),
            new Topic("Eventi & bimbi", 0xFFFF7AB6,
                    Rss.googleNews("eventi Verona weekend when:14d"),
                    Rss.googleNews("(eventi OR mercatini OR sagra OR festa OR spettacolo) (Verona OR Lessinia OR Valpolicella OR Bardolino OR Peschiera OR Lazise OR Malcesine OR Soave OR Villafranca OR Legnago OR \"San Bonifacio\" OR \"Bussolengo\") when:14d"),
                    Rss.googleNews("Gardaland when:21d"),
                    Rss.googleNews("(bambini OR famiglie) Verona (eventi OR laboratori OR spettacolo) when:21d")),
            new Topic("Montagna", Ui.GREEN,
                    Rss.googleNews("(\"soccorso alpino\" OR CNSAS OR \"elisoccorso\") (Veneto OR Verona OR Lessinia OR Baldo OR Trentino OR Dolomiti) when:7d"),
                    Rss.googleNews("(valanga OR valanghe OR \"pericolo valanghe\" OR \"bollettino valanghe\") when:4d"),
                    Rss.googleNews("(rifugio OR rifugi) (Lessinia OR Baldo OR Carega OR Fraccaroli OR Dolomiti OR Veneto) when:14d"),
                    Rss.googleNews("(CAI OR sentiero OR sentieri OR ferrata) (Verona OR Lessinia OR Baldo OR Carega OR \"Piccole Dolomiti\") when:14d"),
                    Rss.googleNews("neve (Lessinia OR Baldo OR Dolomiti OR Veneto OR Trentino) when:3d")),
            new Topic("Trail & run", 0xFFFC4C02,
                    "https://thesingletracks.com/feed/",
                    Rss.googleNews("(UTMB OR \"UTMB World Series\" OR \"by UTMB\" OR ITRA OR \"Western States\" OR \"Hardrock\" OR \"Lavaredo\" OR \"Tor des Geants\") when:7d"),
                    Rss.googleNews("(\"trail running\" OR \"ultra trail\" OR ultratrail OR skyrunning OR \"Golden Trail\") when:3d"),
                    Rss.googleNews("(maratona OR \"mezza maratona\" OR podismo OR \"corsa su strada\" OR atletica) (Verona OR Veneto OR Italia) when:3d"),
                    Rss.googleNews("(trail OR \"corsa in montagna\") (Lessinia OR Baldo OR Garda OR Valpolicella OR Verona OR Veneto) when:21d")),
            new Topic("Fotografia", 0xFF38BDF8,
                    Rss.googleNews("(mirrorless OR fotocamera OR obiettivo) (Sony OR Canon OR Nikon OR Fujifilm OR Panasonic) when:7d")),
            new Topic("Libri", 0xFFC084FC,
                    "https://www.illibraio.it/feed/",
                    Rss.googleNews("(\"libri più venduti\" OR \"classifica libri\" OR bestseller OR \"in libreria\") when:7d")),
            new Topic("Fake news", 0xFFF43F5E,
                    "https://www.bufale.net/feed/", "https://www.butac.it/feed/", "https://facta.news/feed/"),
            new Topic("Vino", 0xFFC0392B,
                    "https://www.gamberorosso.it/notizie/vino/feed/",
                    Rss.googleNews("(vino OR vini) (annata OR vendemmia OR Brunello OR Amarone OR Barolo OR Sassicaia) when:7d")),
            new Topic("Tech", 0xFF22D3EE,
                    "https://www.ansa.it/sito/notizie/tecnologia/tecnologia_rss.xml",
                    Rss.googleNews("(videogiochi OR gaming OR PlayStation OR Nintendo) when:2d"),
                    Rss.googleNews("(bitcoin OR ethereum OR crypto) when:1d")),
            new Topic("Crypto & borsa", 0xFF2ECC71,
                    Rss.googleNews("(bitcoin OR ethereum OR crypto) when:1d"),
                    Rss.googleNews("(Borsa OR \"Wall Street\" OR \"Piazza Affari\" OR Nasdaq) when:1d")),
            new Topic("Lavoro AOUI", 0xFF4FD1C5,
                    Rss.googleNews("(\"AOUI Verona\" OR \"Azienda ospedaliera universitaria integrata\" OR \"ospedale Borgo Trento\" OR \"Borgo Trento\" OR \"Polo Confortini\") when:21d"),
                    Rss.googleNews("(\"comparto sanità\" OR \"CCNL sanità\" OR \"contratto sanità\") (rinnovo OR firma OR aumenti OR arretrati OR Aran OR trattativa) when:30d"),
                    Rss.googleNews("sciopero (sanità OR ospedali OR \"personale sanitario\") (nazionale OR Veneto OR Verona) when:14d"),
                    Rss.googleNews("(\"operatore tecnico\" OR \"operatori tecnici\" OR magazziniere OR \"personale tecnico\") (sanità OR ospedale OR Ulss OR AOUI) when:60d"),
                    Rss.googleNews("(AOUI OR \"ospedale di Verona\") (sindacati OR Fials OR Nursind OR \"Fp Cgil\" OR \"Cisl Fp\" OR \"Uil Fpl\") when:30d")),
            new Topic("Sanità", 0xFFFF6B6B,
                    // prima l'Azienda Ospedaliera Universitaria Integrata di Verona (Borgo Trento / Borgo Roma)
                    Rss.googleNews("(\"AOUI Verona\" OR \"Azienda ospedaliera universitaria integrata\" OR \"Borgo Trento\" OR \"Borgo Roma\" OR \"ospedale di Verona\" OR \"Polo confortini\") when:14d"),
                    Rss.googleNews("(AOUI OR \"Borgo Trento\" OR \"ospedale di Verona\") (fondi OR investimenti OR PNRR OR milioni OR lavori OR assunzioni OR concorso OR personale) when:45d"),
                    Rss.googleNews("(\"contratto sanità\" OR \"CCNL sanità\" OR \"contratto infermieri\" OR \"contratto comparto sanità\" OR \"Aran sanità\") when:14d"),
                    Rss.googleNews("(stipendi OR aumenti OR indennità OR \"buste paga\") (infermieri OR \"personale sanitario\" OR OSS OR medici) when:14d"),
                    Rss.googleNews("(sanità OR ospedali OR Azienda Zero) \"Regione Veneto\" when:7d"),
                    Rss.googleNews("(Nursind OR \"Nursing Up\" OR \"Fp Cgil\" OR \"Cisl Fp\") (Verona OR Veneto) sanità when:30d"),
                    Rss.googleNews("site:quotidianosanita.it when:2d")),
    };

    /** Stesso ordine dell'app iPhone: Mondo, Verona, Sport, Tech, Cucina, Trail e corsa, poi le altre. */
    private static final String[] ORDER = {"Mondo", "Verona", "Sport", "Tech", "Cucina", "Trail & run", "Hellas", "Italia", "Fake news", "Libri", "Fotografia", "Vino", "Montagna", "Eventi & bimbi", "Crypto & borsa", "Sanità", "Lavoro AOUI"};
    private static final Topic[] ALL_TOPICS = ordered();
    private static Topic[] ordered() {
        java.util.List<Topic> out = new java.util.ArrayList<>();
        for (String n : ORDER) for (Topic t : DEFINED) if (t.name.equals(n)) out.add(t);
        for (Topic t : DEFINED) if (!out.contains(t)) out.add(t);
        return out.toArray(new Topic[0]);
    }
    static Topic byName(String n) { for (Topic t : ALL_TOPICS) if (t.name.equals(n)) return t; return ALL_TOPICS[0]; }
    /** Nella versione dei genitori niente "Lavoro AOUI" (è il lavoro di Cri). */
    static final Topic[] TOPICS = Config.GENITORI
            ? java.util.Arrays.stream(ALL_TOPICS).filter(t -> !t.name.equals("Lavoro AOUI")).toArray(Topic[]::new)
            : ALL_TOPICS;

    private int topic = 0, page = 0;
    private List<Rss.Item> items = new ArrayList<>();
    private LinearLayout tabs, content;
    private final List<TextView> tabViews = new ArrayList<>();
    private long loadedAt;

    public NewsScreen(MainActivity a) { super(a); }
    public NewsScreen(MainActivity a, int topic) { super(a); this.topic = topic; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Notizie", "Aggiornate ogni 5 minuti · OK per leggere · QR per il telefono", Ui.ACCENT));
        tabs = Ui.row(a);
        for (int i = 0; i < TOPICS.length; i++) {
            final int idx = i;
            TextView t = Ui.chip(a, TOPICS[i].name, v -> select(idx));
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            tabs.addView(t, p);
            tabViews.add(t);
        }
        TextView more = Ui.chip(a, "Altre ›", v -> { page++; render(); });
        LinearLayout bar = Ui.row(a);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFocusable(false);
        hs.setClipToPadding(false);
        hs.setPadding(dp(4), dp(4), dp(4), dp(4));
        hs.addView(tabs);
        bar.addView(hs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(Ui.space(a, 6, 1));
        bar.addView(more);
        main.addView(bar);
        main.addView(Ui.space(a, 1, 10));
        content = Ui.row(a);
        content.setGravity(Gravity.TOP);
        main.addView(content, Ui.weightV(1));
        Net.MAIN.postDelayed(this::prefetch, 1500);
        return root;
    }

    @Override public View firstFocus() { return tabViews.get(topic); }

    private void select(int idx) {
        if (idx != topic) { topic = idx; page = 0; items.clear(); render(); }
        load();
    }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt > 5 * 60_000 || items.isEmpty()) load();
    }

    @Override public void tick() { super.tick(); refresh(); }

    private void load() {
        final int t = topic;
        Topic tp = TOPICS[t];
        // 1) veloce: le notizie già pronte sul server (aggiornate di continuo), mostrate subito dalla cache locale
        Backend.api("/api/news?topic=" + Net.enc(tp.name), 3 * 60_000, (o, saved) -> {
            if (t != topic) return;
            List<Rss.Item> fromServer = fromJson(o);
            if (!fromServer.isEmpty()) {
                items = fromServer;
                loadedAt = System.currentTimeMillis();
                setUpdated(o.optLong("at", saved), true);
                render();
            } else if (items.isEmpty() || o == null) loadDirect(t);
        });
    }

    static List<Rss.Item> fromJson(org.json.JSONObject o) {
        List<Rss.Item> out = new ArrayList<>();
        org.json.JSONArray arr = o != null ? o.optJSONArray("items") : null;
        for (int i = 0; arr != null && i < arr.length(); i++) {
            org.json.JSONObject x = arr.optJSONObject(i);
            Rss.Item it = new Rss.Item();
            it.title = x.optString("title"); it.link = x.optString("link"); it.source = x.optString("source");
            it.summary = x.optString("summary"); it.image = x.optString("img"); it.time = x.optLong("time");
            out.add(it);
        }
        return out;
    }

    /** Prepara in anticipo tutte le sezioni, così cambiando argomento le notizie sono già lì. */
    private void prefetch() {
        for (Topic tp : TOPICS) Backend.api("/api/news?topic=" + Net.enc(tp.name), 3 * 60_000, (o, s) -> { });
    }

    /** 2) di riserva: le fonti scaricate direttamente dalla TV (se il server non risponde). */
    private void loadDirect(final int t) {
        Topic tp = TOPICS[t];
        Net.POOL.execute(() -> {
            List<List<Rss.Item>> lists = new ArrayList<>();
            for (String f : tp.feeds) {
                String body = Net.sync("news-" + f, f, null, 4 * 60_000);
                String src = f.contains("ansa.it") ? "ANSA" : "";
                lists.add(Rss.parse(body, src));
            }
            List<Rss.Item> all = Rss.merge(lists, 66);
            final List<Rss.Item> merged = tp.name.startsWith("Eventi") ? local(all) : all;
            Net.MAIN.post(() -> {
                if (t != topic) return;
                items = merged;
                loadedAt = System.currentTimeMillis();
                setUpdated(loadedAt, !merged.isEmpty());
                render();
            });
        });
    }

    /** Solo Verona e provincia (+ Gardaland). */
    private static final String[] PLACES = {"verona", "veronese", "lessinia", "valpolicella", "bardolino", "peschiera", "lazise",
            "malcesine", "garda (vr)", "comune di garda", "lago di garda", "soave", "villafranca", "legnago", "bussolengo", "san bonifacio", "gardaland", "negrar",
            "bosco chiesanuova", "sommacampagna", "pescantina", "san giovanni lupatoto", "caldiero", "cologna veneta",
            "isola della scala", "nogara", "zevio", "valeggio", "castelnuovo del garda", "brenzone", "torri del benaco",
            "caprino", "affi", "cavaion", "san zeno", "arena", "bentegodi"};

    /** Sponda bresciana/trentina del lago e zone lontane: fuori (a meno che si parli anche di Verona). */
    private static final String[] FAR = {"desenzano", "salò", "salo'", "sirmione", "limone", "gardone", "toscolano", "riva del garda",
            "arco ", "brescia", "trento", "rovereto", "mantova", "vicenza", "padova"};

    /** Niente cronaca negli eventi per famiglie. */
    private static final String[] CRONACA = {"incidente", "morto", "morta", "morti", "muore", "deced", "arrest", "rapina", "furto", "ladri",
            "aggredit", "aggression", "violenz", "accoltell", "indagat", "denunciat", "droga", "spaccio", "carabinier", "polizia",
            "schianto", "ferit", "omicid", "tragedia", "lutto", "sequestr", "truffa", "incendio", "processo", "condann", "abus",
            "molest", "scompars", "soccors", "hellas", "serie a", "serie b"};

    static List<Rss.Item> local(List<Rss.Item> in) {
        List<Rss.Item> out = new ArrayList<>();
        for (Rss.Item i : in) {
            String t = (i.title + " " + i.summary + " " + i.source).toLowerCase(java.util.Locale.ROOT);
            boolean bad = false;
            for (String c : CRONACA) if (t.contains(c)) { bad = true; break; }
            if (bad) continue;
            boolean veronese = t.contains("verona") || t.contains("veronese");
            boolean far = false;
            for (String f : FAR) if (t.contains(f)) { far = true; break; }
            if (far && !veronese) continue;
            for (String p : PLACES) if (t.contains(p)) { out.add(i); break; }
        }
        return out;
    }

    private void render() {
        for (int i = 0; i < tabViews.size(); i++) {
            tabViews.get(i).setTextColor(i == topic ? TOPICS[topic].color : Ui.TEXT);
        }
        content.removeAllViews();
        if (COMPACT.contains(TOPICS[topic].name)) { renderCompact(); return; }
        int per = 9;
        if (page * per >= items.size()) page = 0;
        if (items.isEmpty()) { content.addView(empty("Caricamento notizie…"), Ui.weight(1)); return; }
        List<Rss.Item> slice = items.subList(page * per, Math.min(items.size(), page * per + per));

        // notizia principale
        Rss.Item hero = slice.get(0);
        LinearLayout h = Ui.col(a);
        h.setPadding(dp(10), dp(10), dp(10), dp(12));
        Ui.focusable(h, 14, Ui.SURFACE);
        ImageView img = Ui.image(a, ViewGroup.LayoutParams.MATCH_PARENT, 190);
        img.setBackground(Ui.round(Ui.SURFACE_2, dp(10)));
        img.setClipToOutline(true);
        h.addView(img);
        loadImage(hero, img, 900);
        TextView src = Ui.bold(a, Ui.or(hero.source, "") + "  ·  " + Rss.ago(hero.time), 11, TOPICS[topic].color);
        src.setPadding(0, dp(10), 0, dp(6));
        h.addView(src);
        h.addView(Ui.lines(Ui.bold(a, hero.title, 19, Ui.TEXT), 3));
        if (!hero.summary.isEmpty()) {
            TextView s = Ui.lines(Ui.text(a, hero.summary, 13, Ui.MUTED), 3);
            s.setPadding(0, dp(6), 0, 0);
            h.addView(s);
        }
        h.setOnClickListener(v -> a.open(new ArticleScreen(a, hero)));
        content.addView(h, new LinearLayout.LayoutParams(dp(330), ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(Ui.space(a, 12, 1));

        // due colonne di notizie compatte
        for (int c = 0; c < 2; c++) {
            LinearLayout col = Ui.col(a);
            for (int r = 0; r < 4; r++) {
                int idx = 1 + c * 4 + r;
                if (idx >= slice.size()) break;
                Rss.Item it = slice.get(idx);
                col.addView(small(it), Ui.weightV(1));
                if (r < 3) col.addView(Ui.space(a, 1, 6));
            }
            content.addView(col, Ui.weight(1));
            if (c == 0) content.addView(Ui.space(a, 10, 1));
        }
    }

    /** Sezioni "da leggere al volo": tante notizie strette, titolo e due righe di anteprima, foto piccole (caricano subito). */
    private static final java.util.Set<String> COMPACT = new java.util.HashSet<>(java.util.Arrays.asList(
            "Tech", "Crypto & borsa", "Libri", "Fake news", "Fotografia", "Eventi & bimbi", "Vino", "Sanità", "Lavoro AOUI"));

    private void renderCompact() {
        int per = 15;
        if (page * per >= items.size()) page = 0;
        if (items.isEmpty()) { content.addView(empty("Caricamento notizie…"), Ui.weight(1)); return; }
        List<Rss.Item> slice = items.subList(page * per, Math.min(items.size(), page * per + per));
        for (int c = 0; c < 3; c++) {
            LinearLayout col = Ui.col(a);
            for (int r = 0; r < 5; r++) {
                int idx = c * 5 + r;
                if (idx >= slice.size()) { col.addView(new View(a), Ui.weightV(1)); continue; }
                col.addView(compactRow(slice.get(idx)), Ui.weightV(1));
                if (r < 4) col.addView(Ui.space(a, 1, 5));
            }
            content.addView(col, Ui.weight(1));
            if (c < 2) content.addView(Ui.space(a, 8, 1));
        }
    }

    private View compactRow(Rss.Item it) {
        LinearLayout row = Ui.row(a);
        row.setPadding(dp(8), dp(5), dp(8), dp(5));
        Ui.focusable(row, 8, Ui.SURFACE);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (!it.image.isEmpty()) {
            ImageView th = Ui.image(a, 64, 48);
            th.setBackground(Ui.round(Ui.SURFACE_2, dp(5)));
            th.setClipToOutline(true);
            row.addView(th);
            Img.load(th, it.image, 160);
            row.addView(Ui.space(a, 8, 1));
        }
        LinearLayout txt = Ui.col(a);
        txt.addView(Ui.lines(Ui.bold(a, it.title, 12, Ui.TEXT), 2));
        if (!it.summary.isEmpty() && !it.summary.startsWith(it.title)) txt.addView(Ui.lines(Ui.text(a, it.summary, 10, Ui.MUTED), 2));
        txt.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 9, TOPICS[topic].color)));
        row.addView(txt, Ui.weightW(1));
        row.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
        return row;
    }

    private View small(Rss.Item it) {
        LinearLayout row = Ui.row(a);
        row.setPadding(dp(8), dp(6), dp(10), dp(6));
        Ui.focusable(row, 10, Ui.SURFACE);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView th = Ui.image(a, 112, 70);
        th.setBackground(Ui.round(Ui.SURFACE_2, dp(6)));
        th.setClipToOutline(true);
        row.addView(th);
        loadImage(it, th, 240);
        row.addView(Ui.space(a, 10, 1));
        LinearLayout txt = Ui.col(a);
        txt.addView(Ui.oneLine(Ui.bold(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 10, TOPICS[topic].color)));
        TextView t = Ui.lines(Ui.bold(a, it.title, 13, Ui.TEXT), 2);
        t.setPadding(0, dp(2), 0, 0);
        txt.addView(t);
        // anteprima: capisci la notizia senza aprirla
        if (!it.summary.isEmpty() && !it.summary.startsWith(it.title)) {
            TextView sm = Ui.lines(Ui.text(a, it.summary, 11, Ui.MUTED), 2);
            sm.setPadding(0, dp(2), 0, 0);
            txt.addView(sm);
        }
        row.addView(txt, Ui.weightW(1));
        row.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
        return row;
    }

    private void loadImage(Rss.Item it, ImageView iv, int px) {
        if (!it.image.isEmpty()) { Img.load(iv, it.image, px); return; }
        if (it.link.contains("news.google.")) { placeholder(iv, it); return; }
        Og.image(it.link, u -> {
            if (u != null) { it.image = u; Img.load(iv, u, px); } else placeholder(iv, it);
        });
    }

    private void placeholder(ImageView iv, Rss.Item it) {
        // nessuna foto: tessera con l'iniziale della fonte nel colore della sezione
        iv.setImageDrawable(null);
        iv.setBackground(Ui.round(Ui.SURFACE_2, dp(6)));
        String letter = it.source.isEmpty() ? "•" : it.source.substring(0, 1).toUpperCase();
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(120, 80, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(b);
        cv.drawColor(Ui.SURFACE_2);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(TOPICS[topic].color);
        p.setTextSize(44);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setFakeBoldText(true);
        cv.drawText(letter, 60, 56, p);
        iv.setImageBitmap(b);
    }
}
