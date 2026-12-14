package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.Random;

/** Gioco per il gatto: un topo (o il puntino laser) che corre a scatti per tutto lo schermo e cambia spesso direzione. */
public class CatScreen extends Screen {

    private CatToy toy;

    public CatScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = new FrameLayout(a);
        root.setBackgroundColor(0xFF000000);
        toy = new CatToy(a);
        root.addView(toy, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.setKeepScreenOn(true); // niente salvaschermo mentre il gatto gioca
        return root;
    }

    @Override public View firstFocus() { return toy; }

    static final class CatToy extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Random rnd = new Random();
        private final Path path = new Path();
        private static final int TRAIL = 14;
        private final float[] tx = new float[TRAIL], ty = new float[TRAIL];
        private float x, y, ang, speed, target, turnRate;
        private float nextTurn, pauseLeft, hideLeft, nextHide = 12, hudLeft = 6, t;
        private int level = 2; // 1 calmo, 2 normale, 3 matto
        private boolean laser, hidden;
        private long last;

        private final Runnable loop = new Runnable() {
            @Override public void run() {
                long now = System.nanoTime();
                float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1e9f);
                last = now;
                if (getWidth() > 0) step(dt);
                invalidate();
                if (isAttachedToWindow()) postDelayed(this, 16);
            }
        };

        CatToy(Context c) {
            super(c);
            setFocusable(true);
            setFocusableInTouchMode(true);
        }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); last = 0; post(loop); }
        @Override protected void onDetachedFromWindow() { removeCallbacks(loop); super.onDetachedFromWindow(); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            x = w / 2f; y = h / 2f; ang = rnd.nextFloat() * 6.28f;
            for (int i = 0; i < TRAIL; i++) { tx[i] = x; ty[i] = y; }
            newMove();
        }

        private float base() { return getWidth() * (level == 1 ? 0.18f : level == 2 ? 0.32f : 0.5f) * (laser ? 1.4f : 1f); }

        /** Nuovo "scatto": direzione nuova, velocità diversa, ogni tanto si ferma (il momento in cui il gatto si prepara a saltare). */
        private void newMove() {
            float r = rnd.nextFloat();
            if (!laser && r < 0.22f) { pauseLeft = 0.4f + rnd.nextFloat() * (level == 3 ? 0.6f : 1.4f); target = 0; }
            else {
                turnRate = (rnd.nextFloat() - 0.5f) * (laser ? 9f : 5f);
                ang += (rnd.nextFloat() - 0.5f) * (rnd.nextFloat() < 0.3f ? 6.0f : 2.6f); // a volte inversione secca
                target = base() * (0.55f + rnd.nextFloat() * (rnd.nextFloat() < 0.25f ? 1.3f : 0.6f));
            }
            nextTurn = (laser ? 0.25f : 0.35f) + rnd.nextFloat() * (level == 1 ? 1.6f : level == 2 ? 1.1f : 0.7f);
        }

        private void step(float dt) {
            t += dt;
            if (hudLeft > 0) hudLeft -= dt;
            int w = getWidth(), h = getHeight();
            if (hidden) { // nascosto "nella tana": riappare da un altro bordo
                hideLeft -= dt;
                if (hideLeft <= 0) {
                    hidden = false;
                    int side = rnd.nextInt(4);
                    x = side == 0 ? 0 : side == 1 ? w : rnd.nextFloat() * w;
                    y = side == 2 ? 0 : side == 3 ? h : rnd.nextFloat() * h;
                    ang = (float) Math.atan2(h / 2f - y, w / 2f - x);
                    for (int i = 0; i < TRAIL; i++) { tx[i] = x; ty[i] = y; }
                    target = base() * 1.2f; nextTurn = 0.8f;
                }
                return;
            }
            if (pauseLeft > 0) { pauseLeft -= dt; speed *= 0.8f; if (pauseLeft <= 0) newMove(); }
            else {
                nextTurn -= dt;
                if (nextTurn <= 0) newMove();
                ang += turnRate * dt;
                speed += (target - speed) * Math.min(1f, dt * 6f);
            }
            // vicino ai bordi gira verso il centro (così resta sullo schermo)
            float m = Math.min(w, h) * 0.08f;
            if (x < m || x > w - m || y < m || y > h - m) {
                float toC = (float) Math.atan2(h / 2f - y, w / 2f - x);
                float d = (float) Math.atan2(Math.sin(toC - ang), Math.cos(toC - ang));
                ang += d * Math.min(1f, dt * 5f);
            }
            x += (float) Math.cos(ang) * speed * dt;
            y += (float) Math.sin(ang) * speed * dt;
            // il topo resta sempre tutto dentro lo schermo (anche sulle TV che tagliano i bordi)
            float pad = Math.min(w, h) * 0.07f;
            x = Math.max(pad, Math.min(w - pad, x)); y = Math.max(pad, Math.min(h - pad, y));
            for (int i = TRAIL - 1; i > 0; i--) { tx[i] = tx[i - 1]; ty[i] = ty[i - 1]; }
            tx[0] = x; ty[0] = y;
            // niente più "tana": il topo resta sempre visibile, così il gatto lo segue e prepara gli agguati
            hidden = false;
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            float s = Math.min(w, h) / 18f; // grandezza del topo: ben visibile per il gatto
            if (!hidden) {
                if (laser) drawLaser(c, s);
                else drawMouse(c, s);
            }
            if (hudLeft > 0) {
                p.setShader(null);
                p.setColor(Color.argb((int) (Math.min(1f, hudLeft) * 170), 200, 205, 215));
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(h / 34f);
                c.drawText((laser ? "🔴 Puntino laser" : "🐭 Topo") + "  ·  velocità " + (level == 1 ? "calma" : level == 2 ? "normale" : "matta")
                        + "  ·  OK cambia · ↑↓ velocità · Indietro esci", w / 2f, h - h / 22f, p);
            }
        }

        private void drawLaser(Canvas c, float s) {
            float r = s * 0.22f;
            p.setShader(new RadialGradient(x, y, r * 4, Color.argb(150, 255, 30, 30), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r * 4, p);
            p.setShader(null);
            p.setColor(0xFFFF3B3B);
            c.drawCircle(x, y, r, p);
            p.setColor(0xFFFFD0D0);
            c.drawCircle(x, y, r * 0.45f, p);
        }

        private void drawMouse(Canvas c, float s) {
            // coda: segue la scia, ondeggia
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(s * 0.09f);
            p.setColor(0xFFE8A3A3);
            path.reset();
            float bx = x - (float) Math.cos(ang) * s * 0.55f, by = y - (float) Math.sin(ang) * s * 0.55f;
            path.moveTo(bx, by);
            for (int i = 3; i < TRAIL; i += 2) {
                float wig = (float) Math.sin(t * 9 + i) * s * 0.12f;
                path.lineTo(tx[i] - (float) Math.cos(ang) * s * (0.6f + i * 0.08f) + (float) -Math.sin(ang) * wig,
                        ty[i] - (float) Math.sin(ang) * s * (0.6f + i * 0.08f) + (float) Math.cos(ang) * wig);
            }
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);

            c.save();
            c.translate(x, y);
            c.rotate((float) Math.toDegrees(ang));
            // corpo
            p.setColor(0xFF8E8E93);
            c.drawOval(-s * 0.6f, -s * 0.34f, s * 0.45f, s * 0.34f, p);
            // testa
            p.setColor(0xFF9D9DA3);
            c.drawOval(s * 0.2f, -s * 0.24f, s * 0.78f, s * 0.24f, p);
            // orecchie
            p.setColor(0xFF7A7A80);
            c.drawCircle(s * 0.3f, -s * 0.27f, s * 0.15f, p);
            c.drawCircle(s * 0.3f, s * 0.27f, s * 0.15f, p);
            p.setColor(0xFFF2B8C0);
            c.drawCircle(s * 0.3f, -s * 0.27f, s * 0.09f, p);
            c.drawCircle(s * 0.3f, s * 0.27f, s * 0.09f, p);
            // occhi e naso
            p.setColor(0xFF111111);
            c.drawCircle(s * 0.58f, -s * 0.1f, s * 0.045f, p);
            c.drawCircle(s * 0.58f, s * 0.1f, s * 0.045f, p);
            p.setColor(0xFFF28C9A);
            c.drawCircle(s * 0.79f, 0, s * 0.05f, p);
            // baffi
            p.setColor(0x99FFFFFF);
            p.setStrokeWidth(s * 0.015f);
            for (int k = -1; k <= 1; k += 2) {
                c.drawLine(s * 0.72f, k * s * 0.04f, s * 0.98f, k * s * 0.16f, p);
                c.drawLine(s * 0.72f, k * s * 0.04f, s * 1.0f, k * s * 0.05f, p);
            }
            // zampette che si muovono quando corre
            if (speed > 5) {
                float st = (float) Math.sin(t * 22) * s * 0.08f;
                p.setColor(0xFFE8A3A3);
                c.drawCircle(s * 0.15f + st, -s * 0.33f, s * 0.06f, p);
                c.drawCircle(s * 0.15f - st, s * 0.33f, s * 0.06f, p);
                c.drawCircle(-s * 0.4f - st, -s * 0.32f, s * 0.06f, p);
                c.drawCircle(-s * 0.4f + st, s * 0.32f, s * 0.06f, p);
            }
            c.restore();
        }

        @Override
        public boolean onKeyDown(int code, KeyEvent e) {
            if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) return super.onKeyDown(code, e);
            hudLeft = 4;
            if (Arcade.isOk(code)) { laser = !laser; hidden = false; newMove(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_UP) { level = Math.min(3, level + 1); newMove(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) { level = Math.max(1, level - 1); newMove(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) return true;
            return super.onKeyDown(code, e);
        }
    }
}
