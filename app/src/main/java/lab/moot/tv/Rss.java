package lab.moot.tv;

import android.text.Html;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lettore RSS/Atom tollerante (Google News, ANSA, WordPress, Meteoalarm). */
public final class Rss {
    private Rss() {}

    public static final class Item {
        public String title = "", link = "", source = "", summary = "", image = "";
        public long time;
    }

    private static final Pattern IMG = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    public static List<Item> parse(String xml, String defaultSource) {
        List<Item> out = new ArrayList<>();
        if (xml == null) return out;
        try {
            XmlPullParser p = Xml.newPullParser();
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            p.setInput(new StringReader(xml));
            Item cur = null;
            String tag = null;
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev == XmlPullParser.START_TAG) {
                    tag = p.getName().toLowerCase(Locale.ROOT);
                    if (tag.equals("item") || tag.equals("entry")) {
                        cur = new Item();
                        cur.source = defaultSource;
                    } else if (cur != null) {
                        if (tag.equals("link") && p.getAttributeValue(null, "href") != null && cur.link.isEmpty()) {
                            cur.link = p.getAttributeValue(null, "href");
                        } else if ((tag.equals("enclosure") || tag.equals("media:content") || tag.equals("media:thumbnail")) && cur.image.isEmpty()) {
                            String u = p.getAttributeValue(null, "url");
                            String type = p.getAttributeValue(null, "type");
                            if (u != null && (type == null || type.startsWith("image"))) cur.image = u;
                        }
                    }
                } else if (ev == XmlPullParser.TEXT && cur != null && tag != null) {
                    String t = p.getText();
                    if (t == null) continue;
                    switch (tag) {
                        case "title": cur.title += t; break;
                        case "link": if (cur.link.isEmpty() || cur.link.trim().isEmpty()) cur.link = t.trim(); break;
                        case "source": cur.source = t.trim(); break;
                        case "description": case "summary": case "content:encoded": case "content":
                            if (cur.summary.length() < 4000) cur.summary += t; break;
                        case "pubdate": case "updated": case "published": case "dc:date":
                            if (cur.time == 0) cur.time = date(t.trim()); break;
                        default: break;
                    }
                } else if (ev == XmlPullParser.END_TAG) {
                    String n = p.getName().toLowerCase(Locale.ROOT);
                    if ((n.equals("item") || n.equals("entry")) && cur != null) {
                        finish(cur);
                        if (!cur.title.isEmpty()) out.add(cur);
                        cur = null;
                    }
                    tag = null;
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    private static void finish(Item it) {
        if (it.image.isEmpty()) {
            Matcher m = IMG.matcher(it.summary);
            if (m.find()) it.image = m.group(1);
        }
        it.title = clean(it.title);
        it.summary = clean(it.summary);
        // Google News: "Titolo - Fonte"
        if (it.link.contains("news.google.") ) {
            int i = it.title.lastIndexOf(" - ");
            if (i > 20) {
                if (it.source == null || it.source.isEmpty()) it.source = it.title.substring(i + 3);
                it.title = it.title.substring(0, i);
            }
            // il riassunto di Google News ripete solo il titolo: inutile
            if (it.summary.startsWith(it.title.substring(0, Math.min(25, it.title.length())))) it.summary = "";
        }
    }

    @SuppressWarnings("deprecation")
    public static String clean(String s) {
        if (s == null) return "";
        String t = s.replaceAll("(?s)<script.*?</script>", " ").replaceAll("(?s)<style.*?</style>", " ");
        t = Html.fromHtml(t).toString();
        t = t.replace('￼', ' ').replaceAll("\\s+", " ").trim();
        return t;
    }

    private static final String[] FORMATS = {
            "EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz", "EEE, d MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mmXXX"
    };

    public static long date(String s) {
        for (String f : FORMATS) {
            try {
                SimpleDateFormat df = new SimpleDateFormat(f, Locale.ENGLISH);
                if (f.endsWith("'Z'")) df.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                Date d = df.parse(s);
                if (d != null) return d.getTime();
            } catch (Exception ignored) { }
        }
        return 0;
    }

    /** Unisce più feed, elimina doppioni (titoli quasi uguali) e ordina dal più recente. */
    public static List<Item> merge(List<List<Item>> lists, int max) {
        List<Item> all = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (List<Item> l : lists) {
            for (Item i : l) {
                String key = i.title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9àèéìòù]", "");
                if (key.length() > 40) key = key.substring(0, 40);
                if (seen.add(key)) all.add(i);
            }
        }
        Collections.sort(all, (a, b) -> Long.compare(b.time, a.time));
        return all.size() > max ? new ArrayList<>(all.subList(0, max)) : all;
    }

    public static String ago(long t) {
        if (t <= 0) return "";
        long m = (System.currentTimeMillis() - t) / 60000;
        if (m < 1) return "ora";
        if (m < 60) return m + " min fa";
        long h = m / 60;
        if (h < 24) return h + " h fa";
        long d = h / 24;
        if (d == 1) return "ieri";
        return d + " giorni fa";
    }

    public static String googleNews(String query) {
        return "https://news.google.com/rss/search?q=" + Net.enc(query) + "&hl=it&gl=IT&ceid=IT:it";
    }
}
