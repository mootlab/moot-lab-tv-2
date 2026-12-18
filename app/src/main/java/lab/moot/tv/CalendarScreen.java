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
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Calendario di casa: tre mesi affiancati (precedente, corrente, successivo), feste in rosso, compleanni,
 * scadenze ed eventi. A destra il riquadro "Oggi" con il turno di Giulia e il dettaglio del giorno selezionato.
 * I dati (compleanni, eventi, turni) stanno nel backend: si aggiornano senza reinstallare l'app.
 */
public class CalendarScreen extends Screen {

    private static final int VIOLET = 0xFF8E7CFF, PINK = 0xFFFF6FAE, HOLIDAY = 0xFFFF5A5A, SHIFT = 0xFF4FD1C5;
    private static final String[] MONTHS = {"Gennaio", "Febbraio", "Marzo", "Aprile", "Maggio", "Giugno", "Luglio", "Agosto", "Settembre", "Ottobre", "Novembre", "Dicembre"};
    private static final String[] DOW = {"L", "M", "M", "G", "V", "S", "D"};
    private static final String[] DOW_LONG = {"", "Domenica", "Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato"};

    private LinearLayout months, side, detail;
    private TextView rangeLabel;
    private int offset = 0; // mesi rispetto a oggi (il mese centrale)
    private JSONObject data = new JSONObject();
    private long loadedAt;
    private View todayCell;

    public CalendarScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Calendario", Config.GENITORI ? "Feste, compleanni ed eventi · turni di Giulia a destra" : "Feste, compleanni, scadenze ed eventi · turni di Giulia a destra", VIOLET));

        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout left = Ui.col(a);
        // barra: mese prima / oggi / mese dopo
        LinearLayout nav = Ui.row(a);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.addView(chip("◀  Mese prima", () -> { offset = Math.max(-120, offset - 1); renderMonths(false); }));
        nav.addView(Ui.space(a, 8, 1));
        nav.addView(chip("Oggi", () -> { offset = 0; renderMonths(true); }));
        nav.addView(Ui.space(a, 8, 1));
        nav.addView(chip("Mese dopo  ▶", () -> { offset = Math.min(120, offset + 1); renderMonths(false); }));
        nav.addView(Ui.space(a, 16, 1));
        rangeLabel = Ui.oneLine(Ui.text(a, "", 12, Ui.MUTED));
        nav.addView(rangeLabel, Ui.weightW(1));
        nav.addView(legend());
        left.addView(nav);
        left.addView(Ui.space(a, 1, 8));
        months = Ui.row(a);
        months.setGravity(Gravity.TOP);
        left.addView(months, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // riquadro scadenze (bollo, assicurazione, revisione…): solo nella versione di Cri
        if (!Config.GENITORI) {
            left.addView(Ui.space(a, 1, 10));
            deadStrip = Ui.col(a);
            left.addView(deadStrip, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        cols.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3.6f));
        cols.addView(Ui.space(a, 12, 1));

        side = Ui.col(a);
        ScrollView ss = new ScrollView(a);
        ss.setFocusable(false);
        ss.setVerticalScrollBarEnabled(false);
        ss.addView(side);
        cols.addView(ss, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.1f));
        main.addView(cols, Ui.weightV(1));
        renderMonths(true);
        renderSide();
        renderDeadlines();
        return root;
    }

    private LinearLayout deadStrip;

    @Override public View firstFocus() { return todayCell; }

    private static int deadLevel(int days) { return days <= 7 ? 3 : days <= 30 ? 2 : days <= 60 ? 1 : 0; }

    /** Riquadro piccolo sotto i mesi: le prossime scadenze (90 giorni); OK su una scadenza o su "Tutte" apre la pagina Scadenze. */
    private void renderDeadlines() {
        if (deadStrip == null) return;
        deadStrip.removeAllViews();
        JSONArray dl = data.optJSONArray("deadlines");
        List<JSONObject> near = new ArrayList<>();
        for (int i = 0; dl != null && i < dl.length(); i++) {
            JSONObject x = dl.optJSONObject(i);
            if (x != null && x.optInt("days", 999) <= 90) near.add(x);
        }
        java.util.Collections.sort(near, (p, q) -> Integer.compare(p.optInt("days"), q.optInt("days")));
        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.bold(a, "⏰ Scadenze", 14, Ui.TEXT));
        head.addView(Ui.space(a, 10, 1));
        head.addView(Ui.text(a, near.isEmpty() ? "niente nei prossimi 90 giorni · bollo, assicurazione e revisione sono tutte in regola" : "bollo, assicurazione, revisione e cose importanti · prossimi 90 giorni", 11, Ui.MUTED), Ui.weightW(1));
        head.addView(chip("Tutte le scadenze ›", () -> a.open(new DeadlinesScreen(a))));
        deadStrip.addView(head);
        if (near.isEmpty()) return;
        deadStrip.addView(Ui.space(a, 1, 6));
        LinearLayout row = Ui.row(a);
        int n = Math.min(4, near.size());
        for (int i = 0; i < 4; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) lp.setMargins(dp(8), 0, 0, 0);
            if (i >= n) { row.addView(new View(a), lp); continue; }
            JSONObject x = near.get(i);
            int days = x.optInt("days");
            int col = DeadlinesScreen.COLORS[deadLevel(days)];
            LinearLayout card = Ui.col(a);
            card.setPadding(dp(10), dp(6), dp(10), dp(7));
            Ui.focusable(card, 12, days <= 7 ? 0xFF3A1E1E : Ui.SURFACE);
            String g = x.optString("group");
            card.addView(Ui.oneLine(Ui.bold(a, x.optString("title") + (g.isEmpty() ? "" : " · " + g), 13, Ui.TEXT)));
            String date = x.optString("next", x.optString("date"));
            String nice = date.length() >= 10 ? date.substring(8, 10) + "/" + date.substring(5, 7) + "/" + date.substring(0, 4) : date;
            card.addView(Ui.oneLine(Ui.bold(a, DeadlinesScreen.when(x) + "  ·  " + nice, 12, col)));
            card.setOnClickListener(v -> a.open(new DeadlinesScreen(a)));
            row.addView(card, lp);
        }
        deadStrip.addView(row);
        if (near.size() > 4) deadStrip.addView(Ui.text(a, "+ altre " + (near.size() - 4) + " · apri Tutte le scadenze", 10, Ui.FAINT));
    }
    @Override public void tick() { super.tick(); refresh(); }

    @Override
    public void refresh() {
        if (System.currentTimeMillis() - loadedAt < 5 * 60_000) return;
        loadedAt = System.currentTimeMillis();
        Backend.api("/api/calendar", 60_000, (o, saved) -> {
            if (o == null) return;
            data = o;
            setUpdated(saved, true);
            renderMonths(false);
            renderSide();
            renderDeadlines();
        });
    }

    // ------------------------------------------------------------------ dati del giorno

    private static String key(Calendar c) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private static final Map<Integer, Map<String, String>> holidayCache = new HashMap<>();

    /** Feste nazionali italiane (con Pasqua calcolata) + San Zeno, patrono di Verona. */
    static synchronized Map<String, String> holidays(int y) {
        Map<String, String> h = holidayCache.get(y);
        if (h != null) return h;
        h = new HashMap<>();
        h.put("01-01", "Capodanno"); h.put("01-06", "Epifania"); h.put("04-25", "Festa della Liberazione"); h.put("05-01", "Festa del Lavoro");
        h.put("05-21", "San Zeno, patrono di Verona"); h.put("06-02", "Festa della Repubblica"); h.put("08-15", "Ferragosto");
        if (y >= 2026) h.put("10-04", "San Francesco d'Assisi, patrono d'Italia");
        h.put("11-01", "Ognissanti"); h.put("12-08", "Immacolata Concezione"); h.put("12-25", "Natale"); h.put("12-26", "Santo Stefano");
        // Pasqua (algoritmo di Gauss/Meeus)
        int a = y % 19, b = y / 100, c = y % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
        int hh = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - hh - k) % 7, m = (a + 11 * hh + 22 * l) / 451;
        int month = (hh + l - 7 * m + 114) / 31, day = ((hh + l - 7 * m + 114) % 31) + 1;
        Calendar ea = Calendar.getInstance();
        ea.set(y, month - 1, day);
        h.put(String.format(Locale.ROOT, "%02d-%02d", month, day), "Pasqua");
        ea.add(Calendar.DAY_OF_MONTH, 1);
        h.put(String.format(Locale.ROOT, "%02d-%02d", ea.get(Calendar.MONTH) + 1, ea.get(Calendar.DAY_OF_MONTH)), "Lunedì dell'Angelo (Pasquetta)");
        holidayCache.put(y, h);
        return h;
    }

    private String holiday(Calendar c) { return holidays(c.get(Calendar.YEAR)).get(key(c).substring(5)); }

    private List<String> birthdays(Calendar c) {
        List<String> out = new ArrayList<>();
        JSONArray b = data.optJSONArray("birthdays");
        String md = key(c).substring(5);
        for (int i = 0; b != null && i < b.length(); i++) {
            JSONObject x = b.optJSONObject(i);
            if (md.equals(x.optString("md"))) {
                int yr = x.optInt("year"), n = c.get(Calendar.YEAR) - yr;
                if ("anniversary".equals(x.optString("kind")))   // anniversario di matrimonio: "💍 Anniversario di matrimonio di … · 6 anni"
                    out.add("💍 Anniversario di matrimonio di " + x.optString("name") + (yr > 0 ? " · " + n + (n == 1 ? " anno" : " anni") : ""));
                else out.add("🎂 Compleanno di " + x.optString("name") + (yr > 0 ? " (" + n + " anni)" : ""));
            }
        }
        JSONArray m = data.optJSONArray("memorials");
        for (int i = 0; m != null && i < m.length(); i++) {
            JSONObject x = m.optJSONObject(i);
            if (x != null && md.equals(x.optString("md"))) out.add("🕯 " + x.optString("name") + (x.optInt("born") > 0 ? "  " + (c.get(Calendar.YEAR) - x.optInt("born")) : "") + " ❤️");
        }
        return out;
    }

    private List<String> events(Calendar c) {
        List<String> out = new ArrayList<>();
        JSONArray e = data.optJSONArray("events");
        String k = key(c);
        for (int i = 0; e != null && i < e.length(); i++) {
            JSONObject x = e.optJSONObject(i);
            if (k.equals(x.optString("date"))) out.add((x.optString("time").isEmpty() ? "" : x.optString("time") + " · ") + x.optString("title"));
        }
        return out;
    }

    private List<String> deadlines(Calendar c) {
        List<String> out = new ArrayList<>();
        JSONArray e = data.optJSONArray("deadlines");
        String k = key(c);
        for (int i = 0; e != null && i < e.length(); i++) {
            JSONObject x = e.optJSONObject(i);
            if (k.equals(x.optString("date"))) out.add(x.optString("title") + (x.optString("group").isEmpty() ? "" : " · " + x.optString("group")));
        }
        return out;
    }

    /** Turno di Giulia: "07:00-14:00", "09:30-12:30,14:00-18:30", "R" = riposo, null = non inserito. */
    private String shift(Calendar c) {
        JSONObject s = data.optJSONObject("shifts");
        JSONObject d = s != null ? s.optJSONObject("days") : null;
        String v = d != null ? d.optString(key(c), "") : "";
        return v.isEmpty() ? null : v;
    }

    private static String shiftText(String v) {
        if (v == null) return "turno non inserito";
        if (v.equalsIgnoreCase("R")) return "Riposo";
        if (v.equalsIgnoreCase("F")) return "Ferie";
        return v.replace("-", "–").replace(",", " e ");
    }

    /** Ora di fine dell'ultimo pezzo del turno, in minuti (es. "07:00-14:00" → 840). */
    private static int endMin(String v) {
        if (v == null || !v.contains("-")) return -1;
        String last = v.substring(v.lastIndexOf('-') + 1).trim();
        try { String[] p = last.split(":"); return Integer.parseInt(p[0]) * 60 + (p.length > 1 ? Integer.parseInt(p[1]) : 0); } catch (Exception e) { return -1; }
    }

    private static int startMin(String v) {
        if (v == null || !v.contains("-")) return -1;
        String first = v.substring(0, v.indexOf('-')).trim();
        try { String[] p = first.split(":"); return Integer.parseInt(p[0]) * 60 + (p.length > 1 ? Integer.parseInt(p[1]) : 0); } catch (Exception e) { return -1; }
    }

    // ------------------------------------------------------------------ mesi

    private void renderMonths(boolean focusToday) {
        months.removeAllViews();
        todayCell = null;
        Calendar first = Calendar.getInstance();
        first.set(Calendar.DAY_OF_MONTH, 1);
        first.add(Calendar.MONTH, offset - 1);
        Calendar last = (Calendar) first.clone();
        last.add(Calendar.MONTH, 3);
        rangeLabel.setText(MONTHS[first.get(Calendar.MONTH)] + " " + first.get(Calendar.YEAR) + " – " + MONTHS[last.get(Calendar.MONTH)] + " " + last.get(Calendar.YEAR));
        for (int i = 0; i < 4; i++) {
            Calendar m = (Calendar) first.clone();
            m.add(Calendar.MONTH, i);
            months.addView(month(m, i == 1), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            if (i < 3) months.addView(Ui.space(a, 8, 1));
        }
        if (focusToday && todayCell != null) todayCell.post(todayCell::requestFocus);
    }

    private View month(Calendar m, boolean center) {
        LinearLayout p = Ui.col(a);
        p.setPadding(dp(8), dp(8), dp(8), dp(10));
        p.setBackground(Ui.round(center ? 0xFF1B1E2A : Ui.SURFACE, dp(14)));
        Calendar now = Calendar.getInstance();
        boolean thisMonth = m.get(Calendar.YEAR) == now.get(Calendar.YEAR) && m.get(Calendar.MONTH) == now.get(Calendar.MONTH);
        TextView t = Ui.oneLine(Ui.bold(a, MONTHS[m.get(Calendar.MONTH)] + " " + m.get(Calendar.YEAR), 15, thisMonth ? Ui.ACCENT : Ui.TEXT));
        t.setPadding(dp(4), 0, 0, dp(6));
        p.addView(t);
        LinearLayout h = Ui.row(a);
        for (int i = 0; i < 7; i++) {
            TextView d = Ui.bold(a, DOW[i], 10, i == 6 ? HOLIDAY : Ui.FAINT);
            d.setGravity(Gravity.CENTER);
            h.addView(d, Ui.weightW(1));
        }
        p.addView(h);
        Calendar c = (Calendar) m.clone();
        c.set(Calendar.DAY_OF_MONTH, 1);
        int lead = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; // lunedì = 0
        int days = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        int cell = 0;
        for (int w = 0; w < 6; w++) {
            LinearLayout row = Ui.row(a);
            for (int i = 0; i < 7; i++, cell++) {
                int day = cell - lead + 1;
                if (day < 1 || day > days) {
                    row.addView(new View(a), new LinearLayout.LayoutParams(0, dp(34), 1));
                    continue;
                }
                Calendar dc = (Calendar) c.clone();
                dc.set(Calendar.DAY_OF_MONTH, day);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1);
                lp.setMargins(dp(1), dp(1), dp(1), dp(1));
                row.addView(dayCell(dc, i == 6), lp);
            }
            p.addView(row);
            if (cell - lead + 1 > days) break;
        }
        return p;
    }

    private View dayCell(Calendar c, boolean sunday) {
        Calendar now = Calendar.getInstance();
        boolean today = key(c).equals(key(now));
        String hol = holiday(c);
        boolean red = sunday || hol != null;
        LinearLayout cell = Ui.col(a);
        cell.setGravity(Gravity.CENTER);
        TextView n = Ui.bold(a, String.valueOf(c.get(Calendar.DAY_OF_MONTH)), 13, today ? 0xFF000000 : red ? HOLIDAY : Ui.TEXT);
        n.setGravity(Gravity.CENTER);
        if (today) {
            n.setBackground(Ui.round(Ui.ACCENT, dp(11)));
            n.setMinWidth(dp(22));
            n.setPadding(dp(4), 0, dp(4), 0);
        }
        cell.addView(n);
        // pallini: compleanno, scadenza, evento (il calendario resta pulito)
        LinearLayout dots = Ui.row(a);
        dots.setGravity(Gravity.CENTER);
        if (!birthdays(c).isEmpty()) dots.addView(dot(PINK));
        if (!deadlines(c).isEmpty()) dots.addView(dot(Ui.ORANGE));
        if (!events(c).isEmpty()) dots.addView(dot(Ui.BLUE));
        JSONObject mn = data.optJSONObject("mine");
        JSONObject mx = mn != null && mn.optJSONObject("days") != null ? mn.optJSONObject("days").optJSONObject(key(c)) : null;
        if (mx != null && mx.optBoolean("home") && c.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY) dots.addView(dot(mx.optBoolean("red") ? HOLIDAY : 0xFFFFA94D));
        if (dots.getChildCount() == 0) dots.addView(new View(a), new LinearLayout.LayoutParams(dp(5), dp(5)));
        cell.addView(dots);
        Ui.focusable(cell, 8, 0x00000000);
        final Calendar cc = (Calendar) c.clone();
        cell.setOnFocusChangeListener((v, has) -> { if (has) showDetail(cc); });
        cell.setOnClickListener(v -> showDetail(cc));
        if (today) todayCell = cell;
        return cell;
    }

    private View dot(int color) {
        View d = new View(a);
        d.setBackground(Ui.round(color, dp(3)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(5), dp(5));
        lp.setMargins(dp(1), dp(2), dp(1), 0);
        d.setLayoutParams(lp);
        return d;
    }

    private View legend() {
        LinearLayout l = Ui.row(a);
        l.setGravity(Gravity.CENTER_VERTICAL);
        int[][] c = {{HOLIDAY}, {PINK}, {Ui.ORANGE}, {Ui.BLUE}};
        String[] t = {"Festa", "Compleanno", "Scadenza", "Evento"};
        for (int i = 0; i < 4; i++) {
            View d = dot(c[i][0]);
            l.addView(d);
            TextView tx = Ui.text(a, " " + t[i] + "   ", 10, Ui.MUTED);
            l.addView(tx);
        }
        return l;
    }

    private TextView chip(String label, Runnable r) {
        TextView t = Ui.chip(a, label, v -> r.run());
        return t;
    }

    // ------------------------------------------------------------------ lato destro: oggi, Giulia, in arrivo, dettaglio

    private void renderSide() {
        side.removeAllViews();
        Calendar now = Calendar.getInstance();
        // Oggi
        LinearLayout today = Ui.panel(a);
        today.addView(Ui.text(a, "Oggi", 11, Ui.MUTED));
        today.addView(Ui.bold(a, DOW_LONG[now.get(Calendar.DAY_OF_WEEK)] + " " + now.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[now.get(Calendar.MONTH)].toLowerCase(Locale.ITALY), 18, Ui.TEXT));
        String hol = holiday(now);
        if (hol != null) today.addView(Ui.text(a, "🎉 " + hol, 12, HOLIDAY));
        for (String b : birthdays(now)) today.addView(Ui.text(a, b, 12, PINK));
        side.addView(today);
        side.addView(Ui.space(a, 1, 8));

        // Giulia
        LinearLayout g = Ui.panel(a);
        JSONObject sh = data.optJSONObject("shifts");
        String who = sh != null ? sh.optString("who", "Giulia") : "Giulia";
        g.addView(Ui.text(a, "👩 Turni di " + who, 11, Ui.MUTED));
        String s = shift(now);
        int mins = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        String status;
        int col = SHIFT;
        if (s == null) { status = "Turno di oggi non inserito"; col = Ui.FAINT; }
        else if (s.equalsIgnoreCase("R")) { status = "Oggi riposo · a casa"; col = Ui.GREEN; }
        else {
            int st = startMin(s), en = endMin(s);
            if (mins < st) status = "Oggi " + shiftText(s) + " · inizia alle " + hm(st);
            else if (mins < en) status = "Al lavoro · finisce alle " + hm(en);
            else status = "Turno finito alle " + hm(en) + " · a casa";
        }
        g.addView(Ui.bold(a, status, 15, col));
        if (s != null && !s.equalsIgnoreCase("R")) g.addView(Ui.text(a, "Orario di oggi: " + shiftText(s), 11, Ui.MUTED));
        double[] hrs = ShiftsScreen.monthHours(data, now);
        if (hrs[0] > 0) g.addView(Ui.text(a, "⏱ " + MONTHS[now.get(Calendar.MONTH)] + ": " + ShiftsScreen.h(hrs[0]) + " in tutto · fatte " + ShiftsScreen.h(hrs[1]) + " · mancano " + ShiftsScreen.h(hrs[0] - hrs[1]), 11, SHIFT));
        g.addView(Ui.space(a, 1, 6));
        Calendar d = (Calendar) now.clone();
        for (int i = 1; i <= 7; i++) {
            d.add(Calendar.DAY_OF_MONTH, 1);
            String v = shift(d);
            LinearLayout r = Ui.row(a);
            r.addView(Ui.text(a, Espn.date(d), 11, Ui.MUTED), new LinearLayout.LayoutParams(dp(70), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.oneLine(Ui.bold(a, shiftText(v), 11, v == null ? Ui.FAINT : "R".equalsIgnoreCase(v) ? Ui.GREEN : Ui.TEXT)), Ui.weightW(1));
            g.addView(r);
        }
        TextView more = Ui.bold(a, "Tutto il mese ›", 11, SHIFT);
        more.setPadding(0, dp(6), 0, 0);
        g.addView(more);
        // OK sul riquadro: turni di tutto il mese
        Ui.focusable(g, 14, Ui.SURFACE);
        g.setOnClickListener(v -> a.open(new ShiftsScreen(a, data)));
        side.addView(g);
        side.addView(Ui.space(a, 1, 8));

        // i miei turni: icona del posto (cartiera → ospedale), colori, ore della settimana, giorni a casa di fila
        JSONObject mine = data.optJSONObject("mine");
        JSONObject md = mine != null ? mine.optJSONObject("days") : null;
        if (md != null && md.length() > 0) {
            LinearLayout m = Ui.panel(a);
            Ui.focusable(m, 12, Ui.SURFACE);
            final JSONObject mineF = mine;
            m.setOnClickListener(v -> a.open(new MyShiftsScreen(a, mineF)));
            JSONObject wk = mine.optJSONObject("weeks");
            Calendar mon = (Calendar) now.clone();
            mon.add(Calendar.DAY_OF_MONTH, -((mon.get(Calendar.DAY_OF_WEEK) + 5) % 7));
            double hw = wk != null ? wk.optDouble(key(mon), 0) : 0;
            m.addView(Ui.bold(a, mine.optString("icon", "🏭") + "  I miei turni ›", 13, Ui.TEXT));
            m.addView(Ui.oneLine(Ui.text(a, mine.optString("place") + (hw > 0 ? " · " + MyShiftsScreen.fmtH(hw) + " questa settimana" : ""), 10, Ui.MUTED)));
            Calendar c2 = (Calendar) now.clone();
            for (int i = 0; i < 7; i++) {
                JSONObject x = md.optJSONObject(key(c2));
                if (x != null) m.addView(MyShiftsScreen.row(a, x, i == 0 ? "Oggi" : i == 1 ? "Domani" : Espn.date(c2), 11));
                c2.add(Calendar.DAY_OF_MONTH, 1);
            }
            JSONArray runs = mine.optJSONArray("runs");
            if (runs != null && runs.length() > 0) {
                JSONObject r = runs.optJSONObject(0);
                m.addView(Ui.bold(a, "🏠 " + r.optInt("n") + " giorni a casa: " + SchoolScreen.it(r.optString("from")) + " → " + SchoolScreen.it(r.optString("to")), 11, 0xFFFFA94D));
            }
            side.addView(m);
            side.addView(Ui.space(a, 1, 8));
        }

        // Giorno selezionato
        detail = Ui.panel(a);
        side.addView(detail);
        side.addView(Ui.space(a, 1, 8));
        showDetail(now);

        // In arrivo (60 giorni)
        LinearLayout up = Ui.panel(a);
        up.addView(Ui.text(a, "In arrivo", 11, Ui.MUTED));
        Calendar x = (Calendar) now.clone();
        int shown = 0;
        for (int i = 1; i <= 60 && shown < 7; i++) {
            x.add(Calendar.DAY_OF_MONTH, 1);
            List<String> items = new ArrayList<>();
            String h = holiday(x);
            if (h != null) items.add("🎉 " + h);
            for (String b : birthdays(x)) items.add(b.replace("Compleanno di ", ""));
            for (String e : events(x)) items.add("📌 " + e);
            for (String e : deadlines(x)) items.add("⏰ " + e);
            for (String it : items) {
                if (shown >= 7) break;
                LinearLayout r = Ui.row(a);
                r.addView(Ui.text(a, i == 1 ? "domani" : "tra " + i + " gg", 10, Ui.FAINT), new LinearLayout.LayoutParams(dp(62), ViewGroup.LayoutParams.WRAP_CONTENT));
                r.addView(Ui.oneLine(Ui.text(a, it, 11, Ui.TEXT)), Ui.weightW(1));
                up.addView(r);
                shown++;
            }
        }
        if (shown == 0) up.addView(Ui.text(a, "Niente nei prossimi 60 giorni", 11, Ui.FAINT));
        side.addView(up);
    }

    private void showDetail(Calendar c) {
        if (detail == null) return;
        detail.removeAllViews();
        detail.addView(Ui.text(a, "Giorno selezionato", 11, Ui.MUTED));
        detail.addView(Ui.bold(a, DOW_LONG[c.get(Calendar.DAY_OF_WEEK)] + " " + c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)].toLowerCase(Locale.ITALY) + " " + c.get(Calendar.YEAR), 14, Ui.TEXT));
        int lines = 0;
        String h = holiday(c);
        if (h != null) { detail.addView(Ui.text(a, "🎉 " + h, 12, HOLIDAY)); lines++; }
        for (String b : birthdays(c)) { detail.addView(Ui.text(a, b, 12, PINK)); lines++; }
        for (String e : events(c)) { detail.addView(Ui.text(a, "📌 " + e, 12, Ui.BLUE)); lines++; }
        for (String e : deadlines(c)) { detail.addView(Ui.text(a, "⏰ Scadenza: " + e, 12, Ui.ORANGE)); lines++; }
        String s = shift(c);
        if (s != null) { detail.addView(Ui.text(a, "👩 Giulia: " + shiftText(s), 12, SHIFT)); lines++; }
        JSONObject mn = data.optJSONObject("mine");
        JSONObject mx = mn != null && mn.optJSONObject("days") != null ? mn.optJSONObject("days").optJSONObject(key(c)) : null;
        if (mx != null) { detail.addView(MyShiftsScreen.row(a, mx, mx.optString("icon", "🏭") + " Io", 12)); lines++; }
        if (lines == 0) detail.addView(Ui.text(a, "Nessun evento", 12, Ui.FAINT));
    }

    private static String hm(int m) { return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60); }
}
