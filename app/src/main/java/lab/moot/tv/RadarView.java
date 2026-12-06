package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Esagono delle statistiche (0-100): valori attuali pieni, periodo precedente tratteggiato. */
public class RadarView extends View {
    private String[] labels = new String[0];
    private float[] now = new float[0], prev = new float[0];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float hole; // spazio libero al centro (avatar), in px

    public RadarView(Context c) { super(c); }

    public void set(String[] labels, float[] now, float[] prev, float holePx) {
        this.labels = labels; this.now = now; this.prev = prev; this.hole = holePx; invalidate();
    }

    private float[] pt(int i, float v, float cx, float cy, float r) {
        double ang = -Math.PI / 2 + i * 2 * Math.PI / labels.length;
        float rr = hole + (r - hole) * Math.max(0, Math.min(1, v / 100f));
        return new float[]{(float) (cx + Math.cos(ang) * rr), (float) (cy + Math.sin(ang) * rr)};
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = labels.length;
        if (n < 3) return;
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - 30 * d;
        // griglia
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1 * d);
        p.setColor(0x33FFFFFF);
        for (int k = 1; k <= 4; k++) {
            Path g = new Path();
            for (int i = 0; i < n; i++) { float[] q = pt(i, k * 25, cx, cy, r); if (i == 0) g.moveTo(q[0], q[1]); else g.lineTo(q[0], q[1]); }
            g.close();
            c.drawPath(g, p);
        }
        for (int i = 0; i < n; i++) { float[] a = pt(i, 0, cx, cy, r), b = pt(i, 100, cx, cy, r); c.drawLine(a[0], a[1], b[0], b[1], p); }
        // periodo precedente
        if (prev.length == n) {
            Path pp = new Path();
            for (int i = 0; i < n; i++) { float[] q = pt(i, prev[i], cx, cy, r); if (i == 0) pp.moveTo(q[0], q[1]); else pp.lineTo(q[0], q[1]); }
            pp.close();
            p.setColor(0x88FFFFFF);
            p.setStrokeWidth(1.5f * d);
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{6 * d, 4 * d}, 0));
            c.drawPath(pp, p);
            p.setPathEffect(null);
        }
        // attuale
        Path a = new Path();
        for (int i = 0; i < n; i++) { float[] q = pt(i, now[i], cx, cy, r); if (i == 0) a.moveTo(q[0], q[1]); else a.lineTo(q[0], q[1]); }
        a.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55FC4C02);
        c.drawPath(a, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        p.setColor(0xFFFC4C02);
        c.drawPath(a, p);
        // etichette
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            float[] q = pt(i, 118, cx, cy, r);
            p.setColor(0xFFF2F4F7);
            p.setTextSize(11 * d);
            p.setFakeBoldText(true);
            c.drawText(labels[i], q[0], q[1], p);
            p.setFakeBoldText(false);
            p.setTextSize(10 * d);
            p.setColor(0xFFFFD23F);
            c.drawText(Math.round(now[i]) + "", q[0], q[1] + 12 * d, p);
        }
    }
}
