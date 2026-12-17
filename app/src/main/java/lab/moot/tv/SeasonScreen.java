package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Che periodo è e cosa si raccoglie adesso: funghi, tartufi, verdura, frutta, pesce (con occhio a Verona). */
public class SeasonScreen extends Screen {

    static final String[] MONTHS = {"Gennaio", "Febbraio", "Marzo", "Aprile", "Maggio", "Giugno", "Luglio", "Agosto", "Settembre", "Ottobre", "Novembre", "Dicembre"};
    private static final String[] DOW = {"", "domenica", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato"};

    /** {categoria, nome, mese inizio, mese fine (1-12, anche a cavallo d'anno), nota} */
    private static final Object[][] ITEMS = {
            {"🍄 Funghi e tartufi", "Porcini", 6, 10, "il meglio da agosto a ottobre, in Lessinia e sul Baldo"},
            {"🍄 Funghi e tartufi", "Finferli (gallinacci)", 6, 9, ""},
            {"🍄 Funghi e tartufi", "Chiodini", 9, 11, ""},
            {"🍄 Funghi e tartufi", "Spugnole (morchelle)", 3, 5, ""},
            {"🍄 Funghi e tartufi", "Tartufo bianco", 10, 12, "Alba e Langhe, fiera fino a inizio dicembre"},
            {"🍄 Funghi e tartufi", "Tartufo nero pregiato", 12, 3, "Norcia, Spoleto, Monti Lessini"},
            {"🍄 Funghi e tartufi", "Tartufo bianchetto", 1, 4, ""},
            {"🍄 Funghi e tartufi", "Tartufo estivo (scorzone)", 5, 8, ""},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: aglio orsino", 3, 4, "sottobosco umido, Lessinia e Pariane"},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: asparagi selvatici e bruscandoli", 3, 5, ""},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: tarassaco e ortiche", 3, 5, "le foglie giovani"},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: fiori di sambuco", 5, 6, "sciroppo e frittelle"},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: fragoline e lamponi", 6, 8, ""},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: mirtilli", 7, 8, "sopra i 1000 m, Lessinia e Baldo"},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: more", 8, 9, ""},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: castagne e nocciole", 9, 11, ""},
            {"🍄 Funghi e tartufi", "🌲 Nel bosco: legna e pigne (raccolta)", 11, 3, "solo dove è permesso"},
            {"🥬 Verdura", "Radicchio rosso di Verona IGP", 10, 3, "di casa nostra"},
            {"🥬 Verdura", "Radicchio tardivo di Treviso", 11, 2, ""},
            {"🥬 Verdura", "Carciofi", 11, 5, "il meglio febbraio–aprile"},
            {"🥬 Verdura", "Cavolo nero, verza, cavolfiore", 10, 3, ""},
            {"🥬 Verdura", "Broccoli e cime di rapa", 10, 3, ""},
            {"🥬 Verdura", "Finocchi", 10, 4, ""},
            {"🥬 Verdura", "Zucca", 9, 12, ""},
            {"🥬 Verdura", "Cardi e topinambur", 11, 2, ""},
            {"🥬 Verdura", "Spinaci", 10, 4, ""},
            {"🥬 Verdura", "Asparagi (bianco di Arcole)", 4, 6, ""},
            {"🥬 Verdura", "Piselli e fave", 4, 6, ""},
            {"🥬 Verdura", "Zucchine", 5, 9, ""},
            {"🥬 Verdura", "Pomodori, melanzane, peperoni", 6, 9, ""},
            {"🥬 Verdura", "Fagiolini", 6, 9, ""},
            {"🍎 Frutta", "Arance e mandarini", 11, 3, ""},
            {"🍎 Frutta", "Kiwi", 11, 4, "il Veneto ne è grande produttore"},
            {"🍎 Frutta", "Cachi", 10, 12, ""},
            {"🍎 Frutta", "Marroni di San Zeno DOP e castagne", 10, 11, "Monte Baldo"},
            {"🍎 Frutta", "Melograno", 10, 12, ""},
            {"🍎 Frutta", "Mele", 9, 3, ""},
            {"🍎 Frutta", "Pere", 8, 2, ""},
            {"🍎 Frutta", "Uva", 8, 10, ""},
            {"🍎 Frutta", "Fichi", 8, 9, ""},
            {"🍎 Frutta", "Fragole", 4, 6, ""},
            {"🍎 Frutta", "Ciliegie di Verona IGP", 5, 6, "colline veronesi"},
            {"🍎 Frutta", "Albicocche", 6, 7, ""},
            {"🍎 Frutta", "Pesche e nettarine (di Verona IGP)", 6, 9, ""},
            {"🍎 Frutta", "Anguria e melone", 6, 8, ""},
            {"🐟 Pesce", "Alici e sardine", 4, 9, ""},
            {"🐟 Pesce", "Seppie", 2, 6, ""},
            {"🐟 Pesce", "Pesce spada", 5, 8, ""},
            {"🐟 Pesce", "Baccalà alla vicentina e bigoli in salsa", 11, 3, "tradizione veneta d'inverno"},
            {"🍇 In campagna", "Vendemmia", 9, 10, "Valpolicella, Soave, Bardolino"},
            {"🍇 In campagna", "Appassimento uve per Amarone e Recioto", 10, 1, "fruttai della Valpolicella"},
            {"🍇 In campagna", "Raccolta olive e olio nuovo (Garda DOP)", 10, 12, ""},
            {"🍇 In campagna", "Fioritura graminacee (pollini)", 4, 7, ""},
            {"🍇 In campagna", "Fioritura ulivo (pollini)", 5, 6, ""},
    };

    public SeasonScreen(MainActivity a) { super(a); }

    static boolean inSeason(int m, int from, int to) { return from <= to ? m >= from && m <= to : m >= from || m <= to; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        Calendar now = Calendar.getInstance();
        int m = now.get(Calendar.MONTH) + 1;
        int doy = now.get(Calendar.DAY_OF_YEAR);
        String season = doy >= 355 || doy < 79 ? "Inverno" : doy < 172 ? "Primavera" : doy < 265 ? "Estate" : "Autunno";
        main.addView(header("🧺 Di stagione", "Oggi è " + DOW[now.get(Calendar.DAY_OF_WEEK)] + " " + now.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[m - 1].toLowerCase(Locale.ITALY)
                + " " + now.get(Calendar.YEAR) + " · " + season + " · cosa si raccoglie adesso e cosa arriva", KitchenScreen.ORANGE));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        String[] cats = {"🍄 Funghi e tartufi", "🥬 Verdura", "🍎 Frutta", "🐟 Pesce", "🍇 In campagna"};
        int next = m % 12 + 1;
        for (int c = 0; c < cats.length; c++) {
            LinearLayout p = Ui.panel(a);
            p.addView(Ui.bold(a, c == 0 ? "🍄 Funghi, tartufi e bosco" : cats[c], 15, Ui.TEXT));
            p.addView(Ui.space(a, 1, 6));
            List<Object[]> now_ = new ArrayList<>(), soon = new ArrayList<>(), ending = new ArrayList<>();
            for (Object[] it : ITEMS) {
                if (!it[0].equals(cats[c])) continue;
                int f = (Integer) it[2], t = (Integer) it[3];
                if (inSeason(m, f, t)) { now_.add(it); if (t == m) ending.add(it); }
                else if (f == next) soon.add(it);
            }
            if (now_.isEmpty()) p.addView(Ui.text(a, "Niente di particolare adesso", 12, Ui.FAINT));
            for (Object[] it : now_) {
                boolean end = ending.contains(it);
                TextView t = Ui.bold(a, "● " + it[1] + (end ? "  · ultime settimane" : ""), 13, end ? Ui.ORANGE : Ui.GREEN);
                t.setPadding(0, dp(3), 0, 0);
                p.addView(t);
                String note = (String) it[4];
                if (!note.isEmpty()) p.addView(Ui.text(a, "   " + note, 11, Ui.MUTED));
            }
            if (!soon.isEmpty()) {
                p.addView(Ui.space(a, 1, 10));
                p.addView(Ui.text(a, "Da " + MONTHS[next - 1].toLowerCase(Locale.ITALY), 11, Ui.FAINT));
                for (Object[] it : soon) p.addView(Ui.text(a, "○ " + it[1], 12, Ui.MUTED));
            }
            Ui.focusable(p, 14, Ui.SURFACE);
            if (c == 0) first = p;
            // OK su una colonna: la stessa lista scritta grande
            StringBuilder sbNow = new StringBuilder(), sbSoon = new StringBuilder();
            for (Object[] it : now_) sbNow.append(sbNow.length() > 0 ? "\n" : "").append("● ").append(it[1]).append(ending.contains(it) ? " · ultime settimane" : "").append(((String) it[4]).isEmpty() ? "" : " — " + it[4]);
            for (Object[] it : soon) sbSoon.append(sbSoon.length() > 0 ? "\n" : "").append("○ ").append(it[1]);
            final String colTitle = c == 0 ? "🍄 Funghi, tartufi e bosco" : cats[c], nowTxt = sbNow.length() > 0 ? sbNow.toString() : "Niente di particolare adesso", soonTxt = sbSoon.toString(), nextName = MONTHS[next - 1];
            p.setOnClickListener(v -> a.open(new BigTextScreen(a, colTitle, "Di stagione adesso", new String[][]{{"Adesso", nowTxt}, {"Da " + nextName.toLowerCase(Locale.ITALY), soonTxt}}, null)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            if (c > 0) lp.setMargins(dp(10), 0, 0, 0);
            cols.addView(p, lp);
        }
        main.addView(cols, Ui.weightV(1));
        return root;
    }

    private View first;
    @Override public View firstFocus() { return first; }
}
