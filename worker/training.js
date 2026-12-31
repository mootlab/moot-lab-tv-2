// 🎯 Allenamento "in crescita": ritmi calcolati dai dati veri (Garmin), piano verso la gara,
// consiglio del giorno (sonno, recupero, meteo, turni) e ricalcolo ogni domenica con le frecce.
// Configurazione in D1 (train_cfg), storico settimanale in train_hist. Niente dati personali nel codice.

const DEF = {
  race: { name: "Romeo & Giulietta Run · mezza maratona", date: "2027-02-14", km: 21.0975, target: "1:37:30" },
  goals: [
    { id: "10k", label: "10 km in 40:00", km: 10, sec: 2400 },
    { id: "half", label: "Mezza in 1h24 (4:00/km)", km: 21.0975, sec: 5063 },
  ],
  runs: 4,
  strengthFrom: "", // data del via del medico per la palestra (in D1)
  gym: "Virgin Active",
};

const romeISO = (d = new Date()) => d.toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10);
const addDays = (iso, n) => { const d = new Date(iso + "T12:00:00Z"); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
const dow = (iso) => new Date(iso + "T12:00:00Z").getUTCDay(); // 0 domenica
const days = (a, b) => Math.round((Date.parse(b) - Date.parse(a)) / 864e5);

// ---------- formule di Jack Daniels (VDOT) ----------
const vo2At = (v) => -4.6 + 0.182258 * v + 0.000104 * v * v; // v in m/min
const pctMax = (t) => 0.8 + 0.1894393 * Math.exp(-0.012778 * t) + 0.2989558 * Math.exp(-0.1932605 * t); // t in minuti
import { restart, step, STOP } from "./restart.js";
import { planToday } from "./plan.js";
import { weekLines } from "./labtick.js";
export const vdotFrom = (meters, sec) => { const t = sec / 60, v = meters / t; return vo2At(v) / pctMax(t); };
const speedFor = (vo2) => (-0.182258 + Math.sqrt(0.182258 ** 2 + 4 * 0.000104 * (4.6 + vo2))) / (2 * 0.000104); // m/min
const paceAt = (vdot, frac) => 1000 / speedFor(vdot * frac) * 60; // sec/km
export function raceTime(vdot, meters) { // tempo previsto, per tentativi
  let lo = 60, hi = 60 * 60 * 8;
  for (let i = 0; i < 60; i++) { const mid = (lo + hi) / 2; if (vdotFrom(meters, mid) > vdot) lo = mid; else hi = mid; }
  return Math.round((lo + hi) / 2);
}
export const fmtPace = (s) => { s = Math.round(s); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`; };
export const fmtTime = (s) => { s = Math.round(s); const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), x = s % 60; return (h ? h + ":" + String(m).padStart(2, "0") : m) + ":" + String(x).padStart(2, "0"); };
const parseT = (t) => String(t || "").split(":").map(Number).reduce((a, b) => a * 60 + b, 0);

export function paces(vdot) {
  return {
    easy: [paceAt(vdot, 0.74), paceAt(vdot, 0.65)], // da… a…
    long: paceAt(vdot, 0.70),
    marathon: paceAt(vdot, 0.84),
    threshold: paceAt(vdot, 0.88),
    interval: paceAt(vdot, 0.975),
    rep: paceAt(vdot, 1.05),
  };
}

// ---------- dati ----------
export const isRun = (a) => /running|trail|treadmill|track/i.test(a.type || "");
function weekKm(acts, endIso, n = 1) {
  const from = addDays(endIso, -7 * n);
  return acts.filter((a) => isRun(a) && (a.start || "").slice(0, 10) > from && (a.start || "").slice(0, 10) <= endIso).reduce((s, a) => s + (a.km || 0), 0) / n;
}

/** VDOT attuale: dalla previsione Garmin sui 10 km se c'è, altrimenti dal VO2max (un po' più prudente). */
export function currentVdot(G) {
  const p = (G.profile || {}).pred || {};
  if (p["10k"]) return { vdot: vdotFrom(10000, p["10k"]), src: "previsione Garmin 10 km" };
  if (p.half) return { vdot: vdotFrom(21097.5, p.half), src: "previsione Garmin mezza" };
  const vo2 = (G.profile || {}).vo2;
  return vo2 ? { vdot: vo2 * 0.95, src: "VO2max Garmin" } : null;
}

function phaseFor(today, raceDate, strengthFrom) {
  const left = days(today, raceDate);
  if (left < 0) return { id: "after", name: "Dopo la gara", left };
  if (left <= 6) return { id: "taper", name: "Scarico: si arriva freschi", left };
  if (left <= 20) return { id: "specific", name: "Ritmo gara", left };
  if (strengthFrom && today < strengthFrom) return { id: "base", name: "Base: solo corsa facile", left };
  return { id: "build", name: "Costruzione: soglia e ripetute", left };
}

// settimana tipo: 0 dom lungo, 2 mar qualità, 4 gio facile, 6 sab facile + allunghi; palestra mer e ven
function session(iso, ph, P, wk, cfg, ready) {
  const d = dow(iso), weekN = Math.floor(days("2026-12-14", iso) / 7);
  const gymOk = cfg.strengthFrom && iso >= cfg.strengthFrom;
  const easy = `${fmtPace(P.easy[0])}–${fmtPace(P.easy[1])}/km`;
  const er = (cfg.easyRaces || []).find((r) => days(iso, r.date) >= 0 && days(iso, r.date) <= 2);
  if (er) return iso === er.date ? { kind: "lungo", title: "Lungo tranquillo: " + er.name.split(" · ")[0], detail: "nessun tempo da fare: ritmo in cui riesci a parlare, cammina ai ristori, fermati se qualcosa fa male" } : { kind: "riposo", title: "Riposo prima del lungo", detail: "camminata tranquilla e a letto presto", care: true };
  if (cfg.restart) { // 🌱 ripartenza: tre uscite dolci a settimana (mar, gio, sab), gradino per gradino
    const run = [2, 4, 6].includes(d) && iso !== addDays(cfg.restart.last || "2000-01-01", 1), wait = " · la palestra parte dopo il via del medico";
    if (!run) return gymOk && (d === 3 || d === 5) ? { kind: "palestra", title: `${cfg.gym}: forza leggera`, detail: "30' a corpo libero o con poco peso" } : { kind: "riposo", title: "Riposo attivo", detail: "una camminata tranquilla e a letto presto" + (gymOk ? "" : wait), care: true };
    let n = cfg.restart.runs; for (let x = addDays(romeISO(), cfg.restart.ranToday ? 1 : 0); x < iso; x = addDays(x, 1)) if ([2, 4, 6].includes(dow(x))) n++;
    const [min, txt] = step(n); return { kind: "facile", title: `Ripartenza: ${min}'`, detail: txt + STOP };
  }
  const longKm = Math.round(Math.min(ph.id === "base" ? 12 : 19, Math.max(8, wk * 0.32)));
  let s;
  if (d === 2 && cfg.race.trail && ph.id !== "base" && ph.id !== "taper" && weekN % 2 === 0) s = { kind: "qualità", title: "Salite", detail: `riscaldamento 15', 8 × 1' in salita a sforzo deciso, scendi di corsetta, defaticamento 10'` };
  else if (d === 2) {
    if (ph.id === "base") s = { kind: "facile", title: "Corsa facile + 6 allunghi", detail: `40' a ${easy}, poi 6 × 20" svelti (non tirati) con 1' di recupero` };
    else if (ph.id === "specific") s = weekN % 2 ? { kind: "qualità", title: "Ritmo gara", detail: `riscaldamento 15', 3 × 3 km a ${fmtPace(P.marathon - 8)}/km con 3' facili, defaticamento 10'` } : { kind: "qualità", title: "Soglia", detail: `riscaldamento 15', 2 × 12' a ${fmtPace(P.threshold)}/km con 3' facili, defaticamento 10'` };
    else if (ph.id === "taper") s = { kind: "qualità", title: "Richiamo breve", detail: `riscaldamento 15', 3 × 1 km a ${fmtPace(P.threshold)}/km, defaticamento 10'` };
    else s = weekN % 2 ? { kind: "qualità", title: "Ripetute VO2max", detail: `riscaldamento 15', 5 × 3' a ${fmtPace(P.interval)}/km con 2' di corsetta, defaticamento 10'` } : { kind: "qualità", title: "Soglia a blocchi", detail: `riscaldamento 15', 3 × 8' a ${fmtPace(P.threshold)}/km con 2' facili, defaticamento 10'` };
  } else if (d === 4) s = { kind: "facile", title: "Corsa facile", detail: `${ph.id === "taper" ? 30 : 45}' a ${easy}` };
  else if (d === 6) s = { kind: "facile", title: "Facile + allunghi", detail: `35' a ${easy} + 6 × 20" svelti` };
  else if (d === 0) s = ph.id === "taper" ? { kind: "gara", title: iso === cfg.race.date ? "🏁 GARA!" : "Riposo", detail: iso === cfg.race.date ? !cfg.race.target ? "partenza tranquilla, salite a passo svelto, discese controllate" : `partenza tranquilla, primi 5 km a ${fmtPace(parseT(cfg.race.target) / cfg.race.km + 5)}/km, poi a sensazione` : "" } : { kind: "lungo", title: "Lungo", detail: `${longKm} km a ${fmtPace(P.long)}/km, tutto in scioltezza${ph.id === "specific" ? ", ultimi 3 km a ritmo gara" : ""}` };
  else if (d === 3 || d === 5) s = gymOk ? { kind: "palestra", title: `${cfg.gym}: forza`, detail: d === 3 ? "gambe e core (mai il giorno prima delle ripetute), 45'" : "parte alta e core, 45' · poi sauna o bagno turco 10–15'" } : { kind: "riposo", title: "Riposo attivo", detail: CARE_DAY[(d + weekN) % CARE_DAY.length] + " · la palestra parte dopo il via del medico" };
  else s = { kind: "riposo", title: "Riposo", detail: CARE_DAY[(weekN + 1) % CARE_DAY.length] + " · dormi bene e cammina un po'" };
  if (s.kind === "riposo") s.care = true;
  // il recupero comanda: se hai dormito male o sei carico, la seduta dura diventa facile
  if (ready && ready.low && (s.kind === "qualità" || s.kind === "lungo")) {
    s = { ...s, kind: "facile", swapped: s.title, title: "Facile (oggi recuperi)", detail: `40' a ${easy}: ${ready.why}. La seduta "${s.title}" si sposta a quando stai meglio.` };
  }
  return s;
}

function readiness(G, verdict) {
  const d = (G.days || []).slice(-1)[0] || {};
  const prof = G.profile || {};
  const why = [];
  const sleepH = d.sleepSec ? d.sleepSec / 3600 : null;
  if (sleepH != null && sleepH < 6) why.push(`hai dormito ${sleepH.toFixed(1).replace(".", ",")} ore`);
  if (d.ready != null && d.ready < 35) why.push(`prontezza Garmin bassa (${d.ready})`);
  if (prof.acwr && prof.acwr > 1.5) why.push("settimana molto più carica del solito");
  const rhr = (G.days || []).slice(-15, -1).map((x) => x.rhr).filter(Boolean);
  const base = rhr.length ? rhr.reduce((a, b) => a + b, 0) / rhr.length : null;
  if (base && d.rhr && d.rhr >= base + 6) why.push(`battito a riposo alto (${d.rhr} invece di ${Math.round(base)})`);
  if (verdict && verdict.level === "bad" && !why.length) why.push("la pagina Salute dice che oggi il corpo chiede riposo");
  const level = why.length ? "basso" : (d.ready >= 70 || (sleepH && sleepH >= 7)) ? "buono" : "medio";
  return { low: why.length > 0, why: why.join(", "), level, sleepH, ready: d.ready, rhr: d.rhr };
}

// nei giorni di riposo: un po' di cura del corpo (a rotazione), utile per l'ultra e per non farsi male
const CARE_DAY = [
  "🧘 15' di yoga per runner: cane a testa in giù, piccione, affondo basso, torsione da sdraiato (5 respiri a posizione)",
  "🫁 10' di respirazione: 4\" dentro col naso, 6\" fuori dalla bocca; poi 5' di respirazione di pancia da sdraiato",
  "🤸 15' di stretching dolce: polpacci, flessori dell'anca, glutei, femorali (30\" per lato, senza molleggiare)",
  "🦶 10' di mobilità: caviglie, anche (90/90), schiena (gatto-mucca) + 5' di rullo su polpacci e quadricipiti",
];
export async function trainApi(env, opt = {}) {
  // stesso cervello di Salute: se non mi passano il giudizio, lo chiedo io
  let verdict = opt.verdict;
  if (!verdict && !opt.noHealth) { try { const { healthApi } = await import("./health.js"); verdict = (await healthApi(env, "cri", { noTrain: true })).verdict; } catch (e) { verdict = null; } }
  const [RACES, REC, G, cfgDb, hist, docsDb] = await Promise.all([env.KV.get("races", "json"), env.KV.get("recupero", "json"), env.KV.get("garmin_ext", "json"), env.KV.get("train_cfg", "json"), env.KV.get("train_hist", "json"), env.KV.get("sport_docs", "json")]);
  const docs = sportDocs(docsDb);
  const cfg = { ...DEF, ...(cfgDb || {}), race: { ...DEF.race, ...((cfgDb || {}).race || {}) } };
  if (!G) return { empty: true, cfg, docs };
  const today = romeISO(), acts = G.activities || [];
  cfg.easyRaces = (Array.isArray(RACES) ? RACES : []).filter((r) => r.easy); // gare corse come allenamento, senza tempo da fare
  const RS = restart(REC, acts, today);
  if (RS.hold.includes("gym")) cfg.strengthFrom = "9999-12-31"; // il via per i pesi non è ancora arrivato
  if (RS.active) cfg.restart = { last: acts.filter((a) => isRun(a) && a.start).map((a) => a.start.slice(0, 10)).sort().pop(), runs: RS.lvl, ranToday: acts.some((a) => isRun(a) && (a.start || "").slice(0, 10) === today) };
  const V = currentVdot(G);
  if (!V) return { empty: true, cfg, docs };
  const P = paces(V.vdot);
  const ph = cfg.restart ? { id: "base", name: "Ripartenza dolce: solo corsa lenta", left: days(today, cfg.race.date) } : phaseFor(today, cfg.race.date, cfg.strengthFrom);
  const wk = Math.max(weekKm(acts, today, 4), 15);
  const R = readiness(G, verdict);
  const week = [];
  for (let i = 0; i < 7; i++) { const iso = addDays(today, i); week.push({ date: iso, ...session(iso, phaseFor(iso, cfg.race.date, cfg.strengthFrom), P, wk, cfg, i === 0 ? R : null) }); }
  // obiettivi: dove sono oggi e freccia rispetto a 4 settimane fa
  const H = hist || [];
  const old = H.length ? H.filter((x) => x.date <= addDays(today, -21)).slice(-1)[0] || H[0] : null;
  const goals = [...(cfg.race.target ? [{ id: "race", label: cfg.race.name + " · obiettivo " + cfg.race.target, km: cfg.race.km, sec: parseT(cfg.race.target) }] : []), ...cfg.goals].map((g) => {
    const now = raceTime(V.vdot, g.km * 1000);
    const was = old && old.vdot ? raceTime(old.vdot, g.km * 1000) : null;
    const need = vdotFrom(g.km * 1000, g.sec);
    return { ...g, now, nowTxt: fmtTime(now), pace: fmtPace(now / g.km), gap: now - g.sec, gapTxt: now <= g.sec ? "✅ ci sei!" : "mancano " + fmtTime(now - g.sec), trend: was == null ? "→" : now < was - 15 ? "↗︎" : now > was + 15 ? "↘︎" : "→", needVdot: Math.round(need * 10) / 10, pct: Math.max(0, Math.min(100, Math.round(100 - ((now - g.sec) / g.sec) * 400))) };
  });
  const prof = G.profile || {};
  const board = athleteBoard(G, H, today, cfg);
  const feas = cfg.race.target ? feasibility(G, H, today, cfg, goals[0]) : null;
  const wx = await sessionWeather(week[0].kind).catch(() => null);
  return {
    board, feas, wx, coachNotes: await env.KV.get("coach_notes", "json").catch(() => null),
    at: G.at, day: today, cfg: { race: cfg.race, runs: cfg.runs, gym: cfg.gym, strengthFrom: cfg.strengthFrom === "9999-12-31" ? "" : cfg.strengthFrom },
    vdot: Math.round(V.vdot * 10) / 10, src: V.src, vo2: prof.vo2, vo2Hist: H.map((x) => [x.date, x.vo2]).filter((x) => x[1]),
    paces: Object.fromEntries(Object.entries(P).map(([k, v]) => [k, Array.isArray(v) ? v.map(fmtPace).join("–") : fmtPace(v)])),
    phase: ph, weekKm: Math.round(weekKm(acts, today, 1) * 10) / 10, avgKm4: Math.round(weekKm(acts, today, 4) * 10) / 10,
    load: { status: prof.trainStatus, acute: prof.acute, chronic: prof.chronic, acwr: prof.acwr },
    ready: R, session: week[0], week, goals, hist: H.slice(-16), docs,
  };
}

// ---------- 🧭 quadro dell'atleta: 5 voci con freccia rispetto a 4 settimane fa ----------
const CARE = /breath|yoga|pilates|stretch|mobility|meditat|strength|fitness_equipment/i;
function sumIn(acts, from, to, f, pick) { return acts.filter((a) => { const d = (a.start || "").slice(0, 10); return d > from && d <= to && f(a); }).reduce((s, a) => s + (pick(a) || 0), 0); }
function athleteBoard(G, H, today, cfg) {
  const A = G.activities || [], D = G.days || [];
  const t14 = addDays(today, -14), t28 = addDays(today, -28), t56 = addDays(today, -56);
  const run = (a) => isRun(a);
  const arrow = (now, was, betterHigh = true, tol = 0.05) => { if (was == null || now == null || !was) return "→"; const r = (now - was) / Math.abs(was); return r > tol ? (betterHigh ? "↗︎" : "↘︎") : r < -tol ? (betterHigh ? "↘︎" : "↗︎") : "→"; };
  const vo2 = (G.profile || {}).vo2, vo2Old = (H.filter((x) => x.date <= t28).slice(-1)[0] || {}).vo2 ?? null;
  const runs14 = A.filter((a) => run(a) && (a.start || "").slice(0, 10) > t14).length, plan14 = (cfg.runs || 4) * 2;
  const runsPrev = A.filter((a) => run(a) && (a.start || "").slice(0, 10) > t28 && (a.start || "").slice(0, 10) <= t14).length;
  const km4 = sumIn(A, t28, today, run, (a) => a.km), kmPrev = sumIn(A, t56, t28, run, (a) => a.km);
  const avg = (v) => (v.length ? v.reduce((a, b) => a + b, 0) / v.length : null);
  const sl = (from, to) => avg(D.filter((d) => d.date > from && d.date <= to && d.sleepSec).map((d) => d.sleepSec / 3600));
  const rh = (from, to) => avg(D.filter((d) => d.date > from && d.date <= to && d.rhr).map((d) => d.rhr));
  const care = sumIn(A, t14, today, (a) => CARE.test(a.type || ""), (a) => a.min), careOld = sumIn(A, t28, t14, (a) => CARE.test(a.type || ""), (a) => a.min);
  const sNow = sl(t14, today), sOld = sl(t28, t14), rNow = rh(t14, today), rOld = rh(t28, t14);
  const r1 = (x) => (x == null ? null : Math.round(x * 10) / 10);
  const items = [
    { k: "motore", icon: "🫀", name: "Motore", value: vo2 != null ? "VO2max " + vo2 : "–", sub: "previsioni gara di Garmin", trend: arrow(vo2, vo2Old, true, 0.01) },
    { k: "costanza", icon: "📆", name: "Costanza", value: `${runs14} uscite su ${plan14}`, sub: "ultime 2 settimane, rispetto al piano", trend: arrow(runs14, runsPrev, true, 0.1), pct: Math.round(Math.min(1, runs14 / plan14) * 100) },
    { k: "carico", icon: "📈", name: "Carico", value: `${Math.round(km4)} km in 4 settimane`, sub: `prima ${Math.round(kmPrev)} km`, trend: arrow(km4, kmPrev, true, 0.1) },
    { k: "recupero", icon: "😴", name: "Recupero", value: `${sNow != null ? r1(sNow) + " h di sonno" : "–"} · battito ${rNow != null ? Math.round(rNow) : "–"}`, sub: "media 2 settimane", trend: sNow != null && sOld != null ? arrow(sNow, sOld, true, 0.03) : arrow(rNow, rOld, false, 0.03) },
    { k: "cura", icon: "🧘", name: "Cura del corpo", value: `${Math.round(care)} minuti`, sub: "respirazione, stretching, yoga e palestra · 2 settimane", trend: arrow(care, careOld, true, 0.15) },
  ];
  const up = items.filter((i) => i.trend === "↗︎").length, down = items.filter((i) => i.trend === "↘︎").length;
  const coach = runs14 === 0 ? "Sei in ripartenza: prima la costanza, poi la velocità. Tre uscite facili questa settimana sono già una vittoria." :
    down >= 3 ? "Periodo un po' in calo: settimana più leggera, dormi di più e ripartiamo." :
    up >= 3 ? "Stai crescendo bene: costante e recuperi bene. Si può alzare un po' il lungo." :
    "Settimana nella norma: tieni la costanza, è lei che fa crescere tutto il resto.";
  return { items, coach };
}

// ---------- 🚦 la gara è fattibile? previsione Garmin + come ti stai allenando ----------
function feasibility(G, H, today, cfg, raceGoal) {
  const A = (G.activities || []).filter(isRun).map((a) => (a.start || "").slice(0, 10)).sort();
  const last = A[A.length - 1] || null;
  // ripresa dopo uno stop: cerco l'ultimo buco di almeno 21 giorni senza corse
  let restart = null;
  for (let i = A.length - 1; i > 0; i--) if (days(A[i - 1], A[i]) >= 21) { restart = A[i]; break; }
  const sinceRestart = restart ? days(restart, today) : null;
  const idle = last ? days(last, today) : 999;
  const runs14 = A.filter((d) => d > addDays(today, -14)).length, plan14 = (cfg.runs || 4) * 2;
  const cons = runs14 / plan14;
  const left = days(today, cfg.race.date);
  const gap = raceGoal ? raceGoal.now - raceGoal.sec : 0; // secondi: negativo = previsione migliore dell'obiettivo
  const why = [];
  let level;
  if (idle >= 14) { level = left > 70 ? "yellow" : "red"; why.push(`fermo da ${idle} giorni`); }
  else {
    if (gap <= 0 && cons >= 0.75) level = "green"; else if (gap <= raceGoal.sec * 0.04 && cons >= 0.5) level = "yellow"; else level = cons >= 0.5 && left > 56 ? "yellow" : "red";
    if (sinceRestart != null && sinceRestart < 21 && level === "green") { level = "yellow"; why.push(`ripreso da ${sinceRestart} giorni`); }
    why.push(`${runs14} uscite su ${plan14} nelle ultime 2 settimane`);
    if (raceGoal) why.push(gap <= 0 ? "la previsione Garmin è già dentro l'obiettivo" : `alla previsione Garmin mancano ${Math.round(gap / 60)} minuti`);
  }
  why.push(`${left} giorni alla gara`);
  const label = { green: "🟢 Fattibile", yellow: "🟡 In bilico", red: "🔴 Difficile per questa gara" }[level];
  const tip = level === "green" ? "Continua così: il piano ti porta lì." : level === "yellow" ? "Ci arrivi solo tenendo il ritmo del piano: niente salti di uscite." : "Meglio correrla tranquilla e puntare la prossima: il recupero viene prima.";
  return { level, label, why: why.join(" · "), tip };
}

// ---------- 🌤 meteo della seduta e come vestirsi ----------
async function sessionWeather(kind) {
  const j = await (await fetch("https://api.open-meteo.com/v1/forecast?latitude=45.43&longitude=11.04&hourly=temperature_2m,apparent_temperature,precipitation_probability,weather_code,wind_speed_10m&timezone=Europe%2FRome&forecast_days=1", { cf: { cacheTtl: 1800 } })).json();
  const H = j.hourly || {};
  const slot = (a, b) => {
    const idx = (H.time || []).map((t, i) => [+t.slice(11, 13), i]).filter(([x]) => x >= a && x <= b).map(([, i]) => i);
    if (!idx.length) return null;
    const code = Math.max(...idx.map((i) => H.weather_code[i] ?? 0)), rain = Math.max(...idx.map((i) => H.precipitation_probability[i] ?? 0));
    const t = Math.round(idx.reduce((s, i) => s + H.apparent_temperature[i], 0) / idx.length), wind = Math.round(Math.max(...idx.map((i) => H.wind_speed_10m[i] ?? 0)));
    const icon = code >= 95 ? "⛈" : (code >= 71 && code <= 77) || code === 85 || code === 86 ? "❄️" : code >= 51 ? "🌧" : code >= 45 ? "🌫" : code === 3 ? "☁️" : code >= 1 ? "🌤" : "☀️";
    return { icon, t, rain, wind, code };
  };
  const am = slot(7, 12), pm = slot(13, 19);
  if (!am || !pm) return null;
  const best = am.rain + Math.max(0, 3 - am.t) * 5 <= pm.rain + Math.max(0, 3 - pm.t) * 5 ? "am" : "pm";
  const s = best === "am" ? am : pm;
  const wear = [];
  if (kind !== "riposo") {
    wear.push(s.t < 3 ? "calzamaglia lunga, maglia termica, giacca leggera, guanti e berretto" : s.t < 8 ? "calzamaglia o pantaloni lunghi, maniche lunghe tecniche, guanti sottili" : s.t < 15 ? "pantaloncini o 3/4, maglia a maniche lunghe leggera o manicotti" : s.t < 22 ? "pantaloncini e maglietta tecnica" : "canotta, cappellino e acqua: evita le ore calde");
    if (s.rain >= 50) wear.push("giacca antipioggia leggera e cappellino con visiera");
    if (s.wind >= 25) wear.push("antivento");
    if (s.code >= 71 && s.code <= 77) wear.push("scarpe da trail per la presa sulla neve");
    if (s.t <= 1) wear.push("attenzione al ghiaccio su ponti e marciapiedi");
  }
  return { am, pm, best, icon: s.icon, t: s.t, rain: s.rain, wear: wear.join(" · ") };
}

/** 🪪 Abbonamento palestra, certificato medico, tessera della società: giorni alla scadenza. */
function sportDocs(d) {
  const today = romeISO();
  const keys = ["gym", "pool", "cert", "club"].concat(Object.keys(d || {}).filter((k) => !["gym", "pool", "cert", "club"].includes(k)));
  return keys.map((k) => {
    const x = (d || {})[k] || {};
    const left = x.to ? days(today, x.to) : null;
    return { k, name: x.name || "", what: x.what || "", card: x.card || "", from: x.from || "", to: x.to || "", hasDoc: !!x.doc, left,
      state: left == null ? "da inserire" : left < 0 ? "scaduto" : x.from && today < x.from ? "parte il " + x.from.split("-").reverse().join("/") : left <= 30 ? "scade tra " + left + " giorni" : "valido" };
  });
}

/** Riga per il buongiorno. */
export async function trainLine(env) {
  const t = await trainApi(env).catch(() => null);
  if (!t || t.empty) return null;
  // 🩹 durante il recupero da un intervento niente piano: comanda il chirurgo
  const rec = await env.KV.get("recupero", "json").catch(() => null);
  if (rec && rec.date && !rec.cleared) {
    const d = Math.round((Date.parse(romeISO() + "T12:00:00Z") - Date.parse(rec.date + "T12:00:00Z")) / 864e5), full = rec.fullDays || 42;
    if (d >= 0 && d < full) return { kind: "riposo", sleep: t.ready.sleepH ? `😴 Dormito ${Math.floor(t.ready.sleepH)}h${String(Math.round((t.ready.sleepH % 1) * 60)).padStart(2, "0")}` : "", plan: `🩹 Recupero dall'${rec.label || "intervento"}: giorno <b>${d}</b> di ${full}. Niente allenamenti finché il medico non dà il via (solo movimento leggero se consigliato).`, race: null };
  }
  const mine = await planToday(env).catch(() => null); // 🗓 se nel calendario c'è un allenamento di oggi, comanda quello
  if (mine) return { kind: "mio", sleep: t.ready.sleepH ? `😴 Dormito ${Math.floor(t.ready.sleepH)}h${String(Math.round((t.ready.sleepH % 1) * 60)).padStart(2, "0")} · recupero <b>${t.ready.level}</b>` : "", plan: "🗓 Oggi in programma: <b>" + mine.map((x) => x.replace(/[&<>]/g, "")).join("</b> e <b>") + "</b>" + (t.ready.low ? `\n🟡 Però ${t.ready.why}: valuta di farlo facile o spostarlo.` : ""), race: null };
  const s = t.session;
  return { sleep: t.ready.sleepH ? `😴 Dormito ${Math.floor(t.ready.sleepH)}h${String(Math.round((t.ready.sleepH % 1) * 60)).padStart(2, "0")} · recupero <b>${t.ready.level}</b>` : `💪 Recupero <b>${t.ready.level}</b>`, plan: `👟 Oggi: <b>${s.title}</b>${s.detail ? " · " + s.detail : ""}`, kind: s.kind, race: t.phase.left >= 0 ? `🏃 ${t.cfg.race.name.split(" · ")[0]} tra <b>${t.phase.left}</b> giorni` : "" };
}

/** Ogni domenica sera: salva il punto della settimana e manda il riassunto. */
export async function trainWeekly(env, send) {
  const now = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  if (now.getDay() !== 0 || now.getHours() !== 20) return;
  const today = romeISO();
  if ((await env.KV.get("train_week_sent")) === today) return;
  await env.KV.put("train_week_sent", today);
  const t = await trainApi(env);
  if (!t || t.empty) return;
  const H = ((await env.KV.get("train_hist", "json")) || []).filter((x) => x.date !== today);
  H.push({ date: today, vdot: t.vdot, vo2: t.vo2, km: t.weekKm, pred10: t.goals.find((g) => g.id === "10k")?.now, predHalf: t.goals.find((g) => g.id === "half")?.now });
  await env.KV.put("train_hist", JSON.stringify(H.slice(-104)));
  const next = t.week.slice(1).filter((x) => x.kind !== "riposo").map((x) => `• ${["dom", "lun", "mar", "mer", "gio", "ven", "sab"][dow(x.date)]}: <b>${x.title}</b>`).join("\n");
  const more = env.FAMILY ? [] : await weekLines(env).catch(() => []);
  await send(env, `🎯 <b>La tua settimana</b>\n🏃 ${t.weekKm} km di corsa (media 4 settimane ${t.avgKm4})\n🫀 VO2max <b>${t.vo2 ?? "–"}</b> · livello ${t.vdot}\n${more.map((x) => x + "\n").join("")}\n<b>Obiettivi</b>\n` +
    t.goals.map((g) => `${g.trend} ${g.label}: oggi <b>${g.nowTxt}</b> · ${g.gapTxt}`).join("\n") +
    `\n\n<b>Fase</b>: ${t.phase.name}\n<b>Prossimi giorni</b>\n${next}`);
}

/** 🏃 La scheda Strava stimava il livello trattando ogni corsa come una gara (una corsa lenta = "velocità 0").
 *  Uso lo stesso livello del coach (previsione Garmin), così i numeri sono uguali dappertutto. */
export async function trueForm(env, s) {
  if (!s || s.error || !s.attributes) return s;
  const [G, REC, H] = await Promise.all([env.KV.get("garmin_ext", "json"), env.KV.get("recupero", "json"), env.KV.get("train_hist", "json")]);
  const V = G ? currentVdot(G) : null; if (!V) return s;
  const r = (x) => Math.round(x * 10) / 10, sp = (v) => Math.max(0, Math.min(100, Math.round(((v - 30) / 35) * 100))), today = romeISO(), N = s.attributes.now, P = s.attributes.prev;
  const old = (H || []).filter((x) => x.vdot && x.date <= addDays(today, -28)).pop(), was = old ? old.vdot : V.vdot;
  s.vdot = r(V.vdot); s.vdotTrend = V.vdot - was > 0.5 ? "in crescita" : V.vdot - was < -0.5 ? "in calo" : "stabile";
  N.speed = sp(V.vdot); if (N.raw) N.raw.vdot = r(V.vdot);
  if (P) { P.speed = sp(was); if (P.raw) P.raw.vdot = r(was); }
  s.predictions = { "5 km": Math.round(raceTime(V.vdot, 5000)), "10 km": Math.round(raceTime(V.vdot, 10000)), "Mezza": Math.round(raceTime(V.vdot, 21097.5)), "Maratona": Math.round(raceTime(V.vdot, 42195)) };
  const RS = restart(REC, G.activities || [], today), W = (s.verdict && s.verdict.reasons ? s.verdict.reasons : []).filter((x) => !/VDOT/.test(x.text));
  if (RS.active) {
    s.verdict = { status: "In ripartenza", score: 0, reasons: [{ good: true, text: `${RS.runs} ${RS.runs === 1 ? "corsa" : "corse"} dal via libera` }, { good: true, text: `livello ${r(V.vdot)}, 10 km in circa ${fmtTime(raceTime(V.vdot, 10000))}` }, { good: true, text: "km e costanza sono bassi per lo stop: risalgono correndo" }] };
    for (const a of s.activities || []) if (a.kind === "Qualità" && new Date(a.date).toISOString().slice(0, 10) >= RS.at) a.kind = "Lento";
  } else { const sc = W.reduce((t, x) => t + (x.good ? 1 : -1), 0) + (s.vdotTrend === "in crescita" ? 1 : s.vdotTrend === "in calo" ? -1 : 0); s.verdict = { status: sc >= 2 ? "Stai migliorando" : sc <= -2 ? "In calo" : "Stabile", score: sc, reasons: W }; }
  return s;
}
