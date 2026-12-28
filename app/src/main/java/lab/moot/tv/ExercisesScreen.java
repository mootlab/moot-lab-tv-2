package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/** 🧘 Esercizi: scegli tra respiro, stretching, yoga e "prima di dormire"; sotto, il diario con i dati dell'orologio (/api/relax). */
public class ExercisesScreen extends Screen {
    private final String who; // "cri", "giulia" oppure "" (solo gli esercizi, senza diario)
    private LinearLayout body;
    private View first;

    public ExercisesScreen(MainActivity a, String who) { super(a); this.who = who; }

    static String path(String who) { return "/api/relax" + ("giulia".equals(who) ? "?who=giulia" : ""); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("giulia".equals(who) ? "🧘 Esercizi di Giulia" : "🧘 Esercizi", "Scegli e segui il disegno, una posizione alla volta", "giulia".equals(who) ? 0xFFFF9EC7 : 0xFF3DDC97));
        ScrollView sc = new ScrollView(a);
        sc.setFocusable(false);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        body.addView(empty("Carico gli esercizi…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void refresh() { Backend.api(path(who), 20_000, (o, saved) -> { setUpdated(saved, o != null); paint(o); }); }

    private void paint(JSONObject o) {
        JSONArray R = o == null ? null : o.optJSONArray("routines");
        body.removeAllViews();
        first = null;
        if (R == null) { body.addView(empty("Non disponibili ora: riprova tra poco")); return; }
        JSONObject poses = o.optJSONObject("poses");
        LinearLayout row = Ui.row(a);
        for (int i = 0; i < R.length(); i++) {
            JSONObject r = R.optJSONObject(i), w = r.optJSONObject("watch");
            LinearLayout p = Ui.col(a);
            p.setGravity(Gravity.CENTER_HORIZONTAL);
            p.setPadding(dp(12), dp(12), dp(12), dp(12));
            Ui.focusable(p, 16, 0xFF16264A);
            p.addView(new FigureView(a).set(poses.optJSONObject(r.optString("cover")), false), new LinearLayout.LayoutParams(-1, dp(120)));
            android.widget.TextView n = Ui.lines(Ui.bold(a, r.optString("icon") + " " + r.optString("name"), 18, Ui.TEXT), 2), y = Ui.lines(Ui.text(a, r.optString("why"), 13, Ui.MUTED), 3);
            n.setGravity(Gravity.CENTER); y.setGravity(Gravity.CENTER);
            p.addView(n);
            p.addView(Ui.bold(a, r.optInt("min") + " minuti", 16, 0xFFFFD43B));
            p.addView(y);
            if (w != null) p.addView(Ui.text(a, "⌚ " + w.optString("act"), 14, 0xFFC8D6F3));
            p.setOnClickListener(v -> a.open(new ExercisePlayScreen(a, r, poses, o.optString("safe"), who)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) lp.setMargins(dp(10), 0, 0, 0);
            row.addView(p, lp);
            if (first == null) first = p;
        }
        body.addView(row);
        if (!who.isEmpty()) {
            JSONObject ef = o.optJSONObject("effect");
            JSONArray F = ef == null ? null : ef.optJSONArray("facts"), G = o.optJSONArray("log");
            StringBuilder t = new StringBuilder();
            for (int i = 0; F != null && i < F.length(); i++) t.append("• ").append(F.optString(i)).append("\n");
            if (ef != null) t.append(ef.optString("note"));
            LinearLayout two = Ui.row(a);
            two.setGravity(Gravity.TOP);
            two.setPadding(0, dp(14), 0, 0);
            LinearLayout l = Ui.panel(a), d = Ui.panel(a);
            Ui.focusable(l, 14, Ui.SURFACE);
            l.addView(Ui.bold(a, "📈 Ti fanno bene? · questa settimana " + o.optInt("week") + " di " + o.optInt("goal"), 16, 0xFF3DDC97));
            l.addView(Ui.text(a, t.toString(), 15, Ui.TEXT));
            d.addView(Ui.bold(a, "📖 Il diario", 16, 0xFF7CC0FF));
            String[] fc = {"", "🙁", "😐", "🙂"};
            for (int i = 0; G != null && i < Math.min(8, G.length()); i++) {
                JSONObject x = G.optJSONObject(i);
                JSONArray say = x.optJSONArray("say");
                StringBuilder s = new StringBuilder();
                for (int k = 0; say != null && k < say.length(); k++) s.append(k > 0 ? " · " : "").append(say.optString(k));
                String day = x.optString("d"), stt = x.optString("state");
                LinearLayout c = Ui.col(a);
                c.setPadding(dp(12), dp(8), dp(12), dp(8));
                Ui.focusable(c, 10, Ui.SURFACE_2);
                c.addView(Ui.oneLine(Ui.bold(a, x.optString("icon") + " " + x.optString("name") + " " + fc[Math.max(0, Math.min(3, x.optInt("feel")))], 15, Ui.TEXT)));
                c.addView(Ui.lines(Ui.text(a, (day.length() >= 10 ? day.substring(8, 10) + "/" + day.substring(5, 7) : day) + " alle " + x.optString("h") + " · " + x.optInt("min") + " min · " + ("ok".equals(stt) ? "⌚ " + (s.length() > 0 ? s : "registrata") : "wait".equals(stt) ? "aspetto i dati dell'orologio" : "senza orologio"), 13, Ui.MUTED), 2));
                if (!x.isNull("act")) c.setOnClickListener(v -> a.open(new RunOpenScreen(a, x.optString("act"), "giulia".equals(who) ? "giulia" : "")));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(6), 0, 0);
                d.addView(c, lp);
            }
            if (G == null || G.length() == 0) d.addView(Ui.text(a, "Il primo lo trovi qui appena lo finisci.", 14, Ui.MUTED));
            two.addView(l, Ui.weightW(1));
            two.addView(Ui.space(a, 12, 1));
            two.addView(d, Ui.weightW(1.3f));
            body.addView(two);
        }
        if (first != null) first.post(first::requestFocus);
    }
}
