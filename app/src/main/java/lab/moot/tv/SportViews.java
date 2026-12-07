package lab.moot.tv;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

/** Componenti grafici condivisi tra pagina Hellas e pagina Sport. */
final class SportViews {
    private SportViews() {}

    /** Classifica compatta con stemmi. highlightId = squadra da evidenziare. */
    static LinearLayout table(MainActivity a, List<Espn.Row> rows, String highlightId, int maxRows, float rowDp) {
        LinearLayout t = Ui.col(a);
        LinearLayout head = Ui.row(a);
        head.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), Ui.dp(a, 4));
        head.addView(cell(a, "#", 22, Ui.FAINT, true));
        head.addView(Ui.space(a, 20, 1));
        TextView n = Ui.text(a, "Squadra", 10, Ui.FAINT);
        head.addView(n, Ui.weight(1));
        head.addView(cell(a, "G", 24, Ui.FAINT, true));
        head.addView(cell(a, "DR", 30, Ui.FAINT, true));
        head.addView(cell(a, "PT", 30, Ui.FAINT, true));
        t.addView(head);
        int count = Math.min(rows.size(), maxRows);
        for (int i = 0; i < count; i++) {
            Espn.Row r = rows.get(i);
            boolean me = r.teamId.equals(highlightId) || r.name.contains("West Ham") || r.name.equals("Verona") || r.name.contains("Hellas");
            LinearLayout row = Ui.row(a);
            row.setPadding(Ui.dp(a, 6), 0, Ui.dp(a, 6), 0);
            int zc = zoneColor(isDown(r.note) ? "e74c3c" : r.noteColor);
            if (me) row.setBackground(Ui.round(0x33FFD23F, Ui.dp(a, 6)));
            else if (zc != Color.TRANSPARENT) row.setBackground(Ui.round((zc & 0x00FFFFFF) | (isDown(r.note) ? 0x40000000 : 0x26000000), Ui.dp(a, 4)));
            else if (i % 2 == 1) row.setBackground(Ui.round(0x0AFFFFFF, Ui.dp(a, 4)));
            View zone = new View(a);
            zone.setBackgroundColor(zc);
            row.addView(zone, new LinearLayout.LayoutParams(Ui.dp(a, 4), Ui.dp(a, rowDp - 6)));
            row.addView(cell(a, String.valueOf(r.rank), 19, me ? Ui.ACCENT : Ui.MUTED, true));
            ImageView logo = Ui.image(a, 15, 15);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Img.load(logo, r.logo, 48);
            row.addView(logo);
            row.addView(Ui.space(a, 6, 1));
            TextView name = Ui.oneLine(me ? Ui.bold(a, r.name, 12, Ui.ACCENT) : isDown(r.note) ? Ui.bold(a, r.name, 12, 0xFFFF6B6B) : Ui.text(a, r.name, 12, Ui.TEXT));
            row.addView(name, Ui.weight(1));
            row.addView(cell(a, String.valueOf(r.played), 24, Ui.MUTED, false));
            row.addView(cell(a, (r.gd > 0 ? "+" : "") + r.gd, 30, Ui.MUTED, false));
            row.addView(cell(a, String.valueOf(r.points), 30, me ? Ui.ACCENT : Ui.TEXT, true));
            t.addView(row, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, rowDp)));
        }
        // legenda delle zone (Champions, Europa, retrocessione…), tradotta
        java.util.LinkedHashMap<String, Integer> leg = new java.util.LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            Espn.Row r = rows.get(i);
            if (r.note == null || r.note.isEmpty()) continue;
            leg.put(zoneName(r.note), zoneColor(isDown(r.note) ? "e74c3c" : r.noteColor));
        }
        if (!leg.isEmpty()) {
            LinearLayout lg = Ui.row(a);
            lg.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), 0, 0);
            for (java.util.Map.Entry<String, Integer> e : leg.entrySet()) {
                View d = new View(a);
                d.setBackground(Ui.round(e.getValue(), Ui.dp(a, 2)));
                lg.addView(d, new LinearLayout.LayoutParams(Ui.dp(a, 10), Ui.dp(a, 10)));
                lg.addView(Ui.space(a, 4, 1));
                lg.addView(Ui.text(a, e.getKey(), 10, Ui.MUTED));
                lg.addView(Ui.space(a, 10, 1));
            }
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setFocusable(false);
            hs.addView(lg);
            t.addView(hs);
        }
        return t;
    }

    static boolean isDown(String note) {
        String n = note == null ? "" : note.toLowerCase(java.util.Locale.ROOT);
        return n.contains("relegat") || n.contains("retroced");
    }

    static String zoneName(String note) {
        String n = note.toLowerCase(java.util.Locale.ROOT);
        if (isDown(note)) return n.contains("play") ? "Spareggio retrocessione" : "Retrocessione";
        if (n.contains("champions")) return "Champions League";
        if (n.contains("europa league")) return "Europa League";
        if (n.contains("conference")) return "Conference League";
        if (n.contains("promotion") && n.contains("play")) return "Playoff promozione";
        if (n.contains("promotion") || n.contains("promoz")) return "Promozione";
        if (n.contains("play-in") || n.contains("playin")) return "Play-in";
        if (n.contains("playoff") || n.contains("play-off")) return "Playoff";
        if (n.contains("knockout")) return "Spareggi";
        if (n.contains("round of 16") || n.contains("ottavi")) return "Ottavi";
        return note;
    }

    private static int zoneColor(String hex) {
        try { if (hex != null && !hex.isEmpty()) return Color.parseColor(hex.startsWith("#") ? hex : "#" + hex); } catch (Exception ignored) { }
        return Color.TRANSPARENT;
    }

    static TextView cell(MainActivity a, String s, int wDp, int color, boolean bold) {
        TextView t = bold ? Ui.bold(a, s, 12, color) : Ui.text(a, s, 12, color);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, wDp), ViewGroup.LayoutParams.WRAP_CONTENT));
        return t;
    }

    /** Riga partita: orario/stato | casa | punteggio | ospite. */
    static View matchRow(MainActivity a, Espn.Match m, String highlightId) {
        LinearLayout row = Ui.row(a);
        row.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4));
        Ui.focusable(row, 8, Ui.SURFACE);
        String st;
        int stColor = Ui.MUTED;
        if (m.live()) { st = "● " + shortStatus(m.detail).replace("\n", " "); stColor = Ui.RED; }
        else if (m.done()) st = "Finale";
        else if (m.stale()) { st = "● " + m.staleLabel(); stColor = Ui.ORANGE; }
        else st = Espn.hour(m.time);
        TextView s = Ui.oneLine(Ui.bold(a, st, 11, stColor));
        s.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 52), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(s);
        row.addView(team(a, m.home, true, highlightId, m), Ui.weight(1));
        String score = m.done() || m.live() ? m.home.score + " – " + m.away.score : "–";
        TextView sc = Ui.bold(a, score, 14, m.live() ? Ui.RED : Ui.TEXT);
        sc.setGravity(Gravity.CENTER);
        sc.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(a, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(sc);
        row.addView(team(a, m.away, false, highlightId, m), Ui.weight(1));
        if (!m.leagueCode.isEmpty() && m.leagueCode.contains(".")) row.setOnClickListener(v -> a.open(new MatchScreen(a, m)));
        return row;
    }

    private static View team(MainActivity a, Espn.Team t, boolean home, String hl, Espn.Match m) {
        LinearLayout l = Ui.row(a);
        l.setGravity(home ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.START | Gravity.CENTER_VERTICAL);
        boolean me = hl != null && hl.equals(t.id);
        boolean lost = m.done() && !t.winner && (m.home.winner || m.away.winner);
        TextView n = Ui.oneLine(me ? Ui.bold(a, t.shortName, 13, Ui.ACCENT) : Ui.text(a, t.shortName, 13, lost ? Ui.MUTED : Ui.TEXT));
        if (t.winner) n.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        ImageView logo = Ui.image(a, 18, 18);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Img.load(logo, t.logo, 56);
        if (home) { l.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1)); n.setGravity(Gravity.END); l.addView(Ui.space(a, 6, 1)); l.addView(logo); }
        else { l.addView(logo); l.addView(Ui.space(a, 6, 1)); l.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1)); }
        return l;
    }

    /** "12:25 - 2nd" (NFL/NBA) → "Q2 12:25"; "Halftime" → "Int."; calcio "78'" resta così. */
    static String shortStatus(String d) {
        if (d == null) return "";
        d = d.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{1,2}:\\d{2})\\s*-\\s*(\\d)(st|nd|rd|th)").matcher(d);
        if (m.find()) return "Q" + m.group(2) + "\n" + m.group(1);
        m = java.util.regex.Pattern.compile("^End of (\\d)").matcher(d);
        if (m.find()) return "Fine Q" + m.group(1);
        String l = d.toLowerCase(java.util.Locale.ROOT);
        if (l.startsWith("half")) return "Int.";
        if (l.startsWith("ot") || l.contains(" ot")) return "Suppl.";
        return d.length() > 8 ? d.substring(0, 8) : d;
    }

    static TextView section(MainActivity a, String s) {
        TextView t = Ui.bold(a, s.toUpperCase(Locale.ROOT), 11, Ui.FAINT);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        return t;
    }
}
