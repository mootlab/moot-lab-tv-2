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
    private LinearLayout uvBox, pollenBox, hazBox;
    private View first;
    private long loadedAt;

    public SunPollenScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🌞 Sole, pollini e pericoli · Verona", "Indice UV · pollini 4 giorni · valanghe, zecche e caldo", SUN));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        uvBox = Ui.panel(a);
        pollenBox = Ui.panel(a);
        Ui.focusable(uvBox, 14, Ui.SURFACE);
        first = uvBox;
        cols.addView(uvBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.72f));
        cols.addView(Ui.space(a, 10, 1));
        cols.addView(pollenBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.15f));
        cols.addView(Ui.space(a, 10, 1));
        android.widget.ScrollView hs = new android.widget.ScrollView(a);
        hs.setFocusable(false);
        hazBox = Ui.col(a);
        hs.addView(hazBox);
        cols.addView(hs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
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
        Hazards.load(a, hazBox);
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
        uvBox.addView(Ui.bold(a, "☀️ Indice UV oggi", 14, Ui.TEXT));
        double max = 0; int maxH = 0, from = -1, to = -1;
        for (int i = 0; i < time.length(); i++) {
            String t = time.optString(i);
            if (!t.startsWith(today)) continue;
            double v = uv != null ? uv.optDouble(i, 0) : 0;
            int hr = Integer.parseInt(t.substring(11, 13));
            if (v > max) { max = v; maxH = hr; }
            if (v >= 3) { if (from < 0) from = hr; to = hr; }
        }
        TextView big = Ui.light(a, String.format(Locale.ITALY, "%.0f", max), 40, uvColor(max));
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(big);
        r.addView(Ui.space(a, 10, 1));
        LinearLayout c = Ui.col(a);
        c.addView(Ui.bold(a, uvLevel(max) + " · max alle " + maxH + ":00", 13, uvColor(max)));
        c.addView(Ui.text(a, from < 0 ? "UV sempre sotto 3" : "Attenzione " + from + "–" + (to + 1), 11, Ui.TEXT));
        r.addView(c, Ui.weightW(1));
        uvBox.addView(r);
        TextView adv = Ui.text(a, uvAdvice(max), 11, Ui.MUTED);
        adv.setPadding(0, dp(4), 0, dp(6));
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
            col.addView(b, new LinearLayout.LayoutParams(dp(9), dp(3 + (int) Math.min(70, v * 7))));
            col.addView(Ui.text(a, String.valueOf(hr), 10, hr == now.get(Calendar.HOUR_OF_DAY) ? Ui.ACCENT : Ui.FAINT));
            bars.addView(col, Ui.weightW(1));
        }
        uvBox.addView(bars, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(105)));
        // prossimi giorni
        uvBox.addView(Ui.space(a, 1, 6));
        uvBox.addView(Ui.text(a, "Prossimi giorni", 10, Ui.FAINT));
        String[] days = new String[4]; double[] dmax = new double[4]; int nd = 0;
        for (int i = 0; i < time.length(); i++) {
            String d = time.optString(i).substring(0, 10);
            if (nd == 0 || !days[nd - 1].equals(d)) { if (nd == 4) break; days[nd++] = d; }
            dmax[nd - 1] = Math.max(dmax[nd - 1], uv != null ? uv.optDouble(i, 0) : 0);
        }
        for (int k = 1; k < nd; k++) uvBox.addView(Ui.bold(a, Espn.date(parse(days[k])) + ":  UV " + String.format(Locale.ITALY, "%.0f", dmax[k]) + " · " + uvLevel(dmax[k]), 11, uvColor(dmax[k])));

        // --- pollini
        pollenBox.removeAllViews();
        pollenBox.addView(Ui.bold(a, "🌾 Pollini · prossimi 4 giorni", 16, Ui.TEXT));
        TextView note = Ui.text(a, "Livello massimo del giorno (— = assente; modello europeo Copernicus). Nei giorni alti e molto alti segui la terapia che ti ha dato il medico (antistaminico, spray nasale), meglio prima di uscire.", 11, Ui.MUTED);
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
        hd.setPadding(dp(6), 0, dp(6), 0);
        hd.addView(Ui.text(a, "", 11, Ui.FAINT), new LinearLayout.LayoutParams(dp(130), ViewGroup.LayoutParams.WRAP_CONTENT));
        for (int k = 0; k < nd; k++) { TextView dh = Ui.oneLine(Ui.bold(a, k == 0 ? "Oggi" : k == 1 ? "Domani" : Espn.date(parse(days[k])), 11, Ui.FAINT)); dh.setGravity(Gravity.CENTER); hd.addView(dh, Ui.weightW(1)); }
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
            row.addView(Ui.oneLine(Ui.bold(a, (mine ? "⚠️ " : "") + p[1], 14, mine ? Ui.ACCENT : Ui.TEXT)), new LinearLayout.LayoutParams(dp(130), ViewGroup.LayoutParams.WRAP_CONTENT));
            for (int k = 0; k < nd; k++) {
                double m = 0;
                for (int i = 0; arr != null && i < time.length(); i++) if (time.optString(i).startsWith(days[k])) m = Math.max(m, arr.optDouble(i, 0));
                int lv = m < 1 ? 0 : m < th[0] ? 1 : m < th[1] ? 2 : m < th[2] ? 3 : 4;
                if (lv >= 3 && mine) any = true;
                String[] L = {"—", "Basso", "Medio", "Alto", "Altissimo"};
                int[] C = {Ui.FAINT, Ui.GREEN, Ui.YELLOW, Ui.ORANGE, Ui.RED};
                TextView cell = Ui.oneLine(Ui.bold(a, L[lv], 12, C[lv]));
                cell.setGravity(Gravity.CENTER);
                row.addView(cell, Ui.weightW(1));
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
        seasonBox = Ui.col(a);
        pollenBox.addView(seasonBox);
        season();
        LinearLayout links = Ui.row(a);
        links.addView(Ui.chip(a, "Bollettino pollini Verona", v -> a.open(new WebScreen(a, "Pollini Verona", "https://www.3bmeteo.com/meteo/verona/pollini"))));
        links.addView(Ui.space(a, 8, 1));
        links.addView(Ui.chip(a, "ARPAV Veneto", v -> a.open(new WebScreen(a, "ARPAV", "https://www.arpa.veneto.it/temi-ambientali/pollini"))));
        pollenBox.addView(links);
    }

    private LinearLayout seasonBox;

    /**
     * Stima della prossima stagione: date tipiche a Verona (graminacee dal 20 aprile, picco 10 maggio–10 giugno, fine metà luglio;
     * olivo in fiore 10 maggio–5 giugno), anticipate o ritardate di ~4 giorni per ogni grado in più o in meno
     * della previsione stagionale di febbraio–aprile rispetto alla media.
     */
    private void season() {
        Calendar now = Calendar.getInstance();
        final int y = now.get(Calendar.MONTH) >= 7 ? now.get(Calendar.YEAR) + 1 : now.get(Calendar.YEAR);
        final String url = "https://seasonal-api.open-meteo.com/v1/seasonal?latitude=" + Config.LAT + "&longitude=" + Config.LON + "&daily=temperature_2m_max,temperature_2m_min&timezone=Europe%2FRome";
        Net.POOL.execute(() -> {
            String body = Net.sync("seasonal", url, null, 24 * 3600_000L);
            double anom = Double.NaN;
            try {
                JSONObject d = new JSONObject(body).getJSONObject("daily");
                JSONArray t = d.getJSONArray("time"), mx = d.getJSONArray("temperature_2m_max"), mn = d.getJSONArray("temperature_2m_min");
                double[] normal = {0, 3.0, 6.5, 10.5, 14.0}; // media Verona gen..apr (°C), indice = mese
                double sum = 0; int n = 0;
                for (int i = 0; i < t.length(); i++) {
                    String day = t.optString(i);
                    if (!day.startsWith(String.valueOf(y))) continue;
                    int m = Integer.parseInt(day.substring(5, 7));
                    if (m < 2 || m > 4 || mx.isNull(i) || mn.isNull(i)) continue;
                    sum += (mx.optDouble(i) + mn.optDouble(i)) / 2 - normal[m]; n++;
                }
                if (n > 20) anom = sum / n;
            } catch (Exception ignored) { }
            final double an = anom;
            Net.MAIN.post(() -> renderSeason(y, an));
        });
    }

    private void renderSeason(int y, double anom) {
        seasonBox.removeAllViews();
        int shift = Double.isNaN(anom) ? 0 : (int) Math.round(-anom * 4);
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d MMMM", Locale.ITALY);
        Shift d = new Shift(y, shift, f);
        TextView h = Ui.bold(a, "🔮 Stima stagione " + y, 14, Ui.ACCENT);
        h.setPadding(0, dp(10), 0, dp(2));
        seasonBox.addView(h);
        String why = Double.isNaN(anom) ? "date tipiche di Verona (previsione stagionale non ancora disponibile)"
                : String.format(Locale.ITALY, "fine inverno-primavera prevista %s di %.1f° rispetto alla media → fioriture %s", anom >= 0 ? "più calda" : "più fresca", Math.abs(anom), shift < 0 ? (-shift) + " giorni in anticipo" : shift > 0 ? shift + " giorni in ritardo" : "nei tempi normali");
        seasonBox.addView(Ui.text(a, why, 11, Ui.MUTED));
        seasonBox.addView(Ui.bold(a, "🌾 Graminacee: dal " + d.apply(4, 20) + " · picco " + d.apply(5, 10) + " – " + d.apply(6, 10) + " · fine verso " + d.apply(7, 15), 12, Ui.TEXT));
        seasonBox.addView(Ui.bold(a, "🫒 Olivo in fiore: " + d.apply(5, 10) + " – " + d.apply(6, 5), 12, Ui.TEXT));
        seasonBox.addView(Ui.text(a, "Consiglio: parla col medico 2 settimane prima dell'inizio stimato per iniziare la terapia in tempo. È una stima: la aggiorno ogni giorno con le nuove previsioni.", 11, Ui.FAINT));
    }

    private static final class Shift {
        final int y, shift; final java.text.SimpleDateFormat f;
        Shift(int y, int shift, java.text.SimpleDateFormat f) { this.y = y; this.shift = shift; this.f = f; }
        String apply(int m, int day) { Calendar c = Calendar.getInstance(); c.set(y, m - 1, day); c.add(Calendar.DAY_OF_MONTH, shift); return f.format(c.getTime()); }
    }

    private static Calendar parse(String d) {
        Calendar c = Calendar.getInstance();
        try { c.set(Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(5, 7)) - 1, Integer.parseInt(d.substring(8, 10))); } catch (Exception ignored) { }
        return c;
    }
}
