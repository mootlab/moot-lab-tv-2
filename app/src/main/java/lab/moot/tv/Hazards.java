package lab.moot.tv;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Pericoli di stagione vicino a Verona: valanghe (bollettino ARPAV Veneto via EAWS, Baldo-Lessinia e Dolomiti),
 * zecche (stagione e temperature) e caldo (temperatura percepita delle prossime ore). Il più importante va in cima.
 */
final class Hazards {

    private Hazards() { }

    private static final String[][] ZONES = {{"IT-34-VR-01", "Baldo e Lessinia"}, {"IT-34-VI-01", "Pasubio e Carega"}, {"IT-34-BL-01", "Dolomiti (Agordino, Zoldano)"}, {"IT-34-BL-02", "Cortina e Cadore"}};
    private static final String[] LEVEL = {"–", "1 Debole", "2 Moderato", "3 Marcato", "4 Forte", "5 Molto forte"};
    private static final int[] LCOL = {Ui.FAINT, Ui.GREEN, Ui.YELLOW, Ui.ORANGE, Ui.RED, 0xFFB04CFF};

    static void load(MainActivity a, LinearLayout box) {
        box.removeAllViews();
        box.addView(Ui.text(a, "Carico valanghe, zecche e caldo…", 11, Ui.FAINT));
        Calendar c = Calendar.getInstance();
        String today = String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
        final String av = "https://static.avalanche.report/eaws_bulletins/" + today + "/" + today + "-IT-34.json";
        final String wx = "https://api.open-meteo.com/v1/forecast?latitude=" + Config.LAT + "&longitude=" + Config.LON
                + "&hourly=apparent_temperature&daily=temperature_2m_max,temperature_2m_min,apparent_temperature_max&timezone=Europe%2FRome&forecast_days=3";
        Net.POOL.execute(() -> {
            String avBody = Net.sync("aval-" + today, av, null, 3 * 3600_000L);
            String wxBody = Net.sync("hazwx", wx, null, 60 * 60_000L);
            Net.MAIN.post(() -> render(a, box, avBody, wxBody, today));
        });
    }

    private static final class Card { int score; View v; Card(int s, View v) { score = s; this.v = v; } }

    private static void render(MainActivity a, LinearLayout box, String avBody, String wxBody, String today) {
        box.removeAllViews();
        int month = Calendar.getInstance().get(Calendar.MONTH) + 1;
        List<Card> cards = new ArrayList<>();

        // ---------------- valanghe
        LinearLayout av = card(a);
        av.addView(Ui.bold(a, "🏔 Pericolo valanghe", 14, Ui.TEXT));
        int maxLv = 0;
        String tendency = "";
        List<String> problems = new ArrayList<>();
        try {
            JSONArray bs = new JSONObject(avBody).getJSONArray("bulletins");
            for (String[] z : ZONES) {
                for (int i = 0; i < bs.length(); i++) {
                    JSONObject b = bs.getJSONObject(i);
                    if (!hasRegion(b, z[0])) continue;
                    int lv = 0;
                    JSONArray dr = b.optJSONArray("dangerRatings");
                    for (int k = 0; dr != null && k < dr.length(); k++) lv = Math.max(lv, level(dr.optJSONObject(k).optString("mainValue")));
                    maxLv = Math.max(maxLv, lv);
                    LinearLayout row = Ui.row(a);
                    row.addView(Ui.oneLine(Ui.text(a, z[1], 11, Ui.TEXT)), Ui.weightW(1));
                    row.addView(Ui.bold(a, LEVEL[lv], 11, LCOL[lv]));
                    av.addView(row);
                    JSONArray pr = b.optJSONArray("avalancheProblems");
                    for (int k = 0; pr != null && k < pr.length(); k++) {
                        String p = problem(pr.optJSONObject(k).optString("problemType"));
                        if (!p.isEmpty() && !problems.contains(p)) problems.add(p);
                    }
                    JSONArray td = b.optJSONArray("tendency");
                    if (tendency.isEmpty() && td != null && td.length() > 0) tendency = td.optJSONObject(0).optString("tendencyType");
                    break;
                }
            }
        } catch (Exception e) { maxLv = -1; }
        if (maxLv < 0) {
            boolean winter = month >= 11 || month <= 5;
            av.addView(Ui.text(a, winter ? "Bollettino di oggi non ancora uscito (ARPAV lo pubblica verso le 16)." : "Fuori stagione: il bollettino valanghe esce da dicembre a maggio.", 11, Ui.MUTED));
            maxLv = 0;
        } else {
            if (!problems.isEmpty()) av.addView(Ui.text(a, "Problemi: " + String.join(", ", problems), 10, Ui.MUTED));
            if (!tendency.isEmpty()) av.addView(Ui.text(a, "Domani: " + ("increasing".equals(tendency) ? "in aumento ↑" : "decreasing".equals(tendency) ? "in calo ↓" : "stabile"), 10, Ui.MUTED));
            av.addView(Ui.text(a, maxLv >= 3 ? "Marcato o più: fuori pista e scialpinismo solo con esperienza, ARTVA, pala e sonda. È il grado con più incidenti."
                    : maxLv == 2 ? "Moderato: attenzione ai pendii ripidi indicati nel bollettino; porta sempre ARTVA, pala e sonda."
                    : "Debole: condizioni generalmente sicure, ma resta prudente sui pendii molto ripidi.", 10, Ui.FAINT));
        }
        cards.add(new Card(maxLv >= 3 ? 90 : (month >= 12 || month <= 4) ? 60 + maxLv : 5, av));

        // ---------------- caldo
        double tmax = Double.NaN, appMax = Double.NaN;
        int hotFrom = -1, hotTo = -1;
        double tmeanToday = Double.NaN;
        try {
            JSONObject o = new JSONObject(wxBody);
            JSONObject d = o.getJSONObject("daily");
            tmax = d.getJSONArray("temperature_2m_max").optDouble(0);
            appMax = d.getJSONArray("apparent_temperature_max").optDouble(0);
            tmeanToday = (tmax + d.getJSONArray("temperature_2m_min").optDouble(0)) / 2;
            JSONObject h = o.getJSONObject("hourly");
            JSONArray t = h.getJSONArray("time"), at = h.getJSONArray("apparent_temperature");
            for (int i = 0; i < t.length(); i++) {
                if (!t.optString(i).startsWith(today)) continue;
                if (at.optDouble(i, 0) >= 30) { int hr = Integer.parseInt(t.optString(i).substring(11, 13)); if (hotFrom < 0) hotFrom = hr; hotTo = hr; }
            }
        } catch (Exception ignored) { }
        LinearLayout heat = card(a);
        heat.addView(Ui.bold(a, "🥵 Caldo e colpi di calore", 14, Ui.TEXT));
        boolean hot = !Double.isNaN(appMax) && appMax >= 30;
        if (!Double.isNaN(tmax)) heat.addView(Ui.bold(a, String.format(Locale.ITALY, "Oggi max %.0f° · percepiti %.0f°", tmax, appMax), 12, appMax >= 35 ? Ui.RED : hot ? Ui.ORANGE : Ui.GREEN));
        if (hot) {
            heat.addView(Ui.text(a, "Ore più calde: dalle " + hotFrom + " alle " + (hotTo + 1) + ". Resta all'ombra o al fresco in quelle ore.", 11, Ui.TEXT));
            heat.addView(Ui.text(a, "💧 Bevi tanto anche senza sete: 1,5–2 litri, di più se fai sport (acqua, non alcol). Pasti leggeri, frutta e verdura.\n🏃 Corsa e bici all'alba o la sera.\n👴 Controlla anziani e bambini; mai lasciare nessuno in auto.\n⚠ Colpo di calore: pelle calda, mal di testa, confusione, nausea → all'ombra, bagna la pelle, bevi a piccoli sorsi; se peggiora chiama il 112.", 10, Ui.MUTED));
        } else {
            heat.addView(Ui.text(a, month >= 6 && month <= 9 ? "Oggi niente caldo pericoloso. Nei giorni sopra i 30° percepiti: bere tanto ed evitare le ore 12–18." : "Nessun rischio caldo in questa stagione.", 10, Ui.FAINT));
        }
        cards.add(new Card(hot ? (appMax >= 35 ? 95 : 80) : month >= 6 && month <= 8 ? 30 : 2, heat));

        // ---------------- zecche
        int tick = (month >= 4 && month <= 10) ? 2 : (month == 3 || month == 11) ? 1 : 0;
        if (tick == 0 && !Double.isNaN(tmeanToday) && tmeanToday >= 7) tick = 1;
        if ((month == 5 || month == 6 || month == 9) && tick == 2) tick = 3;
        String[] TL = {"Basso", "Medio", "Alto", "Molto alto"};
        int[] TC = {Ui.GREEN, Ui.YELLOW, Ui.ORANGE, Ui.RED};
        LinearLayout tk = card(a);
        tk.addView(Ui.bold(a, "🕷 Zecche · rischio " + TL[tick], 14, TC[tick]));
        tk.addView(Ui.text(a, tick == 0 ? "D'inverno, col freddo, le zecche sono quasi ferme. Tornano quando la temperatura supera i 7–8°."
                : "Attive nell'erba alta, sottobosco e bordi dei sentieri: Lessinia, Baldo, colline e Bellunese (zona di encefalite da zecca e malattia di Lyme).", 10, Ui.MUTED));
        if (tick > 0) tk.addView(Ui.text(a, "👖 Pantaloni lunghi chiari e repellente sulle gambe.\n🔍 Al rientro controlla tutto il corpo, anche bimbi e cane.\n🪝 Toglila subito con una pinzetta, senza olio né alcol, tirando piano e dritto; segna la data.\n🩺 Febbre o macchia rossa che si allarga nelle settimane dopo → medico. Se vai spesso nei boschi chiedi del vaccino TBE.", 10, Ui.FAINT));
        cards.add(new Card(tick * 22, tk));

        cards.sort((x, y) -> y.score - x.score);
        TextView h = Ui.bold(a, "⚠️ Pericoli di stagione", 16, Ui.TEXT);
        h.setPadding(0, 0, 0, Ui.dp(a, 4));
        box.addView(h);
        for (Card cd : cards) { box.addView(cd.v); box.addView(Ui.space(a, 1, 8)); }
        box.addView(Ui.text(a, "Valanghe: bollettino ARPAV Veneto (rete europea EAWS). Caldo: previsione Open-Meteo.", 9, Ui.FAINT));
    }

    private static LinearLayout card(MainActivity a) {
        LinearLayout c = Ui.col(a);
        int p = Ui.dp(a, 10);
        c.setPadding(p, Ui.dp(a, 8), p, Ui.dp(a, 8));
        Ui.focusable(c, 12, Ui.SURFACE);
        return c;
    }

    private static boolean hasRegion(JSONObject b, String id) {
        JSONArray r = b.optJSONArray("regions");
        for (int i = 0; r != null && i < r.length(); i++) if (id.equals(r.optJSONObject(i).optString("regionID"))) return true;
        return false;
    }

    private static int level(String v) {
        switch (v) {
            case "low": return 1;
            case "moderate": return 2;
            case "considerable": return 3;
            case "high": return 4;
            case "very_high": return 5;
            default: return 0;
        }
    }

    private static String problem(String p) {
        switch (p) {
            case "new_snow": return "neve fresca";
            case "wind_slab": return "neve ventata";
            case "persistent_weak_layers": return "strati deboli persistenti";
            case "wet_snow": return "neve bagnata";
            case "gliding_snow": return "slittamenti di neve";
            default: return "";
        }
    }
}
