// 📺 Schede dei programmi che seguiamo (Sky e TV8): conduttori, edizione, quando inizia e finisce, ultima puntata,
// dove girano le esterne (se passano da Verona lo scrivo). Informazioni pubbliche: i valori di partenza stanno qui,
// il guardiano mensile li aggiorna in D1 ("tv_shows"), che ha sempre la precedenza.

export const TV_SHOWS = [
  { id: "masterchef", q: "masterchef", emoji: "👨‍🍳", title: "MasterChef Italia", edition: "16ª edizione (2026-27)", channel: "Sky Uno · NOW · in chiaro su TV8 dopo qualche giorno",
    day: "giovedì 21:15", night: 4, hosts: "Giudici: Bruno Barbieri, Antonino Cannavacciuolo, Giorgio Locatelli", start: "2026-12-10", end: "2027-02-25", episodes: 12,
    about: "Il talent di cucina per cuochi amatoriali. Si parte con i Live Cooking e i Golden Pass, poi la Masterclass con Mystery Box, Invention Test, esterne e Pressure Test. Tema di quest'anno: \"la cucina parla\".",
    outdoor: "Le esterne cambiano ogni anno. Verona c'entra: nella scorsa edizione la semifinale si è giocata nel ristorante dello chef tristellato Giancarlo Perbellini.",
    news: "MasterChef Italia 2026" },
  { id: "borghese", q: "alessandro borghese", alt: ["4 ristoranti"], emoji: "🍝", title: "Alessandro Borghese – 4 Ristoranti", edition: "nuova stagione in preparazione", channel: "Sky Uno · NOW · repliche su TV8",
    day: "di solito domenica 21:15", hosts: "Alessandro Borghese", start: "", startNote: "Riprese iniziate in Maremma: uscita attesa nel 2027, data non ancora annunciata", end: "",
    about: "Quattro ristoratori di una zona si sfidano: si ospitano a vicenda e si danno i voti, Borghese assegna il suo e può ribaltare tutto.",
    outdoor: "Ogni puntata è una città o una zona. In passato ha fatto tappa anche sul lago di Garda (riva trentina). Se arriva a Verona o provincia lo trovi qui.",
    news: "\"4 Ristoranti\" Borghese" },
  { id: "incubo", q: "cucine da incubo", emoji: "🔥", title: "Cucine da incubo", edition: "stagione 2026 (anche all'estero)", channel: "Sky Uno · NOW · repliche su TV8 e Cielo",
    day: "in prima serata", hosts: "Antonino Cannavacciuolo", start: "2026-09-07", end: "",
    about: "Cannavacciuolo entra in un ristorante in crisi, prova il menù, capisce cosa non va e in pochi giorni lo rimette in piedi: menù nuovo, locale rifatto, squadra rimotivata.",
    outdoor: "Nell'ultima stagione le missioni sono uscite dall'Italia, in un contesto internazionale. Le tappe italiane recenti: Prato, Milano e dintorni.",
    news: "\"Cucine da incubo\" Cannavacciuolo" },
  { id: "gomorra", q: "gomorra", emoji: "🎬", title: "Gomorra – Le origini", edition: "1ª stagione (6 episodi) · 2ª e 3ª in scrittura", channel: "Sky Atlantic · NOW",
    day: "venerdì", hosts: "Regia e showrunner: Marco D'Amore · con Luca Lubrano (Pietro Savastano da giovane)", start: "2026-01-09", end: "2026-02-06",
    about: "Il prequel di Gomorra – La serie: Napoli, 1977, l'adolescenza di Pietro Savastano a Secondigliano, prima di diventare il boss.",
    outdoor: "Girata a Napoli.", news: "\"Gomorra - Le origini\" seconda stagione" },
  { id: "pechino", q: "pechino express", emoji: "🎒", title: "Pechino Express 2027 – Sud America", edition: "nuova edizione · 10 coppie", channel: "Sky Uno · NOW",
    day: "giovedì 21:15 (come gli anni scorsi)", night: 4, hosts: "Costantino della Gherardesca", start: "", startNote: "Nel 2027, data non ancora annunciata (le ultime edizioni sono partite a marzo)", end: "",
    about: "Adventure game a coppie con un euro al giorno, autostop e prove. Quest'anno da ovest a est del Sud America: Cile, Argentina e Brasile. Tra le coppie: Elisabetta e Marzia Gregoraci, Rocco Siffredi e Rózsa Tassi, Andrew Howe e Tommaso Marino.",
    outdoor: "Tutta in esterna: Cile → Argentina → Brasile.", news: "\"Pechino Express\" 2027" },
];

const romeISO = (d = new Date()) => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(d);
const days = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / 864e5);

export async function tvShowsApi(env) {
  const over = (await env.KV.get("tv_shows", "json")) || {};
  const today = romeISO();
  const list = TV_SHOWS.map((s) => ({ ...s, ...(over[s.id] || {}) })).concat(Object.values(over).filter((x) => x && x.id && !TV_SHOWS.some((s) => s.id === x.id)));
  for (const s of list) {
    s.state = s.end && s.end < today ? "finita" : s.start && s.start > today ? "in arrivo" : s.start ? "in onda" : "annunciata";
    s.inDays = s.start && s.start > today ? days(today, s.start) : null;
    s.countdown = s.inDays != null ? (s.inDays === 1 ? "domani inizia " : `tra ${s.inDays} giorni inizia `) + s.title : "";
  }
  return { at: Date.now(), today, shows: list, updated: over._at || null };
}

/** Dal PC: correggere date, conduttori, ultima puntata, note sulle esterne. */
export async function tvShowsEdit(env, b) {
  const over = (await env.KV.get("tv_shows", "json")) || {};
  const id = String(b.id || "").replace(/[^a-z0-9_]/gi, "").slice(0, 30);
  if (!id) return { ok: false, msg: "Programma non valido" };
  const cur = over[id] || {};
  for (const k of ["title", "edition", "channel", "day", "hosts", "start", "startNote", "end", "last", "about", "outdoor", "news", "emoji", "q"]) if (typeof b[k] === "string") cur[k] = b[k].slice(0, 600);
  cur.id = id;
  over[id] = cur;
  over._at = Date.now();
  await env.KV.put("tv_shows", JSON.stringify(over));
  return { ok: true, msg: "Scheda aggiornata" };
}
