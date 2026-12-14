package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cielo di Verona in diretta (dati ADS-B aperti di adsb.lol, come Flightradar): aerei ed elicotteri nel raggio di
 * 60 km dall'aeroporto Catullo, con rotta, quota e codice squawk; elicotteri in evidenza (elisoccorso), emergenze
 * 7700/7600/7500 in tutto il mondo. Partenze e arrivi ufficiali dal sito dell'aeroporto.
 */
public class FlightsScreen extends Screen {

    private static final double VRN_LAT = 45.3957, VRN_LON = 10.8885; // aeroporto Valerio Catullo
    private static final String[] HEMS_TYPES = {"EC35", "H135", "EC45", "H145", "B429", "A109", "A169", "A139", "AW139", "AW169", "EC30", "AS65"};
    private static final java.util.Map<String, String> TYPES = new java.util.HashMap<>(), AIRLINES = new java.util.HashMap<>();
    static {
        String[] t = {"B738", "Boeing 737-800", "B38M", "Boeing 737 MAX 8", "B737", "Boeing 737-700", "B739", "Boeing 737-900", "B39M", "Boeing 737 MAX 9",
                "A320", "Airbus A320", "A20N", "Airbus A320neo", "A321", "Airbus A321", "A21N", "Airbus A321neo", "A319", "Airbus A319", "A19N", "Airbus A319neo", "A318", "Airbus A318",
                "BCS1", "Airbus A220-100", "BCS3", "Airbus A220-300", "A332", "Airbus A330-200", "A333", "Airbus A330-300", "A339", "Airbus A330neo", "A359", "Airbus A350-900", "A35K", "Airbus A350-1000",
                "A388", "Airbus A380", "B752", "Boeing 757", "B763", "Boeing 767", "B77W", "Boeing 777-300ER", "B772", "Boeing 777-200", "B788", "Boeing 787-8", "B789", "Boeing 787-9", "B78X", "Boeing 787-10",
                "B744", "Boeing 747-400", "B748", "Boeing 747-8", "E190", "Embraer 190", "E195", "Embraer 195", "E290", "Embraer E2-190", "E295", "Embraer E2-195", "E75L", "Embraer 175", "E145", "Embraer 145",
                "AT72", "ATR 72", "AT76", "ATR 72-600", "AT75", "ATR 72-500", "AT45", "ATR 42", "DH8D", "Dash 8-400", "CRJ9", "Bombardier CRJ900", "CRJ7", "Bombardier CRJ700", "SB20", "Saab 2000",
                "C25A", "Cessna Citation (jet privato)", "C56X", "Cessna Citation Excel (jet privato)", "C68A", "Citation Latitude (jet privato)", "PC12", "Pilatus PC-12", "PC24", "Pilatus PC-24 (jet privato)",
                "GLF6", "Gulfstream G650 (jet privato)", "GLEX", "Bombardier Global (jet privato)", "C172", "Cessna 172 (turismo)", "P28A", "Piper (turismo)", "DA40", "Diamond DA40 (turismo)",
                "EC35", "Airbus H135 (elicottero)", "H135", "Airbus H135 (elicottero)", "EC45", "Airbus H145 (elicottero)", "H145", "Airbus H145 (elicottero)", "A139", "Leonardo AW139 (elicottero)",
                "A169", "Leonardo AW169 (elicottero)", "A109", "Leonardo AW109 (elicottero)", "B429", "Bell 429 (elicottero)", "R44", "Robinson R44 (elicottero)", "C130", "Lockheed C-130 (militare)",
                "C27J", "Alenia C-27J (militare)", "EUFI", "Eurofighter (militare)", "F35", "F-35 (militare)", "K35R", "Boeing KC-135 (rifornimento)", "A400", "Airbus A400M (militare)"};
        for (int i = 0; i < t.length; i += 2) TYPES.put(t[i], t[i + 1]);
        String[] l = {"RYR", "Ryanair", "RUK", "Ryanair UK", "VOE", "Volotea", "EZY", "easyJet", "EJU", "easyJet Europe", "EZS", "easyJet Svizzera", "ITY", "ITA Airways", "DLH", "Lufthansa", "CLH", "Lufthansa CityLine",
                "BAW", "British Airways", "AFR", "Air France", "KLM", "KLM", "WZZ", "Wizz Air", "WMT", "Wizz Air Malta", "NOS", "Neos", "TVF", "Transavia France", "TRA", "Transavia", "EXS", "Jet2", "SWR", "Swiss",
                "AUA", "Austrian", "BEL", "Brussels Airlines", "SAS", "SAS", "TOM", "TUI", "TUI", "TUIfly", "NAX", "Norwegian", "NSZ", "Norwegian", "VLG", "Vueling", "IBE", "Iberia", "AEE", "Aegean",
                "THY", "Turkish Airlines", "PGT", "Pegasus", "UAE", "Emirates", "QTR", "Qatar Airways", "ETD", "Etihad", "DAL", "Delta", "UAL", "United", "AAL", "American Airlines", "CFG", "Condor",
                "EWG", "Eurowings", "SXS", "SunExpress", "LOT", "LOT Polish", "CSA", "Czech Airlines", "ROT", "Tarom", "ELY", "El Al", "ISR", "Israir", "TAP", "TAP Portugal", "FIN", "Finnair",
                "IAM", "Aeronautica Militare", "AMI", "Aeronautica Militare", "LBT", "Nouvelair", "TAR", "Tunisair", "RAM", "Royal Air Maroc", "MSR", "EgyptAir", "SEU", "Sky Express", "AEA", "Air Europa",
                "BCS", "European Air Transport (DHL)", "DHK", "DHL", "FDX", "FedEx", "UPS", "UPS", "CLX", "Cargolux", "GEC", "Lufthansa Cargo", "MXY", "Moxy", "SVA", "Saudia", "OAW", "Helvetic", "LZB", "Bulgaria Air"};
        for (int i = 0; i < l.length; i += 2) AIRLINES.put(l[i], l[i + 1]);
    }

    static String typeName(String t) { String n = TYPES.get(t == null ? "" : t.toUpperCase(Locale.ROOT)); return n != null ? n : t; }

    static String airline(String cs) {
        if (cs == null || cs.length() < 4) return "";
        String n = AIRLINES.get(cs.substring(0, 3).toUpperCase(Locale.ROOT));
        return n != null ? n : cs.matches("^I-?[A-Z]{4}$") ? "privato (Italia)" : "";
    }

    private Radar radar;
    private LinearLayout list, side;
    private View first;
    private long loadedAt;
    private final Map<String, String> routes = new HashMap<>();
    private JSONObject board;

    public FlightsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("✈️ Voli su Verona", "Aerei ed elicotteri in diretta entro 60 km dal Catullo · emergenze nel mondo · si aggiorna ogni 20 secondi", 0xFF4FA3FF));
        LinearLayout bar = Ui.row(a);
        TextView dep = Ui.chip(a, "🗓 Orari ufficiali (sito aeroporto)", v -> a.open(new WebScreen(a, "Aeroporto di Verona", "https://www.aeroportoverona.it/it_it/voli/partenze")));
        first = dep;
        bar.addView(dep);
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "🌍 Mappa completa", v -> a.open(new WebScreen(a, "Mappa voli", "https://adsb.lol/?lat=45.40&lon=10.89&zoom=9"))));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "🔥 Voli più seguiti", v -> a.open(new HotFlightsScreen(a))));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "🚆 Treni: partenze e arrivi", v -> a.open(new TrainsScreen(a))));
        Ui.equal(bar);
        main.addView(bar);
        main.addView(Ui.space(a, 1, 8));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        radar = new Radar(a);
        radar.setBackground(Ui.round(0xFF0B1220, dp(14)));
        cols.addView(radar, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.05f));
        cols.addView(Ui.space(a, 12, 1));
        list = Ui.col(a);
        ScrollView ls = new ScrollView(a);
        ls.setVerticalScrollBarEnabled(false);
        ls.setFocusable(false);
        ls.addView(list);
        cols.addView(ls, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        cols.addView(Ui.space(a, 12, 1));
        side = Ui.col(a);
        ScrollView ss = new ScrollView(a);
        ss.setVerticalScrollBarEnabled(false);
        ss.setFocusable(false);
        ss.addView(side);
        cols.addView(ss, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.85f));
        main.addView(cols, Ui.weightV(1));
        list.addView(empty("Cerco gli aerei sopra Verona…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    static boolean heli(JSONObject x) {
        String t = x.optString("t").toUpperCase(Locale.ROOT);
        if ("A7".equals(x.optString("category"))) return true;
        for (String h : HEMS_TYPES) if (t.equals(h)) return true;
        return false;
    }

    static String squawkText(String sq) {
        switch (sq) {
            case "7700": return "🚨 7700 EMERGENZA";
            case "7600": return "📻 7600 radio guasta";
            case "7500": return "⚠️ 7500 dirottamento";
            default: return sq.isEmpty() ? "" : "squawk " + sq;
        }
    }

    /** Spiegazione semplice dei codici squawk. */
    static String squawkMeaning(String sq) {
        switch (sq) {
            case "7700": return "il pilota ha dichiarato un'emergenza (guasto, malore a bordo, fumo...): ha la precedenza su tutti";
            case "7600": return "l'aereo non riesce a parlare via radio con il controllo: segue una procedura prestabilita";
            case "7500": return "possibile dirottamento o interferenza illecita (a volte è un errore di digitazione)";
            case "2000": case "7000": case "1200": return "volo normale senza codice assegnato";
            default: return "codice assegnato dal controllo del traffico aereo, volo normale";
        }
    }

    /** Emergenza ancora in corso? No se è già a terra, quasi fermo o il dato è vecchio (allarme rientrato o atterrato). */
    static boolean liveEmergency(JSONObject x) {
        if ("ground".equals(x.optString("alt_baro"))) return false;
        int alt = x.optInt("alt_baro", 99999);
        if (alt < 600 && x.optDouble("gs", 999) < 70) return false;
        if (x.optDouble("seen", 0) > 90 || x.optDouble("seen_pos", 0) > 120) return false;
        return true;
    }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 20_000) return;
        loadedAt = System.currentTimeMillis();
        Net.POOL.execute(() -> {
            // passo dal Worker (con fonti di riserva); se il Worker non risponde provo diretto
            java.util.Map<String, String> wh = new java.util.HashMap<>();
            wh.put("X-App-Key", Config.WORKER_KEY);
            String W = Config.WORKER_URL.replaceAll("/+$", "");
            String near = Net.sync("air-live", W + "/api/air?live=1", wh, 15_000);
            try { JSONArray t = near != null ? new JSONObject(near).optJSONArray("ac") : null; if (t == null || t.length() == 0) near = Net.sync("adsb-vrn", "https://api.adsb.lol/v2/point/" + VRN_LAT + "/" + VRN_LON + "/32", null, 15_000); }
            catch (Exception e) { near = Net.sync("adsb-vrn", "https://api.adsb.lol/v2/point/" + VRN_LAT + "/" + VRN_LON + "/32", null, 15_000); }
            StringBuilder em = new StringBuilder("[");
            for (String sq : new String[]{"7700", "7600", "7500"}) {
                String b = Net.sync("air-sq" + sq, W + "/api/air?live=" + sq, wh, 60_000);
                try { JSONArray ac = new JSONObject(b).optJSONArray("ac"); for (int i = 0; ac != null && i < ac.length(); i++) em.append(em.length() > 1 ? "," : "").append(ac.optJSONObject(i)); } catch (Exception ignored) { }
            }
            em.append("]");
            // rotte (da dove a dove) per i voli in zona che non conosco ancora
            try {
                JSONArray ac = new JSONObject(near).optJSONArray("ac");
                JSONArray planes = new JSONArray();
                for (int i = 0; ac != null && i < ac.length(); i++) {
                    JSONObject x = ac.optJSONObject(i);
                    String cs = x.optString("flight").trim();
                    if (cs.isEmpty() || routes.containsKey(cs) || !x.has("lat")) continue;
                    planes.put(new JSONObject().put("callsign", cs).put("lat", x.optDouble("lat")).put("lng", x.optDouble("lon")));
                }
                if (planes.length() > 0) {
                    String r = Net.post("https://api.adsb.lol/api/0/routeset", new JSONObject().put("planes", planes).toString());
                    JSONArray rs = r != null ? new JSONArray(r) : null;
                    for (int i = 0; rs != null && i < rs.length(); i++) {
                        JSONObject x = rs.optJSONObject(i);
                        JSONArray ap = x.optJSONArray("_airports");
                        String txt = "";
                        if (ap != null && ap.length() >= 2) txt = ap.optJSONObject(0).optString("location") + " → " + ap.optJSONObject(ap.length() - 1).optString("location");
                        else if (!x.optString("_airport_codes_iata").isEmpty() && !"unknown".equals(x.optString("_airport_codes_iata"))) txt = x.optString("_airport_codes_iata").replace("-", " → ");
                        routes.put(x.optString("callsign"), txt);
                    }
                }
            } catch (Exception ignored) { }
            final String emj = em.toString(), nearF = near;
            Net.MAIN.post(() -> Backend.api("/api/air", 50_000, (o, sv) -> { if (o != null) board = o; render(nearF, emj); }));
        });
    }

    private void render(String near, String emj) {
        list.removeAllViews();
        side.removeAllViews();
        List<JSONObject> ac = new ArrayList<>();
        try { JSONArray arr = new JSONObject(near).optJSONArray("ac"); for (int i = 0; arr != null && i < arr.length(); i++) if (arr.optJSONObject(i).has("lat")) ac.add(arr.optJSONObject(i)); } catch (Exception ignored) { }
        setUpdated(System.currentTimeMillis(), !ac.isEmpty());
        java.util.Collections.sort(ac, (p, q) -> Double.compare(dist(p), dist(q)));
        radar.set(ac);
        // elicotteri prima
        List<JSONObject> hs = new ArrayList<>(), pl = new ArrayList<>();
        for (JSONObject x : ac) (heli(x) ? hs : pl).add(x);
        // tabellone di oggi: decolli e atterraggi registrati dal server minuto per minuto
        JSONArray fl = board != null ? board.optJSONArray("flights") : null;
        JSONArray he = board != null ? board.optJSONArray("heli") : null;
        int dep = 0, arr = 0;
        for (int i = 0; fl != null && i < fl.length(); i++) if ("partenza".equals(fl.optJSONObject(i).optString("kind"))) dep++; else arr++;
        list.addView(SportViews.section(a, "🛫 Oggi al Catullo: " + dep + " partenze · 🛬 " + arr + " arrivi"));
        java.text.SimpleDateFormat hm = new java.text.SimpleDateFormat("HH:mm", Locale.ITALY);
        if (fl == null || fl.length() == 0) list.addView(Ui.text(a, "Il tabellone si riempie man mano: registro ogni decollo e atterraggio da stamattina.", 11, Ui.FAINT));
        for (int i = fl == null ? -1 : fl.length() - 1, n = 0; i >= 0 && n < 10; i--, n++) {
            JSONObject f = fl.optJSONObject(i);
            boolean d = "partenza".equals(f.optString("kind"));
            LinearLayout rw = Ui.row(a);
            rw.setPadding(dp(8), dp(4), dp(8), dp(4));
            Ui.focusable(rw, 8, Ui.SURFACE);
            rw.addView(Ui.bold(a, (d ? "🛫 " : "🛬 ") + hm.format(new java.util.Date(f.optLong("t"))), 12, d ? Ui.ACCENT : Ui.GREEN), new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout c = Ui.col(a);
            String al = airline(f.optString("cs"));
            c.addView(Ui.oneLine(Ui.bold(a, f.optString("cs") + (al.isEmpty() ? "" : " · " + al), 12, Ui.TEXT)));
            String rt = f.optString("route");
            c.addView(Ui.oneLine(Ui.bold(a, rt.isEmpty() ? (d ? "🛫 Verona → destinazione non nota" : "🛬 provenienza non nota → Verona") : "📍 " + rt, 12, rt.isEmpty() ? Ui.FAINT : Ui.ACCENT)));
            c.addView(Ui.oneLine(Ui.text(a, typeName(f.optString("type")), 10, Ui.MUTED)));
            rw.addView(c, Ui.weightW(1));
            list.addView(rw);
            list.addView(Ui.space(a, 1, 3));
        }
        int up = 0, down = 0;
        for (int i = 0; he != null && i < he.length(); i++) { String k = he.optJSONObject(i).optString("kind"); if (k.equals("decollo")) up++; else if (k.equals("atterraggio")) down++; }
        list.addView(SportViews.section(a, "✈️ Aerei in zona (" + pl.size() + ")"));
        if (pl.isEmpty()) list.addView(Ui.text(a, "Nessun aereo nel raggio di 60 km in questo momento.", 11, Ui.FAINT));
        for (JSONObject x : pl) list.addView(row(x, false));
        // emergenze nel mondo
        side.addView(SportViews.section(a, "🚨 Emergenze in volo"));
        int n = 0;
        try {
            JSONArray em = new JSONArray(emj);
            List<JSONObject> vr = new ArrayList<>(), it = new ArrayList<>(), wo = new ArrayList<>();
            for (int i = 0; i < em.length(); i++) {
                JSONObject x = em.optJSONObject(i);
                if (!liveEmergency(x) || !x.has("lat")) continue; // atterrato o allarme rientrato: lo tolgo
                double la = x.optDouble("lat"), lo = x.optDouble("lon");
                if (dist(x) <= 100) vr.add(x); else if (la > 36 && la < 47.2 && lo > 6.5 && lo < 18.6) it.add(x); else wo.add(x);
            }
            List<JSONObject> ord = new ArrayList<>();
            ord.addAll(vr); ord.addAll(it); ord.addAll(wo);
            for (int i = 0; i < ord.size(); i++) {
                JSONObject x = ord.get(i);
                if (i == 0 || (i == vr.size() && !it.isEmpty()) || (i == vr.size() + it.size() && !wo.isEmpty()))
                    side.addView(Ui.bold(a, i < vr.size() ? "📍 Sopra Verona" : i < vr.size() + it.size() ? "🇮🇹 In Italia" : "🌍 Nel resto del mondo", 12, Ui.MUTED));
                LinearLayout c = Ui.col(a);
                c.setPadding(dp(10), dp(6), dp(10), dp(6));
                Ui.focusable(c, 8, 0xFF3A1414);
                c.addView(Ui.bold(a, squawkText(x.optString("squawk")), 13, Ui.RED));
                c.addView(Ui.oneLine(Ui.bold(a, Ui.or(x.optString("flight").trim(), x.optString("r")) + " · " + typeName(x.optString("t")) + (airline(x.optString("flight").trim()).isEmpty() ? "" : " · " + airline(x.optString("flight").trim())), 12, Ui.TEXT)));
                c.addView(Ui.lines(Ui.text(a, squawkMeaning(x.optString("squawk")), 11, 0xFFFFB4A9), 2));
                int altM = (int) Math.round(x.optInt("alt_baro") * 0.3048);
                String trend = x.optInt("baro_rate") < -500 ? (altM < 3000 ? " · ↘ sta scendendo per atterrare" : " · ↘ in discesa") : x.optInt("baro_rate") > 500 ? " · ↗ in salita" : " · in volo livellato";
                double[] fh = fromHome(x.optDouble("lat"), x.optDouble("lon"));
                c.addView(Ui.oneLine(Ui.text(a, String.format(Locale.ITALY, "%,d m%s · a %,.0f km da casa", altM, trend, fh[0]), 11, Ui.MUTED)));
                side.addView(c);
                side.addView(Ui.space(a, 1, 5));
                n++;
            }
        } catch (Exception ignored) { }
        if (n == 0) side.addView(Ui.bold(a, "✅ Nessun aereo in emergenza in questo momento", 12, Ui.GREEN));
        // elisoccorso di Verona (base all'ospedale di Borgo Trento) ed elicotteri in volo adesso
        side.addView(SportViews.section(a, "🚑 Elisoccorso Verona (base Borgo Trento)"));
        // missioni: una missione = decollo + rientro alla base
        JSONArray hd = board != null ? board.optJSONArray("heliDays") : null;
        int today = Math.max(up, down), yest = 0, week = 0;
        for (int i = 0; hd != null && i < hd.length(); i++) {
            JSONObject d = hd.optJSONObject(i);
            if (i == 1) yest = d.optInt("trips");
            week += i == 0 ? today : d.optInt("trips");
        }
        LinearLayout kp = Ui.row(a);
        for (Object[] k : new Object[][]{{"Oggi", today}, {"Ieri", yest}, {"7 giorni", week}}) {
            LinearLayout c = Ui.col(a);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            c.setPadding(dp(6), dp(6), dp(6), dp(6));
            Ui.focusable(c, 10, Ui.SURFACE);
            c.addView(Ui.bold(a, String.valueOf(k[1]), 22, 0xFFFFD23F));
            c.addView(Ui.text(a, (String) k[0], 11, Ui.MUTED));
            LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            kl.setMargins(0, 0, dp(6), 0);
            kp.addView(c, kl);
        }
        side.addView(kp);
        side.addView(Ui.text(a, "Missioni: decolli dalla base del Lungadige Attiraglio e arrivi all'ospedale di Borgo Trento · oggi " + up + " decolli e " + down + " atterraggi visti", 10, Ui.FAINT));
        for (int i = he == null ? -1 : he.length() - 1, k = 0; i >= 0 && k < 6; i--) {
            JSONObject h = he.optJSONObject(i);
            String kd = h.optString("kind");
            if (!kd.equals("decollo") && !kd.equals("atterraggio")) continue;
            k++;
            String where = "base".equals(h.optString("at")) ? (kd.equals("decollo") ? "parte dalla base Attiraglio" : "rientra alla base") : "ospedale".equals(h.optString("at")) ? (kd.equals("decollo") ? "riparte da Borgo Trento" : "arriva a Borgo Trento 🏥") : (kd.equals("decollo") ? "decollo" : "atterraggio");
            side.addView(Ui.oneLine(Ui.text(a, (h.optBoolean("hems") ? "🚑 " : "") + (kd.equals("decollo") ? "🛫 " : "🛬 ") + hm.format(new java.util.Date(h.optLong("t"))) + " · " + where
                    + " · " + typeName(h.optString("type")) + (h.optString("reg").isEmpty() ? "" : " " + h.optString("reg")), 11, Ui.TEXT)));
        }
        if (up + down == 0) side.addView(Ui.text(a, "Nessun movimento registrato oggi alla base o a Borgo Trento (servono elicotteri col transponder acceso).", 11, Ui.FAINT));
        side.addView(Ui.space(a, 1, 6));
        side.addView(Ui.bold(a, "🚁 Elicotteri in volo adesso (" + hs.size() + ")", 12, Ui.ACCENT));
        if (hs.isEmpty()) side.addView(Ui.text(a, "Nessuno vicino a Verona. Compaiono qui appena decollano (se hanno il transponder acceso).", 11, Ui.FAINT));
        for (JSONObject x : hs) side.addView(row(x, true));
        side.addView(Ui.space(a, 1, 10));
        side.addView(Ui.bold(a, "Codici squawk", 13, Ui.TEXT));
        side.addView(Ui.text(a, "🚨 7700 = emergenza a bordo · 📻 7600 = radio guasta · ⚠️ 7500 = dirottamento · gli altri numeri sono codici normali dati dal controllo. Un aereo sparisce da qui appena atterra o quando il pilota toglie l'allarme.", 11, Ui.MUTED));
        side.addView(Ui.space(a, 1, 8));
        side.addView(Ui.text(a, "Dati aperti ADS-B (adsb.lol): gli aerei militari e alcuni elicotteri possono non comparire.", 10, Ui.FAINT));
    }

    private double dist(JSONObject x) {
        double dLat = x.optDouble("lat") - VRN_LAT, dLon = (x.optDouble("lon") - VRN_LON) * Math.cos(Math.toRadians(VRN_LAT));
        return Math.sqrt(dLat * dLat + dLon * dLon) * 111.0;
    }

    private View row(JSONObject x, boolean h) {
        LinearLayout r = Ui.col(a);
        r.setPadding(dp(10), dp(6), dp(10), dp(6));
        String sq = x.optString("squawk");
        boolean emerg = sq.equals("7700") || sq.equals("7600") || sq.equals("7500");
        Ui.focusable(r, 8, emerg ? 0xFF3A1414 : h ? 0xFF2A2412 : Ui.SURFACE);
        String cs = x.optString("flight").trim();
        String name = Ui.or(cs, x.optString("r"));
        LinearLayout top = Ui.row(a);
        top.addView(Ui.oneLine(Ui.bold(a, (h ? "🚁 " : "✈️ ") + name + (x.optString("r").isEmpty() || name.equals(x.optString("r")) ? "" : " · " + x.optString("r")), 13, emerg ? Ui.RED : h ? Ui.ACCENT : Ui.TEXT)), Ui.weightW(1));
        double[] fh = fromHome(x.optDouble("lat"), x.optDouble("lon"));
        top.addView(Ui.text(a, String.format(Locale.ITALY, "guarda a %s (%.0f°) · %.0f km", compass(fh[1]), fh[1], fh[0]), 11, Ui.ACCENT));
        r.addView(top);
        String route = cs.isEmpty() ? "" : routes.get(cs);
        String alt = "ground".equals(x.optString("alt_baro")) ? "a terra" : x.optInt("alt_baro") > 0 ? String.format(Locale.ITALY, "%,d m", Math.round(x.optInt("alt_baro") * 0.3048)) : "";
        String vs = x.optInt("baro_rate") > 500 ? " ↗ sale" : x.optInt("baro_rate") < -500 ? " ↘ scende" : "";
        String al = airline(cs);
        r.addView(Ui.oneLine(Ui.text(a, typeName(x.optString("t")) + (al.isEmpty() ? "" : " · " + al), 11, Ui.MUTED)));
        if (!h) r.addView(Ui.oneLine(Ui.bold(a, route == null ? "📍 cerco partenza e destinazione…" : route.isEmpty() ? "📍 partenza e destinazione non note" : "📍 " + route, 12, route != null && !route.isEmpty() ? Ui.ACCENT : Ui.FAINT)));
        r.addView(Ui.oneLine(Ui.text(a, alt + vs
                + (x.has("gs") ? String.format(Locale.ITALY, (alt + vs).isEmpty() ? "%.0f km/h" : " · %.0f km/h", x.optDouble("gs") * 1.852) : "") + (sq.isEmpty() ? "" : " · " + squawkText(sq)), 11, emerg ? Ui.RED : Ui.MUTED)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(4));
        r.setLayoutParams(lp);
        return r;
    }

    /** Distanza (km) e direzione di bussola (gradi) da casa a un punto. */
    static double[] fromHome(double lat, double lon) {
        double dy = (lat - Config.LAT) * 111.0, dx = (lon - Config.LON) * Math.cos(Math.toRadians(Config.LAT)) * 111.0;
        double brg = (Math.toDegrees(Math.atan2(dx, dy)) + 360) % 360;
        return new double[]{Math.hypot(dx, dy), brg};
    }

    static String compass(double brg) {
        String[] d = {"N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO"};
        return d[(int) Math.round(brg / 22.5) % 16];
    }

    /**
     * Radar con casa al centro, girato come la TV: in alto c'è la direzione verso cui guardi quando sei davanti allo schermo
     * (Config.TV_FACING, es. 90° = est). Così un aereo in alto a destra lo trovi guardando fuori in quella direzione.
     */
    static final class Radar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<JSONObject> ac = new ArrayList<>();
        // {nome, lat, lon}
        private static final Object[][] PLACES = {
                {"✈ Catullo", 45.3957, 10.8885}, {"Verona centro", 45.4384, 10.9916}, {"🚑 Borgo Trento", 45.4487, 10.9862},
                {"Villafranca", 45.3537, 10.8441}, {"Lago di Garda", 45.60, 10.66}, {"Monte Baldo", 45.73, 10.85},
                {"Lessinia", 45.62, 11.03}, {"San Bonifacio", 45.3960, 11.2730}, {"Vicenza", 45.5455, 11.5354},
                {"Legnago", 45.1929, 11.3110}, {"Mantova", 45.1564, 10.7914}, {"Rovereto", 45.8904, 11.0400},
                {"Trento", 46.0679, 11.1211}, {"Brescia", 45.5416, 10.2118}, {"Padova", 45.4064, 11.8768},
        };
        Radar(Context c) { super(c); }
        void set(List<JSONObject> l) { ac.clear(); ac.addAll(l); invalidate(); }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, R = Math.min(w, h) / 2 * 0.84f;
            float kmPx = R / 60f;
            double up = Config.TV_FACING;
            float ts = Math.max(14, Math.min(w, h) / 34);
            // fondo: disco scuro con leggero alone al centro
            p.setStyle(Paint.Style.FILL);
            p.setShader(new android.graphics.RadialGradient(cx, cy, R, 0xFF13243D, 0xFF0B1220, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, R, p);
            p.setShader(null);
            // anelli e assi
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, w / 700));
            for (int k = 1; k <= 3; k++) { p.setColor(k == 3 ? 0xFF2A4C75 : 0xFF1A3150); c.drawCircle(cx, cy, kmPx * 20 * k, p); }
            p.setColor(0xFF15283F);
            for (int k = 0; k < 4; k++) {
                double a = Math.toRadians(k * 45 - up);
                float dx = (float) Math.sin(a) * R, dy = (float) Math.cos(a) * R;
                c.drawLine(cx - dx, cy + dy, cx + dx, cy - dy, p);
            }
            p.setStyle(Paint.Style.FILL);
            // punti cardinali fuori dal disco
            for (int k = 0; k < 8; k++) {
                double a = Math.toRadians(k * 45 - up);
                String lab = new String[]{"N", "NE", "E", "SE", "S", "SO", "O", "NO"}[k];
                p.setTextSize(k % 2 == 0 ? ts * 1.15f : ts * 0.85f);
                p.setColor(k == 0 ? 0xFFFF7A7A : k % 2 == 0 ? 0xFF8FB8E8 : 0xFF4A6A90);
                p.setFakeBoldText(k % 2 == 0);
                float tx = cx + (float) Math.sin(a) * (R + ts * 0.95f), ty = cy - (float) Math.cos(a) * (R + ts * 0.95f);
                c.drawText(lab, tx - p.measureText(lab) / 2, ty + p.getTextSize() / 3, p);
            }
            p.setFakeBoldText(false);
            // distanze sugli anelli, discrete
            p.setTextSize(ts * 0.7f);
            p.setColor(0xFF35577F);
            for (int k = 1; k <= 3; k++) c.drawText((20 * k) + " km", cx + 3, cy - kmPx * 20 * k - 3, p);
            // riferimenti: solo quelli dentro il raggio, piccoli e tenui; quelli lontani come tacca sul bordo
            p.setTextSize(ts * 0.72f);
            for (Object[] pl : PLACES) {
                double[] fh = fromHome((Double) pl[1], (Double) pl[2]);
                double a = Math.toRadians(fh[1] - up);
                if (fh[0] > 60) {
                    float ex = cx + (float) (Math.sin(a) * R), ey = cy - (float) (Math.cos(a) * R);
                    p.setColor(0xFF2E4A6C);
                    c.drawCircle(ex, ey, Math.max(2f, w / 400), p);
                    continue;
                }
                float px = cx + (float) (Math.sin(a) * fh[0] * kmPx), py = cy - (float) (Math.cos(a) * fh[0] * kmPx);
                p.setColor(0xFF56739A);
                c.drawCircle(px, py, Math.max(2f, w / 420), p);
                c.drawText((String) pl[0], px + 5, py - 3, p);
            }
            // casa: piccola e trasparente, non copre gli aerei
            p.setColor(0x664FA3FF);
            c.drawCircle(cx, cy, Math.max(4, w / 160), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1, w / 800));
            p.setColor(0x884FA3FF);
            c.drawCircle(cx, cy, Math.max(8, w / 90), p);
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(ts * 0.7f);
            p.setColor(0x994FA3FF);
            c.drawText("casa", cx + Math.max(9, w / 80), cy + ts * 0.25f, p);
            // titolo e legenda negli angoli
            p.setTextSize(ts * 0.8f);
            p.setColor(0xFF8FB8E8);
            c.drawText("⬆ davanti a te: " + compass(up), 8, ts, p);
            p.setTextSize(ts * 0.7f);
            float ly = h - 8;
            int[] lc = {0xFFE6EEF8, 0xFFFFD23F, 0xFFE74C3C};
            String[] ll = {"aereo", "elicottero", "emergenza"};
            float lx = 8;
            for (int k = 0; k < 3; k++) { p.setColor(lc[k]); c.drawCircle(lx + 5, ly - ts * 0.25f, 5, p); p.setColor(0xFF8FA6C4); c.drawText(ll[k], lx + 14, ly, p); lx += p.measureText(ll[k]) + 34; }
            // aerei: freccia nella direzione di volo, scia corta, etichetta su targhetta con quota
            for (JSONObject x : ac) {
                double[] fh = fromHome(x.optDouble("lat"), x.optDouble("lon"));
                if (fh[0] > 60) continue;
                double a = Math.toRadians(fh[1] - up);
                float px = cx + (float) (Math.sin(a) * fh[0] * kmPx), py = cy - (float) (Math.cos(a) * fh[0] * kmPx);
                String sq = x.optString("squawk");
                boolean em = (sq.equals("7700") || sq.equals("7600") || sq.equals("7500")) && liveEmergency(x);
                boolean hel = heli(x);
                int col = em ? 0xFFE74C3C : hel ? 0xFFFFD23F : 0xFFE6EEF8;
                float s = Math.max(8, Math.min(w, h) / 55);
                double tr = Math.toRadians(x.optDouble("track", 0) - up);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1.5f, w / 600));
                p.setColor((col & 0x00FFFFFF) | 0x55000000);
                float tl = s * 2.6f;
                c.drawLine(px, py, px - (float) Math.sin(tr) * tl, py + (float) Math.cos(tr) * tl, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(col);
                c.save();
                c.translate(px, py);
                c.rotate((float) (x.optDouble("track", 0) - up));
                Path pa = new Path();
                pa.moveTo(0, -s); pa.lineTo(s * 0.6f, s * 0.8f); pa.lineTo(0, s * 0.4f); pa.lineTo(-s * 0.6f, s * 0.8f); pa.close();
                c.drawPath(pa, p);
                c.restore();
                String name = Ui.or(x.optString("flight").trim(), x.optString("r"));
                String alt = "ground".equals(x.optString("alt_baro")) ? "a terra" : x.optInt("alt_baro") > 0 ? Math.round(x.optInt("alt_baro") * 0.3048 / 100) / 10.0 + " km" : "";
                p.setTextSize(ts * 0.8f);
                float nw = p.measureText(name);
                p.setTextSize(ts * 0.62f);
                float aw = p.measureText(alt);
                float bw = Math.max(nw, aw) + 10, bh = ts * 1.55f, bx = px + s + 2, by = py - bh / 2;
                if (bx + bw > w) bx = px - s - 2 - bw;
                p.setColor(em ? 0xCC5A1414 : 0xB30B1220);
                c.drawRoundRect(new android.graphics.RectF(bx, by, bx + bw, by + bh), 6, 6, p);
                p.setTextSize(ts * 0.8f);
                p.setColor(col);
                c.drawText(name, bx + 5, by + ts * 0.8f, p);
                p.setTextSize(ts * 0.62f);
                p.setColor(0xFF9FB3CC);
                c.drawText(alt, bx + 5, by + bh - 4, p);
            }
        }
    }
}
