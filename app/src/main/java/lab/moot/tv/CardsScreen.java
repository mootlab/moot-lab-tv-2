package lab.moot.tv;

import android.graphics.Color;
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
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * 🃏 Schede da imparare a tutto schermo (🏔 montagne del mondo, 🏴‍☠️ One Piece): nome enorme, il numero grande
 * (altezza o simbolo), due righe e una storia semplice. ◀ ▶ cambia · OK legge ad alta voce.
 * Il gioco: "Quale è più alta?" per le montagne, "Chi è?" per One Piece.
 */
public class CardsScreen extends Screen implements android.speech.tts.TextToSpeech.OnInitListener {

    private final String set;
    private JSONObject data;
    private final List<JSONObject> items = new ArrayList<>();
    private int idx = 0, stars = 0;
    private boolean game = false, answered = false;
    private int accent = 0xFF4FC3F7;
    private LinearLayout chips, side, answers;
    private FrameLayout stage;
    private ImageView img;
    private TextView big, name, lines, text, title;
    private View first;
    private final Random rnd = new Random();
    private android.speech.tts.TextToSpeech tts;
    private boolean ttsOk;

    public CardsScreen(MainActivity a, String set) { super(a); this.set = set; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF10131A);
        root.setKeepScreenOn(true);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        title = Ui.bold(a, "", 22, accent);
        top.addView(title);
        top.addView(Ui.space(a, 16, 1));
        chips = Ui.row(a);
        top.addView(chips, Ui.weightW(1));
        main.addView(top);
        stage = new FrameLayout(a);
        stage.setFocusable(true);
        stage.setFocusableInTouchMode(true);
        stage.setBackground(Ui.round(0xFF181D27, dp(20)));
        stage.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN || game) return false;
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { idx++; show(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { idx--; show(); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) { readAloud(); return true; }
            return false;
        });
        LinearLayout inner = Ui.row(a);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        inner.setPadding(dp(24), dp(14), dp(24), dp(14));
        FrameLayout pic = new FrameLayout(a);
        img = new ImageView(a);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.addView(img, new FrameLayout.LayoutParams(-1, -1));
        big = Ui.bold(a, "", 150, Color.WHITE);
        big.setGravity(Gravity.CENTER);
        pic.addView(big, new FrameLayout.LayoutParams(-1, -1));
        pic.setClipToOutline(true);
        pic.setBackground(Ui.round(0xFF0E1218, dp(16)));
        inner.addView(pic, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        side = Ui.col(a);
        side.setGravity(Gravity.CENTER_VERTICAL);
        side.setPadding(dp(26), 0, 0, 0);
        name = Ui.bold(a, "Carico…", 54, Color.WHITE);
        lines = Ui.text(a, "", 22, Ui.MUTED);
        text = Ui.text(a, "", 22, Ui.TEXT);
        answers = Ui.col(a);
        side.addView(name);
        side.addView(lines);
        side.addView(Ui.space(a, 1, 10));
        side.addView(text);
        side.addView(answers);
        inner.addView(side, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        stage.addView(inner, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.setMargins(0, dp(10), 0, 0);
        main.addView(stage, sp);
        renderChips();
        return root;
    }

    @Override public View firstFocus() { return stage; }

    @Override
    public void onShow() {
        if (tts == null) try { tts = new android.speech.tts.TextToSpeech(a, this); } catch (Exception ignored) { }
        super.onShow();
    }

    @Override
    public void onHide() { if (tts != null) { try { tts.stop(); tts.shutdown(); } catch (Exception ignored) { } tts = null; ttsOk = false; } }

    @Override
    public void onInit(int status) {
        if (status != android.speech.tts.TextToSpeech.SUCCESS || tts == null) return;
        int r = tts.setLanguage(java.util.Locale.ITALIAN);
        ttsOk = r != android.speech.tts.TextToSpeech.LANG_MISSING_DATA && r != android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED;
        if (ttsOk) tts.setSpeechRate(0.9f);
    }

    private void say(String s) { if (tts != null && ttsOk) try { tts.speak(s, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "cards"); } catch (Exception ignored) { } }

    @Override
    public void refresh() {
        if (data != null) return;
        Backend.api("/api/cards?set=" + set, 24 * 3600_000L, (o, saved) -> {
            if (o == null || o.optJSONArray("items") == null) { if (data == null) name.setText("Non disponibile ora"); return; }
            data = o;
            try { accent = Color.parseColor(o.optString("color", "#4FC3F7")); } catch (Exception ignored) { }
            title.setText(o.optString("title"));
            title.setTextColor(accent);
            items.clear();
            JSONArray L = o.optJSONArray("items");
            for (int i = 0; i < L.length(); i++) items.add(L.optJSONObject(i));
            renderChips();
            show();
        });
    }

    private void renderChips() {
        chips.removeAllViews();
        boolean higher = data != null && "higher".equals(data.optString("game"));
        String gName = higher ? "⚖️ Quale è più alta?" : "❓ Chi è?";
        TextView a1 = Ui.chip(a, (!game ? "✓ " : "") + "📖 Scopri (" + items.size() + ")", v -> { game = false; renderChips(); show(); stage.requestFocus(); });
        TextView a2 = Ui.chip(a, (game ? "✓ " : "") + gName + (stars > 0 ? "  ⭐" + stars : ""), v -> { game = true; renderChips(); show(); });
        if (!game) { a1.setTextColor(0xFF000000); Ui.focusable(a1, 18, accent); } else { a2.setTextColor(0xFF000000); Ui.focusable(a2, 18, accent); }
        chips.addView(a1);
        chips.addView(Ui.space(a, 8, 1));
        chips.addView(a2);
    }

    private void card(JSONObject p) {
        String im = p.optString("img");
        if (!im.isEmpty()) { big.setText(""); Img.load(img, im, 1100); }
        else { Img.load(img, "", 0); big.setText(p.optString("big")); }
        if (!p.optString("color").isEmpty()) try { stage.setBackground(Ui.round((Color.parseColor(p.optString("color")) & 0x00FFFFFF) | 0x33000000, dp(20))); } catch (Exception ignored) { }
        name.setText(p.optString("name"));
        name.setTextSize(p.optString("name").length() > 16 ? 40 : 54);
        JSONArray l = p.optJSONArray("lines");
        StringBuilder sb = new StringBuilder();
        if (!im.isEmpty()) sb.append("📏 ").append(p.optString("big")).append("\n");
        for (int i = 0; l != null && i < l.length(); i++) sb.append(l.optString(i)).append("\n");
        lines.setText(sb.toString().trim());
        text.setText(p.optString("text"));
    }

    private void show() {
        answers.removeAllViews();
        if (items.isEmpty()) return;
        if (game) { play(); return; }
        idx = ((idx % items.size()) + items.size()) % items.size();
        stage.setBackground(Ui.round(0xFF181D27, dp(20)));
        card(items.get(idx));
        if (!data.optString("credit").isEmpty()) text.append("\n\n" + data.optString("credit"));
    }

    private void readAloud() {
        if (items.isEmpty()) return;
        JSONObject p = items.get(idx);
        String h = p.optInt("m") > 0 ? ", alta " + p.optInt("m") + " metri. " : ". ";
        say(p.optString("name") + h + p.optString("text"));
    }

    private void play() {
        answered = false;
        List<JSONObject> pool = new ArrayList<>(items);
        Collections.shuffle(pool, rnd);
        boolean higher = "higher".equals(data.optString("game"));
        stage.setBackground(Ui.round(0xFF181D27, dp(20)));
        if (higher) {
            JSONObject x = pool.get(0), y = pool.get(1);
            if (x.optInt("m") == y.optInt("m")) y = pool.get(2);
            final JSONObject A = x, B = y;
            Img.load(img, "", 0);
            big.setText("⛰");
            name.setText("Quale è più alta?");
            name.setTextSize(44);
            lines.setText("");
            text.setText("");
            say("Quale è più alta? " + A.optString("name") + " o " + B.optString("name") + "?");
            View f = null;
            for (JSONObject o : new JSONObject[]{A, B}) {
                TextView b = answer(o.optString("name"));
                b.setOnClickListener(v -> {
                    if (answered) return;
                    answered = true;
                    JSONObject hi = A.optInt("m") > B.optInt("m") ? A : B;
                    boolean ok = o == hi;
                    if (ok) stars++;
                    b.setBackground(Ui.round(ok ? Ui.GREEN : Ui.RED, dp(18)));
                    lines.setText(A.optString("name") + ": " + A.optString("big") + "\n" + B.optString("name") + ": " + B.optString("big"));
                    text.setText(ok ? "🎉 Bravissimo!" : "Quasi! La più alta è " + hi.optString("name"));
                    say(ok ? "Bravissimo! " + hi.optString("name") + " è più alta" : "Quasi! È più alta " + hi.optString("name"));
                    renderChips();
                    stage.postDelayed(() -> { if (game) show(); }, 4000);
                });
                if (f == null) f = b;
            }
            if (f != null) f.post(f::requestFocus);
        } else {
            JSONObject right = pool.get(0);
            List<JSONObject> opts = new ArrayList<>(pool.subList(0, Math.min(3, pool.size())));
            Collections.shuffle(opts, rnd);
            Img.load(img, "", 0);
            big.setText("❓");
            name.setText("Chi è?");
            name.setTextSize(44);
            JSONArray l = right.optJSONArray("lines");
            lines.setText(l != null && l.length() > 0 ? l.optString(0) + (l.length() > 2 ? "\n" + l.optString(2) : "") : "");
            text.setText(right.optString("text").replaceAll("(?i)" + java.util.regex.Pattern.quote(right.optString("name").split(" ")[0]), "…"));
            View f = null;
            for (JSONObject o : opts) {
                TextView b = answer(o.optString("name"));
                b.setOnClickListener(v -> {
                    if (answered) return;
                    boolean ok = o == right;
                    b.setBackground(Ui.round(ok ? Ui.GREEN : Ui.RED, dp(18)));
                    if (!ok) { say("Quasi! Riprova!"); return; }
                    answered = true;
                    stars++;
                    big.setText(right.optString("big"));
                    name.setText(right.optString("name"));
                    say("Bravissimo! È " + right.optString("name"));
                    renderChips();
                    stage.postDelayed(() -> { if (game) show(); }, 3500);
                });
                if (f == null) f = b;
            }
            if (f != null) f.post(f::requestFocus);
        }
    }

    private TextView answer(String s) {
        TextView b = Ui.bold(a, s, 28, Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(18), dp(10), dp(18), dp(10));
        Ui.focusable(b, 18, 0xFF2A3245);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, 0);
        answers.addView(b, lp);
        return b;
    }
}
