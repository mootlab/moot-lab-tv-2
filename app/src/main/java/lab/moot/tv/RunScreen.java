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
import java.util.Locale;

/**
 * Corsa personale (Strava; Garmin sincronizza automaticamente su Strava):
 * profilo, totali anno / 4 settimane / sempre, km a settimana, ultime uscite.
 */
public class RunScreen extends Screen {

    private LinearLayout body;
    private long loadedAt;

    public RunScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Corsa · " + Config.OWNER_NAME, "Strava · Garmin", 0xFFFC4C02));
        body = Ui.col(a);
        main.addView(body, Ui.weightV(1));
        body.addView(empty("Carico le attività…"));
        return root;
    }

    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.state((o, saved) -> {
            JSONObject s = o != null ? o.optJSONObject("strava") : null;
            if (s == null || s.optJSONObject("athlete") == null) {
                body.removeAllViews();
                body.addView(empty(Backend.configured()
                        ? "Strava non ancora collegato.\nApri dal PC: " + Config.WORKER_URL + "/strava/connect"
                        : "Per la sezione corsa serve il Worker (vedi LEGGIMI): collega Strava una volta sola e qui compaiono tutte le uscite."), Ui.weightV(1));
                setUpdated(0, true);
                return;
            }
            setUpdated(saved, true);
            render(s);
        });
    }

    private void render(JSONObject s) {
        body.removeAllViews();
        JSONObject ath = s.optJSONObject("athlete");
        LinearLayout top = Ui.row(a);
        ImageView photo = Ui.image(a, 56, 56);
        photo.setBackground(Ui.round(Ui.SURFACE, dp(28)));
        photo.setClipToOutline(true);
        Img.load(photo, ath.optString("photo"), 200);
        top.addView(photo);
        top.addView(Ui.space(a, 12, 1));
        LinearLayout who = Ui.col(a);
        who.addView(Ui.bold(a, Ui.or(ath.optString("name"), Config.OWNER_NAME), 22, Ui.TEXT));
        who.addView(Ui.text(a, ath.optString("city"), 12, Ui.MUTED));
        top.addView(who, Ui.weight(1));
        top.addView(total("Quest'anno", s.optJSONObject("ytd")));
        top.addView(Ui.space(a, 8, 1));
        top.addView(total("Ultime 4 settimane", s.optJSONObject("recent")));
        top.addView(Ui.space(a, 8, 1));
        top.addView(total("Da sempre", s.optJSONObject("all")));
        body.addView(top);
        body.addView(Ui.space(a, 1, 10));

        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout chart = Ui.panel(a);
        chart.addView(SportViews.section(a, "Km a settimana"));
        Bars bars = new Bars(a);
        JSONArray weeks = s.optJSONArray("weeks");
        if (weeks != null) {
            double[] v = new double[weeks.length()];
            String[] l = new String[weeks.length()];
            for (int i = 0; i < weeks.length(); i++) {
                JSONObject w = weeks.optJSONObject(i);
                v[i] = w.optDouble("km");
                l[i] = w.optString("label");
            }
            bars.set(v, l, 0xFFFC4C02);
        }
        chart.addView(bars, Ui.weightV(1));
        cols.addView(chart, Ui.weight(1));
        cols.addView(Ui.space(a, 12, 1));

        LinearLayout list = Ui.panel(a);
        list.addView(SportViews.section(a, "Ultime uscite"));
        JSONArray acts = s.optJSONArray("activities");
        if (acts != null) {
            for (int i = 0; i < Math.min(8, acts.length()); i++) list.addView(activity(acts.optJSONObject(i)));
        }
        cols.addView(list, Ui.weight(1.3f));
        body.addView(cols, Ui.weightV(1));
    }

    private View total(String label, JSONObject t) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        c.setBackground(Ui.round(Ui.SURFACE, dp(12)));
        c.addView(Ui.text(a, label, 10, Ui.MUTED));
        if (t != null) {
            c.addView(Ui.bold(a, String.format(Locale.ITALY, "%,.0f km", t.optDouble("distance") / 1000), 20, Ui.TEXT));
            c.addView(Ui.text(a, t.optInt("count") + " corse · " + hours(t.optLong("moving")) + " · " + Math.round(t.optDouble("elev")) + " m D+", 10, Ui.FAINT));
        }
        c.setMinimumWidth(dp(150));
        return c;
    }

    private View activity(JSONObject x) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(8), dp(4), dp(8), dp(4));
        Ui.focusable(r, 8, Ui.SURFACE);
        LinearLayout l = Ui.col(a);
        l.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 12, Ui.TEXT)));
        l.addView(Ui.oneLine(Ui.text(a, day(x.optLong("date")) + " · " + x.optString("type"), 10, Ui.FAINT)));
        r.addView(l, Ui.weight(1));
        TextView km = Ui.bold(a, String.format(Locale.ITALY, "%.1f km", x.optDouble("distance") / 1000), 13, 0xFFFC4C02);
        km.setGravity(Gravity.END);
        r.addView(km, new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView pace = Ui.text(a, pace(x.optDouble("distance"), x.optLong("moving")) + "\n" + Math.round(x.optDouble("elev")) + " m" + (x.optInt("hr") > 0 ? " · " + x.optInt("hr") + " bpm" : ""), 10, Ui.MUTED);
        pace.setGravity(Gravity.END);
        r.addView(pace, new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    static String hours(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + " h " + m + "'" : m + " min";
    }

    static String pace(double meters, long sec) {
        if (meters <= 0 || sec <= 0) return "";
        double secPerKm = sec / (meters / 1000);
        return String.format(Locale.ROOT, "%d'%02d\"/km", (int) (secPerKm / 60), (int) (secPerKm % 60));
    }

    static String day(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Weather.dayName(c, true);
    }
}
