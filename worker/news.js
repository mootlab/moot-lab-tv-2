// MOOT LAB News: web app per iPhone (si installa sulla schermata Home) con le stesse fonti della TV.
const g = (q) => "https://news.google.com/rss/search?q=" + encodeURIComponent(q) + "&hl=it&gl=IT&ceid=IT:it";

const b = (q) => "bing:" + q;
export const TOPICS = [
  { name: "Verona", color: "#ffd23f", vr: true, feeds: [b("Verona"), b("Verona cronaca"), b("Verona comune"), g("site:larena.it when:2d"), g("site:veronasera.it when:2d"), g("(site:daily.verona.network OR site:telenuovo.it OR site:veronaoggi.it OR site:verona-in.it) when:3d"), g("Verona (comune OR Tommasi OR traffico OR cantiere OR filobus OR quartiere) when:3d"), "https://www.ansa.it/veneto/notizie/veneto_rss.xml"] },
  { name: "Hellas", color: "#4f8bff", feeds: ["https://www.hellas1903.it/feed/", "https://www.calciohellas.it/feed/", g("Hellas Verona when:7d"), g("Verona (site:hellaslive.it OR site:hellasverona.it OR site:sport.sky.it) when:14d")] },
  { name: "Sport", color: "#fc4c02", feeds: [b("Hellas Verona"), b("Serie A"), b("calcio mercato"), b("Formula 1"), b("MotoGP"), b("Sinner tennis"), b("ciclismo"), b("Nazionale italiana"), b("basket Serie A"), b("volley")] },
  { name: "Cucina", color: "#e67e22", feeds: [b("ricette"), b("ricetta facile"), b("ricette di stagione"), b("cucina italiana"), b("piatti tipici veronesi"), b("dolci ricetta"), b("ristoranti Verona"), b("chef stellati")] },
  { name: "Lavoro AOUI", color: "#4fd1c5", pin: 3, need: "work", noCrime: true, feeds: [b("AOUI Verona"), b("ospedale Borgo Trento Verona"), b("Azienda ospedaliera universitaria Verona"), b("contratto sanità rinnovo"), b("CCNL comparto sanità"), b("sciopero sanità"), b("Ulss 9 Scaligera"), g('("AOUI Verona" OR "Azienda ospedaliera universitaria integrata" OR "ospedale Borgo Trento" OR "Polo Confortini") when:21d'), g('("comparto sanità" OR "CCNL sanità" OR "contratto sanità") (rinnovo OR firma OR aumenti OR arretrati OR Aran OR trattativa) when:30d'), g('("operatore tecnico" OR "operatori tecnici" OR magazziniere OR "personale tecnico") (sanità OR ospedale OR Ulss OR AOUI) when:60d')] },
  { name: "Trail & run", color: "#fc4c02", feeds: ["https://thesingletracks.com/feed/", b("trail running"), b("ultra trail"), b("UTMB"), b("skyrunning"), b("corsa in montagna"), b("maratona Verona"), b("trail Lessinia"), b("mezza maratona"), g('(UTMB OR "UTMB World Series" OR ITRA OR "Western States" OR Lavaredo OR "Tor des Geants") when:7d')] },
  { name: "Gravel & bici", color: "#9be15d", feeds: [b("gravel bike"), b("bici gravel"), b("gravel race"), b("Unbound Gravel"), b("UCI Gravel"), b("rulli smart trainer"), b("Zwift allenamento"), b("ciclismo amatoriale"), b("cicloturismo Veneto"), g('(gravel OR "bici gravel" OR "gravel bike") when:7d'), g('("rulli" OR "smart trainer" OR Zwift) bici when:14d')] },
  { name: "Tech", color: "#22d3ee", it: true, feeds: [b("NVIDIA"), b("schede video"), b("processori AMD Intel"), b("schede madri"), b("PC gaming"), b("cybersecurity"), b("attacco informatico"), b("antivirus"), b("ransomware"), b("Windows aggiornamento"), b("iPhone"), b("DJI drone"), b("nuova scheda video"), b("nuovo processore"), b("RTX GeForce"), b("Radeon"), b("vulnerabilità sicurezza"), "https://www.hwupgrade.it/rss_hwup.xml", "https://www.tomshw.it/feed/", "https://www.ansa.it/sito/notizie/tecnologia/tecnologia_rss.xml"] },
  { name: "Libri", color: "#c084fc", it: true, need: "books", feeds: ["https://www.illibraio.it/feed/", b("libri in uscita"), b("classifica libri più venduti"), b("romanzo in libreria"), b("nuovo libro"), b("Premio Strega"), b("libreria Verona"), b("presentazione libro Verona"), b("libro montagna"), b("libro corsa running"), g("(libro OR romanzo OR libreria OR scrittore OR scrittrice) Verona when:21d"), g("(\"libri più venduti\" OR \"classifica dei libri\" OR \"in libreria\") when:7d")] },
  { name: "Fake news", color: "#f43f5e", tr: true, feeds: ["https://www.bufale.net/feed/", "https://www.butac.it/feed/", "https://facta.news/feed/", b("bufala smentita"), b("fake news fact checking"), b("notizia falsa"), g("(bufala OR \"fact checking\" OR \"notizia falsa\") when:7d")] },
  { name: "Cinema & serie", color: "#e50914", rw: true, feeds: [b("film al cinema questa settimana"), b("box office Italia"), b("uscite cinema"), b("Netflix uscite"), b("Prime Video novità"), b("Disney+ novità"), b("Apple TV+ novità"), b("NOW Sky serie"), b("serie tv più viste"), g("(Netflix OR \"Prime Video\" OR \"Disney+\" OR NOW OR \"Apple TV\") (uscite OR novità OR arriva OR debutta) when:7d"), g("(\"al cinema\" OR \"box office\") when:7d")] },
  { name: "Foto: corpi macchina", color: "#38bdf8", tr: true, hidden: true, feeds: [b("Sony Alpha nuova fotocamera"), b("Sony A7 V"), b("nuova mirrorless"), b("Canon EOS R nuova"), b("Nikon Z nuova"), b("Fujifilm X nuova"), "https://www.sonyalpharumors.com/feed/", g("(\"new camera\" OR mirrorless) (Sony OR Canon OR Nikon OR Fujifilm OR Panasonic OR Leica) announced when:14d")] },
  { name: "Foto: obiettivi", color: "#38bdf8", tr: true, hidden: true, feeds: [b("nuovo obiettivo Sony FE"), b("obiettivo mirrorless"), b("Sigma obiettivo"), b("Tamron obiettivo"), b("Viltrox obiettivo"), g("(lens OR obiettivo) (\"Sony FE\" OR \"E-mount\" OR Sigma OR Tamron OR Viltrox) when:14d")] },
  { name: "Foto: rumors", color: "#38bdf8", tr: true, hidden: true, feeds: ["https://www.sonyalpharumors.com/feed/", "https://www.canonrumors.com/feed/", "https://nikonrumors.com/feed/", "https://www.fujirumors.com/feed/", "https://www.43rumors.com/feed/"] },
  { name: "Foto: news", color: "#38bdf8", tr: true, hidden: true, feeds: [g("site:juzaphoto.com when:30d"), b("fotografia novità"), b("aggiornamento firmware fotocamera"), b("prova fotocamera"), "https://petapixel.com/feed/", "https://www.dpreview.com/feeds/news.xml"] },
  { name: "Hellas: storia ed eventi", color: "#4f8bff", hidden: true, feeds: [g("\"Hellas Verona\" (anniversario OR ricorrenza OR festa OR mostra OR libro OR \"scudetto 1985\" OR leggenda OR ex) when:90d"), g("(\"Osvaldo Bagnoli\" OR Elkjaer OR Briegel OR \"Brigate Gialloblù\" OR \"scudetto del Verona\") when:90d"), b("Hellas Verona anniversario"), b("Hellas Verona libro")] },
  { name: "Serie C", color: "#0ea5e9", hidden: true, it: true, feeds: ["https://www.tuttoc.com/rss/", g("\"Serie C\" when:3d"), g("(\"Virtus Verona\" OR \"Legnago\") calcio when:14d"), b("Serie C"), b("Virtus Verona"), b("Legnago Salus")] },
  { name: "Cyber: Italia", color: "#ef4444", hidden: true, it: true, feeds: ["https://www.redhotcyber.com/feed/", "https://www.cybersecurity360.it/feed/", g("(site:csirt.gov.it OR site:acn.gov.it OR site:commissariatodips.it) when:14d"), g("(CSIRT OR \"Agenzia per la cybersicurezza\" OR \"Polizia Postale\") (allerta OR avviso OR vulnerabilità OR attacco) when:7d"), g("(\"attacco informatico\" OR ransomware OR \"data breach\" OR CSIRT OR ACN) when:7d"), b("attacco informatico")] },
  { name: "Cyber: mondo", color: "#a855f7", hidden: true, tr: true, rw: true, feeds: ["https://www.bleepingcomputer.com/feed/", "https://feeds.feedburner.com/TheHackersNews", "https://krebsonsecurity.com/feed/"] },
  { name: "Sky Wifi: guasti", color: "#0ea5e9", hidden: true, it: true, feeds: [g("\"Sky Wifi\" (down OR guasto OR disservizio OR problemi OR \"non funziona\") when:14d"), g("(\"Open Fiber\" OR FiberCop) guasto Verona when:30d"), b("Sky Wifi guasto")] },
  { name: "Bici: gravel", color: "#84cc16", hidden: true, tr: true, hq: true, need: "gravel", avoid: "rally|wrc|automobil|\\bauto\\b|motocross|moto gp|motogp|enduro moto|pilota|formula 1|\\bf1\\b|camion|driveway|walkway|paver|quarry|gravel pit|gravel road crash|truck", feeds: ["https://bikepacking.com/feed/", "https://www.gravelcyclist.com/feed/", "https://www.bikeradar.com/feed", g("(\"gravel bike\" OR \"gravel race\" OR \"Unbound Gravel\" OR \"UCI Gravel\") when:14d"), g("(gravel OR \"bici gravel\") when:7d"), g("(site:bikeitalia.it OR site:cyclinside.it OR site:bicitv.it OR site:mtb-mag.com) gravel when:30d"), b("bici gravel")] },
  { name: "Bici: percorsi ed eventi", color: "#84cc16", hidden: true, tr: true, hq: true, need: "ride", avoid: "\\bmoto\\b|fotovoltaic|palasport|\\bcsi\\b|automobil", feeds: [g("(gravel OR cicloturismo) (percorso OR itinerario OR anello OR \"granfondo gravel\" OR evento) Italia when:30d"), g("(Veneto OR Lessinia OR Garda OR Valpolicella) (gravel OR ciclabile OR cicloturismo) when:60d"), b("percorsi gravel Italia"), b("eventi gravel 2027")] },
  { name: "Bici: Canyon", color: "#94a3b8", hidden: true, tr: true, rw: true, hq: true, need: "canyon", avoid: "grand canyon|avvocat|lawyer|attorney|killed|crash", feeds: [g("(\"Canyon Bicycles\" OR \"Canyon Grizl\" OR \"Canyon Grail\" OR \"Canyon bikes\") when:30d"), g("Canyon (recall OR richiamo) bici when:180d"), b("Canyon Grizl"), b("Canyon bike recall")] },
  { name: "Bici: Zwift e rulli", color: "#f97316", hidden: true, tr: true, rw: true, hq: true, need: "rollers", avoid: "lego|scarpe|stivali|shoes|boots|leopardstown", feeds: [g("Zwift when:14d"), g("(\"smart trainer\" OR \"rulli bici\" OR MyWhoosh OR Wahoo KICKR) when:30d"), b("Zwift aggiornamento"), b("rulli interattivi bici")] },
  { name: "Foto: droni e FPV", color: "#38bdf8", hidden: true, tr: true, rw: true, need: "drone", feeds: ["https://dronedj.com/feed/", "https://dronexl.co/feed/", g("(DJI OR FPV) (drone OR Mini OR Air OR Mavic OR Avata OR Neo OR Flip OR Matrice) when:10d"), g("(DJI OR drone OR FPV) (leak OR leaked OR rumor OR rumors OR \"coming soon\") when:30d"), b("DJI nuovo drone"), b("drone FPV novità")] },
  { name: "Foto: action cam", color: "#f59e0b", hidden: true, tr: true, rw: true, need: "action", feeds: [g("(GoPro OR Insta360 OR \"Osmo Action\" OR \"Osmo 360\" OR \"Osmo Pocket\" OR \"action cam\") when:10d"), g("(GoPro OR Insta360 OR \"DJI Osmo\") (leak OR leaked OR rumor OR rumors) when:30d"), b("GoPro novità"), b("Insta360 nuova"), b("action cam nuova")] },
  { name: "Lavori: acqua luce gas", color: "#38bdf8", hidden: true, it: true, need: "works", feeds: [g("(\"Acque Veronesi\" OR Megareti OR \"AGSM AIM\" OR AGSM) (lavori OR interruzione OR \"sospensione\" OR guasto OR cantiere) when:30d"), g("Verona (\"interruzione acqua\" OR \"senza acqua\" OR \"interruzione gas\" OR \"interruzione energia\" OR \"blackout\") when:30d"), b("Acque Veronesi interruzione"), b("Megareti lavori Verona"), b("AGSM AIM lavori Verona")] },
  { name: "Allerta: alluvioni e fiumi", color: "#0ea5e9", hidden: true, it: true, need: "flood", noCrime: true, feeds: [g("(alluvione OR esondazione OR esondato OR \"piena del\" OR \"allerta rossa\" OR \"allerta arancione\") (fiume OR torrente OR Adige OR Po OR mareggiata) when:7d"), g("(Adige OR Brenta OR Piave OR Bacchiglione) (piena OR esondazione OR \"livello\" OR allerta) when:14d"), g("(mareggiata OR \"acqua alta\" OR \"onda anomala\") when:7d"), b("allerta meteo protezione civile fiumi"), b("esondazione fiume Italia")] },
  { name: "Allerta: tsunami e inondazioni nel mondo", color: "#38bdf8", hidden: true, tr: true, rw: true, need: "flood", feeds: [g("(tsunami OR flood OR flooding OR \"storm surge\" OR cyclone OR typhoon OR hurricane) (warning OR deaths OR evacuated) when:7d"), g("(tsunami OR alluvione OR inondazioni OR tifone OR uragano OR ciclone) when:7d")] },
  { name: "Concorrenza: Italia", color: "#22c55e", hidden: true, it: true, noCrime: true, feeds: [g("(site:spiritotrail.it OR site:mountainblog.it OR site:runningpassion.it OR site:sportoutdoor24.it OR site:podisti.net) when:4d"), g("(site:correre.it OR site:runnersworld.com/it OR site:montagna.tv OR site:mtb-mag.com OR site:skyrunning.it) when:4d"), g("(trail OR ultratrail OR skyrace OR \"corsa in montagna\") (gara OR risultati OR vince OR record) when:2d")] },
  { name: "Concorrenza: estero", color: "#0ea5e9", hidden: true, tr: true, rw: true, noCrime: true, feeds: ["https://www.irunfar.com/feed", g("(site:trailrunnermag.com OR site:irunfar.com OR site:ultrarunning.com OR site:runnersworld.com/trail-running) when:4d"), g("(site:outsideonline.com/running OR site:distances.plus OR site:trailrunningmag.co.uk OR site:u-trail.com OR site:lepape-info.com) when:4d"), g("(\"trail running\" OR ultramarathon OR UTMB OR skyrunning) when:2d")] },
  { name: "Cucina: GialloZafferano", color: "#f59e0b", hidden: true, it: true, feeds: [g("site:giallozafferano.it when:14d"), g("\"Giallo Zafferano\" OR GialloZafferano when:7d")] },
  { name: "Cucina: Gambero Rosso", color: "#dc2626", hidden: true, it: true, feeds: ["https://www.gamberorosso.it/feed/", g("site:gamberorosso.it when:7d")] },
  { name: "Cucina: riviste e spunti", color: "#e67e22", hidden: true, it: true, feeds: [g("(site:lacucinaitaliana.it OR site:cucchiaio.it OR site:dissapore.com OR site:agrodolce.it OR site:scattidigusto.it) when:5d"), g("(site:cookist.it OR site:identitagolose.it OR site:fattoincasadabenedetta.it OR site:misya.info) when:7d")] },
  { name: "Truffe: Verona", color: "#f59e0b", hidden: true, it: true, need: "scamVr", feeds: [g("truffa Verona when:60d"), g("(truffa OR truffe OR truffatori OR raggiro) site:larena.it when:60d"), g("(truffa OR truffe OR truffatori OR raggiro) site:veronasera.it when:60d"), g("(truffa OR truffe OR raggiro) site:veronaoggi.it when:60d"), g("\"finto carabiniere\" Verona when:90d"), b("truffa Verona"), b("truffe anziani Verona"), b("truffa provincia di Verona")] },
  { name: "Truffe: telefono", color: "#ef4444", hidden: true, it: true, need: "scam", feeds: [g("(\"finto carabiniere\" OR \"finto nipote\" OR \"finto avvocato\" OR \"truffa telefonica\") when:30d"), b("truffa telefonica anziani"), b("finto carabiniere truffa")] },
  { name: "Truffe: SMS e WhatsApp", color: "#22c55e", hidden: true, it: true, need: "scam", feeds: [g("(smishing OR \"truffa sms\" OR \"truffa whatsapp\" OR \"ciao mamma\") when:30d"), b("truffa sms"), b("truffa whatsapp")] },
  { name: "Truffe: banca e carte", color: "#3b82f6", hidden: true, it: true, need: "scam", feeds: [g("(\"finto operatore\" banca OR vishing OR spoofing OR \"conto svuotato\" OR \"truffa bancaria\") when:30d"), b("truffa finto operatore banca"), b("spoofing truffa conto")] },
  { name: "Truffe: online", color: "#a855f7", hidden: true, it: true, need: "scam", feeds: [g("(phishing OR \"truffa online\" OR \"falso sito\" OR \"pacco in giacenza\") when:30d"), b("truffa online phishing"), b("polizia postale truffa")] },
  { name: "Truffe: porta a porta", color: "#f97316", hidden: true, it: true, need: "scam", feeds: [g("(\"falso tecnico\" OR \"finti tecnici\" OR \"truffa porta a porta\" OR \"finto addetto\") when:30d"), b("falsi tecnici truffa anziani")] },
  { name: "Truffe: bollette e investimenti", color: "#eab308", hidden: true, it: true, need: "scam", feeds: [g("(\"truffa bollette\" OR \"falso operatore luce gas\" OR \"truffa trading\" OR \"truffa investimenti\" OR \"truffa crypto\") when:30d"), b("truffa trading online"), b("truffa bollette luce gas")] },
  { name: "Foto: eventi", color: "#38bdf8", tr: true, hidden: true, need: "photoEvents", feeds: [b("mostra fotografica Verona"), b("concorso fotografico"), b("festival fotografia"), b("mostra fotografia"), b("Photo Show Milano"), g("(\"mostra fotografica\" OR \"festival della fotografia\" OR \"concorso fotografico\") when:30d")] },
  { name: "Fotografia", color: "#38bdf8", it: true, feeds: [b("Sony Alpha fotocamera"), b("Sony A7"), b("fotocamera mirrorless"), b("nuovo obiettivo mirrorless"), b("Canon EOS R"), b("Nikon Z"), b("Fujifilm X"), b("Panasonic Lumix"), b("fotografia novità"), b("DJI fotocamera"), g("site:juzaphoto.com when:30d"), g("(mirrorless OR fotocamera OR obiettivo) (Sony OR Canon OR Nikon OR Fujifilm OR Panasonic OR Leica) when:7d")] },
  { name: "Vino", color: "#c0392b", it: true, feeds: ["https://www.gamberorosso.it/notizie/vino/feed/", b("vino annata"), b("vendemmia"), b("Brunello di Montalcino"), b("Amarone Valpolicella"), b("Ripasso Valpolicella"), b("Sassicaia"), b("Barolo"), b("vini aste"), b("Vinitaly"), g("(vino OR vini) (annata OR vendemmia OR aste OR investimento) when:7d")] },
  { name: "Crypto & borsa", color: "#2ecc71", it: true, feeds: [b("bitcoin prezzo oggi"), b("criptovalute notizie"), b("ethereum oggi"), b("Borsa Milano oggi"), b("Piazza Affari chiusura"), b("Wall Street oggi"), b("spread BTP"), b("mercati finanziari oggi"), g("(bitcoin OR criptovalute OR \"Piazza Affari\" OR \"Borsa di Milano\" OR \"Wall Street\") when:2d")] },
  { name: "Montagna", color: "#2ecc71", pin: 3, feeds: [b("Lessinia"), b("Monte Baldo"), b("Trentino montagna"), b("Dolomiti"), b("soccorso alpino Veneto"), b("montagna.tv"), b("Chamonix Monte Bianco"), b("Cervinia"), b("Everest"), b("K2 alpinismo"), b("alpinismo"), b("valanghe"), b("rifugi montagna"), "https://www.montagna.tv/feed/"] },
  { name: "Eventi & bimbi", color: "#ff7ab6", local: true, need: "events", boost: /gardaland|movieland|canevaworld|parco natura viva|parco|zoo|fattoria|bambin|famigli|laborator|sport|piscina|pattin|flover|luna park|giostr/, feeds: [b("eventi bambini Verona"), b("Gardaland"), b("Flover Bussolengo"), b("Parco Natura Viva"), b("sagra Verona"), b("festa Lessinia"), b("mercatini Natale Verona"), b("presepi Verona"), b("Borgo Venezia festa"), b("Santa Croce Verona festa"), b("San Michele Extra festa"), b("Corti Venete"), b("sport bambini Verona"), b("laboratori bambini Verona"), b("teatro bambini Verona"), b("Verona weekend cosa fare"), g('(bambini OR famiglie OR sagra OR festa OR mercatini OR laboratori OR spettacolo) (Verona OR Lessinia OR Valpolicella OR Garda OR Bussolengo OR Pastrengo) when:14d')] },
  { name: "Verona strade", color: "#f87171", hidden: true, it: true, feeds: [g('Verona ("strade chiuse" OR "chiusura strade" OR "chiusa al traffico" OR "senso unico" OR "divieto di transito" OR deviazioni OR "modifiche alla viabilità") when:3d'), g('Verona (maratona OR "corsa podistica" OR "gara ciclistica" OR manifestazione OR corteo OR fiera OR "Verona Marathon" OR Fieracavalli OR Vinitaly) viabilità when:4d'), b("Verona viabilità strade chiuse")] },
  { name: "Viaggio Toscana", color: "#fb923c", hidden: true, it: true, feeds: [g('(incidente OR coda OR code OR chiusura OR chiuso OR rallentamenti OR cantiere) (A22 OR "Autobrennero" OR "A1 Milano-Napoli" OR "Variante di Valico" OR "direttissima" OR A11 OR "Firenze-Mare" OR "Chiesina Uzzanese" OR Montecatini) when:1d')] },
  { name: "Viaggio Caorle", color: "#38bdf8", hidden: true, it: true, feeds: [g('(incidente OR coda OR code OR chiusura OR chiuso OR rallentamenti OR cantiere) (A4 OR "Venezia-Trieste" OR "passante di Mestre" OR "San Stino di Livenza" OR Caorle) when:1d')] },
  { name: "Santa Giuliana", color: "#c084fc", hidden: true, it: true, feeds: [g('"Santa Giuliana" (Verona OR ospedale OR "casa di cura") when:30d'), b("ospedale Santa Giuliana Verona")] },
  { name: "Arena e VeronaSera", color: "#ffd23f", hidden: true, it: true, feeds: [g("site:larena.it when:1d"), g("site:veronasera.it when:1d"), "https://www.veronasera.it/rss"] },
  { name: "Scuola", color: "#f6ad55", hidden: true, it: true, feeds: [g('scuola (Verona OR Veneto) (sciopero OR mensa OR allarme OR bomba OR evacuata OR chiusa OR fondi OR PNRR OR sicurezza) when:14d'), g('("scuola dell\'infanzia" OR "scuole dell\'infanzia" OR nidi) (Verona OR Veneto) when:30d'), g('scuola (sciopero OR "allarme bomba" OR "mensa scolastica" OR "fondi" OR "Valditara" OR "ministero dell\'istruzione") when:7d'), g('"mense scolastiche" OR "mensa scolastica" (Veneto OR Verona OR richiamo OR intossicazione) when:30d'), b("scuola Verona notizie"), b("scuola infanzia Veneto"), b("sciopero scuola")] },
  { name: "AOUI Verona", color: "#4fd1c5", hidden: true, it: true, noCrime: true, feeds: [g('"AOUI Verona" OR "Azienda ospedaliera universitaria integrata di Verona" when:30d'), g('"Borgo Trento" ospedale when:30d'), g('"ospedale di Borgo Trento" OR "Ospedale Civile Maggiore" Verona when:30d'), b("AOUI Verona ospedale Borgo Trento"), b("Borgo Trento ospedale investimenti")] },
  { name: "Contratto sanità", color: "#4fd1c5", hidden: true, it: true, noCrime: true, feeds: [g('"CCNL" "comparto sanità" when:30d'), g('contratto sanità aumenti arretrati busta paga when:30d'), g('sciopero sanità Veneto OR sciopero "comparto sanità" when:30d'), g('Aran sanità firma definitiva when:60d'), b("CCNL comparto sanità 2025-2027")] },
  { name: "Sanità", color: "#ff6b6b", feeds: [b("sanità Veneto"), b("infermieri stipendi"), b("personale sanitario"), b("ospedali Veneto"), b("Azienda Zero Veneto"), b("Servizio sanitario nazionale"), g("site:quotidianosanita.it when:2d")] },
  { name: "Italia", color: "#4fa3ff", feeds: [b("ultime notizie Italia"), b("governo"), b("politica italiana"), "https://www.ansa.it/sito/notizie/topnews/topnews_rss.xml", g("site:adnkronos.com when:1d"), "https://news.google.com/rss?hl=it&gl=IT&ceid=IT:it"] },
  { name: "Mondo live", color: "#ff5d5d", hidden: true, tr: true, hq: true, live: 24, avoid: "cricket|premier league|champions league|\\bnba\\b|\\bnfl\\b|rugby|horoscope|crossword|recipe|quiz|oroscopo|calciomercato|newsletter", feeds: ["https://www.ansa.it/sito/notizie/mondo/mondo_rss.xml", "https://feeds.bbci.co.uk/news/world/rss.xml", "https://www.aljazeera.com/xml/rss/all.xml", "https://www.theguardian.com/world/rss", "https://rss.nytimes.com/services/xml/rss/nyt/World.xml", "https://www.france24.com/en/rss", "https://rss.dw.com/rdf/rss-en-world", "https://feeds.skynews.com/feeds/rss/world.xml", b("esteri ultima ora"), b("mondo ultima ora")] },
  { name: "Mondo", color: "#8e7cff", feeds: [b("notizie dal mondo"), b("esteri"), b("Stati Uniti"), b("Unione Europea"), b("Ucraina"), b("Medio Oriente"), b("Cina"), "https://www.ansa.it/sito/notizie/mondo/mondo_rss.xml", g("esteri when:1d")] },
];
const FOR_YOU = ["Verona", "Hellas", "Lavoro AOUI", "Trail & run", "Tech", "Montagna", "Italia"];

const PLACES = ["verona", "veronese", "lessinia", "valpolicella", "bardolino", "peschiera", "lazise", "malcesine", "lago di garda", "soave", "villafranca", "legnago", "bussolengo", "san bonifacio", "gardaland", "negrar", "bosco chiesanuova", "sommacampagna", "pescantina", "san giovanni lupatoto", "caldiero", "zevio", "valeggio", "castelnuovo del garda", "brenzone", "torri del benaco", "caprino", "affi", "cavaion", "arena"];
const FAR = ["desenzano", "salò", "sirmione", "limone", "gardone", "toscolano", "riva del garda", "brescia", "trento", "rovereto", "mantova", "vicenza", "padova"];
const CRONACA = ["investit", "travolt", "gravissim", "gravi condizioni", "soccors", "ambulanz", "schiant", "scontro", "rianimazion", "prognosi", "investimento pedon", "incidente", "morto", "morta", "morti", "muore", "deced", "arrest", "rapina", "furto", "ladri", "aggredit", "aggression", "violenz", "accoltell", "indagat", "denunciat", "droga", "spaccio", "carabinier", "polizia", "schianto", "ferit", "omicid", "tragedia", "lutto", "sequestr", "truffa", "incendio", "processo", "condann", "abus", "molest", "scompars", "hellas", "serie a", "serie b"];

const ent = (s) => String(s || "").replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1").replace(/&amp;/g, "&").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#39;|&#039;|&apos;/g, "'").replace(/&#(\d+);/g, (_, n) => String.fromCharCode(+n)).replace(/&nbsp;/g, " ");
const tag = (x, t) => { const m = x.match(new RegExp(`<${t}[^>]*>([\\s\\S]*?)</${t}>`, "i")); return m ? ent(m[1]).trim() : ""; };
const strip = (h) => ent(h).replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim();

// notizie solo in italiano: conta le parole più comuni delle due lingue
const IT_W = /\b(il|lo|la|gli|le|di|del|della|dei|che|per|con|una|uno|sono|è|nel|nella|alla|dal|non|più|anche|come|tra|questo|oggi)\b/g;
const FO_W = /\b(les|des|une|du|est|avec|pour|dans|sur|qui|plus|et|el|los|las|del|más|con la|para|una nueva|der|die|und|das|mit|für|ist|ein|eine|von|auf|parcours|étapes)\b/g;
const EN_W = /\b(the|and|of|to|is|for|with|this|that|are|from|was|will|has|have|new|on|at|by|its)\b/g;
function isItalian(t) {
  const s = " " + String(t || "").toLowerCase() + " ";
  const it = (s.match(IT_W) || []).length;
  return it >= (s.match(EN_W) || []).length && it >= (s.match(FO_W) || []).length;
}
const NEED = {
  books: /libr|romanz|autor|scrittor|editor|lettur|lettor|bestseller|best seller|classifica|saggio|premio strega|kindle|ebook|e-book|presentazion|poesi|fumett|narrativa|giallo|thriller|pagine/,
  photoEvents: /mostr|festival|concors|fiera|esposizion|workshop|photo show|fotografi/,
  flood: /(alluvion|esond|piena|allert|mareggiat|acqua alta|tsunami|maremoto|flood|inondaz|tifone|uragano|ciclon|typhoon|hurricane|cyclone|storm surge|frana)/,
  gravel: /(gravel|bikepacking|unbound|sterrat)/,
  ride: /(gravel|cicl|bici|bike|granfondo|mtb|sterrat|eurovelo|pedal)/,
  canyon: /canyon.*(bic|bike|ciclis|grizl|grail|endurace|aeroad|ultimate|spectral|gravel|sender|lux|exceed|recall|richiam)|(bic|bike|ciclis|grizl|grail|gravel|recall|richiam).*canyon/,
  rollers: /(zwift|mywhoosh|rouvy|trainingpeaks virtual|rull[io]|smart trainer|kickr|tacx|wahoo|elite (avanti|justo|direto|suito)|home trainer)/,
  drone: /(drone|droni|dji|fpv|avata|mavic|quadricottero|uav)/,
  action: /(gopro|insta360|osmo|action cam|actioncam|videocamera 360|camera 360)/,
  works: /(acque veronesi|megareti|agsm|aim |interruzion|sospension|senza acqua|blackout|guasto|cantier|lavori)/,
  scamVr: /(verona|veronese|scaliger|legnago|villafranca|bussolengo|san bonifacio|peschiera|garda|valpolicella|lessinia|lupatoto|bovolone|cerea|soave|negrar|pescantina|sona|zevio|caldiero|isola della scala|nogara|grezzana|borgo venezia|borgo roma|borgo trento|san massimo|golosine).*(truff|raggir|finto|finta|falso|falsi|frod)|(truff|raggir|finto|finta|falso|falsi|frod).*(verona|veronese|scaliger|legnago|villafranca|bussolengo|san bonifacio|peschiera|garda|valpolicella|lessinia|lupatoto|bovolone|cerea|soave|negrar|pescantina|sona|zevio|caldiero|isola della scala|nogara|grezzana|borgo venezia|borgo roma|borgo trento|san massimo|golosine)/,
  scam: /truff|raggir|phishing|smishing|vishing|frod|spoofing|finto |finta |falso |falsa |finti |false |estorsion|clonat|sottratt|svuotat|attenzione a|allerta|allarme|polizia postale/,
  work: /contratt|ccnl|sanit|aoui|ospedal|azienda ospedaliera|infermier|oss\b|personale|stipend|aument|arretrat|sciopero|sindacat|nursind|fials|fp cgil|cisl|uil|assunzion|concors|mobilit|trasferiment|investiment|diritt|ferie|turni|straordinar|indennit|welfare|buoni pasto|rinnovo|tredicesima|busta paga/,
  events: /event|festa|feste|sagra|sagre|mercatin|spettacol|bambin|famigli|laborator|mostra|concert|parco|gardaland|natura viva|flover|presep|luci|pattin|teatro|museo|weekend|apre|inaugur|sport|corso|camp|gioc|animazion|babbo natale|carnevale|befana|fiera|visit|gita|escursion/,
};

// fonti straniere: si traducono sempre, e se la traduzione manca la notizia non si mostra
const FX = [["bbci.co.uk", "BBC"], ["aljazeera.com", "Al Jazeera"], ["theguardian.com", "The Guardian"], ["nytimes.com", "New York Times"], ["france24.com", "France 24"], ["dw.com", "Deutsche Welle"], ["skynews.com", "Sky News"], ["bikepacking.com", "Bikepacking.com"], ["gravelcyclist.com", "Gravel Cyclist"], ["bikeradar.com", "BikeRadar"]];
function parse(xml, feed) {
  const out = [];
  for (const m of xml.matchAll(/<item[\s>][\s\S]*?<\/item>/gi)) {
    let x = m[0];
    let title = strip(tag(x, "title"));
    let source = strip(tag(x, "source"));
    const gnews = feed.includes("news.google.com");
    if (gnews) { const k = title.lastIndexOf(" - "); if (k > 0) { if (!source) source = title.slice(k + 3); title = title.slice(0, k); } }
    if (feed === "bing") {
      source = source || strip(tag(x, "News:Source"));
      const bi = tag(x, "News:Image");
      if (bi) x = x.replace("</item>", `<enclosure url="${bi.replace(/&amp;/g, "&").replace(/"/g, "")}${bi.includes("?") ? "&" : "?"}w=480&h=270&c=7" /></item>`);
      const lk = tag(x, "link"); const u = (lk.match(/[?&]url=([^&]+)/) || [])[1];
      if (u) x = x.replace(/<link>[\s\S]*?<\/link>/, "<link>" + decodeURIComponent(u) + "</link>");
    }
    if (!source) source = feed.includes("ansa.it") ? "ANSA" : feed.includes("hellaslive") ? "Hellas Live" : feed.includes("thesingletracks") ? "The Singletracks" : "";
    const desc = tag(x, "description") + " " + tag(x, "content:encoded");
    const img = (x.match(/<(?:enclosure|media:content|media:thumbnail)[^>]+url="([^"]+)"/i) || [])[1] || (desc.match(/<img[^>]+src="([^"]+)"/i) || [])[1] || "";
    const t = Date.parse(tag(x, "pubDate") || tag(x, "dc:date")) || 0;
    out.push({ title, link: tag(x, "link") || ((x.match(/<link[^>]*href="([^"]+)"/) || [])[1] || ""), source, time: t, img: gnews ? "" : img.replace(/&amp;/g, "&"), summary: gnews ? "" : strip(desc).slice(0, 260) });
  }
  return out;
}

/** Parla davvero di Verona e provincia? (giornale locale, oppure un posto veronese nel titolo o nel testo) */
const LOCAL_SRC = /veronasera|larena\.it|l'arena|luceverde|veronaoggi|telenuovo|tgverona|daily\.verona|verona-in|comune\.verona/;
function inVerona(i) {
  if (i.title.length < 16 || /^(notizie su |eventi a partire)/i.test(i.title)) return false;
  const src = (i.link + " " + i.source).toLowerCase(), t = i.title.toLowerCase(), all = t + " " + (i.summary || "").toLowerCase(), P = PLACES.filter((p) => p !== "arena" && p !== "affi");
  const hit = (s) => P.some((p) => s.includes(p));
  if (hit(t) || LOCAL_SRC.test(src)) return true;
  return hit(all) && !FAR.some((f) => t.includes(f) || src.includes(f));
}
const ROAD = /strad[ae]|\bviale\b|\bcorso [a-z]|\bpont[ei]\b|tangenzial|autostrad|casell|\ba4\b|\ba22\b|viabilit|traffic|galleri|rotond|rotator|incroci|sottopass|filobus|filovia|\bztl\b|marciapied|parchegg|lungadige|svincol|statale|provinciale|senso unico|semafor|transit|autobus|\batv\b|treni?\b|stazione/;
const VEH = /\bauto\b|\bmoto\b|scooter|camion|\btir\b|furgon|\bbici|ciclist|motociclist|pedon|automobilist|veicol|conducent|investit|schiant|tampona|\bvia (?!libera)[a-z]/;
const NOT_ROAD = /licenzia|tribunale|mercatini|sul lavoro|infortunio|sci\b|valanga|escursionist/;
function roadNews(i) {
  if (/luceverde|telegram/i.test(i.source)) return true;
  if (!inVerona(i)) return false;
  const t = (i.title + " " + (i.summary || "")).toLowerCase();
  if (/^a (milano|roma|torino|bologna|napoli|venezia|padova|vicenza|brescia|trento|mantova)\b/i.test(i.title)) return false;
  if (/bollino (nero|rosso)|\ba22\b|\ba4\b/i.test(t) && LOCAL_SRC.test((i.link + " " + i.source).toLowerCase())) return true;
  return !NOT_ROAD.test(i.title.toLowerCase()) && (ROAD.test(t) || VEH.test(t));
}

topicItems.diag = {};
/** Bing News accetta solo ricerche semplici (niente virgolette, OR limitati): tengo la prima alternativa di ogni gruppo. */
function bingQuery(q) {
  let t = q.replace(/\s*when:\d+[dh]/g, "").replace(/"/g, "");
  t = t.replace(/\(([^()]*)\)/g, (_, inner) => inner.split(/\s+OR\s+/)[0].trim());
  t = t.split(/\s+OR\s+/)[0];
  return t.replace(/\s+/g, " ").trim();
}
const hash = (t) => { let h = 5381; for (let i = 0; i < t.length; i++) h = ((h << 5) + h + t.charCodeAt(i)) | 0; return (h >>> 0).toString(36); };
async function topicItems(env, tp) {
  const diag = [];
  const lists = [];
  for (const f of tp.feeds) {
    const ck = "feed:" + hash(f);
    const cached = await env.KV.get(ck, "json");
    if (cached && Date.now() - cached.at < (tp.live ? 4 : 15) * 60000) { diag.push("kv:" + cached.items.length); lists.push(cached.items); continue; }
    try {
      const UA = { "user-agent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15", accept: "application/rss+xml, application/xml, text/xml, */*" };
      let items = [];
      const isG = f.includes("news.google.com/rss/search");
      if (f.startsWith("bing:")) {
        const bq = f.slice(5);
        const r = await fetch("https://www.bing.com/news/search?format=rss&setlang=it&cc=IT&qft=" + encodeURIComponent('sortbydate="1"') + "&q=" + encodeURIComponent(bq), { headers: UA });
        const since = Date.now() - 21 * 86400000;
        items = r.ok ? parse(await r.text(), "bing").filter((i) => !i.time || i.time >= since) : [];
        diag.push("b" + r.status + ":" + items.length);
      } else if (isG) {
        // prima Bing News: dà foto, anteprima del testo e link diretto all'articolo
        const q = new URL(f).searchParams.get("q") || "";
        const days = +(q.match(/when:(\d+)d/) || [])[1] || 3;
        const bq = bingQuery(q);
        try {
          const b = await fetch("https://www.bing.com/news/search?format=rss&setlang=it&cc=IT&qft=" + encodeURIComponent('sortbydate="1"') + "&q=" + encodeURIComponent(bq), { headers: UA });
          const since = Date.now() - Math.max(days, 2) * 86400000;
          items = b.ok ? parse(await b.text(), "bing").filter((i) => !i.time || i.time >= since) : [];
          diag.push("bing" + b.status + ":" + items.length);
        } catch (e) { diag.push("bing-err"); }
      }
      if (items.length < 3 && !f.startsWith("bing:")) {
        const r = await fetch(f, { headers: UA });
        const more = r.ok ? parse(await r.text(), f) : [];
        diag.push(r.status + ":" + more.length);
        items = items.concat(more);
      }
      { const fx = !f.startsWith("bing:") && FX.find(([d]) => f.includes(d)); if (fx) items = items.map((i) => ({ ...i, fx: true, source: fx[1] })); }
      if (items.length) { await env.KV.put(ck, JSON.stringify({ at: Date.now(), items: items.slice(0, 40) }), { expirationTtl: 3 * 86400 }); lists.push(items); }
      else lists.push(cached ? cached.items : []); // fonte giù: tengo le ultime notizie buone
    } catch (e) { diag.push("err"); lists.push(cached ? cached.items : []); }
  }
  topicItems.diag[tp.name] = diag;
  const seen = new Set();
  const dedupe = (arr) => arr.filter((i) => { const k = i.title.toLowerCase().replace(/[^a-z0-9àèéìòù]/g, "").slice(0, 40); if (!k || seen.has(k)) return false; seen.add(k); return true; });
  const crimeFree = (i) => !CRONACA.filter((c) => !["hellas", "serie a", "serie b"].includes(c)).some((c) => (i.title + " " + i.summary).toLowerCase().includes(c));
  let pinned = [];
  if (tp.pin) pinned = dedupe(lists.slice(0, tp.pin).flat().sort((a, b) => b.time - a.time))
    .filter((i) => (!tp.noCrime || crimeFree(i)) && (!tp.need || NEED[tp.need].test((i.title + " " + i.summary).toLowerCase())))
    .slice(0, 8).map((i) => ({ ...i, pinned: true }));
  let all = dedupe(lists.flat().sort((a, b) => b.time - a.time));
  if (tp.local) all = all.filter((i) => {
    const t = (i.title + " " + i.summary + " " + i.source).toLowerCase();
    if (CRONACA.some((c) => t.includes(c))) return false;
    const vr = t.includes("verona") || t.includes("veronese");
    if (!vr && FAR.some((f) => t.includes(f))) return false;
    return PLACES.some((p) => t.includes(p));
  });
  if (tp.vr) all = all.filter(inVerona);
  if (tp.live) all = all.filter((i) => i.time && i.time > Date.now() - tp.live * 3600000 && i.time < Date.now() + 600000);
  if (tp.it) all = all.filter((i) => isItalian(i.title + " " + i.summary));
  if (tp.noCrime) all = all.filter(crimeFree);
  if (tp.need) all = all.filter((i) => NEED[tp.need].test((i.title + " " + i.summary).toLowerCase()));
  if (tp.avoid) { const av = new RegExp(tp.avoid, "i"); all = all.filter((i) => !av.test(i.title + " " + i.summary)); pinned = pinned.filter((i) => !av.test(i.title + " " + i.summary)); }
  if (tp.boost) { const bo = all.filter((i) => tp.boost.test((i.title + " " + i.summary).toLowerCase())); all = [...bo, ...all.filter((i) => !bo.includes(i))]; }
  let res = [...pinned, ...all].slice(0, 60);
  if (tp.tr || tp.rw) await italianize(env, res, !!tp.rw, !!tp.hq);
  res = res.filter((i) => !i.fx || i.translated);
  await addImages(env, res);
  return res;
}

/**
 * Titoli chiari in italiano con l'AI di Cloudflare (gratuita): traduce le notizie in inglese e, dove serve,
 * riscrive i titoli "acchiappa-click" spiegando cosa succede davvero. Risultati in cache, così ogni notizia si traduce una volta.
 */
async function italianize(env, items, rewrite, hq) {
  topicItems.diag.ai = "avviata";
  if (!env.AI || !items.length) return items;
  const todo = [];
  for (const it of items.slice(0, 30)) {
    const need = rewrite || it.fx || !isItalian(it.title + " " + it.summary);
    if (!need) continue;
    const k = "tr:" + hash((hq ? "hq:" : "") + (rewrite ? "rw:" : "") + it.title);
    const c = await env.KV.get(k, "json");
    if (c) { it.title = c.t || it.title; if (c.s) it.summary = c.s; it.translated = true; continue; }
    todo.push({ it, k });
  }
  for (let i = 0; i < todo.length; i += 10) {
    const chunk = todo.slice(i, i + 10);
    const list = chunk.map((x, n) => `${n + 1}) TITOLO: ${x.it.title}\n   TESTO: ${(x.it.summary || "").slice(0, 300)}`).join("\n");
    const sys = rewrite
      ? "Sei un redattore italiano. Per ogni notizia scrivi un titolo chiaro e concreto in italiano (max 14 parole) che dica esattamente cosa succede o cosa esce, senza frasi acchiappa-click, e una frase di riassunto (max 25 parole). Non inventare nulla che non sia nel testo."
      : "Sei un traduttore. Traduci in italiano corretto e naturale il titolo (max 16 parole) e il testo in un riassunto di una o due frasi (max 40 parole). Non inventare nulla.";
    try {
      const req = { messages: [{ role: "system", content: sys + " Rispondi SOLO con righe nel formato: numero|titolo|riassunto" }, { role: "user", content: list }], max_tokens: 1800 };
      let out = null;
      const text = (o) => String(o?.response ?? o?.choices?.[0]?.message?.content ?? (typeof o === "string" ? o : "") ?? "");
      for (const model of hq ? ["@cf/google/gemma-4-26b-a4b-it", "@cf/meta/llama-3.3-70b-instruct-fp8-fast", "@cf/meta/llama-3.1-8b-instruct-fast"] : ["@cf/meta/llama-3.1-8b-instruct-fast", "@cf/meta/llama-3.3-70b-instruct-fp8-fast", "@cf/google/gemma-4-26b-a4b-it"]) {
        try { out = await env.AI.run(model, model.includes("gemma") ? { ...req, chat_template_kwargs: { enable_thinking: false } } : req); if (text(out).trim()) break; } catch (e) { topicItems.diag.ai = model + ": " + String(e).slice(0, 100); }
      }
      const txt = text(out).replace(/^null$/, "");
      topicItems.diag.ai = txt ? "ok " + todo.length : "vuoto: " + JSON.stringify(out).slice(0, 200);
      for (const line of txt.split("\n")) {
        const m = line.match(/^\s*(\d+)[).]?\s*\|\s*([^|]+)\|\s*(.*)$/);
        if (!m) continue;
        const x = chunk[+m[1] - 1];
        if (!x) continue;
        const t = m[2].trim().replace(/^["«]|["»]$/g, ""), sm = m[3].trim();
        if (t.length < 8) continue;
        x.it.title = t; if (sm) x.it.summary = sm; x.it.translated = true;
        await env.KV.put(x.k, JSON.stringify({ t, s: sm }), { expirationTtl: 30 * 86400 });
      }
    } catch (e) { topicItems.diag.ai = String(e).slice(0, 120); break; }
  }
  return items;
}

/** Foto mancanti: leggo l'og:image dall'articolo (link diretti, non Google News), con cache 7 giorni. */
async function addImages(env, items) {
  let fetches = 0;
  for (const it of items.slice(0, 24)) {
    if (it.img || !it.link || it.link.includes("news.google.com")) continue;
    const k = "og:" + hash(it.link);
    const c = await env.KV.get(k);
    if (c !== null) { if (c) it.img = c; continue; }
    if (fetches >= 8) continue;
    fetches++;
    try {
      const r = await fetch(it.link, { headers: { "user-agent": "Mozilla/5.0 (compatible; MootLabTV/2)" }, signal: AbortSignal.timeout(3500) });
      const h = r.ok ? (await r.text()).slice(0, 150000) : "";
      const m = h.match(/<meta[^>]+property=["']og:image(?::url)?["'][^>]*content=["']([^"']+)["']/i) || h.match(/<meta[^>]+content=["']([^"']+)["'][^>]*property=["']og:image(?::url)?["']/i) || h.match(/<meta[^>]+name=["']twitter:image["'][^>]*content=["']([^"']+)["']/i);
      const u = m ? ent(m[1]) : "";
      it.img = u.startsWith("http") ? u : "";
      await env.KV.put(k, it.img, { expirationTtl: 7 * 86400 });
    } catch (e) {}
  }
}

export async function newsApi(env, topic, force) {
  const key = "news:" + topic;
  const c = force ? null : await env.KV.get(key, "json");
  if (c && Date.now() - c.at < 8 * 60000) return c;
  let items;
  if (topic === "Mobile") {
    // prima pagina dell'app iPhone: le sezioni nell'ordine scelto da Cri
    const ORDER = [["Mondo", 5], ["Verona", 5], ["Sport", 5], ["Tech", 5], ["Cucina", 4], ["Trail & run", 4], ["Hellas", 3], ["Lavoro AOUI", 2]];
    const groups = [];
    let fetched = 0;
    const seenT = new Set();
    for (const [n, k] of ORDER) {
      const tp = TOPICS.find((t) => t.name === n);
      let its = ((await env.KV.get("news:" + n, "json")) || {}).items;
      if (!its && fetched < 2) { fetched++; its = (await newsApi(env, n)).items; }
      const pickd = (its || []).filter((i) => { const key = i.title.toLowerCase().slice(0, 50); if (seenT.has(key)) return false; seenT.add(key); return true; })
        .sort((a, b) => (b.img ? 1 : 0) - (a.img ? 1 : 0) || b.time - a.time).slice(0, k).sort((a, b) => b.time - a.time)
        .map((i) => ({ ...i, topic: n, color: tp ? tp.color : "" }));
      groups.push({ name: n, items: pickd });
    }
    const res = { at: Date.now(), groups, items: groups.flatMap((g) => g.items) };
    if (res.items.length) await env.KV.put(key, JSON.stringify(res), { expirationTtl: 86400 });
    return res;
  }
  if (topic === "Per te") {
    const per = [];
    let fetched = 0;
    for (const n of FOR_YOU) {
      const tp = TOPICS.find((t) => t.name === n);
      let its = ((await env.KV.get("news:" + n, "json")) || {}).items;
      if (!its && fetched < 2) { fetched++; its = (await newsApi(env, n)).items; }
      per.push((its || []).slice(0, n === "Italia" ? 3 : 5).map((i) => ({ ...i, topic: n, color: tp.color })));
    }
    items = per.flat().sort((a, b) => (b.pinned ? 1 : 0) - (a.pinned ? 1 : 0) || b.time - a.time);
  } else {
    const tp = TOPICS.find((t) => t.name === topic);
    if (!tp) return { at: Date.now(), items: [] };
    items = (await topicItems(env, tp)).map((i) => ({ ...i, topic: tp.name, color: tp.color }));
  }
  const res = { at: Date.now(), items };
  if (items.length) await env.KV.put(key, JSON.stringify(res), { expirationTtl: 86400 });
  return res;
}

export const ICON_PNG = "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";

export function manifest(key) {
  return JSON.stringify({
    name: "MOOT LAB News", short_name: "MOOT News", start_url: "/app?key=" + encodeURIComponent(key), scope: "/",
    display: "standalone", background_color: "#0f1115", theme_color: "#0f1115",
    icons: [{ src: "/app/icon.png", sizes: "180x180", type: "image/png" }],
  });
}

export function appHtml(key) {
  const tabs = ["Per te", ...TOPICS.filter((t) => !t.hidden).map((t) => t.name)];
  const colors = Object.fromEntries(TOPICS.map((t) => [t.name, t.color]));
  return `<!doctype html><html lang="it"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="apple-mobile-web-app-capable" content="yes"><meta name="mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent"><meta name="apple-mobile-web-app-title" content="MOOT News">
<meta name="theme-color" content="#0f1115"><link rel="apple-touch-icon" href="/app/icon.png">
<link rel="manifest" href="/app/manifest.webmanifest?key=${encodeURIComponent(key)}">
<title>MOOT LAB News</title>
<style>
:root{--bg:#0f1115;--card:#1a1d23;--card2:#22262e;--tx:#eef1f6;--mu:#9aa3b2;--fa:#6b7385;--acc:#ffd23f}
*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}
body{margin:0;background:var(--bg);color:var(--tx);font-family:-apple-system,BlinkMacSystemFont,"SF Pro Text",system-ui,sans-serif;-webkit-font-smoothing:antialiased}
header{position:sticky;top:0;z-index:5;background:rgba(15,17,21,.88);backdrop-filter:blur(18px);-webkit-backdrop-filter:blur(18px);padding:calc(env(safe-area-inset-top) + 10px) 16px 0}
.top{display:flex;align-items:baseline;justify-content:space-between}
h1{font-size:28px;margin:0 0 2px;letter-spacing:-.5px}h1 b{color:var(--acc)}
.when{color:var(--fa);font-size:12px}
.tabs{display:flex;gap:8px;overflow-x:auto;padding:10px 0 12px;scrollbar-width:none}.tabs::-webkit-scrollbar{display:none}
.tab{flex:none;border:0;background:var(--card);color:var(--mu);padding:8px 14px;border-radius:999px;font-size:14px;font-weight:600}
.tab.on{background:var(--tx);color:#000}
main{padding:6px 16px calc(env(safe-area-inset-bottom) + 30px)}
.search{width:100%;background:var(--card);border:0;border-radius:12px;color:var(--tx);padding:11px 14px;font-size:16px;margin-bottom:12px}
a.it{display:flex;gap:12px;text-decoration:none;color:inherit;background:var(--card);border-radius:16px;padding:12px;margin-bottom:10px}
a.it:active{transform:scale(.985);background:var(--card2)}
.hero{flex-direction:column}.hero .img{width:100%;height:180px}
.img{flex:none;width:84px;height:84px;border-radius:12px;background:var(--card2) center/cover no-repeat;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:26px;color:#000}
.tx{min-width:0;flex:1}.meta{font-size:12px;color:var(--mu);margin-bottom:4px;display:flex;gap:6px;align-items:center;flex-wrap:wrap}
.dot{width:8px;height:8px;border-radius:50%}.pin{background:var(--acc);color:#000;font-weight:700;border-radius:6px;padding:1px 6px;font-size:11px}
.t{font-size:16px;font-weight:650;line-height:1.28;display:-webkit-box;-webkit-line-clamp:3;-webkit-box-orient:vertical;overflow:hidden}
.s{font-size:13px;color:var(--mu);margin-top:4px;line-height:1.35;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.empty{color:var(--mu);text-align:center;padding:50px 0}
.sk{height:96px;border-radius:16px;background:linear-gradient(90deg,#1a1d23,#22262e,#1a1d23);background-size:200% 100%;animation:sk 1.2s infinite;margin-bottom:10px}@keyframes sk{to{background-position:-200% 0}}
.hint{background:#1f2a1f;color:#bfe8c4;border-radius:12px;padding:10px 12px;font-size:13px;margin-bottom:12px;display:none}
</style></head><body>
<header><div class="top"><h1>MOOT <b>News</b></h1><span class="when" id="when"></span></div><div class="tabs" id="tabs"></div></header>
<main><div class="hint" id="hint">📲 Per averla come app: tocca <b>Condividi</b> → <b>Aggiungi alla schermata Home</b>.</div>
<input class="search" id="q" placeholder="Cerca nelle notizie…" autocomplete="off"><div id="list"></div></main>
<script>
const KEY=${JSON.stringify(key)},TABS=${JSON.stringify(tabs)},COL=${JSON.stringify(colors)};
let cur=localStorage.getItem("tab")||"Per te",data=[],busy=false;
if(!TABS.includes(cur))cur="Per te";
if(!navigator.standalone&&/iPhone|iPad/.test(navigator.userAgent))document.getElementById("hint").style.display="block";
const esc=s=>String(s||"").replace(/[&<>"]/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]));
function ago(t){if(!t)return"";const m=Math.round((Date.now()-t)/6e4);if(m<1)return"ora";if(m<60)return m+" min fa";const h=Math.round(m/60);if(h<24)return h+" h fa";const d=Math.round(h/24);return d==1?"ieri":d+" giorni fa"}
function tabs(){document.getElementById("tabs").innerHTML=TABS.map(t=>'<button class="tab'+(t==cur?' on':'')+'" onclick="go(\\''+t.replace(/'/g,"\\\\'")+'\\')">'+esc(t)+'</button>').join("");const on=document.querySelector(".tab.on");on&&on.scrollIntoView({inline:"center",block:"nearest"})}
function render(){const q=document.getElementById("q").value.trim().toLowerCase();const it=data.filter(i=>!q||(i.title+" "+i.source+" "+i.summary).toLowerCase().includes(q));
document.getElementById("list").innerHTML=it.length?it.map((i,k)=>{const c=i.color||COL[i.topic]||"#ffd23f";const big=k==0&&i.img&&!q;
const img=i.img?'<div class="img" style="background-image:url(\\''+esc(i.img)+'\\')"></div>':'<div class="img" style="background:'+c+'">'+esc((i.source||i.topic||"?").trim()[0]||"?")+'</div>';
return '<a class="it'+(big?' hero':'')+'" href="'+esc(i.link)+'" target="_blank" rel="noopener">'+img+'<div class="tx"><div class="meta">'+(i.pinned?'<span class="pin">AOUI</span>':'')+(cur=="Per te"?'<span class="dot" style="background:'+c+'"></span>'+esc(i.topic)+' ·':'')+' '+esc(i.source)+' · '+ago(i.time)+'</div><div class="t">'+esc(i.title)+'</div>'+(i.summary?'<div class="s">'+esc(i.summary)+'</div>':'')+'</div></a>'}).join(""):'<div class="empty">Nessuna notizia</div>'}
async function load(force){if(busy)return;busy=true;const t=cur;const ck="c:"+t;const c=localStorage.getItem(ck);
if(c&&!force){try{const o=JSON.parse(c);if(t==cur){data=o.items;render();when(o.at)}}catch(e){}}else if(!c)document.getElementById("list").innerHTML='<div class="sk"></div>'.repeat(6);
try{const r=await fetch("/api/news?topic="+encodeURIComponent(t),{headers:{"X-App-Key":KEY}});const o=await r.json();if(t==cur&&o.items){data=o.items;render();when(o.at);try{localStorage.setItem(ck,JSON.stringify(o))}catch(e){}}}catch(e){}busy=false}
function when(a){document.getElementById("when").textContent=a?"agg. "+new Date(a).toLocaleTimeString("it-IT",{hour:"2-digit",minute:"2-digit"}):""}
function go(t){cur=t;localStorage.setItem("tab",t);document.getElementById("q").value="";tabs();window.scrollTo(0,0);busy=false;load()}
document.getElementById("q").addEventListener("input",render);
document.addEventListener("visibilitychange",()=>{if(!document.hidden)load(true)});
let y0=0;addEventListener("touchstart",e=>{y0=scrollY==0?e.touches[0].clientY:-1},{passive:true});addEventListener("touchend",e=>{if(y0>=0&&e.changedTouches[0].clientY-y0>90)load(true)},{passive:true});
tabs();load();setInterval(()=>load(true),5*60000);
</script></body></html>`;
}


/** Dal cron: tiene "calde" le notizie, un argomento ogni 5 minuti. */
export async function warmNews(env) {
  // ogni minuto un argomento, i più seguiti più spesso; ogni 5 minuti ricompongo la prima pagina dell'app
  const PRIO = ["Mondo", "Verona", "Italia", "Sport", "Tech", "Hellas", "Mondo", "Verona", "Cucina", "Trail & run", "Sport", "Lavoro AOUI", "Fake news", "Libri", "Vino", "Fotografia", "Cinema & serie",
    "Italia", "Tech", "Montagna", "Mondo", "Verona", "Eventi & bimbi", "Crypto & borsa", "Sanità", "Sport", "Hellas"];
  const m = Math.floor(Date.now() / 60000);
  const n = PRIO[m % PRIO.length];
  if (TOPICS.some((t) => t.name === n)) await newsApi(env, n, true);
  if (m % 5 === 2 && !env.FAMILY) await newsApi(env, "Mondo live", true).catch(() => {}); // 🔴 come un televideo
  if (m % 5 === 0) await newsApi(env, "Mobile", true);
}


// ------------------------------------------------------------------ Verona Live (viabilità quasi in diretta)

export const TG_CHANNELS = []; // canali Telegram pubblici (nome dopo t.me/), letti da t.me/s/<nome>
const TRAFFIC_FEEDS = [
  // ricerche semplici su Bing (foto, anteprima, link diretto) + feed diretti dei giornali locali
  b("Verona incidente"), b("Verona traffico"), b("Verona strada chiusa"), b("tangenziale Verona"), b("A4 Verona coda"),
  b("A22 Verona"), b("Verona cantiere"), b("ATV Verona autobus"), b("Verona incidente stradale"), b("Verona viabilità"),
  "https://www.veronasera.it/rss", "https://www.veronasera.it/rss/cronaca/", "https://www.larena.it/rss",
  g("site:larena.it incidente when:2d"), g("site:veronasera.it incidente when:2d"),
];
/** Luceverde Verona (infomobilità di Comune e ACI): legge i post della pagina traffico. */
async function luceverde() {
  try {
    const r = await fetch("https://verona.luceverde.it/traffico", { headers: { "user-agent": "Mozilla/5.0", "accept-language": "it-IT" }, signal: AbortSignal.timeout(8000) });
    if (!r.ok) return [];
    const text = strip((await r.text()).replace(/<(script|style)[\s\S]*?<\/\1>/gi, " ").replace(/<br\s*\/?>/gi, " "));
    const re = /(\d{2})\.(\d{2})\.(\d{4}) - (\d{2}):(\d{2})/g;
    const marks = [...text.matchAll(re)];
    const out = [];
    for (let k = 0; k < marks.length; k++) {
      const m = marks[k];
      const body = text.slice(m.index + m[0].length, k + 1 < marks.length ? marks[k + 1].index : m.index + 600).replace(/#Luceverde/gi, "").trim();
      if (body.length < 20) continue;
      const t = Date.parse(`${m[3]}-${m[2]}-${m[1]}T${m[4]}:${m[5]}:00+01:00`);
      out.push({ title: body.slice(0, 220), link: "https://verona.luceverde.it/traffico", source: "Luceverde Verona", time: t || 0, img: "", summary: body.slice(220, 480) });
    }
    return out;
  } catch (e) { return []; }
}
const ROUTE = ["san michele", "porto san pancrazio", "corso venezia", "porta vescovo", "unità d'italia", "via unità", "borgo trento", "valdonega", "ospedale maggiore", "ospedale di borgo trento", "lungadige", "ponte garibaldi", "ponte pietra", "ponte nuovo", "veronetta", "tangenziale est", "san martino buon albergo", "borgo venezia", "piazzale stefani", "via mameli"];
const KIND = [
  ["incidente", "🚨", /incident|scontr|investit|tampona|ribalt|sinistro|schianto|feriti/],
  ["chiusura", "🚫", /chius|bloccat|interrott|deviaz|divieto/],
  ["coda", "🐢", /coda|code|rallent|traffico intenso|congestion|bollino/],
  ["cantiere", "🚧", /cantier|lavori|asfalt|manutenzion/],
  ["trasporti", "🚌", /autobus|filobus|atv|amt3|treno|sciopero|metro/],
  ["evento", "🎪", /manifestazion|corteo|maratona|evento|concerto|mercato|partita|bentegodi/],
];

async function telegramChannel(name) {
  try {
    const r = await fetch(`https://t.me/s/${name}`, { headers: { "user-agent": "Mozilla/5.0" } });
    const h = await r.text();
    const out = [];
    for (const m of h.matchAll(/<div class="tgme_widget_message_text[^"]*"[^>]*>([\s\S]*?)<\/div>[\s\S]*?<time[^>]+datetime="([^"]+)"/g)) {
      const text = strip(m[1]);
      if (text) out.push({ title: text.slice(0, 220), link: `https://t.me/${name}`, source: "Telegram · " + name, time: Date.parse(m[2]) || 0, summary: "" });
    }
    return out.slice(-30);
  } catch (e) { return []; }
}

export async function trafficApi(env, force) {
  const c = force ? null : await env.KV.get("traffic", "json");
  if (c && Date.now() - c.at < 4 * 60000) return c;
  const tp = { name: "Verona Live", feeds: TRAFFIC_FEEDS };
  let items = await topicItems(env, tp);
  const lv = await luceverde();
  topicItems.diag["Verona Live"] = (topicItems.diag["Verona Live"] || []).concat(["luceverde:" + lv.length]);
  items = items.concat(lv);
  for (const ch of TG_CHANNELS) items = items.concat(await telegramChannel(ch));
  const since = Date.now() - 48 * 3600000;
  items = items.filter((i) => (i.time >= since || i.source.startsWith("Telegram")) && roadNews(i) && !/hellas|serie [ab]\b|calciomercato|bentegodi.*gol/i.test(i.title)).map((i) => {
    const t = (i.title + " " + i.summary).toLowerCase();
    const k = KIND.find(([, , re]) => re.test(t)) || ["notizia", "📰"];
    return { ...i, kind: k[0], icon: k[1], route: ROUTE.some((r) => t.includes(r)) };
  }).filter((i) => i.kind !== "notizia" || i.source.startsWith("Telegram") || i.source.startsWith("Luceverde")).sort((a, b) => b.time - a.time).slice(0, 40);
  // terremoti entro 80 km da Verona negli ultimi 3 giorni (INGV)
  let quakes = [];
  try {
    const st = new Date(Date.now() - 3 * 86400000).toISOString().slice(0, 19);
    const r = await fetch(`https://webservices.ingv.it/fdsnws/event/1/query?lat=45.4384&lon=10.9916&maxradiuskm=80&starttime=${st}&minmag=1.0&format=geojson&orderby=time&limit=10`);
    if (r.status === 200) {
      const j = await r.json();
      const rad = (d) => d * Math.PI / 180;
      quakes = (j.features || []).map((f) => {
        const [lo, la, dep] = f.geometry.coordinates;
        const km = 2 * 6371 * Math.asin(Math.sqrt(Math.sin(rad(la - 45.4384) / 2) ** 2 + Math.cos(rad(45.4384)) * Math.cos(rad(la)) * Math.sin(rad(lo - 10.9916) / 2) ** 2));
        return { mag: f.properties.mag, place: f.properties.place, time: Date.parse(f.properties.time + "Z"), km: Math.round(km), depth: Math.round(dep), id: f.properties.eventId };
      });
    }
  } catch (e) {}
  const res = { at: Date.now(), items, quakes };
  if (items.length) await env.KV.put("traffic", JSON.stringify(res), { expirationTtl: 86400 });
  return res;
}

// ------------------------------------------------------------------ Gaming

const GAME_FEEDS = {
  // ordine scelto da Cri: Counter-Strike (notizie in italiano), GTA, Battlefield, ESL, poi il resto
  "Counter-Strike": ["https://store.steampowered.com/feeds/news/app/730/?l=italian", g('("CS2" OR "Counter-Strike") (site:multiplayer.it OR site:everyeye.it OR site:spaziogames.it OR site:eurogamer.it OR site:gamesource.it OR site:esportsmag.it OR site:tomshw.it OR site:hdblog.it OR site:gamerbrain.net) when:14d')],
  "CS: aggiornamenti": ["https://store.steampowered.com/feeds/news/app/730/?l=italian", "https://store.steampowered.com/feeds/news/app/240/?l=italian"],
  "GTA": [g('("GTA 6" OR "GTA VI" OR "GTA Online" OR Rockstar) when:3d')],
  "Battlefield": [g('(Battlefield) (update OR aggiornamento OR stagione OR season OR patch OR EA) when:4d')],
  "ESL e tornei": [g('(ESL OR IEM OR "Pro League" OR BLAST OR "Major") ("Counter-Strike" OR CS2) when:7d'), g('("ESL One" OR "ESL Pro League" OR "IEM" OR "ESL FACEIT") when:7d')],
  "Call of Duty": [g('("Call of Duty" OR Warzone OR "Black Ops") when:3d')],
  "World of Warcraft": [g('("World of Warcraft" OR WoW OR Blizzard) (patch OR espansione OR expansion OR update OR aggiornamento) when:7d'), "https://www.wowhead.com/news/rss/all"],
  "PC gaming": [g("(site:multiplayer.it OR site:everyeye.it OR site:spaziogames.it OR site:hwupgrade.it) (PC OR uscita OR recensione) when:2d"), g('("Steam" OR "Epic Games") (saldi OR gratis OR offerta) when:4d')],
};

export async function gamingApi(env, force) {
  const c = force ? null : await env.KV.get("gaming", "json");
  if (c && Date.now() - c.at < 15 * 60000) return c;
  const news = {};
  for (const [k, feeds] of Object.entries(GAME_FEEDS)) news[k] = (await topicItems(env, { name: "game:" + k, feeds, tr: true })).slice(0, 8);
  let deals = [];
  try {
    // offerte Steam in euro (prezzi italiani)
    const r = await fetch("https://store.steampowered.com/api/featuredcategories?cc=it&l=italian", { headers: { "user-agent": "Mozilla/5.0" } });
    const j = await r.json();
    deals = (j.specials?.items || []).filter((x) => x.discounted).slice(0, 12).map((x) => ({ title: x.name, sale: x.final_price / 100, normal: x.original_price / 100, savings: x.discount_percent, store: "Steam", thumb: x.small_capsule_image || x.header_image, metacritic: 0, currency: "EUR", link: "https://store.steampowered.com/app/" + x.id }));
  } catch (e) {}
  if (!deals.length) try {
    const r = await fetch("https://www.cheapshark.com/api/1.0/deals?pageSize=12&sortBy=Deal%20Rating&AAA=1&onSale=1&storeID=1,25,7");
    deals = (await r.json()).map((d) => ({ title: d.title, sale: +d.salePrice, normal: +d.normalPrice, savings: Math.round(+d.savings), store: { 1: "Steam", 25: "Epic", 7: "GOG" }[d.storeID] || "PC", thumb: d.thumb, metacritic: +d.metacriticScore || 0, link: "https://www.cheapshark.com/redirect?dealID=" + d.dealID }));
  } catch (e) {}
  const res = { at: Date.now(), news, deals };
  await env.KV.put("gaming", JSON.stringify(res), { expirationTtl: 86400 });
  return res;
}


// ------------------------------------------------------------------ UTMB: classifica mondiale, il mio Index, gare, notizie

const UTMB_API = "https://api.utmb.world";
const UTMB_ME = { uri: "5501305.cristian.soave", search: "cristian soave" };
const UTMB_CATS = ["general", "20k", "50k", "100k", "100m"];
const UTMB_NEWS = [
  g('(UTMB OR "UTMB World Series" OR "by UTMB") when:7d'),
  g('(ITRA OR "trail running" OR ultratrail) (classifica OR risultati OR vince OR record) when:5d'),
  g('site:ansa.it (trail OR UTMB OR ultramaratona OR skyrunning) when:30d'),
  "https://thesingletracks.com/feed/",
];

async function kvCached(env, key, maxAgeMs, fn) {
  const c = await env.KV.get(key, "json");
  if (c && Date.now() - c.at < maxAgeMs) return c.v;
  try {
    const v = await fn();
    await env.KV.put(key, JSON.stringify({ at: Date.now(), v }), { expirationTtl: 7 * 86400 });
    return v;
  } catch (e) { return c ? c.v : null; }
}

async function utmbJson(path) {
  const r = await fetch(UTMB_API + path, { headers: { accept: "application/json", "user-agent": "Mozilla/5.0 (MootLab)" } });
  if (!r.ok) throw new Error("utmb " + r.status);
  return r.json();
}

const runner = (x, i) => ({ rank: i + 1, name: x.fullname, uri: x.uri, index: x.ip, nat: x.nationality, age: x.ageGroup, sex: x.sex });

export async function utmbApi(env) {
  // il codice del sesso femminile cambia tra le versioni dell'API: provo F, W, female e tengo quello che dà una lista diversa dagli uomini
  const isF = (r) => /^(f|w)/i.test(String(r.sex || ""));
  const women = async (q, men) => {
    // 1) la lista completa filtrata sul campo "sesso" di ogni atleta (il più affidabile)
    try {
      let all = [];
      for (let off = 0; off < 1400 && all.filter(isF).length < 50; off += 200) {
        const j = await utmbJson(q.replace("&gender={g}", "").replace("limit=50&offset=0", "limit=200&offset=" + off));
        const page = j.runners || [];
        all = all.concat(page.map(runner));
        if (page.length < 200) break;
      }
      const f = all.filter(isF).slice(0, 50).map((r, i) => ({ ...r, rank: i + 1 }));
      if (f.length) return f;
    } catch (e) {}
    for (const code of ["F", "W", "female", "woman"]) {
      try {
        const j = await utmbJson(q.replace("{g}", code));
        const l = (j.runners || []).map(runner);
        if (l.length && (!men.length || l[0].name !== men[0].name)) { l.code = code; return l; }
      } catch (e) {}
    }
    return [];
  };
  const ranking = await kvCached(env, "utmb:ranking50c", 6 * 3600000, async () => {
    const out = {};
    for (const cat of UTMB_CATS) {
      const q = `/search/runners?category=${cat}&gender={g}&ageGroup=&nationality=&limit=50&offset=0`;
      out[cat + "_H"] = ((await utmbJson(q.replace("{g}", "H"))).runners || []).map(runner).filter((r) => !isF(r)).map((r, i) => ({ ...r, rank: i + 1 }));
      out[cat + "_F"] = await women(q, out[cat + "_H"]);
    }
    const qi = `/search/runners?category=general&gender={g}&ageGroup=&nationality=IT&limit=50&offset=0`;
    const itf = (l) => l.filter((r) => !r.nationality || /^it/i.test(r.nationality));
    try { out.it_H = itf(((await utmbJson(qi.replace("{g}", "H"))).runners || []).map(runner)); } catch (e) {}
    try { out.it_F = itf(await women(qi, out.it_H || [])); } catch (e) {}
    return out;
  });
  const me = await kvCached(env, "utmb:me", 6 * 3600000, async () => {
    const res = { uri: UTMB_ME.uri, link: "https://utmb.world/runner/" + UTMB_ME.uri, index: {} };
    for (const cat of UTMB_CATS) {
      const j = await utmbJson(`/search/runners?category=${cat}&search=${encodeURIComponent(UTMB_ME.search)}&limit=10&offset=0`);
      const r = (j.runners || []).find((x) => x.uri === UTMB_ME.uri);
      if (r) { res.index[cat] = r.ip || null; res.name = r.fullname; res.age = r.ageGroup; res.nat = r.nationality; }
    }
    // risultati: dalla pagina pubblica del profilo (best effort)
    try {
      const h = await (await fetch(res.link, { headers: { "user-agent": "Mozilla/5.0" } })).text();
      const m = h.match(/<script id="__NEXT_DATA__"[^>]*>([\s\S]*?)<\/script>/);
      if (m) {
        const d = JSON.parse(m[1]);
        const find = (o, depth = 0) => { if (!o || typeof o !== "object" || depth > 8) return null; if (Array.isArray(o) && o.length && o[0] && (o[0].race || o[0].raceName) && (o[0].time || o[0].date)) return o; for (const v of Object.values(o)) { const f = find(v, depth + 1); if (f) return f; } return null; };
        const rs = find(d) || [];
        res.results = rs.slice(0, 8).map((x) => ({ race: x.race || x.raceName, event: x.event || x.eventName || "", date: x.date, time: x.time, rank: x.ranking || x.rank, total: x.total || x.nbRunners, cat: x.category || x.index || "", km: x.distance, elev: x.elevationGain || x.elevation }));
      }
    } catch (e) {}
    return res;
  });
  const races = await kvCached(env, "utmb:races:all", 6 * 3600000, async () => {
    let list = [];
    for (let off = 0; off < 400; off += 100) {
      const j = await utmbJson("/search/races?lang=it&limit=100&offset=" + off);
      list = list.concat(j.races || []);
      if ((j.races || []).length < 100) break;
    }
    const now = Date.now() - 2 * 86400000;
    return list.map((r) => ({ name: r.name, date: r.startDate, place: r.startLocation, slug: r.slug, status: r.raceStatus?.type || r.raceStatus?.name || "", km: r.details?.statsUp?.find?.((x) => /distance/i.test(x.name))?.value || r.details?.distance || null, elev: r.details?.statsUp?.find?.((x) => /elevation/i.test(x.name))?.value || r.details?.elevationGain || null }))
      .filter((r) => r.date && Date.parse(r.date) >= now).sort((a, b) => Date.parse(a.date) - Date.parse(b.date)).slice(0, 200);
  });
  const news = (await topicItems(env, { name: "UTMB", feeds: UTMB_NEWS, tr: true }))
    .filter((i) => i.source !== "The Singletracks" || /utmb|itra|ultra|trail/i.test(i.title)).slice(0, 25);
  return { at: Date.now(), ranking: ranking || {}, me: me || {}, races: races || [], news, live: "https://live.utmb.world", play: "https://utmb.world/utmb-play" };
}


// ------------------------------------------------------------------ F1, MotoGP, tennis: classifiche e calendari

async function j(url) {
  const r = await fetch(url, { headers: { accept: "application/json", "user-agent": "Mozilla/5.0" } });
  if (!r.ok) throw new Error(url + " " + r.status);
  return r.json();
}

const statOf = (e, n) => { const s = (e.stats || []).find((x) => x.name === n || x.type === n || x.abbreviation === n); return s ? (s.value ?? s.displayValue) : null; };

async function f1() {
  const out = { drivers: [], teams: [], races: [] };
  try {
    const st = await j("https://site.web.api.espn.com/apis/v2/sports/racing/f1/standings");
    const ch = st.children || [];
    const drv = ch.find((c) => /driver/i.test(c.name)) || ch[0];
    const tm = ch.find((c) => /construct|team/i.test(c.name)) || ch[1];
    out.season = drv?.standings?.season || "";
    out.drivers = (drv?.standings?.entries || []).map((e, i) => ({ pos: +statOf(e, "rank") || i + 1, name: e.athlete?.displayName || e.athlete?.name || "", flag: e.athlete?.flag?.alt || "", team: e.athlete?.team?.name || "", pts: +statOf(e, "championshipPts") || +statOf(e, "points") || 0 })).sort((a, b) => a.pos - b.pos).slice(0, 22);
    out.teams = (tm?.standings?.entries || []).map((e, i) => ({ pos: +statOf(e, "rank") || i + 1, name: e.team?.displayName || e.team?.name || "", pts: +statOf(e, "points") || +statOf(e, "championshipPts") || 0 })).sort((a, b) => a.pos - b.pos).slice(0, 12);
  } catch (e) { out.error = String(e.message); }
  try {
    const sb = await j("https://site.api.espn.com/apis/site/v2/sports/racing/f1/scoreboard");
    const cal = sb.leagues?.[0]?.calendar || [];
    out.races = cal.map((c) => (typeof c === "string" ? { name: "", date: c } : { name: c.label || c.value || "", date: c.startDate || c.endDate || "" }))
      .filter((c) => c.date && Date.parse(c.date) > Date.now() - 2 * 86400000).slice(0, 8);
  } catch (e) {}
  return out;
}

async function motogp() {
  const B = "https://api.motogp.pulselive.com/motogp/v1";
  const out = { riders: [], races: [] };
  try {
    const seasons = await j(B + "/results/seasons");
    const now = new Date().getFullYear();
    // classifica: stagione in corso se ha già punti, altrimenti l'ultima conclusa
    const cand = seasons.filter((x) => x.year <= now).sort((a, b) => b.year - a.year).slice(0, 2);
    for (const se of cand) {
      const cats = await j(`${B}/results/categories?seasonUuid=${se.id}`);
      const cat = cats.find((c) => /^motogp/i.test(c.name || "")) || cats[0];
      if (!cat) continue;
      const stn = await j(`${B}/results/standings?seasonUuid=${se.id}&categoryUuid=${cat.id}`);
      const cl = stn.classification || stn.standings || [];
      if (cl.length) {
        out.season = se.year;
        out.riders = cl.slice(0, 22).map((x, i) => ({ pos: x.position || i + 1, name: x.rider?.full_name || x.rider?.name || "", flag: x.rider?.country?.iso || "", team: x.team?.name || x.constructor?.name || "", pts: x.points || 0 }));
        break;
      }
    }
    for (const y of [now, now + 1]) {
      const ev = await j(`${B}/events?seasonYear=${y}`);
      out.races = out.races.concat((ev || []).filter((e) => !e.test && (e.type || "").toUpperCase() !== "TEST").map((e) => ({ name: e.name || e.sponsored_name || e.additional_name || "", place: e.circuit?.name || "", country: e.country || e.circuit?.country || "", date: e.date_start || e.dateStart || "", end: e.date_end || "" })));
    }
    out.races = out.races.filter((r) => r.date && Date.parse(r.date) > Date.now() - 3 * 86400000).sort((a, b) => Date.parse(a.date) - Date.parse(b.date)).slice(0, 8);
  } catch (e) { out.error = String(e.message); }
  return out;
}

async function tennis() {
  const out = {};
  for (const tour of ["atp", "wta"]) {
    const t = { ranks: [], events: [] };
    try {
      const rk = await j(`https://site.api.espn.com/apis/site/v2/sports/tennis/${tour}/rankings`);
      t.ranks = (rk.rankings?.[0]?.ranks || []).slice(0, 25).map((r) => ({ pos: r.current, prev: r.previous, pts: Math.round(r.points || 0), trend: r.trend || "", name: r.athlete?.displayName || r.athlete?.name || "", flag: r.athlete?.flag?.alt || r.athlete?.citizenshipCountry?.abbreviation || "" }));
      t.update = rk.rankings?.[0]?.update || "";
    } catch (e) { t.error = String(e.message); }
    try {
      const sb = await j(`https://site.api.espn.com/apis/site/v2/sports/tennis/${tour}/scoreboard`);
      t.events = (sb.events || []).map((e) => ({ name: e.name || e.shortName, date: e.date, end: e.endDate, major: !!e.major, place: e.venue?.fullName || e.venue?.address?.city || "" })).slice(0, 6);
    } catch (e) {}
    out[tour] = t;
  }
  return out;
}

export async function sportsApi(env) {
  const [a, b, c] = await Promise.all([f1(), motogp(), tennis()]);
  // F1 e MotoGP bloccano i server Cloudflare: le classifiche arrivano da GitHub ogni 3 ore (chiave "sports_ext")
  const ext = (await env.KV.get("sports_ext", "json")) || {};
  const f = a.drivers.length ? a : { ...a, ...(ext.f1 || {}) };
  if (!f.races?.length && ext.f1?.races?.length) f.races = ext.f1.races;
  const m = b.riders.length ? b : { ...b, ...(ext.motogp || {}) };
  return { at: Date.now(), f1: f, motogp: m, tennis: c };
}
