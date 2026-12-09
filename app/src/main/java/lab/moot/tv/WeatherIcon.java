package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Icona del meteo disegnata a mano (nitida a ogni dimensione, niente emoji):
 * sole giallo / arancio se fa caldo / rosso se è bollente, luna di notte, nuvole, nebbia,
 * pioviggine, pioggia debole / forte, neve, gelicidio, temporale, grandine, e il cristallo di ghiaccio sotto zero.
 */
final class WeatherIcon extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int code = 0;
    private boolean day = true;
    private double temp = 15;

    WeatherIcon(Context c) { super(c); }

    void set(int code, boolean isDay, double temp) {
        this.code = code; this.day = isDay; this.temp = temp;
        setContentDescription(Weather.desc(code));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight());
        if (s <= 0) return;
        c.save();
        c.translate((getWidth() - s) / 2f, (getHeight() - s) / 2f);
        boolean clear = code == 0, partly = code == 1 || code == 2, fog = code == 45 || code == 48;
        boolean storm = code >= 95, hail = code == 96 || code == 99;
        boolean snow = (code >= 71 && code <= 77) || code == 85 || code == 86;
        boolean freezing = code == 56 || code == 57 || code == 66 || code == 67 || code == 48;
        boolean drizzle = code >= 51 && code <= 57;
        boolean rain = (code >= 61 && code <= 67) || (code >= 80 && code <= 82);
        int heavy = (code == 55 || code == 65 || code == 67 || code == 75 || code == 82 || code == 86 || code == 99) ? 2
                : (code == 53 || code == 63 || code == 73 || code == 81 || code == 96) ? 1 : 0;

        if (clear) { if (day) sun(c, s * 0.5f, s * 0.5f, s * 0.42f); else moon(c, s * 0.5f, s * 0.5f, s * 0.34f); }
        else if (partly) {
            if (day) sun(c, s * 0.36f, s * 0.34f, s * 0.28f); else moon(c, s * 0.36f, s * 0.34f, s * 0.22f);
            cloud(c, s * 0.56f, s * 0.62f, s * 0.68f, 0xFFDCE3EC);
        } else if (fog) {
            cloud(c, s * 0.5f, s * 0.42f, s * 0.7f, 0xFFB8C2CE);
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(s * 0.055f); p.setColor(0xFFAEB8C4);
            for (int i = 0; i < 3; i++) { float y = s * (0.68f + i * 0.1f), x0 = s * (0.16f + (i % 2) * 0.08f); c.drawLine(x0, y, s * 0.84f - (i == 1 ? s * 0.08f : 0), y, p); }
            p.setStyle(Paint.Style.FILL);
        } else {
            int cc = storm ? 0xFF6E7B8C : (rain && heavy == 2) || snow && heavy == 2 ? 0xFF8C98A8 : 0xFFD3DAE3;
            if (code == 3 && !storm) { cloud(c, s * 0.38f, s * 0.42f, s * 0.5f, 0xFFA9B4C2); }
            cloud(c, s * 0.52f, s * (code == 3 ? 0.56f : 0.44f), s * 0.78f, cc);
            float top = s * 0.66f;
            if (storm) bolt(c, s * 0.5f, top - s * 0.04f, s);
            if (hail) { p.setColor(0xFFF2F6FA); for (int i = 0; i < 4; i++) c.drawCircle(s * (0.26f + i * 0.16f), top + s * ((i % 2) * 0.1f + 0.1f), s * 0.045f, p); }
            else if (storm || rain) drops(c, s, top, heavy == 2 ? 5 : heavy == 1 ? 4 : 2, heavy == 2 ? 0.2f : 0.13f, 0xFF5AA9F0);
            else if (drizzle) { p.setColor(0xFF7CBCF2); for (int i = 0; i < (heavy + 3); i++) c.drawCircle(s * (0.28f + i * 0.13f), top + s * ((i % 2) * 0.09f + 0.08f), s * 0.028f, p); }
            else if (snow) { for (int i = 0; i < (heavy == 2 ? 4 : heavy == 1 ? 3 : 2); i++) flake(c, s * (0.3f + i * (heavy == 2 ? 0.14f : 0.2f)), top + s * ((i % 2) * 0.1f + 0.12f), s * 0.07f, 0xFFFFFFFF); }
        }
        // sotto zero (o gelicidio): cristallo di ghiaccio azzurro in basso a destra
        if (temp <= 0.5 || freezing) {
            p.setColor(0xCC0B1A2A); c.drawCircle(s * 0.84f, s * 0.84f, s * 0.15f, p);
            flake(c, s * 0.84f, s * 0.84f, s * 0.11f, 0xFF8FDBFF);
        }
        c.restore();
    }

    private void sun(Canvas c, float x, float y, float r) {
        int col = temp >= 35 ? 0xFFFF4B3A : temp >= 30 ? 0xFFFF9A2E : 0xFFFFCF3F;
        int glow = temp >= 35 ? 0x33FF4B3A : temp >= 30 ? 0x33FF9A2E : 0x26FFCF3F;
        p.setStyle(Paint.Style.FILL);
        p.setColor(glow); c.drawCircle(x, y, r * 0.95f, p);
        p.setColor(col); c.drawCircle(x, y, r * 0.5f, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(r * 0.11f);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            c.drawLine(x + (float) Math.cos(a) * r * 0.66f, y + (float) Math.sin(a) * r * 0.66f, x + (float) Math.cos(a) * r * 0.9f, y + (float) Math.sin(a) * r * 0.9f, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void moon(Canvas c, float x, float y, float r) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x22E8EEF8); c.drawCircle(x, y, r * 1.3f, p);
        Path a = new Path(), b = new Path();
        a.addCircle(x, y, r, Path.Direction.CW);
        b.addCircle(x + r * 0.55f, y - r * 0.35f, r * 0.85f, Path.Direction.CW);
        a.op(b, Path.Op.DIFFERENCE);
        p.setColor(0xFFF1E9C6); c.drawPath(a, p);
    }

    private void cloud(Canvas c, float cx, float cy, float w, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        float h = w * 0.36f;
        path.reset();
        RectF base = new RectF(cx - w / 2f, cy - h * 0.15f, cx + w / 2f, cy + h * 0.55f);
        path.addRoundRect(base, h * 0.35f, h * 0.35f, Path.Direction.CW);
        path.addCircle(cx - w * 0.2f, cy, h * 0.5f, Path.Direction.CW);
        path.addCircle(cx + w * 0.08f, cy - h * 0.3f, h * 0.68f, Path.Direction.CW);
        path.addCircle(cx + w * 0.3f, cy + h * 0.05f, h * 0.42f, Path.Direction.CW);
        c.drawPath(path, p);
    }

    private void drops(Canvas c, float s, float top, int n, float len, int col) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(s * 0.045f); p.setColor(col);
        for (int i = 0; i < n; i++) {
            float x = s * (0.24f + i * (0.56f / Math.max(1, n - 1))), y = top + s * ((i % 2) * 0.07f + 0.05f);
            c.drawLine(x, y, x - s * len * 0.35f, y + s * len, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void flake(Canvas c, float x, float y, float r, int col) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(Math.max(1.5f, r * 0.22f)); p.setColor(col);
        for (int i = 0; i < 3; i++) {
            double a = Math.PI / 3 * i + Math.PI / 6;
            float dx = (float) Math.cos(a) * r, dy = (float) Math.sin(a) * r;
            c.drawLine(x - dx, y - dy, x + dx, y + dy, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void bolt(Canvas c, float x, float y, float s) {
        path.reset();
        path.moveTo(x + s * 0.03f, y);
        path.lineTo(x - s * 0.1f, y + s * 0.18f);
        path.lineTo(x - s * 0.01f, y + s * 0.18f);
        path.lineTo(x - s * 0.07f, y + s * 0.33f);
        path.lineTo(x + s * 0.11f, y + s * 0.12f);
        path.lineTo(x + s * 0.02f, y + s * 0.12f);
        path.close();
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFD43B);
        c.drawPath(path, p);
    }
}
