package lab.moot.tv;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * 📲 Studio per il lavoro: le guide (es. il palmare del magazzino) spiegate semplici, scritte grandi.
 * A sinistra le sezioni (basi, parole e tasti, una guida per ogni funzione, piano, quiz, bigino),
 * a destra il contenuto: passi numerati, schermate rifatte in grande, consigli e quiz col telecomando.
 * Il contenuto arriva dal database privato (/api/workstudy): nel codice non c'è niente.
 */
public class WorkStudyScreen extends Screen {

    static final int ACC = 0xFF4FD1C5;
    private JSONObject data;
    private LinearLayout menu, body;
    private ScrollView bodySv;
    private String tab = "basi";
    private View first;
    private final Map<String, int[]> quiz = new HashMap<>(); // id → {indice, giuste, risposta(-1), finito}

    public WorkStudyScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("📲 Studio lavoro", "Le guide spiegate semplici · OK su una sezione per aprirla", ACC));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));
        ScrollView msv = new ScrollView(a);
        msv.setFocusable(false);
        menu = Ui.col(a);
        msv.addView(menu);
        cols.addView(msv, new LinearLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.MATCH_PARENT));
        cols.addView(Ui.space(a, 14, 1));
        bodySv = new ScrollView(a);
        bodySv.setFocusable(false);
        body = Ui.col(a);
        bodySv.addView(body);
        cols.addView(bodySv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        body.addView(Ui.text(a, "Carico le guide…", 18, Ui.MUTED));
        return root;
    }

    @Override public View firstFocus() { return first; }

    @Override
    public void refresh() {
        Backend.api("/api/workstudy", 30 * 60_000L, (o, saved) -> {
            if (o == null) { if (data == null) { body.removeAllViews(); body.addView(Ui.text(a, "Guide non disponibili ora.", 18, Ui.MUTED)); } return; }
            if (o.optBoolean("guest")) { body.removeAllViews(); body.addView(Ui.text(a, "👥 Non disponibile in modalità ospiti.", 18, Ui.MUTED)); return; }
            if (o.optBoolean("empty") || o.optJSONArray("modules") == null) { body.removeAllViews(); body.addView(Ui.text(a, "Nessuna guida ancora.", 18, Ui.MUTED)); return; }
            boolean firstLoad = data == null;
            data = o;
            renderMenu();
            if (firstLoad) renderBody();
        });
    }

    private boolean seen(String id) {
        JSONObject p = data != null ? data.optJSONObject("prog") : null;
        JSONObject s = p != null ? p.optJSONObject("seen") : null;
        return s != null && s.has(id);
    }

    private void renderMenu() {
        menu.removeAllViews();
        first = null;
        item("basi", "🧭 Le basi");
        item("parole", "📖 Parole e tasti");
        JSONArray M = data.optJSONArray("modules");
        int done = 0;
        for (int i = 0; M != null && i < M.length(); i++) {
            JSONObject m = M.optJSONObject(i);
            if (seen(m.optString("id"))) done++;
            item(m.optString("id"), m.optString("icon") + " " + m.optString("title").replace("Utilità · ", "🔎 "));
        }
        item("piano", "🗓 Piano di studio");
        item("finale", "❓ Quiz finale");
        item("bigino", "📋 Bigino");
        item("chiedi", "🙋 Da chiedere");
        item("ordine", "🗂 Ordine delle pagine");
        TextView pr = Ui.text(a, "✅ " + done + " guide su " + (M != null ? M.length() : 0) + " studiate", 13, done > 0 && M != null && done == M.length() ? Ui.GREEN : Ui.MUTED);
        pr.setPadding(dp(8), dp(10), 0, 0);
        menu.addView(pr);
    }

    private void item(String id, String label) {
        TextView t = Ui.bold(a, label + (seen(id) ? "  ✅" : ""), 15, id.equals(tab) ? 0xFF000000 : Ui.TEXT);
        t.setPadding(dp(12), dp(9), dp(12), dp(9));
        Ui.focusable(t, 12, id.equals(tab) ? ACC : Ui.SURFACE);
        t.setOnClickListener(v -> { tab = id; renderMenu(); renderBody(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(6));
        menu.addView(t, lp);
        if (first == null || id.equals(tab)) first = t;
    }

    // ---------- blocchi grafici ----------
    private LinearLayout panel(String title, String text) {
        LinearLayout p = Ui.panel(a);
        Ui.focusable(p, 14, Ui.SURFACE);
        if (title != null && !title.isEmpty()) p.addView(Ui.bold(a, title, 21, ACC));
        if (text != null && !text.isEmpty()) p.addView(Ui.text(a, text, 19, Ui.TEXT));
        add(p);
        return p;
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, dp(10));
        body.addView(v, lp);
    }

    private TextView screenBox(String s) {
        TextView t = Ui.text(a, s, 16, 0xFFD7E3F4);
        t.setTypeface(Typeface.MONOSPACE);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        t.setBackground(Ui.round(0xFF151B26, dp(10)));
        return t;
    }

    private void title(String t, String sub) {
        body.addView(Ui.bold(a, t, 26, Ui.TEXT));
        if (sub != null && !sub.isEmpty()) {
            TextView s = Ui.text(a, sub, 15, Ui.MUTED);
            s.setPadding(0, 0, 0, dp(10));
            body.addView(s);
        }
    }

    private void renderBody() {
        body.removeAllViews();
        bodySv.scrollTo(0, 0);
        if (data == null) return;
        JSONArray M = data.optJSONArray("modules");
        JSONObject mod = null;
        for (int i = 0; M != null && i < M.length(); i++) if (M.optJSONObject(i).optString("id").equals(tab)) mod = M.optJSONObject(i);
        if (mod != null) { module(mod); return; }
        switch (tab) {
            case "basi": {
                title(data.optString("title"), data.optString("sub"));
                panel(null, data.optString("intro"));
                JSONArray B = data.optJSONArray("basics");
                for (int i = 0; B != null && i < B.length(); i++) panel(B.optJSONArray(i).optString(0), B.optJSONArray(i).optString(1));
                LinearLayout p = panel("📲 Il menu principale", null);
                p.addView(screenBox(data.optString("menu")));
                JSONObject sc = data.optJSONObject("screens");
                if (sc != null) {
                    LinearLayout q = panel("🖥 " + sc.optString("title"), null);
                    q.addView(screenBox(sc.optString("screen")));
                    JSONArray r = sc.optJSONArray("read");
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; r != null && i < r.length(); i++) sb.append(i + 1).append(". ").append(r.optString(i)).append("\n");
                    q.addView(Ui.text(a, sb.toString().trim(), 18, Ui.TEXT));
                }
                break;
            }
            case "parole": {
                title("📖 Parole e tasti", "I tasti F si scrivono nel campo (es. F10) e poi Enter");
                JSONArray K = data.optJSONArray("keys");
                for (int i = 0; K != null && i < K.length(); i++) { JSONArray k = K.optJSONArray(i); panel("⌨️ " + k.optString(0) + " · " + k.optString(1), k.optString(2)); }
                JSONArray G = data.optJSONArray("glossary");
                for (int i = 0; G != null && i < G.length(); i++) { JSONArray g = G.optJSONArray(i); panel(g.optString(0), g.optString(1)); }
                break;
            }
            case "piano": {
                title("🗓 Piano di studio", "Fino al 1° febbraio: una guida al giorno, poi il quiz");
                JSONArray P = data.optJSONArray("plan");
                for (int i = 0; P != null && i < P.length(); i++) panel(P.optJSONArray(i).optString(0), P.optJSONArray(i).optString(1));
                break;
            }
            case "finale": title("❓ Quiz finale", "Su tutte le guide"); quiz("finale", data.optJSONArray("final")); break;
            case "bigino": {
                title("📋 Bigino", "Cosa devo fare → dove vado nel menu");
                JSONArray C = data.optJSONArray("cheat");
                for (int i = 0; C != null && i < C.length(); i++) { JSONArray c = C.optJSONArray(i); LinearLayout p = panel(c.optString(0), null); p.addView(screenBox(c.optString(1))); }
                break;
            }
            case "chiedi": {
                title("🙋 Da chiedere", "Alla collega o al responsabile, i primi giorni");
                JSONArray Q = data.optJSONArray("ask");
                for (int i = 0; Q != null && i < Q.length(); i++) panel(null, "• " + Q.optString(i));
                break;
            }
            case "ordine": {
                JSONObject o = data.optJSONObject("order");
                title("🗂 Ordine delle pagine", o != null ? o.optString("text") : "");
                JSONArray it = o != null ? o.optJSONArray("items") : null;
                for (int i = 0; it != null && i < it.length(); i++) panel(null, "• " + it.optString(i));
                break;
            }
        }
    }

    private void module(JSONObject m) {
        title(m.optString("icon") + " " + m.optString("title"), "📍 " + m.optString("path"));
        panel("🎯 A cosa serve", m.optString("goal"));
        if (!m.optString("missing").isEmpty()) { LinearLayout p = panel("⚠️ Attenzione", m.optString("missing")); ((TextView) p.getChildAt(0)).setTextColor(Ui.ORANGE); }
        JSONArray S = m.optJSONArray("steps");
        for (int i = 0; S != null && i < S.length(); i++) {
            JSONArray st = S.optJSONArray(i);
            LinearLayout p = panel((i + 1) + ".  " + st.optString(0), st.optString(1));
            if (st.length() > 2 && !st.optString(2).isEmpty()) p.addView(screenBox(st.optString(2)));
        }
        JSONArray X = m.optJSONArray("special");
        for (int i = 0; X != null && i < X.length(); i++) panel("⚙️ " + X.optJSONArray(i).optString(0), X.optJSONArray(i).optString(1));
        JSONArray T = m.optJSONArray("tips");
        if (T != null && T.length() > 0) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < T.length(); i++) sb.append("• ").append(T.optString(i)).append("\n");
            panel("💡 Consigli", sb.toString().trim());
        }
        body.addView(Ui.bold(a, "❓ Mettiti alla prova", 22, Ui.TEXT));
        quiz(m.optString("id"), m.optJSONArray("quiz"));
        final String id = m.optString("id");
        TextView done = Ui.chip(a, seen(id) ? "✅ Già studiato" : "✅ Segna come studiato", v -> mark(id));
        add(done);
    }

    private void mark(String id) {
        try {
            JSONObject b = new JSONObject().put("op", "seen").put("id", id);
            Backend.post("/api/workstudy", b, (o, s) -> {
                if (o != null && o.optJSONObject("prog") != null) try { data.put("prog", o.optJSONObject("prog")); } catch (Exception ignored) { }
                renderMenu();
                renderBody();
            });
        } catch (Exception ignored) { }
    }

    private void quiz(String id, JSONArray qs) {
        if (qs == null || qs.length() == 0) return;
        int[] st = quiz.get(id);
        if (st == null) { st = new int[]{0, 0, -1, 0}; quiz.put(id, st); }
        final int[] S = st;
        LinearLayout box = Ui.panel(a);
        if (S[3] == 1) {
            box.addView(Ui.bold(a, (S[1] == qs.length() ? "🏆 " : S[1] * 2 >= qs.length() ? "👍 " : "📚 ") + S[1] + " giuste su " + qs.length(), 24, S[1] == qs.length() ? Ui.GREEN : Ui.TEXT));
            TextView again = Ui.chip(a, "🔁 Rifai il quiz", v -> { quiz.remove(id); renderBody(); });
            box.addView(again);
            add(box);
            return;
        }
        JSONArray q = qs.optJSONArray(S[0]);
        box.addView(Ui.text(a, "Domanda " + (S[0] + 1) + " di " + qs.length(), 14, Ui.MUTED));
        box.addView(Ui.bold(a, q.optString(0), 21, Ui.TEXT));
        JSONArray opts = q.optJSONArray(1);
        int right = q.optInt(2);
        View firstOpt = null;
        for (int k = 0; opts != null && k < opts.length(); k++) {
            final int kk = k;
            TextView b = Ui.bold(a, opts.optString(k), 19, Ui.TEXT);
            b.setPadding(dp(14), dp(10), dp(14), dp(10));
            int col = S[2] < 0 ? Ui.SURFACE_2 : k == right ? 0xFF1F6F43 : k == S[2] ? 0xFF7A2A2A : Ui.SURFACE_2;
            Ui.focusable(b, 12, col);
            b.setOnClickListener(v -> {
                if (S[2] >= 0) return;
                S[2] = kk;
                if (kk == right) S[1]++;
                renderBody();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, dp(6), 0, 0);
            box.addView(b, lp);
            if (firstOpt == null) firstOpt = b;
        }
        View next = null;
        if (S[2] >= 0) {
            box.addView(Ui.text(a, (S[2] == right ? "✅ Giusto! " : "❌ Non proprio. ") + q.optString(3), 18, S[2] == right ? Ui.GREEN : Ui.ORANGE));
            TextView n = Ui.chip(a, S[0] + 1 < qs.length() ? "Avanti ▶" : "Vedi il risultato", v -> {
                S[0]++; S[2] = -1;
                if (S[0] >= qs.length()) {
                    S[3] = 1;
                    try { Backend.post("/api/workstudy", new JSONObject().put("op", "quiz").put("id", id).put("ok", S[1]).put("tot", qs.length()), (o, s) -> { }); } catch (Exception ignored) { }
                }
                renderBody();
            });
            box.addView(n);
            next = n;
        }
        add(box);
        final View focusMe = next != null ? next : firstOpt;
        if (focusMe != null && (S[0] > 0 || S[2] >= 0)) focusMe.post(focusMe::requestFocus);
    }
}
