package lab.moot.tv;

import java.util.Calendar;

/** Conto alla rovescia per le feste più importanti (italiane e di Verona): una sola alla volta, la prossima. */
final class Feste {
    private Feste() { }

    private static final Object[][] FIXED = {
            {1, 1, "🎆", "Capodanno"}, {1, 6, "🧦", "l'Epifania"}, {4, 25, "🇮🇹", "la Festa della Liberazione"},
            {5, 1, "🛠", "la Festa dei Lavoratori"}, {5, 21, "⛪", "San Zeno"}, {6, 2, "🇮🇹", "la Festa della Repubblica"},
            {8, 15, "☀️", "Ferragosto"}, {11, 1, "🕯", "Ognissanti"}, {12, 8, "✨", "l'Immacolata"},
            {12, 13, "🕯", "Santa Lucia"}, {12, 25, "🎄", "Natale"}, {12, 31, "🥂", "l'ultimo dell'anno"},
    };

    /** Domenica di Pasqua (algoritmo gregoriano anonimo). */
    static Calendar easter(int y) {
        int a = y % 19, b = y / 100, c = y % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451, month = (h + l - 7 * m + 114) / 31, day = ((h + l - 7 * m + 114) % 31) + 1;
        Calendar x = Calendar.getInstance();
        x.clear();
        x.set(y, month - 1, day);
        return x;
    }

    private static int daysBetween(Calendar from, Calendar to) {
        Calendar a = (Calendar) from.clone(), b = (Calendar) to.clone();
        for (Calendar x : new Calendar[]{a, b}) { x.set(Calendar.HOUR_OF_DAY, 12); x.set(Calendar.MINUTE, 0); x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0); }
        return (int) Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400000.0);
    }

    /** Testo per la home: "🕯 −4 giorni a Santa Lucia", "🎄 Domani è Natale", "🎄 Oggi è Natale!". */
    static String next(Calendar now) {
        int best = Integer.MAX_VALUE;
        String icon = "", name = "";
        for (int y = now.get(Calendar.YEAR); y <= now.get(Calendar.YEAR) + 1; y++) {
            Calendar e = easter(y);
            Object[][] mobile = {
                    {plus(e, -51), "🎭", "il Venerdì Gnocolar"}, {e, "🐣", "Pasqua"}, {plus(e, 1), "🧺", "Pasquetta"},
            };
            for (Object[] f : FIXED) {
                Calendar c = Calendar.getInstance(); c.clear(); c.set(y, (int) f[0] - 1, (int) f[1]);
                int d = daysBetween(now, c);
                if (d >= 0 && d < best) { best = d; icon = (String) f[2]; name = (String) f[3]; }
            }
            for (Object[] f : mobile) {
                int d = daysBetween(now, (Calendar) f[0]);
                if (d >= 0 && d < best) { best = d; icon = (String) f[1]; name = (String) f[2]; }
            }
        }
        if (best == Integer.MAX_VALUE) return "";
        // "a Natale", "all'Epifania", "al Venerdì Gnocolar", "alla Festa della Repubblica"
        String prep = name.startsWith("il ") ? "al " + name.substring(3) : name.startsWith("la ") ? "alla " + name.substring(3)
                : name.startsWith("l'") ? "all'" + name.substring(2) : "a " + name;
        if (best == 0) return icon + "  Oggi è " + name + "!";
        if (best == 1) return icon + "  Domani è " + name;
        return icon + "  −" + best + " giorni " + prep;
    }

    private static Calendar plus(Calendar c, int days) {
        Calendar x = (Calendar) c.clone();
        x.add(Calendar.DAY_OF_MONTH, days);
        return x;
    }
}
