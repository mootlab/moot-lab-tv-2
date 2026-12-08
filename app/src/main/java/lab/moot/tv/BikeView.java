package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.HashMap;
import java.util.Map;

/**
 * Disegno di una bici gravel (vista laterale), fatto a mano in vettoriale. Le parti si colorano con lo stato della
 * manutenzione: catena, freni, copertoni, pacco pignoni, cavi. Verde ok, arancio tra poco, rosso da fare.
 */
public class BikeView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Map<String, Integer> state = new HashMap<>();
    private int frame = 0xFF3D5A4C;      // verde salvia scuro, tipico delle gravel
    private int accent = 0xFFE3B341;

    public BikeView(Context c) { super(c); }

    /** k = chiave del lavoro (lube, chain, pads, tyres, cassette, cables, sealant…), color = colore dello stato. */
    public void setState(String k, int color) { state.put(k, color); invalidate(); }

    private int st(String k, int def) { Integer c = state.get(k); return c != null ? c : def; }

    @Override
    protected void onDraw(Canvas c) {
        float W = getWidth(), H = getHeight();
        // la bici occupa un riquadro 1000 x 620 in coordinate "di disegno", scalato e centrato
        float s = Math.min(W / 1000f, H / 620f), ox = (W - 1000 * s) / 2, oy = (H - 620 * s) / 2;
        c.save();
        c.translate(ox, oy);
        c.scale(s, s);

        float rearX = 230, frontX = 770, wheelY = 418, R = 175;
        float bbX = 455, bbY = 433;                 // movimento centrale
        float seatTopX = 395, seatTopY = 175;       // attacco sella sul tubo piantone
        float headTopX = 690, headTopY = 150, headBotX = 712, headBotY = 228;

        // ombra a terra
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33000000);
        c.drawOval(new RectF(rearX - R - 20, wheelY + R - 6, frontX + R + 20, wheelY + R + 22), p);

        // ruote: copertone tassellato (colore = stato copertoni), cerchio, raggi, disco freno (colore = pastiglie)
        for (float wx : new float[]{rearX, frontX}) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(30);
            p.setColor(0xFF33373C);
            c.drawCircle(wx, wheelY, R, p);
            p.setStrokeWidth(5);
            p.setColor(st("tyres", 0xFF4A4A4A));
            for (int k = 0; k < 64; k++) {     // tasselli
                double a = Math.toRadians(k * 360.0 / 64);
                c.drawLine(wx + (float) Math.cos(a) * (R + 10), wheelY + (float) Math.sin(a) * (R + 10),
                        wx + (float) Math.cos(a) * (R + 17), wheelY + (float) Math.sin(a) * (R + 17), p);
            }
            p.setStrokeWidth(10);
            p.setColor(0xFF2A2F35);
            c.drawCircle(wx, wheelY, R - 20, p);
            p.setStrokeWidth(2.2f);
            p.setColor(0xFF7D8790);
            for (int k = 0; k < 24; k++) {
                double a = Math.toRadians(k * 15 + (k % 2) * 4);
                c.drawLine(wx, wheelY, wx + (float) Math.cos(a) * (R - 25), wheelY + (float) Math.sin(a) * (R - 25), p);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(9);
            p.setColor(st("pads", 0xFF9AA4AE));
            c.drawCircle(wx, wheelY, 44, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF3A3F45);
            c.drawCircle(wx, wheelY, 16, p);
        }

        // trasmissione: pacco pignoni, corona, catena (colore = lubrificazione/usura)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(8);
        p.setColor(st("cassette", 0xFF9AA4AE));
        c.drawCircle(rearX, wheelY, 34, p);
        p.setStrokeWidth(10);
        p.setColor(0xFF2E3338);
        c.drawCircle(bbX, bbY, 56, p);
        int chain = st("lube", st("chain", 0xFFB0B8C0));
        p.setStrokeWidth(6);
        p.setColor(chain);
        c.drawLine(rearX, wheelY - 38, bbX, bbY - 60, p);
        c.drawLine(rearX, wheelY + 38, bbX, bbY + 60, p);

        // telaio
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(frame);
        p.setStrokeWidth(26);
        c.drawLine(bbX, bbY, headBotX, headBotY, p);          // tubo obliquo
        p.setStrokeWidth(22);
        c.drawLine(seatTopX, seatTopY, bbX, bbY, p);          // piantone
        c.drawLine(seatTopX + 8, seatTopY + 20, headTopX, headTopY + 10, p);  // orizzontale (leggermente inclinato)
        p.setStrokeWidth(16);
        c.drawLine(bbX, bbY, rearX, wheelY, p);               // foderi bassi
        c.drawLine(seatTopX + 10, seatTopY + 40, rearX, wheelY, p);  // foderi alti
        p.setStrokeWidth(24);
        c.drawLine(headTopX, headTopY, headBotX, headBotY, p);   // tubo sterzo
        // forcella
        p.setStrokeWidth(15);
        Path fork = new Path();
        fork.moveTo(headBotX, headBotY);
        fork.quadTo(headBotX + 30, wheelY - 70, frontX, wheelY);
        c.drawPath(fork, p);

        // dettaglio accento sul tubo obliquo (striscia)
        p.setStrokeWidth(6);
        p.setColor(accent);
        float t1 = 0.45f, t2 = 0.62f;
        c.drawLine(bbX + (headBotX - bbX) * t1, bbY + (headBotY - bbY) * t1, bbX + (headBotX - bbX) * t2, bbY + (headBotY - bbY) * t2, p);

        // reggisella e sella
        p.setColor(0xFF1E2226);
        p.setStrokeWidth(13);
        c.drawLine(seatTopX, seatTopY, seatTopX - 18, seatTopY - 62, p);
        p.setStyle(Paint.Style.FILL);
        Path saddle = new Path();
        saddle.moveTo(seatTopX - 95, seatTopY - 72);
        saddle.quadTo(seatTopX - 30, seatTopY - 92, seatTopX + 45, seatTopY - 70);
        saddle.lineTo(seatTopX + 40, seatTopY - 60);
        saddle.quadTo(seatTopX - 30, seatTopY - 66, seatTopX - 90, seatTopY - 58);
        saddle.close();
        c.drawPath(saddle, p);

        // attacco e manubrio drop (svasato, da gravel)
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(14);
        p.setColor(0xFF1E2226);
        c.drawLine(headTopX, headTopY, headTopX + 70, headTopY - 18, p);
        Path bar = new Path();
        bar.moveTo(headTopX + 70, headTopY - 18);
        bar.quadTo(headTopX + 130, headTopY - 20, headTopX + 128, headTopY + 30);
        bar.quadTo(headTopX + 124, headTopY + 78, headTopX + 82, headTopY + 82);
        c.drawPath(bar, p);
        // leve/comandi
        p.setStrokeWidth(10);
        p.setColor(0xFF2E3338);
        c.drawLine(headTopX + 118, headTopY - 10, headTopX + 128, headTopY + 42, p);
        // cavi (colore = stato cavi/spurgo)
        p.setStrokeWidth(3.5f);
        p.setColor(st("cables", 0xFF5F6A74));
        Path cab = new Path();
        cab.moveTo(headTopX + 118, headTopY);
        cab.quadTo(headTopX + 60, headTopY + 60, headTopX - 10, headTopY + 40);
        c.drawPath(cab, p);

        // pedivella e pedale
        p.setStrokeWidth(14);
        p.setColor(0xFF2E3338);
        c.drawLine(bbX, bbY, bbX + 52, bbY + 82, p);
        p.setStrokeWidth(10);
        c.drawLine(bbX + 32, bbY + 86, bbX + 74, bbY + 80, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF454B52);
        c.drawCircle(bbX, bbY, 20, p);

        // borraccia (tocco gravel)
        p.setColor(0xFFE8E2D0);
        c.save();
        c.rotate(-58, 560, 370);
        c.drawRoundRect(new RectF(520, 355, 610, 385), 12, 12, p);
        c.restore();
        c.restore();
    }
}
