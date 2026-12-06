package lab.moot.tv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

/**
 * All'accensione della chiavetta apre MOOT LAB (se "Avvio all'accensione" è attivo).
 * Da Android 10 serve anche il permesso "Mostra sopra altre app", altrimenti il sistema blocca l'apertura.
 */
public class BootReceiver extends BroadcastReceiver {

    public static final String KEY = "autostart";

    public static boolean enabled(Context c) {
        return "1".equals(c.getSharedPreferences("mootlab", 0).getString(KEY, "1"));
    }

    public static void set(Context c, boolean on) {
        c.getSharedPreferences("mootlab", 0).edit().putString(KEY, on ? "1" : "0").apply();
    }

    /** true se il sistema ci lascia aprire l'app da sola all'avvio. */
    public static boolean canStart(Context c) {
        return Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        String act = i.getAction();
        if (act == null || !enabled(c)) return;
        if (!Intent.ACTION_BOOT_COMPLETED.equals(act) && !"android.intent.action.QUICKBOOT_POWERON".equals(act)
                && !"android.intent.action.LOCKED_BOOT_COMPLETED".equals(act)) return;
        Intent start = new Intent(c, MainActivity.class);
        start.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try { c.startActivity(start); } catch (Exception ignored) { }
    }
}
