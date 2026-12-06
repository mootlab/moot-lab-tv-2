package lab.moot.tv;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;

/**
 * "Home definitiva" senza PC: quando compare la Home di Google (all'accensione o col tasto Home del telecomando)
 * apre subito MOOT LAB. Riceve solo i cambi di finestra dei launcher di sistema (vedi res/xml/home_guard.xml),
 * non legge il contenuto dello schermo.
 */
public class HomeGuard extends AccessibilityService {

    private long last;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (!"1".equals(getSharedPreferences("mootlab", 0).getString("homeGuard", "1"))) return;
        CharSequence pkg = e.getPackageName();
        if (pkg == null || pkg.toString().equals(getPackageName())) return;
        long now = System.currentTimeMillis();
        if (now - last < 800) return;
        last = now;
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        i.putExtra("fromGuard", true);
        try { startActivity(i); } catch (Exception ignored) { }
    }

    @Override public void onInterrupt() { }

    /** true se il servizio è acceso nelle impostazioni Accessibilità. */
    public static boolean enabled(Context c) {
        String list = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (list == null) return false;
        String me = new ComponentName(c, HomeGuard.class).flattenToString();
        String shortName = c.getPackageName() + "/.HomeGuard";
        for (String s : list.split(":")) if (s.equalsIgnoreCase(me) || s.equalsIgnoreCase(shortName)) return true;
        return false;
    }
}
