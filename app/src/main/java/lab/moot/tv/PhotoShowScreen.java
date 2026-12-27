package lab.moot.tv;

import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 🖼 Solo foto: le foto dell'album scelto a tutto schermo, nella miglior qualità, senza ora né riquadri.
 * Una dopo l'altra in ordine (com'è andata la giornata), dissolvenza lenta. ◀ ▶ per scorrere, qualsiasi altro tasto chiude.
 */
public class PhotoShowScreen extends ScreensaverScreen {

    private FrameLayout root;
    private final ImageView[] sl = new ImageView[2];
    private int fr = 0, idx = -1;
    private final List<JSONObject> photos = new ArrayList<>();
    private TextView label;
    private final Runnable next = () -> go(1);

    public PhotoShowScreen(MainActivity a) { super(a); }

    static int seconds() { try { return Integer.parseInt(Prefs.str("showSlide", "8")); } catch (Exception e) { return 8; } }

    @Override
    protected View build() {
        root = new FrameLayout(a);
        root.setBackgroundColor(0xFF000000);
        root.setKeepScreenOn(true);
        for (int i = 0; i < 2; i++) {
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            iv.setAlpha(0f);
            sl[i] = iv;
            root.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        }
        label = Ui.bold(a, "", 16, 0xEEFFFFFF);
        label.setShadowLayer(dp(6), 0, dp(2), 0xCC000000);
        label.setAlpha(0f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.setMargins(0, 0, 0, dp(18));
        root.addView(label, lp);
        root.setFocusable(true);
        Backend.api("/api/album", 0, (o, s) -> {
            JSONArray ps = o != null ? o.optJSONArray("photos") : null;
            photos.clear();
            for (int i = 0; ps != null && i < ps.length(); i++) photos.add(ps.optJSONObject(i));
            if (photos.isEmpty()) { label.setText("Nessuna foto nell'album scelto"); label.setAlpha(1f); return; }
            go(1);
        });
        return root;
    }

    @Override public View firstFocus() { return root; }
    @Override public void tick() { }
    @Override public void refresh() { }

    @Override
    public void onHide() {
        if (root != null) root.removeCallbacks(next);
        for (ImageView iv : sl) if (iv != null) iv.setImageDrawable(null);
    }

    /** ◀ ▶ scorrono le foto; gli altri tasti chiudono (come il salvaschermo). */
    public boolean key(KeyEvent e) {
        int c = e.getKeyCode();
        if (c != KeyEvent.KEYCODE_DPAD_LEFT && c != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN) go(c == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
        return true;
    }

    private void go(int d) {
        if (photos.isEmpty() || root == null) return;
        root.removeCallbacks(next);
        idx = ((idx + d) % photos.size() + photos.size()) % photos.size();
        final JSONObject p = photos.get(idx);
        final int my = idx;
        String url = Config.WORKER_URL.replaceAll("/+$", "") + "/album/" + p.optString("id") + "?key=" + Net.enc(Config.WORKER_KEY);
        final int W = root.getWidth() > 0 ? root.getWidth() : 1920, H = root.getHeight() > 0 ? root.getHeight() : 1080;
        Img.get(url, 2048, (bmp, lm) -> {
            if (bmp == null || my != idx) { root.postDelayed(next, 3000); return; }
            Net.POOL.execute(() -> {
                Bitmap comp = compose(bmp, W, H, false, true);
                Net.MAIN.post(() -> {
                    if (root == null || my != idx) return;
                    ImageView back = sl[1 - fr], front = sl[fr];
                    back.setImageBitmap(comp != null ? comp : bmp);
                    back.animate().alpha(1f).setDuration(1200).start();
                    front.animate().alpha(0f).setDuration(1200).withEndAction(() -> front.setImageDrawable(null)).start();
                    fr = 1 - fr;
                    String al = p.optString("album", ""), cp = p.optString("cap", "");
                    String t = (cp.isEmpty() ? "" : cp) + (al.isEmpty() || "casa".equals(p.optString("alb")) ? "" : (cp.isEmpty() ? "" : " · ") + al);
                    label.animate().cancel();
                    label.setText(t + "   " + (idx + 1) + "/" + photos.size());
                    label.setAlpha(0.9f);
                    label.animate().alpha(0f).setStartDelay(3500).setDuration(1500).start();
                    root.postDelayed(next, seconds() * 1000L);
                });
            });
        });
    }
}
