package lab.moot.tv;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Diagnostica: quali fonti rispondono e come (utile se una pagina resta vuota). */
public class DiagScreen extends Screen {
    private LinearLayout list;

    public DiagScreen(MainActivity a) { super(a); }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header("Diagnostica", "Stato delle connessioni di questa TV", Ui.FAINT));
        list = Ui.panel(a);
        main.addView(list, Ui.weightV(1));
        return root;
    }

    @Override
    public void onShow() { render(); }

    @Override public void tick() { super.tick(); render(); }

    private void render() {
        list.removeAllViews();
        list.addView(Ui.bold(a, "Versione " + BuildInfo.version(a), 14, Ui.TEXT));
        list.addView(Ui.text(a, Backend.configured() ? "Backend: " + Config.WORKER_URL : "Backend: non configurato", 12, Backend.configured() ? Ui.GREEN : Ui.ORANGE));
        list.addView(Ui.space(a, 1, 8));
        List<String> keys = new ArrayList<>(Net.DIAG.keySet());
        Collections.sort(keys);
        if (keys.isEmpty()) list.addView(Ui.text(a, "Apri qualche pagina (Hellas, Sport, Notizie) e torna qui.", 12, Ui.MUTED));
        for (String k : keys) {
            String v = Net.DIAG.get(k);
            LinearLayout r = Ui.row(a);
            r.addView(Ui.oneLine(Ui.text(a, k, 12, Ui.TEXT)), new LinearLayout.LayoutParams(Ui.dp(a, 300), LinearLayout.LayoutParams.WRAP_CONTENT));
            r.addView(Ui.oneLine(Ui.text(a, v, 12, v != null && v.startsWith("OK") ? Ui.GREEN : Ui.ORANGE)), Ui.weight(1));
            r.setPadding(0, Ui.dp(a, 3), 0, Ui.dp(a, 3));
            list.addView(r);
        }
    }
}
