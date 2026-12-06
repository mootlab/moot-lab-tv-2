package lab.moot.tv;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Legge l'immagine di anteprima (og:image) di una pagina, come fanno le app di messaggistica. */
public final class Og {
    private Og() {}

    public interface Cb { void done(String url); }

    private static final Pattern P1 = Pattern.compile("<meta[^>]+property=[\"']og:image(?::url)?[\"'][^>]*content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern P2 = Pattern.compile("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]*property=[\"']og:image(?::url)?[\"']", Pattern.CASE_INSENSITIVE);

    public static void image(String pageUrl, Cb cb) {
        if (pageUrl == null || pageUrl.isEmpty()) { cb.done(null); return; }
        Net.POOL.execute(() -> {
            String html = Net.sync("og-" + pageUrl, pageUrl, null, 7L * 24 * 3600_000);
            String found = find(html);
            Net.MAIN.post(() -> cb.done(found));
        });
    }

    public static String find(String html) {
        if (html == null) return null;
        String head = html.length() > 200_000 ? html.substring(0, 200_000) : html;
        Matcher m = P1.matcher(head);
        if (m.find()) return m.group(1).replace("&amp;", "&");
        m = P2.matcher(head);
        if (m.find()) return m.group(1).replace("&amp;", "&");
        return null;
    }
}
