package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Truffe: le ultime segnalate, divise per tipo (Verona, telefono, SMS e WhatsApp, banca, online, porta a porta,
 * bollette e investimenti). Scritte grandi, come Verona Live, e accanto le regole per difendersi.
 */
public class ScamScreen extends Screen {

    // {etichetta, argomento del backend, colore, consigli}
    private static final Object[][] CATS = {
            {"📍 A Verona", "Truffe: Verona", 0xFFF59E0B,
                    "Le truffe più frequenti in città e in provincia: finti carabinieri, finti nipoti, falsi tecnici e furti con raggiro.\n\n"
                            + "• Nessun carabiniere, poliziotto, avvocato o impiegato del Comune chiede soldi o gioielli.\n"
                            + "• Non aprite agli sconosciuti: prima chiamate un familiare o il 112.\n"
                            + "• Non dite mai a nessuno dove tenete soldi e gioielli."},
            {"📞 Telefono", "Truffe: telefono", 0xFFEF4444,
                    "“Tuo nipote ha avuto un incidente”, “Sono il maresciallo”, “Serve una cauzione”.\n\n"
                            + "• Riagganciate subito, senza discutere.\n"
                            + "• Chiamate voi il familiare al suo numero di sempre.\n"
                            + "• In caso di dubbio chiamate il 112: le forze dell'ordine non chiedono mai soldi.\n"
                            + "• Non consegnate niente a chi viene a ritirare “per conto di”."},
            {"💬 SMS e WhatsApp", "Truffe: SMS e WhatsApp", 0xFF22C55E,
                    "“Ciao mamma, ho cambiato numero”, “Il tuo pacco è in giacenza”, “Multa da pagare”, “Conto bloccato”.\n\n"
                            + "• Non premete i link nei messaggi.\n"
                            + "• Se un figlio scrive da un numero nuovo, chiamatelo al numero vecchio.\n"
                            + "• Non girate mai a nessuno un codice arrivato per SMS."},
            {"🏦 Banca e carte", "Truffe: banca e carte", 0xFF3B82F6,
                    "Chiamano anche dal vero numero della banca (si chiama “spoofing”) e dicono di spostare i soldi su un “conto sicuro”.\n\n"
                            + "• La banca non chiede mai codici, PIN, password o bonifici al telefono.\n"
                            + "• Riagganciate e richiamate voi il numero sul retro della carta.\n"
                            + "• Carta persa o strana spesa? Bloccatela subito dall'app o dal numero verde."},
            {"🌐 Online", "Truffe: online", 0xFFA855F7,
                    "Email false di Poste, banca o corrieri, siti con prezzi troppo bassi, falsi annunci.\n\n"
                            + "• Controllate bene l'indirizzo del sito e del mittente.\n"
                            + "• Mai bonifici o ricariche a sconosciuti.\n"
                            + "• Se è troppo bello per essere vero, è una truffa."},
            {"🚪 Porta a porta", "Truffe: porta a porta", 0xFFF97316,
                    "Falsi tecnici di gas, acqua e luce, finti impiegati di Comune e INPS, finti carabinieri.\n\n"
                            + "• Le aziende avvisano prima e mostrano il tesserino: nel dubbio non aprite.\n"
                            + "• Chiamate voi il numero dell'azienda scritto sulla bolletta, non quello che vi danno loro.\n"
                            + "• Non fate entrare nessuno se siete soli in casa."},
            {"💶 Bollette e investimenti", "Truffe: bollette e investimenti", 0xFFEAB308,
                    "Telefonate per “risparmiare sulla bolletta” che fanno cambiare contratto, guadagni sicuri con trading e criptovalute.\n\n"
                            + "• Non dite “sì” e non date il codice della bolletta al telefono.\n"
                            + "• I guadagni garantiti non esistono.\n"
                            + "• Prima di firmare qualsiasi cosa, parlatene con Cri."},
    };

    private final TextView[] chips = new TextView[CATS.length];
    private final List<List<Rss.Item>> data = new ArrayList<>();
    private LinearLayout list, side;
    private int cat;

    public ScamScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🛡 Truffe", "Le ultime truffe segnalate, per tipo · come difendersi · aggiornate ogni ora", 0xFFF59E0B));
        LinearLayout bar = Ui.row(a);
        for (int i = 0; i < CATS.length; i++) {
            final int k = i;
            chips[i] = Ui.chip(a, (String) CATS[i][0], v -> { cat = k; render(); });
            chips[i].setTextSize(15);
            bar.addView(chips[i]);
            bar.addView(Ui.space(a, 8, 1));
            data.add(null);
        }
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setFocusable(false);
        hs.addView(bar);
        main.addView(hs);
        main.addView(Ui.space(a, 1, 10));

        LinearLayout cols = Ui.row(a);
        cols.setGravity(Gravity.TOP);
        list = Ui.col(a);
        side = Ui.col(a);
        ScrollView sl = new ScrollView(a);
        sl.setVerticalScrollBarEnabled(false);
        sl.setFocusable(false);
        sl.addView(list);
        ScrollView ss = new ScrollView(a);
        ss.setVerticalScrollBarEnabled(false);
        ss.setFocusable(false);
        ss.addView(side);
        cols.addView(sl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.75f));
        cols.addView(Ui.space(a, 14, 1));
        cols.addView(ss, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        main.addView(cols, Ui.weightV(1));

        for (int i = 0; i < CATS.length; i++) {
            final int k = i;
            Backend.api("/api/news?topic=" + Net.enc((String) CATS[i][1]), 30 * 60_000, (o, saved) -> {
                data.set(k, NewsScreen.fromJson(o));
                if (k == cat) { setUpdated(saved, o != null); render(); }
            });
        }
        render();
        return root;
    }

    @Override public View firstFocus() { return chips[cat]; }

    private void render() {
        int color = (Integer) CATS[cat][2];
        for (int i = 0; i < chips.length; i++) chips[i].setTextColor(i == cat ? (Integer) CATS[i][2] : Ui.TEXT);
        list.removeAllViews();
        List<Rss.Item> items = data.get(cat);
        if (items == null) list.addView(empty("Carico le ultime segnalazioni…"));
        else if (items.isEmpty()) list.addView(empty("Nessuna segnalazione recente di questo tipo. Bene così!"));
        else for (int i = 0; i < Math.min(items.size(), 25); i++) list.addView(row(items.get(i), color));

        side.removeAllViews();
        LinearLayout tips = Ui.panel(a);
        tips.addView(Ui.bold(a, "Come difendersi", 19, color));
        tips.addView(Ui.space(a, 1, 8));
        tips.addView(Ui.text(a, who((String) CATS[cat][3]), 16, Ui.TEXT));
        Ui.focusable(tips, 14, Ui.SURFACE);
        side.addView(tips);
        side.addView(Ui.space(a, 1, 12));
        LinearLayout sos = Ui.panel(a);
        sos.addView(Ui.bold(a, "🆘 Se vi succede", 19, Ui.RED));
        sos.addView(Ui.space(a, 1, 8));
        sos.addView(Ui.text(a, "• Chiamate subito il 112.\n• Bloccate carte e conto con il numero verde della banca.\n"
                + "• Fate denuncia ai Carabinieri o alla Polizia, anche online su commissariatodips.it (Polizia Postale).\n"
                + who("• Avvisate Cri: nessuna vergogna, capita a tutti."), 16, Ui.TEXT));
        Ui.focusable(sos, 14, Ui.SURFACE);
        side.addView(sos);
    }

    /** Nella versione dei genitori “Cri”, nella mia “un familiare”. */
    private static String who(String s) { return Config.GENITORI ? s : s.replace("Cri", "un familiare"); }

    private View row(Rss.Item it, int color) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.TOP);
        r.setPadding(dp(14), dp(12), dp(14), dp(12));
        Ui.focusable(r, 14, Ui.SURFACE);
        View bar = new View(a);
        bar.setBackgroundColor(color);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(5), ViewGroup.LayoutParams.MATCH_PARENT);
        bp.setMargins(0, 0, dp(12), 0);
        r.addView(bar, bp);
        LinearLayout t = Ui.col(a);
        t.addView(Ui.lines(Ui.bold(a, it.title, 18, Ui.TEXT), 3));
        if (!it.summary.isEmpty()) {
            TextView s = Ui.lines(Ui.text(a, it.summary, 15, Ui.MUTED), 2);
            s.setPadding(0, dp(4), 0, 0);
            t.addView(s);
        }
        TextView src = Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 13, color));
        src.setPadding(0, dp(5), 0, 0);
        t.addView(src);
        r.addView(t, Ui.weightW(1));
        r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        r.setLayoutParams(lp);
        return r;
    }
}
