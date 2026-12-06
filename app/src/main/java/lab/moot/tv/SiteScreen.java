package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * The Singletracks Control Center: stato online in tempo reale, visitatori (ora, oggi, 7/30 giorni, da sempre),
 * andamento mensile, uptime 24 ore, pagine più lette, ultimi articoli e commenti.
 */
public class SiteScreen extends Screen {

    private TextView status, statusSub;
    private View statusDot;
    private LinearLayout kpis1, kpis2, right;
    private Bars months, uptime;
    private TextView uptimeLabel, note;
    private long checkAt, stateAt, feedAt;
    private Backend.Check last;
    private View first;

    public SiteScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(Config.SITE_NAME, "Control Center · thesingletracks.com", Ui.GREEN));

        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.col(a);
        cols.addView(left, Ui.weight(1.55f));
        cols.addView(Ui.space(a, 12, 1));
        right = Ui.panel(a);
        cols.addView(right, Ui.weight(1));
        main.addView(cols, Ui.weightV(1));

        // stato
        LinearLayout st = Ui.row(a);
        st.setPadding(dp(14), dp(10), dp(14), dp(10));
        Ui.focusable(st, 14, Ui.SURFACE);
        statusDot = Ui.dot(a, Ui.FAINT, 18);
        st.addView(statusDot);
        st.addView(Ui.space(a, 12, 1));
        LinearLayout stt = Ui.col(a);
        status = Ui.bold(a, "Controllo…", 22, Ui.TEXT);
        statusSub = Ui.oneLine(Ui.text(a, "", 12, Ui.MUTED));
        stt.addView(status);
        stt.addView(statusSub);
        st.addView(stt, Ui.weight(1));
        st.setOnClickListener(v -> { checkAt = 0; refresh(); });
        first = st;
        left.addView(st);
        left.addView(Ui.space(a, 1, 8));

        kpis1 = Ui.row(a);
        left.addView(kpis1, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        left.addView(Ui.space(a, 1, 6));
        kpis2 = Ui.row(a);
        left.addView(kpis2, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));

        left.addView(SportViews.section(a, "Visitatori al mese"));
        months = new Bars(a);
        left.addView(months, Ui.weightV(1));
        uptimeLabel = SportViews.section(a, "Disponibilità ultime 24 ore");
        left.addView(uptimeLabel);
        uptime = new Bars(a).noValues();
        left.addView(uptime, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(22)));
        note = Ui.text(a, "", 10, Ui.FAINT);
        left.addView(note);

        fillKpis(null);
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        long now = System.currentTimeMillis();
        if (now - checkAt > 60_000) {
            checkAt = now;
            Backend.checkSite(c -> { last = c; renderStatus(null); });
        }
        if (now - stateAt > 60_000) {
            stateAt = now;
            Backend.state((o, saved) -> {
                fillKpis(o);
                renderStatus(o);
                renderCharts(o);
                renderRight(o);
                setUpdated(o != null ? saved : System.currentTimeMillis(), true);
            });
        }
        if (now - feedAt > 15 * 60_000 && !Backend.configured()) { feedAt = now; renderRight(null); }
    }

    private void renderStatus(JSONObject o) {
        if (last == null) return;
        ((android.graphics.drawable.GradientDrawable) statusDot.getBackground()).setColor(last.up ? Ui.GREEN : Ui.RED);
        status.setText(last.up ? "ONLINE" : "OFFLINE · " + last.error);
        status.setTextColor(last.up ? Ui.GREEN : Ui.RED);
        String speed = last.ms < 800 ? "veloce" : last.ms < 2000 ? "normale" : "lento";
        String s = "Risposta " + last.ms + " ms (" + speed + ") · HTTP " + last.code + " · controllato alle " + Screen.clock();
        JSONObject site = o != null ? o.optJSONObject("site") : null;
        if (site != null) {
            s += " · uptime 24h " + site.optString("uptime24h", "–") + "%";
            JSONArray inc = site.optJSONArray("incidents");
            if (inc != null && inc.length() > 0) {
                JSONObject l = inc.optJSONObject(0);
                if (l != null) s += " · ultimo problema " + Rss.ago(l.optLong("start"));
            }
        }
        statusSub.setText(s);
    }

    private void fillKpis(JSONObject o) {
        kpis1.removeAllViews();
        kpis2.removeAllViews();
        JSONObject ga = o != null ? o.optJSONObject("analytics") : null;
        JSONObject wp = o != null ? o.optJSONObject("wordpress") : null;
        kpi(kpis1, "Utenti ora", ga == null ? "–" : String.valueOf(ga.optInt("realtime")), "ultimi 30 min", Ui.GREEN);
        kpi(kpis1, "Utenti oggi", val(ga, "today", "users"), "visualizz. " + val(ga, "today", "views"), Ui.TEXT);
        kpi(kpis1, "Ultimi 7 giorni", val(ga, "d7", "users"), "visualizz. " + val(ga, "d7", "views"), Ui.TEXT);
        kpi(kpis1, "Ultimi 30 giorni", val(ga, "d30", "users"), trend(ga), Ui.TEXT);
        kpi(kpis2, "Da sempre · utenti", val(ga, "total", "users"), ga != null && ga.optJSONObject("total") != null ? "dal " + ga.optJSONObject("total").optString("since") : "", Ui.ACCENT);
        kpi(kpis2, "Da sempre · visualizz.", val(ga, "total", "views"), "", Ui.ACCENT);
        kpi(kpis2, "Articoli", wp == null ? "–" : String.valueOf(wp.optInt("posts")), "pubblicati", Ui.TEXT);
        kpi(kpis2, "Commenti", wp == null ? "–" : String.valueOf(wp.optInt("comments")), "approvati", Ui.TEXT);
        if (o == null) note.setText(Backend.configured() ? "Backend non raggiungibile: mostro il controllo locale." :
                "Per visitatori e storico collega il Worker (Config.WORKER_URL). Lo stato online funziona già.");
        else note.setText("");
    }

    private static String val(JSONObject ga, String group, String key) {
        if (ga == null) return "–";
        JSONObject g = ga.optJSONObject(group);
        if (g == null) return "–";
        return String.format(Locale.ITALY, "%,d", g.optLong(key));
    }

    private static String trend(JSONObject ga) {
        if (ga == null) return "";
        JSONObject d = ga.optJSONObject("d30");
        if (d == null || d.optLong("prevUsers") <= 0) return "";
        double ch = (d.optLong("users") - d.optLong("prevUsers")) * 100.0 / d.optLong("prevUsers");
        return (ch >= 0 ? "▲ " : "▼ ") + String.format(Locale.ITALY, "%.0f%%", Math.abs(ch)) + " vs mese prima";
    }

    private void kpi(LinearLayout parent, String label, String value, String sub, int color) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(10), dp(6), dp(10), dp(6));
        c.setBackground(Ui.round(Ui.SURFACE, dp(12)));
        c.addView(Ui.oneLine(Ui.text(a, label, 10, Ui.MUTED)));
        c.addView(Ui.oneLine(Ui.bold(a, value, 20, color)));
        c.addView(Ui.oneLine(Ui.text(a, sub, 9, sub.startsWith("▼") ? Ui.RED : sub.startsWith("▲") ? Ui.GREEN : Ui.FAINT)));
        LinearLayout.LayoutParams p = Ui.weight(1);
        p.setMargins(parent.getChildCount() == 0 ? 0 : dp(6), 0, 0, 0);
        parent.addView(c, p);
    }

    private void renderCharts(JSONObject o) {
        JSONObject ga = o != null ? o.optJSONObject("analytics") : null;
        JSONArray m = ga != null ? ga.optJSONArray("months") : null;
        if (m != null && m.length() > 0) {
            double[] v = new double[m.length()];
            String[] l = new String[m.length()];
            String[] names = {"gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic"};
            for (int i = 0; i < m.length(); i++) {
                JSONObject x = m.optJSONObject(i);
                v[i] = x.optDouble("users");
                String ym = x.optString("ym");
                try { l[i] = names[Integer.parseInt(ym.substring(4, 6)) - 1]; } catch (Exception e) { l[i] = ym; }
            }
            months.set(v, l, Ui.GREEN);
        }
        JSONObject site = o != null ? o.optJSONObject("site") : null;
        JSONArray ch = site != null ? site.optJSONArray("checks") : null;
        if (ch != null && ch.length() > 0) {
            double[] v = new double[ch.length()];
            int[] cols = new int[ch.length()];
            for (int i = 0; i < ch.length(); i++) {
                JSONObject x = ch.optJSONObject(i);
                boolean up = x != null && x.optBoolean("up");
                v[i] = 1;
                cols[i] = up ? (x.optInt("ms") > 2500 ? Ui.YELLOW : Ui.GREEN) : Ui.RED;
            }
            uptime.set(v, new String[0], Ui.GREEN).colors(cols);
            uptimeLabel.setText(("Disponibilità ultime 24 ore · " + site.optString("uptime24h", "–") + "% · 7 giorni " + site.optString("uptime7d", "–") + "%").toUpperCase(Locale.ROOT));
        }
    }

    private void renderRight(JSONObject o) {
        right.removeAllViews();
        JSONObject ga = o != null ? o.optJSONObject("analytics") : null;
        JSONArray top = ga != null ? ga.optJSONArray("top") : null;
        if (top != null && top.length() > 0) {
            right.addView(SportViews.section(a, "Più letti · 30 giorni"));
            for (int i = 0; i < Math.min(6, top.length()); i++) {
                JSONObject x = top.optJSONObject(i);
                LinearLayout r = Ui.row(a);
                r.addView(Ui.bold(a, (i + 1) + "", 12, Ui.ACCENT), new LinearLayout.LayoutParams(dp(18), ViewGroup.LayoutParams.WRAP_CONTENT));
                r.addView(Ui.oneLine(Ui.text(a, x.optString("title").replace(" - The Singletracks", "").replace(" | The Singletracks", ""), 12, Ui.TEXT)), Ui.weight(1));
                r.addView(Ui.text(a, Bars.compact(x.optDouble("views")), 11, Ui.MUTED));
                r.setPadding(0, dp(3), 0, dp(3));
                right.addView(r);
            }
        }
        right.addView(SportViews.section(a, "Ultimi articoli"));
        LinearLayout list = Ui.col(a);
        right.addView(list);
        Net.cached("site-feed", Config.SITE_FEED, null, 15 * 60_000, (body, fresh, saved) -> {
            List<Rss.Item> items = Rss.parse(body, Config.SITE_NAME);
            list.removeAllViews();
            int max = top != null && top.length() > 0 ? 4 : 8;
            for (int i = 0; i < Math.min(max, items.size()); i++) {
                Rss.Item it = items.get(i);
                LinearLayout r = Ui.col(a);
                r.setPadding(dp(8), dp(4), dp(8), dp(4));
                Ui.focusable(r, 8, Ui.SURFACE);
                r.addView(Ui.oneLine(Ui.text(a, it.title, 12, Ui.TEXT)));
                r.addView(Ui.text(a, Rss.ago(it.time), 10, Ui.FAINT));
                r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
                list.addView(r);
            }
        });
        JSONObject wp = o != null ? o.optJSONObject("wordpress") : null;
        JSONArray com = wp != null ? wp.optJSONArray("latestComments") : null;
        if (com != null && com.length() > 0) {
            right.addView(SportViews.section(a, "Ultimi commenti"));
            for (int i = 0; i < Math.min(2, com.length()); i++) {
                JSONObject c = com.optJSONObject(i);
                right.addView(Ui.oneLine(Ui.bold(a, c.optString("author") + " · " + Rss.ago(c.optLong("date")), 10, Ui.ACCENT)));
                right.addView(Ui.lines(Ui.text(a, c.optString("excerpt"), 11, Ui.MUTED), 2));
            }
        }
    }

    static String hm(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }
}
