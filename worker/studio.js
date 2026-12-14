// 📚 Studio di Edo (quasi 5 anni): bandiere, pianeti, lettere, numeri, tabelline, regioni, mondo.
// Poche cose per volta, con immagini grandi e una parola semplice. Stessi dati per TV e PC.

// [codice ISO per la bandiera, nome, capitale, continente, una curiosità facile]
export const FLAGS = [
  ["it", "Italia", "Roma", "Europa", "È a forma di stivale 👢"], ["fr", "Francia", "Parigi", "Europa", "C'è la Torre Eiffel 🗼"],
  ["es", "Spagna", "Madrid", "Europa", "Fa tanto caldo d'estate ☀️"], ["de", "Germania", "Berlino", "Europa", "Ci sono tanti castelli 🏰"],
  ["gb", "Regno Unito", "Londra", "Europa", "Gli autobus sono rossi e alti 🚌"], ["pt", "Portogallo", "Lisbona", "Europa", "Guarda l'oceano 🌊"],
  ["ch", "Svizzera", "Berna", "Europa", "Montagne e cioccolato 🍫"], ["at", "Austria", "Vienna", "Europa", "Si scia tanto ⛷"],
  ["gr", "Grecia", "Atene", "Europa", "Tantissime isole 🏝"], ["nl", "Paesi Bassi", "Amsterdam", "Europa", "Mulini a vento e biciclette 🚲"],
  ["be", "Belgio", "Bruxelles", "Europa", "Patatine e cialde 🧇"], ["ie", "Irlanda", "Dublino", "Europa", "Tutto verde ☘️"],
  ["no", "Norvegia", "Oslo", "Europa", "I fiordi e l'aurora 🌌"], ["se", "Svezia", "Stoccolma", "Europa", "Boschi e laghi 🌲"],
  ["fi", "Finlandia", "Helsinki", "Europa", "Casa di Babbo Natale 🎅"], ["dk", "Danimarca", "Copenaghen", "Europa", "Qui sono nati i LEGO 🧱"],
  ["pl", "Polonia", "Varsavia", "Europa", "Bandiera bianca e rossa"], ["hr", "Croazia", "Zagabria", "Europa", "Mare limpido e scacchi rossi"],
  ["us", "Stati Uniti", "Washington", "America", "La Statua della Libertà 🗽"], ["ca", "Canada", "Ottawa", "America", "La foglia d'acero 🍁"],
  ["mx", "Messico", "Città del Messico", "America", "Piramidi antiche 🛕"], ["br", "Brasile", "Brasilia", "America", "Foresta Amazzonica 🦜"],
  ["ar", "Argentina", "Buenos Aires", "America", "Un sole sulla bandiera ☀️"], ["cl", "Cile", "Santiago", "America", "È lunghissimo e stretto"],
  ["pe", "Perù", "Lima", "America", "I lama 🦙"], ["jp", "Giappone", "Tokyo", "Asia", "Un cerchio rosso come il sole 🔴"],
  ["cn", "Cina", "Pechino", "Asia", "La Grande Muraglia 🧱 e i panda 🐼"], ["in", "India", "Nuova Delhi", "Asia", "Gli elefanti 🐘"],
  ["kr", "Corea del Sud", "Seul", "Asia", "Fanno tanti telefoni 📱"], ["th", "Thailandia", "Bangkok", "Asia", "Templi dorati"],
  ["tr", "Turchia", "Ankara", "Asia", "Luna e stella sulla bandiera 🌙"], ["eg", "Egitto", "Il Cairo", "Africa", "Le piramidi 🐫"],
  ["ma", "Marocco", "Rabat", "Africa", "Il deserto del Sahara 🏜"], ["ke", "Kenya", "Nairobi", "Africa", "Leoni e giraffe 🦁"],
  ["za", "Sudafrica", "Pretoria", "Africa", "Pinguini in Africa! 🐧"], ["ng", "Nigeria", "Abuja", "Africa", "Bandiera verde e bianca"],
  ["au", "Australia", "Canberra", "Oceania", "I canguri 🦘"], ["nz", "Nuova Zelanda", "Wellington", "Oceania", "Più pecore che persone 🐑"],
];

export const PLANETS = [
  ["☀️", "Sole", "È una stella: ci dà luce e caldo", "#ffcc33", 1.4],
  ["⚫", "Mercurio", "Il più vicino al Sole e il più piccolo", "#9c9c9c", 0.38],
  ["🟡", "Venere", "Il più caldo di tutti", "#e8c47a", 0.95],
  ["🌍", "Terra", "Casa nostra: acqua, alberi e animali", "#3c8dde", 1],
  ["🔴", "Marte", "Il pianeta rosso", "#d9572b", 0.53],
  ["🟠", "Giove", "Il più grande di tutti", "#d8a46c", 2.2],
  ["🪐", "Saturno", "Ha degli anelli bellissimi", "#e3cf8c", 1.9],
  ["🔵", "Urano", "Gira tutto sdraiato", "#8fd6e0", 1.4],
  ["🔷", "Nettuno", "Il più lontano, freddo e ventoso", "#3f61d8", 1.35],
  ["🌙", "Luna", "Gira intorno alla Terra", "#d8d8d8", 0.27],
];

export const LETTERS = [
  ["A", "Ape", "🐝"], ["B", "Balena", "🐳"], ["C", "Cane", "🐶"], ["D", "Dinosauro", "🦕"], ["E", "Elefante", "🐘"], ["F", "Fragola", "🍓"],
  ["G", "Gatto", "🐱"], ["H", "Hotel", "🏨"], ["I", "Isola", "🏝"], ["L", "Leone", "🦁"], ["M", "Mela", "🍎"], ["N", "Nave", "🚢"],
  ["O", "Orso", "🐻"], ["P", "Palla", "⚽"], ["Q", "Quadrato", "🟥"], ["R", "Razzo", "🚀"], ["S", "Sole", "☀️"], ["T", "Treno", "🚂"],
  ["U", "Uva", "🍇"], ["V", "Volpe", "🦊"], ["Z", "Zebra", "🦓"], ["J", "Jeep", "🚙"], ["K", "Koala", "🐨"], ["W", "Wurstel", "🌭"],
  ["X", "Xilofono", "🎶"], ["Y", "Yo-yo", "🪀"],
];

export const NUMBERS = ["zero", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove", "dieci", "undici", "dodici", "tredici", "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove", "venti"];

// [regione, capoluogo, una cosa da ricordare]
export const REGIONS = [
  ["Veneto", "Venezia", "Qui c'è Verona, la nostra città! 🏟"], ["Lombardia", "Milano", "Il Duomo"], ["Piemonte", "Torino", "Le Alpi"],
  ["Valle d'Aosta", "Aosta", "La più piccola, piena di montagne"], ["Trentino-Alto Adige", "Trento", "Le Dolomiti e la neve ⛷"],
  ["Friuli-Venezia Giulia", "Trieste", "Il mare e il vento bora"], ["Liguria", "Genova", "Il pesto 🌿"], ["Emilia-Romagna", "Bologna", "Le tagliatelle"],
  ["Toscana", "Firenze", "La torre di Pisa (e i nonni di Lucca)"], ["Umbria", "Perugia", "Il cioccolato"], ["Marche", "Ancona", "Mare e colline"],
  ["Lazio", "Roma", "Il Colosseo"], ["Abruzzo", "L'Aquila", "Gli orsi nel parco 🐻"], ["Molise", "Campobasso", "Piccola e verde"],
  ["Campania", "Napoli", "La pizza 🍕 e il Vesuvio"], ["Puglia", "Bari", "I trulli"], ["Basilicata", "Potenza", "Le case nella roccia di Matera"],
  ["Calabria", "Catanzaro", "La punta dello stivale"], ["Sicilia", "Palermo", "L'isola più grande e il vulcano Etna 🌋"], ["Sardegna", "Cagliari", "Mare bellissimo 🏖"],
];

export function studioApi() {
  return { flags: FLAGS, planets: PLANETS, letters: LETTERS, numbers: NUMBERS, regions: REGIONS };
}
