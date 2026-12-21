// Utili in città (Verona Live): antismog e ZTL, pronto soccorso e guardia medica, rifiuti, autovelox,
// numeri utili, tragitto casa-lavoro e tabellone treni via proxy. I dati personali (tragitto, giorni
// dei rifiuti, veicoli) stanno solo nel KV, mai nel codice.

const ROME = "Europe/Rome";

export function romeParts(d = new Date()) {
  const f = new Intl.DateTimeFormat("en-GB", { timeZone: ROME, year: "numeric", month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit", weekday: "short", hour12: false });
  const p = Object.fromEntries(f.formatToParts(d).map((x) => [x.type, x.value]));
  const wd = { Mon: 1, Tue: 2, Wed: 3, Thu: 4, Fri: 5, Sat: 6, Sun: 7 }[p.weekday];
  return { y: +p.year, m: +p.month, d: +p.day, hh: +p.hour % 24, mm: +p.minute, wd, iso: `${p.year}-${p.month}-${p.day}` };
}

function easter(y) {
  const a = y % 19, b = Math.floor(y / 100), c = y % 100, d = Math.floor(b / 4), e = b % 4, f = Math.floor((b + 8) / 25), g = Math.floor((b - f + 1) / 3);
  const h = (19 * a + b - d - g + 15) % 30, i = Math.floor(c / 4), k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, m = Math.floor((a + 11 * h + 22 * l) / 451);
  const month = Math.floor((h + l - 7 * m + 114) / 31), day = ((h + l - 7 * m + 114) % 31) + 1;
  return new Date(Date.UTC(y, month - 1, day));
}

function holiday(p) {
  const md = String(p.m).padStart(2, "0") + "-" + String(p.d).padStart(2, "0");
  if (["01-01", "01-06", "04-25", "05-01", "06-02", "08-15", "11-01", "12-08", "12-25", "12-26", "05-21"].includes(md)) return true; // 21/5 San Zeno, patrono
  const e = easter(p.y);
  e.setUTCDate(e.getUTCDate() + 1);
  return e.getUTCMonth() + 1 === p.m && e.getUTCDate() === p.d;
}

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
    return out.sort((a, b) => b.at - a.at);
  } catch (e) { return []; }
}

// ---------- antismog ----------
const SMOG_RULES = {
  verde: "Fermi lun-ven 8:30-19:30: benzina Euro 0-1, diesel Euro 0-4, GPL/metano Euro 0-1, moto Euro 0",
  arancio: "Fermi lun-ven 8:30-19:30: benzina, GPL e metano Euro 0-2, diesel auto Euro 0-5, diesel merci Euro 0-4",
  rosso: "Come arancio, in più i diesel merci fino a Euro 5 (e stop a riscaldamento a legna ≤ 3 stelle)",
};

function blocked(v, level) {
  const fuel = String(v.fuel || "").toLowerCase();
  const e = v.euro;
  if (!fuel || e == null) return null; // non so
  if (v.kind === "moto") return e <= 0;
  const diesel = fuel.includes("diesel") || fuel.includes("gasolio");
  const gas = fuel.includes("gpl") || fuel.includes("metano");
  if (level === "verde") return diesel ? e <= 4 : e <= 1;
  return diesel ? e <= 5 : e <= 2; // arancio e rosso per le auto
}

async function smog(env, family) {
  const p = romeParts();
  const season = p.m >= 10 || p.m <= 4;
  const workday = p.wd <= 5 && !holiday(p);
  const hm = p.hh * 100 + p.mm;
  const now = season && workday && hm >= 830 && hm < 1930;
  // stima ARPAV: giorni consecutivi sopra 50 µg/m³ di PM10 (4 = arancio, 10 = rosso)
  let est = "verde", streak = 0, days = [];
  try {
    const r = await fetch("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=45.4384&longitude=10.9916&hourly=pm10&past_days=14&forecast_days=2&timezone=Europe%2FRome", { cf: { cacheTtl: 1800 } });
    const j = await r.json();
    const by = {};
    (j.hourly?.time || []).forEach((t, i) => { const v = j.hourly.pm10[i]; if (v != null) (by[t.slice(0, 10)] ||= []).push(v); });
    days = Object.keys(by).sort().map((d) => ({ d, v: Math.round(by[d].reduce((s, x) => s + x, 0) / by[d].length) }));
    const upto = days.filter((x) => x.d <= p.iso);
    for (let i = upto.length - 1; i >= 0 && upto[i].v > 50; i--) streak++;
    est = streak >= 10 ? "rosso" : streak >= 4 ? "arancio" : "verde";
  } catch (e) { }
  // conferma dalle notizie (il Comune e i giornali riportano il semaforo ARPAV)
  let news = null;
  const items = await gnews("Verona smog PM10 semaforo OR allerta OR livello", 5);
  for (const it of items) {
    const t = it.title.toLowerCase();
    if (!/verona/.test(t) || !/(pm10|smog|semaforo|allerta|polveri)/.test(t)) continue;
    const lv = /rosso|livello 2/.test(t) ? "rosso" : /arancio|livello 1/.test(t) ? "arancio" : /verde|rientr|revoc|cessat/.test(t) ? "verde" : null;
    if (lv) { news = { level: lv, title: it.title, src: it.src, at: it.at }; break; }
  }
  const level = news && Date.now() - news.at < 4 * 86400000 ? news.level : est;
  const cars = ((await env.KV.get("veicoli", "json")) || []).filter((v) => !family || v.who === "genitori");
  const verdict = cars.map((v) => {
    const b = blocked(v, level);
    const atOrange = blocked(v, "arancio");
    return { name: v.name, kind: v.kind, fuel: v.fuel || "", euro: v.euro, guess: !!v.guess, blocked: b, note: v.note || "", who: v.who || "",
      rule: b == null ? "" : atOrange ? (blocked(v, "verde") ? "ferma con ogni colore" : "va col verde, ferma con arancio e rosso") : "va sempre",
      text: b == null ? "dimmi alimentazione e classe Euro" : b ? (season ? "❌ fermo nelle ore del blocco" : "❌ sarebbe fermo (fuori stagione ora)") : "✅ può circolare" };
  });
  const anyBlocked = verdict.some((v) => v.blocked === true);
  const unknown = verdict.some((v) => v.blocked == null);
  const stopped = verdict.filter((v) => v.blocked === true).map((v) => v.name.split(" (")[0]);
  const forUs = !season ? "Ora non ci sono blocchi: le limitazioni valgono dal 1° ottobre al 30 aprile."
    : anyBlocked ? "Sì: " + stopped.join(" e ") + (stopped.length > 1 ? " sono ferme" : " è ferma") + " lun-ven 8:30-19:30. " + (family ? "" : "Usa il Beverly o il bus; parcheggiate prima delle 8:30 possono restare ferme, ma non guidarle fino alle 19:30.")
    : unknown ? "Lo scooter va. Per le auto mi servono alimentazione e classe Euro per dirtelo con certezza."
    : "No, per noi oggi nessun problema: tutti i nostri mezzi possono circolare.";
  return { level, estimated: !(news && Date.now() - news.at < 4 * 86400000), streak, days: days.slice(-9), news, season, workday, now, rules: SMOG_RULES, current: SMOG_RULES[level], cars: verdict, forUs,
    hours: "Lun-ven 8:30-19:30, festivi esclusi · 1 ottobre - 30 aprile · stazione ARPAV di riferimento: Giarol Grande",
    source: "https://www.comune.verona.it/" };
}

const ZTL = {
  title: "ZTL Città Antica",
  lines: [
    "Niente più fasce libere dal 28 ottobre 2024: con l'auto si entra solo con permesso o prenotazione (app Tap&Park o portale Citypass, max 4 ingressi al mese).",
    "Prenotabile lun-ven 10-18 e 20-23 · sabato e festivi 10-13:30.",
    "Moto, scooter e ciclomotori entrano liberi (ma non sulle nuove corsie riservate di Piazza Bra).",
    "Nuovi varchi in sanzione: Piazza Bra, Ponte Aleardi, Ponte Navi, Via San Paolo (dal 21/9/2026) e ZTL Santo Stefano a Veronetta (dal 19/10/2026).",
    "Multa per ingresso senza permesso: da 83 a 332 € più spese.",
  ],
  forUs: "Per noi: con il Beverly entri; con Mitsubishi e Fiesta in centro serve prenotare l'ingresso.",
};

const PS = [
  { name: "Pronto Soccorso Borgo Trento", sub: "Ospedale Maggiore · P.le Stefani 1", lat: 45.4498, lon: 10.9928, tel: "", kind: "Generale · trauma center" },
  { name: "Pronto Soccorso Pediatrico", sub: "Ospedale della Donna e del Bambino · Borgo Trento", lat: 45.4489, lon: 10.9912, tel: "", kind: "Bambini" },
  { name: "Pronto Soccorso Borgo Roma", sub: "Policlinico G.B. Rossi · P.le Scuro 10", lat: 45.4036, lon: 10.9997, tel: "", kind: "Generale" },
  { name: "Pronto Soccorso Negrar", sub: "IRCCS Sacro Cuore Don Calabria", lat: 45.5268, lon: 10.9427, tel: "", kind: "Generale" },
];

const GUARDIA = {
  lines: [
    "Guardia medica (continuità assistenziale): chiama il 116117, gratuito e attivo 24 ore su 24 in tutto il Veneto.",
    "Il medico di guardia copre le notti feriali (20-8), il weekend e i festivi; ti consiglia, ti visita o ti manda dove serve.",
    "Farmaco Pronto 045 509892: consegna a casa i farmaci prescritti dalla guardia medica (notti feriali e weekend).",
    "Per un'urgenza vera: 112 o 118, non aspettare.",
  ],
};

const NUMBERS = [
  { name: "Emergenze", tel: "112", note: "Numero unico, sempre" },
  { name: "Ambulanza", tel: "118", note: "Verona Emergenza" },
  { name: "Guardia medica", tel: "116117", note: "24 ore, gratuito" },
  { name: "Vigili del Fuoco", tel: "115", note: "" },
  { name: "Polizia", tel: "113", note: "" },
  { name: "Polizia Locale Verona", tel: "0458078411", note: "tasto 1 per le emergenze" },
  { name: "Farmaco Pronto", tel: "045509892", note: "farmaci della guardia medica a casa" },
  { name: "Acque Veronesi · guasti", tel: "800734300", note: "pronto intervento, sempre" },
  { name: "Acque Veronesi · info", tel: "800735300", note: "lun-ven 8-20, sab 8-13" },
  { name: "Comune di Verona · URP", tel: "800202525", note: "lun-ven 9-13, mar e gio 15-17" },
  { name: "Sportello Sì (servizi sociali)", tel: "800085570", note: "lun-ven 9-13" },
];

const WD = ["", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato", "domenica"];

async function waste(env, family) {
  const all = (await env.KV.get("rifiuti", "json")) || {};
  const p = romeParts();
  const tomorrow = (p.wd % 7) + 1;
  // all.sera[who] = true: il camion passa la SERA TARDI del giorno indicato (bidone fuori dal pomeriggio di quel giorno).
  // Altrimenti il giorno indicato è quello del ritiro al mattino e il bidone va fuori la sera prima.
  // "tomorrow" resta il nome del campo per "cosa va fuori stasera" (lo usano TV, PC e bot).
  const sera = all.sera || {};
  const mk = (who, label) => {
    const m = {};
    for (const k of Object.keys(all[who] || {})) if (/^[1-7]$/.test(k)) m[k] = all[who][k];
    const week = Object.keys(m).sort((a, b) => ((+a + 6) % 7) - ((+b + 6) % 7)).map((d) => ({ wd: +d, day: WD[+d], what: m[d] }));
    const same = !!sera[who];
    return { who, label, week, sameDay: same, today: same ? "" : m[p.wd] || "", tomorrow: (same ? m[p.wd] : m[tomorrow]) || "", when: same ? "passano stasera tardi" : "domani passa il ritiro", set: week.length > 0 };
  };
  const out = family ? [mk("genitori", "A casa vostra")] : [mk("casa", "A casa nostra"), mk("genitori", "Dai miei")];
  // AMIA: i bidoni si espongono la sera prima
  const evening = p.hh >= 17;
  const casaSame = !family && sera.casa;
  return { places: out, evening, hint: casaSame ? "A casa nostra il camion passa la sera tardi del giorno di ritiro: il bidone si mette fuori dal pomeriggio di quel giorno." : "Bidoni fuori la sera prima del ritiro." };
}

// Photored (passaggio col rosso) attivi a Verona: 4 da luglio 2025, il 5° da maggio 2026
const PHOTORED = [
  { name: "Corso Venezia · svolta per Porto San Pancrazio", sub: "direzione centro / Porta Vescovo", q: "Via Porto San Michele, Verona", since: "luglio 2025" },
  { name: "Corso Venezia · incrocio via Porto San Michele", sub: "direzione San Michele / via Unità d'Italia", q: "Via Porto San Michele, Verona", since: "maggio 2026", isNew: true },
  { name: "Via Barana · Porta Vescovo", sub: "incrocio: a sinistra verso il centro, a destra Borgo Venezia", q: "Via Barana, Verona", since: "luglio 2025" },
  { name: "Viale Colombo · via Da Vico", sub: "zona San Zeno / Ponte Catena", q: "Via Da Vico, Verona", since: "luglio 2025" },
  { name: "Via Faccio · Breccia Cappuccini", sub: "incrocio semaforico", q: "Via Franco Faccio, Verona", since: "luglio 2025" },
];

async function geocode(env, q) {
  const k = "geo_" + q.toLowerCase().replace(/[^a-z0-9]+/g, "_").slice(0, 80);
  const c = await env.KV.get(k, "json");
  if (c) return c.lat ? c : null;
  try {
    const r = await fetch("https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=it&q=" + encodeURIComponent(q), { headers: { "user-agent": "MootLabTV/2 (tv di casa, Verona)" } });
    const j = await r.json();
    const g = j && j[0] ? { lat: +(+j[0].lat).toFixed(5), lon: +(+j[0].lon).toFixed(5) } : { lat: 0 };
    await env.KV.put(k, JSON.stringify(g), { expirationTtl: g.lat ? 90 * 86400 : 7 * 86400 });
    return g.lat ? g : null;
  } catch (e) { return null; }
}

async function osmCameras(env) {
  let c = await env.KV.get("osm_speedcams", "json");
  if (!c || Date.now() - c.at > 7 * 86400000) {
    try {
      const q = "[out:json][timeout:25];(node[highway=speed_camera](around:14000,45.438,10.993);node[enforcement=maxspeed](around:14000,45.438,10.993););out body 80;";
      let j = null;
      for (const ep of ["https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter", "https://maps.mail.ru/osm/tools/overpass/api/interpreter"]) {
        try {
          const r = await fetch(ep, { method: "POST", body: "data=" + encodeURIComponent(q), headers: { "content-type": "application/x-www-form-urlencoded", "user-agent": "MootLabTV/2 (tv di casa, Verona)" } });
          if (r.ok) { j = await r.json(); if (j && j.elements) break; }
        } catch (e) { }
      }
      if (!j || !j.elements) throw new Error("overpass");
      const old = new Map(((c && c.list) || []).map((x) => [x.lat + "," + x.lon, x]));
      const list = (j.elements || []).filter((e) => e.lat).map((e) => old.get(e.lat + "," + e.lon) || { lat: e.lat, lon: e.lon, max: e.tags?.maxspeed || "", name: e.tags?.name || e.tags?.description || "", dir: e.tags?.direction || "" });
      c = { at: Date.now(), list };
    } catch (e) { if (!c) return []; }
  }
  // nome della via: pochi alla volta (limite di richieste del Worker e regola di Nominatim), si completa nei giri successivi
  let done = 0;
  for (const x of c.list) {
    if (x.street !== undefined || done >= 4) continue;
    try {
      const rr = await fetch("https://nominatim.openstreetmap.org/reverse?format=json&zoom=17&lat=" + x.lat + "&lon=" + x.lon, { headers: { "user-agent": "MootLabTV/2 (tv di casa, Verona)" } });
      const ad = (await rr.json()).address || {};
      x.street = ad.road || x.name || "";
      x.area = ad.suburb || ad.quarter || ad.village || ad.town || ad.city || "";
    } catch (e) { x.street = x.name || ""; }
    done++;
  }
  await env.KV.put("osm_speedcams", JSON.stringify(c));
  return c.list;
}

const STREET_RE = /\b((?:[Vv]ia|[Vv]iale|[Cc]orso|[Ss]trada|[Ss]tradone|[Ll]ungadige|[Cc]irconvallazione|[Tt]angenziale|[Pp]iazzale|[Ll]argo)\s+[A-ZÀ-Ü][\wÀ-ü'’.]*(?:\s+(?:d[ei'’]l?l?[aeo]?|di|della|dei|degli|San|Santa|[A-ZÀ-Ü][\wÀ-ü'’.]*)){0,4})/;

async function speed(env) {
  const a = await gnews("autovelox Verona", 8);
  const b = await gnews("autovelox Veneto postazioni settimana", 8);
  const seen = new Set(), list = [];
  for (const it of [...a, ...b]) {
    const k = it.title.toLowerCase().slice(0, 60);
    if (seen.has(k) || !/autovelox|velocit|tutor|telelaser/i.test(it.title)) continue;
    seen.add(k);
    const m = it.title.match(STREET_RE);
    if (m && /verona/i.test(it.title)) {
      it.street = m[1];
      const g = await geocode(env, m[1] + ", Verona");
      if (g) { it.lat = g.lat; it.lon = g.lon; }
    }
    list.push(it);
  }
  const red = [];
  for (const p of PHOTORED) {
    const g = await geocode(env, p.q);
    red.push({ ...p, lat: g?.lat, lon: g?.lon });
  }
  const fixed = await osmCameras(env);
  return { list: list.slice(0, 12), red, fixed,
    note: "La Polizia Stradale pubblica ogni settimana le postazioni mobili (A4, A22, statali); la Polizia Locale aggiunge controlli in città col Telelaser. Rispetta i limiti sempre.",
    redNote: "Photored: fotografano chi passa col rosso, giorno e notte. Multa da circa 167 € e 6 punti in meno sulla patente.",
    fixedNote: "Autovelox e tutor fissi mappati su OpenStreetMap entro 14 km: posizioni indicative, controlla sempre la segnaletica." };
}

async function strike() {
  const it = await gnews("sciopero ATV Verona autobus", 7);
  const s = it.find((x) => /sciopero/i.test(x.title) && /atv|verona|bus|trasport/i.test(x.title));
  return s ? { title: s.title, src: s.src, at: s.at } : null;
}

async function rainMorning() {
  try {
    const r = await fetch("https://api.open-meteo.com/v1/forecast?latitude=45.44&longitude=11.0&hourly=precipitation_probability,precipitation&forecast_days=2&timezone=Europe%2FRome", { cf: { cacheTtl: 1800 } });
    const j = await r.json();
    const p = romeParts();
    const target = p.hh >= 9 ? (() => { const d = new Date(Date.now() + 86400000); return romeParts(d).iso; })() : p.iso;
    let max = 0;
    (j.hourly?.time || []).forEach((t, i) => { if (t.startsWith(target) && +t.slice(11, 13) >= 6 && +t.slice(11, 13) <= 8) max = Math.max(max, j.hourly.precipitation_probability[i] || 0); });
    return { day: target, prob: max };
  } catch (e) { return null; }
}

export async function cityApi(env, family) {
  const key = "city_cache_" + (family ? "f" : "o");
  const c = await env.KV.get(key, "json");
  if (c && Date.now() - c.at < 10 * 60000) return c;
  const [sm, ws, sp, st, rain] = await Promise.all([smog(env, family), waste(env, family), speed(env), strike(), rainMorning()]);
  const commute = family ? null : await env.KV.get("commute", "json");
  const busTimes = family ? null : await env.KV.get("bus_times", "json"); // orari della palina inseriti dal PC
  const out = { at: Date.now(), smog: sm, ztl: ZTL, ps: PS, guardia: GUARDIA, numbers: NUMBERS, waste: ws, speed: sp, commute, busTimes, strike: st, rain };
  await env.KV.put(key, JSON.stringify(out), { expirationTtl: 3600 });
  return out;
}

/** Promemoria Telegram alle 18 (una volta) a Cri e Giulia: cosa mettere fuori stasera. */
export async function wasteReminder(env, tgSend, tgGiulia) {
  const p = romeParts();
  if (p.hh !== 18) return;
  const flag = "waste_sent_" + p.iso;
  if (await env.KV.get(flag)) return;
  const all = (await env.KV.get("rifiuti", "json")) || {};
  const same = !!(all.sera || {}).casa;
  const tomorrow = (p.wd % 7) + 1;
  const what = (all.casa || {})[same ? p.wd : tomorrow];
  if (!what) return;
  await env.KV.put(flag, "1", { expirationTtl: 86400 });
  const msg = same ? `♻️ <b>Stasera fuori la ${String(what).toLowerCase()}</b>: passano stasera tardi a ritirarla.` : `♻️ <b>Stasera fuori la ${String(what).toLowerCase()}</b>: domani ${WD[tomorrow]} passa il ritiro.`;
  await tgSend(env, msg);
  if (tgGiulia) await tgGiulia(env, msg).catch(() => {});
}

// ---------- treni: tabellone ufficiale RFI (tutti i treni, Italo compreso) ----------
const RFI_ID = { pn: "3025", pv: "3027" };
const strip = (h) => String(h || "").replace(/<[^>]+>/g, " ").replace(/&#39;/g, "'").replace(/&quot;/g, '"').replace(/&amp;/g, "&").replace(/\s+/g, " ").trim();

async function rfiBoard(id, arrivals) {
  const r = await fetch("https://iechub.rfi.it/ArriviPartenze/ArrivalsDepartures/Monitor?placeId=" + id + "&arrivals=" + (arrivals ? "True" : "False"),
    { headers: { "user-agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131 Safari/537.36", "accept-language": "it-IT,it;q=0.9" } });
  if (!r.ok) return null;
  const h = await r.text();
  const body = h.slice(h.indexOf('id="bodyTabId"'));
  if (body.length < 50) return null;
  const out = [];
  for (const m of body.matchAll(/<tr[^>]*name="treno"[^>]*>([\s\S]*?)<\/tr>/g)) {
    const row = m[1];
    const cell = (id) => { const x = row.match(new RegExp('id="' + id + '"[^>]*>([\\s\\S]*?)</td>')); return x ? x[1] : ""; };
    const vett = ((cell("RVettore").match(/alt="([^"]*)"/) || [])[1] || "").trim();
    const num = strip(cell("RTreno"));
    const place = strip(cell("RStazione"));
    const time = strip(cell("ROrario"));
    const lateTxt = strip(cell("RRitardo"));
    const plat = strip(cell("RBinario"));
    const blink = /aria-label=&quot;S|aria-label="S/i.test((row.match(/id="RExLampeggio"[^>]*/) || [""])[0]);
    const infos = [...row.matchAll(/class="titoloInfoAggiuntive">([^<]*)<\/div>\s*<div class="testoinfoaggiuntive">([\s\S]*?)<\/div>/g)].map((x) => ({ t: strip(x[1]), v: strip(x[2]) }));
    const info = infos.filter((x) => !/fermate/i.test(x.t)).map((x) => x.v).filter(Boolean).join(" ");
    const stops = (infos.find((x) => /fermate/i.test(x.t)) || {}).v || "";
    const late = parseInt(lateTxt, 10);
    const cancelled = /cancell|soppress/i.test(lateTxt + " " + info);
    const o = { numeroTreno: num, categoriaDescrizione: vett, ritardo: isNaN(late) ? 0 : late, provvedimento: cancelled ? 1 : 0, info, stops: stops.replace(/^FERMA A:\s*/i, ""), blink };
    if (arrivals) { o.compOrarioArrivo = time; o.origine = place; o.binarioEffettivoArrivoDescrizione = plat; }
    else { o.compOrarioPartenza = time; o.destinazione = place; o.binarioEffettivoPartenzaDescrizione = plat; }
    out.push(o);
  }
  return out;
}

// riserva: ViaggiaTreno (Trenitalia), stessi nomi dei campi; serve soprattutto per Porta Vescovo, che su RFI a volte è vuota
const VT_ID = { pn: "S02430", pv: "S02433" };
async function vtBoard(code, arrivals) {
  const d = new Date().toLocaleString("en-US", { timeZone: "Europe/Rome", weekday: "short", month: "short", day: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", second: "2-digit", hour12: false }).replace(/,/g, "");
  const [wd, mo, dd, yy, hms] = d.split(" ");
  const when = encodeURIComponent(`${wd} ${mo} ${dd} ${yy} ${hms} GMT+0100`);
  const r = await fetch(`http://www.viaggiatreno.it/infomobilita/resteasy/viaggiatreno/${arrivals ? "arrivi" : "partenze"}/${code}/${when}`, { headers: { "user-agent": "Mozilla/5.0" } });
  if (!r.ok) return null;
  const j = await r.json().catch(() => null);
  if (!Array.isArray(j)) return null;
  return j.slice(0, 25).map((t) => ({ numeroTreno: String(t.numeroTreno || ""), categoriaDescrizione: (t.categoriaDescrizione || t.categoria || "").trim(), ritardo: t.ritardo || 0, provvedimento: t.provvedimento || 0, info: (t.subTitle || "").trim(), stops: "",
    ...(arrivals ? { compOrarioArrivo: t.compOrarioArrivo, origine: t.origine, binarioEffettivoArrivoDescrizione: (t.binarioEffettivoArrivoDescrizione || t.binarioProgrammatoArrivoDescrizione || "").trim() }
      : { compOrarioPartenza: t.compOrarioPartenza, destinazione: t.destinazione, binarioEffettivoPartenzaDescrizione: (t.binarioEffettivoPartenzaDescrizione || t.binarioProgrammatoPartenzaDescrizione || "").trim() }) }));
}

export async function trainsApi(env, st) {
  const id = RFI_ID[st] || RFI_ID.pn;
  const key = "trains_rfi_" + id;
  const c = await env.KV.get(key, "json");
  if (c && Date.now() - c.at < 45000) return c;
  const [dep, arr, news, strike] = await Promise.all([rfiBoard(id, false).catch(() => null), rfiBoard(id, true).catch(() => null),
    gnews("treni Verona ritardi OR guasto OR soppressi OR circolazione OR \"Porta Nuova\"", 2), gnews("sciopero treni Trenitalia", 10)]);
  let src = "RFI";
  let D = dep, A = arr;
  if (!(D && D.length) && !(A && A.length)) {
    const code = VT_ID[st] || VT_ID.pn;
    const [d2, a2] = await Promise.all([vtBoard(code, false).catch(() => null), vtBoard(code, true).catch(() => null)]);
    if ((d2 && d2.length) || (a2 && a2.length)) { D = d2; A = a2; src = "ViaggiaTreno"; }
  }
  if (!D && !A && c) return { ...c, stale: true };
  const alerts = [];
  for (const it of news) if (/tren|ferrovi|stazion|circolazion/i.test(it.title) && /verona|brennero|milano-venezia|venezia|brescia|vicenza|bologna/i.test(it.title)) alerts.push({ title: it.title, src: it.src, at: it.at });
  const sc = strike.find((x) => /sciopero/i.test(x.title) && /tren|ferrov|trasporti/i.test(x.title));
  const out = { at: Date.now(), dep: D || [], arr: A || [], ok: !!((D && D.length) || (A && A.length)), source: src, alerts: alerts.slice(0, 4), strike: sc ? { title: sc.title, src: sc.src, at: sc.at } : null };
  if (out.ok) await env.KV.put(key, JSON.stringify(out), { expirationTtl: 600 });
  return out;
}
