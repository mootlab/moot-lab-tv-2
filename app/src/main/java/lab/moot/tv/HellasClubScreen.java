package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/** Scheda del club: stadio, abbonati, lo scudetto del 1985 col conto dell'anniversario e qualche curiosità. Sobria. */
public class HellasClubScreen extends Screen {

    private View first;

    public HellasClubScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Hellas Verona", "Il club · lo stadio · lo scudetto", Ui.ACCENT));
        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        LinearLayout l = Ui.col(a), m = Ui.col(a), r = Ui.col(a);

        // stadio
        l.addView(card("🏟 Stadio Marcantonio Bentegodi", "Piazzale Olimpia, Verona\nCapienza 39.211 posti · campo 105 × 68 m\nInaugurato nel 1963, rinnovato per i Mondiali di Italia '90.", true));
        l.addView(card("🎟 Abbonati", "2026/27 (Serie B): oltre 10.000 abbonati\nGli altri anni li aggiungo man mano che trovo i dati ufficiali.", false));
        l.addView(card("🏛 Il club", "Fondato nel 1903 come Associazione Calcio Hellas\nSoprannomi: Gialloblù, Mastini, Scaligeri, Butei\nProprietà: Presidio Investors · presidente Italo Zanzi", false));

        // scudetto
        Calendar now = Calendar.getInstance();
        Calendar ann = Calendar.getInstance();
        ann.set(now.get(Calendar.YEAR), Calendar.MAY, 12, 0, 0, 0);
        if (ann.before(now)) ann.add(Calendar.YEAR, 1);
        int years = ann.get(Calendar.YEAR) - 1985;
        long days = (ann.getTimeInMillis() - now.getTimeInMillis()) / 86_400_000L + 1;
        LinearLayout s = Ui.panel(a);
        s.addView(Ui.bold(a, "🏆 Scudetto 1984-85", 20, Ui.ACCENT));
        s.addView(Ui.space(a, 1, 6));
        s.addView(Ui.text(a, "Campioni d'Italia il 12 maggio 1985, con il pareggio 1-1 a Bergamo contro l'Atalanta.", 14, Ui.TEXT));
        s.addView(Ui.space(a, 1, 8));
        s.addView(Ui.bold(a, days <= 1 ? "Oggi sono " + years + " anni dallo scudetto! 💛💙" : "Tra " + days + " giorni: " + years + " anni dallo scudetto", 16, days <= 30 ? Ui.ACCENT : Ui.TEXT));
        s.addView(Ui.space(a, 1, 10));
        s.addView(Ui.text(a, "Allenatore: Osvaldo Bagnoli\nI protagonisti: Garella, Ferroni, Marangon, Tricella, Fontolan, Briegel, Fanna, Volpati, Di Gennaro, Galderisi, Elkjaer.", 12, Ui.MUTED));
        Ui.focusable(s, 14, Ui.SURFACE);
        m.addView(s);

        // curiosità
        r.addView(card("💡 Curiosità", "", false));
        String[] cur = {
                "Elkjaer segnò alla Juventus nell'ottobre 1984 dopo aver perso una scarpa durante l'azione: è il gol più ricordato di quella stagione.",
                "Fu il primo scudetto assegnato con il sorteggio integrale degli arbitri.",
                "Il Verona è l'unica squadra del Veneto ad aver vinto lo scudetto.",
                "Il derby di Verona con il Chievo in Serie A si è giocato per la prima volta nel 2001-02.",
        };
        for (String c : cur) {
            TextView t = Ui.text(a, "• " + c, 12, Ui.TEXT);
            t.setPadding(dp(4), dp(4), 0, dp(4));
            r.addView(t);
        }

        cols.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(m, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
        cols.addView(Ui.space(a, 12, 1));
        cols.addView(r, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        main.addView(cols, Ui.weightV(1));
        return root;
    }

    @Override public View firstFocus() { return first; }

    private View card(String title, String body, boolean firstOne) {
        LinearLayout c = Ui.col(a);
        c.setPadding(dp(12), dp(10), dp(12), dp(10));
        Ui.focusable(c, 12, Ui.SURFACE);
        c.addView(Ui.bold(a, title, 15, Ui.TEXT));
        if (!body.isEmpty()) { TextView t = Ui.text(a, body, 12, Ui.MUTED); t.setPadding(0, dp(4), 0, 0); c.addView(t); }
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        c.setLayoutParams(lp);
        if (firstOne || first == null) first = c;
        return c;
    }
}
