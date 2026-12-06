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

    private LinearLayout games, launches;
    private long loadedAt;
    private View first;

    public NerdScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Nerd", "Giochi gratis della settimana · prossimi lanci spaziali", 0xFF8E7CFF));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        games = Ui.panel(a);
        launches = Ui.panel(a);
        cols.addView(games, Ui.weight(1.25f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(launches, Ui.weight(1));
        main.addView(cols, Ui.weightV(1));
        games.addView(empty("Carico i giochi gratis…"));
        launches.addView(empty("Carico i lanci…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Net.cached("epic", "https://store-site-backend-static.epicgames.com/freeGamesPromotions?locale=it&country=IT&allowCountries=IT", null, 60 * 60_000,
                (body, fresh, saved) -> renderGames(body));
        Net.cached("launches", "https://ll.thespacedevs.com/2.2.0/launch/upcoming/?limit=6", null, 60 * 60_000,
                (body, fresh, saved) -> { renderLaunches(body); setUpdated(saved, body != null); });
    }

    private void renderGames(String body) {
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
            if (nNow == 0) games.addView(empty("Nessun gioco gratis in questo momento"));
            else games.addView(now, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(230)));
            if (next.getChildCount() > 0) {
                games.addView(SportViews.section(a, "In arrivo"));
                games.addView(next);
            }
        } catch (Exception e) {
            games.addView(empty("Dati Epic non disponibili"));
        }
    }

    private static JSONObject first(JSONArray a) {
        if (a == null || a.length() == 0) return null;
        JSONArray inner = a.optJSONObject(0).optJSONArray("promotionalOffers");
        return inner != null && inner.length() > 0 ? inner.optJSONObject(0) : null;
    }

    private View gameCard(JSONObject g, String sub) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(6), dp(6), dp(6), dp(8));
        Ui.focusable(c, 12, Ui.SURFACE_2);
        ImageView iv = Ui.image(a, ViewGroup.LayoutParams.MATCH_PARENT, 150);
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
        TextView t = Ui.lines(Ui.bold(a, g.optString("title"), 13, Ui.TEXT), 2);
        t.setPadding(0, dp(6), 0, dp(2));
        c.addView(t);
        c.addView(Ui.oneLine(Ui.bold(a, sub, 11, Ui.GREEN)));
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
