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

import java.util.Locale;

/**
 * 🚌 Un percorso a tutto schermo, leggibile dal divano: una riga per ogni passaggio, con l'orario.
 * Dove salire in bianco, DOVE SCENDERE IN ROSSO E GRASSETTO, numero del bus, fermate, minuti e cambi.
 * Gli orari sono calcolati all'indietro dall'ora in cui devi arrivare (o in avanti dall'ora di partenza).
 */
public class RouteScreen extends Screen {

    private final String title, sub;
    private final JSONArray steps;
    private final int targetM;      // minuti dalla mezzanotte: arrivo (se backwards) o partenza
    private final boolean backwards;
    private View first;

    public RouteScreen(MainActivity a, String title, String sub, JSONArray steps, int targetM, boolean backwards) {
        super(a);
        this.title = title; this.sub = sub; this.steps = steps != null ? steps : new JSONArray(); this.targetM = targetM; this.backwards = backwards;
    }

    static String hm(int m) { m = ((m % 1440) + 1440) % 1440; return String.format(Locale.ITALY, "%02d:%02d", m / 60, m % 60); }

    /** durata di un passo: a piedi/viaggio + attesa media (metà frequenza) per i bus */
    private static int dur(JSONObject l, boolean withWait) {
        boolean bus = "bus".equals(l.optString("t"));
        return l.optInt("min") + (bus && withWait ? (l.optInt("every") + 1) / 2 : 0);
    }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(title, sub, 0xFF1ABC9C));
        ScrollView sc = new ScrollView(a);
        LinearLayout b = Ui.col(a);
        sc.addView(b);
        main.addView(sc, Ui.weightV(1));

        // orari dei passi
        int n = steps.length();
        int[] at = new int[n];
        int total = 0;
        for (int i = 0; i < n; i++) total += dur(steps.optJSONObject(i), true);
        int t = backwards ? targetM - total : targetM;
        for (int i = 0; i < n; i++) { at[i] = t; t += dur(steps.optJSONObject(i), true); }
        int end = t;

        LinearLayout top = Ui.row(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(box(backwards ? "Parti alle" : "Parti alle", hm(at.length > 0 ? at[0] : targetM), Ui.GREEN), Ui.weightW(1));
        top.addView(Ui.space(a, 10, 1));
        top.addView(box("Tempo totale", "~" + total + " min", Ui.ACCENT), Ui.weightW(1));
        top.addView(Ui.space(a, 10, 1));
        top.addView(box("Arrivi verso le", hm(end), 0xFFFFE08A), Ui.weightW(1));
        b.addView(top);
        b.addView(Ui.space(a, 1, 10));

        int k = 1;
        for (int i = 0; i < n; i++) {
            JSONObject l = steps.optJSONObject(i);
            String ty = l.optString("t");
            if ("walk".equals(ty) && l.optInt("min") == 0) continue;
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.TOP);
            r.setPadding(dp(14), dp(10), dp(14), dp(10));
            Ui.focusable(r, 14, "bus".equals(ty) ? 0xFF14261F : Ui.SURFACE);
            if (first == null) first = r;
            LinearLayout left = Ui.col(a);
            left.setGravity(Gravity.CENTER_HORIZONTAL);
            left.addView(Ui.bold(a, hm(at[i]), 22, Ui.ACCENT));
            left.addView(Ui.text(a, "passo " + k++, 12, Ui.FAINT));
            r.addView(left, new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout c = Ui.col(a);
            if ("bus".equals(ty)) {
                LinearLayout h = Ui.row(a);
                h.setGravity(Gravity.CENTER_VERTICAL);
                for (String line : l.optString("line").split("\\s*·\\s*")) {
                    TextView chip = Ui.bold(a, " " + line.trim() + " ", 22, 0xFF000000);
                    chip.setBackground(Ui.round(l.optBoolean("hosp") ? 0xFF2ECC71 : 0xFFFFD23F, dp(8)));
                    chip.setPadding(dp(10), dp(2), dp(10), dp(2));
                    h.addView(chip);
                    h.addView(Ui.space(a, 8, 1));
                }
                h.addView(Ui.lines(Ui.text(a, l.optString("dir"), 15, Ui.MUTED), 2), Ui.weightW(1));
                c.addView(h);
                c.addView(Ui.space(a, 1, 6));
                c.addView(Ui.lines(Ui.bold(a, "🟢 Sali a  " + l.optString("from"), 22, Ui.TEXT), 2));
                String det = (l.optInt("stops") > 0 ? l.optInt("stops") + " fermate · " : "") + "~" + l.optInt("min") + " min di viaggio" + (l.optInt("every") > 0 ? " · passa ogni ~" + l.optInt("every") + " min" : "");
                c.addView(Ui.text(a, "   " + det, 15, Ui.MUTED));
                TextView off = Ui.bold(a, "🔴 SCENDI A  " + l.optString("to").toUpperCase(Locale.ITALY), 24, 0xFFFF5A5A);
                off.setPadding(0, dp(4), 0, 0);
                c.addView(Ui.lines(off, 2));
                c.addView(Ui.text(a, "   verso le " + hm(at[i] + dur(l, true)), 15, Ui.FAINT));
            } else if ("change".equals(ty)) {
                c.addView(Ui.lines(Ui.bold(a, "🔁 " + l.optString("text"), 21, Ui.ORANGE), 3));
            } else {
                c.addView(Ui.lines(Ui.bold(a, "🚶 " + l.optString("text"), 21, Ui.TEXT), 3));
                if (l.optInt("min") > 0) c.addView(Ui.text(a, "   " + l.optInt("min") + " min a piedi", 15, Ui.MUTED));
            }
            r.addView(c, Ui.weightW(1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, dp(8));
            b.addView(r, lp);
        }
        TextView note = Ui.lines(Ui.text(a, "Orari stimati da frequenze e fermate, con l'attesa media del bus. Per l'orario esatto di oggi usa Google Maps o l'app ATV (Mycicero).", 13, Ui.FAINT), 3);
        b.addView(note);
        return root;
    }

    private View box(String label, String time, int color) {
        LinearLayout x = Ui.col(a);
        x.setGravity(Gravity.CENTER_HORIZONTAL);
        x.setPadding(dp(10), dp(8), dp(10), dp(8));
        x.setBackground(Ui.round(0xFF0F1A15, dp(12)));
        x.addView(Ui.text(a, label, 14, Ui.MUTED));
        x.addView(Ui.bold(a, time, 30, color));
        return x;
    }

    @Override public View firstFocus() { return first; }
}
