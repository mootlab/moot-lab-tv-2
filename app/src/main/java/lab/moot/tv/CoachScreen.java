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

/**
 * 🏅 Profilo atleta sulla TV: prontezza di oggi, consigli del coach (ognuno si apre in grande con il perché),
 * gare in arrivo, forma/fatica/freschezza, sonno, zone e passi, tecnica di corsa, energia.
 * Gli stessi calcoli della pagina del PC (/api/coach).
 */
public class CoachScreen extends Screen {

    private final String who;
    private LinearLayout left, right;
    private View first;
    private long loadedAt;

    public CoachScreen(MainActivity a) { this(a, "cri"); }
    public CoachScreen(MainActivity a, String who) { super(a); this.who = who; }
    private boolean g() { return "giulia".equals(who); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(g() ? "🏅 Profilo atleta di Giulia" : "🏅 Profilo atleta", "Garmin + Strava messi insieme: come stai, cosa fare e perché", g() ? 0xFFB57EDC : Ui.ACCENT));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        ScrollView sl = new ScrollView(a);
        sl.setFocusable(false);
        left = Ui.col(a);
        sl.addView(left);
        cols.addView(sl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        cols.addView(Ui.space(a, 14, 1));
        ScrollView sr = new ScrollView(a);
        sr.setFocusable(false);
        right = Ui.col(a);
        sr.addView(right);
        cols.addView(sr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2));
        main.addView(cols, Ui.weightV(1));
        left.addView(empty("Calcolo il profilo atleta…"));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 10 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api(g() ? "/api/coach?who=giulia" : "/api/coach", 10 * 60_000, (o, saved) -> {
            setUpdated(saved, o != null);
            render(o);
        });
    }

    private static String hm(double h) {
        if (Double.isNaN(h)) return "–";
        int m = (int) Math.round(h * 60);
        return (m / 60) + "h" + String.format(java.util.Locale.ITALY, "%02d", m % 60);
    }

    private static String n(JSONObject o, String k) {
        if (o == null || !o.has(k) || o.isNull(k)) return "–";
        double v = o.optDouble(k);
        return Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ITALY, "%.1f", v);
    }

    /** Riquadro selezionabile: OK apre il testo in grande. */
    private LinearLayout box(String title, String body, int accent, String[][] big, String bigTitle) {
        LinearLayout p = Ui.col(a);
        p.setPadding(dp(16), dp(12), dp(16), dp(12));
        Ui.focusable(p, 16, Ui.SURFACE);
        TextView t = Ui.bold(a, title, 17, accent);
        p.addView(t);
        if (body != null && !body.isEmpty()) { TextView b = Ui.text(a, body, 13, Ui.TEXT); b.setPadding(0, dp(4), 0, 0); p.addView(Ui.lines(b, 6)); }
        if (big != null) p.setOnClickListener(v -> a.open(new BigTextScreen(a, bigTitle != null ? bigTitle : title, "", big, null)));
        if (first == null) first = p;
        return p;
    }

    private void add(LinearLayout col, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(10));
        col.addView(v, lp);
    }

    private void render(JSONObject X) {
        left.removeAllViews();
        right.removeAllViews();
        first = null;
        if (X == null || X.optBoolean("empty") || X.optJSONObject("readiness") == null) { left.addView(empty("Non ci sono ancora dati Garmin.")); return; }
        JSONObject R = X.optJSONObject("readiness"), load = X.optJSONObject("load"), hrv = X.optJSONObject("hrv"), rhr = X.optJSONObject("rhr"), sl = X.optJSONObject("sleep");
        String lvl = R.optString("level");
        int col = "green".equals(lvl) ? Ui.GREEN : "yellow".equals(lvl) ? Ui.YELLOW : "red".equals(lvl) ? Ui.RED : Ui.MUTED;

        // 🚦 oggi
        StringBuilder why = new StringBuilder();
        JSONArray W = R.optJSONArray("why");
        for (int i = 0; W != null && i < W.length(); i++) why.append("• ").append(W.optString(i)).append("\n");
        JSONObject rc = X.optJSONObject("recovery");
        String recLine = rc != null ? "🩹 Recupero: giorno " + rc.optInt("day") + " di " + rc.optInt("total") + " (" + rc.optString("phase") + "), mancano " + rc.optInt("left") + " giorni\n\n" : "";
        LinearLayout today = box((R.has("score") && !R.isNull("score") ? R.optInt("score") + "/100 · " : "") + R.optString("label"),
                recLine + "HRV " + n(hrv, "avg7") + " ms (" + hrv.optString("state") + ") · battiti " + n(rhr, "avg7") + " · sonno " + hm(sl.optDouble("last", Double.NaN)) + " su " + hm(sl.optDouble("need", 8)),
                col, new String[][]{{"Perché", recLine + why}, {"Come leggerlo", "Prontezza da 0 a 100 calcolata con la tua HRV (rispetto alla TUA normalità), battiti a riposo, sonno, debito di sonno, freschezza e Body Battery, insieme alla prontezza di Garmin.\n\n🟢 sopra 75: puoi spingere · 🟡 50-75: facile o tecnica · 🔴 sotto 50: recupera."}}, "🚦 Come stai oggi");
        add(left, today);

        // 🧠 consigli
        left.addView(Ui.bold(a, "🧠 I consigli del coach", 15, Ui.TEXT));
        left.addView(Ui.space(a, 1, 6));
        JSONArray adv = X.optJSONArray("advice");
        for (int i = 0; adv != null && i < adv.length(); i++) {
            JSONObject c = adv.optJSONObject(i);
            int ac = c.optInt("prio") <= 1 ? Ui.ORANGE : Ui.ACCENT;
            add(left, box(c.optString("icon") + " " + c.optString("title"), "👉 " + c.optString("do"), ac,
                    new String[][]{{"Perché", c.optString("why")}, {"Cosa fare", c.optString("do")}}, c.optString("icon") + " " + c.optString("title")));
        }
        View chips = chips();
        left.addView(chips);

        // 🏁 gare
        JSONArray races = X.optJSONArray("races");
        if (races != null && races.length() > 0) {
            StringBuilder s = new StringBuilder();
            List<String[]> bl = new ArrayList<>();
            for (int i = 0; i < races.length(); i++) {
                JSONObject r = races.optJSONObject(i);
                String line = r.optString("name") + " · tra " + r.optInt("days") + " giorni" + (r.has("pred") && !r.isNull("pred") ? " · previsione " + r.optString("pred") : "") + (r.has("target") && !r.isNull("target") ? " · obiettivo " + r.optString("target") : "");
                if (i < 2) s.append(line).append("\n");
                bl.add(new String[]{r.optString("name"), "Data: " + r.optString("date") + " (tra " + r.optInt("days") + " giorni, " + r.optInt("weeks") + " settimane)\n" + r.optString("km") + " km" + (r.optInt("dplus") > 0 ? " · " + r.optInt("dplus") + " m di salita" : "") + "\nFase del piano: " + r.optString("phase")
                        + (r.has("pred") && !r.isNull("pred") ? "\nPrevisione oggi: " + r.optString("pred") + " (" + r.optString("predPace") + "/km)" : "")
                        + (r.has("target") && !r.isNull("target") ? "\nObiettivo: " + r.optString("target") + " (" + r.optString("targetPace") + "/km)" : "")});
            }
            add(right, box("🏁 Prossime gare", s.toString().trim(), Ui.ACCENT, bl.toArray(new String[0][]), "🏁 Prossime gare"));
        }

        // 📈 forma
        if (load != null) add(right, box("📈 Forma " + n(load, "ctl") + " · fatica " + n(load, "atl") + " · freschezza " + n(load, "tsb"), load.optString("label") + "\nAcuto/cronico " + n(load, "acwr") + " · crescita 7 gg " + n(load, "ramp"), Ui.BLUE,
                new String[][]{{"Cosa vuol dire", "Forma = media degli allenamenti delle ultime 6 settimane. Fatica = media dell'ultima settimana. Freschezza = forma − fatica.\n\nMentre carichi la freschezza è negativa (fino a −10/−25 va bene); il giorno della gara la vuoi tra +5 e +15.\nAcuto/cronico ideale tra 0,8 e 1,3: sopra 1,5 il rischio di infortunio sale."}}, "📈 Forma, fatica e freschezza"));

        // 😴 sonno
        if (sl != null) add(right, box("😴 Sonno: te ne servono " + hm(sl.optDouble("need", 8)), "Media 7 giorni " + hm(sl.optDouble("avg7", Double.NaN)) + " · debito " + hm(sl.optDouble("debt", 0)) + "\nA letto " + sl.optString("bed") + " → sveglia " + sl.optString("wake") + (sl.has("idealBed") && !sl.isNull("idealBed") ? " · ideale entro le " + sl.optString("idealBed") : ""), 0xFF7FB2FF,
                new String[][]{{"Il tuo bisogno di sonno", "Calcolato sulle tue mattine migliori (prontezza e HRV più alte): in quelle notti avevi dormito circa " + hm(sl.optDouble("need", 8)) + ".\n\nIl debito è quanto ti è mancato negli ultimi 7 giorni. Gli orari regolari (± 30 minuti) contano quanto le ore."}}, "😴 Sonno"));

        // ❤️ zone e ⏱ passi
        JSONObject Z = X.optJSONObject("zones"), P = X.optJSONObject("paces");
        if (Z != null && Z.optJSONArray("run") != null) {
            StringBuilder zs = new StringBuilder();
            JSONArray zr = Z.optJSONArray("run");
            for (int i = 0; i < zr.length(); i++) { JSONObject z = zr.optJSONObject(i); zs.append("Z").append(z.optInt("z")).append(" ").append(z.optString("name")).append(": ").append(z.isNull("from") ? "fino a " : z.optInt("from") + "–").append(z.optInt("to")).append(" bpm — ").append(z.optString("use")).append("\n"); }
            StringBuilder ps = new StringBuilder();
            if (P != null) ps.append("Facile ").append(P.optString("easy")).append("\nLungo ").append(P.optString("long")).append("\nMaratona ").append(P.optString("marathon")).append("\nSoglia ").append(P.optString("threshold")).append("\nRipetute ").append(P.optString("interval")).append("\nVeloci ").append(P.optString("rep")).append("\n\n(min/km, dal VDOT ").append(P.optString("vdot")).append(")");
            add(right, box("❤️ Le tue zone e i tuoi passi", "Facile sotto i " + zr.optJSONObject(1).optInt("to") + " bpm" + (P != null ? " · passo facile " + P.optString("easy") : ""), Ui.RED,
                    new String[][]{{"🏃 Zone di battito (corsa)", zs.toString().trim()}, {"⏱ Passi di allenamento", ps.toString()}, {"Nota", Z.optString("note")}}, "❤️ Zone e passi"));
        }

        // 🦶 tecnica
        JSONObject T = X.optJSONObject("tech");
        if (T != null && T.optBoolean("has")) add(right, box("🦶 Tecnica di corsa", "Cadenza " + n(T, "cad") + " · contatto " + n(T, "gct") + " ms · rapporto verticale " + n(T, "vr") + "%", 0xFF55D6BE,
                new String[][]{{"I tuoi numeri (8 settimane)", "Cadenza " + n(T, "cad") + " passi/min (buona 170-185)\nLunghezza del passo " + n(T, "stride") + " m\nContatto col terreno " + n(T, "gct") + " ms (buono sotto 260)\nOscillazione verticale " + n(T, "vo") + " cm\nRapporto verticale " + n(T, "vr") + "% (buono sotto 8%)\nEfficienza " + n(T, "ef") + (T.has("efTrend") && !T.isNull("efTrend") ? " (" + n(T, "efTrend") + "% in un mese)" : "")}}, "🦶 Tecnica di corsa"));

        // ⚖️ energia (solo Cri)
        JSONObject B = X.optJSONObject("body");
        if (B != null) {
            JSONArray pr = B.optJSONArray("protein");
            add(right, box("⚖️ Corpo ed energia", n(B, "kg") + " kg · BMI " + n(B, "bmi") + (B.has("kcalRest") && !B.isNull("kcalRest") ? "\nEnergia " + B.optInt("kcalRest") + "–" + B.optInt("kcalTrain") + " kcal · proteine " + (pr != null ? pr.optInt(0) + "–" + pr.optInt(1) + " g" : "") : ""), 0xFFF5A3C7,
                    new String[][]{{"Energia per allenarti", "Metabolismo di base " + n(B, "bmr") + " kcal.\nEnergia giornaliera indicativa: " + n(B, "kcalRest") + " kcal nei giorni di riposo, " + n(B, "kcalTrain") + " nei giorni di allenamento.\nProteine: " + (pr != null ? pr.optInt(0) + "–" + pr.optInt(1) : "") + " g al giorno, in 4 pasti.\n\nSono numeri indicativi per avere energia, non una dieta." + (B.has("food") && !B.isNull("food") ? "\n\n🩹 Durante il recupero: " + B.optString("food") : "")}}, "⚖️ Corpo ed energia"));
        }
        if (first != null) first.requestFocus();
    }

    private View chips() {
        LinearLayout sp = Ui.row(a);
        sp.setPadding(0, dp(4), 0, dp(10));
        if (!g()) {
            sp.addView(Ui.chip(a, "❤️ Salute", x -> a.open(new HealthScreen(a, "cri"))));
            sp.addView(Ui.space(a, 8, 1));
            sp.addView(Ui.chip(a, "🏃 Corsa", x -> a.open(new RunScreen(a))));
            sp.addView(Ui.space(a, 8, 1));
            sp.addView(Ui.chip(a, "💜 Profilo di Giulia", x -> a.open(new CoachScreen(a, "giulia"))));
        } else sp.addView(Ui.chip(a, "🏅 Profilo di Cri", x -> a.open(new CoachScreen(a, "cri"))));
        return sp;
    }
}
