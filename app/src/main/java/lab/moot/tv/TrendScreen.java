package lab.moot.tv;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** 🔍 Un andamento in grande (sonno, HRV, battiti, stress, movimento): 7 giorni, 30 giorni o 3 mesi, con la spiegazione. */
public class TrendScreen extends Screen {
    private final JSONObject t;
    private final JSONArray band;
    private LinearLayout body;
    private View first;

    public TrendScreen(MainActivity a, JSONObject t, JSONArray band) { super(a); this.t = t; this.band = band; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(0xFF0A1020);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(t.optString("name"), "La tua media è la linea gialla", 0xFFFFD43B));
        LinearLayout seg = Ui.row(a);
        int[] n = {7, 30, 90};
        String[] l = {"7 giorni", "30 giorni", "3 mesi"};
        for (int i = 0; i < 3; i++) { final int q = n[i]; View c = Ui.chip(a, l[i], v -> draw(q)); if (i == 1) first = c; if (i > 0) seg.addView(Ui.space(a, 8, 1)); seg.addView(c); }
        seg.addView(Ui.space(a, 8, 1));
        seg.addView(Ui.chip(a, "🎓 Consigli", v -> tips()));
        main.addView(seg);
        body = Ui.col(a);
        main.addView(body, Ui.weightV(1));
        draw(30);
        return root;
    }
    @Override public View firstFocus() { return first; }

    private String f(double x) { return "ore".equals(t.optString("unit")) ? ChartView.fmt(x, true, 0).replace(":", "h") : String.format(Locale.ITALY, "%.0f", x); }
    private String days(JSONArray x) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; x != null && i < x.length(); i++) { JSONObject o = x.optJSONObject(i); String d = o.optString("d"); s.append(i > 0 ? "\n" : "").append(d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : d).append(":  ").append(o.optString("v")).append(o.optString("why").isEmpty() ? "" : "   (" + o.optString("why") + ")"); }
        return s.toString();
    }
    private static String dots(JSONArray x) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; x != null && i < x.length(); i++) s.append(i > 0 ? "\n" : "").append("• ").append(x.optString(i));
        return s.toString();
    }
    /** 🎓 Cosa dicono i giorni alti e bassi e cosa fare. */
    private void tips() {
        JSONObject A = t.optJSONObject("advice");
        if (A == null) { a.toast("Consigli non ancora disponibili"); return; }
        boolean hi = t.optInt("up") == 1;
        a.open(new BigTextScreen(a, "🎓 " + t.optString("name") + ": i consigli", "Confronti sui tuoi ultimi mesi: due cose che capitano insieme non sono per forza causa una dell'altra", new String[][]{
                {"Cosa fare", dots(A.optJSONArray("tips"))}, {"Cosa dicono i tuoi giorni", dots(A.optJSONArray("facts"))},
                {hi ? "👍 I giorni migliori" : "👉 I giorni più alti", days(A.optJSONArray("high"))}, {hi ? "👉 I giorni più bassi" : "👍 I giorni migliori", days(A.optJSONArray("low"))}}, null));
    }
    static String help(String id) {
        switch (id) {
            case "sleep": return "La singola notte conta poco: guarda la media. Se scende per una settimana, prima si recupera il sonno e poi si spinge.";
            case "hrv": return "Dentro la fascia verde sei recuperato. Sotto la fascia per più giorni: stanchezza, stress o un malanno in arrivo, quindi si va facile.";
            case "rhr": return "Più bassi sono, più il cuore è allenato. Se salgono di 5 o più sopra la media per 3-4 giorni rallenta; se non ti senti bene, senti il medico.";
            case "stress": return "Lo stima il Garmin dal battito: 0-25 riposo, 26-50 basso, 51-75 medio, oltre 75 alto. Conta la media, non il singolo giorno.";
            case "steps": return "Quanti passi fai ogni giorno. Non serve inseguire i 10.000: conta muoversi un po' tutti i giorni.";
            default: return "Minuti di attività registrati ogni giorno. L'OMS consiglia almeno 150-300 minuti a settimana di attività moderata.";
        }
    }
    private void draw(int days) {
        body.removeAllViews();
        JSONArray full = t.optJSONArray("full");
        int len = full == null ? 0 : full.length(), n = Math.min(days, len), k = 0;
        double[] v = new double[n];
        String[] x = new String[n];
        double s = 0, mn = Double.MAX_VALUE, mx = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            JSONArray q = full.optJSONArray(len - n + i);
            String d = q.optString(0);
            x[i] = d.length() >= 10 ? d.substring(8, 10) + "/" + d.substring(5, 7) : "";
            v[i] = q.isNull(1) ? Double.NaN : q.optDouble(1);
            if (!Double.isNaN(v[i])) { s += v[i]; k++; mn = Math.min(mn, v[i]); mx = Math.max(mx, v[i]); }
        }
        if (k < 2) { body.addView(empty("Pochi dati per il grafico")); return; }
        String u = "ore".equals(t.optString("unit")) ? "" : " " + t.optString("unit");
        body.addView(Ui.space(a, 1, 8));
        body.addView(Ui.bold(a, "Media " + f(s / k) + u + "   ·   minimo " + f(mn) + "   ·   massimo " + f(mx), 20, Ui.TEXT));
        ChartView c = new ChartView(a).data(v, x, 0xFF7CC0FF).avg(s / k).style(false, "ore".equals(t.optString("unit")), 0);
        if ("hrv".equals(t.optString("id")) && band != null && band.length() == 2) c.band(band.optDouble(0), band.optDouble(1));
        body.addView(c, Ui.weightV(1));
        body.addView(Ui.lines(Ui.text(a, help(t.optString("id")), 16, 0xFFC8D6F3), 3));
    }
}
