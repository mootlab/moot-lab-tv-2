package lab.moot.tv;

import android.graphics.Bitmap;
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
import java.util.List;
import java.util.Locale;

/**
 * Meteo pensato per lo scooter: semaforo per i prossimi 4 tragitti (andata 7-8, ritorno 15:30-16:30),
 * prossime 24 ore ogni 2 ore, previsione 10 giorni e avvisi ufficiali.
 */
public class WeatherScreen extends Screen {

    private LinearLayout rides, hourly, daily, alerts;
    private Weather lastW;
    private JSONObject lastState;
    private long loadedAt;

    public WeatherScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Meteo · " + Config.CITY, Config.RIDE_NAME + ": andata " + Weather.hm(Config.GO_FROM) + "–" + Weather.hm(Config.GO_TO)
                + " · ritorno " + Weather.hm(Config.BACK_FROM) + "–" + Weather.hm(Config.BACK_TO), 0xFF4FA3FF));

        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.TOP);
        rides = Ui.row(a);
        top.addView(rides, Ui.weight(1));
        top.addView(Ui.space(a, 12, 1));
        alerts = Ui.panel(a);
        top.addView(alerts, new LinearLayout.LayoutParams(dp(250), ViewGroup.LayoutParams.MATCH_PARENT));
        main.addView(top, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(140)));
        // nastro scorrevole: oggi e domani su Verona 37132, eventi estremi in evidenza
        ticker = new TextView(a);
        ticker.setTextSize(13);
        ticker.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        ticker.setTextColor(Ui.TEXT);
        ticker.setSingleLine(true);
        ticker.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE);
        ticker.setMarqueeRepeatLimit(-1);
        ticker.setHorizontallyScrolling(true);
        ticker.setPadding(dp(12), dp(7), dp(12), dp(7));
        ticker.setBackground(Ui.round(Ui.SURFACE, dp(10)));
        ticker.setText("Carico gli avvisi di oggi e domani…");
        // riga: nastro degli avvisi + icona per il meteo delle altre città (la pagina di Verona resta com'è)
        LinearLayout tickRow = Ui.row(a);
        tickRow.setGravity(Gravity.CENTER_VERTICAL);
        tickRow.addView(ticker, Ui.weightW(1));
        tickRow.addView(Ui.space(a, 8, 1));
        TextView world = Ui.chip(a, "🌍 Altre città", v -> a.open(new WorldWeatherScreen(a)));
        tickRow.addView(world);
        tickRow.addView(Ui.space(a, 8, 1));
        tickRow.addView(Ui.chip(a, "🌞 Sole, pollini e pericoli", v -> a.open(new SunPollenScreen(a))));
        LinearLayout.LayoutParams tp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.setMargins(0, dp(8), 0, 0);
        main.addView(tickRow, tp);

        main.addView(SportViews.section(a, "Prossime 24 ore"));
        hourly = Ui.row(a);
        main.addView(hourly, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(74)));
        main.addView(SportViews.section(a, "Prossimi giorni"));
        daily = Ui.row(a);
        main.addView(daily, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rides.addView(empty("Carico le previsioni…"), Ui.weight(1));
        return root;
    }

    @Override public View firstFocus() { return rides.getChildCount() > 0 ? rides.getChildAt(0) : null; }

    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Net.cached("weather", Weather.url(), null, 10 * 60_000, (body, fresh, saved) -> {
            Weather w = Weather.parse(body);
            if (w == null) { setUpdated(0, false); return; }
            setUpdated(saved, true);
            lastW = w;
            render(w);
            renderAlerts(lastState);
        });
        renderAlerts(null);
        Backend.state((o, saved) -> { lastState = o; renderAlerts(o); });
    }

    private TextView ticker;

    private void render(Weather w) {
        if (ticker != null) {
            boolean sev = w.severe();
            ticker.setText("📍 Verona 37131/37132   " + w.ticker());
            ticker.setTextColor(sev ? 0xFFFFFFFF : Ui.TEXT);
            ticker.setBackground(Ui.round(sev ? 0xFF8A1C1C : Ui.SURFACE, dp(10)));
            ticker.setSelected(true);
        }
        rides.removeAllViews();
        List<Weather.Ride> list = w.nextRides(4);
        for (int i = 0; i < list.size(); i++) {
            rides.addView(rideCard(list.get(i)), Ui.weight(1));
            if (i < list.size() - 1) rides.addView(Ui.space(a, 8, 1));
        }

        // ore: dalle prossime, ogni 2 ore, 12 caselle
        hourly.removeAllViews();
        Calendar now = Calendar.getInstance();
        String key = String.format(Locale.ROOT, "%04d-%02d-%02dT%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH), now.get(Calendar.HOUR_OF_DAY));
        int start = 0;
        for (int i = 0; i < w.hours.size(); i++) if (w.hours.get(i).time.startsWith(key)) { start = i; break; }
        for (int k = 0; k < 12; k++) {
            int i = start + k * 2;
            if (i >= w.hours.size()) break;
            Weather.Hour h = w.hours.get(i);
            LinearLayout c = Ui.col(a);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(0, dp(4), 0, dp(4));
            c.setBackground(Ui.round(k % 2 == 0 ? Ui.SURFACE : Ui.SURFACE_2, dp(8)));
            int hh = Integer.parseInt(h.time.substring(11, 13));
            c.addView(Ui.bold(a, String.format(Locale.ROOT, "%02d:00", hh), 10, Ui.MUTED));
            c.addView(Ui.text(a, Weather.icon(h.code, hh >= 7 && hh <= 17), 16, Ui.TEXT));
            c.addView(Ui.bold(a, Weather.fmt(h.t) + "°", 14, h.t <= 1 ? 0xFF7FD3FF : Ui.TEXT));
            c.addView(Ui.text(a, "☔" + Math.round(h.prob) + "%  💨" + Math.round(h.gust), 9, h.prob >= 50 ? 0xFF4FA3FF : h.gust >= 35 ? Ui.ORANGE : Ui.FAINT));
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.setMargins(dp(2), 0, dp(2), 0);
            hourly.addView(c, p);
        }

        // giorni (salta ieri: past_days=1)
        daily.removeAllViews();
        for (int i = 1; i < w.days.size() && i <= 10; i++) {
            Weather.Day d = w.days.get(i);
            LinearLayout c = Ui.col(a);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(0, dp(5), 0, dp(5));
            Ui.focusable(c, 10, Ui.SURFACE);
            c.addView(Ui.bold(a, Weather.dayName(d.date), 12, i == 1 ? Ui.ACCENT : Ui.TEXT));
            // icona disegnata grande: sole giallo / arancio / rosso col caldo, pioggia, neve, temporale ben distinti
            WeatherIcon wi = new WeatherIcon(a);
            wi.set(d.code, true, d.max);
            c.addView(wi, new LinearLayout.LayoutParams(dp(46), dp(46)));
            c.addView(Ui.oneLine(Ui.bold(a, Weather.desc(d.code), 10, d.code >= 95 ? 0xFFFFD43B : (d.code >= 71 && d.code <= 77) || d.code == 85 || d.code == 86 ? 0xFF9FD8FF : d.code >= 51 ? 0xFF4FA3FF : d.max >= 33 ? 0xFFFF6B6B : d.max >= 28 ? Ui.ORANGE : Ui.MUTED)));
            // minima e massima sulla stessa riga
            LinearLayout mm = Ui.row(a);
            mm.setGravity(Gravity.CENTER);
            mm.addView(Ui.text(a, Weather.fmt(d.min) + "°", 13, d.min <= 0 ? 0xFF7FD3FF : Ui.MUTED));
            mm.addView(Ui.text(a, "  /  ", 11, Ui.FAINT));
            mm.addView(Ui.bold(a, Weather.fmt(d.max) + "°", 15, Ui.TEXT));
            c.addView(mm);
            c.addView(Ui.oneLine(Ui.text(a, "☔ " + Math.round(d.prob) + "%  💨 " + Math.round(d.gust), 10, d.prob >= 50 ? 0xFF4FA3FF : d.gust >= 40 ? Ui.ORANGE : Ui.FAINT)));
            if (d.snow > 0) c.addView(Ui.text(a, "❄ " + Weather.fmt(d.snow) + " cm", 10, 0xFF7FD3FF));
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.setMargins(dp(2), 0, dp(2), 0);
            daily.addView(c, p);
        }
    }

    private View rideCard(Weather.Ride r) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(10), dp(12), dp(10));
        Ui.focusable(c, 14, Ui.SURFACE);
        LinearLayout head = Ui.row(a);
        head.addView(Ui.dot(a, Weather.color(r.level), 12));
        head.addView(Ui.space(a, 8, 1));
        String[] parts = r.label.split(" · ", 2);
        head.addView(Ui.oneLine(Ui.bold(a, parts[0], 14, Ui.TEXT)), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        c.addView(head);
        String when = parts.length > 1 ? parts[1].substring(0, 1).toUpperCase(java.util.Locale.ITALY) + parts[1].substring(1) + " · " + r.window : r.window;
        c.addView(Ui.oneLine(Ui.text(a, when, 11, Ui.MUTED)));
        TextView v = Ui.bold(a, Weather.verdict(r.level), 15, Weather.color(r.level));
        v.setPadding(0, dp(6), 0, dp(4));
        c.addView(v);
        if (r.valid) {
            c.addView(Ui.oneLine(Ui.text(a, Weather.fmt(r.tMin) + "°/" + Weather.fmt(r.tMax) + "°  ☔ " + Math.round(r.probMax) + "%  💨 " + Math.round(r.gustMax), 11, Ui.TEXT)));
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(2, r.reasons.size()); i++) { if (sb.length() > 0) sb.append("\n"); sb.append("• ").append(r.reasons.get(i)); }
        TextView why = Ui.lines(Ui.text(a, sb.toString(), 11, Ui.MUTED), 3);
        why.setPadding(0, dp(4), 0, 0);
        c.addView(why);
        return c;
    }

    private void renderAlerts(JSONObject o) {
        alerts.removeAllViews();
        alerts.addView(SportViews.section(a, "Allerte e pericoli"));
        JSONObject al = o != null ? o.optJSONObject("alerts") : null;
        JSONArray items = al != null ? al.optJSONArray("items") : null;
        if (items != null && items.length() > 0) {
            for (int i = 0; i < Math.min(2, items.length()); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it == null) continue;
                String lv = it.optString("level", "yellow");
                int col = lv.equals("red") ? Ui.RED : lv.equals("orange") ? Ui.ORANGE : Ui.YELLOW;
                alerts.addView(Ui.lines(Ui.bold(a, "⚠ " + it.optString("event"), 12, col), 2));
                alerts.addView(Ui.lines(Ui.text(a, it.optString("when").isEmpty() ? "periodo non indicato" : "📅 " + it.optString("when"), 11, Ui.TEXT), 2));
            }
        } else if (al != null) {
            alerts.addView(Ui.oneLine(Ui.bold(a, "●  Allerta ufficiale: nessuna", 12, Ui.GREEN)));
        } else {
            alerts.addView(Ui.oneLine(Ui.text(a, "Allerta ufficiale: non disponibile", 11, Ui.FAINT)));
        }
        alerts.addView(Ui.space(a, 1, 6));
        if (lastW != null) {
            List<Weather.Hazard> hz = lastW.hazards();
            for (int i = 0; i < Math.min(items != null && items.length() > 0 ? 3 : 4, hz.size()); i++) {
                Weather.Hazard h = hz.get(i);
                if (!h.day.isEmpty()) {
                    TextView d = Ui.bold(a, "📅 " + h.day, 10, Ui.MUTED);
                    d.setPadding(0, dp(4), 0, 0);
                    alerts.addView(d);
                }
                TextView t = Ui.lines(Ui.text(a, h.icon + "  " + h.text, 11, Weather.color(h.level)), 2);
                t.setPadding(0, dp(1), 0, dp(2));
                alerts.addView(t);
            }
        }
    }
}
