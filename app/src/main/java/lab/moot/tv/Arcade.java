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
    };

    static Arcade create(Context c, String id) {
        switch (id) {
            case "blocks": return new Blocks(c);
            case "snake": return new Snake(c);
            case "g2048": return new G2048(c);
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
}
