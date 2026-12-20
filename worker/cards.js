// 🃏 Schede da imparare per i bimbi (TV e PC): 🏔 montagne del mondo (con la foto di Wikipedia) e 🏴‍☠️ One Piece
// (solo testo, colori ed emoji: niente immagini dei personaggi). Ogni set ha anche un gioco.

const M = (name, m, where, first, txt, wiki, tag) => ({ name, big: m.toLocaleString("it-IT") + " m", m, lines: [where, first ? "Prima salita: " + first : ""].filter(Boolean), text: txt, wiki, tag });

const MOUNTAINS = [
  M("Everest", 8848, "Himalaya · Nepal e Cina", "1953, Edmund Hillary e Tenzing Norgay", "La montagna più alta del mondo! In nepalese si chiama Sagarmatha, \"la fronte del cielo\". In cima c'è pochissima aria e fa freddissimo.", "Monte Everest", "8000"),
  M("K2", 8611, "Karakorum · Pakistan e Cina", "1954, gli italiani Achille Compagnoni e Lino Lacedelli", "La seconda più alta del mondo, ed è difficilissima: la chiamano \"la montagna selvaggia\". L'hanno salita per primi due italiani!", "K2", "8000"),
  M("Kangchenjunga", 8586, "Himalaya · Nepal e India", "1955", "La terza più alta. Il nome vuol dire \"i cinque tesori della grande neve\": ha cinque cime.", "Kangchenjunga", "8000"),
  M("Lhotse", 8516, "Himalaya · Nepal e Cina", "1956", "È la vicina dell'Everest: sono attaccate da una cresta. Quarta più alta del mondo.", "Lhotse", "8000"),
  M("Makalu", 8485, "Himalaya · Nepal e Cina", "1955", "Ha la forma di una piramide perfetta con quattro spigoli.", "Makalu", "8000"),
  M("Cho Oyu", 8188, "Himalaya · Nepal e Cina", "1954", "Il nome vuol dire \"dea turchese\". È uno degli ottomila più \"facili\" (si fa per dire!).", "Cho Oyu", "8000"),
  M("Dhaulagiri", 8167, "Himalaya · Nepal", "1960", "Vuol dire \"montagna bianca\": è sempre coperta di neve.", "Dhaulagiri", "8000"),
  M("Manaslu", 8163, "Himalaya · Nepal", "1956", "Vuol dire \"montagna dello spirito\".", "Manaslu", "8000"),
  M("Nanga Parbat", 8126, "Himalaya · Pakistan", "1953, Hermann Buhl da solo", "Vuol dire \"montagna nuda\". Ha una parete enorme, una delle più alte del mondo.", "Nanga Parbat", "8000"),
  M("Annapurna", 8091, "Himalaya · Nepal", "1950", "È stato il primo ottomila mai salito da un uomo. Il nome vuol dire \"dea dei raccolti\".", "Annapurna", "8000"),
  M("Gasherbrum I", 8080, "Karakorum · Pakistan e Cina", "1958", "Chiamato anche \"Hidden Peak\", la cima nascosta: da lontano non si vede.", "Gasherbrum I", "8000"),
  M("Broad Peak", 8051, "Karakorum · Pakistan e Cina", "1957", "Vuol dire \"cima larga\": in alto è lunga e piatta.", "Broad Peak", "8000"),
  M("Gasherbrum II", 8035, "Karakorum · Pakistan e Cina", "1956", "Il fratello del Gasherbrum I, proprio lì vicino.", "Gasherbrum II", "8000"),
  M("Shishapangma", 8027, "Himalaya · Tibet (Cina)", "1964", "Il più basso dei 14 ottomila, tutto in Tibet.", "Shishapangma", "8000"),
  M("Aconcagua", 6961, "Ande · Argentina", "1897", "La più alta d'America e di tutto il mondo fuori dall'Asia.", "Aconcagua", "7 vette"),
  M("Denali", 6190, "Alaska · Stati Uniti", "1913", "La più alta del Nord America. Fa freddissimo perché è vicina al Polo Nord.", "Denali", "7 vette"),
  M("Kilimangiaro", 5895, "Tanzania · Africa", "1889", "La più alta dell'Africa. È un vulcano addormentato e in cima c'è la neve anche se è vicino all'equatore!", "Kilimangiaro", "7 vette"),
  M("Elbrus", 5642, "Caucaso · Russia", "1874", "La più alta d'Europa (se contiamo il Caucaso). Anche lui è un vecchio vulcano con due cime.", "Elbrus", "7 vette"),
  M("Monte Vinson", 4892, "Antartide", "1966", "La più alta dell'Antartide, il continente di ghiaccio dove vivono i pinguini.", "Massiccio Vinson", "7 vette"),
  M("Puncak Jaya", 4884, "Nuova Guinea · Oceania", "1962", "La più alta dell'Oceania, su un'isola in mezzo alla giungla.", "Puncak Jaya", "7 vette"),
  M("Monte Bianco", 4806, "Alpi · Italia e Francia", "1786, Jacques Balmat e Michel Paccard", "La montagna più alta delle Alpi e d'Italia. Si chiama così perché è sempre bianca di neve. Sotto c'è Chamonix!", "Monte Bianco", "Alpi"),
  M("Monte Rosa", 4634, "Alpi · Italia e Svizzera", "1855 (Punta Dufour)", "Al tramonto diventa tutta rosa. Ha tantissime cime sopra i 4000 metri.", "Monte Rosa", "Alpi"),
  M("Cervino", 4478, "Alpi · Italia e Svizzera", "1865, Edward Whymper", "Ha la forma di una piramide appuntita: è la montagna che si disegna da piccoli! In svizzero si chiama Matterhorn.", "Cervino", "Alpi"),
  M("Ortles", 3905, "Alpi · Alto Adige", "1804", "La montagna più alta del Trentino-Alto Adige, piena di ghiacciai.", "Ortles", "Alpi"),
  M("Gran Paradiso", 4061, "Alpi · Valle d'Aosta e Piemonte", "1860", "L'unico 4000 tutto in Italia. Intorno c'è il parco dove vivono stambecchi e camosci.", "Gran Paradiso", "Alpi"),
  M("Eiger", 3967, "Alpi · Svizzera", "1858", "Famoso per la sua parete nord, nera e ripidissima. Lì vicino si corre l'Eiger Ultra Trail.", "Eiger", "Alpi"),
  M("Marmolada", 3343, "Dolomiti · Veneto e Trentino", "1864", "La \"regina delle Dolomiti\": è la più alta delle Dolomiti e ha un ghiacciaio.", "Marmolada", "Dolomiti"),
  M("Tre Cime di Lavaredo", 2999, "Dolomiti · Veneto e Alto Adige", "1869 (Cima Grande)", "Tre torri di roccia una accanto all'altra. Qui passa la Lavaredo Ultra Trail!", "Tre Cime di Lavaredo", "Dolomiti"),
  M("Monte Fuji", 3776, "Giappone", "anticamente", "La montagna sacra del Giappone: un vulcano a forma di cono perfetto, con la cima bianca.", "Fuji (vulcano)", "Mondo"),
  M("Cima Carega", 2259, "Piccole Dolomiti · Verona, Vicenza e Trento", "", "La regina delle Piccole Dolomiti, vicino a casa. Sotto c'è il Rifugio Fraccaroli!", "Carega", "Vicino a casa"),
  M("Monte Baldo", 2218, "Prealpi · Lago di Garda", "", "La montagna sopra il lago di Garda: dall'alto si vede tutto il lago. Lo chiamano \"il giardino d'Europa\" per i suoi fiori.", "Monte Baldo", "Vicino a casa"),
];

const P = (name, role, crew, color, fruit, bounty, txt, emoji) => ({ name, big: emoji, lines: [role, crew, fruit ? "Frutto del Diavolo: " + fruit : "Niente frutto del diavolo", bounty ? "Taglia: " + bounty + " berry" : ""].filter(Boolean), text: txt, color });

const ONEPIECE = [
  P("Monkey D. Luffy", "Capitano", "Ciurma di Cappello di Paglia", "#E53935", "Gomu Gomu (corpo di gomma)", "3.000.000.000", "Ha sempre il cappello di paglia e vuole diventare il Re dei Pirati. Si allunga come un elastico e ama la carne!", "👒"),
  P("Roronoa Zoro", "Spadaccino", "Ciurma di Cappello di Paglia", "#2E7D32", "", "1.111.000.000", "Combatte con tre spade, una anche in bocca! Si perde sempre, anche andando dritto.", "⚔️"),
  P("Nami", "Navigatrice", "Ciurma di Cappello di Paglia", "#FB8C00", "", "366.000.000", "Disegna le mappe e capisce il tempo prima di tutti. Usa un bastone che fa i fulmini.", "🍊"),
  P("Usopp", "Cecchino", "Ciurma di Cappello di Paglia", "#8D6E63", "", "500.000.000", "Ha il naso lunghissimo e racconta un sacco di storie. Con la fionda non sbaglia mai.", "🎯"),
  P("Sanji", "Cuoco", "Ciurma di Cappello di Paglia", "#FDD835", "", "1.032.000.000", "Il cuoco della nave: cucina benissimo e combatte solo con i calci.", "🍳"),
  P("Tony Tony Chopper", "Medico", "Ciurma di Cappello di Paglia", "#EC407A", "Hito Hito (diventa umano)", "1.000", "È una renna che ha mangiato un frutto e sa parlare. Ha la taglia più piccola di tutti… perché pensano sia un animaletto!", "🦌"),
  P("Nico Robin", "Archeologa", "Ciurma di Cappello di Paglia", "#5E35B1", "Hana Hana (fa spuntare braccia ovunque)", "930.000.000", "Sa leggere le scritte antiche e conosce la storia segreta del mondo.", "📚"),
  P("Franky", "Carpentiere", "Ciurma di Cappello di Paglia", "#1E88E5", "", "394.000.000", "Un cyborg tutto di metallo: ha costruito la nave Thousand Sunny. Dice sempre \"SUPER!\"", "🤖"),
  P("Brook", "Musicista", "Ciurma di Cappello di Paglia", "#424242", "Yomi Yomi (è tornato in vita)", "383.000.000", "È uno scheletro che suona il violino e ride \"Yohohoho!\"", "💀"),
  P("Jinbe", "Timoniere", "Ciurma di Cappello di Paglia", "#00897B", "", "1.100.000.000", "Un uomo-pesce fortissimo nel karate degli uomini-pesce. Guida la nave.", "🐋"),
  P("Portgas D. Ace", "Fratello di Luffy", "Pirati di Barbabianca", "#F4511E", "Mera Mera (diventa fuoco)", "", "Il fratello maggiore di Luffy: il suo corpo diventa fuoco.", "🔥"),
  P("Shanks il Rosso", "Imperatore", "Pirati del Rosso", "#C62828", "", "4.048.900.000", "Ha regalato il cappello di paglia a Luffy quando era piccolo. Ha i capelli rossi.", "🎩"),
  P("Trafalgar Law", "Capitano e medico", "Pirati Heart", "#FFB300", "Ope Ope (sposta e taglia le cose in una bolla)", "3.000.000.000", "Amico di Luffy, viaggia in un sottomarino giallo.", "💛"),
  P("Barbabianca", "Imperatore", "Pirati di Barbabianca", "#ECEFF1", "Gura Gura (fa i terremoti)", "", "Il pirata più forte del suo tempo, con i baffi bianchi a forma di luna.", "🌙"),
  P("Dracule Mihawk", "Il miglior spadaccino del mondo", "Cross Guild", "#6D4C41", "", "3.590.000.000", "Ha gli occhi da falco e una spada enorme. Zoro vuole batterlo!", "🦅"),
  P("Buggy", "Capitano", "Cross Guild", "#D32F2F", "Bara Bara (si smonta a pezzi)", "3.189.000.000", "Un pirata clown che si divide in pezzi. Fa ridere, ma è diventato famosissimo!", "🤡"),
  P("Marshall D. Teach (Barbanera)", "Imperatore", "Pirati di Barbanera", "#212121", "Yami Yami e Gura Gura", "3.996.000.000", "Il cattivo che ha due frutti del diavolo. Ride sempre \"Zehahaha!\"", "🖤"),
  P("Smoker", "Marine", "Marina", "#90A4AE", "Moku Moku (diventa fumo)", "", "Un marine che insegue sempre Luffy. Ha due sigari in bocca.", "💨"),
];

const SETS = {
  montagne: { title: "🏔 Montagne del mondo", sub: "Nome, altezza e una storia per ognuna · ◀ ▶ per cambiare", color: "#4FC3F7", game: "higher", items: MOUNTAINS },
  onepiece: { title: "🏴‍☠️ One Piece", sub: "I pirati e i loro poteri · ◀ ▶ per cambiare", color: "#E53935", game: "who", items: ONEPIECE },
};

/** Foto di Wikipedia per le montagne (presa una volta e tenuta in memoria nel database). */
async function photos(env, items) {
  const cache = (await env.KV.get("cards_img", "json")) || {};
  let fetched = 0, changed = false;
  for (const it of items) {
    if (!it.wiki || cache[it.wiki] !== undefined || fetched >= 8) continue;
    fetched++;
    try {
      const r = await fetch("https://it.wikipedia.org/api/rest_v1/page/summary/" + encodeURIComponent(it.wiki.replace(/ /g, "_")), { headers: { "user-agent": "MootLab/1.0 (uso familiare)" }, cf: { cacheTtl: 86400 } });
      const j = r.ok ? await r.json() : {};
      cache[it.wiki] = (j.originalimage && j.originalimage.source) || (j.thumbnail && j.thumbnail.source) || "";
      changed = true;
    } catch (e) { /* riprovo la prossima volta */ }
  }
  if (changed) await env.KV.put("cards_img", JSON.stringify(cache));
  return cache;
}

export async function cardsApi(env, set) {
  const S = SETS[set];
  if (!S) return { error: "set non valido" };
  let items = S.items;
  if (set === "montagne") {
    const ph = await photos(env, items).catch(() => ({}));
    items = items.map((x) => ({ ...x, img: (ph[x.wiki] || "").replace(/^http:/, "https:") }));
  }
  return { ...S, items, credit: set === "montagne" ? "Foto: Wikipedia / Wikimedia Commons" : "" };
}
