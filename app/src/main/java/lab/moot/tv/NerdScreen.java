package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/** Angolo nerd: giochi gratis su Epic Games questa settimana e i prossimi lanci spaziali. */
public class NerdScreen extends Screen {

    private LinearLayout games, launches, hw;
    private long hwAt;
    private long loadedAt;
    private View first;

    public NerdScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Nerd", "Giochi gratis · hardware, software e cybersecurity (ogni 10 minuti) · lanci spaziali", 0xFF8E7CFF));
        LinearLayout nbar = Ui.row(a);
        topChip = Ui.chip(a, "🌐 Siti top", v -> a.open(new TopSitesScreen(a)));
        nbar.addView(topChip);
        nbar.addView(Ui.space(a, 8, 1));
        nbar.addView(Ui.chip(a, "🛡 Cyber", v -> a.open(new CyberScreen(a))));
        nbar.addView(Ui.space(a, 8, 1));
        nbar.addView(Ui.chip(a, "🎮 Steam", v -> a.open(new SteamScreen(a))));
        nbar.addView(Ui.space(a, 8, 1));
        nbar.addView(Ui.chip(a, "🚀 Speed test e Wi-Fi", v -> a.open(new NetScreen(a))));
        for (String[] x : new String[][]{{NerdExtraScreen.FAIRS, "🎪 Fiere"}, {NerdExtraScreen.MOVIES, "🛸 Film"}, {NerdExtraScreen.CS, "🔫 CS2"}, {NerdExtraScreen.ESL, "🏆 ESL"}}) {
            nbar.addView(Ui.space(a, 8, 1));
            nbar.addView(Ui.chip(a, x[1], v -> a.open(new NerdExtraScreen(a, x[0]))));
        }
        Ui.equal(nbar);
        main.addView(nbar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.panel(a);
        games = Ui.col(a);
        hw = Ui.col(a);
        left.addView(games);
        left.addView(hw);
        launches = Ui.panel(a);
        cols.addView(left, Ui.weight(1.25f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(launches, Ui.weight(1));
        main.addView(cols, Ui.weightV(1));
        games.addView(empty("Carico i giochi gratis…"));
        hw.addView(empty("Carico le notizie hardware…"));
        launches.addView(empty("Carico i lanci…"));
        return root;
    }

    private View topChip;
    @Override public View firstFocus() { return first != null ? first : topChip; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - hwAt > 10 * 60_000) { hwAt = System.currentTimeMillis(); loadHw(); }
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Net.cached("epic", "https://store-site-backend-static.epicgames.com/freeGamesPromotions?locale=it&country=IT&allowCountries=IT", null, 60 * 60_000,
                (body, fresh, saved) -> {
                    if (!renderGames(body)) {
                        // Epic non risponde: giochi gratis da GamerPower (Epic + Steam + GOG)
                        Net.cached("gamerpower", "https://www.gamerpower.com/api/filter?platform=epic-games-store.steam.gog&type=game", null, 60 * 60_000,
                                (b2, f2, s2) -> renderGiveaways(b2));
                    }
                });
        Net.cached("launches", "https://ll.thespacedevs.com/2.2.0/launch/upcoming/?limit=6", null, 60 * 60_000,
                (body, fresh, saved) -> { renderLaunches(body); setUpdated(saved, body != null); });
    }

    private boolean renderGames(String body) {
        games.removeAllViews();
        games.addView(SportViews.section(a, "🎮 Gratis su Epic Games"));
        try {
            JSONArray el = new JSONObject(body).getJSONObject("data").getJSONObject("Catalog").getJSONObject("searchStore").getJSONArray("elements");
            LinearLayout now = Ui.row(a), next = Ui.col(a);
            int nNow = 0;
            for (int i = 0; i < el.length(); i++) {
                JSONObject g = el.getJSONObject(i);
                JSONObject promos = g.optJSONObject("promotions");
                if (promos == null) continue;
                JSONObject cur = first(promos.optJSONArray("promotionalOffers"));
                JSONObject up = first(promos.optJSONArray("upcomingPromotionalOffers"));
                boolean free = cur != null && cur.optJSONObject("discountSetting") != null && cur.optJSONObject("discountSetting").optInt("discountPercentage", 100) == 0;
                if (free && nNow < 3) {
                    View card = gameCard(g, "Gratis fino a " + date(cur.optString("endDate")));
                    LinearLayout.LayoutParams p = Ui.weight(1);
                    p.setMargins(nNow == 0 ? 0 : dp(8), 0, 0, 0);
                    now.addView(card, p);
                    if (first == null) first = card;
                    nNow++;
                } else if (up != null) {
                    next.addView(Ui.oneLine(Ui.text(a, "⏭  " + g.optString("title") + "  ·  dal " + date(up.optString("startDate")), 12, Ui.MUTED)));
                }
            }
            if (nNow == 0) return false;
            games.addView(now, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
            if (next.getChildCount() > 0) { View n1 = next.getChildAt(0); next.removeView(n1); games.addView(n1); }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void renderGiveaways(String body) {
        games.removeAllViews();
        games.addView(SportViews.section(a, "🎮 Giochi gratis · Epic · Steam · GOG"));
        try {
            JSONArray arr = new JSONArray(body);
            LinearLayout row = Ui.row(a);
            int n = 0;
            for (int i = 0; i < arr.length() && n < 3; i++) {
                JSONObject g = arr.getJSONObject(i);
                String title = g.optString("title").replaceAll("\\s*\\((Epic Games|Steam|GOG)[^)]*\\)", "").replaceAll("(?i)\\s*giveaway$", "").trim();
                String plat = g.optString("platforms");
                String store = plat.contains("Epic") ? "Epic" : plat.contains("Steam") ? "Steam" : plat.contains("GOG") ? "GOG" : "PC";
                String end = g.optString("end_date", "N/A");
                String sub = store + (end.startsWith("20") ? " · fino a " + date(end.replace(" ", "T") + "Z") : "");
                View card = freeCard(title, g.optString("thumbnail"), sub, g.optString("description"), g.optString("open_giveaway_url"));
                LinearLayout.LayoutParams p = Ui.weight(1);
                p.setMargins(n == 0 ? 0 : dp(8), 0, 0, 0);
                row.addView(card, p);
                if (first == null) first = card;
                n++;
            }
            if (n == 0) games.addView(Ui.text(a, "Nessun gioco gratis in questo momento", 12, Ui.MUTED));
            else games.addView(row, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        } catch (Exception e) {
            games.addView(Ui.text(a, "Giochi gratis non disponibili ora", 12, Ui.FAINT));
        }
    }

    private View freeCard(String title, String img, String sub, String desc, String url) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(6), dp(6), dp(6), dp(6));
        Ui.focusable(c, 12, Ui.SURFACE_2);
        ImageView iv = Ui.image(a, ViewGroup.LayoutParams.MATCH_PARENT, 84);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackground(Ui.round(Ui.SURFACE, dp(8)));
        iv.setClipToOutline(true);
        Img.load(iv, img, 500);
        c.addView(iv);
        TextView t = Ui.oneLine(Ui.bold(a, title, 12, Ui.TEXT));
        t.setPadding(0, dp(4), 0, 0);
        c.addView(t);
        c.addView(Ui.oneLine(Ui.bold(a, sub, 10, Ui.GREEN)));
        c.setOnClickListener(v -> {
            Rss.Item it = new Rss.Item();
            it.title = title; it.summary = desc; it.link = url; it.source = sub;
            a.open(new ArticleScreen(a, it));
        });
        return c;
    }

    // ------------------------------------------------------------------ hardware & gaming news

    private static final String[] HW_FEEDS = {
            "https://www.hwupgrade.it/rss_hwup.xml",
            "https://www.tomshw.it/feed/",
            Rss.googleNews("(site:hwupgrade.it OR site:tomshw.it) when:2d"),
            Rss.googleNews("(\"scheda madre\" OR motherboard OR chipset OR \"nuova GPU\" OR \"nuovo processore\" OR RTX OR \"Arc\" OR \"Snapdragon\") when:2d"),
            Rss.googleNews("(cybersecurity OR ransomware OR vulnerabilità OR \"attacco hacker\" OR \"aggiornamento di sicurezza\" OR malware) when:2d"),
            Rss.googleNews("(Windows OR Linux OR macOS OR driver OR software) (aggiornamento OR rilascio OR novità) when:2d"),
            Rss.googleNews("(NVIDIA OR GeForce OR AMD OR Radeon OR Ryzen OR Intel) (GPU OR CPU OR \"scheda video\" OR processore OR driver) when:2d"),
            Rss.googleNews("(Steam OR \"Steam Deck\" OR Valve OR \"saldi Steam\") when:3d"),
            Rss.googleNews("(site:multiplayer.it OR site:everyeye.it OR site:spaziogames.it) when:1d"),
    };

    private void loadHw() {
        Net.POOL.execute(() -> {
            java.util.List<java.util.List<Rss.Item>> lists = new java.util.ArrayList<>();
            for (String f : HW_FEEDS) lists.add(Rss.parse(Net.sync("news-" + f, f, null, 9 * 60_000), ""));
            final java.util.List<Rss.Item> items = Rss.merge(lists, 12);
            Net.MAIN.post(() -> renderHw(items));
        });
    }

    private void renderHw(java.util.List<Rss.Item> items) {
        hw.removeAllViews();
        hw.addView(SportViews.section(a, "🖥 Hardware & gaming"));
        if (items.isEmpty()) { hw.addView(Ui.text(a, "Notizie non disponibili ora", 12, Ui.FAINT)); return; }
        for (Rss.Item it : items) {
            LinearLayout r = Ui.col(a);
            r.setPadding(dp(8), dp(4), dp(8), dp(4));
            Ui.focusable(r, 8, Ui.SURFACE);
            r.addView(Ui.oneLine(Ui.bold(a, it.title, 12, Ui.TEXT)));
            r.addView(Ui.oneLine(Ui.text(a, (it.source.isEmpty() ? "" : it.source + " · ") + Rss.ago(it.time), 10, Ui.FAINT)));
            r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            if (first == null) first = r;
            hw.addView(r);
            hw.addView(Ui.space(a, 1, 2));
        }
    }

    private static JSONObject first(JSONArray a) {
        if (a == null || a.length() == 0) return null;
        JSONArray inner = a.optJSONObject(0).optJSONArray("promotionalOffers");
        return inner != null && inner.length() > 0 ? inner.optJSONObject(0) : null;
    }

    private View gameCard(JSONObject g, String sub) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(6), dp(6), dp(6), dp(6));
        Ui.focusable(c, 12, Ui.SURFACE_2);
        ImageView iv = Ui.image(a, ViewGroup.LayoutParams.MATCH_PARENT, 84);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackground(Ui.round(Ui.SURFACE, dp(8)));
        iv.setClipToOutline(true);
        String img = "";
        JSONArray k = g.optJSONArray("keyImages");
        for (int i = 0; k != null && i < k.length(); i++) {
            String t = k.optJSONObject(i).optString("type");
            if (t.equals("Thumbnail") || t.equals("OfferImageTall") || t.equals("DieselStoreFrontTall")) { img = k.optJSONObject(i).optString("url"); break; }
            if (img.isEmpty()) img = k.optJSONObject(i).optString("url");
        }
        Img.load(iv, img, 600);
        c.addView(iv);
        TextView t = Ui.oneLine(Ui.bold(a, g.optString("title"), 12, Ui.TEXT));
        t.setPadding(0, dp(4), 0, 0);
        c.addView(t);
        c.addView(Ui.oneLine(Ui.bold(a, sub, 10, Ui.GREEN)));
        String slug = g.optString("productSlug", "");
        JSONArray maps = g.optJSONObject("catalogNs") != null ? g.optJSONObject("catalogNs").optJSONArray("mappings") : null;
        if ((slug.isEmpty() || slug.equals("null")) && maps != null && maps.length() > 0) slug = maps.optJSONObject(0).optString("pageSlug");
        final String url = "https://store.epicgames.com/it/p/" + slug;
        c.setOnClickListener(v -> {
            Rss.Item it = new Rss.Item();
            it.title = g.optString("title");
            it.summary = g.optString("description");
            it.link = url;
            it.source = "Epic Games Store";
            a.open(new ArticleScreen(a, it));
        });
        return c;
    }

    private void renderLaunches(String body) {
        launches.removeAllViews();
        launches.addView(SportViews.section(a, "🚀 Prossimi lanci"));
        try {
            JSONArray res = new JSONObject(body).getJSONArray("results");
            for (int i = 0; i < Math.min(6, res.length()); i++) {
                JSONObject l = res.getJSONObject(i);
                LinearLayout r = Ui.col(a);
                r.setPadding(dp(8), dp(5), dp(8), dp(5));
                Ui.focusable(r, 8, Ui.SURFACE);
                r.addView(Ui.oneLine(Ui.bold(a, l.optString("name"), 12, Ui.TEXT)));
                String prov = l.optJSONObject("launch_service_provider") != null ? l.optJSONObject("launch_service_provider").optString("name") : "";
                String pad = l.optJSONObject("pad") != null && l.optJSONObject("pad").optJSONObject("location") != null ? l.optJSONObject("pad").optJSONObject("location").optString("name") : "";
                String st = l.optJSONObject("status") != null ? l.optJSONObject("status").optString("abbrev") : "";
                r.addView(Ui.oneLine(Ui.text(a, Espn.when(Espn.iso(l.optString("net").replace(".000", ""))) + " · " + prov + (st.isEmpty() ? "" : " · " + st), 10, Ui.ACCENT)));
                r.addView(Ui.oneLine(Ui.text(a, pad, 10, Ui.FAINT)));
                launches.addView(r);
                launches.addView(Ui.space(a, 1, 4));
            }
        } catch (Exception e) {
            launches.addView(empty("Dati lanci non disponibili"));
        }
    }

    private static String date(String iso) {
        long t = Espn.iso(iso.replace(".000", ""));
        if (t <= 0) return "";
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Weather.dayName(c, true);
    }
}
