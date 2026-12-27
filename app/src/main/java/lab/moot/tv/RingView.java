package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Anello di avanzamento con un testo o un'icona al centro. */
public class RingView extends View {
    private float pct;
    private int color = 0xFF7CC0FF;
    private String big = "", small = "";
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public RingView(Context c) { super(c); }
    public RingView set(float pct, int color, String big, String small) { this.pct = Math.max(0, Math.min(100, pct)); this.color = color; this.big = big; this.small = small; invalidate(); return this; }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()), w = s * 0.09f, x = (getWidth() - s) / 2, y = (getHeight() - s) / 2;
        RectF r = new RectF(x + w, y + w, x + s - w, y + s - w);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(0x22FFFFFF); c.drawArc(r, 0, 360, false, p);
        p.setColor(color); if (pct > 0) c.drawArc(r, -90, 3.6f * pct, false, p);
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setColor(0xFFFFFFFF); p.setTextSize(s * (small.isEmpty() ? 0.34f : big.length() > 4 ? 0.19f : 0.24f));
        c.drawText(big, x + s / 2, y + s * (small.isEmpty() ? 0.62f : 0.53f), p);
        if (!small.isEmpty()) { p.setTypeface(Typeface.DEFAULT); p.setColor(0xFF9FB9EA); p.setTextSize(s * 0.1f); c.drawText(small, x + s / 2, y + s * 0.67f, p); }
    }
}
