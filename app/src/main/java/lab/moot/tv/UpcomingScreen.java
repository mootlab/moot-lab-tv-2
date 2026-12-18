package lab.moot.tv;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 🍿 Prossimamente in uscita: film e serie in arrivo divisi per piattaforma (Sky e NOW, Netflix, Prime Video, Disney+, Apple TV, cinema).
 * I più attesi sono in oro e in cima. Con la 🔔 il giorno dell'uscita compare una striscia in Home (e a noi arriva una riga su Telegram).
 * OK sul titolo per leggerlo in grande, freccia a destra e OK sulla campanella per accenderla o spegnerla.
 */
public class UpcomingScreen extends Screen {

    private static final int GOLD = 0xFFFFC857;
    private LinearLayout list, tabs;
    private JSONObject data;
    private String plat = "hot";
    private View first;
    private final List<TextView> tabViews = new ArrayList<>();

    public UpcomingScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🍿 Prossimamente in uscita", "Film e serie in arrivo per piattaforma · ⭐ i più attesi · 🔔 ti avviso il giorno dell'uscita", GOLD));
        tabs = Ui.row(a);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(tabs);
        main.addView(hs);
        main.addView(Ui.space(a, 1, 8));
        ScrollView sc = new ScrollView(a);
        list = Ui.col(a);
        sc.addView(list);
        main.addView(sc, Ui.weightV(1));
        list.addView(empty("Carico le uscite…"));
        return root;
    }

    @Override public View firstFocus() { return first != null ? first : tabViews.isEmpty() ? null : tabViews.get(0); }

    @Override
    public void refresh() { load(30 * 60_000); }

    private void load(long ttl) {
        Backend.api("/api/upcoming", ttl, (o, saved) -> {
            if (o == null) return;
            data = o;
            setUpdated(o.optLong("at", saved), true);
            paintTabs();
            render();
        });
    }

    private void paintTabs() {
        tabs.removeAllViews();
        tabViews.clear();
        List<String[]> t = new ArrayList<>();
        t.add(new String[]{"hot", "⭐ I più attesi"});
        t.add(new String[]{"all", "📅 Tutte per data"});
        JSONArray g = data.optJSONArray("groups");
        for (int i = 0; g != null && i < g.length(); i++) { JSONObject x = g.optJSONObject(i); t.add(new String[]{x.optString("id"), x.optString("emoji") + " " + x.optString("name")}); }
        t.add(new String[]{"bell", "🔔 Le mie campanelle"});
        for (String[] x : t) {
            final String id = x[0];
            TextView c = Ui.chip(a, x[1], v -> { plat = id; paintTabs(); render(); });
            boolean on = id.equals(plat);
            c.setTextColor(on ? 0xFF000000 : Ui.TEXT);
            Ui.focusable(c, 18, on ? GOLD : Ui.SURFACE_2);
            tabs.addView(c);
            tabs.addView(Ui.space(a, 6, 1));
            tabViews.add(c);
        }
    }

    private JSONArray items() {
        if (plat.equals("hot")) return data.optJSONArray("hot");
        JSONArray all = data.optJSONArray("all");
        if (plat.equals("all") || all == null) return all;
        JSONArray out = new JSONArray();
        if (plat.equals("bell")) { for (int i = 0; i < all.length(); i++) if (all.optJSONObject(i).optBoolean("bell")) out.put(all.optJSONObject(i)); return out; }
        JSONArray g = data.optJSONArray("groups");
        for (int i = 0; g != null && i < g.length(); i++) if (g.optJSONObject(i).optString("id").equals(plat)) return g.optJSONObject(i).optJSONArray("items");
        return out;
    }

    private JSONObject platform(String id) {
        JSONArray p = data.optJSONArray("platforms");
        for (int i = 0; p != null && i < p.length(); i++) if (p.optJSONObject(i).optString("id").equals(id)) return p.optJSONObject(i);
        return new JSONObject();
    }

    private void render() {
        list.removeAllViews();
        first = null;
        JSONArray it = items();
        if (it == null || it.length() == 0) {
            list.addView(empty(plat.equals("bell") ? "Nessuna campanella: vai su un titolo, freccia a destra e OK sulla 🔔" : "Nessuna uscita annunciata qui"));
            return;
        }
        String lastMonth = "";
        String[] mesi = {"gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"};
        for (int i = 0; i < it.length(); i++) {
            JSONObject x = it.optJSONObject(i);
            String d = x.optString("date");
            if (!plat.equals("hot") && d.length() >= 7 && !d.substring(0, 7).equals(lastMonth)) {
                lastMonth = d.substring(0, 7);
                int m = Integer.parseInt(d.substring(5, 7));
                list.addView(SportViews.section(a, "📅 " + mesi[m - 1].substring(0, 1).toUpperCase(Locale.ITALY) + mesi[m - 1].substring(1) + " " + d.substring(0, 4)));
            }
            list.addView(row(x));
            list.addView(Ui.space(a, 1, 6));
        }
        list.addView(Ui.text(a, "Date annunciate dalle piattaforme: possono cambiare. L'elenco lo aggiorno io ogni mese; dal PC puoi aggiungere un titolo.", 12, Ui.FAINT));
    }

    private View row(JSONObject x) {
        boolean hot = x.optBoolean("hot");
        JSONObject p = platform(x.optString("plat"));
        int pc;
        try { pc = Color.parseColor(p.optString("color", "#4FA3FF")); } catch (Exception e) { pc = 0xFF4FA3FF; }
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout card = Ui.row(a);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(8), dp(10), dp(8));
        Ui.focusable(card, 12, hot ? 0xFF2A2412 : Ui.SURFACE);
        if (first == null) first = card;
        String d = x.optString("date");
        int n = x.optInt("inDays");
        LinearLayout when = Ui.col(a);
        when.setGravity(Gravity.CENTER_HORIZONTAL);
        when.addView(Ui.bold(a, d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : d, 20, hot ? GOLD : Ui.TEXT));
        when.addView(Ui.text(a, n == 0 ? "OGGI" : n == 1 ? "domani" : "tra " + n + " gg", 13, n <= 1 ? Ui.GREEN : Ui.MUTED));
        card.addView(when, new LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout tx = Ui.col(a);
        tx.addView(Ui.oneLine(Ui.bold(a, (hot ? "⭐ " : "") + x.optString("title"), 19, hot ? GOLD : Ui.TEXT)));
        tx.addView(Ui.oneLine(Ui.bold(a, p.optString("emoji") + " " + p.optString("name") + (x.optString("kind").isEmpty() ? "" : " · " + x.optString("kind")), 14, pc)));
        tx.addView(Ui.lines(Ui.text(a, x.optString("desc"), 14, Ui.MUTED), 2));
        card.addView(tx, Ui.weightW(1));
        final String title = (hot ? "⭐ " : "") + x.optString("title");
        final String sub = p.optString("emoji") + " " + p.optString("name") + " · " + (n == 0 ? "esce oggi" : n == 1 ? "esce domani" : "esce tra " + n + " giorni") + " (" + (d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : d) + ")";
        final String[][] bl = {{"Cos'è", x.optString("kind")}, {"La storia", x.optString("desc")}, {"Campanella", x.optBoolean("bell") ? "🔔 Accesa: il giorno dell'uscita lo vedi in Home e ti arriva una riga su Telegram al mattino." : "🔕 Spenta: torna indietro, freccia a destra sul titolo e OK sulla campanella per accenderla."}};
        card.setOnClickListener(v -> a.open(new BigTextScreen(a, title, sub, bl, null)));
        r.addView(card, Ui.weightW(1));
        if (!Privacy.guest() || Config.GENITORI) {
            boolean on = x.optBoolean("bell");
            TextView bell = Ui.bold(a, on ? "🔔" : "🔕", 26, on ? GOLD : Ui.FAINT);
            bell.setGravity(Gravity.CENTER);
            bell.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(bell, 12, on ? 0xFF2A2412 : Ui.SURFACE);
            final String id = x.optString("id");
            bell.setOnClickListener(v -> {
                try {
                    Backend.post("/api/upcoming", new JSONObject().put("id", id), (o, s) -> {
                        a.toast(o != null ? o.optString("msg", "Fatto") : "Rete assente?");
                        load(1);
                    });
                } catch (Exception ignored) { }
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(72), ViewGroup.LayoutParams.MATCH_PARENT);
            bp.setMargins(dp(8), 0, 0, 0);
            r.addView(bell, bp);
        }
        return r;
    }
}
