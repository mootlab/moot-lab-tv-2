// 🗓 Calendario del coach: allenamenti in programma (inseriti da Cri o proposti), gare, cose fatte e turni.
// Ogni volta che si aggiunge o si sposta qualcosa il coach ricontrolla i giorni vicini e dice cosa non torna.
// Dati solo nel database ("plan"). Regole con fonte: vedi body.js (singola uscita, forza).
import { restart, step, STOP } from "./restart.js";
import { isRun } from "./training.js";
import { myShifts } from "./myshifts.js";
import { cardioLine, exLine } from "./body.js";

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
  walk: ["🚶", "Camminata", "walk", 0], bike: ["🚴", "Gravel / bici", "bike", 0], rollers: ["🚲", "Rulli", "bike", 0], gym: ["🏋️", "Palestra", "gym", 0], mobility: ["🧘", "Mobilità", "mob", 0], rest: ["😴", "Riposo", "rest", 0],
};
const getPlan = async (env) => { const p = await env.KV.get("plan", "json"); return Array.isArray(p) ? p : []; };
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
export function syncGarmin(raw, cal, today) {
  if (!cal || !Array.isArray(cal.items)) return false;
  let ch = false; const ids = new Set(cal.items.map((x) => x.id));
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
  const [G, all, races, rec, log] = await Promise.all([env.KV.get("garmin_ext", "json"), getPlan(env), env.KV.get("races", "json"), env.KV.get("recupero", "json"), env.KV.get("gym_log", "json")]);
  const today = romeDay();
  if (syncGarmin(all, G && G.calendar, today)) await putPlan(env, all);
  const plan = all.filter((p) => !p.off), hidden = all.filter((p) => p.off);
  const recEnd = rec && rec.date && !rec.cleared && add(rec.date, rec.fullDays || 42) > today ? add(rec.date, rec.fullDays || 42) : null;
  const RS = restart(rec, (G && G.activities) || [], today);
  return { RS, today, plan, hidden, acts: ((G && G.activities) || []).filter((a) => a.start), races: (Array.isArray(races) ? races : []).filter((r) => ISO.test(r.date || "")), recEnd, log: Array.isArray(log) ? log : [] };
}
const shiftsOf = async (env, from, n) => { const s = await myShifts(env, from, n).catch(() => null); return (s && s.days) || {}; };
const hoursOf = (s) => { const m = s && s.v ? String(s.v).match(/(\d{1,2})(?::\d\d)?\s*[-–]\s*(\d{1,2})/) : null; return m ? [+m[1], +m[2]] : null; };
const isNight = (s) => { const h = hoursOf(s); return !!h && h[1] < h[0] && h[0] >= 19; };

/** Cosa non torna mettendo l'allenamento x in quel giorno (elenco di avvisi, vuoto = va bene). */
function check(C, x, sh) {
  const w = [], K = KINDS[x.kind] || KINDS.easy, hard = K[3], others = C.plan.filter((p) => p.id !== x.id);
  if (x.kind === "rest") return w;
  if (C.recEnd && x.d < C.recEnd && x.kind !== "walk") w.push("sei ancora nel periodo di recupero: serve il via del chirurgo");
  if (C.RS.hold.includes("gym") && x.kind === "gym") w.push("per pesi e addominali manca ancora il via del chirurgo");
  if (C.RS.active && (hard || x.kind === "trail")) w.push("sei in ripartenza: per ora solo corsa lenta e cammino, i lavori duri arrivano dopo");
  if (hard) {
    const near = others.filter((p) => (KINDS[p.kind] || [])[3] && Math.abs(gap(p.d, x.d)) <= 1);
    if (near.length) w.push(`${near[0].d === x.d ? "lo stesso giorno" : "il giorno " + (near[0].d < x.d ? "prima" : "dopo")} c'è già un lavoro duro (${KINDS[near[0].kind][1]}): meglio almeno un giorno facile in mezzo`);
    const g = others.find((p) => p.kind === "gym" && gap(p.d, x.d) === 1);
    if (g && x.kind !== "long") w.push("il giorno prima c'è palestra: le gambe potrebbero essere pesanti");
    if (isNight(sh[add(x.d, -1)]) || isNight(sh[x.d])) w.push("c'è di mezzo un turno di notte: meglio facile o riposo");
  }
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
  const C = await context(env), num = (v, max) => { const n = parseFloat(String(v ?? "").replace(",", ".")); return n > 0 ? Math.min(n, max) : null; };
  const x = C.plan.find((p) => p.id === b.id);
  if (b.op === "add" || (b.op === "save" && x)) {
    if (!KINDS[b.kind] || !ISO.test(b.d || "")) return { ok: false, msg: "Scegli tipo e giorno" };
    const e = { ...(x || { id: newId(), src: "io" }), d: b.d, kind: b.kind, min: num(b.min, 1500), km: num(b.km, 400), dplus: num(b.dplus, 20000), note: String(b.note || "").slice(0, 200) };
    if (x) Object.assign(x, e); else C.plan.push(e);
    if (e.gid) (x || e).mine = true;
    await putPlan(env, full(C));
    return verdict(env, C, e);
  }
  if (!x && ["move", "del", "done"].includes(b.op)) return { ok: false, msg: "Allenamento non trovato" };
  if (b.op === "move") { const d = ISO.test(b.d || "") ? b.d : add(x.d, Math.max(-60, Math.min(60, +b.n || 0))); x.d = d; await putPlan(env, full(C)); const v = await verdict(env, C, x); return { ...v, msg: `${x.title || KINDS[x.kind][1]} spostato a ${it(d)}${v.warn.length ? "" : ": va bene così"}${x.gid ? ". Sull'orologio resta il giorno di Garmin" : ""}` }; }
  if (b.op === "del") { if (x.gid) { x.off = true; await putPlan(env, full(C)); } else await putPlan(env, full(C).filter((p) => p !== x)); return { ok: true, warn: [], msg: "Tolto dal calendario" }; }
  if (b.op === "done") { x.done = !x.done; await putPlan(env, full(C)); return { ok: true, warn: [], msg: x.done ? "✅ Fatto!" : "Rimesso da fare" }; }
  if (b.op === "week") return proposeWeek(env, C, ISO.test(b.d || "") ? b.d : C.today);
  return { ok: false, msg: "Operazione non valida" };
}

/** 🧠 Il coach propone la settimana: riempie solo i giorni liberi, parte da quello che fai davvero. */
async function proposeWeek(env, C, day) {
  const mon = add(day, -wd(day)), sh = await shiftsOf(env, add(mon, -1), 9);
  if (C.recEnd && mon < C.recEnd) return { ok: false, msg: `Sei nel periodo di recupero (fino al ${it(C.recEnd)}): la settimana te la propongo quando il chirurgo dà il via. Intanto puoi segnare camminate, se te le ha consigliate.` };
  if (gap(C.today, mon) > 9) return { ok: false, msg: "Una settimana alla volta: questa la preparo quando ci arriviamo, in base a come sono andate le altre." };
  if (add(mon, 6) < C.today) return { ok: false, msg: "Questa settimana è già passata" };
  const free = [0, 1, 2, 3, 4, 5, 6].map((i) => add(mon, i)).filter((d) => d >= C.today && !C.plan.some((p) => p.d === d) && !C.races.some((r) => r.date === d));
  if (free.length < 2) return { ok: false, msg: "In questa settimana non ci sono abbastanza giorni liberi" };
  const runs = C.acts.filter((a) => isRun(a) && a.km), recent = runs.filter((a) => a.start.slice(0, 10) >= add(C.today, -28)).length;
  const plannedRuns = C.plan.filter((p) => (KINDS[p.kind] || [])[2] === "run" && p.km && p.d < mon && p.d >= add(mon, -30) && p.d >= C.today);
  const longest = Math.max(0, ...runs.filter((a) => a.start.slice(0, 10) >= add(mon, -30)).map((a) => a.km), ...plannedRuns.map((p) => p.km));
  const race = C.races.filter((r) => r.date >= mon && !r.easy).sort((a, b) => a.date.localeCompare(b.date))[0], toRace = race ? gap(mon, race.date) : 999;
  let S, why;
  if (C.RS.active) {
    const n0 = C.RS.lvl + C.plan.filter((p) => (KINDS[p.kind] || [])[2] === "run" && p.d >= C.today && p.d < mon && !p.done).length;
    S = [0, 1, 2].map((i) => { const [m, t] = step(n0 + i); return ["easy", m, null, t + STOP]; });
    S.push(C.RS.hold.includes("gym") ? ["mobility", 15, null, "Caviglie, anche e schiena, senza sforzare l'addome."] : ["gym", 30, null, "Leggero, a corpo libero: squat, affondi, ponte, polpacci."]); why = "Ripartenza dolce: tre uscite lente, un gradino alla volta.";
  } else if (recent < 4) { S = [["easy", 25, 3, "Alterna 2' di corsa lenta e 1' di cammino. Deve sembrarti facile."], ["easy", 25, 3, "Come la prima: 2' corsa, 1' cammino."], ["easy", 30, 4, "3' corsa, 1' cammino se stai bene."], ["gym", 30, null, "Leggero, a corpo libero: squat, affondi, ponte, polpacci. Addominali solo se il chirurgo ha detto sì."], ["mobility", 15, null, "Anche, caviglie e schiena."]]; why = "Riparti dopo uno stop: poche uscite corte, niente di veloce."; }
  else {
    const L = Math.floor(longest * 11) / 10, e = r1(Math.max(4, L * 0.55)), taper = toRace <= 13, hill = race && race.dplus >= 200;
    if (taper) { S = [["easy", null, e, "Tranquillo, con 4 allunghi da 20\"."], ["easy", null, r1(e * 0.8), "Tranquillo."], ["mobility", 15, null, "Sciolto."]]; why = `Scarico: tra ${toRace} giorni c'è ${race.name}.`; }
    else { S = [["long", null, L, "Facile: devi riuscire a parlare."], hill || gap("2027-01-04", mon) % 14 < 7 ? ["hills", 45, null, "15' facili, 6 × 1' in salita col ritorno di passo, 10' facili."] : ["quality", 45, null, "15' facili, 3 × 8' al ritmo soglia con 2' piano, 10' facili."], ["easy", null, e, "Sotto la zona 2."], ["gym", 40, null, "Gambe e core: squat, stacchi rumeni, affondi, polpacci, plank. Carichi impegnativi ma puliti."], ["rollers", 40, null, "Rulli o gravel facile: fondo senza impatto."]]; why = `Lungo fino a ${L} km (al massimo il 10% in più della tua uscita più lunga), un solo altro lavoro duro e almeno un giorno libero.`; }
  }
  const ext = C.plan.filter((p) => p.gid && p.d >= mon && p.d <= add(mon, 6) && (KINDS[p.kind] || [])[2] === "run").length;
  if (ext >= 2) { S = S.filter((x) => KINDS[x[0]][2] !== "run"); why = "Le corse di questa settimana arrivano già dal tuo piano su Garmin: aggiungo solo forza, mobilità e rulli."; }
  if (C.RS.hold.includes("gym")) S = S.filter((x) => x[0] !== "gym");
  const put = [], C2 = { ...C, plan: [...C.plan] };
  for (const [kind, min, km, note] of S) {
    const left = free.filter((d) => !put.some((p) => p.d === d));
    if (left.length <= (free.length >= 6 ? 1 : 0)) break; // tengo un giorno libero
    const sc = (d) => { const x = { id: "?", d, kind, km }, h = hoursOf(sh[d]); return check(C2, x, sh).length * 10 + (KINDS[kind][3] && h ? 2 : 0) + (kind === "long" && wd(d) < 5 ? 3 : 0) + (put.some((p) => p.kind === kind && Math.abs(gap(p.d, d)) === 1) ? 4 : 0) + wd(d) * 0.01; };
    const d = left.sort((a, b) => sc(a) - sc(b))[0];
    if (sc(d) >= 10 && kind !== "easy") continue;
    const e = { id: newId(), src: "coach", d, kind, min, km, dplus: null, note }; put.push(e); C2.plan.push(e);
  }
  if (!put.length) return { ok: false, msg: "Non trovo giorni adatti in questa settimana" };
  await putPlan(env, [...C2.plan, ...C.hidden]);
  return { ok: true, warn: [], msg: `Ho messo ${put.length} allenamenti. ${why} Spostali come vuoi.` };
}

/** Calendario da from per n giorni: gare, programma (con avvisi), cose fatte, turni di Cri. */
export async function planApi(env, from, n = 100) {
  const C = await context(env);
  from = ISO.test(from || "") ? from : C.today.slice(0, 8) + "01"; n = Math.max(7, Math.min(190, +n || 100));
  const to = add(from, n), sh = await shiftsOf(env, from, n), days = {};
  const D = (d) => (days[d] = days[d] || { races: [], plan: [], done: [] });
  for (const r of C.races) if (r.date >= from && r.date < to) D(r.date).races.push({ name: r.name, km: r.km, dplus: r.dplus || 0, trail: !!r.trail, registered: !!r.registered });
  const fam = {};
  for (const a of C.acts) { const d = a.start.slice(0, 10), f = isRun(a) ? "run" : /cycl|bik|ride|gravel/i.test(a.type || "") ? "bike" : /strength|fitness|hiit/i.test(a.type || "") ? "gym" : /walk|hik/i.test(a.type || "") ? "walk" : "mob"; (fam[d] = fam[d] || new Set()).add(f); if (d >= from && d < to) D(d).done.push({ f, t: `${{ run: "🏃", bike: "🚴", gym: "🏋️", walk: "🚶", mob: "🧘" }[f]} ${a.km ? r1(a.km) + " km" : Math.round(a.min || 0) + "'"}`, min: a.min || 0, km: a.km || 0 }); }
  for (const g of C.log) { const f = (fam[g.d] = fam[g.d] || new Set()); if (g.ex.length) f.add("gym"); for (const c of g.cardio) f.add({ run: "run", bike: "bike", walk: "walk" }[c.k] || "mob"); if (g.d >= from && g.d < to) D(g.d).done.push({ f: "log", t: "📝 " + [...g.ex.map(exLine), ...g.cardio.map(cardioLine)].join(", "), min: 0, km: 0 }); }
  for (const p of C.plan) if (p.d >= from && p.d < to) { const K = KINDS[p.kind] || KINDS.easy; D(p.d).plan.push({ ...p, icon: K[0], fam: K[3] ? "hard" : K[2], name: p.title || K[1], type: K[1], done: !!p.done || !!(fam[p.d] && fam[p.d].has(K[2])), warn: p.d >= C.today && !p.done ? check(C, p, sh) : [] }); }
  for (const [d, s] of Object.entries(sh)) if (s && (s.v || s.off) && d >= from && d < to) D(d).shift = String(s.v || s.off).slice(0, 14);
  // come sta andando: programma degli ultimi 28 giorni
  const past = C.plan.filter((p) => p.d < C.today && p.d >= add(C.today, -28) && p.kind !== "rest"), ok = past.filter((p) => p.done || (fam[p.d] && fam[p.d].has((KINDS[p.kind] || [])[2]))).length;
  return { today: C.today, from, n, days, kinds: Object.fromEntries(Object.entries(KINDS).map(([k, v]) => [k, [v[0], v[1]]])), recEnd: C.recEnd, kept: past.length ? { ok, tot: past.length } : null, next: C.races.filter((r) => r.date >= C.today).sort((a, b) => a.date.localeCompare(b.date)).slice(0, 3).map((r) => ({ name: r.easy ? r.name.split(" · ")[0] + " (lungo tranquillo)" : r.name, d: r.date, easy: !!r.easy, days: gap(C.today, r.date) })) };
}
/** Riga di oggi per il buongiorno (null se in programma non c'è niente). */
export async function planToday(env) {
  const d = romeDay(), p = (await context(env)).plan.filter((x) => x.d === d && !x.done);
  return p.length ? p.map((x) => { const K = KINDS[x.kind] || KINDS.easy; return `${K[0]} ${x.title || K[1]}${x.km ? " " + x.km + " km" : ""}${x.min ? " " + x.min + "'" : ""}${x.note ? " · " + x.note : ""}`; }) : null;
}
