package lab.moot.tv;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;

/** Base per ogni pagina: intestazione compatta, orologio, ciclo di aggiornamento. */
public abstract class Screen {
    protected final MainActivity a;
    protected View root;
    private TextView headerClock, headerStatus;

    protected Screen(MainActivity a) { this.a = a; }

    public final View view() {
        if (root == null) root = build();
        return root;
    }

    protected abstract View build();

    /** Chiamato quando la pagina diventa visibile. */
    public void onShow() { refresh(); }

    public void onHide() { }

    /** Chiamato ogni 30 secondi mentre la pagina è visibile. */
    private static long guestPollAt;

    public void tick() {
        if (headerClock != null) headerClock.setText(clock());
        // 👥 la modalità ospiti può arrivare da Telegram: la controllo ogni minuto, qualunque pagina sia aperta
        if (System.currentTimeMillis() - guestPollAt > 55_000) { guestPollAt = System.currentTimeMillis(); Privacy.poll(a); }
    }

    /** Ricarica dati (rispettando la cache). */
    public void refresh() { }

    public View firstFocus() { return null; }

    public boolean isHome() { return false; }

    protected Context ctx() { return a; }

    protected int dp(float v) { return Ui.dp(a, v); }

    /** Intestazione: titolo grande a sinistra, stato aggiornamento + orologio a destra. */
    protected LinearLayout header(String title, String subtitle, int accent) {
        LinearLayout h = Ui.row(a);
        View bar = new View(a);
        bar.setBackground(Ui.round(accent, dp(2)));
        h.addView(bar, new LinearLayout.LayoutParams(dp(4), dp(30)));
        h.addView(Ui.space(a, 10, 1));
        // titolo e sottotitolo sulla stessa riga: non ruba altezza alle pagine
        LinearLayout titles = Ui.row(a);
        titles.setGravity(Gravity.BOTTOM);
        titles.addView(Ui.oneLine(Ui.bold(a, title, 24, Ui.TEXT)));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = Ui.oneLine(Ui.text(a, subtitle, 12, Ui.MUTED));
            s.setPadding(dp(14), 0, 0, dp(4));
            titles.addView(s, Ui.weightW(1));
        }
        h.addView(titles, Ui.weightW(1));
        headerStatus = Ui.text(a, "", 11, Ui.FAINT);
        headerStatus.setGravity(Gravity.END);
        h.addView(headerStatus);
        h.addView(Ui.space(a, 16, 1));
        headerClock = Ui.light(a, clock(), 26, Ui.TEXT);
        h.addView(headerClock);
        h.setPadding(0, 0, 0, dp(10));
        return h;
    }

    protected void setUpdated(long savedAt, boolean ok) {
        if (headerStatus == null) return;
        if (savedAt <= 0) { headerStatus.setText(ok ? "" : "dati non disponibili"); return; }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(savedAt);
        headerStatus.setText(String.format(Locale.ROOT, "aggiornato %02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)));
        headerStatus.setTextColor(System.currentTimeMillis() - savedAt > 3 * 3600_000L ? Ui.ORANGE : Ui.FAINT);
    }

    public static String clock() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    protected TextView empty(String msg) {
        TextView t = Ui.text(a, msg, 13, Ui.MUTED);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(20), dp(8), dp(20));
        return t;
    }
}
