package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Grafico a barre minimale (visite mensili, km settimanali, uptime). */
public class Bars extends View {
    private double[] values = new double[0];
    private String[] labels = new String[0];
    private int[] colors;
    private int color = Ui.ACCENT;
    private boolean showValues = true;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public Bars(Context c) { super(c); }

    public Bars set(double[] v, String[] l, int color) {
        values = v; labels = l; this.color = color; colors = null; invalidate(); return this;
    }

    public Bars colors(int[] c) { colors = c; invalidate(); return this; }
    public Bars noValues() { showValues = false; return this; }

    @Override
    protected void onDraw(Canvas cv) {
        int n = values.length;
        if (n == 0) return;
        float w = getWidth(), h = getHeight();
        float density = getResources().getDisplayMetrics().density;
        float labelH = labels.length > 0 ? 14 * density : 0;
        float valueH = showValues ? 13 * density : 0;
        float chartH = h - labelH - valueH;
        double max = 0;
        for (double v : values) max = Math.max(max, v);
        if (max <= 0) max = 1;
        float slot = w / n;
        float gap = Math.max(1, Math.min(slot * 0.25f, 6 * density));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(9.5f * density);
        for (int i = 0; i < n; i++) {
            float bh = (float) (values[i] / max * chartH);
            float x0 = i * slot + gap / 2, x1 = (i + 1) * slot - gap / 2;
            float y1 = valueH + chartH, y0 = y1 - Math.max(bh, values[i] > 0 ? 2 * density : 0);
            p.setColor(colors != null && i < colors.length ? colors[i] : (i == n - 1 ? color : (color & 0x00FFFFFF) | 0x99000000));
            r.set(x0, y0, x1, y1);
            cv.drawRoundRect(r, 3 * density, 3 * density, p);
            if (showValues && values[i] > 0 && slot > 22 * density) {
                p.setColor(Ui.MUTED);
                cv.drawText(compact(values[i]), (x0 + x1) / 2, y0 - 3 * density, p);
            }
            if (i < labels.length && labels[i] != null) {
                p.setColor(Ui.FAINT);
                cv.drawText(labels[i], (x0 + x1) / 2, h - 2 * density, p);
            }
        }
    }

    static String compact(double v) {
        if (v >= 10000) return Math.round(v / 1000) + "k";
        if (v >= 1000) return String.format(java.util.Locale.ITALY, "%.1fk", v / 1000);
        if (v < 10 && v != Math.floor(v)) return String.format(java.util.Locale.ITALY, "%.1f", v);
        return String.valueOf(Math.round(v));
    }
}
