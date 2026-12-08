package lab.moot.tv;

import android.graphics.Canvas;
import android.graphics.Paint;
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
import java.util.Locale;

/** Visitatori di thesingletracks.com giorno per giorno: oggi, ieri, record, grafico degli ultimi 60 giorni, mesi e archivio completo. */
public class VisitorsScreen extends Screen {

    private LinearLayout kpi, months, list;
    private Bars bars;
    private View first;
    private long loadedAt;

    public VisitorsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📈 Visitatori · thesingletracks.com", "Ogni giorno salvato per sempre (Google Analytics) · visitatori unici e pagine viste", Ui.GREEN));
        kpi = Ui.row(a);
        main.addView(kpi);
        bars = new Bars(a);
        bars.setBackground(Ui.round(Ui.SURFACE, dp(12)));
        LinearLayout.LayoutParams bp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(170));
        bp.setMargins(0, dp(10), 0, dp(10));
        main.addView(bars, bp);
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        months = col(cols, 1f);
        cols.addView(Ui.space(a, 12, 1));
        list = col(cols, 1.2f);
        list.addView(empty("Carico l'archivio…"));
        return root;
    }

    private LinearLayout col(LinearLayout cols, float w) {
        ScrollView s = new ScrollView(a);
        s.setFocusable(false);
        LinearLayout c = Ui.col(a);
        s.addView(c);
        cols.addView(s, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w));
        return c;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 15 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/visits", 15 * 60_000, (o, s) -> { if (o != null) render(o); });
    }

    private static String fmtDay(String iso, String pattern) {
        try { return new SimpleDateFormat(pattern, Locale.ITALY).format(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(iso)); } catch (Exception e) { return iso; }
    }

    private void render(JSONObject o) {
        JSONArray d = o.optJSONArray("days");
        kpi.removeAllViews(); months.removeAllViews(); list.removeAllViews();
        first = null;
        if (d == null || d.length() == 0) { list.addView(empty("L'archivio si riempie al prossimo aggiornamento di Google Analytics (pochi minuti).")); return; }
        setUpdated(o.optLong("at"), true);
        int n = d.length();
        JSONObject today = d.optJSONObject(n - 1), yest = n > 1 ? d.optJSONObject(n - 2) : null;
        JSONObject best = today;
        long sum7 = 0;
        for (int i = 0; i < n; i++) { JSONObject x = d.optJSONObject(i); if (x.optInt("users") > best.optInt("users")) best = x; }
        for (int i = Math.max(0, n - 8); i < n - 1; i++) sum7 += d.optJSONObject(i).optInt("users");
        int days7 = Math.min(7, n - 1);
        card("Oggi", String.valueOf(today.optInt("users")), today.optInt("views") + " pagine viste");
        if (yest != null) card("Ieri", String.valueOf(yest.optInt("users")), yest.optInt("views") + " pagine viste");
        card("Media 7 giorni", days7 > 0 ? String.valueOf(Math.round(sum7 / (double) days7)) : "–", "visitatori al giorno");
        card("🏆 Giorno record", String.valueOf(best.optInt("users")), fmtDay(best.optString("d"), "d MMMM yyyy"));
        card("Giorni in archivio", String.valueOf(n), "dal " + fmtDay(d.optJSONObject(0).optString("d"), "d MMM yyyy"));
        // grafico ultimi 60 giorni
        int from = Math.max(0, n - 60);
        int[] u = new int[n - from];
        String[] lab = new String[n - from];
        for (int i = from; i < n; i++) { u[i - from] = d.optJSONObject(i).optInt("users"); lab[i - from] = d.optJSONObject(i).optString("d"); }
        bars.set(u, lab);
        // mesi
        months.addView(SportViews.section(a, "📅 Mese per mese"));
        java.util.LinkedHashMap<String, long[]> m = new java.util.LinkedHashMap<>();
        for (int i = n - 1; i >= 0; i--) {
            JSONObject x = d.optJSONObject(i);
            String ym = x.optString("d").substring(0, 7);
            long[] v = m.get(ym);
            if (v == null) { v = new long[3]; m.put(ym, v); }
            v[0] += x.optInt("users"); v[1] += x.optInt("views"); v[2]++;
        }
        for (java.util.Map.Entry<String, long[]> e : m.entrySet()) {
            long[] v = e.getValue();
            String name = fmtDay(e.getKey() + "-01", "MMMM yyyy");
            months.addView(row(name.substring(0, 1).toUpperCase(Locale.ITALY) + name.substring(1), String.format(Locale.ITALY, "%,d", v[0]), String.format(Locale.ITALY, "%,d pagine · media %d/giorno", v[1], Math.round(v[0] / (double) v[2]))));
        }
        // archivio giorno per giorno
        list.addView(SportViews.section(a, "🗓 Giorno per giorno"));
        for (int i = n - 1; i >= 0; i--) {
            JSONObject x = d.optJSONObject(i);
            boolean rec = x == best;
            list.addView(row((rec ? "🏆 " : "") + fmtDay(x.optString("d"), "EEE d MMM yyyy"), String.valueOf(x.optInt("users")), x.optInt("views") + " pagine viste"));
        }
    }

    private void card(String t, String big, String sub) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        Ui.focusable(c, 12, Ui.SURFACE);
        if (first == null) first = c;
        c.addView(Ui.text(a, t, 12, Ui.MUTED));
        c.addView(Ui.light(a, big, 30, Ui.GREEN));
        c.addView(Ui.oneLine(Ui.text(a, sub, 11, Ui.FAINT)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p.setMargins(kpi.getChildCount() == 0 ? 0 : dp(8), 0, 0, 0);
        kpi.addView(c, p);
    }

    private View row(String left, String big, String sub) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(10), dp(6), dp(10), dp(6));
        Ui.focusable(r, 8, Ui.BG);
        r.addView(Ui.oneLine(Ui.bold(a, left, 13, Ui.TEXT)), Ui.weightW(1));
        TextView s = Ui.text(a, sub, 11, Ui.FAINT);
        s.setPadding(0, 0, dp(12), 0);
        r.addView(s);
        r.addView(Ui.bold(a, big, 15, Ui.GREEN), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
        ((TextView) r.getChildAt(2)).setGravity(Gravity.END);
        return r;
    }

    /** Barre dei visitatori al giorno; le domeniche sono segnate sotto. */
    private static final class Bars extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int[] v = new int[0];
        private String[] lab = new String[0];
        Bars(android.content.Context c) { super(c); }
        void set(int[] v, String[] lab) { this.v = v; this.lab = lab; invalidate(); }

        @Override
        protected void onDraw(Canvas c) {
            if (v.length == 0) return;
            float d = getResources().getDisplayMetrics().density;
            float W = getWidth() - 20 * d, H = getHeight() - 36 * d, x0 = 10 * d, y0 = 14 * d;
            int max = 1;
            for (int x : v) max = Math.max(max, x);
            float bw = W / v.length;
            p.setTextSize(10 * d);
            p.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < v.length; i++) {
                float h = H * v[i] / max;
                p.setColor(i == v.length - 1 ? 0xFFF5C542 : v[i] == max ? 0xFF7CFC9A : 0xFF2ECC71);
                c.drawRect(x0 + i * bw + bw * 0.15f, y0 + H - h, x0 + (i + 1) * bw - bw * 0.15f, y0 + H, p);
                try {
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    cal.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(lab[i]));
                    if (cal.get(java.util.Calendar.DAY_OF_MONTH) == 1 || i == 0) {
                        p.setColor(0xFF8A94A6);
                        c.drawText(new SimpleDateFormat("d MMM", Locale.ITALY).format(cal.getTime()), x0 + (i + 0.5f) * bw, y0 + H + 14 * d, p);
                    }
                } catch (Exception ignored) { }
            }
            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(0xFF8A94A6);
            c.drawText("max " + max + " visitatori · ultimi " + v.length + " giorni", x0, y0 - 2 * d, p);
        }
    }
}
