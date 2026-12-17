package lab.moot.tv;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * 🔍 Lettura in grande: qualsiasi riquadro con testo piccolo può aprirsi qui, scritto grande per il divano.
 * Ogni blocco è selezionabile, così si scorre con le frecce. Facoltativo un QR (es. il PDF di un atto).
 */
public class BigTextScreen extends Screen {

    private final String title, sub, qr;
    private final String[][] blocks; // {titolo (o null), testo}
    private View first;

    public BigTextScreen(MainActivity a, String title, String sub, String[][] blocks, String qr) {
        super(a);
        this.title = title; this.sub = sub; this.blocks = blocks; this.qr = qr;
    }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(title, sub, 0xFF4FD1C5));
        LinearLayout row = Ui.row(a);
        ScrollView sc = new ScrollView(a);
        LinearLayout b = Ui.col(a);
        sc.addView(b);
        row.addView(sc, Ui.weight(1));
        if (qr != null && !qr.isEmpty()) {
            LinearLayout side = Ui.col(a);
            side.setPadding(dp(16), 0, 0, 0);
            side.addView(Ui.bold(a, "📱 Apri sul telefono", 18, Ui.TEXT));
            ImageView q = new ImageView(a);
            try { q.setImageBitmap(Ui.qr(qr, dp(220))); } catch (Exception ignored) { }
            q.setBackgroundColor(0xFFFFFFFF);
            q.setPadding(dp(8), dp(8), dp(8), dp(8));
            side.addView(q, new LinearLayout.LayoutParams(dp(236), dp(236)));
            row.addView(side);
        }
        main.addView(row, Ui.weightV(1));
        for (String[] bl : blocks) {
            if (bl == null || bl.length < 2 || bl[1] == null || bl[1].trim().isEmpty()) continue;
            LinearLayout p = Ui.panel(a);
            Ui.focusable(p, 14, Ui.SURFACE);
            if (bl[0] != null && !bl[0].isEmpty()) p.addView(Ui.bold(a, bl[0], 22, 0xFF4FD1C5));
            p.addView(Ui.text(a, bl[1], 21, Ui.TEXT));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, 0, 0, dp(10));
            b.addView(p, lp);
            if (first == null) first = p;
        }
        return root;
    }

    @Override public View firstFocus() { return first; }
}
