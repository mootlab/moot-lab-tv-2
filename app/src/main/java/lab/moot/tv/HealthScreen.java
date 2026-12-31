package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Salute (dentro Corsa): stato del giorno, HRV, battiti, sonno, recupero e consigli calcolati dal Worker sui dati Garmin.
 * Solo versione nostra: /api/health non esiste nella versione genitori.
 */
public class HealthScreen extends Screen {

    private LinearLayout left, right;
    private long loadedAt;
    private View first;
    private JSONObject last;
    private String detail;

    private final String who;
    public HealthScreen(MainActivity a) { this(a, "cri"); }
    public HealthScreen(MainActivity a, String who) { super(a); this.who = who; }
    private boolean g() { return "giulia".equals(who); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackground(Ui.page());
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(g() ? "💜 Salute di Giulia" : "Salute", "HRV · battiti · sonno · stress · movimento (dati Garmin)", g() ? 0xFFB57EDC : Ui.RED));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView sl = new ScrollView(a);
        sl.setFocusable(false);
        left = Ui.col(a);
        sl.addView(left);
        cols.addView(sl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 14, 1));
        ScrollView sr = new ScrollView(a);
        sr.setFocusable(false);
        right = Ui.col(a);
        sr.addView(right);
        cols.addView(sr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Carico i dati di salute…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api(g() ? "/api/health?who=giulia" : "/api/health", 10 * 60_000, (o, saved) -> {
            setUpdated(saved, o != null);
            last = o;
            if (detail != null) showDetail(detail); else render(o);
        });
    }

    private static String num(JSONObject o, String k, String unit) {
        if (o == null || o.isNull(k) || !o.has(k)) return "–";
        double v = o.optDouble(k);
        return (v == Math.rint(v) ? String.valueOf((long) v) : String.format(java.util.Locale.ITALY, "%.1f", v)) + unit;
    }

    private LinearLayout kpi(String k, String v, String sub, int col) { return kpi(k, v, sub, col, null); }

    private static int rateColor(JSONObject r) {
        String c = r != null ? r.optString("cls") : "";
        return "ok".equals(c) ? Ui.GREEN : "warn".equals(c) ? Ui.YELLOW : "bad".equals(c) ? Ui.RED : Ui.MUTED;
    }

    /** riquadro di una misura: valore di oggi, pagella e media 7 giorni; cliccabile per il dettaglio */
    private LinearLayout mk(String key, String label) {
        JSONObject m = last != null && last.optJSONObject("metrics") != null ? last.optJSONObject("metrics").optJSONObject(key) : null;
        if (m == null) return kpi(label, "–", "", Ui.TEXT);
        JSONObject r = m.optJSONObject("rateToday"), r7 = m.optJSONObject("rate7");
        return kpi(label + " ›", num(m, "today", " " + m.optString("unit")), (r != null ? r.optString("lbl") : "") + " · media 7 gg " + num(m, "avg7", "") + " (" + (r7 != null ? r7.optString("lbl") : "") + ")", rateColor(r), key);
    }

    private LinearLayout kpi(String k, String v, String sub, int col, String key) {
        LinearLayout c = Ui.panel(a);
        if (key != null) { Ui.focusable(c, 12, Ui.SURFACE); c.setOnClickListener(x -> showDetail(key)); }
        c.setPadding(dp(12), dp(8), dp(12), dp(8));
        c.addView(Ui.oneLine(Ui.text(a, k, 11, Ui.MUTED)));
        c.addView(Ui.oneLine(Ui.bold(a, v, 20, col)));
        if (sub != null && !sub.isEmpty()) c.addView(Ui.lines(Ui.text(a, sub, 10, Ui.MUTED), 2));
        return c;
    }

    private void row(LinearLayout into, View... v) {
        LinearLayout r = Ui.row(a);
        for (int i = 0; i < v.length; i++) {
            if (i > 0) r.addView(Ui.space(a, 8, 1));
            r.addView(v[i], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        into.addView(r);
        into.addView(Ui.space(a, 1, 8));
    }

    private void showDetail(String key) {
        JSONObject m = last != null && last.optJSONObject("metrics") != null ? last.optJSONObject("metrics").optJSONObject(key) : null;
        if (m == null) return;
        detail = key;
        left.removeAllViews();
        right.removeAllViews();
        android.widget.TextView back = Ui.chip(a, "‹ Torna alla salute", x -> { detail = null; render(last); });
        first = back;
        left.addView(back);
        left.addView(Ui.space(a, 1, 8));
        left.addView(Ui.bold(a, "🔎 " + m.optString("name"), 22, Ui.TEXT));
        String u = " " + m.optString("unit");
        JSONObject rT = m.optJSONObject("rateToday"), r7 = m.optJSONObject("rate7"), r30 = m.optJSONObject("rate30");
        row(left, kpi("Oggi", num(m, "today", u), rT != null ? rT.optString("lbl") : "", rateColor(rT)),
            kpi("Media 7 giorni", num(m, "avg7", u), r7 != null ? r7.optString("lbl") : "", rateColor(r7)),
            kpi("Media 30 giorni", num(m, "avg30", u), r30 != null ? r30.optString("lbl") : "", rateColor(r30)),
            kpi("Media 3 mesi", num(m, "avg90", u), m.optInt("days") + " giorni di dati", Ui.TEXT));
        JSONArray mn = m.optJSONArray("min30"), mx = m.optJSONArray("max30");
        boolean up = "up".equals(m.optString("better"));
        String tr = m.isNull("trend") ? "–" : (m.optDouble("trend") > 0 ? "+" : "") + num(m, "trend", "");
        row(left, kpi("Tendenza", tr, m.isNull("improving") ? "" : m.optBoolean("improving") ? "migliora rispetto alla settimana scorsa" : "peggiora rispetto alla settimana scorsa", m.isNull("improving") ? Ui.TEXT : m.optBoolean("improving") ? Ui.GREEN : Ui.RED),
            kpi(up ? "Migliore del mese" : "Peggiore del mese", mx != null ? mx.optString(1) + u : "–", mx != null ? SchoolScreen.it(mx.optString(0)) : "", Ui.TEXT),
            kpi(up ? "Peggiore del mese" : "Migliore del mese", mn != null ? mn.optString(1) + u : "–", mn != null ? SchoolScreen.it(mn.optString(0)) : "", Ui.TEXT));
        JSONArray s = m.optJSONArray("series");
        if (s != null && s.length() > 1) {
            double[] v = new double[s.length()];
            String[] l = new String[s.length()];
            for (int i = 0; i < s.length(); i++) {
                JSONArray x = s.optJSONArray(i);
                v[i] = x.optDouble(1, 0);
                l[i] = i % 5 == 0 ? SchoolScreen.it(x.optString(0)) : "";
            }
            left.addView(SportViews.section(a, "Ultimi 30 giorni"));
            left.addView(new Bars(a).set(v, l, Ui.ACCENT), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(140)));
        }
        right.addView(SportViews.section(a, "Cosa significa"));
        right.addView(Ui.text(a, m.optString("what"), 12, Ui.TEXT));
        right.addView(SportViews.section(a, "Come migliorare"));
        JSONArray how = m.optJSONArray("how");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; how != null && i < how.length(); i++) sb.append("•  ").append(how.optString(i)).append("\n");
        right.addView(Ui.text(a, sb.toString(), 12, Ui.TEXT));
        JSONArray src = m.optJSONArray("src");
        StringBuilder fs = new StringBuilder("Fonti: ");
        for (int i = 0; src != null && i < src.length(); i++) fs.append(i > 0 ? " · " : "").append(src.optJSONObject(i).optString("name"));
        right.addView(Ui.text(a, fs.toString(), 10, Ui.MUTED));
    }

    private void chart(LinearLayout into, String title, JSONArray s, String key, int color) {
        if (s == null || s.length() < 2) return;
        int n = s.length();
        double[] v = new double[n];
        String[] l = new String[n];
        for (int i = 0; i < n; i++) {
            JSONObject x = s.optJSONObject(i);
            v[i] = x.optDouble(key, 0);
            if (Double.isNaN(v[i])) v[i] = 0;
            String d = x.optString("d");
            l[i] = i % 5 == 0 && d.length() == 10 ? d.substring(8) + "/" + d.substring(5, 7) : "";
        }
        into.addView(SportViews.section(a, title));
        Bars b = new Bars(a).set(v, l, color).noValues();
        into.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(90)));
        into.addView(Ui.space(a, 1, 8));
    }

    private void render(JSONObject h) {
        detail = null;
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        if (h == null) { left.addView(empty("Dati non disponibili")); return; }
        if (h.optBoolean("empty")) {
            left.addView(empty(g() ? "Aspetto i primi dati dal Garmin di Giulia: arrivano al prossimo aggiornamento automatico." : "Garmin non ancora collegato: servono i secrets GARMIN_EMAIL e GARMIN_PASSWORD su GitHub. Istruzioni sul pannello PC → ❤️ Salute."));
            return;
        }
        JSONObject v = h.optJSONObject("verdict"), hrv = h.optJSONObject("hrv"), rhr = h.optJSONObject("rhr"), sl = h.optJSONObject("sleep"), st = h.optJSONObject("stress"), act = h.optJSONObject("act");
        String lv = v != null ? v.optString("level") : "";
        int vc = "ok".equals(lv) ? Ui.GREEN : "warn".equals(lv) ? Ui.YELLOW : Ui.RED;

        LinearLayout top = Ui.panel(a);
        top.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(top, 14, Ui.SURFACE);
        first = top;
        top.setOnClickListener(x -> showDetail("ready"));
        top.addView(Ui.bold(a, (v != null ? v.optString("title") : "") + "  ›", 24, vc));
        top.addView(Ui.text(a, v != null ? v.optString("text") : "", 14, Ui.TEXT));
        JSONArray why = v != null ? v.optJSONArray("why") : null;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; why != null && i < why.length(); i++) sb.append(i > 0 ? "  ·  " : "").append(why.optString(i));
        if (sb.length() > 0) top.addView(Ui.text(a, sb.toString(), 11, Ui.MUTED));
        JSONObject sc = h.optJSONObject("score");
        top.addView(Ui.text(a, "Forma: " + h.optString("form") + (sc != null && sc.has("today") && !sc.isNull("today") ? "   ·   Punteggio salute " + sc.optInt("today") + "/100 (media 7 gg " + sc.optInt("avg7") + ")" : ""), 12, Ui.ACCENT));
        left.addView(top);
        left.addView(Ui.space(a, 1, 10));

        row(left, mk("hrv", "HRV stanotte"), mk("rhr", "Battiti a riposo"), mk("sleep", "Sonno"), mk("ready", "Prontezza"));
        row(left, mk("bb", "Body Battery"), mk("stress", "Stress"), mk("active", "Minuti attivi 7 gg"), mk("steps", "Passi"), mk("weight", "Peso"));
        LinearLayout sp = Ui.row(a);
        sp.addView(Ui.chip(a, "🏅 Profilo atleta", x -> a.open(new CoachScreen(a, who))));
        sp.addView(Ui.space(a, 8, 1));
        if (!g()) {
            sp.addView(Ui.chip(a, "🧠 Il coach", x -> a.open(new CoachHubScreen(a))));
            sp.addView(Ui.space(a, 8, 1));
            sp.addView(Ui.chip(a, "🏃 Corsa", x -> a.open(new RunScreen(a))));
            sp.addView(Ui.space(a, 8, 1));
            sp.addView(Ui.chip(a, "🚴 Bici", x -> a.open(new BikeScreen(a))));
            sp.addView(Ui.space(a, 8, 1));
            sp.addView(Ui.chip(a, "💜 Salute Giulia", x -> a.open(new HealthScreen(a, "giulia"))));
        } else sp.addView(Ui.chip(a, "❤️ Salute Cri", x -> a.open(new HealthScreen(a, "cri"))));
        sp.addView(Ui.space(a, 12, 1));
        sp.addView(Ui.text(a, "Tocca un riquadro con › per giorno, settimana, mese e 3 mesi", 11, Ui.MUTED));
        left.addView(sp);
        left.addView(Ui.space(a, 1, 10));

        // 🛏 stasera a letto: in base al turno di domani
        JSONObject slp = h.optJSONObject("sleepPlan");
        if (slp != null) {
            LinearLayout slpP = Ui.panel(a);
            slpP.addView(Ui.bold(a, "🛏 " + slp.optString("title", "Stasera luce spenta entro le " + slp.optString("bed")), 16, Ui.ACCENT));
            slpP.addView(Ui.lines(Ui.text(a, slp.optString("text"), 13, Ui.TEXT), 4));
            left.addView(slpP);
            left.addView(Ui.space(a, 1, 10));
        }
        // 🌙 la notte: risvegli, battito, ora di letto e (per Giulia) il diario
        JSONObject n = h.optJSONObject("night");
        if (n != null) {
            LinearLayout np = Ui.panel(a);
            np.addView(Ui.bold(a, "🌙 La notte", 16, Ui.ACCENT));
            int aw = n.optInt("awake");
            np.addView(Ui.text(a, (n.isNull("hours") ? "" : String.valueOf(n.optDouble("hours")).replace(".", ",") + " ore · ") + (aw == 0 ? "nessun risveglio" : aw == 1 ? "1 risveglio" : aw + " risvegli")
                + (n.optInt("early") > 0 ? " (" + n.optInt("early") + " nelle prime 3 ore)" : "") + " · a letto " + n.optString("bed", "–") + " → " + n.optString("wake", "–"), 14, Ui.TEXT));
            if (n.has("hrPeak")) np.addView(Ui.text(a, "Battito in media " + n.optInt("hrAvg") + " · picco " + n.optInt("hrPeak") + " alle " + n.optString("hrPeakAt"), 12, Ui.MUTED));
            if (!n.optString("tip").isEmpty()) np.addView(Ui.lines(Ui.text(a, n.optString("tip"), 13, Ui.TEXT), 3));
            JSONObject dia = n.optJSONObject("diary");
            if (dia != null && !dia.optString("text").isEmpty()) np.addView(Ui.lines(Ui.text(a, "📓 " + dia.optString("text"), 12, Ui.ACCENT), 3));
            left.addView(np);
            left.addView(Ui.space(a, 1, 10));
        }

        JSONObject rec = h.optJSONObject("recovery");
        if (rec != null) {
            LinearLayout r = Ui.panel(a);
            r.setPadding(dp(14), dp(10), dp(14), dp(10));
            r.addView(Ui.bold(a, "🩹  Recupero · giorno " + rec.optInt("days") + (rec.has("pct") && !rec.isNull("pct") ? "  ·  HRV al " + rec.optInt("pct") + "% di prima" : ""), 15, Ui.TEXT));
            r.addView(Ui.text(a, rec.optString("verdict"), 13, Ui.ACCENT));
            r.addView(Ui.text(a, rec.optString("phase"), 11, Ui.MUTED));
            left.addView(r);
            left.addView(Ui.space(a, 1, 10));
        }

        JSONArray s = h.optJSONArray("series");
        chart(left, "💓 HRV notturna (ms)", s, "hrv", Ui.GREEN);
        chart(left, "❤️ Battiti a riposo", s, "rhr", Ui.RED);
        chart(left, "😴 Ore di sonno", s, "sleep", Ui.BLUE);
        chart(left, "🔋 Body Battery massimo", s, "bb", Ui.ORANGE);

        JSONArray plan = h.optJSONArray("plan");
        if (plan != null) {
            right.addView(SportViews.section(a, "📋 Il piano di oggi"));
            LinearLayout pb = Ui.panel(a);
            pb.setPadding(dp(12), dp(8), dp(12), dp(8));
            for (int i = 0; i < plan.length(); i++) {
                JSONObject x = plan.optJSONObject(i);
                pb.addView(Ui.text(a, x.optString("icon") + "  " + x.optString("k") + ": " + x.optString("v"), 12, Ui.TEXT));
            }
            right.addView(pb);
            right.addView(Ui.space(a, 1, 8));
        }
        JSONArray rep = h.optJSONArray("report");
        if (rep != null && rep.length() > 0) {
            right.addView(SportViews.section(a, "📊 Settimana contro la scorsa"));
            StringBuilder rb = new StringBuilder();
            for (int i = 0; i < rep.length(); i++) {
                JSONObject x = rep.optJSONObject(i);
                String arrow = x.isNull("good") || !x.has("good") ? "" : x.optBoolean("good") ? " ▲" : " ▼";
                rb.append(x.optString("label")).append(": ").append(num(x, "now", " " + x.optString("unit"))).append(arrow).append(i < rep.length() - 1 ? "\n" : "");
            }
            LinearLayout rp = Ui.panel(a);
            rp.setPadding(dp(12), dp(8), dp(12), dp(8));
            rp.addView(Ui.text(a, rb.toString(), 12, Ui.TEXT));
            right.addView(rp);
            right.addView(Ui.space(a, 1, 8));
        }
        JSONObject y = h.optJSONObject("history");
        if (y != null) {
            right.addView(SportViews.section(a, "📈 Il tuo anno"));
            StringBuilder yb = new StringBuilder();
            JSONObject yr = y.optJSONObject("rhr"), yv = y.optJSONObject("vo2"), ys = y.optJSONObject("sleep"), yw = y.optJSONObject("weight"), ya = y.optJSONObject("activity");
            if (yr != null && yr.optJSONArray("best") != null) yb.append("❤️ Riposo: adesso ").append(yr.optJSONArray("now") != null ? yr.optJSONArray("now").optInt(1) : 0).append(" bpm · il migliore ").append(yr.optJSONArray("best").optInt(1)).append(" (").append(SchoolScreen.it(yr.optJSONArray("best").optString(0))).append(") · estate ").append(num(yr, "summer", "")).append("\n");
            if (yv != null && yv.optJSONArray("now") != null) yb.append("🫁 VO2max: ").append(yv.optJSONArray("now").optString(1)).append(" · gennaio ").append(yv.optJSONArray("first").optString(1)).append(" · picco ").append(yv.optJSONArray("peak").optString(1)).append("\n");
            if (yw != null) yb.append("⚖️ Peso: ").append(yw.optJSONObject("now").optString("kg")).append(" kg · febbraio ").append(yw.optJSONObject("first").optString("kg")).append(" kg\n");
            if (ys != null) yb.append("😴 Sonno medio: ").append(num(ys, "avgH", " h")).append(" · punteggio ").append(ys.optInt("avgScore")).append(" · a letto ").append(ys.optString("bed")).append("\n");
            if (ya != null) yb.append("🏃 Attività nell'anno: ").append(ya.optInt("total")).append(" (").append(ya.optInt("runs")).append(" corse)");
            LinearLayout yp = Ui.panel(a);
            yp.setPadding(dp(12), dp(8), dp(12), dp(8));
            yp.addView(Ui.text(a, yb.toString(), 12, Ui.TEXT));
            right.addView(yp);
            right.addView(Ui.space(a, 1, 8));
        }
        right.addView(SportViews.section(a, "💡 Consigli"));
        JSONArray tips = h.optJSONArray("tips");
        for (int i = 0; tips != null && i < tips.length(); i++) {
            JSONObject t = tips.optJSONObject(i);
            LinearLayout c = Ui.panel(a);
            c.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(c, 12, Ui.SURFACE);
            c.addView(Ui.bold(a, t.optString("icon") + "  " + t.optString("title"), 14, Ui.TEXT));
            c.addView(Ui.text(a, t.optString("text"), 11, Ui.MUTED));
            right.addView(c);
            right.addView(Ui.space(a, 1, 6));
        }
        right.addView(Ui.text(a, "\nIndicazioni generali sui tuoi dati, non una visita medica. Fonti e grafici completi sul pannello PC → ❤️ Salute.", 10, Ui.MUTED));
    }
}
