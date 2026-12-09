package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Piantina politica: confini delle nazioni (TopoJSON world-atlas 110m) con nomi delle nazioni e capitali.
 * Zoom per area (mondo, Europa, ...); le etichette che si sovrappongono vengono saltate, la nazione scelta è sempre scritta.
 */
public class AtlasMapView extends View {

    public static final class Country {
        String name, cap, flag, region, sub;
        double lat, lon, clat, clon;
        long area, pop;
    }

    private final List<float[][]> rings = new ArrayList<>(); // [ring][lon,lat pairs] in gradi
    private final List<Country> countries = new ArrayList<>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), txt = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private double lon0 = -180, lon1 = 180, lat0 = -58, lat1 = 84;
    private boolean world = true;
    private Country selected;

    public AtlasMapView(Context c) {
        super(c);
        fill.setColor(0xFF243042);
        fill.setStyle(Paint.Style.FILL);
        line.setColor(0xFF4C5A70);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.2f);
        dot.setStyle(Paint.Style.FILL);
        txt.setTextAlign(Paint.Align.CENTER);
    }

    /** Decodifica il TopoJSON (oggetto "countries"): archi quantizzati, poligoni e multipoligoni. */
    public void setTopo(String json) {
        rings.clear();
        try {
            JSONObject t = new JSONObject(json);
            JSONObject tr = t.getJSONObject("transform");
            double sx = tr.getJSONArray("scale").getDouble(0), sy = tr.getJSONArray("scale").getDouble(1);
            double tx = tr.getJSONArray("translate").getDouble(0), ty = tr.getJSONArray("translate").getDouble(1);
            JSONArray arcsJ = t.getJSONArray("arcs");
            float[][] arcs = new float[arcsJ.length()][];
            for (int i = 0; i < arcsJ.length(); i++) {
                JSONArray a = arcsJ.getJSONArray(i);
                float[] pts = new float[a.length() * 2];
                int x = 0, y = 0;
                for (int k = 0; k < a.length(); k++) {
                    JSONArray p = a.getJSONArray(k);
                    x += p.getInt(0);
                    y += p.getInt(1);
                    pts[k * 2] = (float) (x * sx + tx);
                    pts[k * 2 + 1] = (float) (y * sy + ty);
                }
                arcs[i] = pts;
            }
            JSONArray geoms = t.getJSONObject("objects").getJSONObject("countries").getJSONArray("geometries");
            for (int g = 0; g < geoms.length(); g++) {
                JSONObject geo = geoms.getJSONObject(g);
                JSONArray ar = geo.optJSONArray("arcs");
                if (ar == null) continue;
                if ("Polygon".equals(geo.optString("type"))) addPolygon(ar, arcs);
                else for (int p = 0; p < ar.length(); p++) addPolygon(ar.getJSONArray(p), arcs);
            }
        } catch (Exception ignored) { }
        invalidate();
    }

    private void addPolygon(JSONArray poly, float[][] arcs) throws Exception {
        for (int r = 0; r < poly.length(); r++) {
            JSONArray ring = poly.getJSONArray(r);
            List<Float> pts = new ArrayList<>();
            for (int k = 0; k < ring.length(); k++) {
                int idx = ring.getInt(k);
                float[] a = arcs[idx >= 0 ? idx : ~idx];
                int n = a.length / 2;
                for (int j = 0; j < n; j++) {
                    int q = idx >= 0 ? j : n - 1 - j;
                    if (j == 0 && !pts.isEmpty()) continue; // il primo punto coincide con l'ultimo del precedente
                    pts.add(a[q * 2]);
                    pts.add(a[q * 2 + 1]);
                }
            }
            float[] f = new float[pts.size()];
            for (int i = 0; i < f.length; i++) f[i] = pts.get(i);
            rings.add(new float[][]{f});
        }
    }

    public void setCountries(List<Country> list) { countries.clear(); countries.addAll(list); invalidate(); }

    public void setView(double lonA, double lonB, double latA, double latB, boolean isWorld) {
        lon0 = lonA; lon1 = lonB; lat0 = latA; lat1 = latB; world = isWorld;
        invalidate();
    }

    public void select(Country c) { selected = c; invalidate(); }

    // proiezione equirettangolare con correzione della latitudine media, centrata nel riquadro
    private float sc, ox, oy;
    private double k;

    private void fit(float w, float h) {
        k = Math.cos(Math.toRadians((lat0 + lat1) / 2));
        if (world) k = 1;
        double dw = (lon1 - lon0) * k, dh = lat1 - lat0;
        sc = (float) Math.min(w / dw, h / dh);
        ox = (float) ((w - dw * sc) / 2);
        oy = (float) ((h - dh * sc) / 2);
    }

    private float X(double lon) { return (float) (ox + (lon - lon0) * k * sc); }
    private float Y(double lat) { return (float) (oy + (lat1 - lat) * sc); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        fit(w, h);
        c.save();
        c.clipRect(0, 0, w, h);
        Path path = new Path();
        path.setFillType(Path.FillType.EVEN_ODD);
        for (float[][] r : rings) {
            float[] p = r[0];
            if (p.length < 4) continue;
            path.moveTo(X(p[0]), Y(p[1]));
            for (int i = 2; i < p.length; i += 2) path.lineTo(X(p[i]), Y(p[i + 1]));
            path.close();
        }
        c.drawPath(path, fill);
        line.setStrokeWidth(Math.max(1f, w / 1400f));
        c.drawPath(path, line);
        labels(c, w, h);
        c.restore();
    }

    private void labels(Canvas c, float w, float h) {
        List<Country> order = new ArrayList<>(countries);
        Collections.sort(order, (a, b) -> Long.compare(b.area, a.area));
        if (selected != null) { order.remove(selected); order.add(0, selected); }
        List<RectF> used = new ArrayList<>();
        float base = Math.max(10f, Math.min(w, h) / 48f);
        for (Country ct : order) {
            boolean sel = ct == selected;
            if (ct.lon < lon0 || ct.lon > lon1 || ct.lat < lat0 || ct.lat > lat1) continue;
            if (world && !sel && ct.area < 500_000) continue;
            if (!world && !sel && ct.area < 2_000) continue; // micro-stati solo se scelti
            float size = sel ? base * 1.35f : (float) (base * Math.max(0.78, Math.min(1.25, Math.log10(Math.max(ct.area, 10)) / 5.6)));
            // capitale: puntino e nome
            float cx = X(ct.clon), cy = Y(ct.clat);
            txt.setTypeface(Typeface.DEFAULT_BOLD);
            txt.setTextSize(size);
            float nw = txt.measureText(ct.name);
            float x = X(ct.lon), y = Y(ct.lat);
            RectF rn = new RectF(x - nw / 2 - 2, y - size, x + nw / 2 + 2, y + 3);
            txt.setTypeface(Typeface.DEFAULT);
            txt.setTextSize(size * 0.78f);
            String cap = ct.cap == null ? "" : ct.cap;
            float cw = txt.measureText(cap);
            RectF rc = new RectF(cx - cw / 2 - 2, cy + 2, cx + cw / 2 + 2, cy + 4 + size * 0.85f);
            if (!sel && (hits(used, rn) || (!cap.isEmpty() && hits(used, rc)))) continue;
            used.add(rn);
            if (!cap.isEmpty()) used.add(rc);
            dot.setColor(sel ? 0xFFFFD23F : 0xFFE74C3C);
            c.drawCircle(cx, cy, sel ? size * 0.32f : size * 0.2f, dot);
            if (!cap.isEmpty()) {
                txt.setColor(sel ? 0xFFFFE9A0 : 0xFFB8C2D0);
                c.drawText(cap, cx, cy + size * 0.85f, txt);
            }
            txt.setTypeface(Typeface.DEFAULT_BOLD);
            txt.setTextSize(size);
            txt.setColor(0xCC000000);
            c.drawText(ct.name, x + 1.5f, y + 1.5f, txt);
            txt.setColor(sel ? 0xFFFFD23F : 0xFFFFFFFF);
            c.drawText(ct.name, x, y, txt);
        }
    }

    private static boolean hits(List<RectF> used, RectF r) {
        for (RectF u : used) if (RectF.intersects(u, r)) return true;
        return false;
    }
}
