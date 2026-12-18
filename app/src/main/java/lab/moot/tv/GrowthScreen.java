package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * 📈 Quanto posso arrivare a prendere: grafico anno per anno fino alla pensione, netto al mese (stima a soldi di oggi).
 * Tre linee: restando nel mio ruolo coi differenziali, passando ad assistente, assistente con un incarico di funzione.
 * I dati arrivano da /api/stipendio (stesso calcolo della pagina Stipendio).
 */
public class GrowthScreen extends Screen {

    static final int C_STAY = 0xFF4FD1C5, C_ASS = 0xFF7CF29C, C_INC = 0xFFFFE08A;
    private final JSONObject data;
    private View first;

    public GrowthScreen(MainActivity a, JSONObject data) { super(a); this.data = data; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📈 Quanto posso arrivare a prendere", "Netto al mese anno per anno, fino alla pensione · stima a soldi di oggi", C_STAY));
        ScrollView sc = new ScrollView(a);
        LinearLayout b = Ui.col(a);
        sc.addView(b);
        main.addView(sc, Ui.weightV(1));
        JSONObject g = data != null ? data.optJSONObject("growth") : null;
        JSONArray ys = g != null ? g.optJSONArray("years") : null;
        if (ys == null || ys.length() < 2) { b.addView(empty("Dati non disponibili")); return root; }
        LinearLayout chart = Ui.panel(a);
        Ui.focusable(chart, 14, Ui.SURFACE);
        first = chart;
        chart.addView(new Chart(a, ys), new LinearLayout.LayoutParams(-1, dp(330)));
        LinearLayout leg = Ui.row(a);
        leg.addView(Ui.bold(a, "━ Restando nel mio ruolo   ", 15, C_STAY));
        leg.addView(Ui.bold(a, "━ Da assistente (dopo ~5 anni)   ", 15, C_ASS));
        leg.addView(Ui.bold(a, "━ Assistente + incarico (dopo ~8 anni)", 15, C_INC));
        chart.addView(leg);
        b.addView(chart);
        JSONObject tp = g.optJSONObject("top");
        LinearLayout row = Ui.row(a);
        String[][] k = {{"stay", "🪜 Restando nel mio ruolo", "Differenziali (DEP) circa ogni 3 anni fino al massimo, più il contratto 2028-2030 stimato."},
                {"ass", "🔧 Da assistente", "Concorso o selezione interna: tabellare più alto e differenziali da circa 1.000 € lordi l'anno."},
                {"inc", "📌 Assistente con incarico", "Come assistente, più un'indennità d'incarico (stima circa " + e(g.optDouble("incarico", 2000)) + " lordi l'anno, dipende dall'incarico)."}};
        int[] cols = {C_STAY, C_ASS, C_INC};
        for (int i = 0; i < k.length; i++) {
            JSONObject x = tp != null ? tp.optJSONObject(k[i][0]) : null;
            LinearLayout bx = Ui.panel(a);
            Ui.focusable(bx, 14, Ui.SURFACE);
            bx.addView(Ui.bold(a, k[i][1], 17, cols[i]));
            bx.addView(Ui.bold(a, x != null ? "fino a ~" + e(x.optDouble("v")) : "–", 28, Ui.TEXT));
            bx.addView(Ui.text(a, x != null ? "netti al mese, dal " + x.optInt("y") : "", 14, Ui.MUTED));
            final String t = k[i][1], d = k[i][2], v = x != null ? "Fino a circa " + e(x.optDouble("v")) + " netti al mese, dal " + x.optInt("y") + "." : "";
            bx.setOnClickListener(vv -> a.open(new BigTextScreen(a, t, "Stima a soldi di oggi", new String[][]{{"Quanto", v}, {"Come", d}, {"Attenzione", g.optString("note")}}, null)));
            row.addView(bx, Ui.weightW(1));
            if (i < k.length - 1) row.addView(Ui.space(a, 10, 1));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(10), 0, 0);
        b.addView(row, lp);
        b.addView(Ui.lines(Ui.text(a, g.optString("note"), 15, Ui.MUTED), 5), lp);
        return root;
    }

    @Override public View firstFocus() { return first; }

    private static String e(double v) { return String.format(Locale.ITALY, "%,.0f €", v); }

    /** Grafico a linee: anni sull'asse orizzontale, netto al mese su quello verticale. */
    static final class Chart extends View {
        private final JSONArray ys;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Chart(Context c, JSONArray ys) { super(c); this.ys = ys; }

        @Override
        protected void onDraw(Canvas c) {
            float W = getWidth(), H = getHeight(), d = getResources().getDisplayMetrics().density;
            float L = 70 * d, R = W - 16 * d, T = 14 * d, B = H - 30 * d;
            double mn = Double.MAX_VALUE, mx = 0;
            for (int i = 0; i < ys.length(); i++) {
                JSONObject y = ys.optJSONObject(i);
                for (String k : new String[]{"stayMonth", "assMonth", "incMonth"}) if (!y.isNull(k) && y.has(k)) { double v = y.optDouble(k); mn = Math.min(mn, v); mx = Math.max(mx, v); }
            }
            mn = Math.floor((mn - 50) / 100) * 100; mx = Math.ceil((mx + 50) / 100) * 100;
            p.setTextSize(12 * d); p.setColor(0xFF8B97A8); p.setStrokeWidth(1);
            for (double v = mn; v <= mx; v += 100) {
                float yy = (float) (B - (v - mn) / (mx - mn) * (B - T));
                p.setColor(0x22FFFFFF); c.drawLine(L, yy, R, yy, p);
                p.setColor(0xFF8B97A8); p.setTextAlign(Paint.Align.RIGHT); c.drawText(String.format(Locale.ITALY, "%,.0f €", v), L - 6 * d, yy + 4 * d, p);
            }
            int n = ys.length();
            p.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < n; i += 5) c.drawText(String.valueOf(ys.optJSONObject(i).optInt("y")), L + (R - L) * i / (n - 1f), H - 8 * d, p);
            String[] ks = {"stayMonth", "assMonth", "incMonth"};
            int[] col = {C_STAY, C_ASS, C_INC};
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f * d);
            for (int s = 0; s < ks.length; s++) {
                Path path = new Path(); boolean st = false;
                for (int i = 0; i < n; i++) {
                    JSONObject y = ys.optJSONObject(i);
                    if (y.isNull(ks[s]) || !y.has(ks[s])) continue;
                    float x = L + (R - L) * i / (n - 1f), yy = (float) (B - (y.optDouble(ks[s]) - mn) / (mx - mn) * (B - T));
                    if (!st) { path.moveTo(x, yy); st = true; } else path.lineTo(x, yy);
                }
                p.setColor(col[s]); c.drawPath(path, p);
            }
            p.setStyle(Paint.Style.FILL);
        }
    }
}
