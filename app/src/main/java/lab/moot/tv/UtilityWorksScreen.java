package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Lavori e interruzioni di acqua, luce e gas (Acque Veronesi, Megareti, AGSM AIM), ordinati dal più vicino a casa
 * (CAP 37132, San Michele Extra) al più lontano, in base ai quartieri e ai paesi nominati nella notizia.
 */
public class UtilityWorksScreen extends Screen {

    // {nome in minuscolo, km da casa (circa)}
    private static final Object[][] PLACES = {
            {"san michele", 0.5}, {"porto san pancrazio", 1.5}, {"madonna di campagna", 1.5}, {"san felice extra", 2.0}, {"san martino buon albergo", 3.0},
            {"borgo venezia", 3.0}, {"montorio", 3.5}, {"mizzole", 4.5}, {"marzana", 5.0}, {"poiano", 5.0}, {"veronetta", 4.5}, {"santa toscana", 4.0},
            {"lavagno", 6.0}, {"san giovanni lupatoto", 7.0}, {"zai", 7.0}, {"borgo roma", 7.0}, {"centro storico", 5.5}, {"cittadella", 6.0},
            {"valdonega", 6.0}, {"ponte crencano", 7.0}, {"borgo trento", 6.5}, {"avesa", 7.5}, {"quinzano", 8.0}, {"parona", 9.0}, {"chievo", 9.0},
            {"golosine", 8.0}, {"santa lucia", 8.5}, {"borgo milano", 8.0}, {"stadio", 8.0}, {"san massimo", 9.5}, {"caldiero", 9.0}, {"zevio", 11.0},
            {"belfiore", 13.0}, {"san bonifacio", 19.0}, {"grezzana", 10.0}, {"buttapietra", 14.0}, {"castel d'azzano", 14.0}, {"villafranca", 18.0},
            {"bussolengo", 16.0}, {"pescantina", 15.0}, {"negrar", 14.0}, {"sona", 17.0}, {"isola della scala", 21.0}, {"legnago", 40.0},
            {"verona", 5.0},
    };

    private LinearLayout list;
    private View first;

    public UtilityWorksScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("🚧 Lavori su acqua, luce e gas", "Acque Veronesi · Megareti · AGSM AIM · dal più vicino a casa (37132) al più lontano", 0xFF38BDF8));
        list = Ui.col(a);
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFocusable(false);
        sv.addView(list);
        main.addView(sv, Ui.weightV(1));
        list.addView(empty("Carico lavori e interruzioni…"));
        Backend.api("/api/news?topic=" + Net.enc("Lavori: acqua luce gas"), 30 * 60_000, (o, s) -> { setUpdated(s, o != null); render(NewsScreen.fromJson(o)); });
        return root;
    }

    @Override public View firstFocus() { return first; }

    private static double distance(Rss.Item it) {
        String t = (it.title + " " + it.summary).toLowerCase(Locale.ITALY);
        double best = 99;
        for (Object[] p : PLACES) if (t.contains((String) p[0])) best = Math.min(best, (Double) p[1]);
        return best;
    }

    private void render(List<Rss.Item> items) {
        list.removeAllViews();
        first = null;
        if (items.isEmpty()) { list.addView(empty("✅ Nessun lavoro o interruzione segnalata in questi giorni.")); return; }
        List<Object[]> sorted = new ArrayList<>();
        for (Rss.Item it : items) sorted.add(new Object[]{distance(it), it});
        Collections.sort(sorted, (x, y) -> Double.compare((Double) x[0], (Double) y[0]));
        for (Object[] x : sorted) {
            double d = (Double) x[0];
            Rss.Item it = (Rss.Item) x[1];
            String t = it.title.toLowerCase(Locale.ITALY);
            String who = t.contains("acque veronesi") || t.contains("acqua") ? "💧" : t.contains("gas") ? "🔥" : t.contains("megareti") || t.contains("energia") || t.contains("luce") || t.contains("blackout") ? "⚡" : "🚧";
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(14), dp(10), dp(14), dp(10));
            Ui.focusable(r, 14, d <= 3 ? 0xFF2A2610 : Ui.SURFACE);
            if (first == null) first = r;
            LinearLayout dc = Ui.col(a);
            dc.setGravity(Gravity.CENTER_HORIZONTAL);
            dc.addView(Ui.text(a, who, 22, Ui.TEXT));
            dc.addView(Ui.bold(a, d >= 99 ? "?" : d < 1 ? "qui" : String.format(Locale.ITALY, "%.0f km", d), 12, d <= 3 ? Ui.ACCENT : Ui.MUTED));
            r.addView(dc, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout c = Ui.col(a);
            c.addView(Ui.lines(Ui.bold(a, it.title, 16, Ui.TEXT), 2));
            if (!it.summary.isEmpty()) c.addView(Ui.lines(Ui.text(a, it.summary, 13, Ui.MUTED), 2));
            c.addView(Ui.oneLine(Ui.text(a, Ui.or(it.source, "") + " · " + Rss.ago(it.time), 11, 0xFF38BDF8)));
            r.addView(c, Ui.weightW(1));
            r.setOnClickListener(v -> a.open(new ArticleScreen(a, it)));
            LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(8));
            list.addView(r, lp);
        }
        list.addView(Ui.text(a, "Distanze indicative dal quartiere nominato nella notizia. Avvisi ufficiali: siti di Acque Veronesi e Megareti.", 10, Ui.FAINT));
    }
}
