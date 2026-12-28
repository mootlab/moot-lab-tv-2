package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🧍 Figura stilizzata di una posizione: si muove piano tra due disegni (i punti arrivano dal server, uguali al PC). */
public class FigureView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private JSONObject o;
    private boolean move;

    public FigureView(Context c) { super(c); }
    public FigureView set(JSONObject pose, boolean move) { this.o = pose; this.move = move; invalidate(); return this; }
    public void move(boolean on) { move = on; invalidate(); }

    private static float v(JSONArray a, JSONArray b, int i, float k) { double x = a.optDouble(i), y = b == null ? x : b.optDouble(i, x); return (float) (x + (y - x) * k); }

    @Override
    protected void onDraw(Canvas c) {
        if (o == null) return;
        float s = Math.min(getWidth() / 200f, getHeight() / 134f), ox = (getWidth() - 200 * s) / 2, oy = (getHeight() - 134 * s) / 2;
        float k = move ? (float) ((1 - Math.cos(System.currentTimeMillis() % 5236L / 1000.0 * 1.2)) / 2) : 0.4f;
        c.save(); c.translate(ox, oy); c.scale(s, s);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF33507F); p.setStrokeWidth(3); c.drawLine(6, 130, 194, 130, p);
        JSONArray P = o.optJSONArray("P"), C = o.optJSONArray("C"), L = o.optJSONArray("L");
        JSONObject b = o.optJSONObject("b");
        JSONArray M = b == null ? null : b.optJSONArray("L");
        p.setColor(0xFF5A6F96); p.setStrokeWidth(5);
        for (int i = 0; P != null && i < P.length(); i++) line(c, P.optJSONArray(i), null, 0);
        if (C != null) { p.setStyle(Paint.Style.FILL); p.setColor(0x552A9D78); c.drawCircle((float) C.optDouble(0), (float) C.optDouble(1), (float) C.optDouble(2), p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0xFF3DDC97); c.drawCircle((float) C.optDouble(0), (float) C.optDouble(1), (float) C.optDouble(2), p); }
        p.setColor(0xFFDCE8FF); p.setStrokeWidth(8);
        for (int i = 0; L != null && i < L.length(); i++) line(c, L.optJSONArray(i), M == null ? null : M.optJSONArray(i), k);
        JSONArray h = o.optJSONArray("h"), g = b == null ? null : b.optJSONArray("h");
        if (h != null) { p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFD43B); c.drawCircle(v(h, g, 0, k), v(h, g, 1, k), 11, p); }
        c.restore();
        if (move) postInvalidateDelayed(50);
    }
    private void line(Canvas c, JSONArray a, JSONArray b, float k) {
        Path t = new Path();
        for (int i = 0; a != null && i < a.length(); i++) { JSONArray q = a.optJSONArray(i), r = b == null ? null : b.optJSONArray(i); float x = v(q, r, 0, k), y = v(q, r, 1, k); if (i == 0) t.moveTo(x, y); else t.lineTo(x, y); }
        c.drawPath(t, p);
    }
}
