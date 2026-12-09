package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Tabellone treni di Verona (dati Trenitalia di Viaggiatreno, in tempo reale): partenze e arrivi di Porta Nuova
 * o Porta Vescovo, con tipo di treno, binario e ritardo. Italo non è nei dati di Viaggiatreno.
 */
public class TrainsScreen extends Screen {

    private static final String[][] STATIONS = {{"VERONA PORTA NUOVA", "Porta Nuova"}, {"VERONA PORTA VESCOVO", "Porta Vescovo"}};
    private static final String API = "https://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno/";
    private int station = 0;
    private LinearLayout dep, arr, alerts;
    private TextView[] chips = new TextView[2];
    private View first;
    private long loadedAt;

    public TrainsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🚆 Treni a Verona", "Tabellone ufficiale RFI in tempo reale · tutti i treni, Italo compreso · binario, ritardi, soppressioni, scioperi · ogni minuto", 0xFF2ECC71));
        LinearLayout bar = Ui.row(a);
        for (int i = 0; i < STATIONS.length; i++) {
            final int k = i;
            chips[i] = Ui.chip(a, "🚉 " + STATIONS[i][1], v -> { station = k; loadedAt = 0; paint(); refresh(); });
            bar.addView(chips[i]);
            bar.addView(Ui.space(a, 8, 1));
        }
        first = chips[0];
        main.addView(bar);
        main.addView(Ui.space(a, 1, 6));
        alerts = Ui.col(a);
        main.addView(alerts);
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        dep = Ui.col(a);
        arr = Ui.col(a);
        cols.addView(scroll(dep), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(scroll(arr), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        dep.addView(empty("Carico il tabellone…"));
        paint();
        return root;
    }

    private View scroll(LinearLayout l) {
        ScrollView s = new ScrollView(a);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.addView(l);
        return s;
    }

    private void paint() { for (int i = 0; i < chips.length; i++) chips[i].setTextColor(i == station ? Ui.ACCENT : Ui.TEXT); }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    static String kind(String c) {
        c = c == null ? "" : c.trim().toUpperCase(Locale.ROOT);
        switch (c) {
            case "FR": return "Frecciarossa";
            case "FA": return "Frecciargento";
            case "FB": return "Frecciabianca";
            case "IC": return "Intercity";
            case "ICN": return "Intercity Notte";
            case "EC": return "EuroCity";
            case "EN": return "EuroNight";
            case "RV": return "Regionale Veloce";
            case "REG": return "Regionale";
            case "": return "Treno";
            default: return c.length() > 3 ? c.charAt(0) + c.substring(1).toLowerCase(Locale.ROOT) : c; // FRECCIAROSSA → Frecciarossa, ITALO → Italo
        }
    }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 60_000) return;
        loadedAt = System.currentTimeMillis();
        final int st = station;
        // prima il Worker (ora di Roma, cache 45 s, uguale per le due TV); se non risponde, Viaggiatreno diretto
        if (System.currentTimeMillis() < workerOffUntil) { direct(st); return; }
        Backend.api("/api/trains?st=" + (st == 0 ? "pn" : "pv"), 40_000, (o, saved) -> {
            if (st != station) return;
            if (o != null && o.optBoolean("ok") && (o.optJSONArray("dep") != null)) {
                fill(dep, o.optJSONArray("dep").toString(), true);
                fill(arr, o.optJSONArray("arr") == null ? "[]" : o.optJSONArray("arr").toString(), false);
                setUpdated(o.optLong("at", System.currentTimeMillis()), !o.optBoolean("stale"));
                showAlerts(o);
            } else { workerOffUntil = System.currentTimeMillis() + 3 * 60_000L; direct(st); }
        });
    }

    private static long workerOffUntil;

    private void direct(final int st) {
        Net.POOL.execute(() -> {
            String code = Prefs.str("vt-" + st, "");
            if (code.isEmpty()) {
                String ac = Net.sync("vt-ac-" + st, API + "autocompletaStazione/" + Net.enc(STATIONS[st][0]).replace("+", "%20"), null, 7 * 86_400_000L);
                if (ac != null) for (String line : ac.split("\n")) {
                    String[] p = line.split("\\|");
                    if (p.length == 2 && p[0].trim().equalsIgnoreCase(STATIONS[st][0])) { code = p[1].trim(); Prefs.put("vt-" + st, code); }
                }
            }
            if (code.isEmpty()) { Net.MAIN.post(() -> { dep.removeAllViews(); dep.addView(empty("Viaggiatreno non risponde, riprovo tra poco")); }); return; }
            // sempre ora italiana, anche se la chiavetta ha il fuso sbagliato
            SimpleDateFormat f = new SimpleDateFormat("EEE MMM dd yyyy HH:mm:ss 'GMT'Z", Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("Europe/Rome"));
            String when = Net.enc(f.format(new Date())).replace("+", "%20");
            String d = Net.sync("vt-dep-" + st, API + "partenze/" + code + "/" + when, null, 50_000);
            String r = Net.sync("vt-arr-" + st, API + "arrivi/" + code + "/" + when, null, 50_000);
            Net.MAIN.post(() -> {
                if (st != station) return;
                fill(dep, d, true);
                fill(arr, r, false);
                setUpdated(System.currentTimeMillis(), d != null);
            });
        });
    }

    /** Avvisi sopra il tabellone: scioperi e problemi di circolazione dalle notizie delle ultime ore. */
    private void showAlerts(JSONObject o) {
        alerts.removeAllViews();
        JSONObject st = o.optJSONObject("strike");
        if (st != null) alerts.addView(Ui.lines(Ui.bold(a, "⚠️ Sciopero: " + st.optString("title") + " (" + st.optString("src") + ")", 12, Ui.RED), 2));
        JSONArray al = o.optJSONArray("alerts");
        for (int i = 0; al != null && i < Math.min(2, al.length()); i++) {
            JSONObject x = al.optJSONObject(i);
            alerts.addView(Ui.oneLine(Ui.text(a, "🚧 " + x.optString("title") + " · " + x.optString("src"), 12, Ui.ORANGE)));
        }
        if (alerts.getChildCount() > 0) alerts.addView(Ui.space(a, 1, 6));
    }

    private void fill(LinearLayout box, String body, boolean departures) {
        box.removeAllViews();
        box.addView(SportViews.section(a, departures ? "🛫 Partenze · " + STATIONS[station][1] : "🛬 Arrivi · " + STATIONS[station][1]));
        JSONArray arr;
        try { arr = new JSONArray(body); } catch (Exception e) { box.addView(Ui.text(a, "Tabellone non disponibile ora", 11, Ui.FAINT)); return; }
        if (arr.length() == 0) box.addView(Ui.text(a, "Nessun treno nella prossima ora e mezza", 11, Ui.FAINT));
        int shown = 0;
        for (int i = 0; i < arr.length() && shown < 18; i++) {
            JSONObject x = arr.optJSONObject(i);
            int late = x.optInt("ritardo", 0);
            long sched = departures ? x.optLong("orarioPartenza", 0) : x.optLong("orarioArrivo", 0);
            if (sched > 0 && sched + Math.max(0, late) * 60_000L < System.currentTimeMillis() - 60_000) continue; // già partito/arrivato
            boolean cancelled = x.optInt("provvedimento", 0) == 1 || String.valueOf(x.opt("compRitardo")).toLowerCase(Locale.ROOT).contains("soppress");
            String time = departures ? x.optString("compOrarioPartenza") : x.optString("compOrarioArrivo");
            String place = departures ? x.optString("destinazione") : x.optString("origine");
            String plat = departures ? Ui.or(x.optString("binarioEffettivoPartenzaDescrizione").replace("null", ""), x.optString("binarioProgrammatoPartenzaDescrizione").replace("null", ""))
                    : Ui.or(x.optString("binarioEffettivoArrivoDescrizione").replace("null", ""), x.optString("binarioProgrammatoArrivoDescrizione").replace("null", ""));
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(10), dp(5), dp(10), dp(5));
            Ui.focusable(r, 8, cancelled ? 0xFF3A1414 : Ui.SURFACE);
            if (first == null) first = r;
            r.addView(Ui.bold(a, time, 15, Ui.ACCENT), new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout c = Ui.col(a);
            c.addView(Ui.oneLine(Ui.bold(a, place, 13, Ui.TEXT)));
            String via = x.optString("stops");
            if (via.length() > 0) { String[] sp = via.split(" - "); via = sp.length > 3 ? sp[0] + " - " + sp[1] + " - " + sp[2] + " …" : via; via = " · " + via; }
            c.addView(Ui.oneLine(Ui.text(a, kind(x.optString("categoriaDescrizione", x.optString("categoria"))) + " " + x.optString("numeroTreno") + via, 11, Ui.MUTED)));
            if (!x.optString("info").isEmpty()) c.addView(Ui.lines(Ui.text(a, "ℹ️ " + x.optString("info"), 11, Ui.ORANGE), 2));
            r.addView(c, Ui.weightW(1));
            r.addView(Ui.bold(a, plat.trim().isEmpty() ? "bin. –" : "bin. " + plat.trim(), 12, Ui.TEXT), new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            String st = cancelled ? "SOPPRESSO" : late > 0 ? "+" + late + " min" : late < 0 ? "in anticipo" : x.optBoolean("blink") ? (departures ? "in partenza" : "in arrivo") : "in orario";
            r.addView(Ui.bold(a, st, 12, cancelled ? Ui.RED : late >= 15 ? Ui.RED : late >= 5 ? Ui.ORANGE : Ui.GREEN), new LinearLayout.LayoutParams(dp(86), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(4));
            box.addView(r, lp);
            shown++;
        }
    }
}
