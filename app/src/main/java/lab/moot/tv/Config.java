package lab.moot.tv;

/**
 * Tutte le impostazioni personali in un unico posto.
 * Per cambiare qualcosa basta modificare questo file su GitHub: la build parte da sola.
 */
public final class Config {
    private Config() {}

    // ---- Identità ----
    public static final String OWNER_NAME = "Cri";              // nome mostrato nella sezione Corsa (metti nome e cognome)
    public static final String APP_NAME = "MOOT LAB";

    // ---- Posizione (casa / percorso scooter verso Borgo Trento) ----
    public static final double LAT = 45.440;
    public static final double LON = 11.010;
    public static final String CITY = "Verona";

    // ---- Orari scooter (lunedì-venerdì) ----
    public static final int GO_FROM = 7 * 60;        // 07:00
    public static final int GO_TO = 8 * 60;          // 08:00
    public static final int BACK_FROM = 15 * 60 + 30;// 15:30
    public static final int BACK_TO = 16 * 60 + 30;  // 16:30
    public static final boolean WORK_ON_WEEKEND = false;

    // ---- Backend Cloudflare Worker (statistiche sito, uptime 24/7, Strava, avvisi meteo) ----
    // Lascia vuoto finché il Worker non è pubblicato: l'app funziona lo stesso con i controlli locali.
    public static final String WORKER_URL = "";      // es. "https://mootlab.tuonome.workers.dev"
    public static final String WORKER_KEY = "";      // la stessa chiave impostata come secret APP_KEY nel Worker

    // ---- The Singletracks ----
    public static final String SITE_URL = "https://thesingletracks.com/";
    public static final String SITE_FEED = "https://thesingletracks.com/feed/";
    public static final String SITE_NAME = "The Singletracks";

    // ---- Crypto (facoltativo: chiave Demo gratuita CoinGecko, header x-cg-demo-api-key) ----
    public static final String COINGECKO_DEMO_KEY = "";

    // ---- Hellas ----
    public static final String TEAM_MATCH = "verona";            // testo cercato nel nome squadra ESPN
    public static final String[] TEAM_LEAGUES = {"ita.2", "ita.1"}; // prima Serie B, poi Serie A

    // ---- App preferite: parole chiave cercate nel nome delle app installate (in quest'ordine) ----
    public static final String[] FAVORITE_KEYWORDS = {
            "netflix", "prime video", "youtube", "disney", "dazn", "migliorplus|miglior", "spotify"
    };
}
