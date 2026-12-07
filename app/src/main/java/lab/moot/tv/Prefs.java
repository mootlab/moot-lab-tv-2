package lab.moot.tv;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Preferenze locali (app preferite, ecc.). */
public final class Prefs {
    private Prefs() {}
    private static SharedPreferences sp;

    public static void init(Context c) { sp = c.getSharedPreferences("mootlab", Context.MODE_PRIVATE); }

    public static List<String> favorites() {
        String s = sp.getString("favorites", null);
        if (s == null) return null;
        List<String> out = new ArrayList<>();
        for (String p : s.split(",")) if (!p.trim().isEmpty()) out.add(p.trim());
        return out;
    }

    public static void setFavorites(List<String> pkgs) {
        StringBuilder b = new StringBuilder();
        for (String p : pkgs) { if (b.length() > 0) b.append(','); b.append(p); }
        sp.edit().putString("favorites", b.toString()).apply();
    }

    public static void toggleFavorite(String pkg, List<String> current) {
        List<String> l = new ArrayList<>(current);
        if (l.contains(pkg)) l.remove(pkg); else l.add(pkg);
        setFavorites(l);
    }

    public static List<String> list(String... s) { return new ArrayList<>(Arrays.asList(s)); }

    public static String str(String k, String def) { return sp.getString(k, def); }
    public static boolean bool(String k, boolean def) { return sp == null ? def : sp.getBoolean(k, def); }
    public static void putBool(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
    public static void put(String k, String v) { sp.edit().putString(k, v).apply(); }
}
