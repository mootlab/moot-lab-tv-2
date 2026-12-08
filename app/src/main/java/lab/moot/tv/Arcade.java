package lab.moot.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Giochi semplici per il telecomando: Mattoncini, Blocchi, Serpente e 2048. Disegnati a mano, senza internet. */
abstract class Arcade extends View {

    interface Listener { void score(int s); void over(int s); }

    static final String[][] GAMES = {
            {"breakout", "🧱 Mattoncini", "← → muovi la barra · OK lancia la pallina"},
            {"blocks", "🟦 Blocchi", "← → sposta · ↑ ruota · ↓ scende · OK giù di colpo"},
            {"snake", "🐍 Serpente", "frecce per girare · OK pausa"},
            {"g2048", "🔢 2048", "frecce per unire i numeri uguali"},
            {"astro", "🚀 Astro", "frecce per muovere la navicella · spara da sola · OK super colpo"},
            {"mancala", "🫘 Mancala", "← → scegli la buca · OK semina · contro il computer"},
    };

    static Arcade create(Context c, String id) {
        switch (id) {
            case "blocks": return new Blocks(c);
            case "snake": return new Snake(c);
            case "g2048": return new G2048(c);
            case "astro": return new Astro(c);
            case "mancala": return new Mancala(c);
            default: return new Breakout(c);
        }
    }

    protected final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Random rnd = new Random();
    protected int score;
    protected boolean over, paused;
    protected Listener listener;
    private long last;
    private final Runnable loop = new Runnable() {
        @Override public void run() {
            long now = System.nanoTime();
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1e9f);
            last = now;
            if (!over && !paused && getWidth() > 0) step(dt);
            invalidate();
            if (isAttachedToWindow()) postDelayed(this, 16);
        }
    };

    Arcade(Context c) {
        super(c);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    void setListener(Listener l) { listener = l; }
    int score() { return score; }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); last = 0; post(loop); }
    @Override protected void onDetachedFromWindow() { removeCallbacks(loop); super.onDetachedFromWindow(); }

    protected void addScore(int n) { score += n; if (listener != null) listener.score(score); }
    protected void gameOver() { if (over) return; over = true; if (listener != null) listener.over(score); }

    void restart() { score = 0; over = false; paused = false; reset(); if (listener != null) listener.score(0); invalidate(); }

    abstract void reset();
    abstract void step(float dt);
    abstract boolean key(int code, boolean down);

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) return super.onKeyDown(code, e);
        if (over) {
            if (isOk(code)) { restart(); return true; }
            return true;
        }
        if (key(code, true)) { invalidate(); return true; }
        return isGameKey(code) || super.onKeyDown(code, e);
    }

    @Override
    public boolean onKeyUp(int code, KeyEvent e) {
        if (key(code, false)) return true;
        return isGameKey(code) || super.onKeyUp(code, e);
    }

    static boolean isOk(int c) { return c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_NUMPAD_ENTER || c == KeyEvent.KEYCODE_BUTTON_A || c == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE; }
    static boolean isGameKey(int c) { return isOk(c) || c == KeyEvent.KEYCODE_DPAD_LEFT || c == KeyEvent.KEYCODE_DPAD_RIGHT || c == KeyEvent.KEYCODE_DPAD_UP || c == KeyEvent.KEYCODE_DPAD_DOWN; }

    protected float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    protected void center(Canvas c, String big, String small) {
        p.setColor(0xB0000000);
        c.drawRect(0, 0, getWidth(), getHeight(), p);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFFFFFFF);
        p.setTextSize(dp(30));
        p.setFakeBoldText(true);
        c.drawText(big, getWidth() / 2f, getHeight() / 2f, p);
        p.setFakeBoldText(false);
        p.setTextSize(dp(14));
        p.setColor(0xFFB8BEC8);
        c.drawText(small, getWidth() / 2f, getHeight() / 2f + dp(28), p);
    }

    protected void overlay(Canvas c) {
        if (over) center(c, "Partita finita · " + score, "OK per rigiocare · Indietro per uscire");
        else if (paused) center(c, "Pausa", "OK per continuare");
    }

    // ================================================================== Mattoncini

    static final class Breakout extends Arcade {
        private static final int COLS = 12, ROWS = 6;
        private static final int[] ROWC = {0xFFE74C3C, 0xFFF39C12, 0xFFF5C542, 0xFF2ECC71, 0xFF3498DB, 0xFF9B59B6};
        private boolean[][] bricks;
        private float px, bx, by, vx, vy, speed;
        private boolean left, right, stuck;
        private int lives, level;

        Breakout(Context c) { super(c); reset(); }

        @Override void reset() { lives = 3; level = 1; newLevel(); }

        private void newLevel() {
            bricks = new boolean[ROWS][COLS];
            for (boolean[] r : bricks) java.util.Arrays.fill(r, true);
            px = 0.5f; speed = 0.55f + level * 0.08f; serve();
        }

        private void serve() { stuck = true; bx = px; by = 0.9f; vx = 0; vy = 0; }

        @Override
        boolean key(int code, boolean down) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { left = down; return true; }
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { right = down; return true; }
            if (down && isOk(code)) {
                if (stuck) { stuck = false; vx = (rnd.nextBoolean() ? 1 : -1) * speed * 0.45f; vy = -speed; }
                else paused = !paused;
                return true;
            }
            return false;
        }

        @Override
        void step(float dt) {
            float W = getWidth(), H = getHeight(), aspect = H / W;
            float pw = 0.14f;
            if (left) px -= 1.1f * dt;
            if (right) px += 1.1f * dt;
            px = Math.max(pw / 2, Math.min(1 - pw / 2, px));
            if (stuck) { bx = px; by = 0.9f - 0.025f; return; }
            bx += vx * dt; by += vy * dt / aspect * 0.6f;
            float r = 0.012f;
            if (bx < r) { bx = r; vx = Math.abs(vx); }
            if (bx > 1 - r) { bx = 1 - r; vx = -Math.abs(vx); }
            if (by < r) { by = r; vy = Math.abs(vy); }
            // barra
            if (vy > 0 && by >= 0.9f - 0.01f && by <= 0.93f && Math.abs(bx - px) <= pw / 2 + r) {
                float off = (bx - px) / (pw / 2);
                vx = off * speed * 0.9f;
                vy = -Math.abs((float) Math.sqrt(Math.max(0.05f, speed * speed - vx * vx)));
            }
            if (by > 1.02f) { lives--; if (lives <= 0) { gameOver(); return; } serve(); return; }
            // mattoncini: area 0.08..0.38 in alto
            float top = 0.1f, bh = 0.045f, bw = 1f / COLS;
            int row = (int) ((by - top) / bh), col = (int) (bx / bw);
            if (row >= 0 && row < ROWS && col >= 0 && col < COLS && bricks[row][col]) {
                bricks[row][col] = false;
                vy = -vy;
                addScore((ROWS - row) * 10 * level);
                boolean any = false;
                for (boolean[] rr : bricks) for (boolean b : rr) any |= b;
                if (!any) { level++; addScore(500); newLevel(); }
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            float W = getWidth(), H = getHeight();
            p.setColor(0xFF0B0F16);
            c.drawRect(0, 0, W, H, p);
            float top = 0.1f * H, bh = 0.045f * H, bw = W / COLS;
            for (int r = 0; r < ROWS; r++) for (int k = 0; k < COLS; k++) if (bricks[r][k]) {
                p.setColor(ROWC[r]);
                c.drawRoundRect(new RectF(k * bw + 2, top + r * bh + 2, (k + 1) * bw - 2, top + (r + 1) * bh - 2), 6, 6, p);
            }
            float pw = 0.14f * W;
            p.setColor(0xFFE8ECF1);
            c.drawRoundRect(new RectF(px * W - pw / 2, 0.9f * H, px * W + pw / 2, 0.9f * H + dp(10)), dp(5), dp(5), p);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(bx * W, by * H, 0.012f * W, p);
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(dp(14));
            p.setColor(0xFFB8BEC8);
            StringBuilder hearts = new StringBuilder();
            for (int i = 0; i < lives; i++) hearts.append("❤");
            c.drawText("Vite " + hearts + "   Livello " + level, dp(10), dp(22), p);
            if (stuck && !over) { p.setTextAlign(Paint.Align.CENTER); c.drawText("OK per lanciare", W / 2, H * 0.7f, p); }
            overlay(c);
        }
    }

    // ================================================================== Blocchi

    static final class Blocks extends Arcade {
        private static final int W = 10, H = 20;
        private static final int[][][] SHAPES = {
                {{0, 1}, {1, 1}, {2, 1}, {3, 1}},  // I
                {{0, 0}, {1, 0}, {0, 1}, {1, 1}},  // O
                {{1, 0}, {0, 1}, {1, 1}, {2, 1}},  // T
                {{1, 0}, {2, 0}, {0, 1}, {1, 1}},  // S
                {{0, 0}, {1, 0}, {1, 1}, {2, 1}},  // Z
                {{0, 0}, {0, 1}, {1, 1}, {2, 1}},  // J
                {{2, 0}, {0, 1}, {1, 1}, {2, 1}},  // L
        };
        private static final int[] COL = {0xFF00BCD4, 0xFFF5C542, 0xFF9B59B6, 0xFF2ECC71, 0xFFE74C3C, 0xFF3498DB, 0xFFF39C12};
        private int[][] grid;
        private int[][] cur;
        private int type, next, x, y, lines, level;
        private float acc;
        private boolean soft;

        Blocks(Context c) { super(c); reset(); }

        @Override void reset() { grid = new int[H][W]; lines = 0; level = 1; next = rnd.nextInt(7); spawn(); }

        private void spawn() {
            type = next; next = rnd.nextInt(7);
            cur = new int[4][2];
            for (int i = 0; i < 4; i++) cur[i] = SHAPES[type].clone()[i].clone();
            x = 3; y = -1;
            if (!fits(cur, x, y + 1)) gameOver();
        }

        private boolean fits(int[][] s, int ox, int oy) {
            for (int[] b : s) {
                int cx = b[0] + ox, cy = b[1] + oy;
                if (cx < 0 || cx >= W || cy >= H) return false;
                if (cy >= 0 && grid[cy][cx] != 0) return false;
            }
            return true;
        }

        private void rotate() {
            if (type == 1) return;
            int[][] r = new int[4][2];
            for (int i = 0; i < 4; i++) { r[i][0] = 2 - cur[i][1] + (type == 0 ? 1 : 0); r[i][1] = cur[i][0]; }
            for (int kick : new int[]{0, -1, 1, -2, 2}) if (fits(r, x + kick, y)) { cur = r; x += kick; return; }
        }

        private void lock() {
            for (int[] b : cur) {
                int cy = b[1] + y;
                if (cy < 0) { gameOver(); return; }
                grid[cy][b[0] + x] = type + 1;
            }
            int cleared = 0;
            for (int r = H - 1; r >= 0; r--) {
                boolean full = true;
                for (int k = 0; k < W; k++) full &= grid[r][k] != 0;
                if (full) {
                    cleared++;
                    for (int rr = r; rr > 0; rr--) grid[rr] = grid[rr - 1].clone();
                    grid[0] = new int[W];
                    r++;
                }
            }
            if (cleared > 0) {
                addScore(new int[]{0, 100, 300, 500, 800}[cleared] * level);
                lines += cleared;
                level = 1 + lines / 10;
            }
            spawn();
        }

        @Override
        boolean key(int code, boolean down) {
            if (code == KeyEvent.KEYCODE_DPAD_DOWN) { soft = down; return true; }
            if (!down) return false;
            if (paused) { if (isOk(code)) { paused = false; return true; } return false; }
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT: if (fits(cur, x - 1, y)) x--; return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT: if (fits(cur, x + 1, y)) x++; return true;
                case KeyEvent.KEYCODE_DPAD_UP: rotate(); return true;
                default:
                    if (isOk(code)) { int d = 0; while (fits(cur, x, y + 1)) { y++; d++; } addScore(d * 2); lock(); return true; }
                    return false;
            }
        }

        @Override
        void step(float dt) {
            float interval = Math.max(0.07f, 0.8f - (level - 1) * 0.07f);
            acc += dt;
            if (soft) interval = Math.min(interval, 0.05f);
            if (acc < interval) return;
            acc = 0;
            if (fits(cur, x, y + 1)) { y++; if (soft) addScore(1); } else lock();
        }

        @Override
        protected void onDraw(Canvas c) {
            float vw = getWidth(), vh = getHeight();
            p.setColor(0xFF0B0F16);
            c.drawRect(0, 0, vw, vh, p);
            float cs = Math.min(vh / H, vw * 0.6f / W), gx = (vw - cs * W) / 2, gy = (vh - cs * H) / 2;
            p.setColor(0xFF151B24);
            c.drawRect(gx, gy, gx + cs * W, gy + cs * H, p);
            for (int r = 0; r < H; r++) for (int k = 0; k < W; k++) if (grid[r][k] != 0) cell(c, gx, gy, cs, k, r, COL[grid[r][k] - 1]);
            if (!over) {
                int gy2 = y;
                while (fits(cur, x, gy2 + 1)) gy2++;
                for (int[] b : cur) if (b[1] + gy2 >= 0) cell(c, gx, gy, cs, b[0] + x, b[1] + gy2, 0x40FFFFFF);
                for (int[] b : cur) if (b[1] + y >= 0) cell(c, gx, gy, cs, b[0] + x, b[1] + y, COL[type]);
            }
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(dp(15));
            p.setColor(0xFFB8BEC8);
            float tx = gx + cs * W + dp(20);
            c.drawText("Prossimo", tx, gy + dp(20), p);
            for (int[] b : SHAPES[next]) cell(c, tx, gy + dp(30), cs * 0.8f, b[0], b[1], COL[next]);
            c.drawText("Righe " + lines, tx, gy + dp(30) + cs * 3, p);
            c.drawText("Livello " + level, tx, gy + dp(52) + cs * 3, p);
            overlay(c);
        }

        private void cell(Canvas c, float gx, float gy, float cs, int k, int r, int color) {
            p.setColor(color);
            c.drawRoundRect(new RectF(gx + k * cs + 1, gy + r * cs + 1, gx + (k + 1) * cs - 1, gy + (r + 1) * cs - 1), cs * 0.18f, cs * 0.18f, p);
        }
    }

    // ================================================================== Serpente

    static final class Snake extends Arcade {
        private static final int GW = 32, GH = 18;
        private final List<int[]> body = new ArrayList<>();
        private int dx, dy, ndx, ndy, fx, fy;
        private float acc;

        Snake(Context c) { super(c); reset(); }

        @Override
        void reset() {
            body.clear();
            for (int i = 0; i < 4; i++) body.add(new int[]{10 - i, 9});
            dx = 1; dy = 0; ndx = 1; ndy = 0;
            food();
        }

        private void food() {
            while (true) {
                fx = rnd.nextInt(GW); fy = rnd.nextInt(GH);
                boolean hit = false;
                for (int[] b : body) hit |= b[0] == fx && b[1] == fy;
                if (!hit) return;
            }
        }

        @Override
        boolean key(int code, boolean down) {
            if (!down) return false;
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT: if (dx != 1) { ndx = -1; ndy = 0; } return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT: if (dx != -1) { ndx = 1; ndy = 0; } return true;
                case KeyEvent.KEYCODE_DPAD_UP: if (dy != 1) { ndx = 0; ndy = -1; } return true;
                case KeyEvent.KEYCODE_DPAD_DOWN: if (dy != -1) { ndx = 0; ndy = 1; } return true;
                default:
                    if (isOk(code)) { paused = !paused; return true; }
                    return false;
            }
        }

        @Override
        void step(float dt) {
            acc += dt;
            float interval = Math.max(0.045f, 0.14f - body.size() * 0.002f);
            if (acc < interval) return;
            acc = 0;
            dx = ndx; dy = ndy;
            int[] h = body.get(0);
            int nx = h[0] + dx, ny = h[1] + dy;
            if (nx < 0 || ny < 0 || nx >= GW || ny >= GH) { gameOver(); return; }
            for (int i = 0; i < body.size() - 1; i++) if (body.get(i)[0] == nx && body.get(i)[1] == ny) { gameOver(); return; }
            body.add(0, new int[]{nx, ny});
            if (nx == fx && ny == fy) { addScore(10); food(); } else body.remove(body.size() - 1);
        }

        @Override
        protected void onDraw(Canvas c) {
            float vw = getWidth(), vh = getHeight();
            p.setColor(0xFF0B0F16);
            c.drawRect(0, 0, vw, vh, p);
            float cs = Math.min(vw / GW, vh / GH), gx = (vw - cs * GW) / 2, gy = (vh - cs * GH) / 2;
            p.setColor(0xFF121A14);
            c.drawRect(gx, gy, gx + cs * GW, gy + cs * GH, p);
            p.setColor(0xFFE74C3C);
            c.drawCircle(gx + (fx + 0.5f) * cs, gy + (fy + 0.5f) * cs, cs * 0.4f, p);
            for (int i = body.size() - 1; i >= 0; i--) {
                int[] b = body.get(i);
                p.setColor(i == 0 ? 0xFF7CFC9A : 0xFF2ECC71);
                c.drawRoundRect(new RectF(gx + b[0] * cs + 1, gy + b[1] * cs + 1, gx + (b[0] + 1) * cs - 1, gy + (b[1] + 1) * cs - 1), cs * 0.3f, cs * 0.3f, p);
            }
            overlay(c);
        }
    }

    // ================================================================== 2048

    static final class G2048 extends Arcade {
        private int[][] g = new int[4][4];
        private boolean won;

        G2048(Context c) { super(c); reset(); }

        @Override void reset() { g = new int[4][4]; won = false; add(); add(); }

        private void add() {
            List<int[]> free = new ArrayList<>();
            for (int r = 0; r < 4; r++) for (int k = 0; k < 4; k++) if (g[r][k] == 0) free.add(new int[]{r, k});
            if (free.isEmpty()) return;
            int[] f = free.get(rnd.nextInt(free.size()));
            g[f[0]][f[1]] = rnd.nextInt(10) == 0 ? 4 : 2;
        }

        /** Sposta verso sinistra dopo aver ruotato la griglia; dir 0 sinistra, 1 su, 2 destra, 3 giù. */
        private boolean move(int dir) {
            int[][] o = copy(g);
            for (int i = 0; i < dir; i++) g = rot(g);
            for (int r = 0; r < 4; r++) {
                int[] line = new int[4];
                int n = 0;
                for (int k = 0; k < 4; k++) if (g[r][k] != 0) line[n++] = g[r][k];
                for (int k = 0; k < n - 1; k++) if (line[k] == line[k + 1]) { line[k] *= 2; addScore(line[k]); if (line[k] == 2048) won = true; System.arraycopy(line, k + 2, line, k + 1, 4 - k - 2); line[3] = 0; n--; }
                g[r] = line;
            }
            for (int i = 0; i < (4 - dir) % 4; i++) g = rot(g);
            for (int r = 0; r < 4; r++) for (int k = 0; k < 4; k++) if (o[r][k] != g[r][k]) return true;
            return false;
        }

        private static int[][] rot(int[][] a) { int[][] b = new int[4][4]; for (int r = 0; r < 4; r++) for (int k = 0; k < 4; k++) b[r][k] = a[k][3 - r]; return b; }
        private static int[][] copy(int[][] a) { int[][] b = new int[4][]; for (int r = 0; r < 4; r++) b[r] = a[r].clone(); return b; }

        private boolean canMove() {
            for (int r = 0; r < 4; r++) for (int k = 0; k < 4; k++) {
                if (g[r][k] == 0) return true;
                if (k < 3 && g[r][k] == g[r][k + 1]) return true;
                if (r < 3 && g[r][k] == g[r + 1][k]) return true;
            }
            return false;
        }

        @Override
        boolean key(int code, boolean down) {
            if (!down) return false;
            int dir;
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_LEFT: dir = 0; break;
                case KeyEvent.KEYCODE_DPAD_UP: dir = 1; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: dir = 2; break;
                case KeyEvent.KEYCODE_DPAD_DOWN: dir = 3; break;
                default: return false;
            }
            if (move(dir)) { add(); if (!canMove()) gameOver(); }
            return true;
        }

        @Override void step(float dt) { }

        @Override
        protected void onDraw(Canvas c) {
            float vw = getWidth(), vh = getHeight();
            p.setColor(0xFF0B0F16);
            c.drawRect(0, 0, vw, vh, p);
            float size = Math.min(vw, vh) * 0.92f, cs = size / 4, gx = (vw - size) / 2, gy = (vh - size) / 2;
            p.setColor(0xFF2A2F38);
            c.drawRoundRect(new RectF(gx - 6, gy - 6, gx + size + 6, gy + size + 6), 14, 14, p);
            p.setTextAlign(Paint.Align.CENTER);
            p.setFakeBoldText(true);
            for (int r = 0; r < 4; r++) for (int k = 0; k < 4; k++) {
                int v = g[r][k];
                p.setColor(tile(v));
                c.drawRoundRect(new RectF(gx + k * cs + 5, gy + r * cs + 5, gx + (k + 1) * cs - 5, gy + (r + 1) * cs - 5), 12, 12, p);
                if (v > 0) {
                    p.setColor(v <= 4 ? 0xFF3C3A32 : 0xFFFFFFFF);
                    p.setTextSize(cs * (v < 100 ? 0.42f : v < 1000 ? 0.34f : 0.27f));
                    c.drawText(String.valueOf(v), gx + (k + 0.5f) * cs, gy + (r + 0.5f) * cs + p.getTextSize() * 0.35f, p);
                }
            }
            p.setFakeBoldText(false);
            if (won && !over) { p.setTextSize(dp(16)); p.setColor(0xFFF5C542); c.drawText("2048 raggiunto! Continua per il record", vw / 2, gy - dp(10) > dp(16) ? gy - dp(10) : dp(18), p); }
            overlay(c);
        }

        private static int tile(int v) {
            switch (v) {
                case 0: return 0xFF3A404A;
                case 2: return 0xFFEEE4DA;
                case 4: return 0xFFEDE0C8;
                case 8: return 0xFFF2B179;
                case 16: return 0xFFF59563;
                case 32: return 0xFFF67C5F;
                case 64: return 0xFFF65E3B;
                case 128: return 0xFFEDCF72;
                case 256: return 0xFFEDCC61;
                case 512: return 0xFFEDC850;
                case 1024: return 0xFFEDC53F;
                default: return 0xFFEDC22E;
            }
        }
    }

    // ================================================================== Astro (sparatutto a scorrimento)

    static final class Astro extends Arcade {
        private static final class Ob { float x, y, vx, vy, r, t; int hp, kind; }
        private final List<Ob> foes = new ArrayList<>(), shots = new ArrayList<>(), bombs = new ArrayList<>(), stars = new ArrayList<>();
        private float sx, sy, fire, spawn, inv, time;
        private boolean up, down, left, right;
        private int lives, supers, kills, wave;
        private Ob boss;

        Astro(Context c) { super(c); reset(); }

        @Override
        void reset() {
            foes.clear(); shots.clear(); bombs.clear(); stars.clear(); boss = null;
            sx = 0.12f; sy = 0.5f; lives = 3; supers = 3; kills = 0; wave = 1; inv = 2; time = 0;
            for (int i = 0; i < 60; i++) { Ob st = new Ob(); st.x = rnd.nextFloat(); st.y = rnd.nextFloat(); st.vx = -(0.05f + rnd.nextFloat() * 0.25f); stars.add(st); }
        }

        @Override
        boolean key(int code, boolean d) {
            switch (code) {
                case KeyEvent.KEYCODE_DPAD_UP: up = d; return true;
                case KeyEvent.KEYCODE_DPAD_DOWN: down = d; return true;
                case KeyEvent.KEYCODE_DPAD_LEFT: left = d; return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT: right = d; return true;
                default:
                    if (d && isOk(code)) {
                        if (supers > 0) { supers--; for (int i = -3; i <= 3; i++) shot(sx + 0.04f, sy, 1.2f, i * 0.18f); }
                        return true;
                    }
                    return false;
            }
        }

        private void shot(float x, float y, float vx, float vy) { Ob o = new Ob(); o.x = x; o.y = y; o.vx = vx; o.vy = vy; o.r = 0.008f; shots.add(o); }

        private void enemy() {
            Ob o = new Ob();
            o.kind = rnd.nextInt(10) < 3 ? 1 : 0;           // 0 navicella che ondeggia, 1 asteroide
            o.x = 1.05f; o.y = 0.08f + rnd.nextFloat() * 0.84f;
            o.vx = -(0.18f + wave * 0.03f + rnd.nextFloat() * 0.1f);
            o.r = o.kind == 1 ? 0.03f + rnd.nextFloat() * 0.025f : 0.028f;
            o.hp = o.kind == 1 ? 3 : 1;
            o.t = rnd.nextFloat() * 6;
            foes.add(o);
        }

        @Override
        void step(float dt) {
            time += dt;
            float aspect = getHeight() / (float) getWidth();
            for (Ob st : stars) { st.x += st.vx * dt; if (st.x < 0) { st.x = 1; st.y = rnd.nextFloat(); } }
            float sp = 0.55f;
            if (up) sy -= sp * dt / aspect * 0.6f;
            if (down) sy += sp * dt / aspect * 0.6f;
            if (left) sx -= sp * dt * 0.6f;
            if (right) sx += sp * dt * 0.6f;
            sx = Math.max(0.03f, Math.min(0.6f, sx)); sy = Math.max(0.05f, Math.min(0.95f, sy));
            inv = Math.max(0, inv - dt);
            fire -= dt;
            if (fire <= 0) { fire = 0.22f; shot(sx + 0.04f, sy, 1.1f, 0); }
            // nemici o boss
            if (boss == null) {
                spawn -= dt;
                if (spawn <= 0) { spawn = Math.max(0.35f, 1.3f - wave * 0.12f); enemy(); }
                if (kills >= wave * 25) {
                    boss = new Ob(); boss.x = 1.2f; boss.y = 0.5f; boss.r = 0.09f; boss.hp = 30 + wave * 15; boss.t = boss.hp; boss.vx = -0.12f;
                }
            } else {
                if (boss.x > 0.82f) boss.x += boss.vx * dt;
                boss.y = 0.5f + 0.32f * (float) Math.sin(time * (0.8f + wave * 0.1f));
                if (rnd.nextFloat() < dt * (1.2f + wave * 0.3f)) { Ob b = new Ob(); b.x = boss.x - boss.r; b.y = boss.y; b.vx = -0.5f; b.vy = (sy - boss.y) * 0.6f; b.r = 0.012f; bombs.add(b); }
            }
            for (int i = foes.size() - 1; i >= 0; i--) {
                Ob o = foes.get(i);
                o.t += dt; o.x += o.vx * dt;
                if (o.kind == 0) { o.y += (float) Math.cos(o.t * 3) * 0.25f * dt; if (rnd.nextFloat() < dt * 0.25f * wave) { Ob b = new Ob(); b.x = o.x; b.y = o.y; b.vx = -0.45f; b.r = 0.009f; bombs.add(b); } }
                if (o.x < -0.1f) foes.remove(i);
                else if (inv <= 0 && hit(o, sx, sy, 0.025f, aspect)) { foes.remove(i); hurt(); }
            }
            for (int i = bombs.size() - 1; i >= 0; i--) {
                Ob b = bombs.get(i);
                b.x += b.vx * dt; b.y += b.vy * dt;
                if (b.x < -0.05f || b.y < -0.05f || b.y > 1.05f) bombs.remove(i);
                else if (inv <= 0 && hit(b, sx, sy, 0.02f, aspect)) { bombs.remove(i); hurt(); }
            }
            for (int i = shots.size() - 1; i >= 0; i--) {
                Ob s = shots.get(i);
                s.x += s.vx * dt; s.y += s.vy * dt / aspect * 0.6f;
                boolean gone = s.x > 1.05f || s.y < 0 || s.y > 1;
                for (int k = foes.size() - 1; k >= 0 && !gone; k--) {
                    Ob o = foes.get(k);
                    if (hit(o, s.x, s.y, s.r, aspect)) {
                        gone = true;
                        if (--o.hp <= 0) { foes.remove(k); kills++; addScore(o.kind == 1 ? 30 : 20); }
                    }
                }
                if (!gone && boss != null && hit(boss, s.x, s.y, s.r, aspect)) {
                    gone = true;
                    if (--boss.hp <= 0) { addScore(1000 * wave); boss = null; wave++; kills = 0; supers = Math.min(5, supers + 1); lives = Math.min(5, lives + 1); }
                }
                if (gone) shots.remove(i);
            }
            if (boss != null && inv <= 0 && hit(boss, sx, sy, 0.025f, aspect)) hurt();
        }

        private boolean hit(Ob o, float x, float y, float r, float aspect) {
            float dx = o.x - x, dy = (o.y - y) * aspect;
            float rr = o.r + r;
            return dx * dx + dy * dy < rr * rr;
        }

        private void hurt() {
            lives--; inv = 2;
            if (lives <= 0) gameOver();
        }

        @Override
        protected void onDraw(Canvas c) {
            float W = getWidth(), H = getHeight();
            p.setColor(0xFF05070D);
            c.drawRect(0, 0, W, H, p);
            for (Ob st : stars) { p.setColor(st.vx < -0.2f ? 0xFFFFFFFF : 0xFF5A6478); c.drawCircle(st.x * W, st.y * H, st.vx < -0.2f ? 2 : 1.2f, p); }
            // navicella
            if (inv <= 0 || ((int) (time * 10)) % 2 == 0) {
                float x = sx * W, y = sy * H, s = W * 0.028f;
                android.graphics.Path sh = new android.graphics.Path();
                sh.moveTo(x + s * 1.3f, y); sh.lineTo(x - s, y - s * 0.7f); sh.lineTo(x - s * 0.5f, y); sh.lineTo(x - s, y + s * 0.7f); sh.close();
                p.setColor(0xFF66E0FF); c.drawPath(sh, p);
                p.setColor(0xFFFF8A3D); c.drawCircle(x - s * 0.8f, y, s * 0.25f + (float) Math.random() * s * 0.15f, p);
            }
            p.setColor(0xFFFFF27A);
            for (Ob s : shots) c.drawRect(s.x * W - 7, s.y * H - 2, s.x * W + 7, s.y * H + 2, p);
            for (Ob o : foes) {
                float x = o.x * W, y = o.y * H, r = o.r * W;
                if (o.kind == 1) { p.setColor(0xFF8A7F72); c.drawCircle(x, y, r, p); p.setColor(0xFF6B6157); c.drawCircle(x - r * 0.3f, y - r * 0.2f, r * 0.3f, p); }
                else {
                    p.setColor(0xFFE74C3C);
                    android.graphics.Path e = new android.graphics.Path();
                    e.moveTo(x - r, y); e.lineTo(x + r, y - r * 0.8f); e.lineTo(x + r * 0.5f, y); e.lineTo(x + r, y + r * 0.8f); e.close();
                    c.drawPath(e, p);
                }
            }
            p.setColor(0xFFFF5577);
            for (Ob b : bombs) c.drawCircle(b.x * W, b.y * H, b.r * W, p);
            if (boss != null) {
                float x = boss.x * W, y = boss.y * H, r = boss.r * W;
                p.setColor(0xFF9B59B6); c.drawOval(new RectF(x - r, y - r * 0.7f, x + r, y + r * 0.7f), p);
                p.setColor(0xFFF5C542); c.drawCircle(x - r * 0.4f, y, r * 0.18f, p);
                p.setColor(0xFF333333); c.drawRect(W * 0.3f, dp(12), W * 0.7f, dp(20), p);
                p.setColor(0xFFE74C3C); c.drawRect(W * 0.3f, dp(12), W * 0.3f + W * 0.4f * boss.hp / boss.t, dp(20), p);
            }
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(dp(14));
            p.setColor(0xFFB8BEC8);
            StringBuilder hb = new StringBuilder();
            for (int i = 0; i < lives; i++) hb.append("❤");
            c.drawText(hb + "   ⚡" + supers + "   Ondata " + wave + (boss != null ? " · BOSS" : ""), dp(10), H - dp(12), p);
            overlay(c);
        }
    }

    // ================================================================== Mancala (regole Kalah, contro il computer)

    static final class Mancala extends Arcade {
        // 0-5 le mie buche (in basso, da sinistra), 6 il mio granaio, 7-12 le sue (in alto, da destra), 13 il suo granaio
        private int[] b = new int[14];
        private int sel;
        private boolean cpuTurn;
        private float wait;
        private String msg = "";

        Mancala(Context c) { super(c); reset(); }

        @Override
        void reset() { b = new int[14]; for (int i = 0; i < 14; i++) b[i] = (i == 6 || i == 13) ? 0 : 4; sel = 0; cpuTurn = false; msg = "Tocca a te: scegli una buca"; }

        /** Semina dalla buca i; ritorna true se l'ultimo seme finisce nel proprio granaio (si rigioca). */
        private static boolean sow(int[] b, int i, boolean me) {
            int n = b[i]; b[i] = 0; int k = i;
            int skip = me ? 13 : 6;
            while (n > 0) { k = (k + 1) % 14; if (k == skip) continue; b[k]++; n--; }
            int store = me ? 6 : 13;
            if (k == store) return true;
            boolean mine = me ? k < 6 : k > 6 && k < 13;
            if (mine && b[k] == 1 && b[12 - k] > 0) { b[store] += b[12 - k] + 1; b[k] = 0; b[12 - k] = 0; }
            return false;
        }

        private static boolean sideEmpty(int[] b, boolean me) { int s = 0; for (int i = 0; i < 6; i++) s += b[me ? i : 7 + i]; return s == 0; }

        private boolean finish() {
            if (!sideEmpty(b, true) && !sideEmpty(b, false)) return false;
            for (int i = 0; i < 6; i++) { b[6] += b[i]; b[i] = 0; b[13] += b[7 + i]; b[7 + i] = 0; }
            int mine = b[6], his = b[13];
            msg = mine > his ? "Hai vinto " + mine + " a " + his + "!" : mine < his ? "Ha vinto il computer " + his + " a " + mine : "Pareggio " + mine + " a " + his;
            score = mine * 10 + (mine > his ? 500 : 0) + (mine > his ? (mine - his) * 20 : 0);
            if (listener != null) listener.score(score);
            gameOver();
            return true;
        }

        @Override
        boolean key(int code, boolean d) {
            if (!d || cpuTurn) return false;
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { sel = Math.max(0, sel - 1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { sel = Math.min(5, sel + 1); return true; }
            if (isOk(code)) {
                if (b[sel] == 0) { msg = "Quella buca è vuota"; return true; }
                boolean again = sow(b, sel, true);
                if (finish()) return true;
                if (again) msg = "Ultimo seme nel granaio: rigiochi!";
                else { cpuTurn = true; wait = 0.9f; msg = "Tocca al computer…"; }
                return true;
            }
            return false;
        }

        /** Computer: guarda 5 mosse avanti (minimax) e sceglie la migliore. */
        private int best(int[] s, int depth, boolean cpu, int[] out) {
            if (depth == 0 || sideEmpty(s, true) || sideEmpty(s, false)) {
                int a = s[13], m = s[6];
                if (sideEmpty(s, true) || sideEmpty(s, false)) for (int i = 0; i < 6; i++) { m += s[i]; a += s[7 + i]; }
                return a - m;
            }
            int bestV = cpu ? Integer.MIN_VALUE : Integer.MAX_VALUE, bestI = -1;
            for (int j = 0; j < 6; j++) {
                int i = cpu ? 7 + j : j;
                if (s[i] == 0) continue;
                int[] n = s.clone();
                boolean again = sow(n, i, !cpu);
                int v = best(n, depth - 1, again == cpu, null);
                if (cpu ? v > bestV : v < bestV) { bestV = v; bestI = i; }
            }
            if (out != null) out[0] = bestI;
            return bestV;
        }

        @Override
        void step(float dt) {
            if (!cpuTurn) return;
            wait -= dt;
            if (wait > 0) return;
            int[] mv = {-1};
            best(b, 5, true, mv);
            if (mv[0] < 0) { cpuTurn = false; finish(); return; }
            boolean again = sow(b, mv[0], false);
            if (finish()) return;
            if (again) { wait = 0.9f; msg = "Il computer rigioca…"; }
            else { cpuTurn = false; msg = "Tocca a te"; }
        }

        @Override
        protected void onDraw(Canvas c) {
            float W = getWidth(), H = getHeight();
            p.setColor(0xFF0B0F16);
            c.drawRect(0, 0, W, H, p);
            float bw = W * 0.9f, bh = H * 0.55f, bx = (W - bw) / 2, by = (H - bh) / 2;
            p.setColor(0xFF6B4423);
            c.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), dp(30), dp(30), p);
            float cw = bw / 8, r = Math.min(cw, bh / 2) * 0.38f;
            p.setTextAlign(Paint.Align.CENTER);
            p.setFakeBoldText(true);
            for (int j = 0; j < 6; j++) {
                float x = bx + cw * (j + 1.5f);
                pit(c, x, by + bh * 0.72f, r, b[j], !cpuTurn && j == sel && !over);
                pit(c, x, by + bh * 0.28f, r, b[12 - j], false);
            }
            store(c, bx + cw * 7.5f, by + bh / 2, cw * 0.38f, bh * 0.4f, b[6], "Tu");
            store(c, bx + cw * 0.5f, by + bh / 2, cw * 0.38f, bh * 0.4f, b[13], "CPU");
            p.setFakeBoldText(false);
            p.setTextSize(dp(18));
            p.setColor(0xFFFFFFFF);
            c.drawText(msg, W / 2, by - dp(18), p);
            p.setTextSize(dp(12));
            p.setColor(0xFF8A94A6);
            c.drawText("Semina in senso antiorario. Ultimo seme nel tuo granaio = rigiochi. Ultimo seme in una tua buca vuota = catturi quelli di fronte.", W / 2, by + bh + dp(26), p);
            overlay(c);
        }

        private void pit(Canvas c, float x, float y, float r, int n, boolean selected) {
            p.setColor(selected ? 0xFFF5C542 : 0xFF3E2714);
            c.drawCircle(x, y, r + (selected ? dp(4) : 0), p);
            p.setColor(0xFF4A2F18);
            c.drawCircle(x, y, r, p);
            p.setColor(0xFFE8D9B5);
            for (int i = 0; i < Math.min(n, 14); i++) {
                double a = i * 2.4, d = r * 0.18f * Math.sqrt(i);
                c.drawCircle(x + (float) (Math.cos(a) * d), y + (float) (Math.sin(a) * d), r * 0.13f, p);
            }
            p.setTextSize(r * 0.6f);
            p.setColor(0xFFFFFFFF);
            c.drawText(String.valueOf(n), x, y + r + p.getTextSize(), p);
        }

        private void store(Canvas c, float x, float y, float rw, float rh, int n, String who) {
            p.setColor(0xFF4A2F18);
            c.drawRoundRect(new RectF(x - rw, y - rh, x + rw, y + rh), rw, rw, p);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(rw * 0.9f);
            c.drawText(String.valueOf(n), x, y + p.getTextSize() * 0.35f, p);
            p.setTextSize(rw * 0.45f);
            p.setColor(0xFFE8D9B5);
            c.drawText(who, x, y + rh - dp(6), p);
        }
    }
}
