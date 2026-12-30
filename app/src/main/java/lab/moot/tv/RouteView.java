package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Disegna la traccia di un'uscita (polyline di Strava) senza mappa di sfondo: forma del percorso, partenza e arrivo. */
public class RouteView extends View {
    private final List<double[]> pts = new ArrayList<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color = 0xFF7CC0FF;

    public RouteView(Context c) { super(c); }

    public RouteView set(String poly, int color) {
        pts.clear();
        this.color = color;
        decode(poly);
        invalidate();
        return this;
    }

    public RouteView path(org.json.JSONArray P, int color) {
        pts.clear();
        this.color = color;
        for (int i = 0; P != null && i < P.length(); i++) { org.json.JSONArray q = P.optJSONArray(i); if (q != null) pts.add(new double[]{q.optDouble(0), q.optDouble(1)}); }
        invalidate();
        return this;
    }

    private void decode(String s) {
        if (s == null) return;
        int i = 0, lat = 0, lng = 0;
        while (i < s.length()) {
            int b, shift = 0, res = 0;
            do { b = s.charAt(i++) - 63; res |= (b & 0x1f) << shift; shift += 5; } while (b >= 0x20 && i < s.length());
            lat += (res & 1) != 0 ? ~(res >> 1) : (res >> 1);
            shift = 0; res = 0;
            if (i >= s.length()) break;
            do { b = s.charAt(i++) - 63; res |= (b & 0x1f) << shift; shift += 5; } while (b >= 0x20 && i < s.length());
            lng += (res & 1) != 0 ? ~(res >> 1) : (res >> 1);
            pts.add(new double[]{lat / 1e5, lng / 1e5});
        }
    }

    public boolean empty() { return pts.size() < 2; }

    @Override
    protected void onDraw(Canvas c) {
        if (pts.size() < 2) return;
        double minLa = 90, maxLa = -90, minLo = 180, maxLo = -180;
        for (double[] q : pts) { minLa = Math.min(minLa, q[0]); maxLa = Math.max(maxLa, q[0]); minLo = Math.min(minLo, q[1]); maxLo = Math.max(maxLo, q[1]); }
        double kx = Math.cos(Math.toRadians((minLa + maxLa) / 2)); // correzione longitudine
        double w = (maxLo - minLo) * kx, h = maxLa - minLa;
        float pad = 10 * getResources().getDisplayMetrics().density;
        float W = getWidth() - 2 * pad, H = getHeight() - 2 * pad;
        double sc = Math.min(W / Math.max(w, 1e-6), H / Math.max(h, 1e-6));
        float ox = (float) (pad + (W - w * sc) / 2), oy = (float) (pad + (H - h * sc) / 2);
        Path path = new Path();
        float sx = 0, sy = 0, ex = 0, ey = 0;
        for (int i = 0; i < pts.size(); i++) {
            float x = (float) (ox + (pts.get(i)[1] - minLo) * kx * sc);
            float y = (float) (oy + (maxLa - pts.get(i)[0]) * sc);
            if (i == 0) { path.moveTo(x, y); sx = x; sy = y; } else path.lineTo(x, y);
            ex = x; ey = y;
        }
        float d = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(6 * d);
        p.setColor((color & 0x00FFFFFF) | 0x40000000);
        c.drawPath(path, p);
        p.setStrokeWidth(2.5f * d);
        p.setColor(color);
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.GREEN);
        c.drawCircle(sx, sy, 5 * d, p);
        p.setColor(Ui.RED);
        c.drawCircle(ex, ey, 5 * d, p);
    }
}
