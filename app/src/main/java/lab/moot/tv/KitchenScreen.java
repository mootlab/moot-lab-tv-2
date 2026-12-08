package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/**
 * Cucina: ricette del giorno (GialloZafferano, Gambero Rosso) con ingredienti letti dalla pagina;
 * nella mia versione uovo e lattosio sono segnati in ROSSO. Le mie ricette scritte in chat, cosa è di stagione, vino.
 */
public class KitchenScreen extends Screen {

    static final int ORANGE = 0xFFE67E22, ALLERGY = 0xFFFF3B30, ALLERGY_BG = 0xFF3A1414;
    private LinearLayout grid;
    private TextView mineChip;
    private View first;
    private long loadedAt;
    private JSONObject data;
    private boolean showMine;
    private String listKey = "daily";

    public KitchenScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🍳 Cucina", Config.GENITORI ? "Ricette del giorno da GialloZafferano e Gambero Rosso · di stagione"
                : "Ricette del giorno · uovo e lattosio in ROSSO · le mie ricette · di stagione · vino", ORANGE));
        LinearLayout bar = Ui.row(a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Calendar now = Calendar.getInstance();
        TextView season = Ui.chip(a, "🧺 Di stagione · " + now.get(Calendar.DAY_OF_MONTH) + " " + SeasonScreen.MONTHS[now.get(Calendar.MONTH)].toLowerCase(Locale.ITALY), v -> a.open(new SeasonScreen(a)));
        first = season;
        bar.addView(Ui.chip(a, "🍽 Ricette del giorno", v -> { showMine = false; listKey = "daily"; render(); }));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, Config.GENITORI ? "✅ Per Cri: senza uova e lattosio" : "✅ Per me: senza uova e lattosio", v -> { showMine = false; listKey = "safe"; render(); }));
        bar.addView(Ui.space(a, 8, 1));
        if (!Config.GENITORI) {
            mineChip = Ui.chip(a, "📖 Le mie ricette", v -> { showMine = true; listKey = "mine"; render(); });
            bar.addView(mineChip);
            bar.addView(Ui.space(a, 8, 1));
        }
        bar.addView(season);
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, Config.GENITORI ? "🍷 Vino" : "🍷 Vino e la mia cantina", v -> a.open(new WineScreen(a))));
        bar.addView(Ui.space(a, 8, 1));
        bar.addView(Ui.chip(a, "📰 Notizie di cucina", v -> a.open(new TopicTabsScreen(a, "📰 Notizie di cucina", "Articoli, ricette e curiosità dai siti più famosi: da leggere per spunti e passatempo", 0xFFE67E22,
                new String[][]{{"🟡 GialloZafferano", "Cucina: GialloZafferano", "Le ricette e gli articoli più recenti del sito di ricette più famoso d'Italia."},
                        {"🦐 Gambero Rosso", "Cucina: Gambero Rosso", "Ristoranti, vino, chef, guide e tendenze dalla rivista storica della cucina italiana."},
                        {"📖 Altre riviste", "Cucina: riviste e spunti", "La Cucina Italiana, Il Cucchiaio d'Argento, Dissapore, Agrodolce, Scatti di Gusto, Identità Golose, Cookist e Benedetta."}}))));
        main.addView(bar);
        main.addView(Ui.space(a, 1, 10));
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFocusable(false);
        grid = Ui.col(a);
        sv.addView(grid);
        main.addView(sv, Ui.weightV(1));
        grid.addView(empty("Carico le ricette…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/kitchen", 10 * 60_000, (o, saved) -> {
            if (o == null) return;
            data = o;
            setUpdated(saved, true);
            JSONArray mine = o.optJSONArray("mine");
            if (mineChip != null) mineChip.setText("📖 Le mie ricette" + (mine != null && mine.length() > 0 ? " (" + mine.length() + ")" : ""));
            render();
        });
    }

    private void render() {
        grid.removeAllViews();
        JSONArray arr = data == null ? null : data.optJSONArray(listKey);
        if (arr == null || arr.length() == 0) {
            grid.addView(empty(showMine ? "Nessuna ricetta ancora. Scrivimela in chat (anche a parole tue): la sistemo passo per passo, spiegata da principiante, e compare qui senza aggiornare l'app."
                    : "Ricette non disponibili in questo momento."));
            return;
        }
        if (listKey.equals("safe")) {
            TextView t = Ui.bold(a, (Config.GENITORI ? "Ricette da cucinare per Cri: niente uova e niente latte." : "Ricette pensate per te: niente uova e niente latte.") + " Ogni ricetta ha la lista della spesa e i passaggi spiegati uno alla volta, con i trucchi per non sbagliare.", 12, Ui.GREEN);
            t.setPadding(dp(4), 0, 0, dp(8));
            grid.addView(t);
        } else if (!Config.GENITORI && !showMine) {
            TextView warn = Ui.text(a, "Uovo e lattosio li cerco negli ingredienti della ricetta: è un aiuto, non una garanzia. Controlla sempre le etichette dei prodotti.", 11, Ui.FAINT);
            warn.setPadding(dp(4), 0, 0, dp(8));
            grid.addView(warn);
        }
        LinearLayout row = null;
        for (int i = 0; i < arr.length(); i++) {
            if (i % 4 == 0) { row = Ui.row(a); row.setGravity(Gravity.TOP); grid.addView(row); grid.addView(Ui.space(a, 1, 10)); }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i % 4 > 0) lp.setMargins(dp(10), 0, 0, 0);
            row.addView(card(arr.optJSONObject(i)), lp);
        }
        int pad = arr.length() % 4;
        for (int k = pad; pad != 0 && k < 4; k++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1);
            lp.setMargins(dp(10), 0, 0, 0);
            row.addView(new View(a), lp);
        }
    }

    private View card(JSONObject r) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(8), dp(8), dp(8), dp(10));
        boolean bad = !Config.GENITORI && ("si".equals(r.optString("egg")) || "si".equals(r.optString("milk")));
        Ui.focusable(c, 12, bad ? ALLERGY_BG : Ui.SURFACE);
        String img = r.optString("img");
        if (!img.isEmpty()) {
            ImageView iv = Ui.image(a, 10, 10);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            c.addView(iv, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(120)));
            Img.load(iv, img, 480);
            c.addView(Ui.space(a, 1, 6));
        }
        c.addView(Ui.lines(Ui.bold(a, r.optString("title"), 14, Ui.TEXT), 2));
        String meta = (r.optString("category").isEmpty() ? "" : r.optString("category") + " · ") + Ui.or(r.optString("source"), "Le mie ricette") + (r.optInt("time") > 0 ? " · " + r.optInt("time") + " min" : "") + (r.optString("difficulty").isEmpty() ? "" : " · " + r.optString("difficulty"));
        c.addView(Ui.oneLine(Ui.text(a, meta, 11, Ui.MUTED)));
        if (!Config.GENITORI) c.addView(allergyLine(a, r, 12));
        c.setOnClickListener(v -> a.open(new RecipeScreen(a, r)));
        return c;
    }

    /** "⚠️ UOVO · LATTOSIO" in rosso grassetto, "✓ senza uovo e lattosio" in verde, oppure "da controllare". */
    static TextView allergyLine(android.content.Context a, JSONObject r, float sp) {
        String e = r.optString("egg"), m = r.optString("milk");
        StringBuilder bad = new StringBuilder();
        if ("si".equals(e)) bad.append("UOVO");
        if ("si".equals(m)) bad.append(bad.length() > 0 ? " · " : "").append("LATTOSIO");
        StringBuilder maybe = new StringBuilder();
        if ("forse".equals(e) || "?".equals(e)) maybe.append("uovo");
        if ("forse".equals(m) || "?".equals(m)) maybe.append(maybe.length() > 0 ? " e " : "").append("lattosio");
        TextView t;
        if (bad.length() > 0) t = Ui.bold(a, "⚠️ CONTIENE " + bad + (maybe.length() > 0 ? " · forse " + maybe : ""), sp, ALLERGY);
        else if (maybe.length() > 0) t = Ui.bold(a, "⚠️ Da controllare: " + maybe, sp, ALLERGY);
        else t = Ui.bold(a, "✓ Senza uovo e lattosio negli ingredienti", sp, Ui.GREEN);
        t.setPadding(0, Ui.dp(a, 4), 0, 0);
        return Ui.lines(t, 2);
    }
}
