package lab.moot.tv;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

/**
 * 🔒 Tastierino grande per il PIN, da usare col telecomando.
 * - Con una pagina "target": PIN giusto → sblocca le sezioni private per 10 minuti e apre la pagina.
 * - Senza target (guestOff): PIN giusto → toglie la modalità ospiti.
 */
public class PinScreen extends Screen {

    private final Screen target;
    private final boolean guestOff;
    private final StringBuilder pin = new StringBuilder();
    private TextView dots, msg;
    private View first;
    private boolean busy;

    public PinScreen(MainActivity a, Screen target) { super(a); this.target = target; this.guestOff = false; }
    public PinScreen(MainActivity a, boolean guestOff) { super(a); this.target = null; this.guestOff = guestOff; }

    @Override
    protected View build() {
        FrameLayout root = Ui.safeRoot(a);
        root.setBackgroundColor(Ui.BG);
        LinearLayout main = Ui.col(a);
        main.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(main);
        main.addView(header(guestOff ? "👥 Togli modalità ospiti" : "🔒 Sezione privata", guestOff ? "Metti il PIN per tornare alla TV normale" : "Metti il PIN: sblocca le cose private per 10 minuti", 0xFF4FD1C5));
        dots = Ui.bold(a, "○ ○ ○ ○", 44, Ui.TEXT);
        dots.setGravity(Gravity.CENTER);
        main.addView(dots, new LinearLayout.LayoutParams(-1, -2));
        msg = Ui.text(a, "Usa le frecce e OK sui numeri", 16, Ui.MUTED);
        msg.setGravity(Gravity.CENTER);
        main.addView(msg, new LinearLayout.LayoutParams(-1, -2));
        main.addView(Ui.space(a, 1, 14));
        String[][] K = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"⌫", "0", "✕"}};
        for (String[] r : K) {
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER);
            for (String k : r) {
                TextView b = Ui.bold(a, k, 30, Ui.TEXT);
                b.setGravity(Gravity.CENTER);
                Ui.focusable(b, 16, Ui.SURFACE);
                b.setOnClickListener(v -> press(k));
                if (first == null && k.equals("1")) first = b;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(110), dp(72));
                lp.setMargins(dp(8), dp(6), dp(8), dp(6));
                row.addView(b, lp);
            }
            main.addView(row);
        }
        return root;
    }

    private void press(String k) {
        if (busy) return;
        if (k.equals("✕")) { a.back(); return; }
        if (k.equals("⌫")) { if (pin.length() > 0) pin.setLength(pin.length() - 1); }
        else if (pin.length() < 4) pin.append(k);
        paint();
        if (pin.length() == 4) check();
    }

    private void paint() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 4; i++) s.append(i > 0 ? " " : "").append(i < pin.length() ? "●" : "○");
        dots.setText(s.toString());
    }

    private void check() {
        busy = true;
        msg.setText("Controllo…");
        msg.setTextColor(Ui.MUTED);
        JSONObject b = new JSONObject();
        try {
            b.put("pin", pin.toString());
            if (guestOff) b.put("on", false);
        } catch (Exception ignored) { }
        Backend.post(guestOff ? "/api/guest" : "/api/pin", b, (o, s) -> {
            busy = false;
            boolean ok = o != null && o.optBoolean("ok");
            if (!ok) {
                pin.setLength(0);
                paint();
                msg.setText(o == null ? "Non riesco a controllare il PIN: rete assente?" : "❌ " + o.optString("msg", "PIN sbagliato"));
                msg.setTextColor(Ui.RED);
                return;
            }
            if (guestOff) {
                Privacy.setGuestLocal(false);
                Privacy.unlock();
                a.rebuildHome();
            } else {
                Privacy.unlock();
                a.replaceTop(target);
            }
        });
    }

    @Override public View firstFocus() { return first; }
}
