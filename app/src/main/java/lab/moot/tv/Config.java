package lab.moot.tv;

/**
 * Tutte le impostazioni personali in un unico posto.
 * Per cambiare qualcosa basta modificare questo file su GitHub: la build parte da sola.
 */
public final class Config {
    private Config() {}

    // ---- Versione: "casa" (la nostra) o "genitori" (mamma e papà) ----
    public static final boolean GENITORI = "genitori".equals(BuildConfig.EDITION);

    // ---- Identità ----
    public static final String OWNER_NAME = GENITORI ? "Papà" : "Cri";              // nome mostrato nella sezione Corsa (metti nome e cognome)
    public static final String APP_NAME = "MOOT LAB";

    // ---- Posizione (casa / percorso scooter verso Borgo Trento) ----
    public static final double LAT = GENITORI ? 45.44 : 45.43;    // genitori: CAP 37131 (Borgo Venezia) · noi: CAP 37132
    public static final double LON = GENITORI ? 11.02 : 11.04;
    /** Dove guardi quando sei davanti alla TV (gradi di bussola): da noi la TV è sulla parete est, quindi 90. Genitori: nord in alto. */
    public static final double TV_FACING = GENITORI ? 0 : 90;
    public static final String CITY = GENITORI ? "Verona 37131" : "Verona 37132";

    // ---- Tragitto casa-lavoro (lunedì-venerdì): noi in scooter, la mamma in bici verso Borgo Venezia (~2 km) ----
    public static final String RIDE_NAME = GENITORI ? "Bici mamma" : "Scooter";
    public static final int GO_FROM = GENITORI ? 5 * 60 + 45 : 7 * 60;          // mamma 05:45–06:30 · noi 07:00–08:00
    public static final int GO_TO = GENITORI ? 6 * 60 + 30 : 8 * 60;
    public static final int BACK_FROM = GENITORI ? 15 * 60 : 15 * 60 + 30;     // mamma 15:00–16:00 · noi 15:30–16:30
    public static final int BACK_TO = GENITORI ? 16 * 60 : 16 * 60 + 30;
    public static final boolean WORK_ON_WEEKEND = false;

    // ---- Backend Cloudflare Worker (statistiche sito, uptime 24/7, Strava, avvisi meteo) ----
    // Riempiti automaticamente da GitHub Actions (secret APP_KEY + indirizzo del Worker pubblicato).
    // Se sono vuoti l'app funziona lo stesso con i controlli locali.
    public static final String WORKER_URL = BuildConfig.WORKER_URL;
    public static final String WORKER_KEY = BuildConfig.WORKER_KEY;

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
            "netflix", "prime video", "youtube", "disney", "dazn", "tivimate", "spotify"
    };
}
