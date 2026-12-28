package lab.moot.tv;

import java.util.ArrayList;
import java.util.List;

/**
 * Mappa dell'app: 9 contenitori, ognuno con le sue schede. Un posto solo da cambiare
 * per TV (home e contenitori). Regola: massimo 2 passaggi per arrivare a qualsiasi cosa.
 * La versione dei miei (Config.GENITORI) non vede le cose private.
 */
public final class Hubs {
    private Hubs() {}

    public interface Open { Screen make(MainActivity a); }

    public static final class Tile {
        public final String emoji, name, desc; public final Open open;
        Tile(String e, String n, String d, Open o) { emoji = e; name = n; desc = d; open = o; }
    }

    public static final class Hub {
        public final String id, emoji, name, desc; public final int color; public final List<Tile> tiles = new ArrayList<>();
        Hub(String id, String e, String n, String d, int c) { this.id = id; emoji = e; name = n; desc = d; color = c; }
        Hub t(String e, String n, String d, Open o) { tiles.add(new Tile(e, n, d, o)); return this; }
        Hub mine(String e, String n, String d, Open o) { if (!Config.GENITORI) tiles.add(new Tile(e, n, d, o)); return this; }
        Hub theirs(String e, String n, String d, Open o) { if (Config.GENITORI) tiles.add(new Tile(e, n, d, o)); return this; }
    }

    private static List<Hub> cache;

    public static List<Hub> all() {
        if (cache != null) return cache;
        boolean G = Config.GENITORI;
        List<Hub> l = new ArrayList<>();
        l.add(new Hub("verona", "📍", "Verona", "Strade, notizie, farmacie, aria", 0xFF2ECC71)
            .t("🚦", "Verona Live", "Strade chiuse, traffico e cosa succede adesso", TrafficScreen::new)
            .t("📰", "Notizie di Verona", "L'Arena e VeronaSera, le più recenti", a -> new TopicNewsScreen(a, "Arena e VeronaSera", "📰 Notizie di Verona · L'Arena e VeronaSera"))
            .t("💊", "Farmacie di turno", "Le più vicine aperte adesso", PharmacyScreen::new)
            .t("🌫", "Aria e smog", "Polveri sottili e blocchi del traffico", a -> new CityScreen(a, "smog"))
            .t("🌞", "Sole e pollini", "Graminacee, olivo, UV e allerte", SunPollenScreen::new)
            .t("🚧", "Lavori acqua, luce e gas", "Interruzioni e cantieri in città", UtilityWorksScreen::new));
        l.add(new Hub("famiglia", "👨‍👩‍👦", "Famiglia", G ? "Calendario, turni, scuola di Edo" : "Calendario e turni, scuola, salute di Giulia", 0xFFFF8FB1)
            .t("📅", "Calendario e turni", "Impegni, turni di tutti, festività", CalendarScreen::new)
            .t("🏫", "Scuola di Edo", "Mensa, chiusure e 📚 Impara", SchoolScreen::new)
            .t("📚", "Impara con Edo", "Bandiere, numeri, lettere, pianeti, tabelline", StudyScreen::new)
            .mine("💜", "Salute di Giulia", "Sonno, battito, passi e consigli", a -> new CoachHubScreen(a, "giulia"))
            .theirs("🏃", "Il mio sport", "Le mie camminate e uscite in bici", FamilySportScreen::new)
            .theirs("🗺", "Percorsi in bici", "Verona, Montorio e Lessinia, dal più facile", BikeRoutesScreen::new)
            .theirs("🧘", "Esercizi", "Respiro, stretching e yoga facile, un passo alla volta", a -> new ExercisesScreen(a, "")));
        if (G) l.add(new Hub("casa", "🏡", "Casa", "Prezzi di luce e gas, scadenze, garage", 0xFFF39C12)
            .t("💶", "Prezzi luce, gas e benzina", "Mercato dell'energia, carburanti vicini", PricesScreen::new)
            .t("💡", "Energia oggi", "Prezzo della luce ora per ora e del gas", EnergyScreen::new)
            .t("⏰", "Le nostre scadenze", "Assicurazione, bollo, revisione, visite", DeadlinesScreen::new)
            .t("🔧", "Il garage", "Qashqai: gomme, tagliando, lavori", VehicleScreen::new));
        if (!G) {
            l.add(new Hub("casa", "🏡", "Casa", "Casa nuova, dispositivi, bollette, scadenze", 0xFFF39C12)
                .t("🏡", "Casa nuova", "Trasloco, lavori, acquisti, garanzie", CasaNuovaScreen::new)
                .t("🏠", "Casa e dispositivi", "Termostato, prese, sensori", HouseScreen::new)
                .t("📹", "Telecamere", "Le cam di casa", CamerasScreen::new)
                .t("💡", "Luce, gas e acqua", "Consumi e bollette", EnergyScreen::new)
                .t("💶", "Prezzi e bollette", "Benzina, energia, carrello", PricesScreen::new)
                .t("⏰", "Scadenze", "Assicurazioni, bollo, revisioni", DeadlinesScreen::new)
                .t("🔧", "Il mio garage", "Mitsubishi, Fiesta e Beverly: gomme, tagliando, lavori", VehicleScreen::new));
            l.add(new Hub("lavoro", "🏥", "Lavoro", "AOUI Borgo Trento e come arrivarci", 0xFF4FD1C5)
                .t("🏥", "Lavoro AOUI", "Delibere, determine, notizie e contratto", AouiScreen::new)
                .t("📜", "Storico lavoro e pensione", "Anni lavorati, contributi e pensione (stima) · Cri e Giulia", CareerScreen::new)
                .mine("📲", "Studio palmare", "Il palmare del magazzino spiegato semplice: passi, parole, quiz", WorkStudyScreen::new)
                .t("🚌", "Andare al lavoro", "Bus, bici, a piedi, scooter e auto", a -> new CityScreen(a, "work")));
            l.add(new Hub("allenamento", "🏃", "Allenamento e salute", "Salute, corsa, bici, gare", 0xFFFF5A5A)
                .t("🧠", "Plancia", "Cosa faccio oggi e nei prossimi 7 giorni?", CoachHubScreen::new)
                .t("❤️", "Corpo e salute", "Come sto? Muscoli, sonno, HRV, stress", BodyScreen::new)
                .t("🏅", "Atleta", "Quanto valgo? Livello, forma, obiettivi", RunScreen::new)
                .t("🏃", "Attività", "Com'è andata? Le ultime uscite con i grafici", a -> new RunListScreen(a, "", ""))
                .mine("🧘", "Esercizi", "Respiro, stretching e yoga facile, con l'orologio", a -> new ExercisesScreen(a, "cri"))
                .mine("💜", "Giulia", "Come sta, idee leggere ed esercizi spiegati", a -> new CoachHubScreen(a, "giulia"))
                .t("🏁", "Gare", "Per cosa mi alleno? Le mie gare", RacesScreen::new)
                .t("🏔", "UTMB", "Classifiche, gare e video", UtmbScreen::new)
                .t("📁", "Documenti", "Certificato, tessera della società, abbonamenti", DocsScreen::new)
                .t("🗺", "Dove ho corso", "Mappa con i puntini delle uscite", RunMapScreen::new)
                .t("🌦", "Meteo per allenarsi", "Oggi e la settimana: ora migliore, vento, luce", SportMeteoScreen::new)
                .t("🚴", "Bici", "Uscite in bici e gravel", BikeScreen::new)
                .t("🚲", "Garage bici", "Canyon Grizzly: catena, gomme, lattice, pastiglie, km da Strava", GarageScreen::new));
        }
        l.add(new Hub("sport", "⚽", "Sport", "Hellas, live, risultati, motori, tennis", 0xFFFFD23F)
            .t("💛", "Hellas Verona", "Partite, classifica, notizie", HellasScreen::new)
            .t("🔴", "Live e risultati", "Partite adesso e risultati di ieri", LiveScreen::new)
            .t("🏆", "Tutto lo sport", "Campionati, classifiche, altri sport", SportScreen::new)
            .t("🏎", "Formula 1", "Gare, classifiche, orari", a -> new RacingScreen(a, "f1"))
            .t("🏍", "MotoGP", "Gare, classifiche, orari", a -> new RacingScreen(a, "motogp"))
            .t("🎾", "Tennis", "Tornei e classifica ATP", a -> new RacingScreen(a, "atp")));
        l.add(new Hub("mondo", "🌍", "Mondo e viaggi", G ? "Notizie, meteo, voli, webcam, soldi" : "Notizie, meteo, viaggi, voli, webcam", 0xFF60A5FA)
            .t("🔴", "Live", "Cosa succede nel mondo adesso, in italiano", a -> new TopicTabsScreen(a, "🔴 Live dal mondo", "Come un televideo: le ultime 24 ore, aggiornate ogni 5 minuti", 0xFFFF5D5D, new String[][]{
                    {"🌍 Mondo", "Mondo live", "ANSA, BBC, Al Jazeera, The Guardian, New York Times, France 24, Deutsche Welle e Sky News.\n\nLe notizie straniere sono tradotte in automatico: qualche parola può non essere perfetta."},
                    {"🇮🇹 Italia", "Italia", "Le ultime notizie dall'Italia."},
                    {"📍 Verona", "Verona", "Le ultime notizie da Verona e provincia."}}).live())
            .t("📰", "Notizie", "Italia e mondo, per argomento", NewsScreen::new)
            .t("🌤", "Meteo", "Verona e i prossimi giorni", WeatherScreen::new)
            .mine("🚗", "Viaggi in auto", "Toscana e Caorle: strada, traffico, orari", TripsScreen::new)
            .t("✈️", "Voli", "Aerei sopra di noi e voli seguiti", FlightsScreen::new)
            .t("🚆", "Treni", "Partenze e arrivi a Verona", TrainsScreen::new)
            .t("📷", "Webcam", "Montagne, mare e città in diretta", WebcamScreen::new)
            .t("🌋", "Terremoti", "Italia e mondo", QuakeScreen::new)
            .theirs("🛡", "Truffe", "Le truffe del momento e come difendersi", ScamScreen::new)
            .theirs("💶", "Prezzi", "Benzina, energia, carrello", PricesScreen::new)
            .theirs("📈", "Borsa", "Mercati e valute", MarketsScreen::new));
        l.add(new Hub("svago", "🎉", "Tempo libero", "Cucina, TV, film, foto, giochi", 0xFFC084FC)
            .t("🍽", "Cibo e negozi", "Pizzerie, cinese, locali, macellerie e supermercati con orari", PizzaScreen::new)
            .t("🍝", "Cucina", "Ricette e cosa c'è di stagione", KitchenScreen::new)
            .mine("🍷", "Cantina", "I miei vini e le annate", WineScreen::new)
            .theirs("🍷", "Vino", "Annate e notizie", WineScreen::new)
            .t("📺", "Stasera in TV", "Guida dei programmi", TvGuideScreen::new)
            .t("🍿", "Prossimamente", "Film e serie in uscita · 🔔", UpcomingScreen::new)
            .t("🎬", "Film e musica", "Uscite, classifiche, concerti", FunScreen::new)
            .mine("📸", "Fotografia", "La mia attrezzatura e i droni", PhotoScreen::new)
            .t("🧩", "Giochi", "Giochi da fare sulla TV", GamesScreen::new));
        if (!G) {
            l.add(new Hub("nerd", "🤓", "Nerd", "Gaming, sito, sicurezza, borsa", 0xFF818CF8)
                .t("🎉", "Novità di MOOT LAB", "Cosa è cambiato e dove lo trovi", ChangesScreen::new)
                .t("🎮", "Gaming", "Counter-Strike, GTA, Battlefield, Steam", GamingScreen::new)
                .t("🤓", "Nerd", "Tecnologia, speed test, Wi-Fi", NerdScreen::new)
                .t("🌲", "The Singletracks", "Il sito: visite, classifica, articoli", SiteScreen::new)
                .t("🏃", "Calendario gare", "Tutte le gare di trail · UTMB · Veneto · 📺 in diretta · Majors", TrailsScreen::new)
                .t("🔐", "Sicurezza online", "Attacchi, fughe di dati, consigli", CyberScreen::new)
                .t("🛡", "Truffe", "Le truffe del momento", ScamScreen::new)
                .t("📈", "Borsa e crypto", "Mercati, valute, crypto", MarketsScreen::new)
                .t("🚦", "Servizi down", "App e siti che non vanno, adesso", DownScreen::new));
        }
        cache = l;
        return l;
    }
}
