package lab.moot.tv;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** App installate apribili dalla TV, con banner (formato TV) o icona. */
public final class Apps {
    private Apps() {}

    public static final class App {
        public String pkg, label;
        public Drawable banner, icon;
    }

    public static List<App> all(Context c) {
        PackageManager pm = c.getPackageManager();
        Map<String, App> map = new HashMap<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(cat);
            List<ResolveInfo> res = pm.queryIntentActivities(i, 0);
            for (ResolveInfo r : res) {
                String pkg = r.activityInfo.packageName;
                if (pkg.equals(c.getPackageName()) || map.containsKey(pkg)) continue;
                App a = new App();
                a.pkg = pkg;
                a.label = String.valueOf(r.loadLabel(pm));
                try { a.banner = pm.getApplicationBanner(pkg); } catch (Exception ignored) { }
                if (a.banner == null) {
                    try { a.banner = r.activityInfo.loadBanner(pm); } catch (Exception ignored) { }
                }
                try { a.icon = r.loadIcon(pm); } catch (Exception ignored) { }
                map.put(pkg, a);
            }
        }
        List<App> out = new ArrayList<>(map.values());
        Collections.sort(out, (x, y) -> x.label.compareToIgnoreCase(y.label));
        return out;
    }

    /** Preferiti salvati; al primo avvio li deduce dalle parole chiave di Config. */
    public static List<App> favorites(Context c, List<App> all) {
        List<String> saved = Prefs.favorites();
        List<App> out = new ArrayList<>();
        if (saved == null) {
            List<String> pkgs = new ArrayList<>();
            for (String kw : Config.FAVORITE_KEYWORDS) {
                for (App a : all) {
                    String l = a.label.toLowerCase(Locale.ROOT);
                    boolean match = false;
                    for (String k : kw.split("\\|")) if (l.contains(k)) { match = true; break; }
                    if (match && !pkgs.contains(a.pkg)) { pkgs.add(a.pkg); break; }
                }
            }
            Prefs.setFavorites(pkgs);
            saved = pkgs;
        }
        // una volta sola: Miglior Plus esce dai preferiti, entra TiviMate al suo posto
        if (!"1".equals(Prefs.str("favTivimate", ""))) {
            List<String> l = new ArrayList<>(saved);
            int pos = -1;
            for (int i = l.size() - 1; i >= 0; i--) {
                String lab = "";
                for (App a : all) if (a.pkg.equals(l.get(i))) lab = a.label.toLowerCase(Locale.ROOT);
                if (lab.contains("miglior") || l.get(i).toLowerCase(Locale.ROOT).contains("miglior")) { l.remove(i); pos = i; }
            }
            for (App a : all) if (a.label.toLowerCase(Locale.ROOT).contains("tivimate") && !l.contains(a.pkg)) { l.add(pos >= 0 ? Math.min(pos, l.size()) : l.size(), a.pkg); break; }
            Prefs.setFavorites(l);
            Prefs.put("favTivimate", "1");
            saved = l;
        }
        for (String p : saved) for (App a : all) if (a.pkg.equals(p)) { out.add(a); break; }
        return out;
    }
}
