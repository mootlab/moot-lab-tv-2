package lab.moot.tv;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Elenco webcam. Due tipi:
 *  - JPG: immagine diretta pubblicata dal gestore (si aggiorna da sola, nessun sito intorno);
 *  - SKYLINE: anteprima live presa dalla pagina ufficiale SkylineWebcams; OK apre il loro player video.
 * Il flusso video Skyline è protetto da codici temporanei: non viene estratto (si romperebbe e viola i termini).
 */
public final class Cams {
    private Cams() {}

    public static final int JPG = 0, SKYLINE = 1;

    public static final class Cam {
        public final String name, area, url, credit; public final int type;
        Cam(int type, String name, String area, String url, String credit) { this.type = type; this.name = name; this.area = area; this.url = url; this.credit = credit; }
    }

    private static final String SKY = "https://www.skylinewebcams.com/it/webcam/italia/veneto/verona/";
    private static final String W = "https://www.skylinewebcams.com/it/webcam/";

    public static final Cam[] ALL = {
            new Cam(SKYLINE, "Arena di Verona", "Verona", SKY + "arena-di-verona.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Piazza Bra", "Verona", SKY + "verona.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Piazza Erbe", "Verona", SKY + "piazza-erbe.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Piazza dei Signori", "Verona", SKY + "piazza-dei-signori.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Ponte di Castelvecchio", "Verona", SKY + "ponte-castelvecchio.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Caorle · spiaggia", "Caorle", W + "italia/veneto/venezia/pra-delle-torri.html", "SkylineWebcams"),
            new Cam(JPG, "Rifugio Fraccaroli 1", "Carega", "https://fraccaroli.venetorifugi.it/webcam01/image.jpg", "venetorifugi.it"),
            new Cam(JPG, "Rifugio Fraccaroli 2", "Carega", "https://fraccaroli.venetorifugi.it/webcam02/image.jpg", "venetorifugi.it"),
            new Cam(JPG, "Cima Telegrafo", "Monte Baldo", "https://stazioni.meteoproject.it/webcam/rifugiotelegrafo/puntatelegrafo.jpg", "MeteoProject / CAI Verona"),
            new Cam(SKYLINE, "Bosco Chiesanuova", "Lessinia", SKY + "bosco-chiesanuova.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Malga San Giorgio", "Lessinia", SKY + "malga-san-giorgio.html", "SkylineWebcams"),
            new Cam(JPG, "Passo Fittanze", "Lessinia", "https://www.ampex.tn.it/meteofittanze/webcam.jpg", "AMPEX"),
            new Cam(JPG, "Bardolino", "Lago di Garda", "https://www.foto-webcam.eu/webcam/bardolino/current/720.jpg", "foto-webcam.eu"),
            new Cam(SKYLINE, "Lungolago Cisano", "Lago di Garda", SKY + "lungolago-cisano-bardolino.html", "SkylineWebcams"),
            new Cam(JPG, "Malcesine · Val di Sogno", "Lago di Garda", "https://www.foto-webcam.eu/webcam/malcesine/current/720.jpg", "foto-webcam.eu"),
            new Cam(SKYLINE, "Malcesine", "Lago di Garda", SKY + "lago-di-garda-malcesine.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Times Square", "New York", W + "united-states/new-york/new-york/times-square.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Incrocio di Shibuya", "Tokyo", W + "japan/kanto/tokyo/tokyo-shibuya.html", "SkylineWebcams"),
            new Cam(SKYLINE, "Kuredu Island", "Maldive", W + "maldives/lhaviyani-atoll/kurendhoo/maldives-kuredu.html", "SkylineWebcams"),
            new Cam(SKYLINE, "West Bay", "Bahamas", W + "bahamas/grand-bahama/west-bay/west-bay.html", "SkylineWebcams"),
    };

    public interface UrlCb { void done(String imageUrl); }

    private static final Pattern ID = Pattern.compile("cdn\\.skylinewebcams\\.com/(?:social|_)(\\d+)\\.jpg");

    /** URL dell'immagine da mostrare: diretta per i JPG, anteprima live per Skyline (pagina riletta ogni ora). */
    public static void imageUrl(Cam c, UrlCb cb) {
        if (c.type == JPG) { cb.done(c.url); return; }
        Net.POOL.execute(() -> {
            String html = Net.sync("cam-" + c.url, c.url, null, 3600_000L);
            String out = null;
            if (html != null) {
                Matcher m = ID.matcher(html);
                if (m.find()) out = "https://cdn.skylinewebcams.com/live" + m.group(1) + ".jpg";
                else out = Og.find(html);
            }
            final String f = out;
            Net.MAIN.post(() -> cb.done(f));
        });
    }
}
