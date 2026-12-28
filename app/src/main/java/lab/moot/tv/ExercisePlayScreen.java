package lab.moot.tv;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** ▶ Un esercizio: cosa impostare sull'orologio, poi una posizione alla volta col conto alla rovescia, poi "Attività completata". */
public class ExercisePlayScreen extends Screen {
    private static final int YEL = 0xFFFFD43B, SOFT = 0xFFC8D6F3;
    private final JSONObject r, poses;
    private final JSONArray steps;
    private final String safe, who;
    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout body;
    private TextView count;
    private FigureView fig;
    private Ball ball;
    private View first;
    private TextView pauseBtn;
    private int i = -1;
    private double left, gap, spent;
    private long last;
    private boolean pause, own, running, sending;
    private ToneGenerator tone;

    public ExercisePlayScreen(MainActivity a, JSONObject r, JSONObject poses, String safe, String who) { super(a); this.r = r; this.poses = poses; this.safe = safe; this.who = who; this.steps = r.optJSONArray("steps"); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(r.optString("icon") + " " + r.optString("name"), r.optInt("min") + " minuti · serve: " + r.optString("need").toLowerCase(java.util.Locale.ITALIAN), YEL));
        body = Ui.col(a);
        main.addView(body, Ui.weightV(1));
        intro();
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void onHide() { super.onHide(); running = false; h.removeCallbacksAndMessages(null); if (tone != null) { tone.release(); tone = null; } }
    @Override public void onShow() { super.onShow(); if (i >= 0 && i < steps.length() && count != null) { last = System.currentTimeMillis(); running = true; h.post(loop); } }

    private TextView mid(TextView t) { t.setGravity(Gravity.CENTER); return t; }
    private void focus(View v) { first = v; v.post(v::requestFocus); }
    private void beep() { try { if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 35); tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180); } catch (Exception ignored) { } }

    private void intro() {
        body.removeAllViews();
        JSONObject w = r.optJSONObject("watch");
        boolean breath = "respiro".equals(r.optString("id"));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        if (w != null) {
            LinearLayout p = Ui.panel(a);
            p.addView(Ui.bold(a, "⌚ Sul " + w.optString("name") + " scegli: " + w.optString("act"), 22, YEL));
            JSONArray s = w.optJSONArray("steps");
            for (int k = 0; s != null && k < s.length(); k++) { TextView t = Ui.text(a, (k + 1) + ".  " + s.optString(k), 18, Ui.TEXT); t.setPadding(0, dp(8), 0, 0); p.addView(t); }
            TextView n = Ui.text(a, "Una sola attività per volta. Senza orologio si può fare lo stesso.", 14, Ui.MUTED);
            n.setPadding(0, dp(10), 0, 0);
            p.addView(n);
            row.addView(p, Ui.weightW(1.3f));
            row.addView(Ui.space(a, 14, 1));
        }
        LinearLayout q = Ui.panel(a);
        q.addView(Ui.text(a, r.optString("why") + ".", 18, Ui.TEXT));
        TextView sf = Ui.text(a, safe, 16, SOFT);
        sf.setPadding(0, dp(10), 0, 0);
        q.addView(sf);
        row.addView(q, Ui.weightW(1));
        body.addView(row);
        body.addView(Ui.space(a, 1, 16));
        LinearLayout b = Ui.row(a);
        View go = Ui.chip(a, breath && w != null ? "▶ Seguo l'orologio" : "▶ Inizia", v -> { own = w == null; start(0); });
        b.addView(go);
        if (breath && w != null) { b.addView(Ui.space(a, 10, 1)); b.addView(Ui.chip(a, "Senza orologio: seguo la palla", v -> { own = true; start(0); })); }
        body.addView(b);
        focus(go);
    }

    private void start(int n) {
        if (n < 0) n = 0;
        if (n >= steps.length()) { finish(); return; }
        i = n; left = steps.optJSONObject(n).optInt("s"); gap = n == 0 ? 5 : r.optInt("pause", 6); pause = false;
        JSONObject x = steps.optJSONObject(n), nx = steps.optJSONObject(n + 1);
        boolean breath = "respiro".equals(r.optString("id")), withBall = x.optBoolean("br") && (own || !breath);
        body.removeAllViews();
        fig = null; ball = null;
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (withBall) { ball = new Ball(a); row.addView(ball, new LinearLayout.LayoutParams(0, -1, 1.2f)); }
        else { fig = new FigureView(a).set(poses.optJSONObject(x.optString("p")), true); row.addView(fig, new LinearLayout.LayoutParams(0, -1, 1.2f)); }
        LinearLayout t = Ui.col(a);
        t.setPadding(dp(20), 0, 0, 0);
        if (steps.length() > 1) t.addView(Ui.text(a, (n + 1) + " di " + steps.length(), 15, Ui.MUTED));
        t.addView(Ui.lines(Ui.bold(a, x.optString("t"), 34, 0xFFFFFFFF), 2));
        if (!x.optString("side").isEmpty()) t.addView(Ui.bold(a, x.optString("side"), 24, YEL));
        t.addView(Ui.lines(Ui.text(a, breath && !own ? "Segui il ritmo dell'orologio. Schiena appoggiata, spalle giù." : x.optString("d"), 22, SOFT), 5));
        count = Ui.bold(a, "", 64, 0xFFFFFFFF);
        t.addView(count);
        t.addView(Ui.text(a, nx == null ? "Ultima posizione" : "Poi: " + nx.optString("t") + (nx.optString("side").isEmpty() ? "" : ", " + nx.optString("side")), 16, Ui.MUTED));
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(row, Ui.weightV(1));
        LinearLayout b = Ui.row(a);
        final int cur = n;
        b.addView(Ui.chip(a, "⏮ Indietro", v -> start(cur - 1)));
        b.addView(Ui.space(a, 10, 1));
        pauseBtn = Ui.chip(a, "⏸ Pausa", v -> { pause = !pause; pauseBtn.setText(pause ? "▶ Riprendi" : "⏸ Pausa"); if (fig != null) fig.move(!pause); });
        b.addView(pauseBtn);
        b.addView(Ui.space(a, 10, 1));
        b.addView(Ui.chip(a, nx == null ? "Ho finito ✓" : "Salta ⏭", v -> start(cur + 1)));
        body.addView(b);
        focus(pauseBtn);
        last = System.currentTimeMillis();
        show();
        if (!running) { running = true; h.post(loop); }
    }

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long now = System.currentTimeMillis();
            double d = (now - last) / 1000.0;
            last = now;
            if (!pause && i >= 0 && i < steps.length()) {
                spent += d;
                if (gap > 0) { gap -= d; if (gap <= 0) { gap = 0; beep(); } }
                else { left -= d; if (left <= 0) { beep(); start(i + 1); } }
                show();
            }
            if (running) h.postDelayed(this, ball != null ? 40 : 120);
        }
    };

    private void show() {
        if (count == null || i < 0 || i >= steps.length()) return;
        int l = (int) Math.max(0, Math.ceil(left));
        count.setText(gap > 0 ? "Preparati " + (int) Math.ceil(gap) : l >= 60 ? l / 60 + ":" + (l % 60 < 10 ? "0" : "") + l % 60 : String.valueOf(l));
        if (ball != null) { ball.s = gap > 0 ? -1 : steps.optJSONObject(i).optInt("s") - left; ball.invalidate(); }
    }

    private void finish() {
        running = false; i = steps.length(); count = null; ball = null; fig = null;
        h.removeCallbacksAndMessages(null);
        beep();
        body.removeAllViews();
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER);
        c.addView(mid(Ui.bold(a, "Finito 👏", 44, 0xFFFFFFFF)));
        boolean w = r.optJSONObject("watch") != null && !who.isEmpty();
        c.addView(mid(Ui.text(a, w && !own ? "Prima salva sull'orologio, poi premi qui." : "Ben fatto.", 20, SOFT)));
        c.addView(Ui.space(a, 1, 18));
        TextView b = Ui.chip(a, "✅ Attività completata", v -> { if (who.isEmpty()) a.back(); else done(); });
        b.setTextSize(22);
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        row.addView(b);
        c.addView(row);
        body.addView(c, Ui.weightV(1));
        focus(b);
    }

    private void done() {
        if (sending) return;
        sending = true;
        JSONObject q = new JSONObject();
        try { q.put("op", "done"); q.put("r", r.optString("id")); q.put("sec", Math.round(spent)); } catch (Exception ignored) { }
        Backend.post(ExercisesScreen.path(who), q, (o, t) -> {
            sending = false;
            if (o == null || !o.optBoolean("ok")) { a.toast("Non riesco a salvare adesso, riprova"); return; }
            feel(o.optString("id"));
        });
    }

    private void feel(String id) {
        body.removeAllViews();
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER);
        c.addView(mid(Ui.bold(a, "Segnata ✅  Come ti senti adesso?", 34, 0xFFFFFFFF)));
        c.addView(Ui.space(a, 1, 18));
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        String[] f = {"🙂 Meglio", "😐 Uguale", "🙁 Peggio"};
        View one = null;
        for (int k = 0; k < 3; k++) {
            final int v = 3 - k;
            TextView b = Ui.chip(a, f[k], x -> {
                JSONObject q = new JSONObject();
                try { q.put("op", "feel"); q.put("id", id); q.put("feel", v); } catch (Exception ignored) { }
                Backend.post(ExercisesScreen.path(who), q, (o, t) -> { });
                a.back();
            });
            b.setTextSize(22);
            if (k > 0) row.addView(Ui.space(a, 12, 1));
            row.addView(b);
            if (one == null) one = b;
        }
        c.addView(row);
        c.addView(Ui.space(a, 1, 16));
        if (!own) c.addView(mid(Ui.text(a, "I battiti arrivano dal Garmin entro un'ora circa, da soli.", 16, Ui.MUTED)));
        body.addView(c, Ui.weightV(1));
        focus(one);
    }

    /** Palla del respiro: 4 secondi dentro, 6 fuori. */
    private static final class Ball extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        double s = -1;
        Ball(android.content.Context c) { super(c); }
        @Override
        protected void onDraw(Canvas c) {
            double k = s < 0 ? 0 : s % 10, q = s < 0 ? 0 : k < 4 ? k / 4 : 1 - (k - 4) / 6;
            float e = (float) (0.5 - Math.cos(Math.PI * q) / 2), m = Math.min(getWidth(), getHeight()) / 2f, rr = m * (0.42f + 0.53f * e), x = getWidth() / 2f, y = getHeight() / 2f;
            if (rr <= 0) return;
            p.setShader(new RadialGradient(x, y, rr, new int[]{0xFFB9A24A, 0xFF2447B8}, new float[]{0, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rr, p);
            p.setShader(null); p.setColor(0xFFFFFFFF); p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true); p.setTextSize(m * 0.17f);
            c.drawText(s < 0 ? "Pronto" : k < 4 ? "Inspira" : "Espira", x, y + m * 0.06f, p);
        }
    }
}
