package lab.moot.tv;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.rtsp.RtspMediaSource;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Telecamere di casa in diretta (griglia 2×2, flusso leggero). OK = schermo intero in alta qualità.
 * Tieni premuto OK (o tasto Menu) su una telecamera per modificarla.
 * Sicurezza: solo rete locale, credenziali cifrate, schermate e trasmissione bloccate mentre si guarda.
 */
public class CamerasScreen extends Screen {

    private final List<ExoPlayer> players = new ArrayList<>();
    private LinearLayout body;
    private View first;

    public CamerasScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Telecamere di casa", "Solo rete di casa · credenziali cifrate · OK per ingrandire · tieni premuto per modificare", 0xFFE74C3C));
        body = Ui.col(a);
        main.addView(body, Ui.weightV(1));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void onShow() {
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        render();
    }

    @Override
    public void onHide() {
        releaseAll();
        a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void releaseAll() {
        for (ExoPlayer p : players) p.release();
        players.clear();
    }

    private void render() {
        releaseAll();
        body.removeAllViews();
        List<HomeCams.Cam> cams = HomeCams.load(a);
        first = null;
        LinearLayout bar = Ui.row(a);
        TextView add = Ui.chip(a, "+ Aggiungi telecamera", v -> a.open(new CamEditScreen(a, -1)));
        bar.addView(add);
        bar.addView(Ui.space(a, 10, 1));
        bar.addView(Ui.text(a, cams.size() + " / 4 telecamere", 11, Ui.FAINT));
        body.addView(bar);
        body.addView(Ui.space(a, 1, 10));
        if (cams.isEmpty()) {
            TextView t = Ui.text(a, "Nessuna telecamera configurata.\n\n"
                    + "Tapo: nell'app Tapo apri la telecamera → Impostazioni → Impostazioni avanzate → Account telecamera, "
                    + "crea un utente e una password dedicati (diversi dal tuo account Tapo).\n\n"
                    + "EZVIZ: utente \"admin\" e come password il codice di verifica di 6 lettere sull'etichetta della telecamera; "
                    + "su alcuni modelli va attivato RTSP / visione LAN nell'app EZVIZ.\n\n"
                    + "L'indirizzo IP lo trovi nell'app della telecamera (Informazioni dispositivo) o nel router.", 14, Ui.MUTED);
            t.setLineSpacing(0, 1.2f);
            body.addView(t);
            first = add;
            return;
        }
        LinearLayout grid = Ui.col(a);
        LinearLayout row = null;
        for (int i = 0; i < cams.size(); i++) {
            if (i % 2 == 0) {
                row = Ui.row(a);
                grid.addView(row, Ui.weightV(1));
                if (i > 0) ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(8);
            }
            View tile = tile(i, cams.get(i));
            LinearLayout.LayoutParams p = Ui.weight(1);
            p.setMargins(i % 2 == 0 ? 0 : dp(5), 0, i % 2 == 0 ? dp(5) : 0, 0);
            row.addView(tile, p);
            if (first == null) first = tile;
        }
        if (row != null && row.getChildCount() == 1) row.addView(new View(a), Ui.weight(1));
        body.addView(grid, Ui.weightV(1));
    }

    private View tile(int idx, HomeCams.Cam cam) {
        FrameLayout f = new FrameLayout(a);
        Ui.focusable(f, 10, 0xFF000000);
        f.setClipToOutline(true);
        PlayerView pv = new PlayerView(a);
        pv.setUseController(false);
        pv.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
        pv.setFocusable(false);
        f.addView(pv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView label = Ui.bold(a, cam.name, 12, Ui.TEXT);
        label.setPadding(dp(8), dp(4), dp(8), dp(4));
        label.setBackground(Ui.round(0x99000000, dp(6)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.setMargins(dp(6), dp(6), 0, 0);
        f.addView(label, lp);
        play(pv, cam.url(false), label, cam.name);
        f.setOnClickListener(v -> a.open(new CamFull(a, idx)));
        f.setOnLongClickListener(v -> { a.open(new CamEditScreen(a, idx)); return true; });
        f.setOnKeyListener((v, code, ev) -> {
            if (code == KeyEvent.KEYCODE_MENU && ev.getAction() == KeyEvent.ACTION_UP) { a.open(new CamEditScreen(a, idx)); return true; }
            return false;
        });
        return f;
    }

    private void play(PlayerView pv, String url, TextView label, String name) {
        ExoPlayer p = new ExoPlayer.Builder(a).build();
        players.add(p);
        p.setMediaSource(new RtspMediaSource.Factory().setForceUseRtpTcp(true).setTimeoutMs(8000).createMediaSource(MediaItem.fromUri(url)));
        p.setVolume(0f);
        p.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException e) {
                label.setText(name + " · non raggiungibile (" + e.getErrorCodeName().replace("ERROR_CODE_", "") + ")");
                label.setTextColor(Ui.ORANGE);
            }
        });
        p.setPlayWhenReady(true);
        p.prepare();
        pv.setPlayer(p);
    }

    /** Una telecamera a schermo intero in alta qualità: ← → per cambiare. */
    static class CamFull extends Screen {
        private int idx;
        private ExoPlayer player;
        private PlayerView pv;
        private TextView label;

        CamFull(MainActivity a, int idx) { super(a); this.idx = idx; }

        @Override
        protected View build() {
            FrameLayout f = new FrameLayout(a);
            f.setBackgroundColor(0xFF000000);
            pv = new PlayerView(a);
            pv.setUseController(false);
            pv.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
            pv.setFocusable(true);
            pv.setOnKeyListener((v, code, ev) -> {
                if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
                int n = HomeCams.load(a).size();
                if (n == 0) return false;
                if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { idx = (idx + 1) % n; start(); return true; }
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) { idx = (idx - 1 + n) % n; start(); return true; }
                return false;
            });
            f.addView(pv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            label = Ui.bold(a, "", 16, Ui.TEXT);
            label.setPadding(dp(12), dp(6), dp(12), dp(6));
            label.setBackground(Ui.round(0x99000000, dp(8)));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.BOTTOM | Gravity.START;
            lp.setMargins(dp(Ui.SAFE_H), 0, 0, dp(Ui.SAFE_V));
            f.addView(label, lp);
            return f;
        }

        @Override public View firstFocus() { return pv; }

        @Override
        public void onShow() {
            a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            start();
        }

        private void start() {
            if (player != null) player.release();
            List<HomeCams.Cam> cams = HomeCams.load(a);
            if (cams.isEmpty()) return;
            HomeCams.Cam cam = cams.get(idx % cams.size());
            label.setText(cam.name + "   ·   ← → altre telecamere");
            label.setTextColor(Ui.TEXT);
            player = new ExoPlayer.Builder(a).build();
            player.setMediaSource(new RtspMediaSource.Factory().setForceUseRtpTcp(true).setTimeoutMs(8000).createMediaSource(MediaItem.fromUri(cam.url(true))));
            player.addListener(new Player.Listener() {
                @Override public void onPlayerError(PlaybackException e) {
                    label.setText(cam.name + " · non raggiungibile: controlla IP, utente e password");
                    label.setTextColor(Ui.ORANGE);
                }
            });
            player.setPlayWhenReady(true);
            player.prepare();
            pv.setPlayer(player);
        }

        @Override
        public void onHide() {
            if (player != null) { player.release(); player = null; }
            a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }
}
