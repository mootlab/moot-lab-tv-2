// Tornado (allerte NWS, segnalazioni SPC, trombe d'aria in Italia ed Europa dalle notizie)
// e atlante: nazioni e capitali con nomi in italiano.

async function gnews(q, days) {
  try {
    const r = await fetch("https://news.google.com/rss/search?q=" + encodeURIComponent(q + " when:" + days + "d") + "&hl=it&gl=IT&ceid=IT:it", { cf: { cacheTtl: 900 } });
    const x = await r.text();
    const out = [];
    for (const m of x.matchAll(/<item>([\s\S]*?)<\/item>/g)) {
      const g = (t) => ((m[1].match(new RegExp("<" + t + "[^>]*>([\\s\\S]*?)</" + t + ">")) || [])[1] || "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#39;/g, "'").trim();
      let title = g("title");
      const src = g("source");
      if (src && title.endsWith(" - " + src)) title = title.slice(0, -(src.length + 3));
      out.push({ title, link: g("link"), src, at: Date.parse(g("pubDate")) || 0 });
    }
    return out;
  } catch (e) { return []; }
}

const US_STATES = { AL: "Alabama", AR: "Arkansas", AZ: "Arizona", CA: "California", CO: "Colorado", FL: "Florida", GA: "Georgia", IA: "Iowa", IL: "Illinois", IN: "Indiana", KS: "Kansas", KY: "Kentucky", LA: "Louisiana", MI: "Michigan", MN: "Minnesota", MO: "Missouri", MS: "Mississippi", NC: "North Carolina", ND: "North Dakota", NE: "Nebraska", NY: "New York", OH: "Ohio", OK: "Oklahoma", PA: "Pennsylvania", SC: "South Carolina", SD: "South Dakota", TN: "Tennessee", TX: "Texas", VA: "Virginia", WI: "Wisconsin" };

async function spc(day) {
  try {
    const r = await fetch("https://www.spc.noaa.gov/climo/reports/" + day + "_torn.csv", { headers: { "user-agent": "MootLabTV (tv di casa)" }, cf: { cacheTtl: 900 } });
    if (!r.ok) return [];
    const rows = (await r.text()).trim().split("\n").slice(1);
    return rows.map((l) => {
      // Time,F_Scale,Location,County,State,Lat,Lon,Comments
      const p = l.match(/("([^"]*)"|[^,]*)(,|$)/g).map((x) => x.replace(/,$/, "").replace(/^"|"$/g, ""));
      return { time: p[0], scale: p[1], place: p[2], county: p[3], state: US_STATES[p[4]] || p[4], lat: +p[5], lon: +p[6], note: (p[7] || "").slice(0, 200), day };
    }).filter((x) => x.time && !isNaN(x.lat));
  } catch (e) { return []; }
}

async function nws() {
  try {
    const r = await fetch("https://api.weather.gov/alerts/active?event=Tornado%20Warning,Tornado%20Watch", { headers: { "user-agent": "MootLabTV (tv di casa)", accept: "application/geo+json" }, cf: { cacheTtl: 300 } });
    const j = await r.json();
    return (j.features || []).map((f) => ({ event: f.properties.event === "Tornado Warning" ? "Allerta tornado (in corso o imminente)" : "Vigilanza tornado (condizioni favorevoli)", warning: f.properties.event === "Tornado Warning",
      area: f.properties.areaDesc, ends: f.properties.ends || f.properties.expires, sent: f.properties.sent })).slice(0, 30);
  } catch (e) { return []; }
}

export async function tornadoApi(env) {
  const c = await env.KV.get("tornado_cache", "json");
  if (c && Date.now() - c.at < 15 * 60000) return c;
  const [today, yesterday, alerts, it, eu, world] = await Promise.all([spc("today"), spc("yesterday"), nws(),
    gnews("tromba d'aria OR tornado Italia", 10), gnews("tornado Europa OR \"tromba d'aria\" Francia OR Germania OR Spagna", 14), gnews("tornado USA OR Stati Uniti OR mondo", 10)]);
  const seen = new Set();
  const uniq = (l, re) => l.filter((x) => (!re || re.test(x.title)) && !seen.has(x.title.slice(0, 50).toLowerCase()) && seen.add(x.title.slice(0, 50).toLowerCase())).sort((a, b) => b.at - a.at).slice(0, 10);
  const out = { at: Date.now(), alerts, today, yesterday,
    italy: uniq(it, /tromb|tornado/i), europe: uniq(eu, /tornado|tromb/i), world: uniq(world, /tornado/i) };
  await env.KV.put("tornado_cache", JSON.stringify(out), { expirationTtl: 3600 });
  return out;
}

// ---------- atlante ----------
const CAP_IT = { "Rome": "Roma", "London": "Londra", "Paris": "Parigi", "Berlin": "Berlino", "Lisbon": "Lisbona", "Brussels": "Bruxelles", "Athens": "Atene", "Moscow": "Mosca", "Warsaw": "Varsavia", "Prague": "Praga", "Copenhagen": "Copenaghen", "Stockholm": "Stoccolma", "Bucharest": "Bucarest", "Belgrade": "Belgrado", "Kyiv": "Kiev", "Kiev": "Kiev", "Beijing": "Pechino", "New Delhi": "Nuova Delhi", "Cairo": "Il Cairo", "Washington, D.C.": "Washington", "Mexico City": "Città del Messico", "Brasília": "Brasilia", "Algiers": "Algeri", "Tunis": "Tunisi", "Tehran": "Teheran", "Damascus": "Damasco", "Jerusalem": "Gerusalemme", "Riyadh": "Riad", "Bern": "Berna", "Luxembourg": "Lussemburgo", "Valletta": "La Valletta", "Dublin": "Dublino", "Vatican City": "Città del Vaticano", "Ljubljana": "Lubiana", "Zagreb": "Zagabria", "Jakarta": "Giacarta", "Addis Ababa": "Addis Abeba", "Havana": "L'Avana", "Khartoum": "Khartum", "Mogadishu": "Mogadiscio", "Yerevan": "Erevan", "Muscat": "Mascate", "Kuwait City": "Kuwait", "Ulan Bator": "Ulan Bator", "Ulaanbaatar": "Ulan Bator", "Bogotá": "Bogotà", "Asunción": "Asunción", "Chișinău": "Chișinău", "Nicosia": "Nicosia", "Reykjavik": "Reykjavík", "City of San Marino": "San Marino", "Monaco": "Monaco", "Andorra la Vella": "Andorra la Vella", "Vilnius": "Vilnius", "Belmopan": "Belmopan", "Sana'a": "Sana'a", "Abu Dhabi": "Abu Dhabi", "Seoul": "Seul", "Pyongyang": "Pyongyang", "Kathmandu": "Katmandu", "Dhaka": "Dacca", "Kabul": "Kabul", "Tripoli": "Tripoli", "Baghdad": "Baghdad", "Beirut": "Beirut", "Amman": "Amman", "Ankara": "Ankara", "Tbilisi": "Tbilisi", "Baku": "Baku", "Astana": "Astana", "Tashkent": "Tashkent", "Hanoi": "Hanoi", "Manila": "Manila", "Singapore": "Singapore", "Taipei": "Taipei", "Canberra": "Canberra", "Wellington": "Wellington", "Ottawa": "Ottawa", "Lima": "Lima", "Caracas": "Caracas", "Santiago": "Santiago del Cile", "Montevideo": "Montevideo", "Quito": "Quito", "Kinshasa": "Kinshasa", "Pretoria": "Pretoria", "Nairobi": "Nairobi", "Dakar": "Dakar", "Rabat": "Rabat", "Accra": "Accra", "Abuja": "Abuja", "Luanda": "Luanda", "Antananarivo": "Antananarivo", "Bangkok": "Bangkok", "Kuala Lumpur": "Kuala Lumpur", "Islamabad": "Islamabad", "Doha": "Doha", "Minsk": "Minsk", "Sofia": "Sofia", "Skopje": "Skopje", "Tirana": "Tirana", "Podgorica": "Podgorica", "Sarajevo": "Sarajevo", "Bratislava": "Bratislava", "Budapest": "Budapest", "Vienna": "Vienna", "Amsterdam": "Amsterdam", "Oslo": "Oslo", "Helsinki": "Helsinki", "Tallinn": "Tallinn", "Riga": "Riga", "Madrid": "Madrid", "Tokyo": "Tokyo", "Buenos Aires": "Buenos Aires" };

export async function worldApi(env) {
  const c = await env.KV.get("world_atlas", "json");
  if (c && c.list?.length > 150 && Date.now() - c.at < 30 * 86400000) return c;
  let list = [];
  try {
    const r = await fetch("https://restcountries.com/v3.1/all?fields=name,capital,capitalInfo,latlng,translations,flag,area,population,region,subregion,cca3");
    const j = await r.json();
    list = j.map((x) => ({ id: x.cca3, n: x.translations?.ita?.common || x.name?.common, en: x.name?.common, cap: (x.capital || []).map((k) => CAP_IT[k] || k).join(" / "),
      clat: x.capitalInfo?.latlng?.[0] ?? x.latlng?.[0], clon: x.capitalInfo?.latlng?.[1] ?? x.latlng?.[1], lat: x.latlng?.[0], lon: x.latlng?.[1],
      area: Math.round(x.area || 0), pop: x.population || 0, flag: x.flag || "", region: x.region, sub: x.subregion || "" }));
  } catch (e) { }
  if (list.length < 150) {
    try {
      const r = await fetch("https://cdn.jsdelivr.net/npm/world-countries@5/countries.json");
      const j = await r.json();
      list = j.map((x) => ({ id: x.cca3, n: x.translations?.ita?.common || x.name?.common, en: x.name?.common, cap: (x.capital || []).map((k) => CAP_IT[k] || k).join(" / "),
        clat: x.latlng?.[0], clon: x.latlng?.[1], lat: x.latlng?.[0], lon: x.latlng?.[1], area: Math.round(x.area || 0), pop: 0, flag: x.flag || "", region: x.region, sub: x.subregion || "" }));
    } catch (e) { }
  }
  list = list.filter((x) => x.n && x.lat != null).sort((a, b) => a.n.localeCompare(b.n, "it"));
  const out = { at: Date.now(), list };
  if (list.length > 150) await env.KV.put("world_atlas", JSON.stringify(out));
  return out;
}

// ---------- voli più seguiti (Flightradar24) e militari/di Stato vicini (adsb.lol) ----------
const CS_WHY = [
  [/^(AF1|AF2)$/, "🇺🇸 Air Force One / Two: il presidente o il vicepresidente degli Stati Uniti"],
  [/^(SAM|EXEC|SPAR|VENUS)/, "🇺🇸 Volo speciale di Stato USA (ministri, delegazioni, VIP)"],
  [/^IAM(9|3)/, "🇮🇹 Volo di Stato italiano (31° Stormo: governo, Quirinale, trasporti sanitari urgenti)"],
  [/^IAM/, "🇮🇹 Aeronautica Militare italiana"],
  [/^(CTM|FAF|COTAM)/, "🇫🇷 Aeronautica francese / voli di governo"],
  [/^(GAF|GAM)/, "🇩🇪 Luftwaffe / governo tedesco"],
  [/^(RRR|ASCOT|KITTY)/, "🇬🇧 Royal Air Force: trasporti militari o della famiglia reale"],
  [/^(RCH|REACH)/, "🇺🇸 Trasporto militare USA (Air Mobility Command)"],
  [/^NATO|^NAEW/, "🛰 NATO: aereo radar AWACS di sorveglianza"],
  [/^FORTE/, "🛸 Drone spia USA Global Hawk"],
  [/^(JAKE|LAGR|QID|PYTHON|BRIX|TEXAN)/, "⛽ Rifornimento in volo o ricognizione USA"],
  [/^(HOMER|NAVY|PELICAN)/, "⚓ Pattugliatore marittimo (caccia ai sottomarini)"],
  [/^(DUKE|ARMY|PAT)/, "🎖 Ricognizione o trasporto dell'esercito USA"],
  [/^(BAF|NAF|DAF|SUI|SWISS|HAF|PLF|CEF|AME|ASY|CFC|CANFORCE|KAF|RSF|UAF)/, "🎖 Aeronautica militare o volo di Stato straniero"],
  [/^(NOAA|TEAL)/, "🌀 Cacciatori di uragani: volano dentro le tempeste"],
  [/^(MEDEVAC|AMB|HEMS|LIFE)/, "🚑 Trasporto sanitario o elisoccorso"],
];
const TYPE_WHY = [
  [/A380/i, "🐋 Airbus A380, il più grande aereo passeggeri del mondo"], [/747/, "👑 Boeing 747, il Jumbo (sempre più raro)"], [/An-?12[45]|An-?225/i, "🏋️ Antonov gigante da carico"],
  [/Dreamlifter/i, "🐳 Dreamlifter: trasporta pezzi di Boeing 787"], [/Beluga/i, "🐋 Airbus Beluga, cargo a forma di balena"], [/B-?52|Stratofortress/i, "💣 Bombardiere strategico B-52"],
  [/Sentry|AWACS|E-7|Wedgetail/i, "🛰 Aereo radar volante (AWACS)"], [/RC-135|Rivet Joint|Poseidon|P-8/i, "🕵️ Aereo spia / intelligence o caccia ai sottomarini"], [/Global Hawk|Triton|Reaper/i, "🛸 Drone militare"],
  [/KC-|Stratotanker|MRTT|Pegasus/i, "⛽ Aereo cisterna per il rifornimento in volo"], [/C-17|Globemaster|C-5|Galaxy|A400M|Hercules/i, "🎖 Grande cargo militare"],
  [/Gulfstream|Global [0-9]|Falcon|Challenger|Learjet|Citation|Business Jet|BBJ|ACJ/i, "💼 Jet privato: spesso imprenditori, squadre di calcio o celebrità"],
  [/^A38/, "🐋 Airbus A380, il più grande aereo passeggeri"], [/^B74/, "👑 Boeing 747, il Jumbo (sempre più raro)"],
  [/^A124|^A225/, "🏋️ Antonov gigante da carico"], [/^BLCF/, "🐳 Dreamlifter: trasporta pezzi di Boeing 787"], [/^A3ST|^A337/, "🐋 Airbus Beluga, cargo a forma di balena"],
  [/^B52/, "💣 Bombardiere strategico B-52"], [/^B1|^B2/, "💣 Bombardiere strategico USA"], [/^E3|^E7|^E2/, "🛰 Aereo radar volante (AWACS)"],
  [/^K35|^KC|^A330M|^MRTT/, "⛽ Aereo cisterna per il rifornimento in volo"], [/^C17|^C5|^A400|^C130|^C30J/, "🎖 Grande cargo militare"],
  [/^R135|^RC135|^E6|^EP3/, "🕵️ Aereo spia / intelligence elettronica"], [/^Q4|^GLHK|^RQ4|^MQ9/, "🛸 Drone militare"], [/^P8|^P3/, "⚓ Pattugliatore antisommergibile"],
  [/^(F|EUFI|TOR|RFAL|GR4)/, "🛩 Caccia militare"], [/^(GLF|GLEX|GL5T|GL7T|F900|FA7X|FA8X|CL60|CL35|LJ|C68A|C700|E55P|BBJ|B737BBJ|ACJ)/, "💼 Jet privato: spesso imprenditori, squadre di calcio o celebrità"],
];
function whyFollowed(cs, type, sq, fr) {
  const out = [];
  if (sq === "7700") out.push("🚨 Ha dichiarato EMERGENZA (squawk 7700): problema tecnico o malore a bordo");
  else if (sq === "7600") out.push("📻 Ha perso il contatto radio (squawk 7600)");
  else if (sq === "7500") out.push("⚠️ Codice dirottamento (squawk 7500)");
  const C = String(cs || "").toUpperCase().replace(/\s/g, "");
  for (const [re, t] of CS_WHY) if (re.test(C)) { out.push(t); break; }
  const T = String(type || "");
  for (const [re, t] of TYPE_WHY) if (re.test(T) || re.test(T.toUpperCase())) { out.push(t); break; }
  if (fr && /diverted|returning/i.test(fr)) out.push("↩️ Sta rientrando o è stato dirottato su un altro aeroporto");
  if (!out.length) out.push("✈️ Volo di linea molto seguito: di solito per un problema a bordo, un dirottamento su un altro aeroporto, un grosso ritardo o una notizia del momento. Il motivo preciso lo vedi su Flightradar24 (QR)");
  return out;
}

// nazione di registrazione dall'indirizzo ICAO a 24 bit (blocchi assegnati agli Stati)
const HEX_CC = [
  [0x0d0000, 0x0d7fff, "🇲🇽", "Messico"], [0x06a000, 0x06a3ff, "🇶🇦", "Qatar"], [0x100000, 0x1fffff, "🇷🇺", "Russia"], [0x300000, 0x33ffff, "🇮🇹", "Italia"],
  [0x340000, 0x37ffff, "🇪🇸", "Spagna"], [0x380000, 0x3bffff, "🇫🇷", "Francia"], [0x3c0000, 0x3fffff, "🇩🇪", "Germania"], [0x400000, 0x43ffff, "🇬🇧", "Regno Unito"],
  [0x440000, 0x447fff, "🇦🇹", "Austria"], [0x448000, 0x44ffff, "🇧🇪", "Belgio"], [0x458000, 0x45ffff, "🇩🇰", "Danimarca"], [0x460000, 0x467fff, "🇫🇮", "Finlandia"],
  [0x468000, 0x46ffff, "🇬🇷", "Grecia"], [0x470000, 0x477fff, "🇭🇺", "Ungheria"], [0x478000, 0x47ffff, "🇳🇴", "Norvegia"], [0x480000, 0x487fff, "🇳🇱", "Paesi Bassi"],
  [0x488000, 0x48ffff, "🇵🇱", "Polonia"], [0x490000, 0x497fff, "🇵🇹", "Portogallo"], [0x498000, 0x49ffff, "🇨🇿", "Rep. Ceca"], [0x4a0000, 0x4a7fff, "🇷🇴", "Romania"],
  [0x4a8000, 0x4affff, "🇸🇪", "Svezia"], [0x4b0000, 0x4b7fff, "🇨🇭", "Svizzera"], [0x4b8000, 0x4bffff, "🇹🇷", "Turchia"], [0x4ca000, 0x4cafff, "🇮🇪", "Irlanda"],
  [0x4d0000, 0x4d03ff, "🇱🇺", "Lussemburgo"], [0x4d2000, 0x4d23ff, "🇲🇹", "Malta"], [0x501c00, 0x501fff, "🇭🇷", "Croazia"], [0x505c00, 0x505fff, "🇸🇮", "Slovenia"],
  [0x508000, 0x50ffff, "🇺🇦", "Ucraina"], [0x710000, 0x717fff, "🇸🇦", "Arabia Saudita"], [0x738000, 0x73ffff, "🇮🇱", "Israele"], [0x780000, 0x7bffff, "🇨🇳", "Cina"],
  [0x7c0000, 0x7fffff, "🇦🇺", "Australia"], [0x800000, 0x83ffff, "🇮🇳", "India"], [0x840000, 0x87ffff, "🇯🇵", "Giappone"], [0x896000, 0x896fff, "🇦🇪", "Emirati Arabi"],
  [0xa00000, 0xafffff, "🇺🇸", "Stati Uniti"], [0xc00000, 0xc3ffff, "🇨🇦", "Canada"], [0xe40000, 0xe7ffff, "🇧🇷", "Brasile"],
];
function country(hex) {
  const n = parseInt(String(hex || "").replace(/^~/, ""), 16);
  if (isNaN(n)) return null;
  for (const [a, b, f, nm] of HEX_CC) if (n >= a && n <= b) return { flag: f, country: nm };
  return null;
}

/** Aereo in volo con quel nominativo su adsb.lol: indirizzo, immatricolazione, modello, proprietario/operatore. */
async function byCallsign(cs) {
  if (!cs) return null;
  try {
    const r = await fetch("https://api.adsb.lol/v2/callsign/" + encodeURIComponent(cs), { cf: { cacheTtl: 60 } });
    const j = await r.json();
    const x = (j.ac || [])[0];
    return x ? { hex: x.hex, reg: x.r || "", type: x.t || "", desc: x.desc || "", owner: x.ownOp || "", year: x.year || "", lat: x.lat, lon: x.lon, alt: x.alt_baro } : null;
  } catch (e) { return null; }
}

async function fr24Top() {
  try {
    const r = await fetch("https://www.flightradar24.com/flights/most-tracked", { headers: { "user-agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36", accept: "application/json", referer: "https://www.flightradar24.com/" } });
    if (!r.ok) return { err: "HTTP " + r.status, list: [] };
    const j = await r.json();
    const base = (j.data || []).slice(0, 12);
    const extra = await Promise.all(base.map((x) => byCallsign(x.callsign)));
    return { list: base.map((x, i) => ({ ...(extra[i] ? { hex: extra[i].hex, reg: extra[i].reg, owner: extra[i].owner, year: extra[i].year, desc: extra[i].desc, ...(country(extra[i].hex) || {}) } : {}), id: x.flight_id, flight: x.flight || "", cs: x.callsign || "", sq: x.squawk || "", clicks: x.clicks || 0,
      from: [x.from_city, x.from_iata].filter(Boolean).join(" "), to: [x.to_city, x.to_iata].filter(Boolean).join(" "), model: x.model || "", type: x.type || "",
      url: "https://www.flightradar24.com/" + encodeURIComponent(x.callsign || x.flight || "") + "/" + (x.flight_id || ""),
      why: whyFollowed(x.callsign, [x.type, x.model].join(" "), x.squawk) })) };
  } catch (e) { return { err: String(e.message || e), list: [] }; }
}

async function milNear() {
  try {
    const r = await fetch("https://api.adsb.lol/v2/mil", { cf: { cacheTtl: 60 } });
    const j = await r.json();
    const d = (x) => Math.hypot((x.lat - 45.4) * 111, (x.lon - 10.9) * 111 * 0.7);
    return (j.ac || []).filter((x) => x.lat > 34 && x.lat < 58 && x.lon > -12 && x.lon < 32 && x.alt_baro !== "ground")
      .sort((a, b) => d(a) - d(b)).slice(0, 15)
      .map((x) => ({ ...(country(x.hex) || {}), owner: x.ownOp || "", year: x.year || "", hex: x.hex, cs: (x.flight || "").trim() || x.r || x.hex, reg: x.r || "", type: x.t || "", desc: x.desc || "", lat: x.lat, lon: x.lon, alt: x.alt_baro, km: Math.round(d(x)), sq: x.squawk || "",
        url: "https://adsb.lol/?icao=" + x.hex, why: whyFollowed((x.flight || "").trim(), [x.t, x.desc].join(" "), x.squawk) }));
  } catch (e) { return []; }
}

export async function hotFlightsApi(env) {
  const c = await env.KV.get("hotflights", "json");
  if (c && Date.now() - c.at < 90000) return c;
  const [top, mil] = await Promise.all([fr24Top(), milNear()]);
  const out = { at: Date.now(), top: top.list, topErr: top.err || "", mil };
  await env.KV.put("hotflights", JSON.stringify(out), { expirationTtl: 900 });
  return out;
}
