package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Scheda del club, a schede: il club e lo scudetto, le leggende, storia e ricorrenze (col conto alla rovescia),
 * la curva, libri e TV, notizie su anniversari ed eventi. Sobria e solo fatti verificati.
 */
public class HellasClubScreen extends Screen {

    private static final String[] TABS = {"🏟 Club e scudetto", "⭐ Leggende", "📅 Storia e ricorrenze", "📣 La curva", "📚 Libri e TV", "🎉 Eventi e anniversari"};

    // {nome, ruolo e anni, perché è nella storia}
    private static final String[][] LEGENDS = {
            {"Osvaldo Bagnoli", "Allenatore · 1981–1990", "Arriva in B nel 1981, vince subito il campionato cadetto e nel 1985 porta il Verona allo scudetto. Il volto del Verona più grande."},
            {"Preben Elkjær Larsen", "Attaccante · 1984–1988", "Danese, secondo al Pallone d'Oro 1984. Suo il gol a Bergamo che vale lo scudetto e quello alla Juve segnato senza una scarpa."},
            {"Hans-Peter Briegel", "Centrocampista · 1984–1986", "Il “panzer” tedesco: forza e gol (9 nella stagione dello scudetto). Calciatore tedesco dell'anno 1985."},
            {"Pietro “Pierino” Fanna", "Ala · 1982–1985", "Le volate sulla fascia e i cross per Galderisi ed Elkjær. Poi voce della radio ufficiale dell'Hellas."},
            {"Antonio Di Gennaro", "Regista · 1981–1988", "Il numero 10 della squadra scudetto, cervello del gioco di Bagnoli."},
            {"Roberto Tricella", "Libero e capitano", "Il capitano della squadra scudetto, poi alla Juventus."},
            {"Giuseppe “Nanu” Galderisi", "Attaccante · 1983–1986", "Piccolo e rapidissimo, la coppia perfetta con Elkjær."},
            {"Claudio Garella", "Portiere · 1981–1985", "Parate poco eleganti ma efficacissime: nell'anno dello scudetto il Verona ha la miglior difesa."},
            {"Domenico Volpati", "Centrocampista", "Uno dei “ragazzi di Bagnoli”, jolly tra difesa e centrocampo nell'anno dello scudetto."},
            {"Emiliano Mascetti", "Centrocampista e dirigente", "Undici stagioni in gialloblù, record di gol in Serie A (35) fino a Luca Toni. Da direttore sportivo costruì lo scudetto. Scomparso nel 2022."},
            {"Gianfranco Zigoni", "Attaccante · 1972–1978", "“Dio Zigo”: genio e follia, l'idolo dei ragazzini degli anni Settanta."},
            {"Luca Toni", "Attaccante · 2013–2016", "A quasi 38 anni capocannoniere della Serie A 2014-15 con 22 gol (pari merito con Icardi)."},
            {"Giampaolo Pazzini", "Attaccante · 2015–2020", "Tra i migliori marcatori di sempre del club, trascinatore della promozione 2016-17."},
            {"Jorginho", "Centrocampista · 2010–2014", "Cresciuto nel Verona, poi campione d'Europa con l'Italia e con il Chelsea."},
    };

    // {mese (1-12), giorno, anno, titolo}
    private static final Object[][] DATES = {
            {5, 12, 1985, "Lo scudetto: 1-1 a Bergamo, gol di Elkjær"},
            {11, 30, 1971, "Nascono le Brigate Gialloblù"},
            {5, 20, 1973, "“Fatal Verona”: 5-3 al Milan, che perde lo scudetto"},
            {4, 22, 1990, "“Fatal Verona” bis: 2-1 al Milan"},
            {2, 23, 1991, "Il fallimento, e la ripartenza come Verona FC"},
            {4, 6, 2022, "Scompare Emiliano Mascetti"},
    };

    private static final String[][] TIMELINE = {
            {"1903", "Un gruppo di studenti del liceo classico Scipione Maffei fonda l'Associazione Calcio Hellas."},
            {"1919", "Dopo la guerra l'Hellas si fonde con il Verona: nasce l'Hellas Verona."},
            {"1957", "Prima promozione in Serie A."},
            {"1963", "Inaugurato lo stadio Bentegodi."},
            {"1973", "La prima “Fatal Verona”: il 5-3 che toglie lo scudetto al Milan all'ultima giornata."},
            {"1976", "Prima finale di Coppa Italia, persa 4-0 con il Napoli (poi altre due, nel 1983 e 1984)."},
            {"1981", "Arriva Osvaldo Bagnoli: l'anno dopo è subito Serie A."},
            {"1985", "12 maggio: campioni d'Italia, in testa dalla prima all'ultima giornata."},
            {"1985-86", "Coppa dei Campioni: eliminati dalla Juventus negli ottavi."},
            {"1988", "Quarti di finale di Coppa UEFA."},
            {"1990", "Seconda “Fatal Verona” contro il Milan, ma retrocessione."},
            {"1991", "Il fallimento: il club riparte come Verona FC, e poi torna il nome Hellas Verona."},
            {"2015", "Luca Toni capocannoniere della Serie A."},
            {"2020", "Con Juric nono posto in Serie A."},
            {"2025", "40 anni dallo scudetto: festa con i protagonisti, libro e documentario."},
    };

    private final LinearLayout[] tabViews = new LinearLayout[TABS.length];
    private TextView[] chips;
    private LinearLayout body;
    private View first;
    private int tab;
    private List<Rss.Item> news;

    public HellasClubScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Hellas Verona", "Il club · le leggende · storia e ricorrenze · la curva · libri · eventi", Ui.ACCENT));
        LinearLayout bar = Ui.row(a);
        chips = new TextView[TABS.length];
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            chips[i] = Ui.chip(a, TABS[i], v -> { tab = k; render(); });
            bar.addView(chips[i]);
            bar.addView(Ui.space(a, 8, 1));
        }
        first = chips[0];
        main.addView(bar);
        main.addView(Ui.space(a, 1, 10));
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFocusable(false);
        body = Ui.col(a);
        sv.addView(body);
        main.addView(sv, Ui.weightV(1));
        render();
        Backend.api("/api/news?topic=" + Net.enc("Hellas: storia ed eventi"), 30 * 60_000, (o, s) -> {
            news = NewsScreen.fromJson(o);
            if (tab == 5) render();
        });
        return root;
    }

    @Override public View firstFocus() { return first; }

    private void render() {
        for (int i = 0; i < chips.length; i++) chips[i].setTextColor(i == tab ? Ui.ACCENT : Ui.TEXT);
        body.removeAllViews();
        switch (tab) {
            case 0: club(); break;
            case 1: legends(); break;
            case 2: history(); break;
            case 3: curva(); break;
            case 4: books(); break;
            default: events();
        }
    }

    // ------------------------------------------------------------------ club e scudetto

    private void club() {
        LinearLayout l = Ui.col(a), m = Ui.col(a), r = Ui.col(a);
        l.addView(card("🏟 Stadio Marcantonio Bentegodi", "Piazzale Olimpia, Verona\nCapienza 39.211 posti · campo 105 × 68 m\nInaugurato nel 1963, rinnovato per i Mondiali di Italia '90."));
        l.addView(card("🎟 Abbonati", "2026/27 (Serie B): oltre 10.000 abbonati\nGli altri anni li aggiungo man mano che trovo i dati ufficiali."));
        l.addView(card("🏛 Il club", "Fondato nel 1903 come Associazione Calcio Hellas\nSoprannomi: Gialloblù, Mastini, Scaligeri, Butei\nProprietà: Presidio Investors · presidente Italo Zanzi"));

        int[] next = nextDate(5, 12);
        int years = next[1] - 1985;
        LinearLayout s = Ui.panel(a);
        s.addView(Ui.bold(a, "🏆 Scudetto 1984-85", 20, Ui.ACCENT));
        s.addView(Ui.space(a, 1, 6));
        s.addView(Ui.text(a, "Campioni d'Italia il 12 maggio 1985, con il pareggio 1-1 a Bergamo contro l'Atalanta (gol di Elkjær). In testa dalla prima all'ultima giornata, con la miglior difesa del campionato.", 14, Ui.TEXT));
        s.addView(Ui.space(a, 1, 8));
        s.addView(Ui.bold(a, next[0] == 0 ? "Oggi sono " + years + " anni dallo scudetto! 💛💙" : "Tra " + next[0] + " giorni: " + years + " anni dallo scudetto", 16, next[0] <= 30 ? Ui.ACCENT : Ui.TEXT));
        s.addView(Ui.space(a, 1, 10));
        s.addView(Ui.text(a, "Allenatore: Osvaldo Bagnoli\nLa formazione tipo: Garella; Ferroni (Volpati), Marangon; Tricella, Fontolan, Briegel; Fanna, Sacchetti, Galderisi, Di Gennaro, Elkjær.", 12, Ui.MUTED));
        Ui.focusable(s, 14, Ui.SURFACE);
        m.addView(s);

        r.addView(card("💡 Curiosità", ""));
        String[] cur = {
                "Elkjær segnò alla Juventus nell'ottobre 1984 dopo aver perso una scarpa durante l'azione: è il gol più ricordato di quella stagione.",
                "Fu il primo scudetto assegnato con il sorteggio integrale degli arbitri.",
                "Il Verona è l'unica squadra del Veneto ad aver vinto lo scudetto.",
                "Bagnoli giurava che Elkjær, “matto come un cavallo”, fosse in realtà un napoletano.",
                "Il giocatore con più presenze è Luigi Bernardi: 333, dal 1927 al 1939.",
                "L'associazione degli ex calciatori gialloblù, “Gialloblù 70”, esiste dal 1970.",
        };
        for (String c : cur) r.addView(line("• " + c));
        body.addView(columns(l, m, r));
    }

    // ------------------------------------------------------------------ leggende

    private void legends() {
        LinearLayout grid = Ui.col(a);
        LinearLayout row = null;
        for (int i = 0; i < LEGENDS.length; i++) {
            if (i % 3 == 0) {
                row = Ui.row(a);
                row.setGravity(Gravity.TOP);
                grid.addView(row);
            }
            String[] p = LEGENDS[i];
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(12), dp(10), dp(12), dp(10));
            Ui.focusable(c, 12, Ui.SURFACE);
            c.addView(Ui.bold(a, p[0], 15, Ui.ACCENT));
            c.addView(Ui.text(a, p[1], 11, Ui.MUTED));
            TextView t = Ui.text(a, p[2], 12, Ui.TEXT);
            t.setPadding(0, dp(4), 0, 0);
            c.addView(t);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            lp.setMargins(0, 0, dp(8), dp(8));
            row.addView(c, lp);
        }
        while (row != null && row.getChildCount() < 3) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        body.addView(grid);
    }

    // ------------------------------------------------------------------ storia e ricorrenze

    private void history() {
        LinearLayout l = Ui.col(a), r = Ui.col(a);
        l.addView(card("📜 La storia in breve", ""));
        for (String[] t : TIMELINE) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.TOP);
            row.addView(Ui.bold(a, t[0], 13, Ui.ACCENT), new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(Ui.text(a, t[1], 12, Ui.TEXT), Ui.weightW(1));
            row.setPadding(dp(4), dp(4), 0, dp(4));
            l.addView(row);
        }
        r.addView(card("📅 Ricorrenze", "Le date da ricordare, con il conto alla rovescia"));
        List<Object[]> sorted = new ArrayList<>();
        for (Object[] d : DATES) {
            int[] n = nextDate((Integer) d[0], (Integer) d[1]);
            sorted.add(new Object[]{n[0], n[1], d});
        }
        java.util.Collections.sort(sorted, (x, y) -> Integer.compare((Integer) x[0], (Integer) y[0]));
        for (Object[] s : sorted) {
            int days = (Integer) s[0], year = (Integer) s[1];
            Object[] d = (Object[]) s[2];
            int ann = year - (Integer) d[2];
            LinearLayout c = Ui.col(a);
            c.setPadding(dp(12), dp(8), dp(12), dp(8));
            Ui.focusable(c, 12, days <= 7 ? 0xFF2A2610 : Ui.SURFACE);
            c.addView(Ui.bold(a, d[3].toString(), 13, Ui.TEXT));
            String when = String.format(java.util.Locale.ITALY, "%d/%d/%d", d[1], d[0], d[2]);
            c.addView(Ui.text(a, when + " · " + (days == 0 ? "oggi, " + ann + " anni 🎉" : "tra " + days + " giorni: " + ann + " anni"), 11, days <= 30 ? Ui.ACCENT : Ui.MUTED));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            r.addView(c, lp);
        }
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        cols.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(r, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        body.addView(cols);
    }

    // ------------------------------------------------------------------ la curva

    private void curva() {
        LinearLayout l = Ui.col(a), r = Ui.col(a);
        l.addView(card("📣 Brigate Gialloblù",
                "Nate il 30 novembre 1971 da un gruppo di tifosi, “I Fedelissimi”, in un bar di Borgo Venezia, come Calcio Club Brigate Gialloblù. "
                        + "Per vent'anni sono state uno dei gruppi ultras più noti d'Italia, in Curva Sud al Bentegodi. "
                        + "Sciolte ufficialmente nel 1991; altri gruppi ne hanno raccolto l'eredità."));
        l.addView(card("🏟 La Curva Sud", "Il cuore del tifo gialloblù: cori, coreografie e trasferte. In casa gli ospiti stanno nei due anelli superiori della Curva Nord."));
        r.addView(card("⚖️ Una storia discussa",
                "La curva è stata più volte al centro di polemiche e sanzioni per cori e striscioni razzisti e per legami con l'estrema destra, "
                        + "raccontati anche nel libro-inchiesta “È gradita la camicia nera” di Paolo Berizzi (2021). "
                        + "Nel 2019 il club ha allontanato per dieci anni uno dei capi ultras dopo alcune dichiarazioni."));
        r.addView(card("📅 Prossimo anniversario", anniversaryLine(11, 30, 1971, "delle Brigate Gialloblù")));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        cols.addView(l, Ui.weightW(1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(r, Ui.weightW(1));
        body.addView(cols);
    }

    // ------------------------------------------------------------------ libri e TV

    private void books() {
        String[][] b = {
                {"📕 “Lo scudetto del Verona”", "Paolo Condò e Adalberto Scemma · 2025", "Il libro dei 40 anni: aneddoti e retroscena di una squadra che qualcuno chiamava “di scarti”. Presentato alla Camera con i protagonisti."},
                {"📗 “Verona Story – emozioni gialloblù dal 1903 ad oggi”", "Diego Alverà · Edizioni Della Sera", "Oltre cento anni di Hellas: personaggi, partite e storie, dallo scudetto ai momenti bui."},
                {"📘 “È gradita la camicia nera”", "Paolo Berizzi · 2021", "Libro-inchiesta sulla curva e sull'estrema destra a Verona. Discusso, per capire anche il lato scomodo."},
                {"📺 “L'Uomo della Domenica” – Verona 1985", "Sky Sport · Giorgio Porrà · 2025", "Il racconto dello scudetto con le voci di Briegel, Volpati, Tricella, Galderisi, Fanna ed Elkjær. Su Sky e NOW."},
                {"🎙 Ricerca storica", "“Le Brigate scaligere” · Fabio Millazzo · rivista Diacronie, 2020", "Studio accademico su identità e immaginario della curva veronese."},
        };
        LinearLayout grid = Ui.col(a);
        for (String[] x : b) grid.addView(card(x[0], x[1] + "\n" + x[2]));
        grid.addView(line("Altri libri li aggiungo quando escono: le novità compaiono anche nella scheda “Eventi e anniversari”."));
        body.addView(grid);
    }

    // ------------------------------------------------------------------ eventi e notizie

    private void events() {
        LinearLayout l = Ui.col(a), r = Ui.col(a);
        int[] next = nextDate(5, 12);
        l.addView(card("🏆 Prossimo grande anniversario", anniversaryLine(5, 12, 1985, "dello scudetto")
                + (next[1] - 1985 == 45 ? "\nSono i 45 anni: aspettiamoci feste e iniziative." : "")));
        l.addView(card("ℹ️ Come funziona", "A destra le notizie su anniversari, feste, mostre, libri e incontri con gli ex gialloblù, aggiornate ogni mezz'ora. Premi OK per leggerle."));
        if (news == null) r.addView(empty("Carico le notizie…"));
        else if (news.isEmpty()) r.addView(empty("Per ora nessuna notizia su anniversari o eventi."));
        else for (int i = 0; i < Math.min(news.size(), 14); i++) {
            Rss.Item it = news.get(i);
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            Ui.focusable(row, 12, Ui.SURFACE);
            if (!it.image.isEmpty()) {
                ImageView iv = new ImageView(a);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                Img.load(iv, it.image, 300);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(88), dp(56));
                ip.setMargins(0, 0, dp(8), 0);
                row.addView(iv, ip);
            }
            LinearLayout t = Ui.col(a);
            t.addView(Ui.lines(Ui.bold(a, it.title, 13, Ui.TEXT), 2));
            t.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 10, Ui.ACCENT)));
            row.addView(t, Ui.weightW(1));
            row.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(6));
            r.addView(row, lp);
        }
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        cols.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(r, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f));
        body.addView(cols);
    }

    // ------------------------------------------------------------------ utilità

    /** {giorni mancanti (0 = oggi), anno della prossima ricorrenza} */
    private static int[] nextDate(int month, int day) {
        Calendar now = Calendar.getInstance();
        Calendar today = Calendar.getInstance();
        today.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        today.set(Calendar.MILLISECOND, 0);
        Calendar d = (Calendar) today.clone();
        d.set(Calendar.MONTH, month - 1);
        d.set(Calendar.DAY_OF_MONTH, day);
        if (d.before(today)) d.add(Calendar.YEAR, 1);
        int days = (int) Math.round((d.getTimeInMillis() - today.getTimeInMillis()) / 86_400_000.0);
        return new int[]{days, d.get(Calendar.YEAR)};
    }

    private static String anniversaryLine(int month, int day, int since, String what) {
        int[] n = nextDate(month, day);
        int y = n[1] - since;
        return n[0] == 0 ? "Oggi: " + y + " anni " + what + "!" : day + "/" + month + "/" + n[1] + ": " + y + " anni " + what + " · tra " + n[0] + " giorni";
    }

    private LinearLayout columns(LinearLayout l, LinearLayout m, LinearLayout r) {
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        cols.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(m, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(r, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return cols;
    }

    private TextView line(String s) {
        TextView t = Ui.text(a, s, 12, Ui.TEXT);
        t.setPadding(dp(4), dp(4), 0, dp(4));
        return t;
    }

    private View card(String title, String text) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(10), dp(12), dp(10));
        Ui.focusable(c, 12, Ui.SURFACE);
        c.addView(Ui.bold(a, title, 15, Ui.TEXT));
        if (!text.isEmpty()) { TextView t = Ui.text(a, text, 12, Ui.MUTED); t.setPadding(0, dp(4), 0, 0); c.addView(t); }
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        c.setLayoutParams(lp);
        return c;
    }
}
