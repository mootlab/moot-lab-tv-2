// 🧍 Il mio corpo: allenamenti segnati a mano (bot, PC, chat) + Garmin → stato di ogni muscolo, radar da atleta, andamenti.
// Il Garmin NON misura i singoli muscoli: la mappa è una stima, da esercizi, corse, bici e salite. Mai diagnosi.
// Dati personali solo nel database: "gym_log" (sedute), "body_marks" (dolori), "body_learn" (recupero personale), "athlete_goals".
import { MAC, macOf } from "./machines.js";
import { vdotFrom, raceTime, fmtTime, fmtPace, currentVdot, isRun } from "./training.js";
import { W, H, HEAD, OUT, FRONT, BACK } from "./bodygeo.js";

const HOUR = 3600000, DAY = 24 * HOUR;
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10);
const gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / DAY);
const clamp = (x, a, b) => Math.max(a, Math.min(b, x));
const r1 = (x) => (x == null ? null : Math.round(x * 10) / 10);
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 5);
const plain = (s) => String(s || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
const isBike = (a) => /cycl|bik|ride|gravel/i.test(a.type || "");
const isGym = (a) => /strength|fitness_equipment|hiit/i.test(a.type || "");
const isWalk = (a) => /walk|hik/i.test(a.type || "");

// half = ore perché la fatica si dimezzi (indicativo, poi si adatta a Cri) · goal = serie "piene" indicative a settimana
export const MUS = {
  chest: ["Petto", 30, 5], shoulders: ["Spalle", 28, 5], biceps: ["Bicipiti", 24, 4], triceps: ["Tricipiti", 24, 4], forearms: ["Avambracci", 22, 2],
  abs: ["Addominali", 24, 6], obliques: ["Obliqui", 24, 4], traps: ["Trapezi", 28, 4], lats: ["Dorsali", 32, 6], lowback: ["Lombari", 34, 4],
  glutes: ["Glutei", 34, 8], quads: ["Quadricipiti", 36, 8], hams: ["Femorali", 36, 6], adductors: ["Adduttori", 30, 3], calves: ["Polpacci", 28, 7], shins: ["Tibiali", 26, 3],
};
// esercizi: [parole da riconoscere, nome, muscoli e quanto lavorano]
export const EXER = [
  [/affond|lunge|bulgar|step ?up|gradin/, "Affondi / step-up", { quads: 0.9, glutes: 0.9, hams: 0.4, adductors: 0.4, calves: 0.2 }],
  [/squat|pressa|leg press|hack|quadricip|gambe/, "Squat / pressa", { quads: 1, glutes: 0.8, hams: 0.3, adductors: 0.4, lowback: 0.3 }],
  [/rumen|romanian|stacc|deadlift/, "Stacchi", { hams: 1, glutes: 0.9, lowback: 0.8, traps: 0.3, forearms: 0.4 }],
  [/hip thrust|ponte|bridge|glut/, "Hip thrust / ponte", { glutes: 1, hams: 0.4 }],
  [/leg curl|femoral/, "Leg curl", { hams: 1, calves: 0.2 }],
  [/leg ext/, "Leg extension", { quads: 1 }],
  [/adduttor|adductor/, "Adduttori", { adductors: 1 }],
  [/abduttor|abductor|monster|clamshell/, "Abduttori", { glutes: 0.8 }],
  [/polpacc|calf/, "Polpacci", { calves: 1 }],
  [/tibial/, "Tibiali", { shins: 1 }],
  [/\bsalt|balz|\bcorda\b|\bskip|plio|box jump/, "Balzi / corda", { calves: 0.8, quads: 0.6, glutes: 0.5, shins: 0.4 }],
  [/chest press|panca|bench|croci|push ?up|piegament|flession|petto|pector/, "Panca / piegamenti", { chest: 1, triceps: 0.5, shoulders: 0.5 }],
  [/\bdips?\b/, "Dip", { triceps: 1, chest: 0.6, shoulders: 0.3 }],
  [/lento|military|shoulder|spinte (in )?alto|overhead/, "Spinte sopra la testa", { shoulders: 1, triceps: 0.6, traps: 0.3 }],
  [/alzate|lateral raise|face ?pull|spalle/, "Alzate spalle", { shoulders: 1, traps: 0.3 }],
  [/trazion|pull ?up|chin ?up|lat ?machine|pulldown|vertical traction/, "Trazioni / lat machine", { lats: 1, biceps: 0.6, forearms: 0.4 }],
  [/rematore|\brow|pulley|dorsal/, "Rematore / pulley", { lats: 0.9, traps: 0.6, biceps: 0.5, lowback: 0.3 }],
  [/scrollat|shrug/, "Scrollate", { traps: 1 }],
  [/tricip|pushdown|french/, "Tricipiti", { triceps: 1 }],
  [/bicip|curl/, "Bicipiti", { biceps: 1, forearms: 0.4 }],
  [/side plank|plank lateral|russian|obliq|pallof/, "Obliqui / plank laterale", { obliques: 1, abs: 0.5 }],
  [/plank|dead ?bug|hollow|core/, "Plank / core", { abs: 0.9, obliques: 0.4, lowback: 0.3 }],
  [/crunch|sit ?up|addom|abdom|leg raise/, "Addominali", { abs: 1, obliques: 0.3 }],
  [/lombar|lower ?back|iperest|hyperext|superman|bird ?dog/, "Lombari", { lowback: 1, glutes: 0.4 }],
  [/kettlebell|swing/, "Swing kettlebell", { glutes: 0.9, hams: 0.8, lowback: 0.5 }],
];
// cardio: serie equivalenti ogni 30 minuti a ritmo medio
const CARDIO = {
  run: ["Corsa", { calves: 1.3, quads: 1, glutes: 0.9, hams: 0.8, shins: 0.6, abs: 0.2 }],
  bike: ["Bici / rulli", { quads: 1.3, glutes: 0.9, hams: 0.4, calves: 0.4 }],
  walk: ["Camminata", { calves: 0.4, glutes: 0.3, quads: 0.2, shins: 0.2 }],
  ellip: ["Ellittica", { quads: 0.9, glutes: 0.8, hams: 0.4, shoulders: 0.2 }],
  row: ["Vogatore", { lats: 1, quads: 0.8, glutes: 0.7, biceps: 0.4, lowback: 0.6, forearms: 0.4 }],
  stairs: ["Scala / stepper", { quads: 1.3, glutes: 1.3, calves: 0.8 }],
  stretch: ["Stretching", {}],
  sauna: ["Sauna", {}],
  steam: ["Bagno turco", {}],
  swim: ["Nuoto", { lats: 1, shoulders: 1, triceps: 0.5, abs: 0.4 }],
};
const CARDIO_RE = [["sauna", /\bsauna/], ["steam", /bagno turco|hammam/], ["stretch", /stretch|allungament/], ["ellip", /ellittic/], ["row", /vogator|rower/], ["stairs", /\bscala\b|stepper|stair/], ["swim", /nuot|vasch/], ["bike", /\bbici|cyclette|\brulli|spinning|gravel/], ["walk", /cammin|passeggiat/], ["run", /\bcors|tapi[rs]|treadmill|\btrail\b/]];
const PAIN = [["quads", /quadricip|coscia|cosce/], ["hams", /femoral|bicipite femorale/], ["calves", /polpacc|achille/], ["shins", /tibi|caviglia|piede|pianta/], ["quads", /ginocch|rotul/], ["glutes", /glute|anca|piriforme/], ["adductors", /addutt|inguin/], ["lowback", /schiena|lombar/], ["abs", /addom|pancia/], ["obliques", /fianc|costol/], ["shoulders", /spall/], ["traps", /collo|cervic|trapez/], ["chest", /petto/], ["lats", /dorsal/], ["biceps", /bicipit/], ["triceps", /tricipit|gomit/], ["forearms", /avambracc|pols/]];

export const exOf = (s) => EXER.findIndex((e) => e[0].test(plain(s)));

/** "ieri: squat 4x10 40kg, panca 3x8 50, plank 3x60s, rulli 30 min, fatica 7" → seduta. */
export function parseWorkout(text, today = romeDay()) {
  let t = plain(text).replace(/^\s*\/?(allenamento|palestra|cardio|segna|ho fatto)\b\s*:?/, " ").replace(/×/g, "x");
  const w = { d: today, ex: [], cardio: [], unknown: [] };
  let m;
  if (/\bl'?altro ieri\b/.test(t)) { w.d = add(today, -2); t = t.replace(/\bl'?altro ieri\b/, " "); }
  else if (/\bieri\b/.test(t)) { w.d = add(today, -1); t = t.replace(/\bieri\b/, " "); }
  else if (/\boggi\b/.test(t)) t = t.replace(/\boggi\b/, " ");
  else if ((m = t.match(/(?:^|\s)(\d{1,2})\/(\d{1,2})(?:\/(\d{2,4}))?(?=[\s:,]|$)/)) && +m[2] <= 12 && +m[1] <= 31) {
    const y = m[3] ? (+m[3] < 100 ? 2000 + +m[3] : +m[3]) : +today.slice(0, 4);
    let d = `${y}-${String(+m[2]).padStart(2, "0")}-${String(+m[1]).padStart(2, "0")}`;
    if (!m[3] && d > today) d = `${y - 1}${d.slice(4)}`;
    if (d <= today) w.d = d;
    t = t.replace(m[0], " ");
  }
  if ((m = t.match(/\b(?:fatica|rpe|sforzo)\s*(\d{1,2})(?:\s*(?:su|\/)\s*10)?/))) { w.rpe = clamp(+m[1], 1, 10); t = t.replace(m[0], " "); }
  for (const raw of t.split(/[\n;+]|,(?!\d)/)) {
    const s = raw.replace(/^[\s:.\-•]+|\s+$/g, "");
    if (!s) continue;
    const min = (s.match(/(\d{1,3})\s*(?:min|minuti|')(?![a-z])/) || [])[1];
    const km = (s.match(/(\d{1,3}(?:[.,]\d+)?)\s*km\b/) || [])[1];
    const mk = macOf(s), i = mk ? exOf(MAC[mk].n) : exOf(s), c = CARDIO_RE.find(([, re]) => re.test(s));
    const sr = s.match(/(\d{1,2})\s*x\s*(\d{1,3})\s*(s\b|sec\w*|")?/);
    if (c && !sr && (min || km)) { w.cardio.push({ k: c[0], min: min ? +min : Math.round(+km.replace(",", ".") * (c[0] === "bike" ? 2.6 : c[0] === "walk" ? 11 : 6)), ...(km ? { km: +km.replace(",", ".") } : {}) }); continue; }
    if (i >= 0) {
      const rest = sr ? s.replace(sr[0], " ") : s;
      const kg = (rest.match(/(\d{1,3}(?:[.,]\d+)?)\s*(?:kg|chil\w*)/) || (sr && rest.match(/(?:^|\s)(\d{1,3}(?:[.,]\d+)?)\s*$/)) || [])[1];
      w.ex.push({ i, n: mk ? MAC[mk].n : EXER[i][1], ...(mk ? { mk } : {}), ...(/facil|legger/.test(s) ? { f: 1 } : /giust|bene\b|ok\b/.test(s) ? { f: 2 } : /dur[oa]|pesant|fatic/.test(s) ? { f: 3 } : {}), sets: clamp(sr ? +sr[1] : +((s.match(/(\d{1,2})\s*serie/) || [])[1] || 3), 1, 12), ...(sr ? (sr[3] ? { sec: +sr[2] } : { reps: +sr[2] }) : {}), ...(kg ? { kg: +kg.replace(",", ".") } : {}) });
      continue;
    }
    w.unknown.push(s.slice(0, 40));
  }
  return w;
}

export const exLine = (e) => `${e.n} ${e.reps || e.sec ? e.sets + "×" + (e.reps || e.sec + '"') : e.sets + " serie"}${e.kg ? " · " + String(e.kg).replace(".", ",") + " kg" : ""}`;
export const cardioLine = (c) => `${(CARDIO[c.k] || ["Cardio"])[0]} ${c.min}'${c.km ? " · " + String(c.km).replace(".", ",") + " km" : ""}`;

const getLog = async (env) => { const l = await env.KV.get("gym_log", "json"); return Array.isArray(l) ? l : []; };
const putLog = (env, l) => env.KV.put("gym_log", JSON.stringify(l.sort((a, b) => a.d.localeCompare(b.d) || a.at - b.at).slice(-600)));

/** Una seduta già in ordine (dalla scheda della palestra): si unisce a quella dello stesso giorno. */
export async function gymPut(env, b) {
  const log = await getLog(env); let e = log.find((x) => x.d === b.d); if (!e) { e = { id: newId(), d: b.d, at: Date.now(), src: "palestra", ex: [], cardio: [] }; log.push(e); }
  e.last = { ex: b.ex.length, cardio: b.cardio.length }; e.mod = Date.now(); e.ex.push(...b.ex); e.cardio.push(...b.cardio); if (b.rpe) e.rpe = Math.round(b.rpe); if (b.sh) e.sh = b.sh; if (b.note) e.note = b.note; await putLog(env, log); return e;
}
/** Aggiunge una seduta (dalle parole). Le cose dello stesso giorno si uniscono in un'unica seduta. */
export async function gymAdd(env, text, src = "bot") {
  const w = parseWorkout(text);
  if (!w.ex.length && !w.cardio.length) return { ok: false, msg: w.unknown.length ? `Non riconosco: ${w.unknown.join(", ")}. Esempio: squat 4x10 40kg, plank 3x60s, rulli 30 min` : "Scrivi almeno un esercizio, es. squat 4x10 40kg" };
  const log = await getLog(env);
  let e = log.find((x) => x.d === w.d);
  if (!e) { e = { id: newId(), d: w.d, at: Date.now(), src, ex: [], cardio: [] }; log.push(e); }
  e.last = { ex: w.ex.length, cardio: w.cardio.length };
  e.mod = Date.now();
  e.ex.push(...w.ex); e.cardio.push(...w.cardio);
  if (w.rpe) e.rpe = w.rpe;
  await putLog(env, log);
  return { ok: true, d: w.d, added: w, entry: e };
}

/** Modifiche: undo (ultima aggiunta) · del (seduta) · delex · pain / heal · feel (recuperato / ancora stanco: impara) · goals */
export async function gymEdit(env, b) {
  if (b.op === "add") return gymAdd(env, b.text, b.src || "pc");
  if (b.op === "undo") {
    const log = await getLog(env), e = [...log].sort((x, y) => (y.mod || 0) - (x.mod || 0))[0];
    if (!e) return { ok: false, msg: "Non c'è niente da togliere" };
    const L = e.last || { ex: e.ex.length, cardio: e.cardio.length };
    if (!L.ex && !L.cardio) return { ok: false, msg: "Già tolto. Per il resto usa la pagina Il mio corpo" };
    if (L.ex) e.ex.splice(-L.ex); if (L.cardio) e.cardio.splice(-L.cardio);
    e.last = { ex: 0, cardio: 0 };
    await putLog(env, log.filter((x) => x.ex.length || x.cardio.length));
    return { ok: true, msg: "Tolta l'ultima aggiunta" };
  }
  if (b.op === "del") { const log = await getLog(env); const n = log.filter((x) => x.id !== b.id); if (n.length === log.length) return { ok: false, msg: "Seduta non trovata" }; await putLog(env, n); return { ok: true, msg: "Seduta tolta" }; }
  if (b.op === "delex") { const log = await getLog(env), e = log.find((x) => x.id === b.id), k = b.k === "cardio" ? "cardio" : "ex"; if (!e || !e[k][+b.i]) return { ok: false, msg: "Non trovato" }; e[k].splice(+b.i, 1); e.last = { ex: 0, cardio: 0 }; await putLog(env, log.filter((x) => x.ex.length || x.cardio.length)); return { ok: true, msg: "Tolto" }; }
  if (b.op === "pain") {
    let m = b.m, note = String(b.note || "").slice(0, 80);
    if (!MUS[m]) { const f = PAIN.find(([, re]) => re.test(plain(b.text))); if (!f) return { ok: false, msg: "Non ho capito dove. Esempi: dolore polpaccio destro 4, dolore ginocchio 3" }; m = f[0]; note = String(b.text).replace(/^\s*\/?dolore\s*:?/i, "").trim().slice(0, 80); }
    const lv = clamp(+(b.level || (String(b.text || "").match(/\b(10|[1-9])\b/) || [])[1] || 3), 1, 10);
    const M = ((await env.KV.get("body_marks", "json")) || []).filter((x) => x.m !== m);
    M.push({ m, note: note || MUS[m][0], level: lv, d: romeDay() });
    await env.KV.put("body_marks", JSON.stringify(M));
    return { ok: true, m, name: MUS[m][0], level: lv, msg: "Segnato: " + MUS[m][0] };
  }
  if (b.op === "heal") { const M = (await env.KV.get("body_marks", "json")) || []; await env.KV.put("body_marks", JSON.stringify(b.m ? M.filter((x) => x.m !== b.m) : [])); return { ok: true, msg: "Dolore tolto" }; }
  if (b.op === "feel" && MUS[b.m] && (b.v === "ok" || b.v === "tired")) {
    // impara: se un muscolo è già recuperato (o ancora stanco) rispetto alla stima, il suo tempo di recupero si accorcia (o allunga)
    const L = (await env.KV.get("body_learn", "json")) || {}, x = L[b.m] || { k: 1, n: 0 };
    x.k = Math.round(clamp(x.k * (b.v === "ok" ? 0.92 : 1.08), 0.6, 1.7) * 1000) / 1000; x.n++; x.at = Date.now();
    L[b.m] = x; await env.KV.put("body_learn", JSON.stringify(L));
    return { ok: true, msg: `Imparato: ${MUS[b.m][0]} ${b.v === "ok" ? "recupera più in fretta" : "ha bisogno di più tempo"}` };
  }
  return { ok: false, msg: "Operazione non valida" };
}

const SRC = [
  ["Aumenti nella singola uscita", "Il rischio sale quando una corsa supera di oltre il 10% la più lunga degli ultimi 30 giorni (5.205 runner).", "British Journal of Sports Medicine, 2025", "https://doi.org/10.1136/bjsports-2024-109380"],
  ["Forza per chi corre", "I carichi alti migliorano l'economia di corsa più dei soli balzi; servono almeno 10 settimane.", "Sports Medicine - Open, 2022", "https://doi.org/10.1186/s40798-022-00511-1"],
  ["Forza e velocità di corsa", "Carichi alti utili soprattutto sopra i 12 km/h, balzi sotto; meglio combinarli.", "Sports Medicine, 2024", "https://doi.org/10.1007/s40279-023-01978-y"],
];
export const SRC_AT = "2026-12-27";

/** Tutto per la pagina: figura, muscoli, radar, sedute, andamenti, obiettivi. */
export async function bodyApi(env, coach) {
  const [LIB, G, LOG, MARKS, LEARN, GOALS] = await Promise.all([env.KV.get("coach_sources", "json"), env.KV.get("garmin_ext", "json"), getLog(env), env.KV.get("body_marks", "json"), env.KV.get("body_learn", "json"), env.KV.get("athlete_goals", "json")]);
  const X = coach || {}, D = (G && G.days) || [], A = ((G && G.activities) || []).filter((a) => a.start), P = (G && G.profile) || {};
  const now = Date.now(), today = romeDay(now), rec = X.recovery && X.recovery.active ? X.recovery : null, held = !rec && (X.hold || []).includes("gym");
  const dayOf = (a) => a.start.slice(0, 10);
  // chi dorme poco o ha l'HRV bassa recupera più piano
  let slow = 1; const slowWhy = [];
  if (X.sleep && X.sleep.debt >= 3) { slow += 0.15; slowWhy.push("debito di sonno"); }
  if (X.hrv && X.hrv.state === "sotto la tua norma") { slow += 0.15; slowWhy.push("HRV sotto la tua norma"); }

  // ---- stimoli: [quando, muscolo, serie equivalenti, da dove]
  const st = [];
  const put = (t, map, u, from) => { for (const [m, k] of Object.entries(map)) if (MUS[m] && u * k > 0) st.push([t, m, u * k, from]); };
  const cardio = (t, k, min, hard, from) => { const c = CARDIO[k]; if (c && min) put(t, c[1], (min / 30) * hard, from); };
  const logDay = Object.fromEntries(LOG.map((e) => [e.d, e]));
  for (const a of A) {
    const t = Date.parse(a.start.replace(" ", "T") + "+01:00"), hard = a.te ? clamp(a.te / 3, 0.4, 1.5) : 0.8, from = a.name || a.type;
    if (isRun(a)) {
      cardio(t, "run", a.min, hard, "🏃 " + from);
      if (a.elev >= 40) { put(t, { glutes: 1, calves: 0.8, quads: 0.5 }, a.elev / 150, "⛰ salita"); put(t, { quads: 1.2, shins: 0.4, glutes: 0.4 }, (a.loss || a.elev) / 150, "⛰ discesa"); }
    } else if (isBike(a)) cardio(t, "bike", a.min, hard, "🚴 " + from);
    else if (isWalk(a)) cardio(t, "walk", a.min, 0.8, "🚶 " + from);
    else if (isGym(a) && !(logDay[dayOf(a)] && logDay[dayOf(a)].ex.length)) for (const s of a.sets || []) { const i = s.sets ? exOf(s.ex) : -1; if (i >= 0) put(t, EXER[i][2], s.sets, "🏋️ " + EXER[i][1]); }
  }
  for (const e of LOG) {
    const g = A.filter((a) => dayOf(a) === e.d), gm = g.find(isGym), t = gm ? Date.parse(gm.start.replace(" ", "T") + "+01:00") : Math.min(e.at && romeDay(e.at) === e.d ? e.at : Infinity, Date.parse(e.d + "T18:00:00+01:00"));
    const k = e.rpe ? clamp(e.rpe / 7, 0.6, 1.4) : 1;
    for (const x of e.ex) if (EXER[x.i]) put(t, EXER[x.i][2], x.sets * k, "🏋️ " + x.n);
    // cardio scritto a mano: se il Garmin ha già registrato quell'attività non lo conto due volte
    for (const c of e.cardio) if (!g.some((a) => (c.k === "run" && isRun(a)) || (c.k === "bike" && isBike(a)) || (c.k === "walk" && isWalk(a)))) cardio(t, c.k, c.min, k, "❤️ " + (CARDIO[c.k] || [""])[0]);
  }

  // ---- stato di ogni muscolo
  const marks = Array.isArray(MARKS) ? MARKS : [];
  const muscles = Object.entries(MUS).map(([id, [name, half, goal]]) => {
    const L = (LEARN && LEARN[id]) || { k: 1, n: 0 }, hl = half * L.k * slow, S = st.filter((s) => s[1] === id && s[0] <= now + HOUR);
    const load = S.reduce((s, x) => s + x[2] * Math.pow(0.5, (now - x[0]) / HOUR / hl), 0);
    const fatigue = Math.round(100 * (1 - Math.exp(-load / 6)));
    const wk = r1(S.filter((x) => now - x[0] < 7 * DAY).reduce((s, x) => s + x[2], 0)), w4 = r1(S.filter((x) => now - x[0] < 28 * DAY).reduce((s, x) => s + x[2], 0) / 4);
    const last = S.length ? S.reduce((a, b) => (b[0] > a[0] ? b : a)) : null;
    const mark = marks.find((x) => x.m === id), prot = (rec || held) && (X.protect || []).includes(id);
    const free = load > 0.98 ? Math.ceil(hl * Math.log2(load / 0.98)) : 0; // ore per tornare sopra l'85% di recupero
    const state = mark ? "hurt" : prot ? "protect" : fatigue >= 40 ? "tired" : wk >= goal * 0.6 ? "good" : rec || held ? "rest" : w4 < goal * 0.5 && wk < goal * 0.3 ? "todo" : "rest";
    const label = { hurt: "Dolore segnato", protect: "Da proteggere", tired: "Affaticato", good: "Allenato bene", todo: "Da allenare", rest: rec ? "A riposo" : "Riposato" }[state];
    return { id, name, state, label, recovered: 100 - fatigue, free, week: wk, month: w4, goal, last: last ? romeDay(last[0]) : null, from: last ? last[3] : null, note: mark ? mark.note : null, level: mark ? mark.level : null, markDays: mark ? gap(mark.d, today) : null, learned: L.n, ex: EXER.filter((e) => (e[2][id] || 0) >= 0.8).map((e) => e[1]).slice(0, 4) };
  });

  // ---- 🕸 radar: sei voci 0-100, calcoli nostri
  const w8 = A.filter((a) => isRun(a) && dayOf(a) > add(today, -56)), km8 = w8.reduce((s, a) => s + (a.km || 0), 0) / 8, up8 = w8.reduce((s, a) => s + (a.elev || 0), 0) / 8, dn8 = w8.reduce((s, a) => s + (a.loss || a.elev || 0), 0) / 8;
  const sc = (v, lo, hi) => (v == null || isNaN(v) ? null : clamp(((v - lo) / (hi - lo)) * 100, 0, 100));
  const mix = (...p) => { p = p.filter(([v]) => v != null); const w = p.reduce((s, x) => s + x[1], 0); return w ? Math.round(p.reduce((s, x) => s + x[0] * x[1], 0) / w) : null; };
  const V = G ? currentVdot(G) : null, vd = V ? V.vdot : null;
  const okW = (X.weeks || []).filter((w) => w.min >= 120).length, longMax = Math.max(0, ...A.filter((a) => isRun(a) && dayOf(a) > add(today, -90)).map((a) => a.km || 0));
  const radar = [
    { k: "Resistenza", up: "Tanti chilometri lenti, tre volte a settimana, senza saltare.", v: mix([sc(P.endurance, 3000, 8600), 3], [sc(km8, 0, 60), 1]), how: `punteggio resistenza Garmin ${P.endurance || "–"} e ${r1(km8)} km a settimana (8 settimane)` },
    { k: "Salita", few: up8 < 60 && !P.hill, up: "Torricelle a passo tranquillo, poi le sedute in salita.", v: mix([sc(P.hill, 0, 100), 1], [sc(up8, 0, 1000), 1]), how: `punteggio salita Garmin ${P.hill || "–"} e ${Math.round(up8)} m D+ a settimana` },
    { k: "Discesa", few: dn8 < 60, up: "Percorsi ondulati e la seduta Tecnica di discesa, quando si sblocca.", v: mix([sc(dn8, 0, 1000), 1]), how: `quanta discesa fai: ${Math.round(dn8)} m a settimana (Garmin non dà un voto alla discesa)` },
    { k: "Velocità", up: "Prima la base; poi fartlek e soglia, una volta a settimana.", v: mix([sc(vd, 30, 65), 1]), how: vd ? `10 km previsti in ${fmtTime(raceTime(vd, 10000))}` : "manca una previsione di gara" },
    { k: "Tenuta", up: "Settimane una uguale all'altra e un lungo che cresce al massimo del 10%.", v: mix([sc(okW, 0, 12), 2], [sc(longMax, 0, 35), 1]), how: `${okW} settimane su 12 con almeno 2 ore di movimento; uscita più lunga in 90 giorni ${r1(longMax)} km` },
    { k: "Fisiologia", up: "Sonno regolare, corsa facile e pazienza: cambia in mesi.", v: mix([sc(P.vo2, 30, 70), 2], [X.rhr && X.rhr.base != null ? sc(75 - X.rhr.base, 0, 37) : null, 1]), how: `VO2max ${P.vo2 || "–"} e battiti a riposo ${(X.rhr && X.rhr.base) ?? "–"}` },
  ].map((x) => ({ ...x, v: x.v ?? 0 }));

  const lastRun = [...A].reverse().find(isRun), idle = lastRun ? gap(dayOf(lastRun), today) : null;
  const radarNote = idle != null && idle >= 21 ? `Voti bassi perché non corri da ${idle} giorni: risalgono da soli quando riprendi.` : null;

  // ---- 🎯 obiettivi: dove sono e la prossima tappa
  const goals = (Array.isArray(GOALS) ? GOALS : []).map((g) => {
    const cur = (P.pred && P.pred[{ 5000: "5k", 10000: "10k", 21097.5: "half", 42195: "full" }[g.m]]) || (vd ? raceTime(vd, g.m) : null), tSec = String(g.t).split(":").map(Number).reduce((s, x) => s * 60 + x, 0);
    const need = vdotFrom(g.m, tSec), base = g.from ? String(g.from).split(":").map(Number).reduce((s, x) => s * 60 + x, 0) : null;
    const steps = (g.steps || []).map((s) => ({ t: s, done: cur != null && cur <= String(s).split(":").map(Number).reduce((a, x) => a * 60 + x, 0) }));
    return { name: g.name, target: g.t, pace: fmtPace(tSec / (g.m / 1000)), now: cur ? fmtTime(cur) : null, best: g.from || null, vdot: r1(need), vdotNow: r1(vd), pct: cur && base ? Math.round(clamp(((base - cur) / (base - tSec)) * 100, 0, 100)) : null, next: (steps.find((s) => !s.done) || {}).t || null, steps };
  });

  // ---- 📈 andamenti
  const n30 = D.slice(-120), n120 = D.slice(-120), L = D[D.length - 1] || {}, night = [...D].reverse().find((x) => x.sleepSec) || {};
  const trends = {
    night: night.sleepSec ? { d: night.date, h: night.sleepSec / 3600, deep: (night.deep || 0) / 3600, rem: (night.rem || 0) / 3600, light: (night.light || 0) / 3600, awake: (night.awake || 0) / 3600, score: night.sleepScore || null } : null,
    sleep: n120.map((x) => [x.date, x.sleepSec ? r1(x.sleepSec / 3600) : null]), hrv: n120.map((x) => [x.date, x.hrv || null]), rhr: n120.map((x) => [x.date, x.rhr || null]),
    stress: n30.map((x) => [x.date, x.stress ?? null, x.bbCharged ?? null, x.bbDrained ?? null]), stressNow: L.stress ?? null, bb: L.bbHigh ?? null,
  };
  const tired = muscles.filter((m) => m.state === "tired").map((m) => m.name), todo = muscles.filter((m) => m.state === "todo").map((m) => m.name);
  const hurt = muscles.filter((m) => m.state === "hurt").map((m) => m.name);
  const line = [hurt.length ? "🔴 Dolore: " + hurt.join(", ") : "", rec ? "🩹 Zona da proteggere: niente esercizi finché il medico non dà il via" : "", held ? "🩹 Pesi: ancora fermi finché il medico non dà il via. La corsa è sbloccata" : "", tired.length ? "🟠 Affaticati: " + tired.join(", ") : "", todo.length ? "⚪ Da allenare: " + todo.join(", ") : "", !hurt.length && !tired.length && !todo.length && !rec && !held ? "🔵 Muscoli riposati" : ""].filter(Boolean);
  const log = [...LOG].reverse().slice(0, 30).map((e) => { const g = A.find((a) => dayOf(a) === e.d && isGym(a)) || (e.cardio.length ? A.find((a) => dayOf(a) === e.d) : null); return { id: e.id, d: e.d, rpe: e.rpe || null, ex: e.ex.map(exLine), cardio: e.cardio.map(cardioLine), garmin: g ? { name: g.name, min: Math.round(g.min || 0), hr: g.hr || null, kcal: g.kcal || null } : null }; });
  // progressi di forza: carico massimo per esercizio
  const pr = {};
  for (const e of LOG) for (const x of e.ex) if (x.kg) (pr[x.n] = pr[x.n] || []).push([e.d, x.kg]);
  const lifts = Object.entries(pr).map(([n, v]) => ({ n, first: v[0][1], best: Math.max(...v.map((y) => y[1])), last: v[v.length - 1][1], series: v.slice(-20) })).sort((a, b) => b.series.length - a.series.length).slice(0, 8);
  return { at: (G && G.at) || null, today, recovery: rec, held, restart: X.restart || null, slow: slowWhy, geo: { W, H, HEAD, OUT, FRONT, BACK }, muscles, line, radar, radarNote, goals, trends, log, lifts, readiness: X.readiness || null, sleepNeed: (X.sleep && X.sleep.need) || null, hrv: X.hrv ? { avg7: X.hrv.avg7, base: X.hrv.base, lo: X.hrv.lo, hi: X.hrv.hi, state: X.hrv.state } : null, rhr: X.rhr ? { avg7: X.rhr.avg7, base: X.rhr.base, last: X.rhr.last } : null, sources: SRC.concat(((LIB && LIB.items) || []).filter((x) => Array.isArray(x) && /^https:\/\//.test(x[3] || ""))).slice(0, 30), sourcesAt: (LIB && LIB.at) || SRC_AT };
}
