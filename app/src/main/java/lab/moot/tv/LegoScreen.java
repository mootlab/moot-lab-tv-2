package lab.moot.tv;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * 🧱 Costruzioni LEGO: una sezione per ogni costruzione, con sfondo animato disegnato da noi, titolo grande
 * e una "polaroid" con tutte le foto INTERE (proporzioni originali, niente tagli) che cambiano da sole.
 * ▲ ▼ cambia costruzione · ◀ ▶ cambia foto · OK foto a tutto schermo. Foto da Telegram: "lego <costruzione>".
 */
public class LegoScreen extends Screen {

    static final int YEL = 0xFFFFD43B;
    private final List<JSONObject> builds = new ArrayList<>();
    private final List<JSONObject> photos = new ArrayList<>();
    private int bIdx = -1, idx = 0, shown = -1;
    private String curId = "";
    private boolean full = false;
    private long lastSwap = 0, loadedAt = 0;

    private FrameLayout root, polaroid;
    private FutureBgView bg;
    private ImageView pic, fullPic;
    private TextView title, sub, count, cap;
    private LinearLayout tabs;

    public LegoScreen(MainActivity a) { super(a); }

    private String img(String id) { return Config.WORKER_URL.replaceAll("/+$", "") + "/lego/" + id + "?key=" + Net.enc(Config.WORKER_KEY); }

    @Override
    protected View build() {
        root = new FrameLayout(a);
        root.setBackgroundColor(Color.BLACK);
        root.setKeepScreenOn(true);
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        bg = new FutureBgView(a);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));
        View veil = new View(a);
        veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0x99000000, 0x22000000, 0x00000000}));
        root.addView(veil, new FrameLayout.LayoutParams(-1, -1));
        // titolo e testi a sinistra
        LinearLayout texts = Ui.col(a);
        texts.setPadding(dp(56), dp(40), dp(20), 0);
        texts.addView(Ui.bold(a, "🧱 COSTRUZIONI LEGO", 18, YEL));
        title = Ui.bold(a, "", 46, Color.WHITE);
        title.setShadowLayer(dp(16), 0, 0, 0xEEFF3FD0);
        texts.addView(title);
        View line = new View(a);
        line.setBackground(Ui.round(YEL, dp(3)));
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(200), dp(7));
        ll.setMargins(0, dp(6), 0, dp(12));
        texts.addView(line, ll);
        sub = Ui.bold(a, "Carico le foto…", 22, 0xFFEFEFEF);
        sub.setShadowLayer(dp(6), 0, dp(2), 0xCC000000);
        texts.addView(sub);
        count = Ui.text(a, "", 16, 0xFFCFCFCF);
        count.setShadowLayer(dp(4), 0, dp(1), 0xCC000000);
        texts.addView(count);
        tabs = Ui.col(a);
        tabs.setPadding(0, dp(18), 0, 0);
        texts.addView(tabs);
        root.addView(texts, new FrameLayout.LayoutParams(dp(400), -2, Gravity.TOP | Gravity.START));
        // polaroid: si adatta alla forma della foto
        polaroid = new FrameLayout(a);
        LinearLayout pol = Ui.col(a);
        pol.setPadding(dp(12), dp(12), dp(12), dp(8));
        pol.setBackground(Ui.round(0xFFF8F5EC, dp(6)));
        pic = new ImageView(a);
        pic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pol.addView(pic, new LinearLayout.LayoutParams(dp(480), dp(360)));
        cap = Ui.bold(a, "", 18, 0xFF333333);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(0, dp(6), 0, 0);
        cap.setMaxWidth(dp(560));
        pol.addView(Ui.oneLine(cap), new LinearLayout.LayoutParams(-1, -2));
        polaroid.addView(pol);
        polaroid.setRotation(-2.5f);
        polaroid.setElevation(dp(16));
        FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.END);
        pl.setMargins(0, 0, dp(52), 0);
        root.addView(polaroid, pl);
        TextView hint = Ui.text(a, "▲ ▼ costruzione  ·  ◀ ▶ foto  ·  OK a tutto schermo", 14, 0xCCFFFFFF);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        hl.setMargins(dp(56), 0, 0, dp(30));
        root.addView(hint, hl);
        fullPic = new ImageView(a);
        fullPic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        fullPic.setBackgroundColor(Color.BLACK);
        fullPic.setVisibility(View.GONE);
        root.addView(fullPic, new FrameLayout.LayoutParams(-1, -1));

        root.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { step(1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { step(-1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_DOWN && !full) { pickBuild(bIdx + 1, false); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_UP && !full) { pickBuild(bIdx - 1, false); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) { toggleFull(); return true; }
            if (code == KeyEvent.KEYCODE_BACK && full) { toggleFull(); return true; }
            return false;
        });
        return root;
    }

    @Override public View firstFocus() { return root; }

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (root == null || !root.isAttachedToWindow()) return;
            if (System.currentTimeMillis() - lastSwap > 7000) step(1);
            if (System.currentTimeMillis() - loadedAt > 60_000) refresh();
            root.postDelayed(this, 1000);
        }
    };

    @Override
    public void onShow() {
        super.onShow();
        root.removeCallbacks(loop);
        root.postDelayed(loop, 1000);
        bg.start();
    }

    @Override
    public void onHide() {
        if (root != null) root.removeCallbacks(loop);
        if (bg != null) bg.stop();
    }

    @Override
    public void refresh() {
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/lego", 0, (o, saved) -> {
            if (o == null) { if (builds.isEmpty()) sub.setText("Foto non disponibili ora"); return; }
            builds.clear();
            JSONArray B = o.optJSONArray("builds");
            for (int i = 0; B != null && i < B.length(); i++) builds.add(B.optJSONObject(i));
            if (builds.isEmpty()) {
                title.setText("NESSUNA COSTRUZIONE");
                sub.setText("Manda una foto al bot con scritto \"lego\" e il nome della costruzione");
                polaroid.setVisibility(View.GONE);
                return;
            }
            int want = -1;
            String target = curId.isEmpty() ? o.optString("cur", "") : curId;
            for (int i = 0; i < builds.size(); i++) if (builds.get(i).optString("id").equals(target)) want = i;
            if (want < 0) want = builds.size() - 1;
            pickBuild(want, !curId.isEmpty() && curId.equals(builds.get(want).optString("id")));
        });
    }

    private void pickBuild(int i, boolean keepPhoto) {
        if (builds.isEmpty()) return;
        bIdx = (i % builds.size() + builds.size()) % builds.size();
        JSONObject b = builds.get(bIdx);
        curId = b.optString("id");
        title.setText(b.optString("name", "Costruzione").toUpperCase(java.util.Locale.ITALY));
        String s = b.optString("sub", "");
        sub.setText(s.isEmpty() ? "Quello che costruiamo insieme" : s);
        bg.setTheme(b.optString("bg", "future"));
        photos.clear();
        JSONArray P = b.optJSONArray("photos");
        for (int k = 0; P != null && k < P.length(); k++) photos.add(P.optJSONObject(k));
        count.setText(photos.isEmpty() ? "" : "📸 " + photos.size() + " foto");
        // elenco delle costruzioni
        tabs.removeAllViews();
        for (int k = 0; k < builds.size() && builds.size() > 1; k++) {
            boolean on = k == bIdx;
            TextView t = Ui.bold(a, (on ? "▶ " : "    ") + builds.get(k).optString("name"), 17, on ? YEL : 0xBBFFFFFF);
            t.setShadowLayer(dp(4), 0, dp(1), 0xCC000000);
            t.setPadding(0, dp(3), 0, dp(3));
            tabs.addView(t);
        }
        polaroid.setVisibility(photos.isEmpty() ? View.GONE : View.VISIBLE);
        if (photos.isEmpty()) return;
        if (keepPhoto && idx < photos.size() && shown == idx) return; // aggiornamento: non interrompo la foto
        idx = 0;
        String cov = b.optString("cover", "");
        for (int k = 0; k < photos.size(); k++) if (photos.get(k).optString("id").equals(cov)) idx = k;
        show();
    }

    private void step(int d) {
        if (photos.isEmpty()) return;
        idx = ((idx + d) % photos.size() + photos.size()) % photos.size();
        show();
    }

    /** Ridimensiona la cornice sulla forma della foto (orizzontale, verticale o quadrata) senza tagliarla. */
    private void fit(Bitmap bm) {
        if (bm == null || bm.getHeight() == 0) return;
        float r = bm.getWidth() / (float) bm.getHeight();
        int maxW = dp(560), maxH = dp(400);
        int w = maxW, h = Math.round(maxW / r);
        if (h > maxH) { h = maxH; w = Math.round(maxH * r); }
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) pic.getLayoutParams();
        lp.width = w; lp.height = h;
        pic.setLayoutParams(lp);
        cap.setMaxWidth(Math.max(w, dp(240)));
        pic.setImageBitmap(bm);
    }

    private void show() {
        if (photos.isEmpty()) return;
        lastSwap = System.currentTimeMillis();
        shown = idx;
        final JSONObject p = photos.get(idx);
        final String url = img(p.optString("id"));
        pic.setTag(url);
        Img.get(url, 1280, (bm, lm) -> {
            if (bm == null || !url.equals(pic.getTag())) return;
            pic.animate().alpha(0f).setDuration(300).withEndAction(() -> {
                fit(bm);
                cap.setText(p.optString("cap").isEmpty() ? "🧱" : p.optString("cap"));
                pic.animate().alpha(1f).setDuration(500).start();
            }).start();
        });
        polaroid.animate().rotation(idx % 2 == 0 ? -2.5f : 2f).setDuration(600).start();
        if (full) Img.load(fullPic, url, 1920);
    }

    private void toggleFull() {
        if (photos.isEmpty()) return;
        full = !full;
        if (full) Img.load(fullPic, img(photos.get(idx).optString("id")), 1920);
        fullPic.setVisibility(full ? View.VISIBLE : View.GONE);
        lastSwap = System.currentTimeMillis();
    }
}
