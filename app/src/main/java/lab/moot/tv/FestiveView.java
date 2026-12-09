package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.Calendar;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Decorazione sobria accanto all'orologio, solo in certi giorni:
 * 8 dicembre la Madonna, dal 9 al 30 dicembre l'albero innevato, 31 dicembre e 1° gennaio i fuochi d'artificio,
 * 6 gennaio la Befana, Ferragosto l'ombrellone, e una torta con le candeline nei compleanni di casa
 * (i giorni arrivano dal backend, non sono scritti nell'app).
 */
final class FestiveView extends View {
    static final int NONE = 0, MADONNA = 1, TREE = 2, FIREWORKS = 3, BEFANA = 4, FERRAGOSTO = 5, CAKE = 6;
    private static final Set<String> cakes = new HashSet<>();

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random rnd = new Random();
    private int kind = NONE;
    private final float[][] sparks = new float[3][];
    private final long[] born = new long[3];

    FestiveView(Context c) { super(c); }

    static void setCakes(Iterable<String> mds) { cakes.clear(); for (String s : mds) cakes.add(s); }

    static int kindFor(Calendar now) {
        int m = now.get(Calendar.MONTH) + 1, d = now.get(Calendar.DAY_OF_MONTH);
        String md = String.format(java.util.Locale.ROOT, "%02d-%02d", m, d);
        if (cakes.contains(md)) return CAKE;
        if (m == 12 && d == 8) return MADONNA;
        if (m == 12 && d >= 9 && d <= 30) return TREE;
        if ((m == 12 && d == 31) || (m == 1 && d == 1)) return FIREWORKS;
        if (m == 1 && d == 6) return BEFANA;
        if (m == 8 && d == 15) return FERRAGOSTO;
        return NONE;
    }

    /** Ricontrolla il giorno: mostra o nasconde la decorazione. */
    void update() {
        int k = kindFor(Calendar.getInstance());
        if (k != kind) { kind = k; invalidate(); }
        setVisibility(kind == NONE ? GONE : VISIBLE);
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); update(); }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight());
        if (s <= 0 || kind == NONE) return;
        c.save();
        c.translate((getWidth() - s) / 2f, (getHeight() - s) / 2f);
        long t = System.currentTimeMillis();
        switch (kind) {
            case TREE: tree(c, s, t); break;
            case MADONNA: madonna(c, s); break;
            case FIREWORKS: fireworks(c, s, t); break;
            case BEFANA: befana(c, s); break;
            case FERRAGOSTO: umbrella(c, s); break;
            case CAKE: cake(c, s, t); break;
        }
        c.restore();
        // animazioni leggere: lucine, fiamme e fuochi (circa 12 fotogrammi al secondo)
        if (kind == TREE || kind == FIREWORKS || kind == CAKE) postInvalidateDelayed(kind == FIREWORKS ? 50 : 90);
    }

    private void tree(Canvas c, float s, long t) {
        // tronco
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF6B4A2E);
        c.drawRect(s * 0.45f, s * 0.8f, s * 0.55f, s * 0.92f, p);
        // tre piani di rami, con la neve sui bordi
        float[][] tiers = {{0.18f, 0.42f, 0.3f}, {0.34f, 0.62f, 0.36f}, {0.52f, 0.82f, 0.42f}};
        for (float[] ti : tiers) {
            float top = s * ti[0], bot = s * ti[1], hw = s * ti[2];
            path.reset();
            path.moveTo(s * 0.5f, top);
            path.lineTo(s * 0.5f + hw, bot);
            path.lineTo(s * 0.5f - hw, bot);
            path.close();
            p.setColor(0xFF1F6B45); c.drawPath(path, p);
            p.setColor(0xFFF4F8FC);
            for (int i = 0; i < 5; i++) {
                float x = s * 0.5f - hw + (2 * hw) * (i + 0.5f) / 5f;
                c.drawCircle(x, bot - s * 0.012f, s * 0.035f, p);
            }
        }
        // lucine che brillano
        int[] cols = {0xFFFF5A5A, 0xFFFFD43B, 0xFF5AC8FA, 0xFFFF9FE0};
        float[][] pos = {{0.45f, 0.36f}, {0.56f, 0.4f}, {0.38f, 0.55f}, {0.6f, 0.57f}, {0.5f, 0.5f}, {0.3f, 0.75f}, {0.46f, 0.72f}, {0.66f, 0.76f}, {0.56f, 0.68f}};
        for (int i = 0; i < pos.length; i++) {
            float on = (float) (0.55 + 0.45 * Math.sin(t / 380.0 + i * 1.7));
            int col = cols[i % cols.length];
            p.setColor((col & 0x00FFFFFF) | ((int) (on * 255) << 24));
            c.drawCircle(s * pos[i][0], s * pos[i][1], s * 0.022f, p);
        }
        // stella in cima
        star(c, s * 0.5f, s * 0.15f, s * 0.075f, 0xFFFFD43B);
        // neve per terra
        p.setColor(0xFFE9F1F8);
        c.drawOval(new RectF(s * 0.18f, s * 0.89f, s * 0.82f, s * 0.97f), p);
    }

    private void star(Canvas c, float x, float y, float r, int col) {
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? r : r * 0.45f;
            float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
        p.setStyle(Paint.Style.FILL); p.setColor(col);
        c.drawPath(path, p);
    }

    private void madonna(Canvas c, float s) {
        p.setStyle(Paint.Style.FILL);
        // aureola
        p.setColor(0x33FFD43B); c.drawCircle(s * 0.5f, s * 0.3f, s * 0.2f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * 0.025f); p.setColor(0xFFFFD43B);
        c.drawCircle(s * 0.5f, s * 0.3f, s * 0.16f, p);
        p.setStyle(Paint.Style.FILL);
        // manto azzurro
        path.reset();
        path.moveTo(s * 0.5f, s * 0.2f);
        path.cubicTo(s * 0.28f, s * 0.24f, s * 0.24f, s * 0.6f, s * 0.2f, s * 0.92f);
        path.lineTo(s * 0.8f, s * 0.92f);
        path.cubicTo(s * 0.76f, s * 0.6f, s * 0.72f, s * 0.24f, s * 0.5f, s * 0.2f);
        path.close();
        p.setColor(0xFF3C6FD8); c.drawPath(path, p);
        // veste bianca
        path.reset();
        path.moveTo(s * 0.5f, s * 0.42f);
        path.lineTo(s * 0.62f, s * 0.92f);
        path.lineTo(s * 0.38f, s * 0.92f);
        path.close();
        p.setColor(0xFFF3F5F8); c.drawPath(path, p);
        // volto e mani giunte
        p.setColor(0xFFF2D3B3);
        c.drawOval(new RectF(s * 0.43f, s * 0.24f, s * 0.57f, s * 0.4f), p);
        c.drawOval(new RectF(s * 0.46f, s * 0.5f, s * 0.54f, s * 0.6f), p);
        // stelline
        star(c, s * 0.18f, s * 0.2f, s * 0.04f, 0xFFFFE58A);
        star(c, s * 0.84f, s * 0.32f, s * 0.035f, 0xFFFFE58A);
    }

    private void fireworks(Canvas c, float s, long t) {
        int[] cols = {0xFFFFD43B, 0xFFFF5A8A, 0xFF5AC8FA, 0xFF7CF29C, 0xFFFF9F43};
        for (int k = 0; k < 3; k++) {
            if (sparks[k] == null || t - born[k] > 1600) {
                sparks[k] = new float[]{s * (0.2f + rnd.nextFloat() * 0.6f), s * (0.2f + rnd.nextFloat() * 0.45f), cols[rnd.nextInt(cols.length)]};
                born[k] = t - rnd.nextInt(600) * (k == 0 ? 0 : 1);
            }
            float age = (t - born[k]) / 1600f;
            if (age < 0) continue;
            float x = sparks[k][0], y = sparks[k][1], r = s * 0.28f * (float) Math.sqrt(age);
            int col = (int) sparks[k][2];
            int alpha = (int) (255 * Math.max(0, 1 - age));
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * i / 12;
                p.setColor((col & 0x00FFFFFF) | (alpha << 24));
                c.drawCircle(x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r + age * age * s * 0.05f, s * 0.022f, p);
                p.setColor((col & 0x00FFFFFF) | ((alpha / 3) << 24));
                c.drawCircle(x + (float) Math.cos(a) * r * 0.6f, y + (float) Math.sin(a) * r * 0.6f, s * 0.014f, p);
            }
        }
    }

    private void befana(Canvas c, float s) {
        // luna e stelle
        p.setStyle(Paint.Style.FILL);
        Path a = new Path(), b = new Path();
        a.addCircle(s * 0.76f, s * 0.24f, s * 0.14f, Path.Direction.CW);
        b.addCircle(s * 0.82f, s * 0.19f, s * 0.12f, Path.Direction.CW);
        a.op(b, Path.Op.DIFFERENCE);
        p.setColor(0xFFF1E9C6); c.drawPath(a, p);
        star(c, s * 0.2f, s * 0.18f, s * 0.035f, 0xFFFFE58A);
        star(c, s * 0.4f, s * 0.1f, s * 0.025f, 0xFFFFE58A);
        // scopa in diagonale
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(s * 0.035f); p.setColor(0xFF8A5A33);
        c.drawLine(s * 0.18f, s * 0.82f, s * 0.68f, s * 0.48f, p);
        p.setStrokeWidth(s * 0.02f); p.setColor(0xFFD9A441);
        for (int i = 0; i < 7; i++) c.drawLine(s * 0.62f, s * 0.52f, s * (0.78f + i * 0.02f), s * (0.5f + i * 0.045f), p);
        // cappello a punta
        p.setStyle(Paint.Style.FILL);
        path.reset();
        path.moveTo(s * 0.22f, s * 0.58f);
        path.lineTo(s * 0.33f, s * 0.3f);
        path.lineTo(s * 0.44f, s * 0.58f);
        path.close();
        p.setColor(0xFF4B3A6B); c.drawPath(path, p);
        c.drawOval(new RectF(s * 0.14f, s * 0.55f, s * 0.52f, s * 0.63f), p);
        p.setColor(0xFFC0392B); c.drawRect(s * 0.25f, s * 0.52f, s * 0.41f, s * 0.56f, p);
        // calza
        path.reset();
        path.moveTo(s * 0.58f, s * 0.66f); path.lineTo(s * 0.7f, s * 0.66f); path.lineTo(s * 0.7f, s * 0.84f);
        path.lineTo(s * 0.8f, s * 0.88f); path.lineTo(s * 0.76f, s * 0.95f); path.lineTo(s * 0.6f, s * 0.9f); path.close();
        p.setColor(0xFFD64541); c.drawPath(path, p);
        p.setColor(0xFFF4F8FC); c.drawRect(s * 0.57f, s * 0.64f, s * 0.71f, s * 0.7f, p);
    }

    private void umbrella(Canvas c, float s) {
        p.setStyle(Paint.Style.FILL);
        // sole
        p.setColor(0xFFFFB13B); c.drawCircle(s * 0.8f, s * 0.2f, s * 0.1f, p);
        // ombrellone a spicchi
        RectF r = new RectF(s * 0.1f, s * 0.2f, s * 0.8f, s * 0.8f);
        for (int i = 0; i < 6; i++) {
            p.setColor(i % 2 == 0 ? 0xFFE74C3C : 0xFFF5F5F5);
            c.drawArc(r, 180 + i * 30, 30, true, p);
        }
        p.setColor(0xFF0B0F14); c.drawRect(s * 0.1f, s * 0.5f, s * 0.8f, s * 0.52f, p);
        p.setColor(0xFFDDD5C8); c.drawRect(s * 0.44f, s * 0.48f, s * 0.47f, s * 0.9f, p);
        // sabbia
        p.setColor(0xFFE8C98A); c.drawOval(new RectF(s * 0.08f, s * 0.86f, s * 0.92f, s * 0.97f), p);
    }

    private void cake(Canvas c, float s, long t) {
        p.setStyle(Paint.Style.FILL);
        // piatto
        p.setColor(0xFFCBD5E1); c.drawOval(new RectF(s * 0.1f, s * 0.86f, s * 0.9f, s * 0.95f), p);
        // due piani
        p.setColor(0xFFF2C6D8); c.drawRoundRect(new RectF(s * 0.16f, s * 0.62f, s * 0.84f, s * 0.9f), s * 0.04f, s * 0.04f, p);
        p.setColor(0xFFFBE3EC); c.drawRoundRect(new RectF(s * 0.26f, s * 0.44f, s * 0.74f, s * 0.64f), s * 0.04f, s * 0.04f, p);
        // glassa che cola
        p.setColor(0xFFFFFFFF);
        c.drawRect(s * 0.26f, s * 0.44f, s * 0.74f, s * 0.48f, p);
        for (int i = 0; i < 5; i++) c.drawCircle(s * (0.3f + i * 0.1f), s * 0.49f, s * 0.022f, p);
        p.setColor(0xFFE84D8A);
        for (int i = 0; i < 6; i++) c.drawCircle(s * (0.22f + i * 0.112f), s * 0.75f, s * 0.022f, p);
        // candeline con la fiammella che balla
        int[] cc = {0xFF5AC8FA, 0xFFFFD43B, 0xFF7CF29C};
        for (int i = 0; i < 3; i++) {
            float x = s * (0.38f + i * 0.12f);
            p.setColor(cc[i]); c.drawRect(x - s * 0.018f, s * 0.3f, x + s * 0.018f, s * 0.45f, p);
            float fl = (float) Math.sin(t / 120.0 + i * 2) * s * 0.008f;
            p.setColor(0x55FFB13B); c.drawCircle(x + fl, s * 0.26f, s * 0.045f, p);
            p.setColor(0xFFFFB13B); c.drawOval(new RectF(x - s * 0.02f + fl, s * 0.21f, x + s * 0.02f + fl, s * 0.29f), p);
            p.setColor(0xFFFFF3C4); c.drawOval(new RectF(x - s * 0.009f + fl, s * 0.24f, x + s * 0.009f + fl, s * 0.285f), p);
        }
    }
}
