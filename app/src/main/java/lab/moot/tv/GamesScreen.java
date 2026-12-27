package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Giochi: scegli chi gioca, scegli il gioco, classifiche vere salvate sul server (uguali sulle due TV). */
public class GamesScreen extends Screen {

    static final int GAME = 0xFF8B5CF6;
    private LinearLayout players, games, board;
    private JSONObject data;
    private String focusGame = Arcade.GAMES[0][0];
    private View first;
    private long loadedAt;
    private android.widget.ImageView bg;
    private FutureBgView tech;
    private static android.graphics.Bitmap bgPhoto;
    private static long bgAt = -1;

    /** Foto di sfondo della sezione Giochi: la scarica solo quando cambia (manual.gamesBgAt). */
    private void loadBg() {
        Backend.state((o, saved) -> {
            JSONObject man = o != null ? o.optJSONObject("manual") : null;
            final long at = man != null ? man.optLong("gamesBgAt", 0) : 0;
            if (at <= 0) { bgPhoto = null; bgAt = 0; if (bg != null) bg.setImageDrawable(null); return; }
            if (at == bgAt && bgPhoto != null) { bg.setImageBitmap(bgPhoto); return; }
            final String url = Config.WORKER_URL.replaceAll("/+$", "") + "/sfondo?k=giochi&key=" + Net.enc(Config.WORKER_KEY) + "&t=" + at;
            Net.POOL.execute(() -> {
                try {
                    java.net.HttpURLConnection con = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                    con.setConnectTimeout(10000);
                    con.setReadTimeout(20000);
                    if (con.getResponseCode() != 200) return;
                    android.graphics.BitmapFactory.Options op = new android.graphics.BitmapFactory.Options();
                    op.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
                    android.graphics.Bitmap b;
                    try (java.io.InputStream in = con.getInputStream()) { b = android.graphics.BitmapFactory.decodeStream(in, null, op); }
                    if (b == null) return;
                    Net.MAIN.post(() -> { bgPhoto = b; bgAt = at; if (bg != null) bg.setImageBitmap(b); });
                } catch (Exception ignored) { }
            });
        });
    }

    public GamesScreen(MainActivity a) { super(a); }

    @Override public void onShow() { super.onShow(); if (tech != null) tech.start(); }
    @Override public void onHide() { super.onHide(); if (tech != null) tech.stop(); }

    static String player(JSONObject data) {
        String p = Prefs.str("gamePlayer", "");
        JSONArray ps = data != null ? data.optJSONArray("players") : null;
        if (ps != null) {
            for (int i = 0; i < ps.length(); i++) if (ps.optString(i).equals(p)) return p;
            if (ps.length() > 0) return ps.optString(0);
        }
        return p.isEmpty() ? "Ospite 1" : p;
    }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        // 🎮 sfondo tecnologico nostro (circuito animato); una foto mandata su Telegram con "sfondo giochi" va sopra
        tech = new FutureBgView(a);
        tech.setTheme("tech");
        tech.setAlpha(0.6f);
        root.addView(tech, new FrameLayout.LayoutParams(-1, -1));
        bg = new android.widget.ImageView(a);
        bg.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        bg.setAlpha(0.45f);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🎮 Giochi", "Scegli chi gioca, poi il gioco · le classifiche restano salvate", GAME));
        players = Ui.row(a);
        players.setPadding(0, 0, 0, dp(10));
        main.addView(players);
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        games = Ui.col(a);
        // la lista scorre: i giochi sono tanti e l'ultimo (quello per il gatto) finiva fuori dallo schermo
        ScrollView gsv = new ScrollView(a);
        gsv.setFocusable(false);
        gsv.setClipToPadding(false);
        gsv.addView(games);
        cols.addView(gsv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        cols.addView(Ui.space(a, 12, 1));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        board = Ui.col(a);
        sv.addView(board);
        cols.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        renderPlayers();
        renderGames();
        renderBoard();
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        loadBg();
        if (System.currentTimeMillis() - loadedAt < 20_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/games", 0, (o, s) -> {
            if (o == null) return;
            data = o;
            renderPlayers();
            renderBoard();
        });
    }

    private void renderPlayers() {
        players.removeAllViews();
        players.addView(Ui.bold(a, "Chi gioca:  ", 13, Ui.MUTED));
        JSONArray ps = data != null ? data.optJSONArray("players") : null;
        String me = player(data);
        for (int i = 0; ps != null && i < ps.length(); i++) {
            final String n = ps.optString(i);
            TextView t = Ui.chip(a, (n.equals(me) ? "✓ " : "") + n, v -> { Prefs.put("gamePlayer", n); renderPlayers(); renderBoard(); refocus(n); });
            if (n.equals(me)) { t.setTextColor(0xFF000000); Ui.focusable(t, 18, GAME); }
            t.setTag(n);
            players.addView(t);
            players.addView(Ui.space(a, 6, 1));
        }
        if (ps == null) players.addView(Ui.text(a, "carico i giocatori…", 12, Ui.FAINT));
    }

    private void refocus(String n) {
        for (int i = 0; i < players.getChildCount(); i++) {
            View v = players.getChildAt(i);
            if (n.equals(v.getTag())) { v.post(v::requestFocus); return; }
        }
    }

    private void renderGames() {
        games.removeAllViews();
        for (String[] g : Arcade.GAMES) {
            LinearLayout card = Ui.col(a);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            Ui.focusable(card, 14, Ui.SURFACE);
            card.addView(Ui.bold(a, g[1], 20, Ui.TEXT));
            card.addView(Ui.text(a, g[2], 11, Ui.MUTED));
            card.setOnFocusChangeListener((v, has) -> { if (has) { focusGame = g[0]; renderBoard(); } });
            card.setOnClickListener(v -> a.open(new GamePlayScreen(a, g[0], g[1], player(data))));
            if (first == null) first = card;
            LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, 0, 0, dp(10));
            games.addView(card, p);
        }
        // ⚡ Pokémon per i bimbi: a tutto schermo, nomi detti ad alta voce, "Chi è?"
        LinearLayout pk = Ui.col(a);
        pk.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(pk, 14, Ui.SURFACE);
        pk.addView(Ui.bold(a, "⚡ Pokémon", 20, 0xFFF5C542));
        pk.addView(Ui.text(a, "grandi a tutto schermo col nome detto ad alta voce · preferiti · tutti i 151 · gioco \"Chi è?\"", 11, Ui.MUTED));
        pk.setOnClickListener(v -> a.open(new PokemonScreen(a)));
        LinearLayout.LayoutParams pkp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pkp.setMargins(0, 0, 0, dp(10));
        games.addView(pk, 0, pkp); // in cima: lo apre anche un bimbo
        first = pk;
        // 🧱 Costruzioni LEGO: la nostra sezione scenografica, proprio in cima
        LinearLayout lg = Ui.col(a);
        lg.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(lg, 14, 0xFF2A2410);
        lg.addView(Ui.bold(a, "🧱 Costruzioni LEGO", 20, 0xFFFFD43B));
        lg.addView(Ui.text(a, "quello che stiamo costruendo insieme, a tutto schermo con le nostre foto", 11, Ui.MUTED));
        lg.setOnClickListener(v -> a.open(new LegoScreen(a)));
        LinearLayout.LayoutParams lgp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lgp.setMargins(0, 0, 0, dp(10));
        if (!Config.GENITORI) { games.addView(lg, 0, lgp); first = lg; }
        // 🏴‍☠️ One Piece: schede dei pirati e "Chi è?"
        LinearLayout op = Ui.col(a);
        op.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(op, 14, Ui.SURFACE);
        op.addView(Ui.bold(a, "🏴‍☠️ One Piece", 20, 0xFFE53935));
        op.addView(Ui.text(a, "i pirati di Cappello di Paglia e gli altri: ruolo, frutto del diavolo, taglia · gioco \"Chi è?\"", 11, Ui.MUTED));
        op.setOnClickListener(v -> a.open(new CardsScreen(a, "onepiece")));
        LinearLayout.LayoutParams opp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        opp.setMargins(0, 0, 0, dp(10));
        games.addView(op, 1, opp);
        // gioco per il gatto: a tutto schermo, senza punteggio
        LinearLayout cat = Ui.col(a);
        cat.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(cat, 14, Ui.SURFACE);
        cat.addView(Ui.bold(a, "🐱 Per il gatto", 20, Ui.TEXT));
        cat.addView(Ui.text(a, "un topo (o il laser) corre a scatti su tutto lo schermo · OK cambia · ↑↓ velocità", 11, Ui.MUTED));
        cat.setOnClickListener(v -> a.open(new CatScreen(a)));
        games.addView(cat, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void renderBoard() {
        board.removeAllViews();
        String title = focusGame;
        for (String[] g : Arcade.GAMES) if (g[0].equals(focusGame)) title = g[1];
        board.addView(SportViews.section(a, "🏆 Classifica · " + title));
        JSONArray top = data != null && data.optJSONObject("top") != null ? data.optJSONObject("top").optJSONArray(focusGame) : null;
        String me = player(data);
        if (top == null || top.length() == 0) board.addView(Ui.text(a, "Nessuna partita ancora: il primo record è tuo!", 12, Ui.FAINT));
        for (int i = 0; top != null && i < Math.min(10, top.length()); i++) board.addView(row(i + 1, top.optJSONObject(i), me));
        // record di ognuno
        board.addView(SportViews.section(a, "👤 Il record di ognuno"));
        JSONArray ps = data != null ? data.optJSONArray("players") : null;
        for (int i = 0; ps != null && i < ps.length(); i++) {
            String n = ps.optString(i);
            JSONObject best = null;
            int pos = 0;
            for (int k = 0; top != null && k < top.length(); k++) if (top.optJSONObject(k).optString("p").equals(n)) { best = top.optJSONObject(k); pos = k + 1; break; }
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(8), dp(3), dp(8), dp(3));
            r.addView(Ui.bold(a, n, 13, n.equals(me) ? GAME : Ui.TEXT), Ui.weightW(1));
            r.addView(Ui.text(a, best != null ? best.optInt("s") + "  (" + pos + "°)" : "–", 13, best != null ? Ui.TEXT : Ui.FAINT));
            board.addView(r);
        }
    }

    View row(int pos, JSONObject x, String me) { return row(a, pos, x, me); }

    static View row(MainActivity a, int pos, JSONObject x, String me) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(a, 8);
        r.setPadding(pad, Ui.dp(a, 4), pad, Ui.dp(a, 4));
        boolean mine = x.optString("p").equals(me);
        if (mine) r.setBackground(Ui.round(0xFF241B3A, Ui.dp(a, 8)));
        String medal = pos == 1 ? "🥇" : pos == 2 ? "🥈" : pos == 3 ? "🥉" : pos + "°";
        r.addView(Ui.bold(a, medal, 14, Ui.TEXT), new LinearLayout.LayoutParams(Ui.dp(a, 40), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.oneLine(Ui.bold(a, x.optString("p"), 14, mine ? GAME : Ui.TEXT)), Ui.weightW(1));
        r.addView(Ui.text(a, new SimpleDateFormat("d MMM", Locale.ITALY).format(new Date(x.optLong("at"))), 10, Ui.FAINT), new LinearLayout.LayoutParams(Ui.dp(a, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.bold(a, String.valueOf(x.optInt("s")), 15, 0xFFF5C542));
        return r;
    }
}
