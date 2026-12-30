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

/** 🧠 La plancia del coach: oggi, prossimi 7 giorni (allenamenti spostabili), tendenze, obiettivi e studi (/api/hub, uguale al PC). */
public class CoachHubScreen extends Screen {
    private static final String[] WD = {"dom", "lun", "mar", "mer", "gio", "ven", "sab"};
    private LinearLayout body, actions;
    private View first;
    private long loadedAt;
    private String openDay;
    private boolean paused;

    private final boolean her;
    public CoachHubScreen(MainActivity a) { this(a, ""); }
    public CoachHubScreen(MainActivity a, String who) { super(a); her = "giulia".equals(who); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(her ? "💜 Giulia" : "🧠 La plancia del coach", her ? "Come sta, e un'idea leggera per oggi" : "Come siamo messi, in una schermata", her ? 0xFFFF9EC7 : 0xFF5AA9FF));
        ScrollView sc = new ScrollView(a);
        sc.setFocusable(false);
        body = Ui.col(a);
        sc.addView(body);
        main.addView(sc, Ui.weightV(1));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); if (System.currentTimeMillis() - loadedAt > 5 * 60_000) refresh(); }

    @Override
    public void refresh() { load(60_000); }

    private void load(long age) {
        loadedAt = System.currentTimeMillis();
        Backend.api(her ? "/api/hub?who=giulia" : "/api/hub", age, (o, saved) -> { setUpdated(saved, o != null); render(o); });
    }

    // ---------- piccoli aiuti ----------
    private static String day(String iso, boolean num) {
        try {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.set(Integer.parseInt(iso.substring(0, 4)), Integer.parseInt(iso.substring(5, 7)) - 1, Integer.parseInt(iso.substring(8, 10)), 12, 0);
            return WD[c.get(java.util.Calendar.DAY_OF_WEEK) - 1] + (num ? " " + c.get(java.util.Calendar.DAY_OF_MONTH) : "");
        } catch (Exception e) { return iso; }
    }
    private static String num(double v) { return Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(Locale.ITALY, "%.1f", v); }
    private static String list(JSONArray x) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; x != null && i < x.length(); i++) s.append(i > 0 ? "\n" : "").append("• ").append(x.optString(i));
        return s.toString();
    }
    private static String work(JSONObject p) {
        return p.optString("icon") + " " + p.optString("name") + (p.isNull("km") ? "" : " " + num(p.optDouble("km")) + " km") + (p.isNull("min") ? "" : " " + p.optInt("min") + "'") + (p.optBoolean("done") ? " ✅" : "");
    }
    private static int famColor(String f) {
        switch (f) {
            case "hard": return 0xFFFF7FAE;
            case "gym": return 0xFFFFA95C;
            case "bike": return 0xFF4FD6A8;
            case "mob": case "rest": return 0xFFB79CFF;
            default: return 0xFF7CB8FF;
        }
    }
    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        body.addView(v, lp);
    }
    private LinearLayout tile(LinearLayout row, int color) {
        LinearLayout p = Ui.col(a);
        p.setPadding(dp(12), dp(10), dp(12), dp(10));
        Ui.focusable(p, 14, color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        if (row.getChildCount() > 0) lp.setMargins(dp(8), 0, 0, 0);
        row.addView(p, lp);
        return p;
    }
    private void big(String t, List<String[]> l) { a.open(new BigTextScreen(a, t, "", l.toArray(new String[0][]), null)); }

    // ---------- schermata ----------
    private void render(JSONObject H) {
        body.removeAllViews();
        first = null;
        if (H == null || H.isNull("say") || !H.has("say")) { body.addView(empty("Dati non disponibili ora: riprova tra poco.")); return; }

        LinearLayout hero = Ui.row(a);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(22), dp(14), dp(22), dp(14));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, her ? new int[]{0xFF8A3F86, 0xFF4A2A78, 0xFF14183A} : new int[]{0xFF2447B8, 0xFF16306F, 0xFF0E1A35});
        bg.setCornerRadius(dp(20));
        hero.setBackground(bg);
        JSONObject rec = H.optJSONObject("recovery"), rd = H.optJSONObject("ready");
        LinearLayout ht = Ui.col(a);
        ht.addView(Ui.bold(a, H.optString("say"), 32, 0xFFFFFFFF));
        ht.addView(Ui.lines(Ui.text(a, (her ? "💡 L'idea di oggi: " : "") + H.optString("sub"), 16, 0xFFC8D6F3), 3));
        ht.addView(Ui.lines(Ui.text(a, H.optString("how"), 13, 0xFF9FB9EA), 2));
        if (!H.optString("spirit").isEmpty()) { TextView q = Ui.bold(a, "“" + H.optString("spirit") + "”", 17, 0xFFFFFFFF); q.setPadding(0, dp(8), 0, 0); ht.addView(Ui.lines(q, 2)); }
        hero.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        RingView ring = null;
        if (rec != null) ring = new RingView(a).set(100f * rec.optInt("day") / Math.max(1, rec.optInt("total")), 0xFF7CC0FF, rec.optInt("day") + "/" + rec.optInt("total"), "giorni");
        else if (rd != null && !rd.isNull("score")) { String lv = rd.optString("level"); ring = new RingView(a).set(rd.optInt("score"), "green".equals(lv) ? 0xFF3DDC97 : "yellow".equals(lv) ? 0xFFFFD43B : 0xFFFF5D6C, String.valueOf(rd.optInt("score")), her ? "sonno" : "prontezza"); }
        if (ring != null) { LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(128), dp(128)); rp.setMargins(dp(20), 0, 0, 0); hero.addView(ring, rp); }
        add(hero);

        // prossimi 7 giorni
        paused = !H.isNull("pause");
        JSONArray W = H.optJSONArray("week");
        LinearLayout days = Ui.row(a);
        days.setGravity(Gravity.TOP);
        actions = Ui.col(a);
        View back = null;
        for (int i = 0; W != null && i < W.length(); i++) {
            JSONObject d = W.optJSONObject(i);
            JSONArray races = d.optJSONArray("races"), plan = d.optJSONArray("plan");
            LinearLayout p = tile(days, races != null && races.length() > 0 ? 0xFF4A3B10 : i == 0 ? 0xFF1D3557 : Ui.SURFACE);
            p.setMinimumHeight(dp(92));
            p.addView(Ui.bold(a, i == 0 ? "Oggi" : day(d.optString("d"), true), 15, i == 0 ? 0xFF7CC0FF : Ui.TEXT));
            JSONObject sl = d.optJSONObject("slot");
            if (plan != null && plan.length() > 0 && sl != null) p.addView(Ui.oneLine(Ui.text(a, sl.optBoolean("ok") ? "🕔 dalle " + sl.optString("t") : "👶 difficile uscire", 11, sl.optBoolean("ok") ? 0xFF9FB9EA : 0xFFFFB454)));
            else if (!d.isNull("shift")) p.addView(Ui.oneLine(Ui.text(a, d.optString("shift"), 11, Ui.MUTED)));
            for (int k = 0; races != null && k < races.length(); k++) p.addView(Ui.lines(Ui.bold(a, "🏁 " + races.optString(k), 12, 0xFFFFD43B), 2));
            for (int k = 0; plan != null && k < plan.length(); k++) { JSONObject wk = plan.optJSONObject(k); p.addView(Ui.lines(Ui.bold(a, work(wk), 12, famColor(wk.optString("fam"))), 2)); }
            if ((races == null || races.length() == 0) && (plan == null || plan.length() == 0)) p.addView(Ui.text(a, "libero", 12, Ui.MUTED));
            p.setOnClickListener(v -> showDay(d));
            if (first == null) first = p;
            if (d.optString("d").equals(openDay)) { back = p; showDay(d); }
        }
        if (!her) { add(days); add(actions); }

        // tendenze
        JSONArray T = H.optJSONArray("trends");
        LinearLayout tr = Ui.row(a);
        for (int i = 0; T != null && i < T.length(); i++) {
            JSONObject t = T.optJSONObject(i);
            boolean judged = !t.isNull("good"), ok = t.optBoolean("good");
            String cmp = t.isNull("before") ? "" : t.optInt("dir") == 0 ? "come il solito" : (t.optInt("dir") > 0 ? "▲" : "▼") + " prima " + num(t.optDouble("before"));
            int c = !judged ? Ui.MUTED : ok ? 0xFF3DDC97 : 0xFFFFB454;
            LinearLayout p = tile(tr, Ui.SURFACE);
            p.addView(Ui.oneLine(Ui.text(a, t.optString("name"), 12, Ui.MUTED)));
            p.addView(Ui.oneLine(Ui.bold(a, num(t.optDouble("now")) + " " + t.optString("unit"), 17, Ui.TEXT)));
            JSONArray sp = t.optJSONArray("spark");
            List<Double> v = new ArrayList<>();
            for (int k = 0; sp != null && k < sp.length(); k++) if (!sp.isNull(k)) v.add(sp.optDouble(k));
            double[] dv = new double[v.size()];
            for (int k = 0; k < dv.length; k++) dv[k] = v.get(k);
            p.addView(new Spark(a).set(dv, 0xFF5AA9FF), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28)));
            p.addView(Ui.oneLine(Ui.text(a, cmp, 12, c)));
        }
        final JSONArray hb = H.optJSONArray("hrvBand");
        for (int i = 0; i < tr.getChildCount(); i++) { final JSONObject one = T.optJSONObject(i); tr.getChildAt(i).setOnClickListener(x -> a.open(new TrendScreen(a, one, hb))); }
        add(tr);
        if (her && first == null && tr.getChildCount() > 0) first = tr.getChildAt(0);
        if (her) { care(H); if (first != null) first.requestFocus(); return; }

        // 🔎 ultima corsa spiegata
        JSONObject lr = H.optJSONObject("run");
        if (lr != null) {
            LinearLayout rr = Ui.row(a);
            LinearLayout p = tile(rr, Ui.SURFACE);
            p.addView(Ui.bold(a, "🔎 La tua ultima corsa · " + day(lr.optString("d"), true), 16, Ui.ACCENT));
            String head = String.format(Locale.ITALY, "%.2f", lr.optDouble("km")) + " km · " + lr.optInt("min") + " minuti · " + lr.optString("pace") + "/km" + (lr.isNull("hr") ? "" : " · " + lr.optInt("hr") + " battiti, massimo " + lr.optInt("hrMax"));
            p.addView(Ui.bold(a, head, 18, Ui.TEXT));
            JSONArray lg = lr.optJSONArray("good"), lf = lr.optJSONArray("fix"), lp = lr.optJSONArray("laps");
            for (int i = 0; lg != null && i < lg.length(); i++) p.addView(Ui.lines(Ui.text(a, "👍 " + lg.optString(i), 14, 0xFF8FE3BE), 2));
            for (int i = 0; lf != null && i < lf.length(); i++) p.addView(Ui.lines(Ui.text(a, "👉 " + lf.optString(i), 14, 0xFFFFC27A), 2));
            StringBuilder ls = new StringBuilder();
            for (int i = 0; lp != null && i < lp.length(); i++) { JSONArray q = lp.optJSONArray(i); ls.append(i > 0 ? "\n" : "").append("km ").append(i + 1).append(":  ").append(q.optString(0)).append(q.isNull(1) ? "" : "  ·  " + q.optInt(1) + " battiti"); }
            List<String[]> rl = new ArrayList<>();
            rl.add(new String[]{head, list(lg) + "\n" + list(lf)});
            if (ls.length() > 0) rl.add(new String[]{"Chilometro per chilometro", ls.toString()});
            p.setOnClickListener(x -> { if (lr.optString("id").isEmpty()) big("🔎 La tua ultima corsa", rl); else a.open(new RunOpenScreen(a, lr.optString("id"), "")); });
            add(rr);
        }
        // ⛰ la scalata: una montagna per obiettivo
        JSONArray G = H.optJSONArray("goals");
        if (G != null && G.length() > 0) {
            LinearLayout cl = Ui.row(a);
            cl.setGravity(Gravity.TOP);
            List<String[]> gl = new ArrayList<>();
            for (int i = 0; i < G.length() && i < 2; i++) {
                JSONObject g = G.optJSONObject(i);
                JSONArray s = g.optJSONArray("steps");
                StringBuilder r = new StringBuilder();
                for (int k = 0; s != null && k < s.length(); k++) { JSONObject x = s.optJSONObject(k); r.append(k > 0 ? "  →  " : "").append(x.optBoolean("done") ? "✅ " : "").append(x.optString("t")); }
                String t = g.optString("name") + " in " + g.optString("target"), now = g.isNull("now") ? "–" : g.optString("now");
                LinearLayout p = tile(cl, Ui.SURFACE);
                p.addView(Ui.oneLine(Ui.bold(a, "⛰ " + t, 18, Ui.TEXT)));
                TextView nw = Ui.text(a, "oggi ~" + now + " · passo " + g.optString("pace") + "/km", 13, Ui.MUTED);
                nw.setPadding(0, 0, 0, dp(8));
                p.addView(nw);
                p.addView(new ClimbView(a).set(H.optJSONObject("climb"), g, i % 2 == 1), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                gl.add(new String[]{t, "Oggi: ~" + now + " (previsione Garmin, da riconfermare correndo dopo uno stop)\n\nTappe: " + r});
            }
            for (int i = 0; i < cl.getChildCount(); i++) cl.getChildAt(i).setOnClickListener(x -> big("⛰ La tua scalata", gl));
            add(cl);
        }
        // 🏆 traguardi
        JSONArray Q = H.optJSONArray("badges");
        if (Q != null && Q.length() > 0) {
            LinearLayout bd = Ui.row(a);
            List<String[]> ql = new ArrayList<>();
            for (int i = 0; i < Q.length(); i++) {
                JSONObject x = Q.optJSONObject(i);
                boolean dn = x.optBoolean("done");
                String val = dn ? "✅ conquistato" : num(x.optDouble("now")) + " di " + num(x.optDouble("goal")) + " " + x.optString("unit");
                LinearLayout p = tile(bd, dn ? 0xFF3A2F10 : Ui.SURFACE);
                p.setGravity(Gravity.CENTER_HORIZONTAL);
                p.addView(new RingView(a).set(x.optInt("pct"), dn ? 0xFFFFD43B : 0xFF7CC0FF, x.optString("icon"), ""), new LinearLayout.LayoutParams(dp(64), dp(64)));
                TextView nm = Ui.bold(a, x.optString("name"), 12, Ui.TEXT), vl = Ui.text(a, val, 11, dn ? 0xFFFFD43B : Ui.MUTED);
                nm.setGravity(Gravity.CENTER); vl.setGravity(Gravity.CENTER);
                p.addView(Ui.lines(nm, 2));
                p.addView(Ui.lines(vl, 2));
                ql.add(new String[]{x.optString("icon") + " " + x.optString("name"), x.optString("how") + "\nAdesso: " + val});
            }
            for (int i = 0; i < bd.getChildCount(); i++) bd.getChildAt(i).setOnClickListener(x -> big("🏆 Traguardi", ql));
            add(bd);
        }

        // punto della settimana e studi
        LinearLayout two = Ui.row(a);
        two.setGravity(Gravity.TOP);
        JSONObject R = H.optJSONObject("review");
        if (R != null) {
            LinearLayout p = tile(two, Ui.SURFACE);
            p.addView(Ui.bold(a, "📝 Il punto della settimana", 16, 0xFFFF9F45));
            p.addView(Ui.lines(Ui.text(a, R.optString("sum"), 13, Ui.TEXT), 6));
            List<String[]> rl = new ArrayList<>();
            rl.add(new String[]{"In breve", R.optString("sum")});
            rl.add(new String[]{"👍 Bene", list(R.optJSONArray("good"))});
            rl.add(new String[]{"🔧 Da migliorare", list(R.optJSONArray("better"))});
            rl.add(new String[]{"➡️ La prossima settimana", list(R.optJSONArray("next"))});
            if (R.optJSONArray("learned") != null && R.optJSONArray("learned").length() > 0) rl.add(new String[]{"🎓 Cosa ho imparato per te", list(R.optJSONArray("learned"))});
            p.setOnClickListener(x -> big("📝 Il punto della settimana", rl));
        }
        JSONObject S = H.optJSONObject("study");
        if (S != null) {
            LinearLayout p = tile(two, Ui.SURFACE);
            p.addView(Ui.bold(a, "📚 Cosa sta studiando il coach", 16, 0xFF7CC0FF));
            JSONArray it = S.optJSONArray("items");
            List<String[]> sl = new ArrayList<>();
            sl.add(new String[]{"Come funziona", "Ogni notte un argomento nuovo dalle riviste scientifiche. Questi sono riassunti automatici ancora da verificare: non cambiano i tuoi allenamenti. I consigli si basano su " + S.optInt("verified") + " fonti controllate."});
            for (int i = 0; it != null && i < it.length(); i++) {
                JSONObject x = it.optJSONObject(i);
                if (i < 3) p.addView(Ui.lines(Ui.text(a, x.optString("icon") + " " + x.optString("title"), 13, Ui.TEXT), 2));
                sl.add(new String[]{x.optString("icon") + " " + x.optString("title"), x.optString("says") + (x.optString("limits").isEmpty() ? "" : "\nQuanto è sicuro: " + x.optString("limits")) + "\n" + x.optString("journal") + " " + x.optString("year")});
            }
            p.addView(Ui.text(a, "Prossimo argomento: " + S.optString("next"), 12, Ui.MUTED));
            p.setOnClickListener(x -> big("📚 Cosa sta studiando il coach", sl));
        }
        add(two);

        LinearLayout ch = Ui.row(a);
        ch.addView(Ui.chip(a, "❤️ Corpo e salute", x -> a.open(new BodyScreen(a))));
        ch.addView(Ui.space(a, 8, 1));
        ch.addView(Ui.chip(a, "🏅 Atleta", x -> a.open(new RunScreen(a))));
        ch.addView(Ui.space(a, 8, 1));
        ch.addView(Ui.chip(a, "🧘 Esercizi", x -> a.open(new ExercisesScreen(a, "cri"))));
        ch.addView(Ui.space(a, 8, 1));
        ch.addView(Ui.chip(a, "🏁 Prossime gare", x -> a.open(new RacesScreen(a))));
        add(ch);
        View f = back != null ? back : first;
        if (f != null) f.requestFocus();
    }

    /** 💜 Schede con esercizi spiegati e consigli leggeri. */
    private void care(JSONObject H) {
        JSONArray C = H.optJSONArray("cards");
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.TOP);
        for (int i = 0; C != null && i < C.length(); i++) {
            JSONObject c = C.optJSONObject(i);
            JSONArray it = c.optJSONArray("items");
            String t = c.optString("icon") + " " + c.optString("title");
            LinearLayout p = tile(row, Ui.SURFACE);
            p.addView(Ui.lines(Ui.bold(a, t, 16, 0xFFFF9EC7), 2));
            List<String[]> l = new ArrayList<>();
            for (int k = 0; it != null && k < it.length(); k++) {
                JSONArray q = it.optJSONArray(k);
                if (k < 4) p.addView(Ui.lines(Ui.text(a, q.optString(0), 13, Ui.TEXT), 2));
                l.add(new String[]{q.optString(0), q.optJSONArray(1) != null ? list(q.optJSONArray(1)) : q.optString(1)});
            }
            p.addView(Ui.text(a, "Apri ›", 12, Ui.MUTED));
            p.setOnClickListener(x -> big(t, l));
        }
        if (row.getChildCount() > 0) add(row);
        LinearLayout ch = Ui.row(a);
        ch.addView(Ui.chip(a, "🏃 Le sue attività", x -> a.open(new RunListScreen(a, "giulia", ""))));
        ch.addView(Ui.space(a, 8, 1));
        ch.addView(Ui.chip(a, "❤️ Salute nel dettaglio", x -> a.open(new HealthScreen(a, "giulia"))));
        ch.addView(Ui.space(a, 8, 1));
        ch.addView(Ui.chip(a, "🧘 Esercizi", x -> a.open(new ExercisesScreen(a, "giulia"))));
        add(ch);
    }

    /** Sotto la settimana: gli allenamenti del giorno scelto, con i tasti per spostarli. */
    /** ⏸ Pausa dal divano: il programma e l'orologio si sistemano da soli. */
    private void pauseRow() {
        LinearLayout r = Ui.row(a);
        r.setPadding(0, dp(4), 0, 0);
        if (paused) r.addView(Ui.chip(a, "▶ Riprendo gli allenamenti", x -> pause("resume", null)));
        else {
            r.addView(Ui.text(a, "⏸ Pausa:", 14, Ui.MUTED));
            String[][] w = {{"malato", "😷 Sono malato"}, {"via", "✈️ Sono via"}, {"altro", "🧳 Altro"}};
            for (String[] k : w) { r.addView(Ui.space(a, 8, 1)); r.addView(Ui.chip(a, k[1], x -> pause("pause", k[0]))); }
        }
        actions.addView(r);
    }

    private void pause(String op, String why) {
        JSONObject b = new JSONObject();
        try { b.put("op", op); if (why != null) { b.put("why", why); b.put("from", openDay); } } catch (Exception ignored) { }
        Backend.post("/api/plan", b, (o, t) -> { a.toast(o == null ? "Non riesco a salvare adesso, riprova" : o.optString("msg")); load(0); });
    }

    private void showDay(JSONObject d) {
        openDay = d.optString("d");
        actions.removeAllViews();
        JSONArray plan = d.optJSONArray("plan");
        if (plan == null || plan.length() == 0) {
            LinearLayout r = Ui.row(a);
            r.addView(Ui.text(a, day(openDay, true) + ": niente in programma.", 14, Ui.MUTED));
            r.addView(Ui.space(a, 12, 1));
            r.addView(Ui.chip(a, "🧠 Proponi questa settimana", x -> send("week", null, 0)));
            actions.addView(r);
            pauseRow();
            return;
        }
        for (int i = 0; i < plan.length(); i++) {
            JSONObject p = plan.optJSONObject(i);
            String id = p.optString("id"), warn = list(p.optJSONArray("warn"));
            LinearLayout box = Ui.col(a);
            box.setPadding(dp(14), dp(10), dp(14), dp(10));
            box.setBackground(Ui.round(0xFF14203A, dp(14)));
            box.addView(Ui.bold(a, work(p), 16, Ui.TEXT));
            if (!p.optString("note").isEmpty()) box.addView(Ui.text(a, p.optString("note"), 14, 0xFFC8D6F3));
            if (!warn.isEmpty()) box.addView(Ui.text(a, warn, 13, 0xFFFFB454));
            LinearLayout r = Ui.row(a);
            r.setPadding(0, dp(8), 0, 0);
            r.addView(Ui.chip(a, "◀ Giorno prima", x -> send("move", id, -1)));
            r.addView(Ui.space(a, 8, 1));
            r.addView(Ui.chip(a, "Giorno dopo ▶", x -> send("move", id, 1)));
            r.addView(Ui.space(a, 8, 1));
            r.addView(Ui.chip(a, "Due giorni dopo ▶▶", x -> send("move", id, 2)));
            r.addView(Ui.space(a, 8, 1));
            r.addView(Ui.chip(a, p.optBoolean("done") ? "↺ Da rifare" : "✅ Fatto", x -> send("done", id, 0)));
            box.addView(r);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(8));
            actions.addView(box, lp);
        }
        pauseRow();
    }

    private void send(String op, String id, int n) {
        JSONObject b = new JSONObject();
        try { b.put("op", op); if (id != null) b.put("id", id); if (n != 0) b.put("n", n); if (id == null) b.put("d", openDay); } catch (Exception ignored) { }
        Backend.post("/api/plan", b, (o, t) -> {
            if (o == null) { a.toast("Non riesco a salvare adesso, riprova"); return; }
            JSONArray w = o.optJSONArray("warn");
            a.toast(w != null && w.length() > 0 ? "🧠 " + w.optString(0) : o.optString("msg"));
            load(0);
        });
    }
}
