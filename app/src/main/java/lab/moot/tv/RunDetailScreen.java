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
import java.util.Iterator;
import java.util.Locale;

/**
 * Scheda giocatore stile videogioco: avatar Strava, livello ed esperienza (km), anno vs anno scorso,
 * VDOT (stima VO2max) e tendenza, previsioni gara, carico di allenamento, scarpe con usura, km a settimana, ultime uscite.
 */
public class RunDetailScreen extends Screen {

    private static final int ORANGE = 0xFFFC4C02;
    private LinearLayout body;
    private JSONObject gar;
    private long loadedAt;

    public RunDetailScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Corsa · dettagli", "Previsioni, km a settimana, scarpe, ultime uscite", ORANGE));
        body = Ui.col(a);
        main.addView(body, Ui.weightV(1));
        body.addView(empty("Carico la tua scheda…"));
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
                        ? "Strava non ancora collegato.\nDal telefono o dal PC apri il link \"strava/connect\" del tuo backend e premi Autorizza."
                        : "Per la scheda corsa serve il backend."), Ui.weightV(1));
                setUpdated(0, true);
                return;
            }
            setUpdated(saved, true);
            gar = o.optJSONObject("garmin");
            render(s);
            renderGarmin(gar);
        });
    }

    private void render(JSONObject s) {
        body.removeAllViews();
        JSONObject ath = s.optJSONObject("athlete");

        // ---------------- riga 1: giocatore + 3 indicatori
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout av = new FrameLayout(a);
        ImageView photo = new ImageView(a);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(Ui.SURFACE_2);
        circle.setStroke(dp(3), ORANGE);
        photo.setBackground(circle);
        photo.setClipToOutline(true);
        photo.setPadding(dp(3), dp(3), dp(3), dp(3));
        Img.load(photo, ath.optString("photo"), 300);
        av.addView(photo, new FrameLayout.LayoutParams(dp(84), dp(84)));
        TextView lvl = Ui.bold(a, "LV " + s.optInt("level", 1), 12, 0xFF000000);
        lvl.setPadding(dp(7), dp(2), dp(7), dp(2));
        lvl.setBackground(Ui.round(Ui.ACCENT, dp(8)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        av.addView(lvl, lp);
        top.addView(av, new LinearLayout.LayoutParams(dp(90), dp(92)));
        top.addView(Ui.space(a, 12, 1));

        LinearLayout who = Ui.col(a);
        who.addView(Ui.oneLine(Ui.bold(a, Ui.or(ath.optString("name"), Config.OWNER_NAME), 24, Ui.TEXT)));
        String extra = (ath.optDouble("weight") > 0 ? "   ·   " + String.format(Locale.ITALY, "%.1f kg", ath.optDouble("weight")) : "")
                + (ath.optString("since").isEmpty() ? "" : "   ·   su Strava dal " + ath.optString("since"));
        who.addView(Ui.oneLine(Ui.text(a, ath.optString("city") + "   ·   " + String.format(Locale.ITALY, "%,d", s.optInt("allKm")) + " km in carriera" + extra, 12, Ui.MUTED)));
        // barra esperienza
        LinearLayout xp = Ui.row(a);
        xp.setPadding(0, dp(8), 0, dp(2));
        int prog = s.optInt("levelProgress");
        View fill = new View(a);
        fill.setBackground(Ui.round(Ui.ACCENT, dp(4)));
        View rest = new View(a);
        rest.setBackground(Ui.round(Ui.SURFACE_2, dp(4)));
        xp.addView(fill, new LinearLayout.LayoutParams(0, dp(8), Math.max(1, prog)));
        xp.addView(rest, new LinearLayout.LayoutParams(0, dp(8), Math.max(1, 100 - prog)));
        who.addView(xp, Ui.lp(dp(260), ViewGroup.LayoutParams.WRAP_CONTENT));
        who.addView(Ui.text(a, "Esperienza: " + prog + "% verso il livello " + (s.optInt("level", 1) + 1) + " (250 km per livello)", 10, Ui.FAINT));
        top.addView(who, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        int year = Calendar.getInstance().get(Calendar.YEAR);
        double yk = s.optDouble("yearKm"), pk = s.optDouble("prevYearToDateKm");
        String cmp = pk > 0 ? ((yk >= pk ? "▲ " : "▼ ") + Math.round(Math.abs(yk - pk) / pk * 100) + "% vs " + (year - 1) + " a oggi") : "";
        top.addView(tile("Anno " + year, String.format(Locale.ITALY, "%,.0f km", yk), cmp + "\n" + (year - 1) + ": " + String.format(Locale.ITALY, "%,.0f km", s.optDouble("prevYearKm")), yk >= pk ? Ui.GREEN : Ui.ORANGE));
        top.addView(Ui.space(a, 8, 1));
        String vt = s.optString("vdotTrend");
        String[] v2 = RunScreen.vo2(gar, s.optDouble("vdot", 0), vt);
        top.addView(tile(v2[0], v2[1], v2[2].replace(" · ", "\n"), v2[3].equals("O") ? Ui.ORANGE : Ui.GREEN));
        top.addView(Ui.space(a, 8, 1));
        JSONObject load = s.optJSONObject("load");
        top.addView(tile("Stato di forma", load != null ? load.optDouble("acute") + " km / 7 gg" : "–",
                load != null ? load.optString("status") + "\nmedia " + load.optDouble("chronic") + " km/sett" : "", loadColor(load)));
        body.addView(top);
        body.addView(Ui.space(a, 1, 8));
        garminRow = Ui.row(a);
        body.addView(garminRow);
        body.addView(Ui.space(a, 1, 8));

        // ---------------- riga 2: previsioni | km/settimana | scarpe + uscite
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);

        LinearLayout pred = Ui.panel(a);
        pred.addView(SportViews.section(a, "Previsioni gara"));
        JSONObject p = s.optJSONObject("predictions");
        if (p != null) {
            double[] dist = {5, 10, 21.0975, 42.195};
            int k = 0;
            for (Iterator<String> it = p.keys(); it.hasNext(); k++) {
                String name = it.next();
                long sec = p.optLong(name);
                LinearLayout r = Ui.row(a);
                r.setPadding(0, dp(3), 0, dp(3));
                r.addView(Ui.text(a, name, 13, Ui.MUTED), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                LinearLayout right = Ui.col(a);
                right.setGravity(Gravity.END);
                TextView t = Ui.bold(a, sec > 0 ? time(sec) : "–", 16, Ui.TEXT);
                t.setGravity(Gravity.END);
                right.addView(t);
                if (sec > 0 && k < dist.length) {
                    TextView pc = Ui.text(a, pace(sec / dist[k]) + "/km", 10, Ui.FAINT);
                    pc.setGravity(Gravity.END);
                    right.addView(pc);
                }
                r.addView(right);
                pred.addView(r);
            }
        }
        pred.addView(Ui.space(a, 1, 6));
        int avgPace = s.optInt("avgPace"), hr = s.optInt("avgHr");
        pred.addView(Ui.text(a, "Ultime 4 settimane:  " + (avgPace > 0 ? pace(avgPace) + "/km" : "–") + (hr > 0 ? "   ·   ❤ " + hr + " bpm" : ""), 11, Ui.MUTED));
        cols.addView(pred, Ui.weight(0.9f));
        cols.addView(Ui.space(a, 10, 1));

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
                l[i] = i % 2 == 1 ? w.optString("label") : "";
            }
            bars.set(v, l, ORANGE);
        }
        chart.addView(bars, Ui.weightV(1));
        JSONArray trend = s.optJSONArray("trend");
        if (trend != null && trend.length() > 0) {
            chart.addView(SportViews.section(a, "Andamento VDOT (blocchi di 4 settimane)"));
            Bars tb = new Bars(a);
            double[] v = new double[trend.length()];
            String[] l = new String[trend.length()];
            for (int i = 0; i < trend.length(); i++) { v[i] = trend.optJSONObject(i).optDouble("vdot"); l[i] = trend.optJSONObject(i).optString("label"); }
            tb.set(v, l, Ui.GREEN);
            chart.addView(tb, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(70)));
        }
        cols.addView(chart, Ui.weight(1.1f));
        cols.addView(Ui.space(a, 10, 1));

        LinearLayout right = Ui.panel(a);
        JSONArray shoes = s.optJSONArray("shoes");
        right.addView(SportViews.section(a, "Le mie scarpe"));
        if (shoes == null || shoes.length() == 0) {
            right.addView(Ui.text(a, "Nessuna scarpa su Strava (o permesso profilo non ancora dato: ricollega Strava).", 11, Ui.FAINT));
        } else {
            int paused = 0;
            for (int i = 0; i < shoes.length(); i++) {
                JSONObject sh = shoes.optJSONObject(i);
                if (sh.has("active") && !sh.optBoolean("active")) { paused++; if (paused > 1) continue; }
                right.addView(shoe(sh));
            }
            if (paused > 1) right.addView(Ui.text(a, "+" + (paused - 1) + " altre scarpe in pausa", 10, Ui.FAINT));
        }
        right.addView(SportViews.section(a, "Ultime uscite"));
        JSONArray acts = s.optJSONArray("activities");
        int max = shoes == null || shoes.length() <= 2 ? 5 : 3;
        for (int i = 0; acts != null && i < Math.min(max, acts.length()); i++) right.addView(activity(acts.optJSONObject(i)));
        cols.addView(right, Ui.weight(1.2f));
        body.addView(cols, Ui.weightV(1));

        TextView note = Ui.text(a, "Previsioni gara stimate dalle tue corse (metodo Jack Daniels). VO₂max da Garmin Connect.", 9, Ui.FAINT);
        note.setPadding(0, dp(4), 0, 0);
        body.addView(note);
    }

    private LinearLayout garminRow;

    /** Striscia "Salute Garmin": compare solo con i valori che Garmin restituisce davvero. */
    private void renderGarmin(JSONObject g) {
        if (garminRow == null) return;
        garminRow.removeAllViews();
        if (g == null || !g.has("endpoints")) return;
        java.util.List<String[]> items = new java.util.ArrayList<>();
        if (!g.isNull("restingHr") && g.optInt("restingHr") > 0) items.add(new String[]{"❤", "Riposo " + g.optInt("restingHr") + " bpm" + (g.optInt("restingHr7") > 0 ? " (7gg " + g.optInt("restingHr7") + ")" : "")});
        if (!g.isNull("hrvLast") && g.optInt("hrvLast") > 0) items.add(new String[]{"〰", "HRV " + g.optInt("hrvLast") + " ms" + (g.optString("hrvStatus").isEmpty() || g.isNull("hrvStatus") ? "" : " · " + hrv(g.optString("hrvStatus")))});
        if (!g.isNull("sleepHours") && g.optDouble("sleepHours") > 0) items.add(new String[]{"😴", String.format(Locale.ITALY, "%.1f h", g.optDouble("sleepHours")) + (g.optInt("sleepScore") > 0 ? " · score " + g.optInt("sleepScore") : "")});
        if (!g.isNull("bodyBattery") && g.optInt("bodyBattery") > 0) items.add(new String[]{"🔋", "Body Battery " + g.optInt("bodyBattery")});
        if (!g.isNull("steps") && g.optInt("steps") > 0) items.add(new String[]{"👣", String.format(Locale.ITALY, "%,d passi", g.optInt("steps"))});
        if (!g.isNull("stress") && g.optInt("stress") > 0) items.add(new String[]{"🧠", "Stress " + g.optInt("stress")});
        if (!g.isNull("vo2max") && g.optDouble("vo2max") > 0) items.add(new String[]{"🫁", "VO₂max Garmin " + Math.round(g.optDouble("vo2max"))});
        if (!g.isNull("fitnessAge") && g.optInt("fitnessAge") > 0) items.add(new String[]{"🧬", "Età fitness " + g.optInt("fitnessAge")});
        if (!g.isNull("heightCm") && g.optDouble("heightCm") > 0) items.add(new String[]{"📏", Math.round(g.optDouble("heightCm")) + " cm"});
        if (!g.isNull("weightKg") && g.optDouble("weightKg") > 0) items.add(new String[]{"⚖", String.format(Locale.ITALY, "%.1f kg", g.optDouble("weightKg"))});
        if (items.isEmpty()) {
            garminRow.addView(Ui.text(a, "Garmin collegato: i dati di salute arrivano entro pochi minuti.", 11, Ui.FAINT));
            return;
        }
        garminRow.addView(Ui.bold(a, "GARMIN  ", 10, 0xFF00A6E3));
        for (String[] it : items) {
            TextView t = Ui.oneLine(Ui.bold(a, it[0] + " " + it[1], 11, Ui.TEXT));
            t.setPadding(dp(8), dp(4), dp(8), dp(4));
            t.setBackground(Ui.round(Ui.SURFACE, dp(8)));
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, dp(6), 0);
            garminRow.addView(t, p);
        }
    }

    private static String hrv(String s) {
        switch (s.toUpperCase(Locale.ROOT)) {
            case "BALANCED": return "bilanciato";
            case "UNBALANCED": return "sbilanciato";
            case "LOW": return "basso";
            case "POOR": return "scarso";
            default: return s.toLowerCase(Locale.ROOT);
        }
    }

    private static int loadColor(JSONObject l) {
        if (l == null) return Ui.MUTED;
        double r = l.optDouble("ratio");
        return r > 1.5 ? Ui.RED : r > 1.15 ? Ui.GREEN : r >= 0.8 ? Ui.ACCENT : 0xFF4FA3FF;
    }

    private View tile(String label, String value, String sub, int color) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        c.setBackground(Ui.roundStroke(Ui.SURFACE, dp(14), dp(1), Ui.LINE));
        c.addView(Ui.oneLine(Ui.text(a, label, 10, Ui.MUTED)));
        c.addView(Ui.oneLine(Ui.bold(a, value, 22, color)));
        c.addView(Ui.lines(Ui.text(a, sub, 10, Ui.FAINT), 2));
        c.setMinimumWidth(dp(150));
        c.setLayoutParams(new LinearLayout.LayoutParams(dp(158), ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private View shoe(JSONObject sh) {
        LinearLayout c = Ui.col(a);
        c.setPadding(0, dp(2), 0, dp(4));
        LinearLayout r = Ui.row(a);
        boolean act = !sh.has("active") || sh.optBoolean("active");
        r.addView(Ui.oneLine(Ui.bold(a, (act ? "👟 " : "💤 ") + sh.optString("name"), 12, act ? Ui.TEXT : Ui.FAINT)), Ui.weight(1));
        int km = sh.optInt("km");
        String extra = act ? (sh.optInt("recentKm") > 0 ? "  · " + sh.optInt("recentKm") + " km in 60 gg" : "") : "  · in pausa";
        r.addView(Ui.text(a, km + " km" + extra, 11, !act ? Ui.FAINT : km > 650 ? Ui.RED : km > 500 ? Ui.ORANGE : Ui.MUTED));
        c.addView(r);
        // usura: 700 km = da cambiare
        float used = Math.min(1f, km / 700f);
        LinearLayout bar = Ui.row(a);
        bar.setPadding(0, dp(3), 0, 0);
        View f = new View(a);
        f.setBackground(Ui.round(used > 0.93f ? Ui.RED : used > 0.7f ? Ui.ORANGE : Ui.GREEN, dp(2)));
        View e = new View(a);
        e.setBackground(Ui.round(Ui.SURFACE_2, dp(2)));
        bar.addView(f, new LinearLayout.LayoutParams(0, dp(4), Math.max(0.01f, used)));
        bar.addView(e, new LinearLayout.LayoutParams(0, dp(4), Math.max(0.01f, 1 - used)));
        c.addView(bar);
        return c;
    }

    private View activity(JSONObject x) {
        LinearLayout r = Ui.row(a);
        r.setPadding(dp(6), dp(3), dp(6), dp(3));
        Ui.focusable(r, 8, Ui.SURFACE);
        LinearLayout l = Ui.col(a);
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        String k = x.optString("kind");
        if (!k.isEmpty()) {
            top.addView(Ui.badge(a, kindLabel(k), kindColor(k), 0xFF000000));
            top.addView(Ui.space(a, 6, 1));
        }
        top.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 11, Ui.TEXT)), Ui.weightW(1));
        l.addView(top);
        l.addView(Ui.oneLine(Ui.text(a, day(x.optLong("date")) + " · " + x.optString("type") + (x.optInt("hr") > 0 ? " · ❤ " + x.optInt("hr") : ""), 9, Ui.FAINT)));
        r.addView(l, Ui.weightW(1));
        LinearLayout rr = Ui.col(a);
        rr.setGravity(Gravity.END);
        TextView km = Ui.bold(a, String.format(Locale.ITALY, "%.1f km", x.optDouble("distance") / 1000), 12, ORANGE);
        km.setGravity(Gravity.END);
        rr.addView(km);
        double d = x.optDouble("distance");
        TextView pc = Ui.text(a, d > 0 ? pace(x.optLong("moving") / (d / 1000)) + "/km" : "", 9, Ui.MUTED);
        pc.setGravity(Gravity.END);
        rr.addView(pc);
        r.addView(rr);
        return r;
    }

    static String kindLabel(String k) {
        switch (k) { case "Scarico": return "SCARICO"; case "Lento": return "LENTO"; case "Qualità": return "QUALITÀ"; case "Lungo": return "LUNGO"; case "Gara": return "GARA"; default: return k.toUpperCase(Locale.ROOT); }
    }

    static int kindColor(String k) {
        switch (k) { case "Scarico": return 0xFF7FD3FF; case "Lento": return Ui.GREEN; case "Qualità": return Ui.ORANGE; case "Lungo": return 0xFFB18CFF; case "Gara": return Ui.RED; default: return Ui.MUTED; }
    }

    static String time(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) : String.format(Locale.ROOT, "%d:%02d", m, s);
    }

    static String pace(double secPerKm) {
        if (secPerKm <= 0 || Double.isNaN(secPerKm) || Double.isInfinite(secPerKm)) return "";
        return String.format(Locale.ROOT, "%d'%02d\"", (int) (secPerKm / 60), (int) (secPerKm % 60));
    }

    static String day(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return Weather.dayName(c, true);
    }

    static String hours(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + " h " + m + "'" : m + " min";
    }
}
