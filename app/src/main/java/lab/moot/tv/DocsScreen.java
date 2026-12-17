package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 📁 Documenti dell'atleta: certificato medico, tessera della società, abbonamenti, con le scadenze,
 * e i dati per compilare le iscrizioni alle gare (società, codice FIDAL, numero tessera…) scritti grandi.
 * Si inseriscono dal PC (Allenamento e salute → Documenti); la TV li mostra soltanto.
 */
public class DocsScreen extends Screen {

    private static final int RED = 0xFFFF5A5A;
    private LinearLayout body;
    private View first;

    public DocsScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📁 Documenti", "Certificato, tessere, abbonamenti e i dati per iscriversi alle gare · si aggiornano dal PC", RED));
        ScrollView sc = new ScrollView(a);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico…"));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/atleta", 10 * 60_000, (o, saved) -> {
            if (o == null || o.optJSONArray("docs") == null) return;
            setUpdated(o.optLong("at", saved), true);
            render(o);
        });
    }

    private static String it(String d) { return d != null && d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) : ""; }

    private void render(JSONObject o) {
        body.removeAllViews();
        first = null;
        JSONArray docs = o.optJSONArray("docs");
        for (int i = 0; i < docs.length(); i++) {
            JSONObject d = docs.optJSONObject(i);
            String k = d.optString("k");
            String ic = k.equals("cert") ? "🩺" : k.equals("club") ? "🏃" : k.equals("gym") ? "🏋️" : k.equals("pool") ? "🏊" : "📄";
            String state = d.optString("state");
            int col = state.equals("scaduto") ? RED : state.startsWith("scade") ? Ui.ORANGE : state.equals("da inserire") ? Ui.FAINT : Ui.GREEN;
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(14), dp(10), dp(14), dp(10));
            Ui.focusable(r, 14, Ui.SURFACE);
            if (first == null) first = r;
            r.addView(Ui.bold(a, Ui.emo(ic), 30, Ui.TEXT), new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout c = Ui.col(a);
            c.addView(Ui.bold(a, Ui.or(d.optString("name"), "da inserire dal PC"), 20, Ui.TEXT));
            String sub = d.optString("what");
            if (!d.optString("card").isEmpty()) sub += (sub.isEmpty() ? "" : "\n") + "Tessera n. " + d.optString("card");
            if (!d.optString("code").isEmpty()) sub += (sub.isEmpty() ? "" : "\n") + "Codice società " + d.optString("code");
            if (!d.optString("to").isEmpty()) sub += (sub.isEmpty() ? "" : "\n") + (d.optString("from").isEmpty() ? "" : "Dal " + it(d.optString("from")) + " ") + "al " + it(d.optString("to"));
            c.addView(Ui.lines(Ui.text(a, sub, 15, Ui.MUTED), 5));
            r.addView(c, Ui.weightW(1));
            r.addView(Ui.bold(a, state, 17, col));
            add(r);
        }

        body.addView(SportViews.section(a, "📝 Dati per le iscrizioni alle gare"));
        LinearLayout p = Ui.panel(a);
        Ui.focusable(p, 14, Ui.SURFACE);
        JSONArray f = o.optJSONArray("fields");
        for (int i = 0; f != null && i < f.length(); i++) {
            JSONObject x = f.optJSONObject(i);
            if (x.optString("v").isEmpty() || x.optString("k").equals("cf") || x.optString("k").equals("phone")) continue; // codice fiscale e telefono solo sul PC
            LinearLayout r = Ui.row(a);
            r.setPadding(0, dp(3), 0, dp(3));
            r.addView(Ui.text(a, x.optString("label"), 16, Ui.MUTED), new LinearLayout.LayoutParams(dp(260), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.lines(Ui.bold(a, x.optString("v"), 19, Ui.TEXT), 2), Ui.weightW(1));
            p.addView(r);
        }
        JSONObject ready = o.optJSONObject("ready");
        JSONArray miss = ready != null ? ready.optJSONArray("missing") : null;
        if (miss != null && miss.length() > 0) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < miss.length(); i++) sb.append(i > 0 ? ", " : "").append(miss.optString(i));
            p.addView(Ui.lines(Ui.bold(a, "Da completare dal PC: " + sb, 15, Ui.ORANGE), 3));
        }
        add(p);
        body.addView(Ui.text(a, "Si cambiano dal PC → Allenamento e salute → 📁 Documenti (lì c'è anche il tasto per copiarli nei moduli).", 13, Ui.FAINT));
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(8), 0, 0);
        body.addView(v, lp);
    }
}
