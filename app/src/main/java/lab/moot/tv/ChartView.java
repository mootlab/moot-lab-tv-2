package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.Locale;

/** Grafico leggibile da lontano: numeri a sinistra, etichette sotto, fascia normale verde e media gialla. */
public class ChartView extends View {
    private double[] v = new double[0];
    private String[] x = new String[0];
    private int color = 0xFF7CC0FF;
    private double lo = Double.NaN, hi = Double.NaN, avg = Double.NaN;
    private boolean inv, pace;
    private int dec;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ChartView(Context c) { super(c); }
    public ChartView data(double[] v, String[] x, int color) { this.v = v; this.x = x; this.color = color; invalidate(); return this; }
    public ChartView band(double lo, double hi) { this.lo = lo; this.hi = hi; return this; }
    public ChartView avg(double a) { this.avg = a; return this; }
    public ChartView style(boolean inv, boolean pace, int dec) { this.inv = inv; this.pace = pace; this.dec = dec; return this; }

    static String fmt(double y, boolean pace, int dec) {
        if (pace) { long s = Math.round(y * 60); return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }
        return String.format(Locale.ITALY, "%." + dec + "f", y);
    }

    @Override
    protected void onDraw(Canvas c) {
        double mn = Double.MAX_VALUE, mx = -Double.MAX_VALUE; int n = 0;
        for (double q : v) if (!Double.isNaN(q)) { mn = Math.min(mn, q); mx = Math.max(mx, q); n++; }
        if (n < 2) return;
        for (double q : new double[]{lo, hi, avg}) if (!Double.isNaN(q)) { mn = Math.min(mn, q); mx = Math.max(mx, q); }
        double pad = (mx - mn) * 0.08; if (pad < 1e-9) pad = 1; mn -= pad; mx += pad;
        float d = getResources().getDisplayMetrics().density, L = 46 * d, T = 8 * d, W = getWidth() - 8 * d, H = getHeight() - 20 * d;
        p.reset(); p.setAntiAlias(true);
        if (!Double.isNaN(lo) && !Double.isNaN(hi)) { p.setStyle(Paint.Style.FILL); p.setColor(0x263DDC97); float a = y(lo, mn, mx, T, H), b = y(hi, mn, mx, T, H); c.drawRect(L, Math.min(a, b), W, Math.max(a, b), p); }
        p.setTextSize(12 * d);
        for (int i = 0; i < 4; i++) {
            double q = mn + pad * 0.6 + (mx - mn - pad * 1.2) * i / 3; float yy = y(q, mn, mx, T, H);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x18FFFFFF); c.drawLine(L, yy, W, yy, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFA9BBD6); p.setTextAlign(Paint.Align.RIGHT); c.drawText(fmt(q, pace, dec), L - 6 * d, yy + 4 * d, p);
        }
        int step = Math.max(1, (int) Math.ceil(v.length / Math.max(3, (W - L) / (75 * d))));
        for (int i = 0; i < x.length && i < v.length; i += step) { p.setTextAlign(i == 0 ? Paint.Align.LEFT : Paint.Align.CENTER); if (i < v.length - step * 0.4) c.drawText(x[i], px(i, L, W), getHeight() - 4 * d, p); }
        if (!Double.isNaN(avg)) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f * d); p.setColor(0xFFFFD43B); p.setPathEffect(new DashPathEffect(new float[]{6 * d, 6 * d}, 0)); Path a = new Path(); float yy = y(avg, mn, mx, T, H); a.moveTo(L, yy); a.lineTo(W, yy); c.drawPath(a, p); p.setPathEffect(null); }
        Path l = new Path(); boolean pen = false;
        for (int i = 0; i < v.length; i++) { if (Double.isNaN(v[i])) { pen = false; continue; } float a = px(i, L, W), b = y(v[i], mn, mx, T, H); if (pen) l.lineTo(a, b); else l.moveTo(a, b); pen = true; }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f * d); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color); c.drawPath(l, p);
        if (v.length <= 45) { p.setStyle(Paint.Style.FILL); for (int i = 0; i < v.length; i++) if (!Double.isNaN(v[i])) c.drawCircle(px(i, L, W), y(v[i], mn, mx, T, H), 3 * d, p); }
    }
    private float px(int i, float L, float W) { return L + (W - L) * i / Math.max(1, v.length - 1); }
    private float y(double q, double mn, double mx, float T, float H) { double k = (q - mn) / (mx - mn); return (float) (T + (inv ? k : 1 - k) * (H - T)); }
}
