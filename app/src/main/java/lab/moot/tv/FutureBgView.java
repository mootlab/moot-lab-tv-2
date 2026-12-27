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

/** Sfondi animati disegnati da noi. FUTURE: tramonto, sole a strisce, montagne, griglia al neon. SPACE: viaggio tra le stelle, nebulosa e pianeta con anello. */
public class FutureBgView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] sx = new float[90], sy = new float[90], sp = new float[90];
    private final Path mount = new Path(), mount2 = new Path();
    private int w, h;
    private boolean running;
    private boolean space, tech;
    private final java.util.List<float[]> traces = new java.util.ArrayList<>();
    private final float[] zx = new float[160], zy = new float[160], zz = new float[160];
    private final long t0 = System.currentTimeMillis();

    public FutureBgView(Context c) {
        super(c);
        Random r = new Random(77256);
        for (int i = 0; i < sx.length; i++) { sx[i] = r.nextFloat(); sy[i] = r.nextFloat() * 0.55f; sp[i] = r.nextFloat() * 6.28f; }
        grid.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < zx.length; i++) { zx[i] = r.nextFloat() * 2 - 1; zy[i] = r.nextFloat() * 2 - 1; zz[i] = r.nextFloat(); }
    }

    public void setTheme(String t) { space = "space".equals(t); tech = "tech".equals(t); invalidate(); }

    /** Piste di un circuito: spezzate orizzontali/verticali con curve a 45°, calcolate una volta. */
    private void buildTraces() {
        traces.clear();
        Random r = new Random(2027);
        float st = Math.max(w, h) / 32f;
        for (int k = 0; k < 26; k++) {
            int n = 4 + r.nextInt(4);
            float[] pts = new float[n * 2];
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            int dir = r.nextInt(4);
            for (int i = 0; i < n; i++) {
                pts[i * 2] = x; pts[i * 2 + 1] = y;
                float len = st * (1 + r.nextInt(5));
                boolean diag = r.nextInt(3) == 0;
                float dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dy = dir == 1 ? 1 : dir == 3 ? -1 : 0;
                if (diag) { if (dx == 0) dx = r.nextBoolean() ? 1 : -1; else dy = r.nextBoolean() ? 1 : -1; }
                x += dx * len; y += dy * len;
                if (r.nextInt(2) == 0) dir = (dir + (r.nextBoolean() ? 1 : 3)) % 4;
            }
            traces.add(pts);
        }
    }

    private void drawTech(Canvas c, float t) {
        if (traces.isEmpty()) buildTraces();
        p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF040A18, 0xFF0A1A35, 0xFF07122A}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        // griglia sottile
        grid.setStrokeWidth(1f);
        grid.setColor(0x1A39C6FF);
        float g = Math.max(w, h) / 32f;
        for (float x = 0; x < w; x += g) c.drawLine(x, 0, x, h, grid);
        for (float y = 0; y < h; y += g) c.drawLine(0, y, w, y, grid);
        // aloni colorati che respirano
        float br = 0.8f + 0.2f * (float) Math.sin(t * 0.5f);
        p.setShader(new RadialGradient(w * 0.85f, h * 0.15f, h * 0.7f * br, 0x3300E5FF, 0x0000E5FF, Shader.TileMode.CLAMP));
        c.drawCircle(w * 0.85f, h * 0.15f, h * 0.7f * br, p);
        p.setShader(new RadialGradient(w * 0.1f, h * 0.9f, h * 0.6f, 0x33B44BFF, 0x00B44BFF, Shader.TileMode.CLAMP));
        c.drawCircle(w * 0.1f, h * 0.9f, h * 0.6f, p);
        p.setShader(null);
        // piste del circuito con impulsi di luce che corrono
        grid.setStrokeWidth(2.5f);
        for (int k = 0; k < traces.size(); k++) {
            float[] q = traces.get(k);
            grid.setColor(k % 3 == 0 ? 0x66B44BFF : 0x5539C6FF);
            float tot = 0;
            for (int i = 0; i + 3 < q.length; i += 2) { c.drawLine(q[i], q[i + 1], q[i + 2], q[i + 3], grid); tot += (float) Math.hypot(q[i + 2] - q[i], q[i + 3] - q[i + 1]); }
            p.setColor(k % 3 == 0 ? 0xFFB44BFF : 0xFF39C6FF);
            c.drawCircle(q[0], q[1], 5f, p);
            c.drawCircle(q[q.length - 2], q[q.length - 1], 5f, p);
            // impulso
            float pos = ((t * 0.18f + k * 0.137f) % 1f) * tot, acc = 0;
            for (int i = 0; i + 3 < q.length; i += 2) {
                float sl = (float) Math.hypot(q[i + 2] - q[i], q[i + 3] - q[i + 1]);
                if (acc + sl >= pos && sl > 0) {
                    float f = (pos - acc) / sl, px = q[i] + (q[i + 2] - q[i]) * f, py = q[i + 1] + (q[i + 3] - q[i + 1]) * f;
                    p.setShader(new RadialGradient(px, py, 22f, k % 3 == 0 ? 0xCCE08BFF : 0xCC8BEFFF, 0x00000000, Shader.TileMode.CLAMP));
                    c.drawCircle(px, py, 22f, p);
                    p.setShader(null);
                    p.setColor(0xFFFFFFFF);
                    c.drawCircle(px, py, 3.5f, p);
                    break;
                }
                acc += sl;
            }
        }
    }

    private void drawSpace(Canvas c, float t) {
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF02030C, 0xFF07102A, 0xFF02030C}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // nebulose che respirano
        float br = 0.85f + 0.15f * (float) Math.sin(t * 0.4f);
        p.setShader(new RadialGradient(w * 0.22f, h * 0.3f, h * 0.7f * br, 0x553A2CFF, 0x003A2CFF, Shader.TileMode.CLAMP));
        c.drawCircle(w * 0.22f, h * 0.3f, h * 0.7f * br, p);
        p.setShader(new RadialGradient(w * 0.8f, h * 0.75f, h * 0.6f, 0x4400C8FF, 0x0000C8FF, Shader.TileMode.CLAMP));
        c.drawCircle(w * 0.8f, h * 0.75f, h * 0.6f, p);
        p.setShader(null);
        // stelle che vengono verso di noi
        float cx = w * 0.5f, cy = h * 0.5f, f = w * 0.5f;
        for (int i = 0; i < zx.length; i++) {
            zz[i] -= 0.0035f;
            if (zz[i] <= 0.02f) zz[i] = 1f;
            float px = cx + zx[i] / zz[i] * f * 0.5f, py = cy + zy[i] / zz[i] * f * 0.5f;
            if (px < 0 || px > w || py < 0 || py > h) { zz[i] = 1f; continue; }
            float k = 1f - zz[i];
            p.setColor(((int) (60 + 195 * k) << 24) | 0xFFFFFF);
            c.drawCircle(px, py, 0.8f + 3.2f * k * k, p);
        }
        // pianeta con anello in basso a sinistra
        float pr = h * 0.2f, px = w * 0.16f, py = h * 0.8f;
        p.setShader(new RadialGradient(px, py, pr * 1.7f, 0x55FF9A3C, 0x00FF9A3C, Shader.TileMode.CLAMP));
        c.drawCircle(px, py, pr * 1.7f, p);
        p.setShader(new LinearGradient(px - pr, py - pr, px + pr, py + pr, 0xFFFFB45C, 0xFF5A1F0A, Shader.TileMode.CLAMP));
        c.drawCircle(px, py, pr, p);
        p.setShader(null);
        grid.setColor(0xAAFFD9A0); grid.setStrokeWidth(4f);
        c.save(); c.rotate(-14, px, py);
        c.drawOval(px - pr * 1.9f, py - pr * 0.35f, px + pr * 1.9f, py + pr * 0.35f, grid);
        c.restore();
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        w = nw; h = nh;
        traces.clear();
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
        if (space) { drawSpace(c, t); if (running) postInvalidateDelayed(33); return; }
        if (tech) { drawTech(c, t); if (running) postInvalidateDelayed(50); return; }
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
