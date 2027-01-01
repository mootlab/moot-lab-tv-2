package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;

/** Scheda di un grande lavoro: quando è partito e quando finisce, ritardi, storia, perché si fa, come funzionerà, vantaggi e tempo risparmiato. */
public class BigWorkScreen extends Screen {

    /** {titolo, anno, mese, giorno fine annunciata, riga breve, colore} */
    static final Object[][] WORKS = {
            {"🚄 Alta velocità Brescia–Verona", 2027, 6, 20, "apertura attesa in primavera 2027 (verifiche in corso)"},
            {"🚎 Filovia di Verona", 2027, 4, 30, "parcheggi entro aprile, poi la partenza (data non annunciata)"},
            {"🚄 Alta velocità Verona–Vicenza", 2027, 12, 31, "attesa nella seconda metà del 2027"},
            {"⛰ Galleria di base del Brennero", 2034, 12, 31, "apertura slittata dal 2032 al 2034"},
            {"🏛 Arsenale austriaco", 2027, 6, 20, "collaudo atteso in primavera 2027"},
            {"🏟 Nuovo stadio", 2027, 0, 0, "nel 2027 si decide sulle carte, niente cantiere"},
            {"🚧 Incrocio di Porta Vescovo", 2027, 0, 0, "in programma nel 2027, date da definire"},
    };

    /** Per ogni lavoro: {inizio, ritardi, storia, perché, come funzionerà, vantaggi e tempi, numeri}. */
    private static final String[][] INFO = {
            {
                    "Cantieri aperti nel 2018 · corse prova da giugno 2026 · verifiche fino alla primavera · apertura ai passeggeri attesa in primavera 2027.",
                    "Il progetto è degli anni '90 (prima convenzione TAV del 1991): arriva con decenni di ritardo, ma le opere sono finite. Il nuovo ingresso a Verona da ovest è previsto per il 2029. A dicembre 2025 è stato attivato il bivio di Lugagnano che innesta la nuova linea su quella storica.",
                    "È un pezzo dell'alta velocità Milano–Venezia. Dopo Milano–Treviglio e Treviglio–Brescia (2016) mancava il tratto fino a Verona: i Frecciarossa e gli Italo andavano piano sulla linea storica del Garda.",
                    "Oggi sulla stessa coppia di binari passano treni veloci, regionali e merci, che si rallentano a vicenda. Una linea in più separa i flussi e rende tutto più puntuale.",
                    "47,6 km di binari nuovi, quasi tutti accanto all'autostrada A4, in 11 comuni tra Lombardia e Veneto, con gallerie come quella di Lonato. I treni AV da Milano entrano sulla nuova linea a Brescia Est e la lasciano al bivio di Lugagnano, alle porte di Verona.",
                    "⏱ Milano–Verona in circa 45–50 minuti invece di circa 1 ora e 10 (–15/20 minuti).\n🚆 La linea storica resta libera per regionali e merci: più treni per Peschiera, Desenzano e Brescia.\n🌍 Meno camion e auto sulla A4.",
                    "Costo circa 3 miliardi · costruttore Cepav Due",
            },
            {
                    "Gara assegnata nel 2011 · prove notturne a settembre e novembre 2026 · banchine di fermata entro fine gennaio 2027, poi gli asfalti · parcheggi scambiatori di Ca' di Cozzi e San Michele Extra entro aprile (685 posti) · partenza dopo i parcheggi, data non ancora annunciata.",
                    "Se ne parla da circa 25 anni: ricorsi, cambi di tracciato, rincari dei materiali (a novembre 2026 sbloccati altri 21,6 milioni). La partenza era attesa già per il 2023–2024, poi per inizio 2027.",
                    "È il progetto di trasporto pubblico più grande della città: 4 linee su due assi principali, Est–Ovest e Nord–Sud.",
                    "Togliere bus diesel dal centro, avere mezzi più capienti e regolari con corsie riservate e parcheggi scambiatori agli ingressi della città.",
                    "Filobus HESS snodati da 18 metri, elettrici: prendono corrente dai fili sopra la strada e hanno batterie per i tratti senza fili, come il centro storico. Deposito alla Genovesa. Prima tratta: Genovesa–Fiera–Stadio, con il ramo per il Policlinico di Borgo Roma. Parcheggi scambiatori a San Michele Extra e Ca' di Cozzi: senza questi le linee collegate non partono.",
                    "🌱 Zero emissioni in città e meno rumore.\n⏱ Corsie riservate e precedenza ai semafori: tempi più regolari nelle ore di punta.\n🅿 Lasci l'auto ai parcheggi esterni e entri in centro senza traffico.",
                    "4 linee previste · i primi 6 filobus sono già a Verona · gestione AMT3",
            },
            {
                    "Contratto firmato ad agosto 2020 · opere di linea finite il 30 giugno 2026 (obiettivo PNRR rispettato) · prove di velocità concluse a novembre 2026 · attivazione attesa nella seconda metà del 2027.",
                    "All'inizio l'apertura era promessa entro il 31 dicembre 2026; ora si parla di qualche mese dopo la Brescia–Verona (alcune fonti dicono dicembre 2027). L'attraversamento di Vicenza è previsto nel 2033.",
                    "È il primo dei tre pezzi della nuova Verona–Padova, che completa l'alta velocità Milano–Venezia e il corridoio europeo Mediterraneo.",
                    "La linea Verona–Vicenza è tra le più trafficate d'Italia: AV, regionali e merci sugli stessi binari. Raddoppiando i binari i treni veloci non bloccano più i regionali.",
                    "44,2 km di linea nuova da Verona Porta Vescovo ad Altavilla Vicentina, in 13 comuni, più 7 km di linea storica rifatta. C'è anche la galleria di San Martino Buon Albergo, scavata nel 2025. Innesti sulla linea storica a Porta Vescovo e al bivio Olmo.",
                    "⏱ Meno minuti tra Verona e Vicenza e soprattutto più puntualità tra Milano e Venezia.\n🚆 Più spazio per i regionali verso San Bonifacio, Vicenza e Padova.\n📦 Più treni merci dal Quadrante Europa.",
                    "Costo circa 3,4 miliardi · costruttore consorzio Iricav Due (Webuild)",
            },
            {
                    "Studio di fattibilità nel 1989 · primi cunicoli esplorativi dal 2008 circa · cunicolo esplorativo aperto da parte a parte il 18 settembre 2025 · apertura ora attesa nel 2034.",
                    "Doveva aprire nel 2028, poi nel 2032; a ottobre 2026 è slittata al 2034 e il costo è salito a 11,7 miliardi. Il problema più grosso è la Germania: il collegamento verso Monaco è previsto solo negli anni 2040.",
                    "È il cuore del corridoio europeo Scandinavia–Mediterraneo: un collegamento ferroviario quasi in piano sotto le Alpi tra Italia e Austria.",
                    "Oggi la ferrovia del Brennero sale ripida e tortuosa, i treni merci devono essere corti o spinti da più locomotive; così la maggior parte delle merci viaggia in camion sull'A22.",
                    "Due gallerie parallele a binario unico da Fortezza (Alto Adige) a Innsbruck, 55 km (64 con la circonvallazione di Innsbruck): la galleria ferroviaria più lunga del mondo. Sotto c'è un cunicolo che serve per lo scavo e lo scolo dell'acqua. A sud si collega al quadruplicamento Fortezza–Verona, in costruzione (galleria Gardena dal 2026).",
                    "⏱ Fortezza–Innsbruck da circa 80 a circa 25 minuti; Verona–Monaco circa 1 ora più veloce.\n📦 Merci su treno al Brennero quasi raddoppiate entro il 2040 secondo le stime: meno camion in autostrada.\n🌍 Meno inquinamento nelle valli dell'Adige e dell'Isarco.",
                    "Costo 11,7 miliardi · società BBT SE, Italia e Austria al 50% · cofinanziata dall'Unione europea",
            },
            {
                    "Lavori principali quasi finiti il 23 novembre 2026 · collaudo atteso in primavera 2027 · prime attività durante il 2027.",
                    "Restano alcune lavorazioni, le verifiche di agibilità e il collaudo. La piena apertura di tutto il complesso non è ancora fissata.",
                    "È la grande caserma austriaca dell'Ottocento oltre il ponte di Castelvecchio, chiusa da anni.",
                    "Restituire alla città un luogo enorme e centrale, con il suo parco.",
                    "Spazi per i musei, ambienti per le famiglie, attività culturali, laboratori e servizi pubblici.",
                    "👨‍👩‍👦 Un posto nuovo per le famiglie, al coperto.\n🌳 Si aggiunge al parco già aperto.",
                    "Due lotti principali, oltre 27 milioni di euro",
            },
            {
                    "Prima fase della conferenza di servizi chiusa a dicembre 2026 · nel 2027 la risposta dell'Hellas e l'eventuale pubblico interesse.",
                    "Non è l'anno del cantiere: si decide solo se il progetto può andare avanti.",
                    "L'idea è sostituire il Bentegodi con uno stadio nuovo nella stessa zona.",
                    "Il Bentegodi è vecchio, con la pista attorno al campo e costi alti.",
                    "Tocca all'Hellas rispondere alle richieste degli enti. Poi il Comune può dichiarare il pubblico interesse.",
                    "💛💙 Più vicini al campo e uno stadio vivo anche quando non si gioca.",
                    "Progetto ancora in valutazione",
            },
            {
                    "Inserito tra le opere comunali del 2027 · gara, inizio e fine lavori ancora da definire.",
                    "Per ora c'è il finanziamento, non il calendario.",
                    "È uno degli incroci più carichi della zona est, vicino alla stazione di Porta Vescovo.",
                    "Snellire il traffico in un punto dove passano auto, autobus e presto la filovia.",
                    "Sistemazione dell'intersezione. Durante il cantiere sono possibili deviazioni anche per gli autobus.",
                    "🚌 Passaggi più regolari per chi usa il bus.\n⚠️ Attenzione ai disagi quando aprirà il cantiere.",
                    "1,8 milioni di euro",
            },
    };

    private final int i;
    private View first;

    public BigWorkScreen(MainActivity a, int i) { super(a); this.i = i; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackground(Ui.page());
        LinearLayout main = Ui.col(a);
        root.addView(main);
        Object[] w = WORKS[i];
        String[] in = INFO[i];
        main.addView(header((String) w[0], "Grandi lavori · tempi, storia, come funzionerà e cosa cambia", Ui.ACCENT));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        main.addView(cols, Ui.weightV(1));

        // colonna 1: conto alla rovescia e tempi
        LinearLayout c1 = Ui.panel(a);
        cols.addView(c1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.8f));
        boolean dated = (Integer) w[2] > 0;
        Calendar t = Calendar.getInstance();
        if (dated) t.set((Integer) w[1], (Integer) w[2] - 1, (Integer) w[3], 23, 59);
        long days = (t.getTimeInMillis() - System.currentTimeMillis()) / 86_400_000L;
        c1.addView(Ui.light(a, !dated ? String.valueOf(w[1]) : days >= 0 ? String.valueOf(days) : "+" + (-days), 54, days < 0 ? Ui.RED : days < 120 ? Ui.ORANGE : Ui.ACCENT));
        c1.addView(Ui.bold(a, !dated ? "senza una data precisa" : days >= 0 ? "giorni alla scadenza annunciata" : "giorni oltre la scadenza", 13, Ui.TEXT));
        c1.addView(Ui.text(a, (String) w[4], 11, Ui.MUTED));
        c1.addView(SportViews.section(a, "📅 Quando"));
        c1.addView(Ui.text(a, in[0], 12, Ui.TEXT));
        c1.addView(SportViews.section(a, "⏳ Ritardi"));
        c1.addView(Ui.text(a, in[1], 12, Ui.TEXT));
        c1.addView(Ui.space(a, 1, 8));
        c1.addView(Ui.text(a, in[6], 10, Ui.FAINT));

        cols.addView(Ui.space(a, 10, 1));
        ScrollView s2 = new ScrollView(a);
        s2.setFocusable(false);
        LinearLayout c2 = Ui.col(a);
        s2.addView(c2);
        cols.addView(s2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        c2.addView(block("📜 La storia", in[2]));
        c2.addView(block("❓ Perché si fa", in[3]));
        c2.addView(block("⚙ Come funzionerà", in[4]));

        cols.addView(Ui.space(a, 10, 1));
        LinearLayout c3 = Ui.col(a);
        cols.addView(c3, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.9f));
        LinearLayout ben = block("✅ Vantaggi e tempo risparmiato", in[5]);
        ben.setBackground(Ui.round(0xFF16261C, dp(12)));
        c3.addView(ben);
        // gli altri lavori, per passare dall'uno all'altro
        c3.addView(SportViews.section(a, "Altri grandi lavori"));
        for (int k = 0; k < WORKS.length; k++) {
            if (k == i) continue;
            final int kk = k;
            TextView o = Ui.oneLine(Ui.bold(a, WORKS[k][0] + " ›", 12, Ui.ACCENT));
            o.setPadding(dp(6), dp(5), dp(6), dp(5));
            Ui.focusable(o, 8, Ui.BG);
            o.setOnClickListener(v -> a.open(new BigWorkScreen(a, kk)));
            c3.addView(o);
        }
        return root;
    }

    private LinearLayout block(String title, String body) {
        LinearLayout b = Ui.col(a);
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        Ui.focusable(b, 12, Ui.SURFACE);
        if (first == null) first = b;
        b.addView(Ui.bold(a, title, 14, Ui.TEXT));
        TextView tx = Ui.text(a, body, 12, Ui.MUTED);
        tx.setPadding(0, dp(4), 0, 0);
        b.addView(tx);
        LinearLayout.LayoutParams p = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, 0, dp(8));
        b.setLayoutParams(p);
        return b;
    }

    @Override public View firstFocus() { return first; }
}
