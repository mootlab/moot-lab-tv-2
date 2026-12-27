package lab.moot.tv;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 🧱 Costruzioni LEGO: a tutto schermo la foto di copertina (che si muove piano, come al cinema),
 * il titolo grande e una "polaroid" in basso a destra con le altre foto che cambiano da sole.
 * ◀ ▶ cambia foto · OK la apre a tutto schermo (OK di nuovo per tornare). Foto da Telegram: "lego …".
 */
public class LegoScreen extends Screen {

    static final int YEL = 0xFFFFD43B;
    private JSONObject data;
    private final List<JSONObject> photos = new ArrayList<>();
    private int idx = 0;
    private boolean full = false;
    private long lastSwap = 0, loadedAt = 0;
    private String coverId = "";

    private FrameLayout root, polaroid;
    private ImageView bg, pic, fullPic;
    private TextView title, sub, count, cap, hint;
    private View overlay;
    private LinearLayout texts;
    private ObjectAnimator kenX, kenY;

    public LegoScreen(MainActivity a) { super(a); }

    private String img(String id) { return Config.WORKER_URL.replaceAll("/+$", "") + "/lego/" + id + "?key=" + Net.enc(Config.WORKER_KEY); }

    @Override
    protected View build() {
        root = new FrameLayout(a);
        root.setBackgroundColor(Color.BLACK);
        root.setKeepScreenOn(true);
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        // sfondo con lento effetto zoom (Ken Burns)
        bg = new ImageView(a);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        // velo: scuro a sinistra e in basso per leggere i testi
        overlay = new View(a);
        GradientDrawable gl = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xD9000000, 0x66000000, 0x00000000});
        overlay.setBackground(gl);
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        View bottom = new View(a);
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xCC000000, 0x00000000}));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, dp(260), Gravity.BOTTOM);
        root.addView(bottom, bl);
        // titolo
        texts = Ui.col(a);
        texts.setPadding(dp(56), dp(44), dp(40), 0);
        TextView brick = Ui.bold(a, "🧱", 60, Color.WHITE);
        texts.addView(brick);
        title = Ui.bold(a, "COSTRUZIONI LEGO", 64, Color.WHITE);
        title.setShadowLayer(dp(18), 0, 0, 0xCCFFB300);
        title.setLetterSpacing(0.04f);
        texts.addView(title);
        View line = new View(a);
        line.setBackground(Ui.round(YEL, dp(3)));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(220), dp(8));
        ll.setMargins(0, dp(6), 0, dp(12));
        texts.addView(line, ll);
        sub = Ui.bold(a, "", 26, 0xFFEFEFEF);
        sub.setShadowLayer(dp(6), 0, dp(2), 0xCC000000);
        texts.addView(sub);
        count = Ui.text(a, "", 18, 0xFFCFCFCF);
        count.setShadowLayer(dp(4), 0, dp(1), 0xCC000000);
        texts.addView(count);
        root.addView(texts, new FrameLayout.LayoutParams(dp(900), -2, Gravity.TOP | Gravity.START));
        // polaroid con le altre foto
        polaroid = new FrameLayout(a);
        LinearLayout pol = Ui.col(a);
        pol.setPadding(dp(14), dp(14), dp(14), dp(10));
        pol.setBackground(Ui.round(0xFFF8F5EC, dp(6)));
        pic = new ImageView(a);
        pic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.setBackgroundColor(0xFF222222);
        pol.addView(pic, new LinearLayout.LayoutParams(dp(500), dp(310)));
        cap = Ui.bold(a, "", 20, 0xFF333333);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(0, dp(8), 0, 0);
        pol.addView(Ui.oneLine(cap));
        polaroid.addView(pol);
        polaroid.setRotation(-3f);
        polaroid.setElevation(dp(16));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        pl.setMargins(0, 0, dp(64), dp(56));
        root.addView(polaroid, pl);
        hint = Ui.text(a, "◀ ▶ cambia foto  ·  OK foto a tutto schermo", 15, 0xCCFFFFFF);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        hl.setMargins(dp(56), 0, 0, dp(36));
        root.addView(hint, hl);
        // foto a tutto schermo (OK)
        fullPic = new ImageView(a);
        fullPic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        fullPic.setBackgroundColor(Color.BLACK);
        fullPic.setVisibility(View.GONE);
        root.addView(fullPic, new FrameLayout.LayoutParams(-1, -1));

        root.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { step(1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { step(-1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) { toggleFull(); return true; }
            if (code == KeyEvent.KEYCODE_BACK && full) { toggleFull(); return true; }
            return false;
        });
        title.setText("COSTRUZIONI LEGO");
        sub.setText("Carico le foto…");
        return root;
    }

    @Override public View firstFocus() { return root; }

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (root == null || !root.isAttachedToWindow()) return;
            if (!full && System.currentTimeMillis() - lastSwap > 7000) step(1);
            if (System.currentTimeMillis() - loadedAt > 60_000) refresh();
            root.postDelayed(this, 1000);
        }
    };

    @Override
    public void onShow() {
        super.onShow();
        root.removeCallbacks(loop);
        root.postDelayed(loop, 1000);
        startKen();
    }

    @Override
    public void onHide() {
        if (root != null) root.removeCallbacks(loop);
        if (kenX != null) kenX.cancel();
        if (kenY != null) kenY.cancel();
    }

    private void startKen() {
        if (kenX != null) kenX.cancel();
        if (kenY != null) kenY.cancel();
        bg.setScaleX(1f); bg.setScaleY(1f);
        kenX = ObjectAnimator.ofFloat(bg, "scaleX", 1f, 1.14f);
        kenY = ObjectAnimator.ofFloat(bg, "scaleY", 1f, 1.14f);
        for (ObjectAnimator o : new ObjectAnimator[]{kenX, kenY}) {
            o.setDuration(24000);
            o.setRepeatCount(ValueAnimator.INFINITE);
            o.setRepeatMode(ValueAnimator.REVERSE);
            o.start();
        }
    }

    @Override
    public void refresh() {
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/lego", 0, (o, saved) -> {
            if (o == null) { if (data == null) sub.setText("Foto non disponibili ora"); return; }
            data = o;
            String t = o.optString("title", "Costruzioni LEGO");
            title.setText(t.toUpperCase(java.util.Locale.ITALY));
            String s = o.optString("sub", "");
            JSONArray P = o.optJSONArray("photos");
            photos.clear();
            String cov = o.optString("cover", "");
            for (int i = 0; P != null && i < P.length(); i++) if (!P.optJSONObject(i).optString("id").equals(cov) || P.length() == 1) photos.add(P.optJSONObject(i));
            int n = P == null ? 0 : P.length();
            sub.setText(s.isEmpty() ? (n == 0 ? "Manda una foto al bot con scritto \"lego\"" : "Quello che stiamo costruendo insieme") : s);
            count.setText(n == 0 ? "" : "📸 " + n + (n == 1 ? " foto" : " foto"));
            if (!cov.isEmpty() && !cov.equals(coverId)) { coverId = cov; Img.load(bg, img(cov), 1920); }
            polaroid.setVisibility(photos.isEmpty() ? View.GONE : View.VISIBLE);
            if (idx >= photos.size()) idx = 0;
            if (!photos.isEmpty() && lastSwap == 0) show();
        });
    }

    private void step(int d) {
        if (photos.isEmpty()) return;
        idx = ((idx + d) % photos.size() + photos.size()) % photos.size();
        show();
    }

    private void show() {
        if (photos.isEmpty()) return;
        lastSwap = System.currentTimeMillis();
        final JSONObject p = photos.get(idx);
        pic.animate().alpha(0f).setDuration(350).withEndAction(() -> {
            Img.load(pic, img(p.optString("id")), 1000);
            cap.setText(p.optString("cap").isEmpty() ? "🧱" : p.optString("cap"));
            pic.animate().alpha(1f).setDuration(500).start();
        }).start();
        polaroid.animate().rotation(idx % 2 == 0 ? -3f : 2.5f).setDuration(600).start();
        if (full) Img.load(fullPic, img(p.optString("id")), 1920);
    }

    private void toggleFull() {
        if (photos.isEmpty()) return;
        full = !full;
        if (full) Img.load(fullPic, img(photos.get(idx).optString("id")), 1920);
        fullPic.setVisibility(full ? View.VISIBLE : View.GONE);
        lastSwap = System.currentTimeMillis();
    }
}
