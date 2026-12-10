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

    public HealthScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Salute", "HRV · battiti · sonno · stress · recupero (dati Garmin)", Ui.RED));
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
        Backend.api("/api/health", 10 * 60_000, (o, saved) -> {
            setUpdated(saved, o != null);
            render(o);
        });
    }

    private static String num(JSONObject o, String k, String unit) {
        if (o == null || o.isNull(k) || !o.has(k)) return "–";
        double v = o.optDouble(k);
        return (v == Math.rint(v) ? String.valueOf((long) v) : String.format(java.util.Locale.ITALY, "%.1f", v)) + unit;
    }

    private LinearLayout kpi(String k, String v, String sub, int col) {
        LinearLayout c = Ui.panel(a);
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
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        if (h == null) { left.addView(empty("Dati non disponibili")); return; }
        if (h.optBoolean("empty")) {
            left.addView(empty("Garmin non ancora collegato: servono i secrets GARMIN_EMAIL e GARMIN_PASSWORD su GitHub. Istruzioni sul pannello PC → ❤️ Salute."));
            return;
        }
        JSONObject v = h.optJSONObject("verdict"), hrv = h.optJSONObject("hrv"), rhr = h.optJSONObject("rhr"), sl = h.optJSONObject("sleep"), st = h.optJSONObject("stress"), act = h.optJSONObject("act");
        String lv = v != null ? v.optString("level") : "";
        int vc = "ok".equals(lv) ? Ui.GREEN : "warn".equals(lv) ? Ui.YELLOW : Ui.RED;

        LinearLayout top = Ui.panel(a);
        top.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(top, 14, Ui.SURFACE);
        first = top;
        top.addView(Ui.bold(a, v != null ? v.optString("title") : "", 24, vc));
        top.addView(Ui.text(a, v != null ? v.optString("text") : "", 14, Ui.TEXT));
        JSONArray why = v != null ? v.optJSONArray("why") : null;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; why != null && i < why.length(); i++) sb.append(i > 0 ? "  ·  " : "").append(why.optString(i));
        if (sb.length() > 0) top.addView(Ui.text(a, sb.toString(), 11, Ui.MUTED));
        JSONObject sc = h.optJSONObject("score");
        top.addView(Ui.text(a, "Forma: " + h.optString("form") + (sc != null && sc.has("today") && !sc.isNull("today") ? "   ·   Punteggio salute " + sc.optInt("today") + "/100 (media 7 gg " + sc.optInt("avg7") + ")" : ""), 12, Ui.ACCENT));
        left.addView(top);
        left.addView(Ui.space(a, 1, 10));

        row(left,
            kpi("HRV stanotte", num(hrv, "last", " ms"), (hrv != null ? hrv.optString("statusIt") : "") + " · 7 gg " + num(hrv, "avg7", ""), hrv != null && "BALANCED".equals(hrv.optString("status")) ? Ui.GREEN : Ui.YELLOW),
            kpi("Battiti a riposo", num(rhr, "last", " bpm"), "30 gg " + num(rhr, "avg30", "") + " · " + (rhr != null ? rhr.optString("cls") : ""), Ui.TEXT),
            kpi("Sonno", num(sl, "last", " h"), "punteggio " + num(sl, "lastScore", "") + " · a letto " + (sl != null ? sl.optString("bed") : ""), sl != null && sl.optDouble("last", 8) < 7 ? Ui.YELLOW : Ui.GREEN));
        row(left,
            kpi("Body Battery", num(st, "bb", "/100"), "massimo di oggi", Ui.TEXT),
            kpi("Stress", num(st, "avg7", "/100"), "media 7 giorni", st != null && st.optInt("avg7") >= 45 ? Ui.YELLOW : Ui.TEXT),
            kpi("Minuti attivi", num(act, "weekMin", ""), (act != null ? act.optInt("whoPct") : 0) + "% dei 150 OMS a settimana", act != null && act.optInt("weekMin") >= 150 ? Ui.GREEN : Ui.YELLOW));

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
