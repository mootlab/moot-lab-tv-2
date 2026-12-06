package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Mini grafico a linea (andamento di un mese). */
public class Spark extends View {
    private double[] v = new double[0];
    private int color = Ui.GREEN;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Spark(Context c) { super(c); }

    public Spark set(double[] values, int color) { this.v = values; this.color = color; invalidate(); return this; }

    @Override
    protected void onDraw(Canvas c) {
        if (v.length < 2) return;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (double x : v) { min = Math.min(min, x); max = Math.max(max, x); }
        if (max - min < 1e-9) max = min + 1;
        float w = getWidth(), h = getHeight(), pad = 2;
        Path line = new Path(), fill = new Path();
        for (int i = 0; i < v.length; i++) {
            float x = w * i / (v.length - 1);
            float y = (float) (pad + (h - 2 * pad) * (1 - (v[i] - min) / (max - min)));
            if (i == 0) { line.moveTo(x, y); fill.moveTo(x, h); fill.lineTo(x, y); } else { line.lineTo(x, y); fill.lineTo(x, y); }
        }
        fill.lineTo(w, h);
        fill.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor((color & 0x00FFFFFF) | 0x33000000);
        c.drawPath(fill, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * getResources().getDisplayMetrics().density);
        p.setColor(color);
        c.drawPath(line, p);
    }
}
