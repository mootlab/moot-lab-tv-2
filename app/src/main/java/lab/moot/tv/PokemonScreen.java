package lab.moot.tv;

import android.graphics.Color;
import android.graphics.PorterDuff;
import android.speech.tts.TextToSpeech;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * ⚡ Pokémon per i bimbi: immagine grande, nome enorme e detto ad alta voce, così si imparano.
 * ⭐ Preferiti (scelti dal PC) · 📚 Tutti i 151 · ▶ Avanti da solo · ❓ "Chi è?" (sagoma nera e 3 risposte grandi).
 * Telecomando: ◀ ▶ cambia · OK ripete il nome · ▲ torna ai pulsanti in alto.
 */
public class PokemonScreen extends Screen implements TextToSpeech.OnInitListener {

    static final int ACC = 0xFFF5C542;
    // pronuncia "all'italiana" di come li dicono i bimbi (la voce italiana leggerebbe Squirtle come "squir-tle")
    static final Map<String, String> SAY = new HashMap<>();
    static {
        String[] s = {"Squirtle", "Squìrtol", "Wartortle", "Uortòrtol", "Blastoise", "Blàstois", "Charmander", "Ciàrmander", "Charmeleon", "Ciarmìlion",
                "Charizard", "Ciàrizard", "Butterfree", "Bàtterfri", "Jigglypuff", "Gìgglipaf", "Wigglytuff", "Uìgglitaf", "Psyduck", "Sàidak",
                "Golduck", "Gòldak", "Eevee", "Ìvi", "Mewtwo", "Miutù", "Mew", "Miù", "Gengar", "Ghèngar", "Pikachu", "Pikaciù", "Raichu", "Raiciù",
                "Meowth", "Miàus", "Snorlax", "Snòrlaks", "Bulbasaur", "Bulbasàur", "Dragonite", "Dràgonait", "Lucario", "Lucàrio", "Greninja", "Greningia",
                "Squirtle Squad", "Squìrtol Squad", "Pidgey", "Pìgi", "Machamp", "Maciàmp", "Geodude", "Gìodud", "Onix", "Ònics", "Cubone", "Kiùbon",
                "Vaporeon", "Vapòreon", "Jolteon", "Giòlteon", "Flareon", "Flèreon", "Gyarados", "Gìarados", "Magikarp", "Màgikarp", "Haunter", "Hònter", "Ditto", "Dìtto"};
        for (int i = 0; i + 1 < s.length; i += 2) SAY.put(s[i], s[i + 1]);
    }

    private JSONObject data;
    private final List<JSONObject> fav = new ArrayList<>(), all = new ArrayList<>();
    private String mode = "fav", who = "";
    private int idx = 0, stars = 0;
    private boolean auto = false, answered = false;
    private long autoAt = 0;
    private TextToSpeech tts;
    private boolean ttsOk = false;
    private final Random rnd = new Random();

    private LinearLayout chips, answers;
    private FrameLayout stage;
    private ImageView img;
    private TextView name, num, types, hint, title;
    private View first;

    public PokemonScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF10131A);
        root.setKeepScreenOn(true);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        title = Ui.bold(a, "⚡ Pokémon", 22, ACC);
        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(title);
        top.addView(Ui.space(a, 16, 1));
        chips = Ui.row(a);
        top.addView(chips, Ui.weightW(1));
        main.addView(top);
        // palco a tutto schermo: immagine a sinistra, nome enorme a destra
        stage = new FrameLayout(a);
        stage.setFocusable(true);
        stage.setFocusableInTouchMode(true);
        stage.setBackground(Ui.round(0xFF181D27, dp(20)));
        stage.setOnFocusChangeListener((v, has) -> stage.setBackground(Ui.round(has ? 0xFF1F2636 : 0xFF181D27, dp(20))));
        stage.setOnKeyListener((v, code, e) -> {
            if (e.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (mode.equals("quiz")) return false;
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT) { step(1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_LEFT) { step(-1); return true; }
            if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) { sayCurrent(); return true; }
            return false;
        });
        LinearLayout inner = Ui.row(a);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        inner.setPadding(dp(24), dp(12), dp(24), dp(12));
        img = new ImageView(a);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        inner.addView(img, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        LinearLayout side = Ui.col(a);
        side.setGravity(Gravity.CENTER_VERTICAL);
        side.setPadding(dp(24), 0, 0, 0);
        num = Ui.text(a, "", 18, Ui.MUTED);
        name = Ui.bold(a, "", 72, Color.WHITE);
        name.setShadowLayer(dp(4), 0, dp(2), 0xAA000000);
        types = Ui.text(a, "", 26, Color.WHITE);
        answers = Ui.col(a);
        hint = Ui.text(a, "", 14, Ui.FAINT);
        side.addView(num);
        side.addView(name);
        side.addView(types);
        side.addView(answers);
        side.addView(Ui.space(a, 1, 14));
        side.addView(hint);
        inner.addView(side, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        stage.addView(inner, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.setMargins(0, dp(10), 0, 0);
        main.addView(stage, sp);
        renderChips();
        name.setText("Carico i Pokémon…");
        return root;
    }

    @Override public View firstFocus() { return stage; }

    @Override
    public void refresh() {
        if (data != null) return;
        Backend.api("/api/pokemon", 6 * 3600_000L, (o, saved) -> {
            if (o == null) { if (data == null) name.setText("Pokémon non disponibili ora"); return; }
            data = o;
            who = o.optString("who", "");
            fav.clear(); all.clear();
            JSONArray f = o.optJSONArray("fav"), l = o.optJSONArray("all");
            for (int i = 0; f != null && i < f.length(); i++) fav.add(f.optJSONObject(i));
            for (int i = 0; l != null && i < l.length(); i++) all.add(l.optJSONObject(i));
            title.setText("⚡ Pokémon" + (who.isEmpty() ? "" : " di " + who));
            if (fav.isEmpty()) mode = "all";
            renderChips();
            show();
        });
    }

    // ▶ avanti da solo: un controllo al secondo (il tick delle pagine è ogni 30 secondi)
    private final Runnable autoLoop = new Runnable() {
        @Override public void run() {
            if (stage == null || !stage.isAttachedToWindow()) return;
            if (auto && !mode.equals("quiz") && System.currentTimeMillis() - autoAt > 8000) step(1);
            stage.postDelayed(this, 1000);
        }
    };

    @Override
    public void onShow() {
        if (tts == null) try { tts = new TextToSpeech(a, this); } catch (Exception ignored) { }
        if (stage != null) { stage.removeCallbacks(autoLoop); stage.postDelayed(autoLoop, 1000); }
        super.onShow();
    }

    @Override
    public void onHide() {
        auto = false;
        if (stage != null) stage.removeCallbacks(autoLoop);
        if (tts != null) { try { tts.stop(); tts.shutdown(); } catch (Exception ignored) { } tts = null; ttsOk = false; }
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS || tts == null) return;
        int r = tts.setLanguage(Locale.ITALIAN);
        ttsOk = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
        if (ttsOk) { tts.setSpeechRate(0.85f); tts.setPitch(1.1f); }
    }

    private void say(String t) {
        if (tts != null && ttsOk) try { tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "pk"); } catch (Exception ignored) { }
    }

    private static String spoken(String n) { String s = SAY.get(n); return s != null ? s : n; }

    private List<JSONObject> list() { return mode.equals("fav") && !fav.isEmpty() ? fav : all; }

    private void renderChips() {
        chips.removeAllViews();
        String[][] M = {{"fav", "⭐ Preferiti" + (fav.isEmpty() ? "" : " (" + fav.size() + ")")}, {"all", "📚 Tutti (" + (all.isEmpty() ? 151 : all.size()) + ")"}, {"quiz", "❓ Chi è?" + (stars > 0 ? "  ⭐" + stars : "")}};
        for (String[] m : M) {
            TextView c = Ui.chip(a, (m[0].equals(mode) ? "✓ " : "") + m[1], v -> { mode = m[0]; idx = 0; auto = false; renderChips(); show(); stage.requestFocus(); });
            if (m[0].equals(mode)) { c.setTextColor(0xFF000000); Ui.focusable(c, 18, ACC); }
            chips.addView(c);
            chips.addView(Ui.space(a, 8, 1));
            if (first == null) first = c;
        }
        if (!mode.equals("quiz")) {
            TextView ap = Ui.chip(a, auto ? "⏸ Ferma" : "▶ Avanti da solo", v -> { auto = !auto; autoAt = System.currentTimeMillis(); renderChips(); if (auto) stage.requestFocus(); });
            chips.addView(ap);
        }
    }

    private void step(int d) {
        List<JSONObject> L = list();
        if (L.isEmpty()) return;
        idx = (idx + d + L.size()) % L.size();
        show();
        sayCurrent();
    }

    private void sayCurrent() {
        List<JSONObject> L = list();
        if (L.isEmpty()) return;
        say(spoken(L.get(Math.max(0, Math.min(idx, L.size() - 1))).optString("name")));
    }

    private String art(int id) { return data != null ? data.optString("art").replace("{id}", String.valueOf(id)) : ""; }

    private void typesOf(JSONObject p) {
        JSONObject col = data != null ? data.optJSONObject("colors") : null;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        JSONArray t = p.optJSONArray("types");
        for (int i = 0; t != null && i < t.length(); i++) {
            String ty = t.optString(i);
            int c = 0xFF888888;
            try { if (col != null && col.has(ty)) c = Color.parseColor(col.optString(ty)); } catch (Exception ignored) { }
            if (i > 0) sb.append("  ");
            int st = sb.length();
            sb.append("  ").append(emoji(ty)).append(" ").append(ty).append("  ");
            sb.setSpan(new android.text.style.BackgroundColorSpan(c), st, sb.length(), 0);
            sb.setSpan(new android.text.style.ForegroundColorSpan(0xFF111111), st, sb.length(), 0);
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), st, sb.length(), 0);
        }
        types.setText(sb);
    }

    static String emoji(String t) {
        switch (t) {
            case "Fuoco": return "🔥"; case "Acqua": return "💧"; case "Erba": return "🌿"; case "Elettro": return "⚡"; case "Volante": return "🪶";
            case "Veleno": return "☠️"; case "Psico": return "🔮"; case "Roccia": return "🪨"; case "Terra": return "⛰"; case "Ghiaccio": return "❄️";
            case "Lotta": return "🥊"; case "Coleottero": return "🐛"; case "Spettro": return "👻"; case "Drago": return "🐉"; case "Folletto": return "🧚";
            case "Acciaio": return "⚙️"; case "Buio": return "🌑"; default: return "⭐";
        }
    }

    private void show() {
        answers.removeAllViews();
        if (mode.equals("quiz")) { quiz(); return; }
        List<JSONObject> L = list();
        if (L.isEmpty()) return;
        idx = Math.max(0, Math.min(idx, L.size() - 1));
        JSONObject p = L.get(idx);
        img.clearColorFilter();
        Img.load(img, art(p.optInt("id")), 720);
        num.setText(String.format(Locale.ITALY, "#%03d  ·  %d di %d", p.optInt("id"), idx + 1, L.size()));
        name.setText(p.optString("name"));
        name.setTextSize(p.optString("name").length() > 10 ? 56 : 72);
        typesOf(p);
        hint.setText("◀ ▶ cambia Pokémon · OK ascolta il nome · ▲ pulsanti" + (auto ? " · ▶ va avanti da solo ogni 8 secondi" : ""));
        autoAt = System.currentTimeMillis();
    }

    // ❓ Chi è? Sagoma nera, 3 nomi grandi: quasi sempre tra i preferiti (li conosce), ogni tanto uno nuovo
    private void quiz() {
        answered = false;
        List<JSONObject> pool = new ArrayList<>(fav.size() >= 3 && rnd.nextInt(10) < 7 ? fav : all);
        if (pool.size() < 3) pool = new ArrayList<>(all);
        if (pool.size() < 3) return;
        Collections.shuffle(pool, rnd);
        JSONObject right = pool.get(0);
        List<JSONObject> opts = new ArrayList<>();
        opts.add(right);
        for (JSONObject x : pool) { if (opts.size() >= 3) break; if (x.optInt("id") != right.optInt("id")) opts.add(x); }
        Collections.shuffle(opts, rnd);
        img.setColorFilter(Color.BLACK, PorterDuff.Mode.SRC_ATOP);
        Img.load(img, art(right.optInt("id")), 720);
        num.setText("❓ Chi è questo Pokémon?" + (stars > 0 ? "   ⭐ " + stars : ""));
        name.setText("");
        types.setText("");
        hint.setText("Scegli il nome con le frecce e premi OK");
        say("Chi è questo Pokémon?");
        View firstBtn = null;
        for (JSONObject o : opts) {
            TextView b = Ui.bold(a, o.optString("name"), 34, Color.WHITE);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(20), dp(10), dp(20), dp(10));
            Ui.focusable(b, 18, 0xFF2A3245);
            b.setOnClickListener(v -> {
                if (answered) return;
                if (o.optInt("id") == right.optInt("id")) {
                    answered = true;
                    stars++;
                    img.clearColorFilter();
                    name.setText(right.optString("name"));
                    typesOf(right);
                    b.setBackground(Ui.round(Ui.GREEN, dp(18)));
                    b.setTextColor(0xFF000000);
                    num.setText("🎉 Bravissimo!   ⭐ " + stars);
                    say("Bravissimo! È " + spoken(right.optString("name")) + "!");
                    renderChips();
                    stage.postDelayed(() -> { if (mode.equals("quiz")) { show(); } }, 3500);
                } else {
                    b.setBackground(Ui.round(Ui.RED, dp(18)));
                    b.setAlpha(0.6f);
                    say("Quasi! Riprova!");
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, dp(8), 0, 0);
            answers.addView(b, lp);
            if (firstBtn == null) firstBtn = b;
        }
        if (firstBtn != null) firstBtn.post(firstBtn::requestFocus);
    }
}
