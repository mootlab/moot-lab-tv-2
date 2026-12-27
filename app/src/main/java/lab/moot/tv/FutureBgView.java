package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/** Scena "del futuro" disegnata da noi: cielo al tramonto con stelle, sole a strisce, montagne e griglia al neon che scorre. */
public class FutureBgView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] sx = new float[90], sy = new float[90], sp = new float[90];
    private final Path mount = new Path(), mount2 = new Path();
    private int w, h;
    private boolean running;
    private final long t0 = System.currentTimeMillis();

    public FutureBgView(Context c) {
        super(c);
        Random r = new Random(77256);
        for (int i = 0; i < sx.length; i++) { sx[i] = r.nextFloat(); sy[i] = r.nextFloat() * 0.55f; sp[i] = r.nextFloat() * 6.28f; }
        grid.setStyle(Paint.Style.STROKE);
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        w = nw; h = nh;
        float hz = h * 0.62f;
        mount.reset(); mount.moveTo(0, hz);
        float[] a = {0.06f, 0.10f, 0.03f, 0.13f, 0.07f, 0.16f, 0.05f, 0.11f, 0.02f, 0.09f, 0.04f};
        for (int i = 0; i < a.length; i++) mount.lineTo(w * i / (float) (a.length - 1), hz - h * a[i]);
        mount.lineTo(w, hz); mount.close();
        mount2.reset(); mount2.moveTo(0, hz);
        float[] b = {0.02f, 0.05f, 0.08f, 0.03f, 0.06f, 0.02f, 0.07f, 0.04f, 0.06f};
        for (int i = 0; i < b.length; i++) mount2.lineTo(w * i / (float) (b.length - 1), hz - h * b[i]);
        mount2.lineTo(w, hz); mount2.close();
    }

    public void start() { running = true; invalidate(); }
    public void stop() { running = false; }

    @Override protected void onDraw(Canvas c) {
        if (w == 0) return;
        float t = (System.currentTimeMillis() - t0) / 1000f;
        float hz = h * 0.62f;
        // cielo
        p.setShader(new LinearGradient(0, 0, 0, hz, new int[]{0xFF07051A, 0xFF2A0B4A, 0xFF8A1F6B, 0xFFFF6A3D}, new float[]{0f, 0.45f, 0.8f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, hz, p);
        p.setShader(null);
        // stelle che brillano
        for (int i = 0; i < sx.length; i++) {
            int al = (int) (90 + 120 * (0.5f + 0.5f * Math.sin(t * 1.6f + sp[i])));
            p.setColor((al << 24) | 0xFFFFFF);
            c.drawCircle(sx[i] * w, sy[i] * h, i % 7 == 0 ? 2.6f : 1.5f, p);
        }
        // sole a strisce con alone
        float cx = w * 0.5f, r = h * 0.26f, cy = hz - r * 0.35f;
        p.setShader(new RadialGradient(cx, cy, r * 2.2f, 0x66FF4FA3, 0x00FF4FA3, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 2.2f, p);
        p.setShader(new LinearGradient(0, cy - r, 0, cy + r, 0xFFFFE45C, 0xFFFF2E88, Shader.TileMode.CLAMP));
        c.save();
        c.clipRect(0, 0, w, hz);
        c.drawCircle(cx, cy, r, p);
        p.setShader(null);
        p.setColor(0xFF8A1F6B);
        for (int i = 0; i < 7; i++) {
            float y = cy + r * (0.05f + i * 0.14f), th = r * (0.025f + i * 0.012f);
            c.drawRect(cx - r, y, cx + r, y + th, p);
        }
        c.restore();
        // montagne
        p.setColor(0xFF2B0D45); c.drawPath(mount, p);
        p.setColor(0xFF180828); c.drawPath(mount2, p);
        // terreno + griglia al neon in prospettiva che scorre
        p.setShader(new LinearGradient(0, hz, 0, h, 0xFF1A0630, 0xFF05020D, Shader.TileMode.CLAMP));
        c.drawRect(0, hz, w, h, p);
        p.setShader(null);
        grid.setColor(0xFFFF3FD0); grid.setStrokeWidth(2.2f);
        for (int i = -14; i <= 14; i++) c.drawLine(cx + i * w * 0.012f, hz, cx + i * w * 0.16f, h, grid);
        float ph = (t * 0.35f) % 1f;
        for (int i = 0; i < 14; i++) {
            float z = (i + 1 - ph) / 14f; // 0 lontano … 1 vicino
            float y = hz + (h - hz) * z * z;
            grid.setAlpha((int) (60 + 195 * z));
            c.drawLine(0, y, w, y, grid);
        }
        grid.setAlpha(255);
        // linea dell'orizzonte luminosa
        p.setShader(new LinearGradient(0, hz - 6, 0, hz + 10, 0x00FF8AE0, 0xCCFF8AE0, Shader.TileMode.MIRROR));
        c.drawRect(0, hz - 6, w, hz + 10, p);
        p.setShader(null);
        if (running) postInvalidateDelayed(33);
    }
}
