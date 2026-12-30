package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** 🧍 Figura trasparente (fronte o retro) con i muscoli colorati: stessa geometria del PC, arriva da /api/body. */
public class BodyView extends View {
    private JSONObject geo;
    private boolean back;
    private final Map<String, JSONObject> mus = new HashMap<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BodyView(Context c) { super(c); }

    public void set(JSONObject geo, JSONArray muscles, boolean back) {
        this.geo = geo; this.back = back;
        mus.clear();
        for (int i = 0; muscles != null && i < muscles.length(); i++) { JSONObject m = muscles.optJSONObject(i); if (m != null) mus.put(m.optString("id"), m); }
        invalidate();
    }

    static int color(String st) {
        switch (st) {
            case "hurt": case "protect": return 0xFFFF5D6C;
            case "tired": return 0xFFFF9F45;
            case "good": return 0xFF3DDC97;
            case "todo": return 0xFFE8EEF7;
            default: return 0xFF7CC0FF;
        }
    }

    private static Path smooth(float[][] q) {
        int n = q.length;
        Path d = new Path();
        d.moveTo(q[0][0], q[0][1]);
        float k = 6.5f;
        for (int i = 0; i < n; i++) {
            float[] a = q[(i - 1 + n) % n], b = q[i], c = q[(i + 1) % n], e = q[(i + 2) % n];
            d.cubicTo(b[0] + (c[0] - a[0]) / k, b[1] + (c[1] - a[1]) / k, c[0] - (e[0] - b[0]) / k, c[1] - (e[1] - b[1]) / k, c[0], c[1]);
        }
        d.close();
        return d;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (geo == null) return;
        float W = (float) geo.optDouble("W", 160), H = (float) geo.optDouble("H", 430), cx = W / 2;
        float s = Math.min(getWidth() / W, getHeight() / H);
        c.save();
        c.translate((getWidth() - W * s) / 2, (getHeight() - H * s) / 2);
        c.scale(s, s);
        Path body = new Path();
        JSONObject hd = geo.optJSONObject("HEAD");
        JSONArray out = geo.optJSONArray("OUT");
        if (hd != null) {
            float x = (float) hd.optDouble("cx"), y = (float) hd.optDouble("cy"), rx = (float) hd.optDouble("rx"), ry = (float) hd.optDouble("ry");
            body.addOval(new RectF(x - rx, y - ry, x + rx, y + ry), Path.Direction.CW);
        }
        if (out != null && out.length() > 3) {
            int n = out.length();
            float[][] q = new float[2 * n - 2][];
            for (int i = 0; i < n; i++) q[i] = new float[]{cx + (float) out.optJSONArray(i).optDouble(0), (float) out.optJSONArray(i).optDouble(1)};
            for (int i = 1; i < n - 1; i++) { JSONArray o = out.optJSONArray(n - 1 - i); q[n - 1 + i] = new float[]{cx - (float) o.optDouble(0), (float) o.optDouble(1)}; }
            body.addPath(smooth(q));
        }
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 0, W, H, 0x409FD0FF, 0x105AA9FF, Shader.TileMode.CLAMP));
        c.drawPath(body, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(0.9f);
        p.setColor(0x99A9D3FF);
        c.drawPath(body, p);
        JSONObject set = geo.optJSONObject(back ? "BACK" : "FRONT");
        if (set != null) for (Iterator<String> it = set.keys(); it.hasNext(); ) {
            String id = it.next();
            JSONObject m = mus.get(id);
            JSONArray a = set.optJSONArray(id);
            if (m == null || a == null || a.length() < 3) continue;
            String st = m.optString("state");
            int col = color(st) & 0xFFFFFF, op = "todo".equals(st) ? 0x33 : "rest".equals(st) ? 0x6B : 0xD1;
            for (int side = -1; side <= 1; side += 2) {
                float[][] q = new float[a.length()][];
                for (int i = 0; i < q.length; i++) q[i] = new float[]{cx + side * (float) a.optJSONArray(i).optDouble(0), (float) a.optJSONArray(i).optDouble(1)};
                Path d = smooth(q);
                p.setPathEffect(null);
                p.setStyle(Paint.Style.FILL);
                p.setColor((op << 24) | col);
                c.drawPath(d, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(0.8f);
                p.setColor(0xC0000000 | col);
                if ("todo".equals(st)) p.setPathEffect(new DashPathEffect(new float[]{2.5f, 2f}, 0));
                c.drawPath(d, p);
            }
        }
        p.setPathEffect(null);
        c.restore();
    }
}
