package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Locale;

/** Gaming PC: notizie di GTA, Battlefield, Call of Duty e PC, server dei giochi, offerte Steam/Epic/GOG. */
public class GamingScreen extends Screen {

    private LinearLayout news, right;
    private long loadedAt;
    private View first;

    public GamingScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Gaming", "GTA · Battlefield · CoD · Counter-Strike · ESL · World of Warcraft — notizie in italiano, server e offerte", 0xFF8E7CFF));
        LinearLayout gbar = Ui.row(a);
        if (!Config.GENITORI) {
            gbar.addView(Ui.chip(a, "👤 ku84 · il mio profilo Steam", v -> a.open(new SteamScreen(a))));
            gbar.addView(Ui.space(a, 8, 1));
        }
        gbar.addView(Ui.chip(a, "🔫 Counter-Strike: giocatori e aggiornamenti", v -> a.open(new NerdExtraScreen(a, NerdExtraScreen.CS))));
        gbar.addView(Ui.space(a, 8, 1));
        gbar.addView(Ui.chip(a, "🏆 ESL: partite e dove vederle", v -> a.open(new NerdExtraScreen(a, NerdExtraScreen.ESL))));
        main.addView(gbar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        news = Ui.col(a);
        sv.addView(news);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.5f));
        cols.addView(Ui.space(a, 12, 1));
        ScrollView sv2 = new ScrollView(a);
        sv2.setFocusable(false);
        right = Ui.col(a);
        sv2.addView(right);
        cols.addView(sv2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        news.addView(empty("Carico le notizie gaming…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    private LinearLayout serverBox;
    private long serversAt;

    @Override
    public void refresh() {
        // server dei giochi: ogni minuto
        if (serverBox != null && System.currentTimeMillis() - serversAt > 60_000) { serversAt = System.currentTimeMillis(); fillServers(); }
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/gaming", 5 * 60_000, (o, saved) -> {
            if (o == null && news.getChildCount() > 1) return; // tengo quello che c'è già
            setUpdated(o != null ? o.optLong("at", saved) : saved, o != null);
            renderNews(o != null ? o.optJSONObject("news") : null);
            right.removeAllViews();
            renderServers();
            renderDeals(o != null ? o.optJSONArray("deals") : null);
        });
    }

    private void renderNews(JSONObject n) {
        news.removeAllViews();
        first = null;
        if (n == null) { news.addView(empty("Notizie non disponibili ora")); return; }
        java.util.Map<String, String> icons = new java.util.HashMap<>();
        icons.put("GTA", "🌴"); icons.put("Battlefield", "💥"); icons.put("Call of Duty", "🎖"); icons.put("Counter-Strike", "🔫");
        icons.put("ESL e tornei", "🏆"); icons.put("World of Warcraft", "🐉"); icons.put("PC gaming", "🖥");
        int k = 0;
        for (Iterator<String> it = n.keys(); it.hasNext(); k++) {
            String game = it.next();
            JSONArray arr = n.optJSONArray(game);
            if (arr == null || arr.length() == 0) continue;
            news.addView(SportViews.section(a, (icons.containsKey(game) ? icons.get(game) : "🎮") + " " + game));
            for (int i = 0; i < Math.min(3, arr.length()); i++) {
                JSONObject x = arr.optJSONObject(i);
                LinearLayout r = Ui.col(a);
                r.setPadding(dp(10), dp(5), dp(10), dp(5));
                Ui.focusable(r, 10, Ui.SURFACE);
                if (first == null) first = r;
                r.addView(Ui.lines(Ui.bold(a, x.optString("title"), 12, Ui.TEXT), 2));
                if (!x.optString("summary").isEmpty()) r.addView(Ui.lines(Ui.text(a, x.optString("summary"), 10, Ui.MUTED), 2));
                r.addView(Ui.oneLine(Ui.text(a, x.optString("source") + " · " + Rss.ago(x.optLong("time")), 10, Ui.FAINT)));
                r.setOnClickListener(v -> {
                    Rss.Item ri = new Rss.Item();
                    ri.title = x.optString("title"); ri.summary = x.optString("summary"); ri.link = x.optString("link"); ri.source = x.optString("source"); ri.time = x.optLong("time");
                    a.open(new ArticleScreen(a, ri));
                });
                news.addView(r);
                news.addView(Ui.space(a, 1, 4));
            }
        }
    }

    private void renderServers() {
        right.addView(SportViews.section(a, "🎮 Server dei giochi · ogni minuto"));
        serverBox = Ui.col(a);
        right.addView(serverBox);
        serversAt = System.currentTimeMillis();
        fillServers();
    }

    private void fillServers() {
        final LinearLayout box = serverBox;
        Backend.down((o, saved) -> {
            JSONArray it = o != null ? o.optJSONArray("items") : null;
            if (it == null) { if (box.getChildCount() == 0) box.addView(Ui.text(a, "Stato server non disponibile", 11, Ui.FAINT)); return; }
            box.removeAllViews();
            LinearLayout row = null;
            int n = 0;
            for (int i = 0; i < it.length(); i++) {
                JSONObject s = it.optJSONObject(i);
                if (!"gaming".equals(s.optString("cat")) && !s.optString("name").matches("Epic Games|Twitch|Discord")) continue;
                int lv = s.optInt("level");
                if (n % 2 == 0) { row = Ui.row(a); box.addView(row); }
                TextView t = Ui.oneLine(Ui.bold(a, (lv >= 2 ? "🔴 " : lv == 1 ? "🟠 " : "🟢 ") + s.optString("name"), 11, lv >= 1 ? Ui.ORANGE : Ui.TEXT));
                t.setPadding(0, dp(2), 0, dp(2));
                row.addView(t, Ui.weightW(1));
                n++;
            }
            if (row != null && n % 2 == 1) row.addView(new View(a), Ui.weightW(1));
        });
    }

    private void renderDeals(JSONArray d) {
        right.addView(SportViews.section(a, "🏷 Offerte PC su Steam"));
        if (d == null || d.length() == 0) { right.addView(Ui.text(a, "Offerte non disponibili ora", 11, Ui.FAINT)); return; }
        for (int i = 0; i < Math.min(8, d.length()); i++) {
            JSONObject x = d.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(6), dp(4), dp(8), dp(4));
            Ui.focusable(r, 10, Ui.SURFACE);
            ImageView iv = Ui.image(a, 64, 30);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Img.load(iv, x.optString("thumb"), 200);
            r.addView(iv);
            r.addView(Ui.space(a, 8, 1));
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, x.optString("title"), 11, Ui.TEXT)));
            t.addView(Ui.oneLine(Ui.text(a, x.optString("store") + (x.optInt("metacritic") > 0 ? " · Metacritic " + x.optInt("metacritic") : ""), 9, Ui.FAINT)));
            r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            LinearLayout p = Ui.col(a);
            p.setGravity(Gravity.END);
            p.addView(Ui.bold(a, "-" + x.optInt("savings") + "%", 12, Ui.GREEN));
            String cur = x.optString("currency").equals("EUR") ? "€" : "$";
            p.addView(Ui.text(a, cur + String.format(Locale.ITALY, "%.2f", x.optDouble("sale")), 10, Ui.MUTED));
            r.addView(p);
            r.setOnClickListener(v -> {
                Rss.Item ri = new Rss.Item();
                ri.title = x.optString("title") + " in offerta (-" + x.optInt("savings") + "%)";
                String cu = x.optString("currency").equals("EUR") ? "€" : "$";
                ri.summary = "Prezzo in offerta " + cu + String.format(Locale.ITALY, "%.2f", x.optDouble("sale")) + " invece di " + cu + String.format(Locale.ITALY, "%.2f", x.optDouble("normal")) + " su " + x.optString("store") + ". Inquadra il QR per aprire l'offerta.";
                ri.link = x.optString("link"); ri.source = x.optString("store");
                a.open(new ArticleScreen(a, ri));
            });
            right.addView(r);
            right.addView(Ui.space(a, 1, 4));
        }
    }
}
