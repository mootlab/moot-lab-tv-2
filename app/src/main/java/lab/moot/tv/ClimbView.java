package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

/** ⛰ La scalata verso un obiettivo: stessa montagna del PC (geometria da /api/hub), le tappe sono bandierine e il punto luminoso è Cri. */
public class ClimbView extends View {
    private JSONObject geo, goal;
    private boolean sunset;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();

    public ClimbView(Context c) { super(c); }

    public ClimbView set(JSONObject geo, JSONObject goal, boolean sunset) { this.geo = geo; this.goal = goal; this.sunset = sunset; invalidate(); return this; }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Math.round(width * 300f / 560f));
    }

    private static float[][] pts(JSONArray a) {
        float[][] r = new float[a == null ? 0 : a.length()][2];
        for (int i = 0; i < r.length; i++) { JSONArray q = a.optJSONArray(i); r[i][0] = (float) q.optDouble(0); r[i][1] = (float) q.optDouble(1); }
        return r;
    }
    private static Path line(float[][] v) { Path d = new Path(); for (int i = 0; i < v.length; i++) if (i == 0) d.moveTo(v[0][0], v[0][1]); else d.lineTo(v[i][0], v[i][1]); return d; }
    private static Path hill(float[][] v, float w, float h) { Path d = new Path(); d.moveTo(0, h); for (float[] q : v) d.lineTo(q[0], q[1]); d.lineTo(w, h); d.close(); return d; }
    private void fill(int color) { p.reset(); p.setAntiAlias(true); p.setStyle(Paint.Style.FILL); p.setColor(color); }
    private void stroke(int color, float w) { p.reset(); p.setAntiAlias(true); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color); }
    private void label(Canvas c, String t, float x, float y, float size, int color) {
        stroke(0xFF0A1020, 3); p.setTextSize(size); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER); c.drawText(t, x, y, p);
        p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawText(t, x, y, p);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (geo == null || goal == null || getWidth() == 0) return;
        final float W = 560, H = 300;
        c.save();
        c.scale(getWidth() / W, getHeight() / H);
        clip.reset();
        clip.addRoundRect(new RectF(0, 0, W, H), 14, 14, Path.Direction.CW);
        c.clipPath(clip);
        fill(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 0, 0, H, new int[]{0xFF0B1533, sunset ? 0xFF5A3560 : 0xFF27488F, sunset ? 0xFFE08A5C : 0xFF6FA8E6}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        float[][] st = pts(geo.optJSONArray("stars"));
        for (int i = 0; i < st.length; i++) { fill(i % 2 == 1 ? 0x80FFFFFF : 0xD9FFFFFF); c.drawCircle(st[i][0], st[i][1], i % 3 == 0 ? 1.7f : 1f, p); }
        fill(0x730F1D40); c.drawPath(hill(pts(geo.optJSONArray("far")), W, H), p);
        fill(0xB30D1833); c.drawPath(hill(pts(geo.optJSONArray("mid")), W, H), p);
        fill(0xFFFFFFFF); p.setShader(new LinearGradient(0, 54, 0, H, 0xFF24365C, 0xFF0A1020, Shader.TileMode.CLAMP));
        c.drawPath(hill(pts(geo.optJSONArray("ridge")), W, H), p);
        Path snow = line(pts(geo.optJSONArray("snow"))); snow.close();
        fill(0xE6FFFFFF); c.drawPath(snow, p);

        float[][] way = pts(geo.optJSONArray("way"));
        JSONArray steps = goal.optJSONArray("steps");
        int n = Math.min(way.length - 1, steps == null ? 0 : steps.length());
        if (n < 1) { c.restore(); return; }
        stroke(0x73FFFFFF, 2.5f); p.setPathEffect(new DashPathEffect(new float[]{3, 7}, 0)); c.drawPath(line(way), p);
        float pos = (float) Math.max(0, Math.min(n, goal.optDouble("pos", 0)));
        int i0 = Math.min(n - 1, (int) pos);
        float f = pos - i0, mx = way[i0][0] + (way[i0 + 1][0] - way[i0][0]) * f, my = way[i0][1] + (way[i0 + 1][1] - way[i0][1]) * f;
        if (pos > 0) { Path d = new Path(); d.moveTo(way[0][0], way[0][1]); for (int i = 1; i <= i0; i++) d.lineTo(way[i][0], way[i][1]); d.lineTo(mx, my); stroke(0xFFFFD43B, 4); c.drawPath(d, p); }
        for (int i = 0; i < n; i++) {
            JSONObject s = steps.optJSONObject(i);
            boolean last = i == n - 1, dn = s.optBoolean("done");
            float x = way[i + 1][0], y = way[i + 1][1], h = last ? 30 : 20;
            int col = dn ? 0xFF3DDC97 : last ? 0xFFFFD43B : 0xFFCFE0FF;
            stroke(col, 2); c.drawLine(x, y, x, y - h, p);
            Path fl = new Path(); fl.moveTo(x, y - h); fl.lineTo(x + (last ? 22 : 14), y - h + (last ? 7 : 5)); fl.lineTo(x, y - h + (last ? 14 : 10)); fl.close();
            fill(col); c.drawPath(fl, p);
            label(c, s.optString("t"), last ? x - 48 : x + 6, last ? y - 12 : y + 22, last ? 18 : 15, dn ? 0xFF3DDC97 : 0xFFFFFFFF);
        }
        fill(0xFFFFFFFF); p.setShader(new RadialGradient(mx, my, 26, 0xE6FFE08A, 0x00FFE08A, Shader.TileMode.CLAMP)); c.drawCircle(mx, my, 26, p);
        fill(0xFFFFFFFF); c.drawCircle(mx, my, 9, p);
        fill(0xFFFFD43B); c.drawCircle(mx, my, 6.5f, p);
        label(c, "Tu", Math.max(30, mx), my + (pos > 0 ? -26 : 27), 14, 0xFFFFE08A);
        c.restore();
    }
}
