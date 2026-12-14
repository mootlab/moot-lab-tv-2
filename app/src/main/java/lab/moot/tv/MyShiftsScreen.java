package lab.moot.tv;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** I miei turni: 🏭 cartiera fino al 30/1, poi 🏥 ospedale. Rosso = festa, arancione = a casa, ore per settimana. */
public class MyShiftsScreen extends Screen {
    static final int HOME = 0xFFFFA94D, RED = 0xFFFF5A5A, WORK = 0xFF4FD1C5;
    private final JSONObject mine;
    private View first;

    public MyShiftsScreen(MainActivity a, JSONObject mine) { super(a); this.mine = mine; }

    static String fmtH(double h) {
        int hh = (int) Math.floor(h), mm = (int) Math.round((h - hh) * 60);
        return hh + " h" + (mm > 0 ? " " + mm + "'" : "");
    }

    /** Riga di un giorno: etichetta + orario (lavoro) / "a casa" (arancione) / festa (rosso). */
    static TextView row(MainActivity a, JSONObject x, String label, int size) {
        boolean work = !x.isNull("v") && !x.optString("v").isEmpty();
        String txt = work ? x.optString("v").replace("-", "–") : x.optBoolean("red") ? "🎉 " + x.optString("off") + " · a casa" : "🏠 a casa";
        return Ui.text(a, label + ":  " + txt, size, work ? Ui.TEXT : x.optBoolean("red") ? RED : HOME);
    }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(mine.optString("icon", "🏭") + " I miei turni", mine.optString("place") + " · " + mine.optString("note"), WORK));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        LinearLayout cols = Ui.row(a);
        LinearLayout c1 = Ui.col(a), c2 = Ui.col(a);
        cols.addView(c1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cols.addView(Ui.space(a, 14, 1));
        cols.addView(c2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        sv.addView(cols);
        main.addView(sv, Ui.weightV(1));

        JSONObject days = mine.optJSONObject("days");
        JSONObject weeks = mine.optJSONObject("weeks");
        List<String> keys = new ArrayList<>();
        if (days != null) for (Iterator<String> it = days.keys(); it.hasNext(); ) keys.add(it.next());
        Collections.sort(keys);
        String[] dow = {"", "dom", "lun", "mar", "mer", "gio", "ven", "sab"};
        int i = 0;
        String lastPlace = "";
        for (String k : keys) {
            JSONObject x = days.optJSONObject(k);
            LinearLayout col = i < keys.size() / 2 ? c1 : c2;
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.set(Integer.parseInt(k.substring(0, 4)), Integer.parseInt(k.substring(5, 7)) - 1, Integer.parseInt(k.substring(8)));
            if (!x.optString("place").equals(lastPlace)) { col.addView(SportViews.section(a, x.optString("icon") + " " + x.optString("place"))); lastPlace = x.optString("place"); }
            if (c.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.MONDAY && weeks != null && weeks.has(k))
                col.addView(Ui.bold(a, "Settimana dal " + SchoolScreen.it(k) + " · " + fmtH(weeks.optDouble(k)), 11, Ui.MUTED));
            LinearLayout r = Ui.row(a);
            r.setPadding(dp(10), dp(3), dp(10), dp(3));
            Ui.focusable(r, 8, Ui.SURFACE);
            if (first == null) first = r;
            r.addView(row(a, x, dow[c.get(java.util.Calendar.DAY_OF_WEEK)] + " " + SchoolScreen.it(k), 13));
            col.addView(r);
            col.addView(Ui.space(a, 1, 2));
            i++;
        }
        JSONArray runs = mine.optJSONArray("runs");
        if (runs != null && runs.length() > 0) {
            c2.addView(SportViews.section(a, "🏠 Più giorni a casa di fila"));
            for (int j = 0; j < runs.length(); j++) {
                JSONObject r = runs.optJSONObject(j);
                c2.addView(Ui.bold(a, r.optInt("n") + " giorni: " + SchoolScreen.it(r.optString("from")) + " → " + SchoolScreen.it(r.optString("to")) + (r.optBoolean("red") ? " (con festa)" : ""), 13, HOME));
            }
        }
        c2.addView(Ui.text(a, "\nRosso = festa · arancione = a casa · orario = al lavoro. Dal 1° febbraio l'icona diventa 🏥.", 10, Ui.FAINT));
        return root;
    }

    @Override public View firstFocus() { return first; }
}
