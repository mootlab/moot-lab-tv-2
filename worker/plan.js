// 🗓 Calendario del coach: allenamenti in programma (inseriti da Cri o proposti), gare, cose fatte e turni.
// Ogni volta che si aggiunge o si sposta qualcosa il coach ricontrolla i giorni vicini e dice cosa non torna.
// Dati solo nel database ("plan"). Regole con fonte: vedi body.js (singola uscita, forza).
import { trackPaces } from "./track.js";
import { GYM, MAC } from "./machines.js";
import { joinRelax, relaxLog } from "./relax.js";
import { slotFor } from "./slots.js";
import { restart, step, STOP } from "./restart.js";
import { isRun } from "./training.js";
import { myShifts } from "./myshifts.js";
import { pauseGet, pauseSet, pauseEnd, pauseTick } from "./pausa.js";
import { SES, pick, sheet, isTest, TOTRACK, sesOf } from "./sessions.js";
import { cardioLine, exLine } from "./body.js";
import { goalOf } from "./season.js";
import { gateOf, GV } from "./gate.js";

const DAY = 864e5;
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10);
const gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / DAY);
const wd = (d) => (new Date(d + "T12:00:00Z").getUTCDay() + 6) % 7; // 0 = lunedì
const ISO = /^\d{4}-\d\d-\d\d$/;
const r1 = (x) => Math.round(x * 10) / 10;
const it = (d) => new Date(d + "T12:00:00Z").toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long", timeZone: "UTC" });
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);

// tipo: [icona, nome, famiglia, è duro?]
export const KINDS = {
  easy: ["🏃", "Corsa facile", "run", 0], long: ["🛣", "Lungo", "run", 1], quality: ["⚡", "Ripetute / soglia", "run", 1], hills: ["⛰", "Salite", "run", 1], trail: ["🌲", "Trail", "run", 1],
  walk: ["🚶", "Camminata", "walk", 0], bike: ["🚴", "Gravel / bici", "bike", 0], rollers: ["🚲", "Rulli", "bike", 0], gym: ["🏋️", "Forza", "gym", 0], mobility: ["🧘", "Mobilità", "mob", 0], rest: ["😴", "Riposo", "rest", 0],
};
export const rawPlan = (env) => getPlan(env);
const getPlan = async (env) => { const p = await env.KV.get("plan", "json"); return Array.isArray(p) ? p : []; };
export const savePlan = (env, p) => putPlan(env, p);
const putPlan = (env, p) => env.KV.put("plan", JSON.stringify(p.sort((a, b) => a.d.localeCompare(b.d)).filter((x) => x.d > add(romeDay(), -400)).slice(-1200)));

/** Che tipo di allenamento è, da sport e titolo (Garmin, Runna e altre app, in inglese o italiano). */
export function kindOf(sport, title) {
  const s = String(sport || "").toLowerCase(), t = String(title || "").toLowerCase();
  if (/strength|cardio|hiit|fitness/.test(s) || /strength|forza|palestra|core|gym/.test(t)) return "gym";
  if (/yoga|pilates|mobility|stretch/.test(s + " " + t) || /mobilit/.test(t)) return "mobility";
  if (/cycl|bik/.test(s)) return /indoor|virtual|rull/.test(s + " " + t) ? "rollers" : "bike";
  if (/walk|hik/.test(s)) return "walk";
  if (/rest|riposo/.test(t)) return "rest";
  if (/hill|salit/.test(t)) return "hills";
  if (/trail/.test(s + " " + t)) return "trail";
  if (/long|lungo/.test(t)) return "long";
  if (/tempo|threshold|soglia|interval|ripet|repeat|\breps?\b|speed|veloc|fartlek|progress|pyramid|over.?under|time trial|race pace|\d\s?x\s?\d|\b\d{3,4}\s?m?s\b/.test(t)) return "quality";
  return "easy";
}
/** Allinea il programma al calendario Garmin. Quello che Cri sposta da noi resta dove l'ha messo; se cambia data su Garmin, seguo Garmin. */
export function syncGarmin(raw, cal, today, ours, pushed, at) {
  if (!cal || !Array.isArray(cal.items)) return false;
  let moved = false;
  // una corsa nostra spostata a mano su Garmin: la seguo, ma solo se il calendario è stato letto dopo il nostro ultimo invio
  for (const [id, o] of Object.entries(pushed || {})) {
    const x = raw.find((p) => p.id === id); if (!x || x.done || x.off || !o.w || !o.seen || !(at > o.at) || x.d !== o.d || o.d < today) continue;
    const c = cal.items.find((q) => String(q.w) === String(o.w));
    if (c && ISO.test(c.d || "") && c.d !== o.d) { x.d = c.d; x.lock = true; moved = true; }
    else if (!c && o.d >= cal.from && o.d <= cal.to && !x.nogar) { x.nogar = true; moved = true; } // tolta da Garmin: resta da noi, non la riscrivo
  }
  // quelli scritti da noi sul calendario Garmin sono già nel programma: non li rileggo come se fossero di un'altra app
  if (ours) cal = { ...cal, items: cal.items.filter((x) => !ours.has(String(x.w))) };
  let ch = moved; const ids = new Set(cal.items.map((x) => x.id));
  for (const c of cal.items) {
    if (!c.id || !ISO.test(c.d || "")) continue;
    let x = raw.find((p) => p.gid === c.id);
    // Runna può riscrivere lo stesso allenamento con un numero nuovo: lo riconosco da titolo e data e tengo lo spostamento
    if (!x) { x = raw.find((p) => p.gid && !ids.has(p.gid) && p.gd === c.d && p.title === c.t); if (x) { x.gid = c.id; ch = true; } }
    if (!x) { raw.push({ id: "g" + c.id, gid: c.id, gd: c.d, src: "garmin", d: c.d, title: c.t, kind: kindOf(c.s, c.t), km: c.km || null, min: c.min || null, dplus: null, note: c.n || "" }); ch = true; continue; }
    if (x.gd !== c.d) { x.gd = c.d; x.d = c.d; ch = true; }
    if (!x.mine && (x.title !== c.t || (c.km || null) !== x.km || (c.min || null) !== x.min)) { Object.assign(x, { title: c.t, kind: kindOf(c.s, c.t), km: c.km || null, min: c.min || null, note: c.n || "" }); ch = true; }
  }
  // tolto da Garmin (piano cambiato): lo tolgo anche qui, ma solo da oggi in poi e nel periodo letto
  for (let i = raw.length - 1; i >= 0; i--) { const p = raw[i]; if (p.gid && !ids.has(p.gid) && !p.done && p.gd >= today && p.gd >= cal.from && p.gd <= cal.to) { raw.splice(i, 1); ch = true; } }
  return ch;
}
const full = (C) => [...C.plan, ...C.hidden];

async function context(env) {
  // RS: cosa è sbloccato e a che gradino della ripartenza siamo
  const [PU, CFG, G, all, races, rec, log] = await Promise.all([env.KV.get("garmin_pushed", "json"), env.KV.get("train_cfg", "json"), env.KV.get("garmin_ext", "json"), getPlan(env), env.KV.get("races", "json"), env.KV.get("recupero", "json"), env.KV.get("gym_log", "json")]);
  const today = romeDay(), pause = await pauseGet(env);
  if (syncGarmin(all, G && G.calendar, today, new Set(Object.values((PU && PU.items) || {}).map((x) => String(x.w))), (PU && PU.items) || {}, (G && G.at) || 0)) await putPlan(env, all);
  const plan = all.filter((p) => !p.off), hidden = all.filter((p) => p.off);
  const recEnd = rec && rec.date && !rec.cleared && add(rec.date, rec.fullDays || 42) > today ? add(rec.date, rec.fullDays || 42) : null;
  const RS = restart(rec, (G && G.activities) || [], today);
  return { P: trackPaces(G), runs: Math.max(1, Math.min(7, (CFG && CFG.runs) || 3)), gat: (G && G.at) || 0, pause, hi: +((CFG && CFG.easyHi) || 0) || null, rollers: !!(CFG && CFG.rollers), RS, today, plan, hidden, acts: ((G && G.activities) || []).filter((a) => a.start), races: (Array.isArray(races) ? races : []).filter((r) => ISO.test(r.date || "")), recEnd, log: Array.isArray(log) ? log : [] };
}
/** Turni miei e di casa: { giorno: { v, off, red, wife, slot } }. slot = quando si riesce ad allenarsi. */
const shiftsOf = async (env, from, n) => {
  const [s, cal] = await Promise.all([myShifts(env, from, n).catch(() => null), env.KV.get("calendar", "json").catch(() => null)]), W = (cal && cal.shifts && cal.shifts.days) || {}, S = (s && s.days) || {}, out = {};
  for (let i = 0; i < n; i++) { const d = add(from, i), wife = W[d] || null; out[d] = { ...(S[d] || {}), wife, slot: slotFor(S[d] && S[d].v, wife, 75, d) }; }
  return out;
};
const hoursOf = (s) => { const m = s && s.v ? String(s.v).match(/(\d{1,2})(?::\d\d)?\s*[-–]\s*(\d{1,2})/) : null; return m ? [+m[1], +m[2]] : null; };
const isNight = (s) => { const h = hoursOf(s); return !!h && h[1] < h[0] && h[0] >= 19; };

const inPause = (C, d) => !!C.pause && d >= C.pause.from && (!C.pause.to || d <= C.pause.to);
/** Cosa non torna mettendo l'allenamento x in quel giorno (elenco di avvisi, vuoto = va bene). */
function check(C, x, sh) {
  const w = [], K = KINDS[x.kind] || KINDS.easy, hard = K[3], others = C.plan.filter((p) => p.id !== x.id);
  if (x.kind === "rest") return w;
  if (inPause(C, x.d) && !["walk", "mobility"].includes(x.kind)) w.push("in quei giorni sei in pausa");
  if (C.recEnd && x.d < C.recEnd && x.kind !== "walk") w.push("sei ancora nel periodo di recupero: serve il via del medico");
  if (C.RS.hold.includes("gym") && x.kind === "gym") w.push("per pesi manca ancora il via del medico");
  if (C.RS.active && (hard || x.kind === "trail")) w.push("sei in ripartenza: per ora solo corsa lenta e cammino, i lavori duri arrivano dopo");
  if (hard) {
    const near = others.filter((p) => (KINDS[p.kind] || [])[3] && Math.abs(gap(p.d, x.d)) <= 1);
    if (near.length) w.push(`${near[0].d === x.d ? "lo stesso giorno" : "il giorno " + (near[0].d < x.d ? "prima" : "dopo")} c'è già un lavoro duro (${KINDS[near[0].kind][1]}): meglio almeno un giorno facile in mezzo`);
    const g = others.find((p) => p.kind === "gym" && gap(p.d, x.d) === 1);
    if (g && x.kind !== "long") w.push("il giorno prima c'è palestra: le gambe potrebbero essere pesanti");
    if (isNight(sh[add(x.d, -1)]) || isNight(sh[x.d])) w.push("c'è di mezzo un turno di notte: meglio facile o riposo");
  }
  const sl = sh[x.d] && sh[x.d].slot;
  if (sl && !sl.ok && !["mobility", "rest", "rollers", "gym"].includes(x.kind)) w.push(sl.why + ": difficile uscire");
  if (K[2] === "run") { const nr = others.find((p) => (KINDS[p.kind] || [])[2] === "run" && !p.done && gap(p.d, x.d) === 0); if (nr) w.push("quel giorno c'è già un'altra corsa"); }
  for (const r of C.races) { const n = gap(x.d, r.date); if (n >= 1 && n <= (r.km >= 15 ? 4 : 2) && (hard || x.kind === "gym")) w.push(`tra ${n} ${n === 1 ? "giorno" : "giorni"} c'è ${r.name}: arriva riposato`); if (n < 0 && n >= -3 && hard) w.push(`hai appena corso ${r.name}: prima recupera`); }
  if (x.km && K[2] === "run") {
    const past = Math.max(0, ...C.acts.filter((a) => isRun(a) && a.km && a.start.slice(0, 10) < x.d && a.start.slice(0, 10) >= add(x.d, -30)).map((a) => a.km));
    const pl = Math.max(0, ...others.filter((p) => p.km && (KINDS[p.kind] || [])[2] === "run" && p.d >= C.today && p.d < x.d && p.d >= add(x.d, -30)).map((p) => p.km));
    const top = Math.max(past, pl);
    if (top && x.km > top * 1.1 + 0.05) w.push(`${x.km} km sono oltre il 10% in più della tua uscita più lunga in 30 giorni (${r1(top)} km): fermati a circa ${r1(top * 1.1)}`);
    else if (!top && x.km > 5) w.push("non risultano corse nei 30 giorni prima: riparti da 3-5 km, anche alternando corsa e cammino");
  }
  const busy = new Set(others.filter((p) => !["rest", "mobility", "walk"].includes(p.kind)).map((p) => p.d));
  if (!["mobility", "walk"].includes(x.kind)) { let n = 1; for (let i = 1; busy.has(add(x.d, -i)); i++) n++; for (let i = 1; busy.has(add(x.d, i)); i++) n++; if (n >= 7) w.push(`sarebbero ${n} giorni di fila: lascia almeno un giorno di riposo a settimana`); }
  return w;
}
/** Il giorno vicino (entro 3) dove non ci sono avvisi. */
function better(C, x, sh) {
  for (const n of [1, -1, 2, -2, 3, -3]) { const d = add(x.d, n); if (d < C.today || C.races.some((r) => r.date === d) || C.plan.some((p) => p.d === d && p.id !== x.id && p.kind !== "mobility")) continue; if (!check(C, { ...x, d }, sh).length) return d; }
  return null;
}
async function verdict(env, C, x) {
  if (x.d < C.today) return { ok: true, warn: [], msg: "Salvato" };
  const sh = await shiftsOf(env, add(x.d, -5), 11), warn = check(C, x, sh), b = warn.length ? better(C, x, sh) : null;
  return { ok: true, id: x.id, warn, better: b, betterIt: b ? it(b) : null, msg: warn.length ? "Salvato, ma guarda cosa dice il coach" : "Salvato: va bene così" };
}

export async function planEdit(env, b) {
  if (b.op === "pause") return pauseSet(env, b);
  if (b.op === "resume") return pauseEnd(env);
  const C = await context(env), num = (v, max) => { const n = parseFloat(String(v ?? "").replace(",", ".")); return n > 0 ? Math.min(n, max) : null; };
  const x = C.plan.find((p) => p.id === b.id);
  if (b.op === "add" || (b.op === "save" && x)) {
    if (!KINDS[b.kind] || !ISO.test(b.d || "")) return { ok: false, msg: "Scegli tipo e giorno" };
    if (x && x.kind !== b.kind) { delete x.ses; delete x.steps; delete x.title; } else if (x && +b.min && +b.min !== x.min) delete x.steps;
    const T = b.ses && SES[b.ses] && SES[b.ses][0] === b.kind ? b.ses : null;
    if (isTest(T) && C.RS.active && (KINDS[b.kind] || [])[3]) return { ok: false, msg: "Questo test è al massimo: si sblocca finita la ripartenza. Adesso va bene il test aerobico" };
    const e = { ...(x || { id: newId(), src: "io" }), ...(T ? { ses: T } : {}), d: b.d, kind: b.kind, min: num(b.min, 1500) || (T && SES[T][2]) || null, km: num(b.km, 400), dplus: num(b.dplus, 20000), note: String(b.note || "").slice(0, 200) };
    if (x) Object.assign(x, e); else C.plan.push(e);
    if (e.gid) (x || e).mine = true;
    if (x) x.lock = true; (x || e).touch = Date.now();
    await putPlan(env, full(C));
    return verdict(env, C, e);
  }
  if (!x && ["move", "del", "done"].includes(b.op)) return { ok: false, msg: "Allenamento non trovato" };
  if (b.op === "move") { const d = ISO.test(b.d || "") ? b.d : add(x.d, Math.max(-60, Math.min(60, +b.n || 0))); x.d = d; x.lock = true; x.touch = Date.now(); delete x.nogar; await putPlan(env, full(C)); const v = await verdict(env, C, x); return { ...v, msg: `${x.title || KINDS[x.kind][1]} spostato a ${it(d)}${v.warn.length ? "" : ": va bene così"}${x.gid ? ". Sull'orologio resta il giorno di Garmin" : ""}` }; }
  if (b.op === "track") { // la stessa seduta, ma in pista e in metri
    const T = x && !x.done && TOTRACK[x.ses || sesOf(x)]; if (!T) return { ok: false, msg: "Questa seduta non ha una versione in pista" };
    Object.assign(x, { kind: "quality", ses: T, min: SES[T][2], km: null, dplus: null, note: "", lock: true, touch: Date.now() }); delete x.steps; delete x.title; if (x.gid) x.mine = true;
    await putPlan(env, full(C)); return { ok: true, id: x.id, warn: [], msg: `Fatto: ${SES[T][1]}. I tempi al giro sono nella scheda` };
  }
  if (b.op === "short") { // versione corta: 20 minuti facili, il resto non si recupera
    if (!x || x.done || (KINDS[x.kind] || [])[2] !== "run") return { ok: false, msg: "Questa seduta non ha una versione corta" };
    Object.assign(x, { kind: "easy", min: 20, km: null, dplus: null, note: "Versione corta: 20 minuti lenti. Vale come una seduta fatta.", lock: true, touch: Date.now() }); delete x.ses; delete x.steps; delete x.title;
    await putPlan(env, full(C)); return { ok: true, id: x.id, warn: [], msg: "Fatto: 20 minuti facili. Meglio corta che saltata" };
  }
  if (b.op === "ease") { // non al cento per cento: si alleggerisce, non si recupera dopo
    if (!x || x.done) return { ok: false, msg: "Allenamento non trovato" }; const K = KINDS[x.kind] || KINDS.easy;
    if (K[2] === "run") { const m = Math.max(20, Math.round(((x.min || (x.km || 5) * 7) * 0.65) / 5) * 5); Object.assign(x, { kind: "easy", min: Math.min(m, 40), km: null, dplus: null, note: "Alleggerita perché non eri al cento per cento: lenta, e se non gira torni a casa." }); delete x.ses; delete x.steps; delete x.title; }
    else Object.assign(x, { kind: "mobility", min: 15, km: null, title: undefined, note: "Al posto della seduta di oggi: solo mobilità leggera." });
    x.lock = true; x.touch = Date.now(); if (x.gid) x.mine = true; await putPlan(env, full(C)); return { ok: true, id: x.id, warn: [], msg: "Alleggerito. Ascoltarsi è parte dell'allenamento" };
  }
  if (b.op === "home") { // giornata in casa: un quarto d'ora di forza tiene viva l'abitudine
    if (!x || x.done) return { ok: false, msg: "Allenamento non trovato" }; if (C.RS.hold.includes("gym")) return { ok: false, msg: "La forza è ancora ferma: oggi riposo, va bene così" };
    Object.assign(x, { kind: "gym", title: "Forza a casa", min: 15, km: null, dplus: null, note: "Giornata in casa: apri Esercizi e scegli una scheda di forza. Un quarto d'ora vale, la corsa non si recupera.", lock: true, touch: Date.now() }); delete x.ses; delete x.steps; delete x.route; if (x.gid) x.mine = true; await putPlan(env, full(C)); return { ok: true, id: x.id, warn: [], msg: "Fatto: 15 minuti di forza a casa. L'abitudine resta viva" };
  }
  if (b.op === "del") { if (x.gid) { x.off = true; await putPlan(env, full(C)); } else await putPlan(env, full(C).filter((p) => p !== x)); return { ok: true, warn: [], msg: "Tolto dal calendario" }; }
  if (b.op === "route" && x) { x.route = /^[a-z0-9]{4,20}$/.test(b.route || "") ? b.route : null; await putPlan(env, full(C)); return { ok: true, id: x.id, warn: [], msg: x.route ? "Percorso collegato all'allenamento" : "Percorso tolto" }; }
  if (b.op === "done") { x.done = !x.done; await putPlan(env, full(C)); return { ok: true, warn: [], msg: x.done ? "✅ Fatto!" : "Rimesso da fare" }; }
  if (b.op === "week") return proposeWeek(env, C, ISO.test(b.d || "") ? b.d : C.today);
  return { ok: false, msg: "Operazione non valida" };
}

/** 🔗 Modifiche chieste dal Coach (altro progetto): passano gli stessi controlli, e quelle rischiose si fermano qui. */
export async function coachOps(env, ops) {
  const C = await context(env), out = [], sh = await shiftsOf(env, add(C.today, -2), 125), num = (v, max) => { const n = parseFloat(String(v ?? "").replace(",", ".")); return n > 0 ? Math.min(n, max) : null; }, isR = (k) => (KINDS[k] || [])[2] === "run";
  const steps = (s) => { const v = (Array.isArray(s) ? s : []).slice(0, 30).map((q) => ({ k: q && q.k, sec: Math.round(Math.max(10, Math.min(7200, +(q && q.sec) || 0))), ...(+(q && q.lo) >= 80 && +q.hi > +q.lo && +q.hi <= 200 ? { lo: Math.round(+q.lo), hi: Math.round(+q.hi) } : {}), t: String((q && q.t) || "").replace(/[<>]/g, "").slice(0, 80) })).filter((q) => ["warmup", "interval", "recovery", "cooldown"].includes(q.k)); return v.length ? v : null; };
  let ch = false;
  for (const o of ops.slice(0, 25)) {
    const op = String((o && o.op) || ""), x = o && o.id ? C.plan.find((p) => p.id === String(o.id)) : null, no = (msg) => out.push({ op, id: x ? x.id : (o && o.id) || null, ok: false, msg: (x ? `${KINDS[x.kind] ? KINDS[x.kind][1] : "Allenamento"} del ${it(x.d)}: ` : "") + msg });
    if (!["move", "add", "edit", "del", "done"].includes(op)) { no("operazione non valida"); continue; }
    if (op !== "add" && !x) { no("allenamento non trovato: rileggi coach_brief e usa l'ID scritto lì"); continue; }
    if (op !== "add" && x.done) { no("è già fatto, non si cambia"); continue; }
    if (op === "done") { if (x.d > C.today) { no("è nel futuro: si segna quando è fatto"); continue; } x.done = true; ch = true; out.push({ op, id: x.id, ok: true, msg: `segnato fatto: ${x.title || KINDS[x.kind][1]} del ${it(x.d)}` }); continue; }
    if (op === "del") { if (x.gid) x.off = true; else C.plan = C.plan.filter((p) => p !== x); ch = true; out.push({ op, id: x.id, ok: true, msg: `tolto ${KINDS[x.kind][1]} del ${it(x.d)}` }); continue; }
    const e = { ...(x || { id: newId(), src: "coach", km: null, min: null, dplus: null, note: "" }) };
    if (o.d !== undefined) e.d = o.d; if (op !== "move") { if (o.kind !== undefined && o.kind !== e.kind) { e.kind = o.kind; delete e.ses; delete e.steps; } if (o.ses !== undefined) { if (SES[o.ses] && SES[o.ses][0] === e.kind) { e.ses = o.ses; delete e.steps; if (SES[o.ses][2] && o.min === undefined) e.min = SES[o.ses][2]; } else { no("scheda (ses) non valida per questo tipo"); continue; } } if (o.min !== undefined) e.min = num(o.min, 600); if (o.km !== undefined) e.km = num(o.km, 100); if (o.dplus !== undefined) e.dplus = num(o.dplus, 6000); if (o.note !== undefined) e.note = String(o.note || "").replace(/[<>]/g, "").slice(0, 200); if (o.steps !== undefined) e.steps = steps(o.steps); if (!e.steps) delete e.steps; }
    if (!KINDS[e.kind]) { no("tipo di allenamento non valido"); continue; }
    if (!ISO.test(e.d || "") || isNaN(Date.parse(e.d)) || add(e.d, 0) !== e.d || e.d < C.today || e.d > add(C.today, 120)) { no("il giorno deve essere tra oggi e i prossimi 4 mesi"); continue; }
    const rest = C.plan.filter((p) => p !== x), hard = (KINDS[e.kind] || [])[3];
    if (C.recEnd && e.d < C.recEnd && e.kind !== "walk") { no("manca ancora il via del medico"); continue; }
    if (inPause(C, e.d) && !["walk", "mobility"].includes(e.kind)) { no("in quel giorno sei in pausa: prima chiudila con resume, oppure scegli un giorno dopo"); continue; }
    if (C.RS.hold.includes("gym") && e.kind === "gym") { no("per i pesi manca ancora il via del medico"); continue; }
    if (C.RS.active && (hard || e.kind === "trail") && gap(C.today, e.d) < 35) { no("sei in ripartenza: per ora solo corsa lenta e cammino, i lavori duri dopo 12 corse o 5 settimane"); continue; }
    if (isR(e.kind) && rest.some((p) => p.d === e.d && isR(p.kind) && !p.done)) { no("quel giorno c'è già un'altra corsa: prima sposta o togli quella"); continue; }
    if (isR(e.kind) && op !== "move") {
      const w0 = add(e.d, -30), past = C.acts.filter((a) => isRun(a) && a.start.slice(0, 10) >= w0), pl = rest.filter((p) => isR(p.kind) && p.d >= w0 && p.d < e.d), M = Math.max(30, ...past.map((a) => a.min || 0), ...pl.map((p) => p.min || 0)), Q = Math.max(4, ...past.map((a) => a.km || 0), ...pl.map((p) => p.km || 0));
      const mM = Math.ceil((M * 1.1) / 5) * 5, mQ = r1(Q * 1.1 + 0.05); // oltre il 10% della più lunga gli infortuni crescono (BJSM 2025, 5205 persone)
      if (e.min && e.min > mM) { no(`${Math.round(e.min)} minuti sono troppi rispetto all'uscita più lunga degli ultimi 30 giorni (${Math.round(M)}): al massimo ${mM}`); continue; }
      if (e.km && e.km > mQ) { no(`${r1(e.km)} km sono troppi rispetto all'uscita più lunga degli ultimi 30 giorni (${r1(Q)}): al massimo ${mQ}`); continue; }
    }
    if (isR(e.kind)) { const m0 = add(e.d, -wd(e.d)), wk = new Set([...rest.filter((p) => isR(p.kind) && p.d >= m0 && p.d <= add(m0, 6) && (p.done || p.d >= C.today)).map((p) => p.d), ...C.acts.filter(isRun).map((a) => a.start.slice(0, 10)).filter((d) => d >= m0 && d <= add(m0, 6))]).size; if (wk + 1 > C.runs + 1) { no(`sarebbero ${wk + 1} corse in una settimana: il massimo adesso è ${C.runs + 1}`); continue; } }
    if (o.why !== undefined) e.why = String(o.why || "").replace(/[<>]/g, "").slice(0, 240);
    if (e.kind === "gym" && op !== "move") { if (GYM[o.gy]) { const z = GYM[o.gy]; Object.assign(e, { gy: o.gy, title: z.n, ex: [z.warm, ...z.list.map(([m, a, b]) => `${MAC[m].n} ${a}x${b}`), z.end] }); if (!o.min) e.min = z.min; } if (o.title !== undefined) e.title = String(o.title || "").replace(/[<>]/g, "").slice(0, 60) || undefined; if (o.ex !== undefined) e.ex = (Array.isArray(o.ex) ? o.ex : []).map((q) => String(q || "").replace(/[<>]/g, "").slice(0, 110)).filter(Boolean).slice(0, 12); } else if (op !== "move") delete e.ex;
    if (o.route !== undefined) e.route = /^[a-z0-9]{4,20}$/.test(o.route || "") ? o.route : null;
    e.by = "coach"; e.lock = true; e.touch = Date.now(); delete e.nogar; if (e.gid) e.mine = true;
    if (x) { Object.assign(x, e); if (!e.steps) delete x.steps; if (!e.ses) delete x.ses; } else C.plan.push(e);
    ch = true; const w = check(C, x || e, sh);
    out.push({ op, id: e.id, ok: true, ...(e.why ? { why: e.why } : {}), msg: `${KINDS[e.kind][1]}${e.min ? " " + e.min + " min" : ""}${e.km ? " " + e.km + " km" : ""} ${it(e.d)}`, ...(w.length ? { warn: w } : {}) });
  }
  if (ch) await putPlan(env, full(C));
  return out;
}

/** Mette le corse nei giorni migliori della settimana: niente giorni attaccati, turni di casa, gare. Il lungo è l'ultimo. */
function placeRuns(C, sh, days, items) {
  const isR = (p) => (KINDS[p.kind] || [])[2] === "run", ran = new Set([...C.acts.filter(isRun).map((a) => a.start.slice(0, 10)), ...C.plan.filter(isR).map((p) => p.d)]);
  const k = Math.min(items.length, days.length); let best = null;
  const go = (i, from, set) => {
    if (i === k) {
      const C2 = { ...C, plan: [...C.plan, ...set.map((d, j) => ({ ...items[j], id: "t" + j, d }))] }; let sc = 0;
      set.forEach((d, j) => {
        const x = C2.plan[C.plan.length + j]; sc += check(C2, x, sh).length * 10;
        for (const o of [add(d, -1), add(d, 1)]) if (ran.has(o) || set.includes(o)) sc += 7;
        if (j === k - 1 && k > 1 && wd(d) < 5) sc += 2;
        if (sh[d] && sh[d].slot) { const q = sh[d].slot; if (!q.known) sc += 0.5; else if (q.ok && !q.best) sc += 1.5; if (q.late) sc += 1; }
        sc += j ? Math.max(0, 3 - gap(set[j - 1], d)) * 0.6 : 0; sc += wd(d) * 0.01;
      });
      if (!best || sc < best.sc) best = { sc, set: [...set] };
      return;
    }
    for (let q = from; q < days.length; q++) go(i + 1, q + 1, [...set, days[q]]);
  };
  go(0, 0, []);
  return best ? best.set.map((d, j) => ({ ...items[j], d })) : [];
}

/** 🧠 Il coach propone la settimana: riempie solo i giorni liberi, parte da quello che fai davvero. */
async function proposeWeek(env, C, day) {
  const mon = add(day, -wd(day)), sh = await shiftsOf(env, add(mon, -1), 9);
  if (C.recEnd && mon < C.recEnd) return { ok: false, msg: `Sei nel periodo di recupero (fino al ${it(C.recEnd)}): la settimana te la propongo quando il medico dà il via. Intanto puoi segnare camminate, se te le ha consigliate.` };
  if (C.pause && (!C.pause.to || mon <= C.pause.to)) return { ok: false, msg: "Sei in pausa: la settimana te la propongo quando riprendi" };
  if (gap(C.today, mon) > 9) return { ok: false, msg: "Una settimana alla volta: questa la preparo quando ci arriviamo, in base a come sono andate le altre." };
  if (add(mon, 6) < C.today) return { ok: false, msg: "Questa settimana è già passata" };
  const free = [0, 1, 2, 3, 4, 5, 6].map((i) => add(mon, i)).filter((d) => d >= C.today && !C.plan.some((p) => p.d === d) && !C.races.some((r) => r.date === d));
  if (free.length < 2) return { ok: false, msg: "In questa settimana non ci sono abbastanza giorni liberi" };
  const runs = C.acts.filter((a) => isRun(a) && a.km), recent = runs.filter((a) => a.start.slice(0, 10) >= add(C.today, -28)).length;
  const plannedRuns = C.plan.filter((p) => (KINDS[p.kind] || [])[2] === "run" && p.km && p.d < mon && p.d >= add(mon, -30) && p.d >= C.today);
  const longest = Math.max(0, ...runs.filter((a) => a.start.slice(0, 10) >= add(mon, -30)).map((a) => a.km), ...plannedRuns.map((p) => p.km));
  const race = C.races.filter((r) => r.date >= mon && !r.easy).sort((a, b) => a.date.localeCompare(b.date))[0], toRace = race ? gap(mon, race.date) : 999;
  // 🚦 esame di passaggio: decide se si sale, si resta o si scende
  const GT = await gateOf(env).catch(() => null), gv = GT ? GT.v : "hold", mx = Math.max(20, ...C.acts.filter((a) => isRun(a) && a.start.slice(0, 10) >= add(C.today, -14)).map((a) => Math.round((a.min || 0) / 5) * 5));
  let S, why;
  if (C.RS.active) {
    const n0 = C.RS.lvl + C.plan.filter((p) => (KINDS[p.kind] || [])[2] === "run" && p.d >= C.today && p.d < mon && !p.done).length;
    S = [0, 1, 2].map((i) => { const [m, t] = step(n0 + i); const q = gv === "up" ? m : gv === "hold" ? Math.min(m, mx) : Math.max(20, Math.round((Math.min(m, mx) * GV.down[2]) / 5) * 5); return ["easy", q, null, (q === m ? t : `${q}' di corsa lenta.`) + STOP]; });
    S.push(C.RS.hold.includes("gym") ? ["mobility", 15, null, "Caviglie, anche e schiena, senza forzare."] : ["gym", 30, null, "In palestra, solo macchine e leggero: apri Palestra, la scheda è pronta."]); why = "Ripartenza dolce: tre uscite lente, un gradino alla volta.";
  } else if (recent < 4) { S = [["easy", 25, 3, "Alterna 2' di corsa lenta e 1' di cammino. Deve sembrarti facile."], ["easy", 25, 3, "Come la prima: 2' corsa, 1' cammino."], ["easy", 30, 4, "3' corsa, 1' cammino se stai bene."], ["gym", 30, null, "In palestra, solo macchine e leggero: apri Palestra, la scheda è pronta."], ["mobility", 15, null, "Anche, caviglie e schiena."]]; why = "Riparti dopo uno stop: poche uscite corte, niente di veloce."; }
  else {
    const L = Math.min(Math.floor(longest * GV[gv][2] * 10) / 10, race ? goalOf(race.km || 10)[1] : 16), e = r1(Math.max(4, L * 0.55)), taper = toRace <= 13, hill = race && race.dplus >= 200;
    if (taper) { S = [["easy", null, e, "Tranquillo, con 4 allunghi da 20\"."], ["easy", null, r1(e * 0.8), "Tranquillo."], ["mobility", 15, null, "Sciolto."]]; why = `Scarico: tra ${toRace} giorni c'è ${race.name}.`; }
    else { S = [["long", null, L, "Facile: devi riuscire a parlare."], (hill ? gap("2027-01-04", mon) % 21 < 14 : gap("2027-01-04", mon) % 14 < 7) ? ["hills", 45, null, "15' facili, 6 × 1' in salita col ritorno di passo, 10' facili."] : ["quality", 45, null, "15' facili, 3 × 8' al ritmo soglia con 2' piano, 10' facili."], ["easy", null, e, "Sotto la zona 2."], ["gym", 45, null, "In palestra, solo macchine: apri Palestra, la scheda è pronta con i tuoi pesi."], ["rollers", 40, null, "Rulli o gravel facile: fondo senza impatto."]]; why = gv === "down" ? `Settimana più leggera, uscita lunga di ${L} km.` : `Uscita lunga di ${L} km, un solo altro lavoro duro e almeno un giorno libero.`; if (gv === "down") S = S.map((x) => (["quality", "hills"].includes(x[0]) ? ["easy", 30, null, "Facile e basta: questa settimana si recupera."] : x)); }
  }
  // schede: si avanza contando le sedute di quel tipo fatte o già in programma
  { const n = {}; for (const p of C.plan) if (p.d < mon && !p.off && (p.done || p.d >= C.today)) n[p.kind] = (n[p.kind] || 0) + 1;
    S = S.map(([k, m, q, t]) => { if ((KINDS[k] || [])[2] !== "run") return [k, m, q, t]; const s = C.RS.active ? null : pick(k, n[k] || 0, race && race.dplus >= 200); n[k] = (n[k] || 0) + 1; return s && s !== "base" && s !== "lungo" ? [k, SES[s][2] || m, SES[s][2] ? null : q, SES[s][5], s] : [k, m, q, t]; }); }
  // ogni quarta settimana di fila si alleggerisce: un quinto in meno e niente lavori duri
  { let k = 0; for (let w = 1; w <= 12; w++) { const a = add(mon, -7 * w), b = add(a, 6), d = new Set([...runs.map((x) => x.start.slice(0, 10)), ...C.plan.filter((p) => (KINDS[p.kind] || [])[2] === "run" && p.d >= C.today).map((p) => p.d)].filter((x) => x >= a && x <= b)); if (d.size < 2) break; k++; }
    if (k % 4 === 3) { S = S.map(([q, m, km, t, s]) => (["quality", "hills"].includes(q) ? ["easy", 35, null, "Settimana leggera: facile e basta."] : (KINDS[q] || [])[2] === "run" ? [q === "long" ? "easy" : q, m && Math.max(20, Math.round((m * 0.8) / 5) * 5), km && r1(km * 0.8), t, q === "long" ? undefined : s] : [q, m, km, t])); why = "Settimana leggera: dopo tre settimane di lavoro il corpo assorbe e diventa più forte."; } }
  const ext = C.plan.filter((p) => p.gid && p.d >= mon && p.d <= add(mon, 6) && (KINDS[p.kind] || [])[2] === "run").length;
  if (ext >= 2) { S = S.filter((x) => KINDS[x[0]][2] !== "run"); why = "Le corse di questa settimana arrivano già dal tuo piano su Garmin: aggiungo solo forza, mobilità e rulli."; }
  if (C.RS.hold.includes("gym")) S = S.filter((x) => x[0] !== "gym");
  if (GT && GT.items.some((x) => x.id === "dolore" && x.s >= 3)) S = S.map((x) => (x[0] === "gym" ? ["mobility", 15, null, "Con un dolore segnato niente carichi: solo mobilità dolce, senza toccare la zona."] : x));
  if (!C.rollers) S = S.filter((x) => x[0] !== "rollers"); // finché i rulli non ci sono
  const put = [], C2 = { ...C, plan: [...C.plan] };
  // prima le corse, tutte insieme (il lungo per ultimo), poi il resto nei giorni che restano
  { const R = S.filter((x) => KINDS[x[0]][2] === "run"), L = R.findIndex((x) => x[0] === "long"); if (L >= 0) R.push(R.splice(L, 1)[0]); S = S.filter((x) => KINDS[x[0]][2] !== "run");
    const doneR = C.acts.filter((a) => isRun(a) && a.start.slice(0, 10) >= mon && a.start.slice(0, 10) <= add(mon, 6)).length + C.plan.filter((p) => (KINDS[p.kind] || [])[2] === "run" && p.d >= C.today && p.d >= mon && p.d <= add(mon, 6)).length;
    for (const p of placeRuns(C, sh, free, R.slice(0, Math.max(0, C.runs - doneR)).map(([kind, min, km, note, ses]) => ({ id: newId(), src: "coach", kind, min, km, dplus: null, note, ...(ses ? { ses } : {}) })))) { p.id = newId(); put.push(p); C2.plan.push(p); } }
  for (const [kind, min, km, note] of S) {
    const left = free.filter((d) => !put.some((p) => p.d === d));
    if (left.length <= (free.length >= 6 ? 1 : 0)) break; // tengo un giorno libero
    const sc = (d) => { const x = { id: "?", d, kind, km }, h = hoursOf(sh[d]); return check(C2, x, sh).length * 10 + (KINDS[kind][3] && h ? 2 : 0) + (kind === "long" && wd(d) < 5 ? 3 : 0) + (put.some((p) => p.kind === kind && Math.abs(gap(p.d, d)) === 1) ? 4 : 0) + wd(d) * 0.01; };
    const d = left.sort((a, b) => sc(a) - sc(b))[0];
    if (sc(d) >= 10 && kind !== "easy") continue;
    const e = { id: newId(), src: "coach", d, kind, min, km, dplus: null, note }; put.push(e); C2.plan.push(e);
  }
  if (!put.length) return { ok: false, msg: "Non trovo giorni adatti in questa settimana" };
  if (GT) { why = `${GV[gv][0]} ${GV[gv][1]}: ${GT.why}. ${why}`; for (const p of put) if ((KINDS[p.kind] || [])[2] === "run") p.why = `${GV[gv][1]}: ${GT.why}.`;
    const XL = ((await env.KV.get("exam_log", "json")) || []).filter((x) => x.w !== mon); XL.unshift({ w: mon, d: C.today, v: gv, why: GT.why, long: Math.max(0, ...put.map((p) => p.min || Math.round((p.km || 0) * 7))) }); await env.KV.put("exam_log", JSON.stringify(XL.slice(0, 120))); }
  await putPlan(env, [...C2.plan, ...C.hidden]);
  return { ok: true, warn: [], msg: `Ho messo ${put.length} allenamenti. ${why} Spostali come vuoi.` };
}

/** 🔁 Il calendario si tiene in ordine da solo: Garmin/Runna comanda, le corse saltate si spostano, la settimana nuova si prepara.
 *  Non tocca mai quello che Cri ha messo o spostato a mano. Gira quando arrivano dati nuovi o cambiano i turni. */
export async function planTick(env) {
  await pauseTick(env);
  const C = await context(env), cal = await env.KV.get("calendar", "json").catch(() => null), sig = [C.today, C.gat, JSON.stringify((cal && cal.shifts && cal.shifts.days) || {}).length, C.plan.length].join("|");
  const S = (await env.KV.get("plan_auto", "json")) || { log: [] };
  if (S.sig === sig) return null;
  const isR = (p) => (KINDS[p.kind] || [])[2] === "run", mon = add(C.today, -wd(C.today)), out = [], say = (t) => out.push(t);
  if (!C.recEnd && !(C.pause && C.pause.from <= add(C.today, 7))) {
    // 1) settimane con corse da Garmin (Runna o altro): tolgo le mie
    const gw = new Set(C.plan.filter((p) => p.gid && isR(p) && p.d >= mon).map((p) => add(p.d, -wd(p.d)))), rm = C.plan.filter((p) => p.src === "coach" && isR(p) && !p.done && p.d >= C.today && gw.has(add(p.d, -wd(p.d))));
    if (rm.length) { C.plan = C.plan.filter((p) => !rm.includes(p)); say(`⌚ Ci sono le corse del calendario Garmin: ho tolto ${rm.length} ${rm.length === 1 ? "mia proposta" : "mie proposte"}`); }
    // 2) corse fatte: segno ✅; corse saltate da poco: le tolgo dal giorno passato e risistemo la settimana
    const ran = C.acts.filter(isRun).map((a) => a.start.slice(0, 10));
    for (const p of C.plan) if (isR(p) && !p.done && p.d <= C.today && ran.includes(p.d)) p.done = true;
    const mine = (p) => p.src === "coach" && isR(p) && !p.done && (!p.lock || (p.by === "coach" && p.d < C.today)), sh = await shiftsOf(env, add(mon, -2), 18);
    for (const m0 of [mon, add(mon, 7)]) {
    const end = add(m0, 6);
    const miss = C.plan.filter((p) => mine(p) && p.d < C.today && p.d >= m0), next = C.plan.filter((p) => mine(p) && p.d >= C.today && p.d >= m0 && p.d <= end);
    const doneN = new Set(ran.filter((d) => d >= m0 && d <= end)).size, fixed = C.plan.filter((p) => isR(p) && !mine(p) && !p.done && p.d >= C.today && p.d >= m0 && p.d <= end).length, want = Math.max(0, Math.min(C.runs - doneN - fixed, miss.length + next.length));
    const bad = next.some((p) => { const s = sh[p.d] && sh[p.d].slot; return (s && !s.ok) || ran.includes(add(p.d, -1)) || (ran.includes(p.d)); });
    if (miss.length || bad || next.length > want) {
      const items = [...miss, ...next].sort((a, b) => a.d.localeCompare(b.d)).slice(0, want), rest = C.plan.filter((p) => !miss.includes(p) && !next.includes(p)), days = [];
      for (let d = m0 > C.today ? m0 : C.today; d <= end; d = add(d, 1)) if (!C.races.some((r) => r.date === d) && !ran.includes(d) && !rest.some((p) => p.d === d && isR(p))) days.push(d);
      const placed = placeRuns({ ...C, plan: rest }, sh, days, items).filter((p) => { const s = sh[p.d].slot; return s.ok && !ran.includes(add(p.d, -1)) && !rest.some((q) => isR(q) && Math.abs(gap(q.d, p.d)) <= 1); }).filter((p, i, v) => !i || gap(v[i - 1].d, p.d) > 1);
      for (const p of placed) { const o = items.find((x) => x.id === p.id); if (o && o.d !== p.d) say(`${miss.includes(o) ? "🔁 Corsa saltata" : "🔁 Corsa"} di ${it(o.d)}: spostata a ${it(p.d)}`); }
      const lost = items.length - placed.length; if (lost > 0) say(`😌 ${lost === 1 ? "Una corsa non ci sta" : lost + " corse non ci stanno"} più in questa settimana: niente recuperi forzati, si riparte lunedì`);
      C.plan = [...rest, ...placed];
    }
    }
    await putPlan(env, full(C));
    // 3) da giovedì preparo la settimana dopo, se è ancora vuota
    const nx = add(mon, 7), C3 = await context(env);
    if (wd(C.today) >= 3 && S.prep !== nx && !C3.plan.some((p) => isR(p) && p.d >= nx && p.d <= add(nx, 6))) { const r = await proposeWeek(env, C3, nx); if (r.ok) S.prep = nx, say(`🧠 Preparata la settimana che parte ${it(nx)}. ${String(r.msg).replace(/^Ho messo \d+ allenamenti\. /, "").replace(/ Spostali come vuoi\.$/, "")}`); }
  } else await putPlan(env, full(C));
  S.sig = [C.today, C.gat, JSON.stringify((cal && cal.shifts && cal.shifts.days) || {}).length, (await getPlan(env)).filter((p) => !p.off).length].join("|"); S.at = Date.now();
  S.log = [...out.map((t) => ({ d: C.today, t })), ...(S.log || [])].slice(0, 30);
  await env.KV.put("plan_auto", JSON.stringify(S));
  return out;
}

/** Calendario da from per n giorni: gare, programma (con avvisi), cose fatte, turni di Cri. */
export async function planApi(env, from, n = 100) {
  const C = await context(env);
  from = ISO.test(from || "") ? from : C.today.slice(0, 8) + "01"; n = Math.max(7, Math.min(190, +n || 100));
  const to = add(from, n), sh = await shiftsOf(env, from, n), days = {};
  const D = (d) => (days[d] = days[d] || { races: [], plan: [], done: [] });
  for (const r of C.races) if (r.date >= from && r.date < to) D(r.date).races.push({ name: r.name, km: r.km, dplus: r.dplus || 0, trail: !!r.trail, registered: !!r.registered });
  const fam = {};
  for (const a of C.acts) { const d = a.start.slice(0, 10), f = isRun(a) ? "run" : /cycl|bik|ride|gravel/i.test(a.type || "") ? "bike" : /strength|fitness|hiit/i.test(a.type || "") ? "gym" : /walk|hik/i.test(a.type || "") ? "walk" : "mob"; (fam[d] = fam[d] || new Set()).add(f); if (d >= from && d < to) D(d).done.push({ f, id: a.id, t: `${{ run: "🏃", bike: "🚴", gym: "🏋️", walk: "🚶", mob: "🧘" }[f]} ${a.km ? r1(a.km) + " km" : Math.round(a.min || 0) + "'"}`, min: a.min || 0, km: a.km || 0 }); }
  for (const g of C.log) { const f = (fam[g.d] = fam[g.d] || new Set()); if (g.ex.length) f.add("gym"); for (const c of g.cardio) f.add({ run: "run", bike: "bike", walk: "walk" }[c.k] || "mob"); if (g.d >= from && g.d < to) D(g.d).done.push({ f: "log", t: "📝 " + [...g.ex.map(exLine), ...g.cardio.map(cardioLine)].join(", "), min: 0, km: 0 }); }
  for (const x of joinRelax(await relaxLog(env, "cri"), C.acts)) if (!x.act && !/^forza/.test(x.r)) { (fam[x.d] = fam[x.d] || new Set()).add("mob"); if (x.d >= from && x.d < to) D(x.d).done.push({ f: "mob", t: "🧘 Esercizi " + Math.max(1, Math.round((x.e - x.s) / 60000)) + "'", min: 0, km: 0 }); }
  for (const p of C.plan) if (p.d >= from && p.d < to) { const K = KINDS[p.kind] || KINDS.easy; D(p.d).plan.push({ ...p, icon: K[0], fam: K[3] ? "hard" : K[2], name: p.title || K[1], type: K[1], done: !!p.done || !!(fam[p.d] && fam[p.d].has(K[2])), warn: p.d >= C.today && !p.done ? check(C, p, sh) : [], sheet: K[2] === "run" ? sheet(p, C.hi, C.P) : null }); }
  for (const [d, s] of Object.entries(sh)) if (s && (s.v || s.off) && d >= from && d < to) D(d).shift = String(s.v || s.off).slice(0, 14);
  for (const [d, s] of Object.entries(sh)) if (d >= from && d < to) { if (s.wife) D(d).wife = String(s.wife).slice(0, 24); if (d >= C.today) D(d).slot = s.slot; }
  // come sta andando: programma degli ultimi 28 giorni
  const past = C.plan.filter((p) => p.d < C.today && p.d >= add(C.today, -28) && p.kind !== "rest"), ok = past.filter((p) => p.done || (fam[p.d] && fam[p.d].has((KINDS[p.kind] || [])[2]))).length;
  return { today: C.today, pause: C.pause, runs: C.runs, auto: ((await env.KV.get("plan_auto", "json")) || {}).log || [], from, n, days, kinds: Object.fromEntries(Object.entries(KINDS).map(([k, v]) => [k, [v[0], v[1]]])), recEnd: C.recEnd, kept: past.length ? { ok, tot: past.length } : null, next: C.races.filter((r) => r.date >= C.today).sort((a, b) => a.date.localeCompare(b.date)).slice(0, 3).map((r) => ({ name: r.easy ? r.name.split(" · ")[0] + " (lungo tranquillo)" : r.name, d: r.date, easy: !!r.easy, days: gap(C.today, r.date) })) };
}
/** Riga di oggi per il buongiorno (null se in programma non c'è niente). */
export async function planToday(env) {
  const d = romeDay(), p = (await context(env)).plan.filter((x) => x.d === d && !x.done);
  return p.length ? p.map((x) => { const K = KINDS[x.kind] || KINDS.easy; return `${K[0]} ${x.title || K[1]}${x.km ? " " + x.km + " km" : ""}${x.min ? " " + x.min + "'" : ""}${x.note ? " · " + x.note : ""}`; }) : null;
}
