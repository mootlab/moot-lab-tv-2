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
    static final int NONE = 0, MADONNA = 1, TREE = 2, FIREWORKS = 3, BEFANA = 4, FERRAGOSTO = 5, CAKE = 6,
            LUCIA = 7, XMAS = 8, HEART = 9, MASK = 10, TIE = 11, EGG = 12, FLAG = 13, FLOWERS = 14, FISH = 15, PUMPKIN = 16, RINGS = 17, MEMORIAL = 18;
    private static final Set<String> cakes = new HashSet<>(), rings = new HashSet<>();

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random rnd = new Random();
    private int kind = NONE;
    private final float[][] sparks = new float[3][];
    private final long[] born = new long[3];

    FestiveView(Context c) { super(c); }

    static void setCakes(Iterable<String> mds) { cakes.clear(); for (String s : mds) cakes.add(s); }
    static void setRings(Iterable<String> mds) { rings.clear(); for (String s : mds) rings.add(s); }

    /** In ricordo: [MM-GG, nome, anno di nascita]. Tortina con una candelina, il nome e gli anni con un cuoricino. */
    private static final java.util.List<String[]> memorials = new java.util.ArrayList<>();
    private static String[] memToday;
    static void setMemorials(java.util.List<String[]> m) { memorials.clear(); memorials.addAll(m); }
    private static String[] memorialFor(Calendar now) {
        String md = String.format(java.util.Locale.ROOT, "%02d-%02d", now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        for (String[] x : memorials) if (x.length >= 3 && md.equals(x[0])) return x;
        return null;
    }
    static String memorialText(Calendar now) {
        String[] x = memorialFor(now);
        if (x == null) return "";
        try { return "🕯  " + x[1] + "  " + (now.get(Calendar.YEAR) - Integer.parseInt(x[2])) + " ❤️"; } catch (Exception e) { return "🕯  " + x[1] + " ❤️"; }
    }

    /** Elezioni: [data ISO, nome]. Il conto alla rovescia compare sotto l'orologio dalla settimana prima. */
    private static final java.util.List<String[]> votes = new java.util.ArrayList<>();
    static void setVotes(java.util.List<String[]> v) { votes.clear(); votes.addAll(v); }
    static String voteText(Calendar now) {
        String today = String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        for (String[] v : votes) {
            try {
                Calendar d = Calendar.getInstance();
                d.clear();
                d.set(Integer.parseInt(v[0].substring(0, 4)), Integer.parseInt(v[0].substring(5, 7)) - 1, Integer.parseInt(v[0].substring(8, 10)));
                int n = dayDiff(d, now);
                if (n < 0 || n > 7) continue;
                if (n == 0) return "🗳  Oggi si vota: " + v[1] + "!";
                if (n == 1) return "🗳  Domani si vota: " + v[1];
                return "🗳  −" + n + " giorni alle elezioni: " + v[1];
            } catch (Exception ignored) { }
        }
        return "";
    }

    static int kindFor(Calendar now) {
        int m = now.get(Calendar.MONTH) + 1, d = now.get(Calendar.DAY_OF_MONTH);
        String md = String.format(java.util.Locale.ROOT, "%02d-%02d", m, d);
        memToday = memorialFor(now);
        if (memToday != null) return MEMORIAL;
        if (rings.contains(md)) return RINGS;
        if (cakes.contains(md)) return CAKE;
        if (m == 12 && d == 8) return MADONNA;
        if (m == 12 && d == 13) return LUCIA;                       // Santa Lucia, la festa dei bambini veronesi
        if (m == 12 && (d == 24 || d == 25 || d == 26)) return XMAS; // albero con i regali sotto
        if (m == 2 && d == 14) return HEART;                        // San Valentino
        if (m == 3 && d == 19) return TIE;                          // Festa del papà
        if ((m == 4 && d == 25) || (m == 6 && d == 2)) return FLAG; // Liberazione e Repubblica
        if (m == 5 && d == 21) return FISH;                         // San Zeno, patrono di Verona (il pesce del suo bastone)
        if (m == 10 && d == 31) return PUMPKIN;                     // Halloween
        // feste mobili: Carnevale (dal Venerdì Gnocolar al Martedì grasso), Pasqua e Pasquetta, Festa della mamma
        Calendar e = Feste.easter(now.get(Calendar.YEAR));
        int diff = dayDiff(now, e);
        if (diff >= -51 && diff <= -47) return MASK;
        if (diff == 0 || diff == 1) return EGG;
        if (m == 5 && now.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && d >= 8 && d <= 14) return FLOWERS;
        if (m == 12 && d >= 9 && d <= 30) return TREE;
        if ((m == 12 && d == 31) || (m == 1 && d == 1)) return FIREWORKS;
        if (m == 1 && d == 6) return BEFANA;
        if (m == 8 && d == 15) return FERRAGOSTO;
        return NONE;
    }

    private static int dayDiff(Calendar a, Calendar b) {
        Calendar x = (Calendar) a.clone(), y = (Calendar) b.clone();
        for (Calendar c : new Calendar[]{x, y}) { c.set(Calendar.HOUR_OF_DAY, 12); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); }
        return (int) Math.round((x.getTimeInMillis() - y.getTimeInMillis()) / 86400000.0);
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
            case LUCIA: lucia(c, s, t); break;
            case XMAS: tree(c, s, t); gifts(c, s); break;
            case HEART: heart(c, s, t); break;
            case MASK: mask(c, s); break;
            case TIE: tie(c, s); break;
            case EGG: egg(c, s); break;
            case FLAG: flag(c, s, t); break;
            case FLOWERS: flowers(c, s); break;
            case FISH: fish(c, s); break;
            case PUMPKIN: pumpkin(c, s, t); break;
            case RINGS: rings(c, s, t); break;
            case MEMORIAL: memorial(c, s, t); break;
        }
        c.restore();
        // animazioni leggere: lucine, fiamme e fuochi (circa 12 fotogrammi al secondo)
        if (kind == TREE || kind == XMAS || kind == FIREWORKS || kind == CAKE || kind == LUCIA || kind == HEART || kind == FLAG || kind == PUMPKIN || kind == RINGS || kind == MEMORIAL) postInvalidateDelayed(kind == FIREWORKS ? 50 : 90);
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

    /** In ricordo: tortina color crema con una sola candelina che tremola piano, gli anni e un cuoricino. Colori caldi, niente festa. */
    private void memorial(Canvas c, float s, long t) {
        p.setStyle(Paint.Style.FILL);
        // alone caldo della candela
        float fl = (float) Math.sin(t / 260.0) * s * 0.006f, pulse = 0.85f + 0.15f * (float) Math.sin(t / 700.0);
        p.setColor(((int) (0x30 * pulse) << 24) | 0xFFC46A); c.drawCircle(s * 0.5f, s * 0.24f, s * 0.2f, p);
        // piattino e tortina
        p.setColor(0xFFB9A894); c.drawOval(new RectF(s * 0.16f, s * 0.84f, s * 0.84f, s * 0.92f), p);
        p.setColor(0xFFE9D8BF); c.drawRoundRect(new RectF(s * 0.22f, s * 0.5f, s * 0.78f, s * 0.88f), s * 0.05f, s * 0.05f, p);
        p.setColor(0xFFF6ECDD); c.drawRect(s * 0.22f, s * 0.5f, s * 0.78f, s * 0.55f, p);
        for (int i = 0; i < 4; i++) c.drawCircle(s * (0.28f + i * 0.147f), s * 0.555f, s * 0.022f, p);
        // gli anni e il cuoricino sul davanti
        int age = 0;
        try { age = Calendar.getInstance().get(Calendar.YEAR) - Integer.parseInt(memToday[2]); } catch (Exception ignored) { }
        p.setColor(0xFF8A5A44); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(s * 0.17f); p.setFakeBoldText(true);
        c.drawText(age > 0 ? String.valueOf(age) : "", s * 0.44f, s * 0.78f, p);
        p.setFakeBoldText(false);
        float hx = s * 0.66f, hy = s * 0.72f, hr = s * 0.035f;
        p.setColor(0xFFD9534F);
        c.drawCircle(hx - hr * 0.9f, hy, hr, p); c.drawCircle(hx + hr * 0.9f, hy, hr, p);
        path.reset(); path.moveTo(hx - hr * 1.9f, hy + hr * 0.3f); path.lineTo(hx + hr * 1.9f, hy + hr * 0.3f); path.lineTo(hx, hy + hr * 2.4f); path.close();
        c.drawPath(path, p);
        // una candelina
        p.setColor(0xFFF5EEDC); c.drawRect(s * 0.48f, s * 0.3f, s * 0.52f, s * 0.5f, p);
        p.setColor(0xFFFFB13B); c.drawOval(new RectF(s * 0.475f + fl, s * 0.2f, s * 0.525f + fl, s * 0.3f), p);
        p.setColor(0xFFFFF3C4); c.drawOval(new RectF(s * 0.488f + fl, s * 0.24f, s * 0.512f + fl, s * 0.295f), p);
    }

    // ---------------------------------------------------------------- altre feste

    /** Santa Lucia: candela accesa e pacchetto, con le stelline (arriva di notte con l'asinello). */
    private void lucia(Canvas c, float s, long t) {
        p.setStyle(Paint.Style.FILL);
        star(c, s * 0.2f, s * 0.2f, s * 0.04f, 0xFFFFE58A);
        star(c, s * 0.82f, s * 0.14f, s * 0.03f, 0xFFFFE58A);
        star(c, s * 0.68f, s * 0.3f, s * 0.025f, 0xFFFFE58A);
        // candela
        p.setColor(0xFFF5EEDC); c.drawRoundRect(new RectF(s * 0.24f, s * 0.42f, s * 0.38f, s * 0.9f), s * 0.02f, s * 0.02f, p);
        float fl = (float) Math.sin(t / 130.0) * s * 0.01f;
        p.setColor(0x44FFB13B); c.drawCircle(s * 0.31f + fl, s * 0.34f, s * 0.09f, p);
        p.setColor(0xFFFFB13B); c.drawOval(new RectF(s * 0.28f + fl, s * 0.27f, s * 0.34f + fl, s * 0.41f), p);
        p.setColor(0xFFFFF3C4); c.drawOval(new RectF(s * 0.295f + fl, s * 0.33f, s * 0.325f + fl, s * 0.405f), p);
        // pacchetto
        giftBox(c, s * 0.48f, s * 0.58f, s * 0.38f, s * 0.32f, 0xFF3C6FD8, 0xFFFFD43B);
    }

    private void giftBox(Canvas c, float x, float y, float w, float h, int box, int ribbon) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(box); c.drawRoundRect(new RectF(x, y, x + w, y + h), w * 0.06f, w * 0.06f, p);
        p.setColor(ribbon);
        c.drawRect(x + w * 0.44f, y, x + w * 0.56f, y + h, p);
        c.drawRect(x, y + h * 0.35f, x + w, y + h * 0.47f, p);
        c.drawOval(new RectF(x + w * 0.22f, y - h * 0.22f, x + w * 0.5f, y + h * 0.04f), p);
        c.drawOval(new RectF(x + w * 0.5f, y - h * 0.22f, x + w * 0.78f, y + h * 0.04f), p);
    }

    private void gifts(Canvas c, float s) {
        giftBox(c, s * 0.08f, s * 0.8f, s * 0.2f, s * 0.14f, 0xFFD64541, 0xFFFFD43B);
        giftBox(c, s * 0.7f, s * 0.78f, s * 0.22f, s * 0.16f, 0xFF3C6FD8, 0xFFF4F8FC);
    }

    private void heartPath(float cx, float cy, float r) {
        path.reset();
        path.moveTo(cx, cy + r * 0.9f);
        path.cubicTo(cx - r * 1.4f, cy - r * 0.1f, cx - r * 0.7f, cy - r * 1.1f, cx, cy - r * 0.45f);
        path.cubicTo(cx + r * 0.7f, cy - r * 1.1f, cx + r * 1.4f, cy - r * 0.1f, cx, cy + r * 0.9f);
        path.close();
    }

    private void heart(Canvas c, float s, long t) {
        float beat = 1f + 0.05f * (float) Math.max(0, Math.sin(t / 160.0));
        p.setStyle(Paint.Style.FILL);
        heartPath(s * 0.5f, s * 0.55f, s * 0.34f * beat);
        p.setColor(0xFFE84D6A); c.drawPath(path, p);
        heartPath(s * 0.4f, s * 0.42f, s * 0.07f);
        p.setColor(0x66FFFFFF); c.drawPath(path, p);
    }

    /** Carnevale: maschera veneziana. */
    private void mask(Canvas c, float s) {
        p.setStyle(Paint.Style.FILL);
        path.reset();
        path.moveTo(s * 0.12f, s * 0.42f);
        path.cubicTo(s * 0.2f, s * 0.3f, s * 0.8f, s * 0.3f, s * 0.88f, s * 0.42f);
        path.cubicTo(s * 0.86f, s * 0.66f, s * 0.6f, s * 0.7f, s * 0.5f, s * 0.58f);
        path.cubicTo(s * 0.4f, s * 0.7f, s * 0.14f, s * 0.66f, s * 0.12f, s * 0.42f);
        path.close();
        p.setColor(0xFFD4AF37); c.drawPath(path, p);
        p.setColor(0xFF0B0F14);
        c.drawOval(new RectF(s * 0.24f, s * 0.42f, s * 0.42f, s * 0.53f), p);
        c.drawOval(new RectF(s * 0.58f, s * 0.42f, s * 0.76f, s * 0.53f), p);
        // piume
        int[] cols = {0xFFE84D8A, 0xFF5AC8FA, 0xFF7CF29C};
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(s * 0.05f);
        for (int i = 0; i < 3; i++) { p.setColor(cols[i]); c.drawLine(s * 0.8f, s * 0.36f, s * (0.72f + i * 0.1f), s * (0.08f + i * 0.04f), p); }
        // bastoncino e coriandoli
        p.setStrokeWidth(s * 0.03f); p.setColor(0xFF8A5A33); c.drawLine(s * 0.86f, s * 0.5f, s * 0.96f, s * 0.9f, p);
        p.setStyle(Paint.Style.FILL);
        int[] conf = {0xFFFFD43B, 0xFFE84D8A, 0xFF5AC8FA, 0xFF7CF29C, 0xFFFF9F43};
        for (int i = 0; i < 10; i++) { p.setColor(conf[i % conf.length]); c.drawCircle(s * (0.1f + (i * 0.37f) % 0.75f), s * (0.72f + (i % 3) * 0.08f), s * 0.018f, p); }
    }

    /** Festa del papà: camicia con la cravatta. */
    private void tie(Canvas c, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFE9EEF5);
        path.reset();
        path.moveTo(s * 0.2f, s * 0.2f); path.lineTo(s * 0.8f, s * 0.2f); path.lineTo(s * 0.86f, s * 0.92f); path.lineTo(s * 0.14f, s * 0.92f); path.close();
        c.drawPath(path, p);
        p.setColor(0xFFCBD5E1);
        path.reset(); path.moveTo(s * 0.32f, s * 0.2f); path.lineTo(s * 0.5f, s * 0.36f); path.lineTo(s * 0.3f, s * 0.38f); path.close(); c.drawPath(path, p);
        path.reset(); path.moveTo(s * 0.68f, s * 0.2f); path.lineTo(s * 0.5f, s * 0.36f); path.lineTo(s * 0.7f, s * 0.38f); path.close(); c.drawPath(path, p);
        p.setColor(0xFF2F5BBF);
        path.reset(); path.moveTo(s * 0.44f, s * 0.3f); path.lineTo(s * 0.56f, s * 0.3f); path.lineTo(s * 0.53f, s * 0.38f); path.lineTo(s * 0.47f, s * 0.38f); path.close(); c.drawPath(path, p);
        path.reset(); path.moveTo(s * 0.47f, s * 0.38f); path.lineTo(s * 0.53f, s * 0.38f); path.lineTo(s * 0.6f, s * 0.78f); path.lineTo(s * 0.5f, s * 0.88f); path.lineTo(s * 0.4f, s * 0.78f); path.close(); c.drawPath(path, p);
        p.setColor(0x55FFFFFF);
        for (int i = 0; i < 4; i++) c.drawRect(s * 0.44f, s * (0.46f + i * 0.09f), s * 0.56f, s * (0.475f + i * 0.09f), p);
    }

    /** Pasqua e Pasquetta: uovo decorato. */
    private void egg(Canvas c, float s) {
        p.setStyle(Paint.Style.FILL);
        RectF r = new RectF(s * 0.24f, s * 0.12f, s * 0.76f, s * 0.9f);
        p.setColor(0xFFFFD6A5); c.drawOval(r, p);
        c.save();
        path.reset(); path.addOval(r, Path.Direction.CW); c.clipPath(path);
        p.setColor(0xFF5AC8FA); c.drawRect(s * 0.2f, s * 0.42f, s * 0.8f, s * 0.5f, p);
        p.setColor(0xFFE84D8A); c.drawRect(s * 0.2f, s * 0.58f, s * 0.8f, s * 0.64f, p);
        p.setColor(0xFF7CF29C);
        for (int i = 0; i < 5; i++) c.drawCircle(s * (0.3f + i * 0.1f), s * 0.33f, s * 0.025f, p);
        for (int i = 0; i < 4; i++) c.drawCircle(s * (0.35f + i * 0.1f), s * 0.74f, s * 0.025f, p);
        c.restore();
        // erbetta
        p.setColor(0xFF4CAF50); c.drawOval(new RectF(s * 0.14f, s * 0.86f, s * 0.86f, s * 0.97f), p);
    }

    /** 25 aprile e 2 giugno: tricolore che sventola. */
    private void flag(Canvas c, float s, long t) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB8C2CE); c.drawRect(s * 0.14f, s * 0.12f, s * 0.18f, s * 0.92f, p);
        int[] cols = {0xFF009246, 0xFFF4F5F0, 0xFFCE2B37};
        float w = s * 0.66f, h = s * 0.42f, x0 = s * 0.18f, y0 = s * 0.16f;
        int strips = 24;
        for (int i = 0; i < strips; i++) {
            float x = x0 + w * i / strips, wave = (float) Math.sin(t / 300.0 + i * 0.35) * s * 0.025f * i / strips;
            p.setColor(cols[i * 3 / strips]);
            c.drawRect(x, y0 + wave, x + w / strips + 1, y0 + h + wave, p);
        }
    }

    /** Festa della mamma: mazzo di fiori. */
    private void flowers(Canvas c, float s) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s * 0.03f); p.setColor(0xFF3E8E41);
        float[][] f = {{0.32f, 0.3f}, {0.5f, 0.2f}, {0.68f, 0.3f}, {0.4f, 0.44f}, {0.6f, 0.44f}};
        for (float[] q : f) c.drawLine(s * q[0], s * q[1], s * 0.5f, s * 0.78f, p);
        p.setStyle(Paint.Style.FILL);
        int[] cols = {0xFFE84D8A, 0xFFFFD43B, 0xFFFF7EB6, 0xFFB57BFF, 0xFFFF9F43};
        for (int k = 0; k < f.length; k++) {
            float x = s * f[k][0], y = s * f[k][1];
            p.setColor(cols[k]);
            for (int i = 0; i < 5; i++) { double a = Math.PI * 2 * i / 5; c.drawCircle(x + (float) Math.cos(a) * s * 0.05f, y + (float) Math.sin(a) * s * 0.05f, s * 0.04f, p); }
            p.setColor(0xFFFFF3C4); c.drawCircle(x, y, s * 0.03f, p);
        }
        // carta del mazzo
        path.reset(); path.moveTo(s * 0.34f, s * 0.6f); path.lineTo(s * 0.66f, s * 0.6f); path.lineTo(s * 0.54f, s * 0.95f); path.lineTo(s * 0.46f, s * 0.95f); path.close();
        p.setColor(0xFFF4E1C1); c.drawPath(path, p);
        p.setColor(0xFFE84D6A); c.drawRect(s * 0.44f, s * 0.7f, s * 0.56f, s * 0.75f, p);
    }

    /** San Zeno: il pesce appeso al bastone del patrono di Verona. */
    private void fish(Canvas c, float s) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(s * 0.035f); p.setColor(0xFF8A6A45);
        c.drawLine(s * 0.22f, s * 0.92f, s * 0.22f, s * 0.12f, p);
        c.drawArc(new RectF(s * 0.22f, s * 0.08f, s * 0.42f, s * 0.28f), 180, 180, false, p);
        p.setStrokeWidth(s * 0.01f); p.setColor(0xFFB8C2CE);
        c.drawLine(s * 0.42f, s * 0.18f, s * 0.6f, s * 0.42f, p);
        p.setStyle(Paint.Style.FILL);
        path.reset();
        path.moveTo(s * 0.6f, s * 0.42f);
        path.cubicTo(s * 0.78f, s * 0.44f, s * 0.82f, s * 0.6f, s * 0.6f, s * 0.78f);
        path.cubicTo(s * 0.48f, s * 0.6f, s * 0.48f, s * 0.48f, s * 0.6f, s * 0.42f);
        path.close();
        p.setColor(0xFF9EC9E8); c.drawPath(path, p);
        path.reset(); path.moveTo(s * 0.6f, s * 0.76f); path.lineTo(s * 0.5f, s * 0.9f); path.lineTo(s * 0.7f, s * 0.9f); path.close();
        c.drawPath(path, p);
        p.setColor(0xFF0B0F14); c.drawCircle(s * 0.63f, s * 0.5f, s * 0.018f, p);
    }

    /** Halloween: zucca con la luce dentro. */
    private void pumpkin(Canvas c, float s, long t) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF3E8E41); c.drawRect(s * 0.47f, s * 0.18f, s * 0.53f, s * 0.32f, p);
        int[] sh = {0xFFE67E22, 0xFFF39C12, 0xFFE67E22};
        for (int i = 0; i < 3; i++) { p.setColor(sh[i]); c.drawOval(new RectF(s * (0.14f + i * 0.18f), s * 0.3f, s * (0.5f + i * 0.18f), s * 0.88f), p); }
        float glow = (float) (0.7 + 0.3 * Math.sin(t / 200.0));
        p.setColor(((int) (glow * 255) << 24) | 0x00FFE066);
        path.reset(); path.moveTo(s * 0.3f, s * 0.5f); path.lineTo(s * 0.4f, s * 0.42f); path.lineTo(s * 0.42f, s * 0.54f); path.close(); c.drawPath(path, p);
        path.reset(); path.moveTo(s * 0.7f, s * 0.5f); path.lineTo(s * 0.6f, s * 0.42f); path.lineTo(s * 0.58f, s * 0.54f); path.close(); c.drawPath(path, p);
        path.reset(); path.moveTo(s * 0.3f, s * 0.64f); path.lineTo(s * 0.7f, s * 0.64f); path.lineTo(s * 0.6f, s * 0.76f); path.lineTo(s * 0.55f, s * 0.7f); path.lineTo(s * 0.5f, s * 0.77f); path.lineTo(s * 0.45f, s * 0.7f); path.lineTo(s * 0.4f, s * 0.76f); path.close(); c.drawPath(path, p);
    }

    /** Anniversario di matrimonio: due fedi d'oro intrecciate, con un luccichio. */
    private void rings(Canvas c, float s, long t) {
        p.setStyle(Paint.Style.FILL);
        heartPath(s * 0.5f, s * 0.2f, s * 0.08f);
        p.setColor(0xFFE84D6A); c.drawPath(path, p);
        p.setStyle(Paint.Style.STROKE);
        float r = s * 0.2f, w = s * 0.07f;
        p.setStrokeWidth(w);
        p.setColor(0xFFC99A2E); c.drawCircle(s * 0.38f, s * 0.6f, r, p);
        p.setColor(0xFFE8C15A); c.drawCircle(s * 0.62f, s * 0.6f, r, p);
        // la prima fede passa sopra la seconda in un punto: effetto intreccio
        p.setColor(0xFFC99A2E);
        c.drawArc(new RectF(s * 0.38f - r, s * 0.6f - r, s * 0.38f + r, s * 0.6f + r), -40, 50, false, p);
        p.setStrokeWidth(w * 0.3f); p.setColor(0x88FFF6D5);
        c.drawArc(new RectF(s * 0.38f - r, s * 0.6f - r, s * 0.38f + r, s * 0.6f + r), 200, 60, false, p);
        c.drawArc(new RectF(s * 0.62f - r, s * 0.6f - r, s * 0.62f + r, s * 0.6f + r), 200, 60, false, p);
        p.setStyle(Paint.Style.FILL);
        float tw = (float) Math.max(0, Math.sin(t / 500.0));
        star(c, s * 0.8f, s * 0.42f, s * 0.05f * tw + 0.001f, 0xFFFFFFFF);
    }
}
