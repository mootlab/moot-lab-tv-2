package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 🧍 Corpo e andamenti: figura dei muscoli, radar, obiettivi, sedute e grafici (stessi calcoli del PC, /api/body). */
public class BodyScreen extends Screen {
    private BodyView front, back;
    private LinearLayout right;
    private TextView headline;
    private View first;
    private long loadedAt;

    public BodyScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🧍 Corpo e andamenti", "Stima da allenamenti e Garmin: a colpo d'occhio cosa è stanco e cosa allenare", 0xFF5AA9FF));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout l = Ui.col(a);
        l.setPadding(dp(14), dp(10), dp(14), dp(10));
        l.setBackground(Ui.round(0xFF14203A, dp(18)));
        headline = Ui.bold(a, "Carico…", 17, 0xFFC8D6F3);
        l.addView(Ui.lines(headline, 2));
        LinearLayout figs = Ui.row(a);
        front = new BodyView(a);
        back = new BodyView(a);
        figs.addView(front, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        figs.addView(back, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        l.addView(figs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        l.addView(Ui.text(a, "🔵 riposato  🟢 allenato bene  🟠 affaticato  ⚪ da allenare  🔴 dolore o da proteggere", 11, Ui.MUTED));
        cols.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        cols.addView(Ui.space(a, 14, 1));
        ScrollView sr = new ScrollView(a);
        sr.setFocusable(false);
        right = Ui.col(a);
        sr.addView(right);
        cols.addView(sr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/body", 5 * 60_000, (o, saved) -> { setUpdated(saved, o != null); render(o); });
    }

    private void box(String title, String body, int color, List<String[]> big) {
        LinearLayout p = Ui.col(a);
        p.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(p, 16, Ui.SURFACE);
        p.addView(Ui.bold(a, title, 17, color));
        if (!body.isEmpty()) { TextView b = Ui.text(a, body, 13, Ui.TEXT); b.setPadding(0, dp(4), 0, 0); p.addView(Ui.lines(b, 5)); }
        p.setOnClickListener(v -> a.open(new BigTextScreen(a, title, "", big.toArray(new String[0][]), null)));
        if (first == null) first = p;
        add(p);
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        right.addView(v, lp);
    }

    private static String join(JSONArray x, String sep) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; x != null && i < x.length(); i++) { if (i > 0) s.append(sep); s.append(x.optString(i)); }
        return s.toString();
    }

    private static List<String[]> one(String t, String b) { List<String[]> l = new ArrayList<>(); l.add(new String[]{t, b}); return l; }

    private void chart(LinearLayout p, String label, JSONArray s, int col, int color) {
        List<Double> v = new ArrayList<>();
        for (int i = 0; s != null && i < s.length(); i++) { JSONArray r = s.optJSONArray(i); if (r != null && !r.isNull(col)) v.add(r.optDouble(col)); }
        if (v.size() < 2) return;
        double[] d = new double[v.size()];
        for (int i = 0; i < d.length; i++) d[i] = v.get(i);
        double last = d[d.length - 1];
        TextView t = Ui.text(a, label + " · ultimo " + (Math.abs(last - Math.round(last)) < 0.05 ? String.valueOf(Math.round(last)) : String.format(Locale.ITALY, "%.1f", last)), 12, Ui.MUTED);
        t.setPadding(0, dp(8), 0, dp(2));
        p.addView(t);
        p.addView(new Spark(a).set(d, color), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
    }

    private void render(JSONObject B) {
        right.removeAllViews();
        first = null;
        if (B == null || B.optJSONObject("geo") == null) { headline.setText("Dati non disponibili ora"); right.addView(empty("Riprova tra poco.")); return; }
        JSONArray M = B.optJSONArray("muscles");
        front.set(B.optJSONObject("geo"), M, false);
        back.set(B.optJSONObject("geo"), M, true);
        String line = join(B.optJSONArray("line"), "\n");
        headline.setText(Ui.emo(line));
        List<String[]> ml = new ArrayList<>();
        for (int i = 0; M != null && i < M.length(); i++) {
            JSONObject m = M.optJSONObject(i);
            String ex = "protect".equals(m.optString("state")) || B.optJSONObject("recovery") != null ? "" : "\nEsercizi: " + join(m.optJSONArray("ex"), ", ");
            ml.add(new String[]{m.optString("name") + " · " + m.optString("label"), "Recupero stimato " + m.optInt("recovered") + "%" + (m.optInt("free") > 0 ? ", pronto tra circa " + m.optInt("free") + " ore" : "") + (m.isNull("last") ? "" : "\nUltima volta: " + m.optString("last") + " · " + m.optString("from")) + (m.isNull("note") ? "" : "\nDolore: " + m.optString("note") + " (" + m.optInt("level") + "/10)") + ex});
        }
        box("💪 Muscolo per muscolo", "Recupero, ultima volta e come allenarlo", 0xFF5AA9FF, ml);

        JSONArray R = B.optJSONArray("radar");
        if (R != null && R.length() > 2) {
            LinearLayout p = Ui.col(a);
            p.setPadding(dp(16), dp(12), dp(16), dp(12));
            Ui.focusable(p, 16, Ui.SURFACE);
            p.addView(Ui.bold(a, "🕸 Radar da atleta", 17, 0xFF7CC0FF));
            String[] lb = new String[R.length()];
            float[] v = new float[R.length()];
            List<String[]> bl = new ArrayList<>();
            for (int i = 0; i < lb.length; i++) { JSONObject r = R.optJSONObject(i); v[i] = (float) r.optDouble("v"); lb[i] = r.optString("k"); bl.add(new String[]{lb[i] + ": " + r.optInt("v") + "/100", r.optString("how")}); }
            RadarView rv = new RadarView(a);
            rv.set(lb, v, new float[0], 0);
            p.addView(rv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(230)));
            if (!B.isNull("radarNote")) p.addView(Ui.text(a, B.optString("radarNote"), 12, Ui.MUTED));
            p.setOnClickListener(x -> a.open(new BigTextScreen(a, "🕸 Radar da atleta", "", bl.toArray(new String[0][]), null)));
            add(p);
        }
        JSONArray G = B.optJSONArray("goals");
        if (G != null && G.length() > 0) {
            StringBuilder s = new StringBuilder();
            List<String[]> bl = new ArrayList<>();
            for (int i = 0; i < G.length(); i++) {
                JSONObject g = G.optJSONObject(i);
                String t = g.optString("name") + " in " + g.optString("target");
                s.append(i > 0 ? "\n" : "").append(t).append(" · oggi ~").append(g.optString("now", "–")).append(g.isNull("next") ? "" : " · prossima tappa " + g.optString("next"));
                bl.add(new String[]{t, "Passo " + g.optString("pace") + "/km\nPrevisione oggi: " + g.optString("now", "–") + (g.isNull("next") ? "" : "\nProssima tappa: " + g.optString("next")) + "\n\nLa previsione viene da Garmin: dopo lo stop va riconfermata correndo."});
            }
            box("🎯 Verso i tuoi obiettivi", s.toString(), Ui.ACCENT, bl);
        }
        JSONArray L = B.optJSONArray("log");
        if (L == null || L.length() == 0) box("🏋️ Allenamenti segnati", "Ancora nessuno: tocca 🏋️ Allenamento sul bot", 0xFFFF9F45, one("Come si fa", "Sul bot Telegram tocca 🏋️ Allenamento e scrivi, per esempio:\n\nsquat 4x10 40kg, plank 3x60s, rulli 30 min\n\nSi può fare anche dal PC e dall'iPhone, nella pagina Corpo e andamenti."));
        else {
            List<String[]> bl = new ArrayList<>();
            for (int i = 0; i < L.length(); i++) {
                JSONObject e = L.optJSONObject(i), g = e.optJSONObject("garmin");
                String x = join(e.optJSONArray("ex"), "\n"), k = join(e.optJSONArray("cardio"), "\n");
                bl.add(new String[]{e.optString("d"), x + (x.isEmpty() || k.isEmpty() ? "" : "\n") + k + (g != null ? "\n⌚ Garmin: " + g.optInt("min") + " minuti" + (g.isNull("hr") ? "" : ", " + g.optInt("hr") + " bpm") : "")});
            }
            box("🏋️ Allenamenti segnati", bl.get(0)[0] + "\n" + bl.get(0)[1], 0xFFFF9F45, bl);
        }
        JSONObject T = B.optJSONObject("trends");
        if (T != null) {
            LinearLayout p = Ui.col(a);
            p.setPadding(dp(16), dp(12), dp(16), dp(12));
            Ui.focusable(p, 16, Ui.SURFACE);
            p.addView(Ui.bold(a, "📈 Andamenti", 17, Ui.TEXT));
            chart(p, "HRV di notte, ms (120 giorni)", T.optJSONArray("hrv"), 1, 0xFF3DDC97);
            chart(p, "Battiti a riposo (120 giorni)", T.optJSONArray("rhr"), 1, 0xFFFF6FA8);
            chart(p, "Ore di sonno (120 notti)", T.optJSONArray("sleep"), 1, 0xFF7F8CFF);
            chart(p, "Stress medio (30 giorni)", T.optJSONArray("stress"), 1, 0xFFE8EEF7);
            chart(p, "Energia ricaricata, Body Battery (30 giorni)", T.optJSONArray("stress"), 2, 0xFF5AA9FF);
            add(p);
        }
        LinearLayout ch = Ui.row(a);
        ch.addView(Ui.chip(a, "🧠 Il coach", x -> a.open(new CoachHubScreen(a))));
        ch.addView(Ui.space(a, 8, 1));
        ch.addView(Ui.chip(a, "🏅 Profilo atleta", x -> a.open(new CoachScreen(a))));
        ch.addView(Ui.space(a, 8, 1));
        ch.addView(Ui.chip(a, "❤️ Salute", x -> a.open(new HealthScreen(a, "cri"))));
        add(ch);
        if (first != null) first.requestFocus();
    }
}
