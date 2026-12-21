package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Utili in città (dentro Verona Live): tragitto per il lavoro con andata e ritorno, antismog e ZTL
 * ("per noi è un problema?"), pronto soccorso e guardia medica, rifiuti, autovelox e numeri utili con QR.
 * Tutti i dati arrivano da /api/city; quelli personali (tragitto, giorni dei rifiuti, veicoli) stanno nel Worker.
 */
public class CityScreen extends Screen {

    private static final String[][] SECTIONS = {
            {"work", "🚌 Al lavoro"}, {"pvbus", "🚏 Bus per l'ospedale"}, {"tram", "🚎 Filovia (in arrivo)"}, {"smog", "🚫 Antismog e ZTL"}, {"ps", "🏥 Pronto soccorso"},
            {"waste", "♻️ Rifiuti"}, {"speed", "📸 Autovelox"}, {"num", "☎️ Numeri utili"}};
    private static final int TEAL = 0xFF1ABC9C;
    private final String start;
    private String section;
    private LinearLayout nav, content, side;
    private View first;
    private JSONObject data;

    public CityScreen(MainActivity a) { this(a, Config.GENITORI || Privacy.guest() ? "smog" : "work"); }
    public CityScreen(MainActivity a, String section) { super(a); String sct = Privacy.guest() && ("work".equals(section) || "pvbus".equals(section) || "tram".equals(section)) ? "smog" : section; this.start = sct; this.section = sct; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🧭 Utili in città", "Bus per il lavoro · antismog · pronto soccorso · rifiuti · autovelox · numeri con QR", TEAL));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        nav = Ui.col(a);
        cols.addView(nav, new LinearLayout.LayoutParams(dp(210), ViewGroup.LayoutParams.WRAP_CONTENT));
        cols.addView(Ui.space(a, 12, 1));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        sv.setVerticalScrollBarEnabled(false);
        content = Ui.col(a);
        sv.addView(content);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        side = Ui.panel(a);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        cols.addView(side, new LinearLayout.LayoutParams(dp(210), ViewGroup.LayoutParams.WRAP_CONTENT));
        main.addView(cols, Ui.weightV(1));
        for (String[] sct : SECTIONS) {
            if ((Config.GENITORI || Privacy.guest()) && (sct[0].equals("work") || sct[0].equals("pvbus") || sct[0].equals("tram"))) continue;
            TextView t = Ui.bold(a, sct[1], 14, Ui.TEXT);
            t.setPadding(dp(14), dp(10), dp(14), dp(10));
            Ui.focusable(t, 12, Ui.SURFACE);
            t.setOnFocusChangeListener((v, has) -> { if (has && !section.equals(sct[0])) { section = sct[0]; show(); } });
            t.setOnClickListener(v -> { section = sct[0]; show(); });
            if (first == null || sct[0].equals(start)) first = t;
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            nav.addView(t, lp);
        }
        content.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/city", 10 * 60_000, (o, saved) -> {
            if (o == null) { if (data == null) { content.removeAllViews(); content.addView(empty("Dati non disponibili ora, riprovo tra poco")); } return; }
            boolean firstLoad = data == null;
            data = o;
            setUpdated(o.optLong("at", saved), true);
            if (firstLoad || !content.hasFocus()) show(); // non ricostruisco mentre stai scorrendo
        });
    }

    private long lastLoad;

    @Override public void tick() {
        super.tick();
        if (System.currentTimeMillis() - lastLoad > 5 * 60_000) { lastLoad = System.currentTimeMillis(); refresh(); }
        else if ("work".equals(section) && data != null && !content.hasFocus()) show(); // aggiorna il conto alla rovescia
    }

    // ---------- utilità ----------
    private static Calendar rome() { return Calendar.getInstance(TimeZone.getTimeZone("Europe/Rome")); }
    /** festivi nazionali + San Zeno (21/5) + Pasquetta */
    private static boolean holiday(Calendar c) {
        int m = c.get(Calendar.MONTH) + 1, d = c.get(Calendar.DAY_OF_MONTH), y = c.get(Calendar.YEAR);
        String md = String.format(Locale.US, "%02d-%02d", m, d);
        for (String h : new String[]{"01-01", "01-06", "04-25", "05-01", "05-21", "06-02", "08-15", "11-01", "12-08", "12-25", "12-26"}) if (h.equals(md)) return true;
        int a = y % 19, b = y / 100, cc = y % 100, dd = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3, h = (19 * a + b - dd - g + 15) % 30, i = cc / 4, k = cc % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, mm = (a + 11 * h + 22 * l) / 451;
        int em = (h + l - 7 * mm + 114) / 31, ed = ((h + l - 7 * mm + 114) % 31) + 1;
        Calendar pm = Calendar.getInstance(TimeZone.getTimeZone("Europe/Rome"));
        pm.set(y, em - 1, ed);
        pm.add(Calendar.DAY_OF_MONTH, 1);
        return pm.get(Calendar.MONTH) + 1 == m && pm.get(Calendar.DAY_OF_MONTH) == d;
    }

    private static int mins(String hhmm) { try { String[] p = hhmm.split(":"); return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]); } catch (Exception e) { return 0; } }
    private static String hm(int m) { m = ((m % 1440) + 1440) % 1440; return String.format(Locale.ITALY, "%02d:%02d", m / 60, m % 60); }

    private void add(View v) {
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));
        content.addView(v, lp);
    }

    private LinearLayout card(int bg) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        Ui.focusable(c, 12, bg);
        return c;
    }

    private void qr(String target, String title, String caption) {
        side.removeAllViews();
        side.addView(Ui.lines(Ui.bold(a, title, 14, Ui.TEXT), 2));
        ImageView q = new ImageView(a);
        try { q.setImageBitmap(Ui.qr(target, dp(160))); } catch (Exception ignored) { }
        q.setBackgroundColor(0xFFFFFFFF);
        q.setPadding(dp(6), dp(6), dp(6), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(170), dp(170));
        lp.setMargins(0, dp(8), 0, dp(6));
        side.addView(q, lp);
        side.addView(Ui.text(a, caption, 11, Ui.FAINT));
    }

    private void onFocus(View v, Runnable r) {
        v.setOnFocusChangeListener((x, has) -> { if (has) r.run(); });
        v.setOnClickListener(x -> r.run());
    }

    private static String maps(String from, String to) {
        return "https://www.google.com/maps/dir/?api=1&origin=" + Net.enc(from) + "&destination=" + Net.enc(to) + "&travelmode=transit";
    }

    private void show() {
        content.removeAllViews();
        side.removeAllViews();
        if (data == null) { content.addView(empty("Carico…")); return; }
        switch (section) {
            case "work": work(); break;
            case "pvbus": pvBus(); break;
            case "tram": tram(); break;
            case "smog": smog(); break;
            case "ps": ps(); break;
            case "waste": waste(); break;
            case "speed": speed(); break;
            default: numbers();
        }
    }

    // ---------- tragitto casa-lavoro ----------
    /** Minuti porta a porta: a piedi + viaggio + attesa media di ogni bus (metà frequenza) + 5 di margine. */
    private static int total(JSONArray steps) {
        int t = 5;
        for (int i = 0; steps != null && i < steps.length(); i++) {
            JSONObject l = steps.optJSONObject(i);
            t += l.optInt("min") + ("bus".equals(l.optString("t")) ? (l.optInt("every") + 1) / 2 : 0);
        }
        return t;
    }

    /** Minuti dalla salita sul primo bus all'arrivo (viaggio, attese ai cambi, ultimo tratto a piedi). */
    private static int afterFirstBus(JSONArray steps) {
        int t = 0;
        boolean seen = false;
        for (int i = 0; steps != null && i < steps.length(); i++) {
            JSONObject l = steps.optJSONObject(i);
            boolean bus = "bus".equals(l.optString("t"));
            if (!seen) { if (bus) { seen = true; t += l.optInt("min"); } continue; }
            t += l.optInt("min") + (bus ? (l.optInt("every") + 1) / 2 : 0);
        }
        return t;
    }

    private static JSONObject firstBus(JSONArray steps) {
        for (int i = 0; steps != null && i < steps.length(); i++) if ("bus".equals(steps.optJSONObject(i).optString("t"))) return steps.optJSONObject(i);
        return null;
    }

    /** Passi numerati: 🚶 a piedi, 🚌 bus con direzione, fermata di salita e discesa, 🔁 cambio. */
    private View stepsView(JSONArray steps) {
        LinearLayout c = Ui.col(a);
        int n = 1;
        for (int i = 0; steps != null && i < steps.length(); i++) {
            JSONObject l = steps.optJSONObject(i);
            String t = l.optString("t");
            if ("walk".equals(t) && l.optInt("min") == 0) continue;
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.TOP);
            r.addView(Ui.bold(a, n++ + ".", 12, Ui.FAINT), new LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = Ui.col(a);
            if ("bus".equals(t)) {
                boolean h = l.optBoolean("hosp");
                col.addView(Ui.oneLine(Ui.bold(a, (h ? "🏥 " : "🚌 ") + "Linea " + l.optString("line") + "  ·  " + l.optString("dir"), 13, h ? Ui.GREEN : Ui.TEXT)));
                String st = l.optInt("stops") > 0 ? l.optInt("stops") + " fermate, " : "";
                col.addView(Ui.oneLine(Ui.text(a, "Sali a " + l.optString("from") + "  →  scendi a " + l.optString("to") + "   (" + st + "~" + l.optInt("min") + " min · passa ogni ~" + l.optInt("every") + " min)", 11, Ui.MUTED)));
            } else if ("change".equals(t)) {
                col.addView(Ui.oneLine(Ui.bold(a, "🔁 " + l.optString("text"), 12, Ui.ORANGE)));
            } else {
                col.addView(Ui.oneLine(Ui.text(a, "🚶 " + l.optString("text") + (l.optInt("min") > 0 ? "  · " + l.optInt("min") + " min" : ""), 12, Ui.MUTED)));
            }
            r.addView(col, Ui.weightW(1));
            c.addView(r);
        }
        return c;
    }

    private void work() {
        JSONObject c = data.optJSONObject("commute");
        if (c == null) { content.addView(empty("Tragitto non impostato")); return; }
        Calendar now = rome();
        int nowM = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int wd = now.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY ? 7 : now.get(Calendar.DAY_OF_WEEK) - 1;
        int startM = mins(c.optString("start", "08:00")), endM = mins(c.optString("end", "16:00"));
        int target = startM - c.optInt("arriveBefore", 10);
        String fromDate = c.optString("from");
        boolean notYet = false;
        try { notYet = !fromDate.isEmpty() && new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(fromDate).getTime() > System.currentTimeMillis(); } catch (Exception ignored) { }
        boolean workday = false;
        JSONArray ds = c.optJSONArray("days");
        for (int i = 0; ds != null && i < ds.length(); i++) if (ds.optInt(i) == wd) workday = true;

        content.addView(SportViews.section(a, "🌅 Andata · lunedì-venerdì · inizio alle " + c.optString("start") + " → " + c.optString("dest")));
        content.addView(Ui.lines(Ui.text(a, (notYet ? "Dal " + fromDate.substring(8) + "/" + fromDate.substring(5, 7) + "/" + fromDate.substring(0, 4) + " · " : "")
                + "Obiettivo: in ospedale alle " + hm(target) + " (10 min prima del turno). " + c.optString("note"), 11, Ui.FAINT), 2));
        JSONObject sm = data.optJSONObject("smog");
        if (sm != null && sm.optBoolean("season") && !"verde".equals(sm.optString("level"))) {
            JSONArray cs = sm.optJSONArray("cars");
            boolean dieselStop = false;
            for (int i = 0; cs != null && i < cs.length(); i++) if (cs.optJSONObject(i).optBoolean("blocked") && !"genitori".equals(cs.optJSONObject(i).optString("who"))) dieselStop = true;
            if (dieselStop) content.addView(Ui.lines(Ui.bold(a, "🚫 Semaforo " + sm.optString("level") + ": Mitsubishi e Fiesta ferme 8:30-19:30. Se vai in macchina dai tuoi prima delle 8:30 puoi lasciarla lì, ma al ritorno delle 15:42 non potresti guidarla: oggi meglio Beverly o bus da casa.", 12, Ui.ORANGE), 3));
        }
        JSONObject strike = data.optJSONObject("strike");
        if (strike != null) content.addView(Ui.lines(Ui.bold(a, "⚠️ Sciopero ATV: " + strike.optString("title"), 13, Ui.RED), 2));
        JSONObject rain = data.optJSONObject("rain");
        if (rain != null && rain.optInt("prob") >= 50) content.addView(Ui.bold(a, "🌧 Pioggia probabile al mattino (" + rain.optInt("prob") + "%): esci 5-10 minuti prima, i bus rallentano.", 12, Ui.ORANGE));

        JSONArray rs = c.optJSONArray("routes");
        boolean live = workday && !notYet && nowM < startM;
        for (int i = 0; rs != null && i < rs.length(); i++) {
            JSONObject r = rs.optJSONObject(i);
            JSONArray steps = r.optJSONArray("steps");
            int tot = total(steps);
            int leave = target - tot;
            JSONObject fb = firstBus(steps);
            int lastBus = target - afterFirstBus(steps);
            LinearLayout k = card(Ui.SURFACE);
            LinearLayout top = Ui.row(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout tt = Ui.col(a);
            tt.addView(Ui.oneLine(Ui.bold(a, r.optString("name"), 15, Ui.TEXT)));
            tt.addView(Ui.oneLine(Ui.text(a, r.optString("tag") + " · ~" + tot + " min porta a porta", 11, Ui.MUTED)));
            top.addView(tt, Ui.weightW(1));
            LinearLayout rt = Ui.col(a);
            rt.setGravity(Gravity.END);
            rt.addView(Ui.bold(a, "esci entro " + hm(leave), 17, Ui.ACCENT));
            if (live) {
                int left = leave - nowM;
                rt.addView(Ui.bold(a, left > 0 ? "hai ancora " + left + " min" : "sei in ritardo di " + (-left) + " min", 12, left > 10 ? Ui.GREEN : left > 0 ? Ui.ORANGE : Ui.RED));
            }
            top.addView(rt);
            k.addView(top);
            if (fb != null) k.addView(Ui.lines(Ui.bold(a, "👉 Prendi il " + fb.optString("line").replace(" · ", "/") + " a " + fb.optString("from") + " entro le " + hm(lastBus) + " (meglio quello prima, verso le " + hm(lastBus - fb.optInt("every")) + ")", 13, 0xFFFFE08A), 2));
            k.addView(Ui.space(a, 1, 4));
            k.addView(stepsView(steps));
            final JSONObject rr = r;
            onFocus(k, () -> qr(maps(rr.optString("q"), c.optString("destQ")), "📱 Orari veri sul telefono", "Inquadra: Google Maps con i bus da " + rr.optString("q").replace(", Verona", "") + " all'ospedale, con gli orari di oggi."));
            k.setOnClickListener(v -> a.open(new RouteScreen(a, "🌅 " + rr.optString("name"), "Andata · arrivo in ospedale alle " + hm(target) + " · OK per leggere in grande", rr.optJSONArray("steps"), target, true)));
            k.addView(Ui.text(a, "👆 OK per aprire il percorso in grande", 10, Ui.FAINT));
            if (i == 0) qr(maps(r.optString("q"), c.optString("destQ")), "📱 Orari veri sul telefono", "Inquadra: Google Maps con i bus e gli orari di oggi.");
            add(k);
        }

        JSONObject tram = c.optJSONObject("tram");
        if (tram != null) {
            LinearLayout k = card(0xFF1A1F2B);
            LinearLayout top = Ui.row(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout tt = Ui.col(a);
            tt.addView(Ui.oneLine(Ui.bold(a, "🚎 " + tram.optString("name"), 14, Ui.TEXT)));
            tt.addView(Ui.lines(Ui.text(a, tram.optString("note"), 11, Ui.MUTED), 2));
            top.addView(tt, Ui.weightW(1));
            LinearLayout rt = Ui.col(a);
            rt.setGravity(Gravity.END);
            rt.addView(Ui.badge(a, "NON ANCORA ATTIVA", 0xFF5B2C2C, 0xFFFFB4A9));
            rt.addView(Ui.bold(a, "stima: esci " + hm(target - total(tram.optJSONArray("steps"))), 14, Ui.MUTED));
            top.addView(rt);
            k.addView(top);
            k.addView(stepsView(tram.optJSONArray("steps")));
            add(k);
        }

        content.addView(SportViews.section(a, "🏠 Ritorno · fine turno alle " + c.optString("end")));
        for (int i = 0; rs != null && i < rs.length(); i++) {
            JSONObject r = rs.optJSONObject(i);
            JSONArray back = r.optJSONArray("back");
            if (back == null) continue;
            int home = endM + total(back);
            LinearLayout k = card(Ui.SURFACE);
            LinearLayout top = Ui.row(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            String to = r.optString("id").equals("zev") ? "Alla macchina dai miei" : r.optString("id").equals("pv") ? "A Porta Vescovo" : "A casa (Madonna di Campagna)";
            top.addView(Ui.oneLine(Ui.bold(a, to, 15, Ui.TEXT)), Ui.weightW(1));
            top.addView(Ui.bold(a, "arrivo verso " + hm(home), 16, Ui.ACCENT));
            k.addView(top);
            k.addView(stepsView(back));
            final JSONObject rr = r;
            onFocus(k, () -> qr(maps(c.optString("destQ"), rr.optString("q")), "📱 Bus del ritorno", "Inquadra: Google Maps dall'ospedale a " + rr.optString("q").replace(", Verona", "") + "."));
            k.setOnClickListener(v -> a.open(new RouteScreen(a, "🏠 " + to, "Ritorno · esci alle " + hm(endM) + " · OK per leggere in grande", back, endM, false)));
            add(k);
        }
        JSONArray tips = c.optJSONArray("tips");
        for (int i = 0; tips != null && i < tips.length(); i++) content.addView(Ui.text(a, "• " + tips.optString(i), 11, Ui.FAINT));
        content.addView(Ui.text(a, "Orari stimati da frequenze e numero di fermate: ATV non pubblica dati aperti. Per l'orario esatto di oggi usa il QR a destra.", 10, Ui.FAINT));
    }

    // ---------- bus per l'ospedale: Porta Vescovo (un solo bus) e da piazza Madonna di Campagna ----------
    private static final String[] PV_STOPS = {"Porta Vescovo A", "Via San Nazaro / Santa Toscana A", "Via San Nazaro A", "Via Muro Padri / Via Carducci A",
            "Via Carducci", "Piazza Isolo", "Santo Stefano / Ponte Pietra", "San Giorgio", "Via Mameli / Porta San Giorgio", "Via Mameli / Via Cesiolo", "Ospedale Maggiore A"};

    private JSONObject route(String id) {
        JSONObject c = data.optJSONObject("commute");
        JSONArray rs = c != null ? c.optJSONArray("routes") : null;
        for (int i = 0; rs != null && i < rs.length(); i++) if (id.equals(rs.optJSONObject(i).optString("id"))) return rs.optJSONObject(i);
        return null;
    }

    /** Partenze utili: orari veri della palina (inseriti dal PC) o, se non ci sono, stimati dalla frequenza. */
    private List<String> departures(JSONArray real, int latest, int every, int n, boolean[] estimated) {
        List<String> out = new ArrayList<>();
        if (real != null && real.length() > 0) {
            List<Integer> ok = new ArrayList<>();
            for (int i = 0; i < real.length(); i++) { int m = mins(real.optString(i)); if (m > 0 && m <= latest) ok.add(m); }
            Collections.sort(ok);
            for (int i = Math.max(0, ok.size() - n); i < ok.size(); i++) out.add(hm(ok.get(i)));
            estimated[0] = false;
            if (!out.isEmpty()) return out;
        }
        estimated[0] = true;
        for (int i = n - 1; i >= 0; i--) out.add(hm(latest - i * every));
        return out;
    }

    private void pvBus() {
        JSONObject c = data.optJSONObject("commute");
        JSONObject bt = data.optJSONObject("busTimes");
        int startM = mins(c != null ? c.optString("start", "08:00") : "08:00"), endM = mins(c != null ? c.optString("end", "15:42") : "15:42");
        int target = 7 * 60 + 45; // in ospedale entro le 7:45 (turno alle 8)
        JSONObject pv = route("pv");
        JSONObject bus = pv != null ? firstBus(pv.optJSONArray("steps")) : null;
        int ride = bus != null ? bus.optInt("min", 15) : 15, every = bus != null ? bus.optInt("every", 6) : 6;
        int lastAtStop = target - ride - 3;           // 3 min a piedi dalla fermata all'ingresso

        content.addView(SportViews.section(a, "🚏 Porta Vescovo · un solo bus ospedale"));
        LinearLayout k = card(0xFF14261F);
        k.addView(Ui.bold(a, "Bus diretti all'ospedale di Borgo Trento (fermata Ospedale Maggiore)", 15, Ui.TEXT));
        k.addView(Ui.space(a, 1, 4));
        String[][] L = {{"91", "direzione Santa Lucia"}, {"32", "direzione San Massimo"}, {"31", "direzione Saval"}};
        for (String[] l : L) {
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView chip = Ui.bold(a, " " + l[0] + " ", 16, 0xFF000000);
            chip.setBackground(Ui.round(0xFF2ECC71, dp(6)));
            r.addView(chip);
            r.addView(Ui.space(a, 8, 1));
            r.addView(Ui.text(a, l[1] + " · sali a Porta Vescovo A, scendi a Ospedale Maggiore A (11 fermate, ~" + ride + " min)", 12, Ui.MUTED), Ui.weightW(1));
            k.addView(r);
            k.addView(Ui.space(a, 1, 3));
        }
        k.addView(Ui.space(a, 1, 6));
        k.addView(Ui.bold(a, "🕖 Per essere in ospedale entro le 7:45 · lunedì-venerdì", 14, 0xFFFFE08A));
        boolean[] est = {true};
        JSONObject pvT = bt != null ? bt.optJSONObject("pv") : null;
        JSONArray all = new JSONArray();
        if (pvT != null) for (String l : new String[]{"91", "32", "31"}) { JSONArray x = pvT.optJSONArray(l); for (int i = 0; x != null && i < x.length(); i++) all.put(x.optString(i)); }
        List<String> dep = departures(all, lastAtStop, every, 4, est);
        LinearLayout times = Ui.row(a);
        for (int i = 0; i < dep.size(); i++) {
            boolean last = i == dep.size() - 1;
            times.addView(timeBox(last ? "ultimo utile" : i == dep.size() - 2 ? "consigliato" : "con calma", dep.get(i), last ? "arrivi alle 7:45" : "arrivi prima", last ? Ui.ORANGE : i == dep.size() - 2 ? Ui.GREEN : Ui.ACCENT), Ui.weightW(1));
            if (!last) times.addView(Ui.space(a, 8, 1));
        }
        k.addView(times);
        k.addView(Ui.lines(Ui.text(a, est[0] ? "Orari stimati: le tre linee insieme passano circa ogni " + every + " minuti. Inserisci gli orari della palina dal PC (Lavoro AOUI → Orari della palina) e qui compaiono quelli veri." : "Orari della palina inseriti dal PC.", 11, Ui.FAINT), 3));
        k.addView(Ui.lines(Ui.bold(a, "⚠️ ATV: dal 21/12 la fermata Via San Nazaro A è sospesa per le linee 31, 32, 33, 85 (il bus non si ferma lì, ma tu sali a Porta Vescovo e scendi in ospedale: per te non cambia niente).", 11, Ui.ORANGE), 3));
        k.addView(Ui.text(a, "👆 OK per il percorso in grande", 10, Ui.FAINT));
        final JSONObject pvR = pv;
        onFocus(k, () -> qr(maps("Porta Vescovo, Verona", c != null ? c.optString("destQ") : "Ospedale Borgo Trento, Verona"), "📱 Orari veri sul telefono", "Inquadra: Google Maps con i bus da Porta Vescovo all'ospedale e gli orari di oggi."));
        k.setOnClickListener(v -> { if (pvR != null) a.open(new RouteScreen(a, "🚏 Porta Vescovo → Ospedale", "Un solo bus: 91, 32 o 31 · arrivo entro le 7:45", pvR.optJSONArray("steps"), target, true)); });
        qr(maps("Porta Vescovo, Verona", c != null ? c.optString("destQ") : "Ospedale Borgo Trento, Verona"), "📱 Orari veri sul telefono", "Inquadra: Google Maps con i bus da Porta Vescovo all'ospedale e gli orari di oggi.");
        add(k);

        // ---- da piazza Madonna di Campagna: a piedi → 12 → Porta Vescovo → 91/32/31
        JSONObject md = route("mdc");
        content.addView(SportViews.section(a, "🏠 Da piazza Madonna di Campagna all'ospedale di Borgo Trento"));
        LinearLayout m = card(Ui.SURFACE);
        JSONArray st = md != null ? md.optJSONArray("steps") : null;
        int tot = total(st);
        int leave = target - tot;
        JSONObject b12 = firstBus(st);
        int every12 = b12 != null ? b12.optInt("every", 15) : 15, ride12 = b12 != null ? b12.optInt("min", 14) : 14;
        int at12 = lastAtStop - every / 2 - ride12; // il 12 deve arrivare a Porta Vescovo con un margine per il cambio
        m.addView(Ui.bold(a, "🚶 a piedi  →  🚌 12  →  🔁 Porta Vescovo  →  🚌 91 · 32 · 31  →  🏥 Ospedale Maggiore", 14, Ui.TEXT));
        m.addView(Ui.space(a, 1, 6));
        boolean[] est12 = {true};
        List<String> dep12 = departures(bt != null ? bt.optJSONArray("mdc12") : null, at12, every12, 3, est12);
        LinearLayout t12 = Ui.row(a);
        for (int i = 0; i < dep12.size(); i++) {
            boolean last = i == dep12.size() - 1;
            t12.addView(timeBox(last ? "12 ultimo utile" : "12 consigliato", dep12.get(i), "da Madonna di Campagna", last ? Ui.ORANGE : Ui.GREEN), Ui.weightW(1));
            t12.addView(Ui.space(a, 8, 1));
        }
        t12.addView(timeBox("esci di casa entro", hm(leave), "~" + tot + " min porta a porta", Ui.ACCENT), Ui.weightW(1));
        m.addView(t12);
        m.addView(Ui.space(a, 1, 6));
        if (st != null) m.addView(stepsView(st));
        m.addView(Ui.text(a, est12[0] ? "Orari del 12 stimati (passa ogni ~" + every12 + " min): inseriscili dal PC per vedere quelli veri." : "Orari del 12 dalla palina.", 11, Ui.FAINT));
        m.addView(Ui.text(a, "👆 OK per il percorso in grande", 10, Ui.FAINT));
        final JSONArray stF = st;
        onFocus(m, () -> qr(maps("Piazza Madonna di Campagna, Verona", c != null ? c.optString("destQ") : "Ospedale Borgo Trento, Verona"), "📱 Orari veri sul telefono", "Inquadra: Google Maps da Madonna di Campagna all'ospedale."));
        m.setOnClickListener(v -> { if (stF != null) a.open(new RouteScreen(a, "🏠 Madonna di Campagna → Ospedale", "12 fino a Porta Vescovo, poi 91 · 32 · 31 · arrivo entro le 7:45", stF, target, true)); });
        add(m);

        content.addView(SportViews.section(a, "🚏 Le fermate da Porta Vescovo, una per una"));
        LinearLayout sl = card(Ui.SURFACE);
        for (int i = 0; i < PV_STOPS.length; i++) {
            boolean end = i == 0 || i == PV_STOPS.length - 1;
            sl.addView(Ui.oneLine(end ? Ui.bold(a, (i == 0 ? "🟢 " : "🔴 SCENDI: ") + PV_STOPS[i], 13, i == 0 ? Ui.GREEN : 0xFFFF5A5A) : Ui.text(a, "   " + (i + 1) + ". " + PV_STOPS[i], 12, Ui.MUTED)));
        }
        add(sl);

        content.addView(SportViews.section(a, "🏠 Ritorno · fine turno alle " + hm(endM)));
        LinearLayout b = card(Ui.SURFACE);
        b.addView(Ui.bold(a, "Fermata  Ospedale Maggiore B  (lato opposto) → 91 · 32 · 31 direzione Porta Vescovo → scendi a  Porta Vescovo A", 13, Ui.TEXT));
        b.addView(Ui.text(a, "Alla fermata verso le " + hm(endM + 5) + " · a Porta Vescovo verso le " + hm(endM + 5 + every / 2 + ride) + ". Per casa: lì prendi il 12 direzione San Michele Sud.", 12, Ui.MUTED));
        final JSONObject pvB = pv;
        b.setOnClickListener(v -> { if (pvB != null) a.open(new RouteScreen(a, "🏠 Ospedale → Porta Vescovo", "Ritorno · esci alle " + hm(endM), pvB.optJSONArray("back"), endM, false)); });
        add(b);
    }

    // ---------- filovia: progetto del Comune, non ancora in servizio ----------
    private void tram() {
        LinearLayout k = card(0xFF1A1F2B);
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(Ui.bold(a, "🚎 Filovia di Verona", 18, Ui.TEXT), Ui.weightW(1));
        top.addView(Ui.badge(a, "NON ANCORA ATTIVA", 0xFF5B2C2C, 0xFFFFB4A9));
        k.addView(top);
        k.addView(Ui.lines(Ui.text(a, "4 linee, circa 23 km e 39 filobus elettrici (AMT3). Prove sotto la rete a novembre 2026, collaudo ministeriale a dicembre: l'entrata in servizio è attesa a inizio 2027, se non ci sono intoppi. Fermate e orari definitivi li pubblicherà AMT3: qui ci sono le frequenze del progetto del Comune.", 12, Ui.MUTED), 5));
        add(k);
        String[][] LINES = {
                {"1A", "San Michele ↔ Stazione Porta Nuova", "ogni 6 min", "Asse ovest-est: da San Michele (parcheggio scambiatore) per viale Monte Bianco, via Marmolada, via Caperle, via Fedeli, via Cernisone, via Corsini (Sporting) e via Mondadori, poi Porta Vescovo, centro e stazione. È quella più vicina a casa."},
                {"1B", "Rondò della Corte ↔ Stadio", "ogni 8 min", "Asse ovest-est: da Borgo Venezia allo stadio Bentegodi passando per il centro."},
                {"2A", "Borgo Roma ↔ Ca' di Cozzi", "ogni 10 min", "Asse nord-sud: dal Policlinico di Borgo Roma, per la stazione, fino a Ca' di Cozzi passando da Borgo Trento (via Mameli)."},
                {"2B", "Borgo Trento ↔ Verona Sud", "ogni 10 min", "Asse nord-sud: dall'ospedale di Borgo Trento per viale del Lavoro e viale delle Nazioni fino a Verona Sud."}};
        for (String[] l : LINES) {
            LinearLayout r = card(Ui.SURFACE);
            LinearLayout h = Ui.row(a);
            h.setGravity(Gravity.CENTER_VERTICAL);
            TextView chip = Ui.bold(a, " " + l[0] + " ", 16, 0xFF000000);
            chip.setBackground(Ui.round(l[0].startsWith("1") ? 0xFF60A5FA : 0xFFFFD23F, dp(6)));
            h.addView(chip);
            h.addView(Ui.space(a, 10, 1));
            h.addView(Ui.bold(a, l[1], 15, Ui.TEXT), Ui.weightW(1));
            h.addView(Ui.bold(a, l[2], 13, Ui.ACCENT));
            r.addView(h);
            r.addView(Ui.lines(Ui.text(a, l[3], 12, Ui.MUTED), 3));
            add(r);
        }
        JSONObject c = data.optJSONObject("commute");
        JSONObject tr = c != null ? c.optJSONObject("tram") : null;
        if (tr != null) {
            content.addView(SportViews.section(a, "🏥 Con la filovia all'ospedale di Borgo Trento (stima) · OK per il percorso in grande"));
            int target = mins(c.optString("start", "08:00")) - c.optInt("arriveBefore", 10);
            LinearLayout w = card(Ui.SURFACE);
            w.addView(Ui.bold(a, "Esci verso le " + hm(target - total(tr.optJSONArray("steps"))) + " · ~" + total(tr.optJSONArray("steps")) + " min porta a porta", 15, Ui.ACCENT));
            w.addView(Ui.lines(Ui.text(a, tr.optString("note"), 12, Ui.MUTED), 5));
            w.addView(stepsView(tr.optJSONArray("steps")));
            w.addView(Ui.text(a, "Il punto del cambio tra 1A e 2A lo confermo quando escono le fermate ufficiali.", 11, Ui.FAINT));
            final JSONArray steps = tr.optJSONArray("steps");
            w.setOnClickListener(v -> a.open(new RouteScreen(a, "🚎 Filovia → Ospedale (stima)", "NON ANCORA ATTIVA · tempi dalle frequenze di progetto", steps, target, true)));
            Ui.focusable(w, 12, Ui.SURFACE);
            add(w);
        }
        qr("https://www.comune.verona.it/", "📱 Filovia sul sito del Comune", "Inquadra per le notizie ufficiali su lavori e avvio della filovia.");
    }

    private View timeBox(String label, String time, String sub, int color) {
        LinearLayout b = Ui.col(a);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(dp(8), dp(6), dp(8), dp(6));
        b.setBackground(Ui.round(0xFF0F1A15, dp(10)));
        b.addView(Ui.text(a, label, 11, Ui.MUTED));
        b.addView(Ui.bold(a, time, 22, color));
        b.addView(Ui.text(a, sub, 10, Ui.FAINT));
        return b;
    }

    // ---------- antismog e ZTL ----------
    private static int levelColor(String l) { return "rosso".equals(l) ? Ui.RED : "arancio".equals(l) ? Ui.ORANGE : Ui.GREEN; }

    private void smog() {
        JSONObject s = data.optJSONObject("smog");
        if (s != null) {
            String l = s.optString("level", "verde");
            LinearLayout k = card(Ui.SURFACE);
            LinearLayout top = Ui.row(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(Ui.dot(a, levelColor(l), 22));
            top.addView(Ui.space(a, 10, 1));
            LinearLayout tt = Ui.col(a);
            tt.addView(Ui.bold(a, "Semaforo smog: " + l.toUpperCase(Locale.ITALY) + (s.optBoolean("estimated") ? "  (stima)" : ""), 18, levelColor(l)));
            // giorno e ora li calcolo qui sulla TV (Europe/Rome): un dato rimasto in memoria da un weekend non deve dire "oggi festivo" di giovedì
            Calendar rn = rome();
            int dow = rn.get(Calendar.DAY_OF_WEEK), hmn = rn.get(Calendar.HOUR_OF_DAY) * 100 + rn.get(Calendar.MINUTE);
            boolean weekday = dow != Calendar.SATURDAY && dow != Calendar.SUNDAY && !holiday(rn);
            boolean blockNow = s.optBoolean("season") && weekday && hmn >= 830 && hmn < 1930;
            String wdn = new String[]{"", "domenica", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato"}[dow];
            tt.addView(Ui.text(a, !s.optBoolean("season") ? "Fuori stagione: nessun blocco fino al 1° ottobre" : blockNow ? "🔴 Blocco in corso adesso (fino alle 19:30)" : weekday ? (hmn < 830 ? "Oggi " + wdn + ": blocco dalle 8:30 alle 19:30" : "Oggi " + wdn + ": blocco finito alle 19:30, domani dalle 8:30 se feriale") : "Oggi " + wdn + (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY ? " (weekend)" : " (festivo)") + ": niente blocco", 12, Ui.MUTED));
            top.addView(tt, Ui.weightW(1));
            k.addView(top);
            k.addView(Ui.space(a, 1, 6));
            k.addView(Ui.bold(a, "Per noi è un problema? " + s.optString("forUs"), 14, Ui.TEXT));
            k.addView(Ui.text(a, s.optString("current"), 12, Ui.MUTED));
            k.addView(Ui.text(a, s.optString("hours"), 11, Ui.FAINT));
            add(k);
            JSONArray cars = s.optJSONArray("cars");
            for (int i = 0; cars != null && i < cars.length(); i++) {
                JSONObject v = cars.optJSONObject(i);
                LinearLayout r = Ui.row(a);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(dp(12), dp(6), dp(12), dp(6));
                Ui.focusable(r, 10, Ui.SURFACE);
                String spec = v.optString("fuel").isEmpty() ? "alimentazione ?" : v.optString("fuel") + (v.isNull("euro") ? "" : " Euro " + v.optInt("euro")) + (v.optBoolean("guess") ? " (da confermare)" : "");
                LinearLayout vt = Ui.col(a);
                vt.addView(Ui.oneLine(Ui.bold(a, ("moto".equals(v.optString("kind")) ? "🛵 " : "🚗 ") + v.optString("name") + "  ·  " + spec, 13, Ui.TEXT)));
                String sub = v.optString("rule") + (v.optString("note").isEmpty() ? "" : " · " + v.optString("note"));
                if (!sub.trim().isEmpty()) vt.addView(Ui.oneLine(Ui.text(a, sub, 10, Ui.FAINT)));
                r.addView(vt, Ui.weightW(1));
                r.addView(Ui.bold(a, v.optString("text"), 12, v.isNull("blocked") ? Ui.ORANGE : v.optBoolean("blocked") ? Ui.RED : Ui.GREEN));
                add(r);
            }
            String est = "Stima dai dati PM10: " + s.optInt("streak") + " giorni di fila sopra 50 µg/m³ (4 = arancio, 10 = rosso).";
            JSONObject n = s.optJSONObject("news");
            if (n != null) est += "  Ultima notizia: " + n.optString("title") + " (" + n.optString("src") + ")";
            content.addView(Ui.lines(Ui.text(a, est, 11, Ui.FAINT), 3));
            JSONObject rules = s.optJSONObject("rules");
            if (rules != null) {
                content.addView(SportViews.section(a, "Cosa vale per ogni colore"));
                for (String c : new String[]{"verde", "arancio", "rosso"}) content.addView(Ui.text(a, "● " + c + ": " + rules.optString(c), 11, levelColor(c)));
            }
        }
        JSONObject z = data.optJSONObject("ztl");
        if (z != null) {
            content.addView(SportViews.section(a, "🏛 " + z.optString("title")));
            LinearLayout k = card(Ui.SURFACE);
            k.addView(Ui.bold(a, z.optString("forUs"), 14, Ui.ACCENT));
            JSONArray ls = z.optJSONArray("lines");
            for (int i = 0; ls != null && i < ls.length(); i++) k.addView(Ui.text(a, "• " + ls.optString(i), 12, Ui.MUTED));
            add(k);
        }
        qr("https://www.comune.verona.it/", "📱 Comune di Verona", "Inquadra per le ordinanze ufficiali su smog e ZTL.");
    }

    // ---------- pronto soccorso e guardia medica ----------
    private static double km(double la1, double lo1, double la2, double lo2) {
        double r = Math.PI / 180, dl = (la2 - la1) * r, dn = (lo2 - lo1) * r;
        double h = Math.sin(dl / 2) * Math.sin(dl / 2) + Math.cos(la1 * r) * Math.cos(la2 * r) * Math.sin(dn / 2) * Math.sin(dn / 2);
        return 6371 * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(1 - h));
    }

    private void ps() {
        JSONObject g = data.optJSONObject("guardia");
        LinearLayout gk = card(0xFF14261F);
        gk.addView(Ui.bold(a, "👩‍⚕️ Guardia medica · 116117", 17, Ui.GREEN));
        JSONArray gl = g != null ? g.optJSONArray("lines") : null;
        for (int i = 0; gl != null && i < gl.length(); i++) gk.addView(Ui.text(a, "• " + gl.optString(i), 12, Ui.MUTED));
        onFocus(gk, () -> qr("tel:116117", "📞 116117", "Inquadra col telefono per chiamare la guardia medica."));
        add(gk);
        qr("tel:116117", "📞 116117", "Inquadra col telefono per chiamare la guardia medica.");
        content.addView(SportViews.section(a, "🏥 Pronto soccorso più vicini"));
        JSONArray ps = data.optJSONArray("ps");
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; ps != null && i < ps.length(); i++) list.add(ps.optJSONObject(i));
        Collections.sort(list, (x, y) -> Double.compare(km(Config.LAT, Config.LON, x.optDouble("lat"), x.optDouble("lon")), km(Config.LAT, Config.LON, y.optDouble("lat"), y.optDouble("lon"))));
        for (JSONObject p : list) {
            double d = km(Config.LAT, Config.LON, p.optDouble("lat"), p.optDouble("lon"));
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(r, 10, Ui.SURFACE);
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, p.optString("name"), 14, Ui.TEXT)));
            t.addView(Ui.oneLine(Ui.text(a, p.optString("sub") + " · " + p.optString("kind"), 11, Ui.MUTED)));
            r.addView(t, Ui.weightW(1));
            r.addView(Ui.bold(a, String.format(Locale.ITALY, "%.1f km", d), 14, Ui.ACCENT));
            final String dest = p.optDouble("lat") + "," + p.optDouble("lon");
            onFocus(r, () -> qr("https://www.google.com/maps/dir/?api=1&destination=" + dest + "&travelmode=driving", "🧭 " + p.optString("name"), "Inquadra per la strada con Maps."));
            add(r);
        }
        content.addView(Ui.text(a, "Attese in tempo reale: app regionale \"Info Pronto Soccorso\" del Veneto (aggiornata ogni 5 minuti). In caso di urgenza chiama il 112/118.", 11, Ui.FAINT));
    }

    // ---------- rifiuti ----------
    private void waste() {
        JSONObject w = data.optJSONObject("waste");
        JSONArray pl = w != null ? w.optJSONArray("places") : null;
        boolean evening = w != null && w.optBoolean("evening");
        for (int i = 0; pl != null && i < pl.length(); i++) {
            JSONObject p = pl.optJSONObject(i);
            content.addView(SportViews.section(a, "♻️ " + p.optString("label")));
            LinearLayout k = card(Ui.SURFACE);
            if (!p.optBoolean("set")) {
                k.addView(Ui.text(a, "Giorni non ancora inseriti: dimmeli e li aggiungo.", 13, Ui.MUTED));
            } else {
                String tm = p.optString("tomorrow"), td = p.optString("today");
                if (!tm.isEmpty()) k.addView(Ui.bold(a, p.optBoolean("sameDay") ? "🌙 Oggi dal pomeriggio fuori: " + tm + " (passano stasera tardi)" : (evening ? "🌙 Stasera fuori il bidone: domani " : "Domani passa: ") + tm, 17, Ui.ACCENT));
                if (!td.isEmpty()) k.addView(Ui.bold(a, "Oggi è passato/passa: " + td, 13, Ui.GREEN));
                if (tm.isEmpty() && td.isEmpty()) k.addView(Ui.text(a, "Né oggi né domani ci sono ritiri.", 13, Ui.MUTED));
                JSONArray wk = p.optJSONArray("week");
                StringBuilder sb = new StringBuilder();
                for (int j = 0; wk != null && j < wk.length(); j++) sb.append(j > 0 ? "   ·   " : "").append(wk.optJSONObject(j).optString("day")).append(": ").append(wk.optJSONObject(j).optString("what"));
                k.addView(Ui.text(a, sb.toString(), 12, Ui.MUTED));
            }
            add(k);
        }
        if (w != null) content.addView(Ui.text(a, w.optString("hint") + (Config.GENITORI ? "" : " Alle 18 arriva anche il promemoria su Telegram a Cri e Giulia."), 11, Ui.FAINT));
    }

    // ---------- autovelox ----------
    private String speedTab = "week";
    private boolean tabFocus;

    private void speed() {
        JSONObject s = data.optJSONObject("speed");
        if (s == null) { content.addView(empty("Dati non disponibili")); return; }
        LinearLayout tabs = Ui.row(a);
        String[][] T = {{"week", "📸 Questa settimana"}, {"red", "🚦 Photored (rosso)"}, {"fixed", "📍 Autovelox fissi"}};
        for (int i = 0; i < T.length; i++) {
            final String id = T[i][0];
            TextView t = Ui.chip(a, T[i][1], v -> { speedTab = id; tabFocus = true; show(); });
            t.setTextColor(speedTab.equals(id) ? Ui.ACCENT : Ui.TEXT);
            if (tabFocus && speedTab.equals(id)) { tabFocus = false; t.post(t::requestFocus); }
            tabs.addView(t);
            if (i < T.length - 1) tabs.addView(Ui.space(a, 8, 1));
        }
        Ui.equal(tabs);
        add(tabs);
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM", Locale.ITALY);
        if ("red".equals(speedTab)) {
            content.addView(Ui.lines(Ui.text(a, s.optString("redNote"), 12, Ui.MUTED), 2));
            JSONArray l = s.optJSONArray("red");
            for (int i = 0; l != null && i < l.length(); i++) {
                JSONObject x = l.optJSONObject(i);
                add(place(x.optString("name"), x.optString("sub") + " · attivo da " + x.optString("since"), x.optBoolean("isNew") ? "NUOVO" : "", x, 0xFFE74C3C));
            }
            return;
        }
        if ("fixed".equals(speedTab)) {
            content.addView(Ui.lines(Ui.text(a, s.optString("fixedNote"), 12, Ui.MUTED), 2));
            JSONArray l = s.optJSONArray("fixed");
            List<JSONObject> list = new ArrayList<>();
            for (int i = 0; l != null && i < l.length(); i++) list.add(l.optJSONObject(i));
            Collections.sort(list, (x, y) -> Double.compare(km(Config.LAT, Config.LON, x.optDouble("lat"), x.optDouble("lon")), km(Config.LAT, Config.LON, y.optDouble("lat"), y.optDouble("lon"))));
            if (list.isEmpty()) content.addView(empty("Elenco in preparazione, riprova tra qualche minuto"));
            for (JSONObject x : list) {
                double d = km(Config.LAT, Config.LON, x.optDouble("lat"), x.optDouble("lon"));
                String street = Ui.or(x.optString("street"), Ui.or(x.optString("name"), "Postazione fissa"));
                String sub = (x.optString("area").isEmpty() ? "" : x.optString("area") + " · ") + (x.optString("max").isEmpty() ? "" : "limite " + x.optString("max") + " km/h · ") + String.format(Locale.ITALY, "%.1f km da casa", d);
                add(place("📍 " + street, sub, "", x, 0xFFFF9F1C));
            }
            return;
        }
        JSONArray l = s.optJSONArray("list");
        if (l == null || l.length() == 0) content.addView(empty("Nessuna notizia di controlli negli ultimi giorni"));
        for (int i = 0; l != null && i < l.length(); i++) {
            JSONObject it = l.optJSONObject(i);
            String sub = it.optString("src") + " · " + f.format(new Date(it.optLong("at"))) + (it.optString("street").isEmpty() ? "" : " · " + it.optString("street"));
            LinearLayout row = place("📸 " + it.optString("title"), sub, "", it.has("lat") ? it : null, 0xFFFFD23F);
            final String link = it.optString("link");
            onFocus(row, () -> qr(link, "📱 Leggi sul telefono", "Inquadra per aprire l'articolo con l'elenco completo delle vie."));
            add(row);
        }
        content.addView(Ui.text(a, s.optString("note"), 11, Ui.FAINT));
    }

    /** Riga con anteprima della mappa a sinistra (se c'è la posizione), titolo e dettagli. */
    private LinearLayout place(String title, String sub, String badge, JSONObject geo, int color) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(8), dp(6), dp(12), dp(6));
        Ui.focusable(r, 10, Ui.SURFACE);
        if (geo != null && geo.has("lat") && !geo.isNull("lat")) {
            MapThumb m = new MapThumb(a, geo.optDouble("lat"), geo.optDouble("lon"), color);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(150), dp(84));
            lp.setMargins(0, 0, dp(10), 0);
            r.addView(m, lp);
            final double la = geo.optDouble("lat"), lo = geo.optDouble("lon");
            onFocus(r, () -> qr("https://www.google.com/maps/search/?api=1&query=" + la + "," + lo, "🧭 " + title.replaceAll("^\\S+ ", ""), "Inquadra per vedere il punto esatto su Maps."));
        }
        LinearLayout t = Ui.col(a);
        t.addView(Ui.lines(Ui.bold(a, title, 14, Ui.TEXT), 2));
        t.addView(Ui.lines(Ui.text(a, sub, 11, Ui.MUTED), 2));
        r.addView(t, Ui.weightW(1));
        if (!badge.isEmpty()) r.addView(Ui.badge(a, badge, 0xFF5B2C2C, 0xFFFFB4A9));
        return r;
    }

    // ---------- numeri utili ----------
    private void numbers() {
        JSONArray n = data.optJSONArray("numbers");
        for (int i = 0; n != null && i < n.length(); i++) {
            JSONObject x = n.optJSONObject(i);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(12), dp(7), dp(12), dp(7));
            Ui.focusable(r, 10, Ui.SURFACE);
            LinearLayout t = Ui.col(a);
            t.addView(Ui.oneLine(Ui.bold(a, x.optString("name"), 14, Ui.TEXT)));
            if (!x.optString("note").isEmpty()) t.addView(Ui.oneLine(Ui.text(a, x.optString("note"), 11, Ui.MUTED)));
            r.addView(t, Ui.weightW(1));
            String tel = x.optString("tel");
            r.addView(Ui.bold(a, pretty(tel), 17, Ui.ACCENT));
            onFocus(r, () -> qr("tel:" + tel, "📞 " + x.optString("name"), "Inquadra col telefono per chiamare " + pretty(tel) + "."));
            if (i == 0) qr("tel:" + tel, "📞 " + x.optString("name"), "Inquadra col telefono per chiamare.");
            add(r);
        }
    }

    private static String pretty(String t) {
        if (t.startsWith("800") && t.length() == 9) return t.substring(0, 3) + " " + t.substring(3, 6) + " " + t.substring(6);
        if (t.startsWith("045") && t.length() > 6) return "045 " + t.substring(3);
        return t;
    }
}
