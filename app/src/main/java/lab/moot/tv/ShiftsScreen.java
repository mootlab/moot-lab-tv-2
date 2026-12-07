package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/** Turni di Giulia di un mese intero: griglia con orario di ogni giorno, riposi in verde, totale ore del mese. */
public class ShiftsScreen extends Screen {

    private static final int SHIFT = 0xFF4FD1C5, HOLIDAY = 0xFFFF5A5A;
    private static final String[] MONTHS = {"Gennaio", "Febbraio", "Marzo", "Aprile", "Maggio", "Giugno", "Luglio", "Agosto", "Settembre", "Ottobre", "Novembre", "Dicembre"};
    private static final String[] DOW = {"Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica"};

    private final JSONObject data;
    private int offset = 0;
    private LinearLayout grid;
    private TextView title, summary;
    private View todayCell, firstChip;

    public ShiftsScreen(MainActivity a, JSONObject data) { super(a); this.data = data != null ? data : new JSONObject(); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        JSONObject sh = data.optJSONObject("shifts");
        String who = sh != null ? sh.optString("who", "Giulia") : "Giulia";
        main.addView(header("👩 Turni di " + who, "Tutto il mese · i turni nuovi li aggiorno dal backend, senza reinstallare l'app", SHIFT));
        LinearLayout nav = Ui.row(a);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = Ui.chip(a, "◀  Mese prima", v -> { offset--; render(false); });
        firstChip = prev;
        nav.addView(prev);
        nav.addView(Ui.space(a, 8, 1));
        nav.addView(Ui.chip(a, "Questo mese", v -> { offset = 0; render(true); }));
        nav.addView(Ui.space(a, 8, 1));
        nav.addView(Ui.chip(a, "Mese dopo  ▶", v -> { offset++; render(false); }));
        nav.addView(Ui.space(a, 16, 1));
        title = Ui.bold(a, "", 18, Ui.TEXT);
        nav.addView(title, Ui.weightW(1));
        summary = Ui.text(a, "", 12, Ui.MUTED);
        nav.addView(summary);
        main.addView(nav);
        main.addView(Ui.space(a, 1, 8));
        grid = Ui.col(a);
        main.addView(grid, Ui.weightV(1));
        render(true);
        return root;
    }

    @Override public View firstFocus() { return todayCell != null ? todayCell : firstChip; }

    private static String key(Calendar c) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private String shift(Calendar c) {
        JSONObject s = data.optJSONObject("shifts");
        JSONObject d = s != null ? s.optJSONObject("days") : null;
        String v = d != null ? d.optString(key(c), "") : "";
        return v.isEmpty() ? null : v;
    }

    /** Minuti lavorati in un turno "07:00-14:00" o "09:30-12:30,14:00-18:30". */
    private static int minutes(String v) {
        if (v == null || !v.contains("-")) return 0;
        int tot = 0;
        for (String part : v.split(",")) {
            String[] ab = part.split("-");
            if (ab.length != 2) continue;
            tot += Math.max(0, toMin(ab[1]) - toMin(ab[0]));
        }
        return tot;
    }

    private static int toMin(String s) {
        try { String[] p = s.trim().split(":"); return Integer.parseInt(p[0]) * 60 + (p.length > 1 ? Integer.parseInt(p[1]) : 0); } catch (Exception e) { return 0; }
    }

    private void render(boolean focusToday) {
        grid.removeAllViews();
        todayCell = null;
        Calendar m = Calendar.getInstance();
        m.set(Calendar.DAY_OF_MONTH, 1);
        m.add(Calendar.MONTH, offset);
        title.setText(MONTHS[m.get(Calendar.MONTH)] + " " + m.get(Calendar.YEAR));
        // intestazione giorni
        LinearLayout h = Ui.row(a);
        for (int i = 0; i < 7; i++) {
            TextView d = Ui.bold(a, DOW[i], 11, i == 6 ? HOLIDAY : Ui.FAINT);
            d.setGravity(Gravity.CENTER);
            h.addView(d, Ui.weightW(1));
        }
        grid.addView(h);
        int lead = (m.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        int days = m.getActualMaximum(Calendar.DAY_OF_MONTH);
        int work = 0, rest = 0, mins = 0, cell = 0;
        String today = key(Calendar.getInstance());
        for (int w = 0; w < 6; w++) {
            LinearLayout row = Ui.row(a);
            for (int i = 0; i < 7; i++, cell++) {
                int day = cell - lead + 1;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                if (day < 1 || day > days) { row.addView(new View(a), lp); continue; }
                Calendar c = (Calendar) m.clone();
                c.set(Calendar.DAY_OF_MONTH, day);
                String v = shift(c);
                boolean isToday = key(c).equals(today);
                boolean off = v != null && v.equalsIgnoreCase("R");
                if (v != null && !off) { work++; mins += minutes(v); }
                if (off) rest++;
                LinearLayout box = Ui.col(a);
                box.setPadding(dp(8), dp(5), dp(8), dp(5));
                Ui.focusable(box, 10, isToday ? 0xFF2A2A16 : off ? 0xFF16281E : v == null ? Ui.BG : Ui.SURFACE);
                box.addView(Ui.bold(a, String.valueOf(day), 13, isToday ? Ui.ACCENT : i == 6 ? HOLIDAY : Ui.MUTED));
                String txt = v == null ? "–" : off ? "Riposo" : v.replace("-", "–").replace(",", "\n");
                TextView t = Ui.lines(Ui.bold(a, txt, 14, v == null ? Ui.FAINT : off ? Ui.GREEN : Ui.TEXT), 2);
                box.addView(t);
                row.addView(box, lp);
                if (isToday) todayCell = box;
            }
            grid.addView(row, Ui.weightV(1));
            if (cell - lead + 1 > days) break;
        }
        int h0 = mins / 60, m0 = mins % 60;
        summary.setText(work == 0 && rest == 0 ? "Turni di questo mese non ancora inseriti" : work + " giorni di lavoro · " + rest + " riposi · " + h0 + " h" + (m0 > 0 ? " " + m0 + " min" : "") + " in tutto");
        if (focusToday && todayCell != null) todayCell.post(todayCell::requestFocus);
    }
}
