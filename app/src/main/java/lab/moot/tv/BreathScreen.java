package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 🫁 Cinque minuti di respiro guidato: 4 secondi dentro, 6 fuori. */
public class BreathScreen extends Screen {
    private Ball ball;

    public BreathScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🫁 Sciogli la tensione", "Cinque minuti: 4 secondi dentro, 6 fuori", 0xFFFFD43B));
        ball = new Ball(a);
        main.addView(ball, Ui.weightV(1));
        TextView t = Ui.text(a, "Una mano sulla pancia: lascia che si gonfi da sola, senza spingere. Fuori l'aria piano dalla bocca, molla spalle e mandibola. Con dolore fermati.", 16, 0xFFC8D6F3);
        t.setGravity(Gravity.CENTER);
        main.addView(t);
        return root;
    }
    @Override public void onHide() { super.onHide(); if (ball != null) ball.on = false; }
    @Override public void onShow() { super.onShow(); if (ball != null) { ball.on = true; ball.invalidate(); } }

    private static final class Ball extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long t0 = System.currentTimeMillis();
        boolean on = true;
        Ball(Context c) { super(c); }
        @Override
        protected void onDraw(Canvas c) {
            double s = (System.currentTimeMillis() - t0) / 1000.0, k = s % 10;
            boolean end = s >= 300;
            double q = end ? 0.5 : k < 4 ? k / 4 : 1 - (k - 4) / 6;
            float e = (float) (0.5 - Math.cos(Math.PI * q) / 2), m = Math.min(getWidth(), getHeight()) / 2f, r = m * (0.42f + 0.53f * e), x = getWidth() / 2f, y = getHeight() / 2f;
            p.setShader(new RadialGradient(x, y, r, new int[]{0xFFB9A24A, 0xFF2447B8}, new float[]{0, 1}, Shader.TileMode.CLAMP));
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, r, p);
            p.setShader(null); p.setColor(0xFFFFFFFF); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextSize(m * 0.17f);
            c.drawText(end ? "Fatto 👏" : k < 4 ? "Inspira" : "Espira", x, y, p);
            int l = (int) Math.max(0, Math.ceil(300 - s));
            p.setTextSize(m * 0.1f); c.drawText(l / 60 + ":" + (l % 60 < 10 ? "0" : "") + l % 60, x, y + m * 0.17f, p);
            if (on && !end) postInvalidateDelayed(40);
        }
    }
}
