package lab.moot.tv;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Aggiornamento dalla TV: chiede al backend qual è l'ultima versione, scarica l'APK dal link privato
 * e lo installa con l'installatore di Android (che chiede conferma con un tasto).
 */
final class Updater {

    interface Progress { void step(String msg, int pct, boolean done, boolean ok); }

    private Updater() { }

    static int installed(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; }
    }

    /** Ultima versione sul server (0 se non si sa); salva anche in Prefs per il banner della Home. */
    static void check(Backend.JsonCb cb) {
        Backend.api("/api/version", 0, (o, s) -> {
            if (o != null) {
                Prefs.put("upd_code", String.valueOf(o.optInt("code")));
                Prefs.put("upd_notes", o.optString("notes"));
                Prefs.put("upd_at", String.valueOf(o.optLong("at")));
                Prefs.put("upd_checked", String.valueOf(System.currentTimeMillis()));
            }
            cb.done(o, s);
        });
    }

    static int latestKnown() { try { return Integer.parseInt(Prefs.str("upd_code", "0")); } catch (Exception e) { return 0; } }

    static boolean available(Context c) { return latestKnown() > installed(c); }

    /** Su Android 8+ l'app deve avere il permesso "installa app sconosciute" (si dà una volta sola). */
    static boolean canInstall(Context c) {
        return Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls();
    }

    static void askPermission(Context c) {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception e) {
            try { Intent i = new Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(i); } catch (Exception ignored) { }
        }
    }

    static void downloadAndInstall(Context c, Progress p) {
        Net.POOL.execute(() -> {
            PackageInstaller.Session session = null;
            try {
                String url = Config.WORKER_URL.replaceAll("/+$", "") + "/tv/" + Uri.encode(Config.WORKER_KEY) + ".apk";
                HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
                con.setConnectTimeout(15000);
                con.setReadTimeout(60000);
                if (con.getResponseCode() != 200) throw new Exception("il server risponde " + con.getResponseCode());
                long len = con.getContentLength();
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(c.getPackageName());
                if (len > 0) params.setSize(len);
                int id = pi.createSession(params);
                session = pi.openSession(id);
                long got = 0;
                int last = -1;
                try (InputStream in = con.getInputStream(); OutputStream out = session.openWrite("moot.apk", 0, len > 0 ? len : -1)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        got += n;
                        int pct = len > 0 ? (int) (got * 100 / len) : -1;
                        if (pct != last) { last = pct; final int fp = pct; final long g = got; Net.MAIN.post(() -> p.step("Scarico… " + (fp >= 0 ? fp + "%" : (g / 1048576) + " MB"), fp, false, true)); }
                    }
                    session.fsync(out);
                }
                if (got < 100_000) throw new Exception("file troppo piccolo");
                Intent cb = new Intent(c, InstallReceiver.class);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 33554432 /* FLAG_MUTABLE */ : 0);
                PendingIntent pend = PendingIntent.getBroadcast(c, id, cb, flags);
                session.commit(pend.getIntentSender());
                session.close();
                Net.MAIN.post(() -> p.step("Conferma con «Installa» sulla finestra di Android: l'app si riapre aggiornata.", 100, true, true));
            } catch (Exception e) {
                if (session != null) try { session.abandon(); } catch (Exception ignored) { }
                final String why = e.getMessage() == null ? e.toString() : e.getMessage();
                Net.MAIN.post(() -> p.step("Aggiornamento non riuscito: " + why, 0, true, false));
            }
        });
    }

    /** Risposta dell'installatore: se serve la conferma dell'utente apre la finestra di Android. */
    public static final class InstallReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) { confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); try { c.startActivity(confirm); } catch (Exception ignored) { } }
            } else if (st != PackageInstaller.STATUS_SUCCESS) {
                Prefs.init(c);
                Prefs.put("upd_error", String.valueOf(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)));
            }
        }
    }
}
