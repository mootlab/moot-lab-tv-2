package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** 🔎 Un'attività completa, con i colori della plancia: numeri, percorso, analisi, zone, giri e grafici (/api/run). */
public class RunOpenScreen extends Screen {
    private final String id, who;
    private LinearLayout body;
    private View first;
    private boolean loaded;

    public RunOpenScreen(MainActivity a, String id, String who) { super(a); this.id = id; this.who = who; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🔎 La tua attività", "Numeri, percorso e grafici", 0xFF5AA9FF));
        ScrollView sc = new ScrollView(a);
        sc.setFocusable(false);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        if (loaded) return;
        Backend.api("/api/run?id=" + id + ("giulia".equals(who) ? "&who=giulia" : ""), 10 * 60_000, (o, saved) -> { setUpdated(saved, o != null); if (o != null) loaded = true; paint(o); });
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        body.addView(v, lp);
    }
    private LinearLayout tile(LinearLayout row, float w) {
        LinearLayout p = Ui.col(a);
        p.setPadding(dp(14), dp(11), dp(14), dp(11));
        Ui.focusable(p, 14, Ui.SURFACE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w);
        if (row.getChildCount() > 0) lp.setMargins(dp(10), 0, 0, 0);
        row.addView(p, lp);
        if (first == null) first = p;
        return p;
    }
    private static String n(double v, int d) { return String.format(Locale.ITALY, "%." + d + "f", v); }

    private void paint(JSONObject r) {
        body.removeAllViews();
        first = null;
        if (r == null || r.optBoolean("empty") || !r.has("id")) { body.addView(empty("Dati non disponibili ora")); return; }
        JSONObject u = r.optJSONObject("usual");
        if (u == null) u = new JSONObject();
        LinearLayout hero = Ui.row(a);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(22), dp(14), dp(22), dp(14));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{0xFF2447B8, 0xFF16306F, 0xFF0E1A35});
        bg.setCornerRadius(dp(20));
        hero.setBackground(bg);
        LinearLayout ht = Ui.col(a);
        String d = r.optString("d");
        ht.addView(Ui.oneLine(Ui.bold(a, r.optString("icon") + " " + r.optString("name"), 26, 0xFFFFFFFF)));
        ht.addView(Ui.text(a, r.optString("type") + " · " + (d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : d) + " alle " + r.optString("h"), 14, 0xFF9FB9EA));
        java.util.List<String[]> K = new java.util.ArrayList<>();
        if (!r.isNull("km")) K.add(new String[]{"Distanza", n(r.optDouble("km"), 2) + " km", ""});
        K.add(new String[]{"Tempo", r.optInt("min") + " min", ""});
        if (!r.isNull("pace")) K.add(new String[]{"Passo", r.optString("pace") + "/km", u.isNull("pace") ? "" : "di solito " + ChartView.fmt(u.optDouble("pace"), true, 0)});
        if (!r.isNull("kmh")) K.add(new String[]{"Velocità", n(r.optDouble("kmh"), 1) + " km/h", u.isNull("kmh") ? "" : "di solito " + n(u.optDouble("kmh"), 1)});
        if (!r.isNull("hr")) K.add(new String[]{"Battiti", r.optInt("hr") + " bpm", "massimo " + r.optInt("hrMax")});
        if (r.optInt("up") > 0) K.add(new String[]{"Salita", r.optInt("up") + " m", ""});
        if (!r.isNull("cad")) K.add(new String[]{"Cadenza", String.valueOf(r.optInt("cad")), u.isNull("cad") ? "" : "di solito " + u.optInt("cad")});
        if (!r.isNull("kcal")) K.add(new String[]{"Calorie", String.valueOf(r.optInt("kcal")), ""});
        JSONObject w = r.optJSONObject("weather"), g = r.optJSONObject("gear");
        if (w != null) K.add(new String[]{"Meteo", w.optInt("t") + "°", w.isNull("hum") ? "" : "umidità " + w.optInt("hum") + "%"});
        LinearLayout kp = Ui.row(a);
        kp.setPadding(0, dp(10), 0, 0);
        for (String[] k : K) {
            LinearLayout c = Ui.col(a);
            c.addView(Ui.oneLine(Ui.text(a, k[0], 12, 0xFF9FB9EA)));
            c.addView(Ui.oneLine(Ui.bold(a, k[1], 18, 0xFFFFFFFF)));
            c.addView(Ui.oneLine(Ui.text(a, k[2], 11, 0xFFFFE08A)));
            kp.addView(c, Ui.weightW(1));
        }
        ht.addView(kp);
        if (g != null && !g.optString("name").isEmpty()) ht.addView(Ui.oneLine(Ui.text(a, "Con: " + g.optString("name"), 12, 0xFF9FB9EA)));
        hero.addView(ht, Ui.weightW(1));
        add(hero);

        LinearLayout mid = Ui.row(a);
        mid.setGravity(Gravity.TOP);
        JSONArray P = r.optJSONArray("path"), good = r.optJSONArray("good"), fix = r.optJSONArray("fix"), z = r.optJSONArray("z"), zm = r.optJSONArray("zmin"), laps = r.optJSONArray("laps");
        if (P != null && P.length() > 4) {
            LinearLayout p = tile(mid, 1);
            p.addView(Ui.bold(a, "🗺 Il percorso", 15, 0xFF7CC0FF));
            p.addView(new RouteView(a).path(P, 0xFF7CC0FF), new LinearLayout.LayoutParams(-1, dp(200)));
        }
        boolean any = good != null && good.length() > 0 || fix != null && fix.length() > 0;
        if (any || z != null) {
            LinearLayout p = tile(mid, 1.2f);
            for (int i = 0; good != null && i < good.length(); i++) p.addView(Ui.lines(Ui.text(a, "👍 " + good.optString(i), 15, 0xFF8FE3BE), 3));
            for (int i = 0; fix != null && i < fix.length(); i++) p.addView(Ui.lines(Ui.text(a, "👉 " + fix.optString(i), 15, 0xFFFFC27A), 3));
            if (z != null) {
                int[] zc = {0xFF8FA3B8, 0xFF7CC0FF, 0xFF3DDC97, 0xFFFF9F45, 0xFFFF5D6C};
                android.widget.TextView zt = Ui.bold(a, "Zone di battito", 14, Ui.TEXT);
                zt.setPadding(0, dp(8), 0, dp(4));
                p.addView(zt);
                for (int i = 0; i < z.length() && i < 5; i++) if (z.optInt(i) > 0) p.addView(Ui.text(a, "■ Zona " + (i + 1) + ":  " + z.optInt(i) + "%  ·  " + (zm == null ? 0 : zm.optInt(i)) + " min", 14, zc[i]));
            }
        }
        if (laps != null && laps.length() > 1) {
            LinearLayout p = tile(mid, 0.9f);
            p.addView(Ui.bold(a, "Giro per giro", 15, 0xFF7CC0FF));
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < laps.length(); i++) {
                JSONObject l = laps.optJSONObject(i);
                String s = (i + 1) + ".  " + n(l.optDouble("km"), 2) + " km   " + ("bike".equals(r.optString("f")) ? n(l.optDouble("kmh"), 1) + " km/h" : l.optString("pace")) + (l.isNull("hr") ? "" : "   ❤ " + l.optInt("hr"));
                if (i < 9) p.addView(Ui.oneLine(Ui.text(a, s, 14, Ui.TEXT)));
                all.append(i > 0 ? "\n" : "").append(s);
            }
            if (laps.length() > 9) p.addView(Ui.text(a, "Premi OK per vederli tutti", 12, Ui.MUTED));
            p.setOnClickListener(v -> a.open(new BigTextScreen(a, "Giro per giro", "", new String[][]{{"", all.toString()}}, null)));
        }
        if (mid.getChildCount() > 0) add(mid);

        JSONObject c = r.optJSONObject("chart");
        if (c == null) { body.addView(Ui.text(a, "I grafici di questa attività arrivano nelle prossime ore: li scarico da Garmin pochi alla volta.", 15, Ui.MUTED)); }
        else {
            String[][] S = {{"pace", "🏃 Passo (in alto = più veloce)", "FF7CC0FF", "/km", "0"}, {"kmh", "🚴 Velocità", "FF7CC0FF", "km/h", "1"}, {"hr", "❤️ Battiti", "FFFF6B7A", "bpm", "0"}, {"alt", "⛰ Quota", "FF3DDC97", "m", "0"}, {"cad", "👣 Cadenza", "FFFF9F45", "al minuto", "0"}, {"gct", "🦶 Contatto col suolo", "FF4FD6C8", "ms", "0"}, {"vo", "↕️ Oscillazione", "FFB79CFF", "cm", "1"}, {"pow", "⚡ Potenza", "FFFFD43B", "W", "0"}, {"resp", "🫁 Respiri", "FF9AD0FF", "al minuto", "0"}, {"bb", "🔋 Energia (Body Battery)", "FF3DDC97", "", "0"}};
            JSONArray km = c.optJSONArray("km");
            LinearLayout row = null;
            for (String[] s : S) {
                JSONArray j = c.optJSONArray(s[0]);
                if (j == null) continue;
                double[] v = new double[j.length()], q;
                int k = 0; double sm = 0;
                for (int i = 0; i < v.length; i++) { v[i] = j.isNull(i) ? Double.NaN : j.optDouble(i); if (!Double.isNaN(v[i])) { k++; sm += v[i]; } }
                if (k < 4) continue;
                q = new double[k];
                int m = 0;
                for (double y : v) if (!Double.isNaN(y)) q[m++] = y;
                java.util.Arrays.sort(q);
                double lo = q[(int) (k * 0.02)], hi = q[Math.max(0, (int) Math.ceil(k * 0.98) - 1)], ref = u.isNull(s[0]) ? Double.NaN : u.optDouble(s[0]);
                String[] x = new String[v.length];
                for (int i = 0; i < v.length; i++) { if (!Double.isNaN(v[i])) v[i] = Math.max(lo, Math.min(hi, v[i])); x[i] = km == null || km.isNull(i) ? "" : n(km.optDouble(i), 1); }
                boolean pc = "pace".equals(s[0]);
                int dec = Integer.parseInt(s[4]);
                if (row == null || row.getChildCount() == 2) { row = Ui.row(a); add(row); }
                LinearLayout p = tile(row, 1);
                p.addView(Ui.oneLine(Ui.bold(a, s[1], 15, Ui.TEXT)));
                p.addView(Ui.oneLine(Ui.text(a, "media " + ChartView.fmt(sm / k, pc, dec) + " " + s[3] + " · da " + ChartView.fmt(lo, pc, dec) + " a " + ChartView.fmt(hi, pc, dec) + (Double.isNaN(ref) ? "" : " · di solito " + ChartView.fmt(ref, pc, dec)), 13, 0xFFFFE08A)));
                p.addView(new ChartView(a).data(v, x, (int) Long.parseLong(s[2], 16)).avg(ref).style(pc, pc, dec), new LinearLayout.LayoutParams(-1, dp(150)));
            }
            if (row != null && row.getChildCount() == 1) row.addView(Ui.space(a, 1, 1), new LinearLayout.LayoutParams(0, 1, 1));
        }
        if (first != null) first.post(first::requestFocus);
    }
}
