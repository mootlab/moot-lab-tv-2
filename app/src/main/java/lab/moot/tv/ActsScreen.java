package lab.moot.tv;

import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 📋 Le ultime 2 attività Garmin complete: dati, grafici e un QR per copiare tutto il testo dal telefono (per il coach). */
public class ActsScreen extends Screen {

    private static final int COL = 0xFFFC4C02;
    private LinearLayout body;
    private JSONArray list;
    private int sel = 0;
    private String who = "cri";
    private long loadedAt;
    private View first;

    public ActsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📋 Attività da copiare", "Ultima e penultima da Garmin, con tutti i dati: inquadra il QR col telefono e incolla al coach", COL));
        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico le attività…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 3 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        load();
    }

    private void load() {
        Backend.api("/api/acts?who=" + who, 2 * 60_000, (o, saved) -> {
            setUpdated(saved, o != null);
            list = o != null ? o.optJSONArray("list") : null;
            paint();
        });
    }

    private static double[] arr(JSONArray j) {
        if (j == null) return new double[0];
        java.util.ArrayList<Double> v = new java.util.ArrayList<>();
        for (int i = 0; i < j.length(); i++) if (!j.isNull(i)) v.add(j.optDouble(i));
        double[] r = new double[v.size()];
        for (int i = 0; i < r.length; i++) r[i] = v.get(i);
        return r;
    }

    private void paint() {
        body.removeAllViews();
        first = null;
        LinearLayout bar = Ui.row(a);
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject x = list.optJSONObject(i);
            final int k = i;
            String d = x.optString("start");
            View c = Ui.chip(a, (i == sel ? "● " : "") + (i == 0 ? "Ultima" : "Penultima") + " · " + (d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : "") + " " + x.optString("type"), v -> { sel = k; paint(); });
            bar.addView(c);
            bar.addView(Ui.space(a, 8, 1));
            if (first == null || i == sel) first = c;
        }
        bar.addView(Ui.chip(a, "cri".equals(who) ? "💜 di Giulia" : "⌚ le mie", v -> { who = "cri".equals(who) ? "giulia" : "cri"; sel = 0; load(); }));
        bar.addView(Ui.space(a, 8, 1));
        View now = Ui.chip(a, "🔄 Aggiorna Garmin adesso", v -> Backend.api("/api/garmin-now", 0, (o, s) -> a.toast(o != null ? o.optString("msg") : "Non riesco a contattare il server")));
        bar.addView(now);
        if (first == null) first = now;
        body.addView(bar);
        body.addView(Ui.space(a, 1, 10));
        if (list == null || list.length() == 0) { body.addView(empty("Le attività complete arrivano al prossimo aggiornamento di Garmin (entro un'ora), oppure premi 🔄")); if (first != null) first.post(first::requestFocus); return; }
        JSONObject x = list.optJSONObject(Math.min(sel, list.length() - 1));

        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        LinearLayout left = Ui.col(a);
        LinearLayout h = Ui.panel(a);
        h.addView(Ui.bold(a, x.optString("name"), 22, Ui.TEXT));
        h.addView(Ui.text(a, x.optString("type") + (x.optString("location").isEmpty() ? "" : " · 📍 " + x.optString("location")), 13, Ui.MUTED));
        LinearLayout k = Ui.row(a);
        String[][] kp = {
                {"Distanza", x.isNull("km") ? "—" : String.format(java.util.Locale.ITALY, "%.2f km", x.optDouble("km"))},
                {"Tempo", x.optString("time")}, {"Passo", x.optString("pace")},
                {"FC media", x.optInt("hr") > 0 ? x.optInt("hr") + " bpm" : "—"},
                {"Calorie", x.optInt("kcal") > 0 ? String.valueOf(x.optInt("kcal")) : "—"},
                {"D+", x.isNull("up") ? "—" : Math.round(x.optDouble("up")) + " m"}};
        for (String[] p : kp) {
            LinearLayout c = Ui.col(a);
            c.setPadding(0, dp(6), dp(22), 0);
            c.addView(Ui.text(a, p[0], 11, Ui.MUTED));
            c.addView(Ui.bold(a, p[1], 18, Ui.TEXT));
            k.addView(c);
        }
        h.addView(k);
        left.addView(h);
        left.addView(Ui.space(a, 1, 10));
        JSONObject ch = x.optJSONObject("chart");
        if (ch != null) {
            String[][] S = {{"pace", "Passo (in alto = più lento)", "FF4FA3FF"}, {"hr", "Frequenza cardiaca", "FFE74C3C"}, {"alt", "Quota", "FF2ECC71"}, {"cad", "Cadenza", "FFF39C12"}, {"vo", "Oscillazione verticale", "FF9B59B6"}, {"gct", "Contatto col suolo", "FF1ABC9C"}, {"pow", "Potenza", "FFE67E22"}};
            LinearLayout grid = Ui.col(a);
            LinearLayout r2 = null;
            int n = 0;
            for (String[] s : S) {
                double[] v = arr(ch.optJSONArray(s[0]));
                if (v.length < 3) continue;
                if (n % 2 == 0) { r2 = Ui.row(a); grid.addView(r2); }
                LinearLayout p = Ui.panel(a);
                boolean pc = s[0].equals("pace");
                int dec = s[0].equals("vo") ? 1 : 0;
                double[] q = v.clone();
                java.util.Arrays.sort(q);
                double lo = q[(int) (q.length * 0.02)], hi = q[Math.max(0, (int) Math.ceil(q.length * 0.98) - 1)], sm = 0;
                for (double z : v) sm += z;
                JSONObject us = x.optJSONObject("usual");
                double ref = us == null || us.isNull(s[0]) ? Double.NaN : us.optDouble(s[0]);
                String[] un = {"/km", "bpm", "m", "passi/min", "cm", "ms", "W"}, ky = {"pace", "hr", "alt", "cad", "vo", "gct", "pow"};
                String unit = "";
                for (int z = 0; z < ky.length; z++) if (ky[z].equals(s[0])) unit = un[z];
                p.addView(Ui.oneLine(Ui.bold(a, s[1].replace(" (in alto = più lento)", " (in alto = più veloce)"), 13, Ui.TEXT)));
                p.addView(Ui.oneLine(Ui.text(a, "media " + ChartView.fmt(sm / v.length, pc, dec) + " " + unit + " · da " + ChartView.fmt(lo, pc, dec) + " a " + ChartView.fmt(hi, pc, dec) + (Double.isNaN(ref) ? "" : " · di solito " + ChartView.fmt(ref, pc, dec)), 12, 0xFFFFE08A)));
                double[] w = v.clone();
                for (int z = 0; z < w.length; z++) w[z] = Math.max(lo, Math.min(hi, w[z]));
                double[] km = arr(ch.optJSONArray("km"));
                String[] kx = new String[w.length];
                for (int z = 0; z < kx.length; z++) kx[z] = km.length < 2 ? "" : String.format(java.util.Locale.ITALY, "%.1f", km[Math.min(km.length - 1, z * km.length / kx.length)]);
                p.addView(new ChartView(a).data(w, kx, (int) Long.parseLong(s[2], 16)).avg(ref).style(pc, pc, dec), new LinearLayout.LayoutParams(-1, dp(104)));
                LinearLayout.LayoutParams lp = Ui.weightW(1);
                lp.setMargins(0, 0, dp(8), dp(8));
                r2.addView(p, lp);
                n++;
            }
            left.addView(grid);
        }
        LinearLayout right = Ui.panel(a);
        right.setGravity(Gravity.CENTER_HORIZONTAL);
        right.addView(Ui.bold(a, "📱 Copia dal telefono", 16, COL));
        right.addView(Ui.lines(Ui.text(a, "Inquadra: si apre una pagina con tutto il testo (dati, lap, km per km, grafici, scarpe) e il pulsante Copia. Il link vale 2 ore.", 12, Ui.MUTED), 5));
        ImageView q = new ImageView(a);
        right.addView(q, new LinearLayout.LayoutParams(dp(190), dp(190)));
        final int idx = Math.min(sel, list.length() - 1);
        Backend.api("/api/acts-link?who=" + who + "&i=" + idx, 60 * 60_000, (o, s) -> {
            if (o == null || o.optString("url").isEmpty()) return;
            try { Bitmap b = Ui.qr(o.optString("url"), dp(190)); q.setImageBitmap(b); } catch (Exception ignored) { }
        });
        LinearLayout.LayoutParams pl = Ui.weightW(2);
        pl.setMargins(0, 0, dp(10), 0);
        row.addView(left, pl);
        row.addView(right, new LinearLayout.LayoutParams(dp(260), -2));
        body.addView(row);
        if (first != null) first.post(first::requestFocus);
    }
}
