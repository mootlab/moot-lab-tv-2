package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import android.widget.ScrollView;

import java.util.Calendar;
import java.util.Locale;

/** Turni di Giulia di un mese intero: griglia con l'orario di ogni giorno e, a destra, il resoconto ore (CCNL sanità, 36 h/settimana). */
public class ShiftsScreen extends Screen {

    private static final int SHIFT = 0xFF4FD1C5, HOLIDAY = 0xFFFF5A5A;
    private static final String[] MONTHS = {"Gennaio", "Febbraio", "Marzo", "Aprile", "Maggio", "Giugno", "Luglio", "Agosto", "Settembre", "Ottobre", "Novembre", "Dicembre"};
    private static final String[] DOW = {"Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica"};

    private final JSONObject data;
    private int offset = 0;
    private LinearLayout grid, report;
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
        LinearLayout body = Ui.row(a);
        grid = Ui.col(a);
        body.addView(grid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3f));
        body.addView(Ui.space(a, 10, 1));
        ScrollView rs = new ScrollView(a);
        rs.setFillViewport(true);
        rs.setVerticalScrollBarEnabled(false);
        report = Ui.panel(a);
        report.setPadding(dp(14), dp(12), dp(14), dp(12));
        rs.addView(report);
        body.addView(rs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.25f));
        main.addView(body, Ui.weightV(1));
        render(true);
        return root;
    }

    @Override public View firstFocus() { return todayCell != null ? todayCell : firstChip; }

    private static String key(Calendar c) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private String shift(Calendar c) { return shift(data, c); }

    static String shift(JSONObject data, Calendar c) {
        JSONObject s = data != null ? data.optJSONObject("shifts") : null;
        JSONObject d = s != null ? s.optJSONObject("days") : null;
        String v = d != null ? d.optString(key(c), "") : "";
        return v.isEmpty() ? null : v;
    }

    /** Minuti lavorati in un turno "07:00-14:00" o "09:30-12:30,14:00-18:30". */
    static int minutes(String v) {
        if (v == null || !v.contains("-")) return 0;
        int tot = 0;
        for (String part : v.split(",")) {
            String[] ab = part.split("-");
            if (ab.length != 2) continue;
            tot += Math.max(0, toMin(ab[1]) - toMin(ab[0]));
        }
        return tot;
    }

    static int toMin(String s) {
        try { String[] p = s.trim().split(":"); return Integer.parseInt(p[0]) * 60 + (p.length > 1 ? Integer.parseInt(p[1]) : 0); } catch (Exception e) { return 0; }
    }


    /** Minuti già lavorati di un turno alle ore {@code nowMin} del giorno stesso. */
    private static int minutesDone(String v, int nowMin) {
        if (v == null || !v.contains("-")) return 0;
        int tot = 0;
        for (String part : v.split(",")) {
            String[] ab = part.split("-");
            if (ab.length != 2) continue;
            int s = toMin(ab[0]), e = toMin(ab[1]);
            tot += Math.max(0, Math.min(e, nowMin) - s);
        }
        return tot;
    }

    /** Ore del mese di {@code now}: [totale programmato, fatte fino ad adesso]. */
    public static double[] monthHours(JSONObject data, Calendar now) {
        Calendar c = (Calendar) now.clone();
        c.set(Calendar.DAY_OF_MONTH, 1);
        int days = c.getActualMaximum(Calendar.DAY_OF_MONTH), today = now.get(Calendar.DAY_OF_MONTH);
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int tot = 0, done = 0;
        for (int d = 1; d <= days; d++) {
            c.set(Calendar.DAY_OF_MONTH, d);
            String v = shift(data, c);
            int m = minutes(v);
            tot += m;
            if (d < today) done += m; else if (d == today) done += minutesDone(v, nowMin);
        }
        return new double[]{tot / 60.0, done / 60.0};
    }

    /** 154.5 → "154,5 h"; 7 → "7 h". */
    public static String h(double hours) {
        double r = Math.round(hours * 100) / 100.0;
        String s = r == Math.rint(r) ? String.valueOf((long) r) : String.format(Locale.ITALY, "%.2f", r).replaceAll("0+$", "");
        return s + " h";
    }

    private static String signed(double hours) { return (hours >= 0 ? "+" : "−") + h(Math.abs(hours)); }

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
        summary.setText(work == 0 && rest == 0 ? "Turni di questo mese non ancora inseriti" : work + " giorni di lavoro · " + rest + " riposi · " + h(mins / 60.0) + " in tutto");
        renderReport(m);
        if (focusToday && todayCell != null) todayCell.post(todayCell::requestFocus);
    }

    // ------------------------------------------------------------------ resoconto ore

    private void section(String t) {
        report.addView(Ui.space(a, 1, 10));
        report.addView(Ui.bold(a, t, 12, Ui.FAINT));
        report.addView(Ui.space(a, 1, 3));
    }

    private void line(String label, String value, int color) {
        LinearLayout r = Ui.row(a);
        r.addView(Ui.text(a, label, 13, Ui.MUTED), Ui.weightW(1));
        r.addView(Ui.bold(a, value, 14, color));
        report.addView(r);
    }

    private void renderReport(Calendar month) {
        report.removeAllViews();
        int days = month.getActualMaximum(Calendar.DAY_OF_MONTH);
        Calendar now = Calendar.getInstance();
        int cmp = Integer.compare(month.get(Calendar.YEAR) * 12 + month.get(Calendar.MONTH), now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH));
        java.util.Map<String, String> hol = CalendarScreen.holidays(month.get(Calendar.YEAR));
        int work = 0, rest = 0, empty = 0, tot = 0, festive = 0, festDays = 0, morning = 0, afternoon = 0, split = 0, longest = 0, ferialiLs = 0;
        int sats = 0, freeWeekends = 0, streak = 0, maxStreak = 0, earliest = 24 * 60, latest = 0, evening = 0;
        // ore per settimana (lunedì–domenica), solo i giorni del mese
        java.util.List<int[]> weeks = new java.util.ArrayList<>(); // {primo giorno, ultimo giorno, minuti}
        Calendar c = (Calendar) month.clone();
        for (int d = 1; d <= days; d++) {
            c.set(Calendar.DAY_OF_MONTH, d);
            int dow = c.get(Calendar.DAY_OF_WEEK);
            boolean isHol = hol.containsKey(key(c).substring(5));
            if (dow != Calendar.SUNDAY && !isHol) ferialiLs++;
            if (weeks.isEmpty() || dow == Calendar.MONDAY) weeks.add(new int[]{d, d, 0});
            int[] wk = weeks.get(weeks.size() - 1);
            wk[1] = d;
            String v = shift(c);
            boolean off0 = v == null || v.equalsIgnoreCase("R") || v.equalsIgnoreCase("F");
            if (dow == Calendar.SUNDAY && d >= 2) {
                Calendar sat = (Calendar) c.clone(); sat.add(Calendar.DAY_OF_MONTH, -1);
                String sv = shift(sat);
                boolean satOff = sv != null && (sv.equalsIgnoreCase("R") || sv.equalsIgnoreCase("F"));
                if (satOff && v != null && off0) freeWeekends++;
            }
            if (v != null && !off0) { streak++; maxStreak = Math.max(maxStreak, streak); } else streak = 0;
            if (v == null) { empty++; continue; }
            if (v.equalsIgnoreCase("R")) { rest++; continue; }
            if (v.equalsIgnoreCase("F")) continue;
            if (dow == Calendar.SATURDAY) sats++;
            for (String part : v.split(",")) {
                String[] ab = part.split("-");
                if (ab.length != 2) continue;
                int s0 = toMin(ab[0]), e0 = toMin(ab[1]);
                earliest = Math.min(earliest, s0); latest = Math.max(latest, e0);
                if (e0 > 20 * 60) evening += e0 - Math.max(s0, 20 * 60);
            }
            int mi = minutes(v);
            work++; tot += mi; wk[2] += mi;
            longest = Math.max(longest, mi);
            if (dow == Calendar.SUNDAY || isHol) { festive += mi; festDays++; }
            if (v.contains(",")) split++;
            else if (toMin(v.split("-")[0]) < 12 * 60) morning++;
            else afternoon++;
        }
        report.addView(Ui.bold(a, "📊 Resoconto " + MONTHS[month.get(Calendar.MONTH)], 17, SHIFT));
        report.addView(Ui.text(a, "Contratto sanità · 36 h a settimana", 11, Ui.FAINT));
        if (work == 0) {
            report.addView(Ui.space(a, 1, 12));
            report.addView(Ui.text(a, "Turni non ancora inseriti.\nMandami la foto del foglio e li carico io, senza aggiornare l'app.", 13, Ui.MUTED));
            return;
        }
        section("ORE");
        line("Totale del mese", h(tot / 60.0), Ui.TEXT);
        if (cmp == 0) {
            double[] hd = monthHours(data, now);
            line("Fatte finora", h(hd[1]), Ui.GREEN);
            line("Ancora da fare", h(hd[0] - hd[1]), Ui.ACCENT);
        } else line(cmp < 0 ? "Mese concluso" : "Mese da fare", cmp < 0 ? "✓" : "in arrivo", cmp < 0 ? Ui.GREEN : Ui.MUTED);
        // debito orario: dal foglio se c'è (shifts.debt["2026-12"]), altrimenti stima 6 h × giorni feriali (lun–sab, festivi esclusi)
        JSONObject sh = data.optJSONObject("shifts");
        JSONObject debtObj = sh != null ? sh.optJSONObject("debt") : null;
        String mk = key(month).substring(0, 7);
        boolean fromSheet = debtObj != null && debtObj.has(mk);
        double debt = fromSheet ? debtObj.optDouble(mk, 0) : ferialiLs * 6.0;
        line(fromSheet ? "Dovute (dal foglio)" : "Dovute (stima 36 h)", h(debt), Ui.MUTED);
        double saldo = tot / 60.0 - debt;
        line("Saldo del mese", signed(saldo), saldo >= 0 ? Ui.GREEN : Ui.RED);
        if (!fromSheet) report.addView(Ui.text(a, "Stima: 6 h × " + ferialiLs + " giorni feriali (lun–sab, festivi esclusi). Ferie e permessi non sono conteggiati.", 10, Ui.FAINT));

        section("GIORNI");
        line("Di lavoro", String.valueOf(work), Ui.TEXT);
        line("Riposi", String.valueOf(rest), Ui.GREEN);
        if (empty > 0) line("Non inseriti", String.valueOf(empty), Ui.FAINT);
        line("Media per turno", h(tot / 60.0 / work), Ui.TEXT);
        line("Turno più lungo", h(longest / 60.0), Ui.TEXT);

        section("RITMO DEL MESE");
        line("Giorni di lavoro di fila (max)", String.valueOf(maxStreak), maxStreak >= 6 ? Ui.ORANGE : Ui.TEXT);
        line("Sabati lavorati", String.valueOf(sats), Ui.TEXT);
        line("Weekend liberi (sab + dom)", String.valueOf(freeWeekends), Ui.GREEN);
        if (earliest < 24 * 60) line("Inizio più presto", String.format(Locale.ITALY, "%02d:%02d", earliest / 60, earliest % 60), Ui.TEXT);
        if (latest > 0) line("Fine più tardi", String.format(Locale.ITALY, "%02d:%02d", latest / 60, latest % 60), Ui.TEXT);
        if (evening > 0) line("Ore serali (dopo le 20)", h(evening / 60.0), Ui.TEXT);
        JSONObject shx = data.optJSONObject("shifts");
        if (shx != null && !shx.optString("place").isEmpty()) {
            TextView pl = Ui.text(a, "🏥 " + shx.optString("place"), 11, Ui.MUTED);
            pl.setPadding(0, dp(4), 0, 0);
            report.addView(pl);
        }

        section("TIPI DI TURNO");
        if (morning > 0) line("☀️ Mattina", morning + " turni", Ui.TEXT);
        if (afternoon > 0) line("🌙 Pomeriggio", afternoon + " turni", Ui.TEXT);
        if (split > 0) line("↔️ Spezzati", split + " turni", Ui.TEXT);
        if (festDays > 0) line("🎉 Domeniche e festivi", festDays + " · " + h(festive / 60.0), HOLIDAY);

        section("SETTIMANE (su 36 h)");
        for (int[] wk : weeks) {
            int len = wk[1] - wk[0] + 1;
            double target = 36.0 * len / 7.0;
            double hrs = wk[2] / 60.0;
            String lbl = wk[0] == wk[1] ? String.valueOf(wk[0]) : wk[0] + "–" + wk[1];
            int col = len < 7 ? Ui.MUTED : hrs > 36.01 ? Ui.ORANGE : hrs >= 35.99 ? Ui.GREEN : Ui.TEXT;
            line(lbl + (len < 7 ? " (parziale)" : ""), h(hrs) + (len == 7 ? "  " + signed(hrs - 36) : ""), col);
            // barretta
            LinearLayout bar = Ui.row(a);
            View fill = new View(a);
            fill.setBackgroundColor(col == Ui.ORANGE ? Ui.ORANGE : SHIFT);
            float pct = (float) Math.min(1.0, hrs / Math.max(1.0, target * 1.25));
            bar.addView(fill, new LinearLayout.LayoutParams(0, dp(4), Math.max(0.001f, pct)));
            bar.addView(new View(a), new LinearLayout.LayoutParams(0, dp(4), Math.max(0.001f, 1 - pct)));
            bar.setBackgroundColor(Ui.SURFACE_2);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
            bl.setMargins(0, dp(2), 0, dp(5));
            report.addView(bar, bl);
        }
    }
}
