package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Calendar;
import java.util.Random;

/**
 * Sfondo vivo della home, sopra al wallpaper: segue il meteo vero di Verona e l'ora.
 * Pioggia che scende, neve con fiocchi e un velo di ghiaccio, sole con alone di giorno, stelle di notte,
 * nebbia, lampi col temporale. Leggero (poche decine di particelle, ~25 fps) per non rallentare la chiavetta.
 */
public class WeatherFx extends View {

    private static final int NONE = 0, RAIN = 1, SNOW = 2, STORM = 3, FOG = 4, CLEAR = 5, CLOUDS = 6;
    private int kind = NONE;
    private boolean day = true, ice;
    private float[] px = new float[0], py, pv, ps;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private long flashUntil, nextFlash;
    private int w, h;
    private boolean enabled = Prefs.bool("weatherFx", true);

    public WeatherFx(Context c) { super(c); setWillNotDraw(false); }

    /** Codice meteo WMO di Open-Meteo, giorno/notte e temperatura (per il ghiaccio sotto zero). */
    public void set(int code, boolean isDay, double temp) {
        int k;
        if (code >= 95) k = STORM;
        else if ((code >= 71 && code <= 77) || code == 85 || code == 86) k = SNOW;
        else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) k = RAIN;
        else if (code == 45 || code == 48) k = FOG; // nebbia (frequente a Verona d'inverno)
        else if (code <= 1) k = CLEAR;
        else k = CLOUDS;
        boolean changed = k != kind || isDay != day;
        kind = k; day = isDay; ice = temp <= 0.5;
        if (changed) seed();
        invalidate();
    }

    private void seed() {
        int n = kind == RAIN ? 70 : kind == STORM ? 90 : kind == SNOW ? 55 : kind == CLEAR && !day ? 45 : kind == FOG ? 6 : 0;
        px = new float[n]; py = new float[n]; pv = new float[n]; ps = new float[n];
        for (int i = 0; i < n; i++) reset(i, true);
    }

    private void reset(int i, boolean anywhere) {
        if (w == 0) { px[i] = 0; py[i] = 0; return; }
        px[i] = rnd.nextFloat() * w;
        py[i] = anywhere ? rnd.nextFloat() * h : -20;
        switch (kind) {
            case RAIN: case STORM: pv[i] = h / 40f * (0.8f + rnd.nextFloat() * 0.6f); ps[i] = h / 40f * (0.6f + rnd.nextFloat()); break;
            case SNOW: pv[i] = h / 500f * (0.6f + rnd.nextFloat()); ps[i] = 2f + rnd.nextFloat() * 4f; break;
            case FOG: pv[i] = 0.3f + rnd.nextFloat() * 0.5f; ps[i] = h * (0.25f + rnd.nextFloat() * 0.3f); py[i] = h * (0.2f + rnd.nextFloat() * 0.7f); break;
            default: pv[i] = rnd.nextFloat() * 6.28f; ps[i] = 1f + rnd.nextFloat() * 1.8f; py[i] = rnd.nextFloat() * h * 0.6f;
        }
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) { w = nw; h = nh; seed(); }

    @Override
    protected void onDraw(Canvas c) {
        if (!enabled || w == 0) return;
        long now = System.currentTimeMillis();
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        // velo del momento della giornata: alba/tramonto caldi, notte blu
        if (!day) c.drawColor(Color.argb(40, 5, 10, 35));
        else if (hour < 9 || hour >= 17) c.drawColor(Color.argb(22, 255, 140, 60));
        switch (kind) {
            case CLEAR:
                if (day) {
                    p.setShader(new RadialGradient(w * 0.85f, h * 0.12f, h * 0.55f, Color.argb(70, 255, 210, 90), Color.TRANSPARENT, Shader.TileMode.CLAMP));
                    c.drawRect(0, 0, w, h, p);
                    p.setShader(null);
                } else {
                    for (int i = 0; i < px.length; i++) {
                        float tw = (float) (0.5 + 0.5 * Math.sin(now / 700.0 + pv[i]));
                        p.setColor(Color.argb((int) (60 + 140 * tw), 255, 255, 255));
                        c.drawCircle(px[i], py[i], ps[i], p);
                    }
                }
                break;
            case CLOUDS:
                p.setShader(new LinearGradient(0, 0, 0, h * 0.45f, Color.argb(day ? 35 : 14, 150, 160, 175), Color.TRANSPARENT, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h * 0.45f, p);
                p.setShader(null);
                break;
            case FOG:
                for (int i = 0; i < px.length; i++) {
                    px[i] += pv[i];
                    if (px[i] - ps[i] * 2 > w) px[i] = -ps[i] * 2;
                    // nebbia discreta: non deve schiarire lo sfondo scelto (antracite, nero…), soprattutto di sera
                    p.setShader(new RadialGradient(px[i], py[i], ps[i] * 2, day ? Color.argb(20, 190, 195, 205) : Color.argb(11, 120, 130, 150), Color.TRANSPARENT, Shader.TileMode.CLAMP));
                    c.drawCircle(px[i], py[i], ps[i] * 2, p);
                }
                p.setShader(null);
                break;
            case RAIN: case STORM:
                c.drawColor(Color.argb(30, 20, 30, 50));
                p.setStrokeWidth(Math.max(1.5f, w / 1200f));
                p.setColor(Color.argb(95, 170, 200, 255));
                for (int i = 0; i < px.length; i++) {
                    c.drawLine(px[i], py[i], px[i] - ps[i] * 0.18f, py[i] + ps[i], p);
                    py[i] += pv[i]; px[i] -= pv[i] * 0.18f;
                    if (py[i] > h) reset(i, false);
                }
                if (kind == STORM) {
                    if (now > nextFlash) { flashUntil = now + 120; nextFlash = now + 6000 + rnd.nextInt(9000); }
                    if (now < flashUntil) c.drawColor(Color.argb(70, 230, 235, 255));
                }
                break;
            case SNOW:
                p.setColor(Color.argb(200, 255, 255, 255));
                for (int i = 0; i < px.length; i++) {
                    c.drawCircle(px[i], py[i], ps[i], p);
                    py[i] += pv[i] * (1 + ps[i] / 4);
                    px[i] += (float) Math.sin((now / 900.0) + i) * 0.6f;
                    if (py[i] > h) reset(i, false);
                }
                break;
        }
        // ghiaccio: brina sugli angoli bassi quando si è sotto zero
        if (ice && (kind == SNOW || kind == CLEAR || kind == CLOUDS || kind == FOG)) {
            p.setShader(new LinearGradient(0, h, 0, h * 0.86f, day ? Color.argb(38, 200, 230, 255) : Color.argb(20, 150, 190, 230), Color.TRANSPARENT, Shader.TileMode.CLAMP));
            c.drawRect(0, h * 0.86f, w, h, p);
            p.setShader(null);
        }
        if (kind == RAIN || kind == STORM || kind == SNOW || kind == FOG || (kind == CLEAR && !day)) postInvalidateDelayed(40);
    }
}
