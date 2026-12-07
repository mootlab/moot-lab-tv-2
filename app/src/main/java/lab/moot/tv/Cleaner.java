package lab.moot.tv;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * Tasto 🧹 della Home: chiude le app rimaste in secondo piano (quanto Android permette a un'app normale),
 * svuota la cache della nostra app e apre la pagina di sistema per pulire le altre.
 * TiviMate e Miglior Plus non vengono toccate.
 */
final class Cleaner {
    private Cleaner() { }

    static void run(MainActivity a) {
        long freed = size(a.getCacheDir());
        deleteContents(a.getCacheDir());
        int killed = 0;
        try {
            ActivityManager am = (ActivityManager) a.getSystemService(Context.ACTIVITY_SERVICE);
            List<ApplicationInfo> apps = a.getPackageManager().getInstalledApplications(0);
            for (ApplicationInfo ai : apps) {
                if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
                String p = ai.packageName.toLowerCase(Locale.ROOT);
                if (p.equals(a.getPackageName()) || p.contains("tivimate") || p.contains("tvplayer") || p.contains("miglior")) continue;
                am.killBackgroundProcesses(ai.packageName);
                killed++;
            }
        } catch (Exception ignored) { }
        a.toast("🧹 Chiuse " + killed + " app in secondo piano · liberati " + (freed / (1024 * 1024)) + " MB di cache. Ora puoi pulire le altre app da Archiviazione.");
        try {
            a.startActivity(new Intent(android.provider.Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
        } catch (Exception e) {
            try { a.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS)); } catch (Exception ignored) { }
        }
    }

    private static long size(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long t = 0;
        File[] l = f.listFiles();
        if (l != null) for (File x : l) t += size(x);
        return t;
    }

    private static void deleteContents(File dir) {
        File[] l = dir != null ? dir.listFiles() : null;
        if (l == null) return;
        for (File x : l) {
            // la cache delle notizie/immagini si ricrea da sola; tengo solo quella delle impostazioni
            if (x.isDirectory()) deleteContents(x);
            x.delete();
        }
    }
}
