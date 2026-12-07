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
import java.util.Locale;

/**
 * Sole e pollini a Verona: indice UV ora per ora (quando stare attenti a uscire) e pollini dei prossimi 4 giorni,
 * con in evidenza graminacee e olivo. Dati Open-Meteo / Copernicus CAMS (modello europeo), bollettino completo 3B/ARPAV.
 */
public class SunPollenScreen extends Screen {

    private static final int SUN = 0xFFFFB020;
    private LinearLayout uvBox, pollenBox;
    private View first;
    private long loadedAt;

    public SunPollenScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🌞 Sole e pollini · Verona", "Indice UV ora per ora · pollini prossimi 4 giorni (graminacee e olivo in evidenza)", SUN));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        uvBox = Ui.panel(a);
        pollenBox = Ui.panel(a);
        Ui.focusable(uvBox, 14, Ui.SURFACE);
        first = uvBox;
        cols.addView(uvBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(pollenBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.25f));
        main.addView(cols, Ui.weightV(1));
        uvBox.addView(empty("Carico l'indice UV…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 30 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        final String url = "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=" + Config.LAT + "&longitude=" + Config.LON
                + "&hourly=uv_index,grass_pollen,olive_pollen,birch_pollen,alder_pollen,ragweed_pollen,mugwort_pollen&timezone=Europe%2FRome&forecast_days=4";
        Net.POOL.execute(() -> {
            String body = Net.sync("sunpollen", url, null, 30 * 60_000);
            Net.MAIN.post(() -> {
                try { render(new JSONObject(body)); setUpdated(System.currentTimeMillis(), true); }
                catch (Exception e) { uvBox.removeAllViews(); uvBox.addView(empty("Dati non disponibili ora, riprovo tra poco.")); }
            });
        });
    }

    // ------------------------------------------------------------------ UV

    static String uvLevel(double uv) { return uv < 3 ? "Basso" : uv < 6 ? "Moderato" : uv < 8 ? "Alto" : uv < 11 ? "Molto alto" : "Estremo"; }
    static int uvColor(double uv) { return uv < 3 ? Ui.GREEN : uv < 6 ? Ui.YELLOW : uv < 8 ? Ui.ORANGE : uv < 11 ? Ui.RED : 0xFFB04CFF; }
    static String uvAdvice(double uv) {
        if (uv < 3) return "Puoi stare fuori tranquillo. Occhiali da sole se c'è neve o acqua.";
        if (uv < 6) return "Crema SPF 30 e cappello se stai fuori a lungo; all'ombra nelle ore centrali.";
        if (uv < 8) return "Crema SPF 50, cappello e occhiali. Evita il sole diretto tra le 12 e le 16.";
        if (uv < 11) return "Evita di uscire tra le 11 e le 16. Bimbi sempre all'ombra, crema ogni 2 ore.";
        return "Rischio estremo: resta all'ombra nelle ore centrali, pelle coperta.";
    }

    private void render(JSONObject o) {
        JSONObject h = o.optJSONObject("hourly");
        JSONArray time = h != null ? h.optJSONArray("time") : null;
        if (time == null) throw new RuntimeException("vuoto");
        JSONArray uv = h.optJSONArray("uv_index");
        Calendar now = Calendar.getInstance();
        String today = String.format(Locale.ROOT, "%04d-%02d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        // --- UV di oggi
        uvBox.removeAllViews();
        uvBox.addView(Ui.bold(a, "☀️ Indice UV di oggi", 16, Ui.TEXT));
        double max = 0; int maxH = 0, from = -1, to = -1;
        for (int i = 0; i < time.length(); i++) {
            String t = time.optString(i);
            if (!t.startsWith(today)) continue;
            double v = uv != null ? uv.optDouble(i, 0) : 0;
            int hr = Integer.parseInt(t.substring(11, 13));
            if (v > max) { max = v; maxH = hr; }
            if (v >= 3) { if (from < 0) from = hr; to = hr; }
        }
        TextView big = Ui.light(a, String.format(Locale.ITALY, "%.0f", max), 64, uvColor(max));
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(big);
        r.addView(Ui.space(a, 14, 1));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.bold(a, uvLevel(max) + " · massimo alle " + maxH + ":00", 18, uvColor(max)));
        c.addView(Ui.text(a, from < 0 ? "Oggi il sole non brucia: UV sempre sotto 3." : "Attenzione dalle " + from + ":00 alle " + (to + 1) + ":00 (UV 3 o più)", 13, Ui.TEXT));
        r.addView(c, Ui.weightW(1));
        uvBox.addView(r);
        TextView adv = Ui.text(a, uvAdvice(max), 14, Ui.TEXT);
        adv.setPadding(0, dp(6), 0, dp(10));
        uvBox.addView(adv);
        // barre orarie 7–20
        LinearLayout bars = Ui.row(a);
        bars.setGravity(Gravity.BOTTOM);
        for (int i = 0; i < time.length(); i++) {
            String t = time.optString(i);
            if (!t.startsWith(today)) continue;
            int hr = Integer.parseInt(t.substring(11, 13));
            if (hr < 7 || hr > 20) continue;
            double v = uv != null ? uv.optDouble(i, 0) : 0;
            LinearLayout col = Ui.col(a);
            col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            col.addView(Ui.text(a, String.format(Locale.ITALY, "%.0f", v), 10, Ui.MUTED));
            View b = new View(a);
            b.setBackground(Ui.round(uvColor(v), dp(3)));
            col.addView(b, new LinearLayout.LayoutParams(dp(14), dp(4 + (int) Math.min(110, v * 11))));
            col.addView(Ui.text(a, String.valueOf(hr), 10, hr == now.get(Calendar.HOUR_OF_DAY) ? Ui.ACCENT : Ui.FAINT));
            bars.addView(col, Ui.weightW(1));
        }
        uvBox.addView(bars, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        // prossimi giorni
        uvBox.addView(Ui.space(a, 1, 10));
        uvBox.addView(Ui.text(a, "Prossimi giorni (UV massimo)", 12, Ui.MUTED));
        String[] days = new String[4]; double[] dmax = new double[4]; int nd = 0;
        for (int i = 0; i < time.length(); i++) {
            String d = time.optString(i).substring(0, 10);
            if (nd == 0 || !days[nd - 1].equals(d)) { if (nd == 4) break; days[nd++] = d; }
            dmax[nd - 1] = Math.max(dmax[nd - 1], uv != null ? uv.optDouble(i, 0) : 0);
        }
        for (int k = 1; k < nd; k++) uvBox.addView(Ui.bold(a, Espn.date(parse(days[k])) + ":  UV " + String.format(Locale.ITALY, "%.0f", dmax[k]) + " · " + uvLevel(dmax[k]), 13, uvColor(dmax[k])));

        // --- pollini
        pollenBox.removeAllViews();
        pollenBox.addView(Ui.bold(a, "🌾 Pollini · prossimi 4 giorni", 16, Ui.TEXT));
        TextView note = Ui.text(a, "Granuli per m³ d'aria, massimo del giorno (modello europeo Copernicus). Nei giorni alti e molto alti segui la terapia che ti ha dato il medico (antistaminico, spray nasale), meglio prima di uscire.", 11, Ui.MUTED);
        note.setPadding(0, dp(4), 0, dp(8));
        pollenBox.addView(note);
        Object[][] P = {
                {"grass_pollen", "Graminacee", true, new int[]{10, 50, 150}},
                {"olive_pollen", "Olivo", true, new int[]{10, 50, 200}},
                {"birch_pollen", "Betulla", false, new int[]{10, 50, 100}},
                {"alder_pollen", "Ontano", false, new int[]{10, 50, 100}},
                {"ragweed_pollen", "Ambrosia", false, new int[]{5, 20, 50}},
                {"mugwort_pollen", "Artemisia", false, new int[]{10, 30, 50}},
        };
        // intestazione giorni
        LinearLayout hd = Ui.row(a);
        hd.addView(Ui.text(a, "", 11, Ui.FAINT), new LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int k = 0; k < nd; k++) hd.addView(Ui.bold(a, k == 0 ? "Oggi" : k == 1 ? "Domani" : Espn.date(parse(days[k])), 11, Ui.FAINT), Ui.weightW(1));
        pollenBox.addView(hd);
        boolean any = false;
        for (Object[] p : P) {
            JSONArray arr = h.optJSONArray((String) p[0]);
            boolean mine = (Boolean) p[2];
            int[] th = (int[]) p[3];
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(6), dp(6), dp(6), dp(6));
            if (mine) row.setBackground(Ui.round(0xFF2A2412, dp(8)));
            row.addView(Ui.bold(a, (mine ? "⚠️ " : "") + p[1], 14, mine ? Ui.ACCENT : Ui.TEXT), new LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT));
            for (int k = 0; k < nd; k++) {
                double m = 0;
                for (int i = 0; arr != null && i < time.length(); i++) if (time.optString(i).startsWith(days[k])) m = Math.max(m, arr.optDouble(i, 0));
                int lv = m < 1 ? 0 : m < th[0] ? 1 : m < th[1] ? 2 : m < th[2] ? 3 : 4;
                if (lv >= 3 && mine) any = true;
                String[] L = {"Assente", "Basso", "Medio", "Alto", "Molto alto"};
                int[] C = {Ui.FAINT, Ui.GREEN, Ui.YELLOW, Ui.ORANGE, Ui.RED};
                row.addView(Ui.bold(a, L[lv] + (m >= 1 ? String.format(Locale.ITALY, " · %.0f", m) : ""), 12, C[lv]), Ui.weightW(1));
            }
            pollenBox.addView(row);
        }
        if (any) {
            TextView w = Ui.bold(a, "⚠️ Graminacee o olivo alti nei prossimi giorni: tieni a portata la tua terapia e chiudi le finestre nelle ore calde e ventose.", 13, Ui.ORANGE);
            w.setPadding(0, dp(8), 0, 0);
            pollenBox.addView(w);
        }
        int mo = now.get(Calendar.MONTH) + 1;
        TextView cal = Ui.text(a, "Stagione a Verona: graminacee da aprile a luglio (picco maggio–giugno), olivo maggio–giugno. "
                + (mo >= 4 && mo <= 7 ? "Siamo in piena stagione." : "Adesso è fuori stagione: valori bassi o assenti sono normali."), 12, Ui.MUTED);
        cal.setPadding(0, dp(10), 0, dp(8));
        pollenBox.addView(cal);
        LinearLayout links = Ui.row(a);
        links.addView(Ui.chip(a, "Bollettino pollini Verona", v -> a.open(new WebScreen(a, "Pollini Verona", "https://www.3bmeteo.com/meteo/verona/pollini"))));
        links.addView(Ui.space(a, 8, 1));
        links.addView(Ui.chip(a, "ARPAV Veneto", v -> a.open(new WebScreen(a, "ARPAV", "https://www.arpa.veneto.it/temi-ambientali/pollini"))));
        pollenBox.addView(links);
    }

    private static Calendar parse(String d) {
        Calendar c = Calendar.getInstance();
        try { c.set(Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(5, 7)) - 1, Integer.parseInt(d.substring(8, 10))); } catch (Exception ignored) { }
        return c;
    }
}
