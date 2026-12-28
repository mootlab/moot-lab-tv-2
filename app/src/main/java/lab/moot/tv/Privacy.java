package lab.moot.tv;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 🔒 PIN e 👥 modalità ospiti.
 * - Sezioni private (stipendio, pensione, casa nuova, bollette, salute, documenti, lavoro AOUI): chiedono il PIN,
 *   che le sblocca tutte per 10 minuti. Il PIN lo verifica il Worker (qui non c'è).
 * - Modalità ospiti: nasconde tutto ciò che è personale. Si accende dal tasto 👥 in Home (senza PIN) o da Telegram;
 *   si spegne dal tasto con il PIN o da Telegram. Lo stato vive nel Worker, la TV lo controlla ogni minuto.
 */
public final class Privacy {
    private Privacy() { }

    /** Chiedono il PIN (e in modalità ospiti spariscono). */
    private static final Set<String> PIN = new HashSet<>(Arrays.asList(
            "SalaryScreen", "GrowthScreen", "CareerScreen", "ContractScreen", "AouiScreen", "CasaNuovaScreen", "EnergyScreen", "HealthScreen", "CoachScreen", "BodyScreen", "CoachHubScreen", "TrendScreen", "DocsScreen"));

    /** In modalità ospiti spariscono anche queste (cose nostre, ma senza PIN nell'uso normale). */
    private static final Set<String> GUEST = new HashSet<>(Arrays.asList(
            "DeadlinesScreen", "WorkStudyScreen", "VehicleScreen", "EvScreen", "SchoolScreen", "StudyScreen",
            "TrainScreen", "RunScreen", "RunDetailScreen", "RunMapScreen", "ActsScreen", "RunListScreen", "ExercisesScreen", "ExercisePlayScreen", "RunOpenScreen", "BikeScreen", "GarageScreen", "RacesScreen", "UtmbMeScreen",
            "UtmbScreen", "GearScreen", "FamilySportScreen", "HouseScreen", "CamerasScreen", "CamEditScreen", "TripsScreen", "WineScreen", "WineDetailScreen",
            "VisitorsScreen", "SeoScreen", "SiteControlScreen", "SiteScreen", "WpScreen", "SettingsScreen", "SportMeteoScreen", "ChangesScreen", "DiagScreen", "PhotoScreen"));

    private static long unlockedUntil;

    public static boolean guest() { return Prefs.bool("guest", false); }

    static void setGuestLocal(boolean on) { Prefs.putBool("guest", on); ignoreUntil = System.currentTimeMillis() + 30_000; }
    private static long ignoreUntil;

    public static boolean unlocked() { return System.currentTimeMillis() < unlockedUntil; }
    public static void unlock() { unlockedUntil = System.currentTimeMillis() + 10 * 60_000L; }
    public static void lock() { unlockedUntil = 0; }

    public static boolean needsPin(Screen s) { return !Config.GENITORI && s != null && PIN.contains(s.getClass().getSimpleName()); }

    /** In modalità ospiti questa pagina non si apre (e il suo riquadro non si vede). */
    public static boolean hidden(Screen s) {
        if (Config.GENITORI || s == null || !guest()) return false;
        String n = s.getClass().getSimpleName();
        return PIN.contains(n) || GUEST.contains(n);
    }

    /** Il tile di un hub è nascosto? (creo la pagina senza costruirla: il costruttore non fa lavoro) */
    public static boolean hiddenTile(MainActivity a, Hubs.Tile t) {
        if (!guest()) return false;
        if (t.name.toLowerCase().contains("lavoro")) return true; // "Andare al lavoro": tragitto personale
        try { return hidden(t.open.make(a)); } catch (Exception e) { return false; }
    }

    /** Chiede lo stato al Worker; se cambia, torno alla Home e la ricostruisco. */
    public static void poll(MainActivity a) {
        if (Config.GENITORI) return;
        Backend.api("/api/guest", 0, (o, saved) -> {
            if (o == null || !o.has("on") || System.currentTimeMillis() < ignoreUntil) return;
            boolean on = o.optBoolean("on");
            if (on != guest()) {
                Prefs.putBool("guest", on);
                if (on) lock();
                a.rebuildHome();
            }
        });
    }

    /** 👥 dal tasto della Home: accendo subito (senza PIN). */
    public static void guestOn(MainActivity a) {
        setGuestLocal(true);
        lock();
        a.rebuildHome();
        try { Backend.post("/api/guest", new JSONObject().put("on", true), (o, s) -> { }); } catch (Exception ignored) { }
    }
}
