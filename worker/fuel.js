// ⛽ Carburanti e 🔌 auto elettrica: storico dei prezzi (un punto al giorno, salvato quando arrivano i prezzi
// MIMIT da GitHub), petrolio, i pieni di Cri (dal PC o da Telegram: "pieno 50 1,689 km 123400") e il conto
// "quanto risparmierei con un'elettrica". I pieni e le impostazioni sono solo di Cri: mai nell'app dei miei.

const KINDS = ["benzina", "diesel", "gpl", "metano"];
const ISO = /^\d{4}-\d{2}-\d{2}$/;
const romeISO = (d = new Date()) => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(d);
const num = (v) => { const n = parseFloat(String(v ?? "").replace(",", ".")); return isFinite(n) ? n : null; };
const r2 = (v, d = 2) => (v == null || !isFinite(v) ? null : Math.round(v * 10 ** d) / 10 ** d);

/** Chiamato quando GitHub manda i prezzi nuovi: tiene la mediana self di ogni giorno (2 anni). */
export async function fuelHistAppend(env, ext) {
  const f = ext && ext.fuel;
  if (!f || !Object.keys(f).length) return;
  const H = (await env.KV.get("fuel_hist", "json")) || { days: [] };
  const d = romeISO();
  const row = { d };
  for (const k of KINDS) if (f[k] && f[k].self != null) row[k] = f[k].self;
  if (f.diesel && f.diesel.near && f.diesel.near[0]) row.dieselNear = f.diesel.near[0].price;
  if (f.benzina && f.benzina.near && f.benzina.near[0]) row.benzinaNear = f.benzina.near[0].price;
  H.days = (H.days || []).filter((x) => x.d !== d).concat([row]).sort((a, b) => (a.d < b.d ? -1 : 1)).slice(-730);
  await env.KV.put("fuel_hist", JSON.stringify(H));
}

// ---------- impostazioni del conto elettrica (modificabili dal PC) ----------
export const EV_DEFAULT = {
  car: "mitsu",            // l'auto diesel di riferimento
  kmYear: 12000,           // se ci sono abbastanza pieni con i km, uso quelli veri
  dieselL100: 6.0,         // consumo medio (l/100 km), sostituito dai pieni se ci sono
  evKwh100: 16.5,          // consumo di un'elettrica media (kWh/100 km, misto)
  homeShare: 80,           // % di ricariche a casa
  homePrice: 0.25,         // €/kWh tutto compreso a casa (energia + rete + oneri + IVA)
  publicPrice: 0.65,       // €/kWh alle colonnine (media AC/DC senza abbonamento)
  losses: 10,              // % persa in ricarica
  maintDiesel: 0.045,      // €/km: tagliandi, olio e filtri, freni, frizione, cinghia
  maintEv: 0.028,          // €/km: niente olio, frizione, cinghia; freni che durano di più
  bolloDiesel: 300,        // €/anno della nostra auto (da correggere col bollo vero)
  bolloEvYears: 5,         // Veneto: esenzione per i primi 5 anni
  bolloEvAfter: 25,        // poi si paga circa il 25% della tariffa
  extraPrice: 8000,        // quanto costa in più l'elettrica rispetto a una diesel simile
  wallbox: 1000,           // installazione wallbox (0 se non la metti)
};

function evCalc(cfg, dieselPrice, stats) {
  const c = { ...EV_DEFAULT, ...(cfg || {}) };
  const kmYear = stats && stats.kmYear ? stats.kmYear : c.kmYear;
  const l100 = stats && stats.l100 ? stats.l100 : c.dieselL100;
  const dp = dieselPrice || 1.75;
  const share = Math.min(100, Math.max(0, c.homeShare)) / 100;
  const kwh = c.evKwh100 * (1 + c.losses / 100); // dalla presa
  const per100 = {
    diesel: l100 * dp,
    evHome: kwh * c.homePrice,
    evPublic: kwh * c.publicPrice,
  };
  per100.evMix = share * per100.evHome + (1 - share) * per100.evPublic;
  const y = (v) => (v / 100) * kmYear;
  const fuelYear = { diesel: y(per100.diesel), ev: y(per100.evMix) };
  const maintYear = { diesel: kmYear * c.maintDiesel, ev: kmYear * c.maintEv };
  const bolloEvLater = c.bolloDiesel * (c.bolloEvAfter / 100);
  const savingYear = fuelYear.diesel - fuelYear.ev + maintYear.diesel - maintYear.ev; // senza bollo
  const total = (years) => { let s = -c.wallbox; for (let i = 0; i < years; i++) s += savingYear + c.bolloDiesel - (i < c.bolloEvYears ? 0 : bolloEvLater); return s; };
  const firstYears = savingYear + c.bolloDiesel;
  let payback = null, acc = -c.extraPrice - c.wallbox;
  for (let i = 1; i <= 25 && payback == null; i++) { const before = acc; acc += savingYear + c.bolloDiesel - (i <= c.bolloEvYears ? 0 : bolloEvLater); if (acc >= 0) payback = r2(i - 1 + -before / (acc - before), 1); }
  // km all'anno che servono per ripagare la differenza di prezzo in 8 anni
  const perKm = (per100.diesel - per100.evMix) / 100 + (c.maintDiesel - c.maintEv);
  const bolloAvg8 = (c.bolloDiesel * Math.min(8, c.bolloEvYears) + (c.bolloDiesel - bolloEvLater) * Math.max(0, 8 - c.bolloEvYears)) / 8;
  const breakEven8 = perKm > 0 ? Math.max(0, Math.round(((c.extraPrice + c.wallbox) / 8 - bolloAvg8) / perKm / 500) * 500) : null;
  const verdict = payback == null ? "Con questi numeri non si ripaga: l'elettrica costa troppo in più rispetto a quello che fai risparmiare."
    : payback <= 5 ? `Conviene: la differenza di prezzo rientra in circa ${String(payback).replace(".", ",")} anni.`
    : payback <= 9 ? `Pari e patta nel tempo: rientri in circa ${String(payback).replace(".", ",")} anni, conviene se la tieni a lungo.`
    : `Conviene poco: servono circa ${String(payback).replace(".", ",")} anni per rientrare della differenza.`;
  return {
    cfg: c, kmYear: Math.round(kmYear), l100: r2(l100, 1), dieselPrice: r2(dp, 3), kmFromLog: !!(stats && stats.kmYear), l100FromLog: !!(stats && stats.l100),
    per100: { diesel: r2(per100.diesel), evHome: r2(per100.evHome), evPublic: r2(per100.evPublic), evMix: r2(per100.evMix) },
    perMonth: { diesel: r2(fuelYear.diesel / 12, 0), ev: r2(fuelYear.ev / 12, 0) },
    year: { fuelDiesel: r2(fuelYear.diesel, 0), fuelEv: r2(fuelYear.ev, 0), maintDiesel: r2(maintYear.diesel, 0), maintEv: r2(maintYear.ev, 0), bolloDiesel: c.bolloDiesel, bolloEv: 0, bolloEvLater: r2(bolloEvLater, 0), saving: r2(firstYears, 0) },
    in5: r2(total(5), 0), in10: r2(total(10), 0), payback, breakEven8, verdict,
    notes: [
      "Nel conto: carburante o corrente, manutenzione ordinaria e bollo (in Veneto l'elettrica non lo paga per 5 anni, poi circa un quarto).",
      "Non ci sono: assicurazione (di solito simile o un po' più cara), svalutazione, pneumatici (un'elettrica pesa di più e li consuma un po' prima), parcheggi e ZTL gratis in alcune città, incentivi statali.",
      "Ricaricare a casa costa circa un terzo che alle colonnine: più ricarichi a casa, più risparmi. Senza garage o posto auto con presa il conto cambia molto.",
    ],
  };
}

/** Statistiche dai pieni: consumo vero (tra due pieni completi con i km) e km all'anno. */
function logStats(log, car) {
  const L = (log || []).filter((x) => !car || !x.car || x.car === car).sort((a, b) => (a.d < b.d ? -1 : a.d > b.d ? 1 : (a.km || 0) - (b.km || 0)));
  let liters = 0, km = 0, eur = 0;
  for (let i = 1; i < L.length; i++) {
    const a = L[i - 1], b = L[i];
    if (a.km && b.km && b.km > a.km && b.full !== false && b.l) { liters += b.l; km += b.km - a.km; }
  }
  for (const x of L) eur += x.eur || 0;
  const withKm = L.filter((x) => x.km);
  let kmYear = null;
  if (withKm.length >= 2) {
    const f = withKm[0], l = withKm[withKm.length - 1];
    const days = (Date.parse(l.d) - Date.parse(f.d)) / 864e5;
    if (days >= 60 && l.km > f.km) kmYear = ((l.km - f.km) / days) * 365;
  }
  const last12 = L.filter((x) => x.d >= romeISO(new Date(Date.now() - 365 * 864e5)));
  return { n: L.length, l100: km >= 300 ? (liters / km) * 100 : null, kmMeasured: km, kmYear, spent12: r2(last12.reduce((s, x) => s + (x.eur || 0), 0), 0), liters12: r2(last12.reduce((s, x) => s + (x.l || 0), 0), 0), spentAll: r2(eur, 0) };
}

export async function fuelApi(env, family) {
  const [p, H, log, cfg, energy] = await Promise.all([env.KV.get("prices_ext", "json"), env.KV.get("fuel_hist", "json"), family ? null : env.KV.get("fuel_log", "json"), family ? null : env.KV.get("ev_cfg", "json"), family ? null : env.KV.get("energy", "json")]);
  const out = { at: (p && p.at) || Date.now(), fuel: (p && p.fuel) || {}, oil: (p && p.oil) || null, fuelStale: !!(p && p.fuelStale), fuelAt: (p && p.fuelAt) || null, hist: ((H && H.days) || []).slice(-365) };
  if (family) return out;
  const L = (log && log.list) || [];
  const c = { ...EV_DEFAULT, ...(cfg || {}) };
  if (!cfg && energy && energy.power && energy.power.price) c.homePrice = r2(energy.power.price + 0.12, 2); // tariffa Octopus + rete, oneri e IVA (stima)
  const st = logStats(L, c.car);
  const diesel = out.fuel.diesel && (out.fuel.diesel.near && out.fuel.diesel.near[0] ? out.fuel.diesel.near[0].price : out.fuel.diesel.self);
  out.log = L.slice().sort((a, b) => (a.d < b.d ? 1 : -1)).slice(0, 60);
  out.stats = st;
  out.ev = evCalc(c, diesel, st);
  return out;
}

export async function fuelEdit(env, b) {
  if (b.op === "ev") {
    const cur = (await env.KV.get("ev_cfg", "json")) || {};
    for (const k of Object.keys(EV_DEFAULT)) {
      if (b[k] === undefined || b[k] === "") continue;
      if (k === "car") cur.car = String(b.car).replace(/[^a-z0-9_]/gi, "").slice(0, 20);
      else { const v = num(b[k]); if (v != null && v >= 0 && v < 1e6) cur[k] = v; }
    }
    if (b.reset) { await env.KV.delete("ev_cfg"); return { ok: true, msg: "Rimessi i valori di partenza" }; }
    await env.KV.put("ev_cfg", JSON.stringify(cur));
    return { ok: true, msg: "Conto aggiornato" };
  }
  const D = (await env.KV.get("fuel_log", "json")) || { list: [] };
  D.list = D.list || [];
  if (b.op === "del") { D.list = D.list.filter((x) => x.id !== b.id); await env.KV.put("fuel_log", JSON.stringify(D)); return { ok: true, msg: "Pieno tolto" }; }
  const e = fillFrom(b);
  if (!e.eur && !e.l) return { ok: false, msg: "Scrivi almeno quanto hai speso o quanti litri" };
  D.list.push(e);
  D.list = D.list.slice(-400);
  await env.KV.put("fuel_log", JSON.stringify(D));
  return { ok: true, msg: "⛽ Pieno salvato", entry: e };
}

function fillFrom(b) {
  let eur = num(b.eur), ppl = num(b.ppl), l = num(b.l);
  if (eur && ppl && !l) l = eur / ppl;
  if (l && ppl && !eur) eur = l * ppl;
  if (eur && l && !ppl) ppl = eur / l;
  const km = num(b.km);
  return { id: Date.now().toString(36) + Math.random().toString(36).slice(2, 5), d: ISO.test(b.d || "") ? b.d : romeISO(), eur: r2(eur), ppl: r2(ppl, 3), l: r2(l), km: km && km > 100 ? Math.round(km) : null, car: String(b.car || "mitsu").replace(/[^a-z0-9_]/gi, "").slice(0, 20), full: b.full !== false && b.full !== "0", note: String(b.note || "").slice(0, 120) };
}

/** Telegram: "pieno 50 1,689 km 123400 fiesta" → ordine libero. €=totale, 0,8-3=prezzo al litro, "l"=litri, km o >1000 = contachilometri. */
export function parseFill(text) {
  let t = String(text || "").toLowerCase().replace(/^\/?(pieno|diesel|gasolio|benzina|rifornimento|⛽)\s*/, "");
  const b = { car: /fiesta/.test(t) ? "fiesta" : /mitsu|asx/.test(t) ? "mitsu" : /beverly|moto|scooter/.test(t) ? "beverly" : "", full: !/non pieno|mezzo|parziale/.test(t) };
  // prima il contachilometri ("km 123400", "123.400 km"), poi il resto
  const odo = t.match(/km\s*(\d{1,3}(?:\.\d{3})+|\d{3,7})\b|(?<![\d.,])(\d{1,3}(?:\.\d{3})+|\d{4,7})\s*km/);
  if (odo) { b.km = +String(odo[1] || odo[2]).replace(/\./g, ""); t = t.replace(odo[0], " "); }
  const re = /(\d+(?:[.,]\d+)?)\s*(€|euro|eur|l\b|lt|litri)?/g;
  let m;
  const loose = [];
  while ((m = re.exec(t))) {
    const v = parseFloat(m[1].replace(",", ".")), u = m[2] || "";
    if (/€|eur/.test(u)) b.eur = v;
    else if (/^l|lt|litri/.test(u)) b.l = v;
    else if (v >= 1000 && !b.km) b.km = v;
    else if (v >= 0.8 && v <= 3 && /[.,]\d{2,3}$/.test(m[1])) b.ppl = v;
    else loose.push(v);
  }
  if (!b.eur && loose.length) b.eur = loose.shift();
  if (!b.l && loose.length) b.l = loose.shift();
  return b;
}

export async function fillFromTelegram(env, text) {
  const b = parseFill(text);
  if (!b.car) { const c = (await env.KV.get("ev_cfg", "json")) || {}; b.car = c.car || "mitsu"; }
  if (!b.ppl && b.eur && !b.l) {
    const p = (await env.KV.get("prices_ext", "json")) || {};
    const d = p.fuel && p.fuel.diesel;
    if (d) { b.ppl = d.near && d.near[0] ? d.near[0].price : d.self; b.estimated = true; }
  }
  const r = await fuelEdit(env, b);
  if (!r.ok) return `⛽ ${r.msg}.\nEsempi: <code>pieno 50</code> · <code>pieno 50 1,689 km 123400</code> · <code>pieno 30 litri 1,72 fiesta</code>`;
  const e = r.entry;
  const F = await fuelApi(env, false);
  const st = F.stats, ev = F.ev;
  const name = { mitsu: "Mitsubishi", fiesta: "Fiesta", beverly: "Beverly" }[e.car] || e.car;
  return `⛽ <b>Pieno salvato</b> · ${name}\n${e.eur ? e.eur.toFixed(2).replace(".", ",") + " €" : ""}${e.l ? " · " + e.l.toFixed(1).replace(".", ",") + " litri" : ""}${e.ppl ? " · " + e.ppl.toFixed(3).replace(".", ",") + " €/l" + (b.estimated ? " (prezzo stimato)" : "") : ""}${e.km ? " · " + e.km.toLocaleString("it-IT") + " km" : ""}` +
    (st.l100 ? `\n📊 Consumo vero: <b>${st.l100.toFixed(1).replace(".", ",")} l/100 km</b>` : e.km ? "" : "\n<i>Se mi scrivi anche i km del contachilometri, calcolo il consumo vero.</i>") +
    `\n🗓 Ultimi 12 mesi: ${st.spent12} € di carburante` +
    `\n🔌 Con un'elettrica avresti speso circa <b>${Math.round((ev.per100.evMix / ev.per100.diesel) * (e.eur || 0))} €</b> invece di ${Math.round(e.eur || 0)} €.\nTutti i conti: TV o PC → Prezzi e costi → 🔌 Auto elettrica.`;
}
