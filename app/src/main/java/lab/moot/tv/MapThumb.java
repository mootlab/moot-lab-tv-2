package lab.moot.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

/**
 * Anteprima della via: 2x2 tessere della mappa (CARTO, sfondo scuro, dati OpenStreetMap) centrate sul punto, con un segnaposto.
 */
public class MapThumb extends View {
    private static final int Z = 16;
    private final Bitmap[] tiles = new Bitmap[4];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private double px, py; // posizione in pixel del mondo a zoom Z
    private int tx0, ty0;
    private final int color;

    public MapThumb(Context c, double lat, double lon, int color) {
        super(c);
        this.color = color;
        double n = Math.pow(2, Z);
        px = (lon + 180) / 360 * n * 256;
        double r = Math.toRadians(lat);
        py = (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * n * 256;
        // le 2x2 tessere che contengono il punto più vicino al centro
        tx0 = (int) Math.floor(px / 256 - 0.5);
        ty0 = (int) Math.floor(py / 256 - 0.5);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            String url = "https://a.basemaps.cartocdn.com/dark_all/" + Z + "/" + (tx0 + (i % 2)) + "/" + (ty0 + (i / 2)) + "@2x.png";
            Img.get(url, 512, (b, lm) -> { tiles[k] = b; invalidate(); });
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        // 512x512 px di mondo (2x2 tessere) scalati per riempire il riquadro, centrati sul punto
        float s = Math.max(w, h) / 360f;
        float ox = (float) (w / 2 - (px - tx0 * 256) * s), oy = (float) (h / 2 - (py - ty0 * 256) * s);
        p.setColor(0xFF1B2230);
        c.drawRect(0, 0, w, h, p);
        for (int i = 0; i < 4; i++) {
            if (tiles[i] == null) continue;
            float x = ox + (i % 2) * 256 * s, y = oy + (i / 2) * 256 * s;
            c.drawBitmap(tiles[i], new Rect(0, 0, tiles[i].getWidth(), tiles[i].getHeight()), new RectF(x, y, x + 256 * s, y + 256 * s), null);
        }
        float r = Math.max(6, Math.min(w, h) / 14);
        p.setColor((color & 0x00FFFFFF) | 0x55000000);
        c.drawCircle(w / 2, h / 2, r * 2.2f, p);
        p.setColor(color);
        c.drawCircle(w / 2, h / 2, r, p);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(w / 2, h / 2, r * 0.4f, p);
        p.setTextSize(Math.max(9, h / 16));
        p.setColor(0x99FFFFFF);
        c.drawText("© OpenStreetMap © CARTO", 4, h - 4, p);
    }
}
