package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Mappa del mondo disegnata a puntini (maschera terre 144×72, nessuna immagine esterna) con i terremoti sopra. */
public class WorldMapView extends View {

    static final int W = 144, H = 72;
    private static final String LAND = "000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000002ff4fffee0000002000000000000000000033fcfffff000780000000c00000000000010bb00fffff8000" +
            "0000e002f8000000000003c0b4003fff00000006003fe80080008040007c6ff03ffe000000041dfffff7f80003ffffd45b781ff80003fe15ebfffffffffff0fffffffe3e1fc04003fd3fffffffffffff00fffffff51c1f00801f7fffffffffffffff03ff" +
            "ffffc0600600003e7ffffffffffffeb800607fffe07e0000003e3fffffffffff80c000801ffff8fe00000214fffffffffffe038004000ffffeff8000091fffffffffffff0300000007ffffffc00001ffffffffffffff0000000003fffff4400001ffffff" +
            "ffffffff0000000001fffffd000000fff5fffffffffe8000000003fffff0000001ebe0fffffffffc4000000003ffffe000000786f6fffffffff08000000001ffffc000000f029ffffffffe208000000001ffffc0000000f007ffffffff1300000000007f" +
            "ff00000007f003ffffffff0400000000005ffe0000000ffcebffffffff8000000000003fc10000000fffffefffffff8000000000000f810000003ffffdf1ffffff00000000000007800000003ffffdfe1ffffe80000000000003880000007ffffeff0fe7" +
            "e000000000000003d81800003ffffefe07c7d000000000000000780100007fffff780701e0800000000000000e0000007fffffe00301f0c0000000000000002800007fffff9003007040000000000000017f00001ffffff000010000000000000000007f" +
            "80000fbffff000808000000000000000007ff000001fffe00001860000000000000000fff000000fffc000008e0000000000000000fff400000fff800001ce8c00000000000000ffff80000fff0000004283c0000000000000ffffc00007ff0000002001" +
            "e0000000000000ffffc00007ff00000002a0800000000000007fff800003ff0000000008000000000000003fff000007ff100000000c000000000000001fff000007ff300000007e400000000000000fff000007fe300000007fe00000000000000fff00" +
            "0007fc20000003fff00000000000000ffc000003fc60000007fff80000000000000ff0000003f800000003fff80000000000001ff0000001f800000003fff80000000000001fe0000001f000000003fff80000000000001fe0000001e00000000383f800" +
            "00000000001f80000000000000000000f00000000000001f00000000000000000000000200000000003c00000000000000000000200440000000001c00000000000000000000000800000000003800000000000000000000001000000000003800000000" +
            "00000000000000000000000000300000000000000000000000000000000000180000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000" +
            "0000000080000000000000000000000000000000000200000000000c0000cc0c00000000000000060000000004fff1fffffffc0000000000001e000004ffffffe7ffffffffe000000400febf00003fffffffffffffffffe00003fffffff80007ffffffff" +
            "ffffffffff80003ffffffe880c7fffffffffffffffffff80007ffffffff800ffffffffffffffffffff0001fffffffffffffffffffffffffffffffff8ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff";
    private static boolean[] mask;

    public static final class Dot { double lat, lon, mag; int color; boolean sel; public Dot(double lat, double lon, double mag, int color) { this.lat = lat; this.lon = lon; this.mag = mag; this.color = color; } }
    private final List<Dot> dots = new ArrayList<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Dot selected;

    public WorldMapView(Context c) { super(c); if (mask == null) decode(); }

    private static void decode() {
        mask = new boolean[W * H];
        for (int i = 0; i < LAND.length(); i++) {
            int v = Character.digit(LAND.charAt(i), 16);
            for (int b = 0; b < 4; b++) { int k = i * 4 + b; if (k < mask.length) mask[k] = (v & (8 >> b)) != 0; }
        }
    }

    public void setDots(List<Dot> d) { dots.clear(); dots.addAll(d); invalidate(); }
    public void select(Dot d) { selected = d; invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cw = w / W, ch = h / H, r = Math.min(cw, ch) * 0.36f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF2B3240);
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) if (mask[j * W + i]) c.drawCircle((i + 0.5f) * cw, (j + 0.5f) * ch, r, p);
        // dai più deboli ai più forti, così i grossi stanno sopra
        for (Dot d : dots) draw(c, d, w, h, false);
        if (selected != null) draw(c, selected, w, h, true);
    }

    private void draw(Canvas c, Dot d, float w, float h, boolean sel) {
        float x = (float) ((d.lon + 180) / 360 * w), y = (float) ((90 - d.lat) / 180 * h);
        float rad = (float) Math.max(3, Math.pow(1.75, d.mag - 3.5) * Math.min(w, h) / 160);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(sel ? 230 : 150, Color.red(d.color), Color.green(d.color), Color.blue(d.color)));
        c.drawCircle(x, y, rad, p);
        if (sel) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2, w / 500));
            p.setColor(Color.WHITE);
            c.drawCircle(x, y, rad + w / 120, p);
        }
    }
}
