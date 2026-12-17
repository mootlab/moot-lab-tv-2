package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Un contenitore: riquadri grandi, emoji + nome + una riga che dice cosa c'è dentro. Niente rete: si apre subito. */
public class HubScreen extends Screen {
    private final Hubs.Hub hub;
    private View first;

    public HubScreen(MainActivity a, Hubs.Hub hub) { super(a); this.hub = hub; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        root.addView(main);
        main.addView(header(hub.emoji + "  " + hub.name, hub.desc, hub.color));
        ScrollView sv = new ScrollView(a);
        sv.setFocusable(false);
        sv.setClipToPadding(false);
        LinearLayout grid = Ui.col(a);
        grid.setPadding(0, dp(6), 0, dp(6));
        sv.addView(grid);
        main.addView(sv, Ui.weightV(1));
        // 👥 modalità ospiti: niente riquadri personali
        java.util.List<Hubs.Tile> tiles = new java.util.ArrayList<>();
        for (Hubs.Tile t : hub.tiles) if (!Privacy.hiddenTile(a, t)) tiles.add(t);
        int cols = tiles.size() <= 4 ? 2 : tiles.size() <= 6 ? 3 : 4;
        LinearLayout row = null;
        for (int i = 0; i < tiles.size(); i++) {
            if (i % cols == 0) { row = Ui.row(a); grid.addView(row); grid.addView(Ui.space(a, 1, 12)); }
            Hubs.Tile t = tiles.get(i);
            LinearLayout c = Ui.col(a);
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.setPadding(dp(18), dp(16), dp(18), dp(16));
            Ui.focusable(c, 16, Ui.SURFACE);
            TextView e = Ui.text(a, t.emoji, 34, Ui.TEXT);
            c.addView(e);
            c.addView(Ui.space(a, 1, 6));
            c.addView(Ui.oneLine(Ui.bold(a, t.name, 18, Ui.TEXT)));
            c.addView(Ui.lines(Ui.text(a, t.desc, 12, Ui.MUTED), 2));
            c.setOnClickListener(v -> a.open(t.open.make(a)));
            if (first == null) first = c;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(150), 1);
            lp.setMargins(dp(6), 0, dp(6), 0);
            row.addView(c, lp);
        }
        // riempio l'ultima riga così i riquadri hanno tutti la stessa larghezza
        int rest = tiles.size() % cols;
        if (rest != 0) for (int i = rest; i < cols; i++) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1));
        return root;
    }

    @Override public View firstFocus() { return first; }
    @Override public void refresh() { }
}
