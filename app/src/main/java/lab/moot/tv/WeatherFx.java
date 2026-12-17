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
import java.util.TimeZone;

/**
 * Sfondo vivo della home, sopra al wallpaper: segue il cielo vero di Verona est (37132).
 * Resta scuro come il tema; di giorno la parte alta schiarisce appena (in base all'altezza del sole, calcolata qui),
 * all'alba e al tramonto prende un velo caldo, la sera e la notte si scurisce piano piano.
 * Pioggia, neve e grandine scendono solo nella fascia alta e sfumano verso il centro, così non disturbano le schede.
 * Leggero: poche particelle, shader preparati una volta, ~30 fps solo quando c'è qualcosa che si muove.
 */
public class WeatherFx extends View {

    private static final int NONE = 0, RAIN = 1, SNOW = 2, STORM = 3, FOG = 4, CLEAR = 5, CLOUDS = 6, HAIL = 7;
    private static final double LAT = 45.43, LON = 11.04;
    private int kind = NONE;
    private boolean ice;
    private float[] px = new float[0], py, pv, ps;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sky = new Paint();
    private final Random rnd = new Random();
    private long flashUntil, nextFlash, skyAt;
    private int w, h, band;
    private double elev = 30;
    private Shader skyShader, warmShader, sunShader, iceShader;
    private int nightAlpha;
    private boolean enabled = Prefs.bool("weatherFx", true);

    public WeatherFx(Context c) { super(c); setWillNotDraw(false); }

    /** Codice meteo WMO di Open-Meteo e temperatura (per il ghiaccio sotto zero). Il giorno/notte lo calcolo dal sole. */
    public void set(int code, boolean isDay, double temp) {
        int k;
        if (code == 96 || code == 99) k = HAIL;                 // temporale con grandine
        else if (code >= 95) k = STORM;
        else if ((code >= 71 && code <= 77) || code == 85 || code == 86) k = SNOW;
        else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) k = RAIN;
        else if (code == 45 || code == 48) k = FOG;              // nebbia (frequente a Verona d'inverno)
        else if (code <= 1) k = CLEAR;
        else k = CLOUDS;
        boolean changed = k != kind;
        kind = k; ice = temp <= 0.5;
        if (changed) seed();
        skyAt = 0;
        invalidate();
    }

    /** Altezza del sole in gradi su Verona, adesso (formula astronomica semplice, errore < 1°). */
    static double sunElevation(long ms) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(ms);
        int n = c.get(Calendar.DAY_OF_YEAR);
        double hour = c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60.0;
        double g = 2 * Math.PI / 365 * (n - 1 + (hour - 12) / 24);
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g) - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        double eot = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g) - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double solarMin = hour * 60 + eot + 4 * LON;
        double ha = Math.toRadians(solarMin / 4 - 180);
        double lat = Math.toRadians(LAT);
        return Math.toDegrees(Math.asin(Math.sin(lat) * Math.sin(decl) + Math.cos(lat) * Math.cos(decl) * Math.cos(ha)));
    }

    private void seed() {
        int n = kind == RAIN ? 55 : kind == STORM ? 70 : kind == SNOW ? 45 : kind == HAIL ? 40 : kind == CLEAR && elev < -6 ? 40 : kind == FOG ? 5 : 0;
        px = new float[n]; py = new float[n]; pv = new float[n]; ps = new float[n];
        for (int i = 0; i < n; i++) reset(i, true);
    }

    private void reset(int i, boolean anywhere) {
        if (w == 0) { px[i] = 0; py[i] = 0; return; }
        px[i] = rnd.nextFloat() * w;
        py[i] = anywhere ? rnd.nextFloat() * band : -20;
        switch (kind) {
            case RAIN: case STORM: pv[i] = h / 55f * (0.8f + rnd.nextFloat() * 0.6f); ps[i] = h / 50f * (0.6f + rnd.nextFloat()); break;
            case HAIL: pv[i] = h / 45f * (0.9f + rnd.nextFloat() * 0.5f); ps[i] = 2.2f + rnd.nextFloat() * 2.6f; break;
            case SNOW: pv[i] = h / 700f * (0.6f + rnd.nextFloat()); ps[i] = 2f + rnd.nextFloat() * 3.5f; break;
            case FOG: pv[i] = 0.3f + rnd.nextFloat() * 0.5f; ps[i] = h * (0.25f + rnd.nextFloat() * 0.3f); py[i] = h * (0.1f + rnd.nextFloat() * 0.35f); break;
            default: pv[i] = rnd.nextFloat() * 6.28f; ps[i] = 1f + rnd.nextFloat() * 1.6f; py[i] = rnd.nextFloat() * h * 0.45f;
        }
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) { w = nw; h = nh; band = (int) (h * 0.5f); skyAt = 0; seed(); }

    /** Prepara il cielo una volta al minuto: niente oggetti nuovi a ogni fotogramma. */
    private void prepareSky(long now) {
        if (now - skyAt < 60_000 && skyShader != null) return;
        skyAt = now;
        double e = sunElevation(now);
        boolean wasNight = elev < -6;
        elev = e;
        if ((elev < -6) != wasNight && kind == CLEAR) seed();
        double day = Math.max(0, Math.min(1, (e + 4) / 28.0));          // 0 di notte, 1 col sole alto
        boolean overcast = kind == RAIN || kind == STORM || kind == HAIL || kind == SNOW || kind == FOG || kind == CLOUDS;
        int top = overcast ? Color.argb((int) (10 + 34 * day), 120, 130, 145) : Color.argb((int) (8 + 46 * day), 70, 120, 190);
        skyShader = new LinearGradient(0, 0, 0, h * 0.55f, top, Color.TRANSPARENT, Shader.TileMode.CLAMP);
        // alba e tramonto: velo caldo vicino all'orizzonte (sole tra -6° e +8°)
        double warm = e > -6 && e < 8 ? 1 - Math.abs(e - 1) / 7 : 0;
        warmShader = warm > 0.05 ? new LinearGradient(0, h * 0.05f, 0, h * 0.6f, Color.argb((int) (34 * warm), 255, 130, 60), Color.TRANSPARENT, Shader.TileMode.CLAMP) : null;
        // dalla sera alla notte fonda lo sfondo si scurisce piano piano
        nightAlpha = e >= 0 ? 0 : (int) Math.min(70, -e * 4);
        sunShader = kind == CLEAR && e > 3 ? new RadialGradient(w * 0.85f, h * 0.08f, h * 0.5f, Color.argb((int) (20 + 40 * day), 255, 210, 90), Color.TRANSPARENT, Shader.TileMode.CLAMP) : null;
        iceShader = new LinearGradient(0, h, 0, h * 0.86f, e > 0 ? Color.argb(38, 200, 230, 255) : Color.argb(20, 150, 190, 230), Color.TRANSPARENT, Shader.TileMode.CLAMP);
    }

    /** sfuma le particelle verso il basso della fascia alta */
    private int fade(float y, int alpha) { float f = 1f - Math.max(0f, Math.min(1f, y / band)); return (int) (alpha * f * f); }

    @Override
    protected void onDraw(Canvas c) {
        if (!enabled || w == 0) return;
        long now = System.currentTimeMillis();
        prepareSky(now);
        if (nightAlpha > 0) c.drawColor(Color.argb(nightAlpha, 3, 6, 18));
        sky.setShader(skyShader);
        c.drawRect(0, 0, w, h * 0.55f, sky);
        if (warmShader != null) { sky.setShader(warmShader); c.drawRect(0, 0, w, h * 0.6f, sky); }
        boolean anim = false;
        switch (kind) {
            case CLEAR:
                if (sunShader != null) { sky.setShader(sunShader); c.drawRect(0, 0, w, h * 0.6f, sky); }
                else if (elev < -6) {
                    for (int i = 0; i < px.length; i++) {
                        float tw = (float) (0.5 + 0.5 * Math.sin(now / 900.0 + pv[i]));
                        p.setColor(Color.argb((int) (50 + 120 * tw), 255, 255, 255));
                        c.drawCircle(px[i], py[i], ps[i], p);
                    }
                    anim = true;
                }
                break;
            case FOG:
                for (int i = 0; i < px.length; i++) {
                    px[i] += pv[i];
                    if (px[i] - ps[i] * 2 > w) px[i] = -ps[i] * 2;
                    p.setColor(Color.argb(elev > 0 ? 14 : 8, 190, 195, 205));
                    c.drawCircle(px[i], py[i], ps[i] * 1.6f, p);
                }
                anim = true;
                break;
            case RAIN: case STORM:
                p.setStrokeWidth(Math.max(1.5f, w / 1300f));
                for (int i = 0; i < px.length; i++) {
                    p.setColor(Color.argb(fade(py[i], 110), 170, 200, 255));
                    c.drawLine(px[i], py[i], px[i] - ps[i] * 0.18f, py[i] + ps[i], p);
                    py[i] += pv[i]; px[i] -= pv[i] * 0.18f;
                    if (py[i] > band) reset(i, false);
                }
                if (kind == STORM) {
                    if (now > nextFlash) { flashUntil = now + 110; nextFlash = now + 7000 + rnd.nextInt(9000); }
                    if (now < flashUntil) { p.setColor(Color.argb(55, 230, 235, 255)); c.drawRect(0, 0, w, band, p); }
                }
                anim = true;
                break;
            case HAIL:
                for (int i = 0; i < px.length; i++) {
                    p.setColor(Color.argb(fade(py[i], 230), 235, 245, 255));
                    c.drawCircle(px[i], py[i], ps[i], p);
                    py[i] += pv[i]; px[i] += (rnd.nextFloat() - 0.5f) * 1.2f;
                    if (py[i] > band) reset(i, false);
                }
                if (now > nextFlash) { flashUntil = now + 90; nextFlash = now + 9000 + rnd.nextInt(8000); }
                if (now < flashUntil) { p.setColor(Color.argb(45, 230, 235, 255)); c.drawRect(0, 0, w, band, p); }
                anim = true;
                break;
            case SNOW:
                for (int i = 0; i < px.length; i++) {
                    p.setColor(Color.argb(fade(py[i], 210), 255, 255, 255));
                    c.drawCircle(px[i], py[i], ps[i], p);
                    py[i] += pv[i] * (1 + ps[i] / 4);
                    px[i] += (float) Math.sin((now / 900.0) + i) * 0.6f;
                    if (py[i] > band) reset(i, false);
                }
                anim = true;
                break;
        }
        // ghiaccio: brina in basso quando si è sotto zero
        if (ice && (kind == SNOW || kind == CLEAR || kind == CLOUDS || kind == FOG)) { sky.setShader(iceShader); c.drawRect(0, h * 0.86f, w, h, sky); }
        sky.setShader(null);
        postInvalidateDelayed(anim ? (kind == CLEAR || kind == FOG ? 66 : 33) : 60_000);
    }
}
