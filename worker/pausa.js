// ⏸ Pausa: malattia, viaggio, dolore o altro. Il programma si sistema da solo e si riparte per gradi; le gare tengono la loro data.
// I giorni scelti restano buoni: scorre il contenuto (la corsa saltata passa alla prima dopo la pausa), così la crescita non fa salti.
// D1: "pausa" (quella attiva, con la copia del programma di prima) e "pausa_log" (storico).
import { rawPlan, savePlan, KINDS } from "./plan.js";
import { gymEdit, MUS } from "./body.js";

const DAY = 864e5, ISO = /^\d{4}-\d\d-\d\d$/;
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10);
const gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / DAY);
const it = (d) => new Date(d + "T12:00:00Z").toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long", timeZone: "UTC" });
export const WHY = { malato: ["😷", "Malattia"], via: ["✈️", "Via da casa"], dolore: ["🩹", "Dolore"], casa: ["🏠", "Cose di casa"], altro: ["🧳", "Impegni"] };
const run = (x) => (KINDS[x.kind] || [])[2] === "run", CONT = ["kind", "min", "km", "dplus", "note", "steps", "title", "ses", "ex", "why", "route"];
/** Quanto fare nelle prime corse dopo la pausa (1 = come previsto). */
export function ramp(why, n) {
  if (why === "malato" || why === "dolore") return n <= 3 ? [0.8] : n <= 7 ? [0.6, 0.8] : n <= 14 ? [0.5, 0.65, 0.8] : [0.4, 0.5, 0.6, 0.75, 0.9];
  return n <= 7 ? [] : n <= 14 ? [0.8] : [0.6, 0.75, 0.9];
}
/** Rifà il programma dalla copia salvata: chi cade in pausa si spegne, il contenuto scorre in avanti. eff < from = come se la pausa non ci fosse. */
export function lay(plan, P, eff) {
  const A = [];
  for (const s of P.snap) { const x = plan.find((p) => p.id === s.id); if (!x || x.done || (x.touch || 0) > P.at) continue; for (const k of CONT) if (s[k] === undefined) delete x[k]; else x[k] = s[k]; x.d = s.d; delete x.off; delete x.paused; A.push(x); }
  if (eff < P.from) return plan;
  A.sort((a, b) => a.d.localeCompare(b.d));
  const R = A.filter(run), C = R.map((x) => Object.fromEntries(CONT.filter((k) => x[k] !== undefined).map((k) => [k, x[k]]))), F = ramp(P.why, gap(P.from, eff) + 1), sick = P.why === "malato" || P.why === "dolore";
  const cut = R.filter((x) => x.d <= eff).length;
  R.filter((x) => x.d > eff).forEach((x, i) => {
    if (cut) { for (const k of CONT) delete x[k]; Object.assign(x, C[i]); }
    const f = F[i]; if (!f) return;
    if (x.min) x.min = Math.max(20, Math.round((x.min * f) / 5) * 5); if (x.km) x.km = Math.max(2.5, Math.round(x.km * f * 2) / 2);
    x.kind = "easy"; delete x.steps; delete x.title; delete x.ses; x.note = "Ripartenza dopo la pausa: lenta e facile. Se non stai bene, torna a casa.";
  });
  for (const x of A) if (x.d <= eff || (sick && !run(x) && x.kind === "gym" && gap(eff, x.d) <= 2)) { x.off = true; x.paused = true; }
  return plan;
}
const effOf = (P, today) => P.to || (today >= P.from ? add(today, 1) : P.from);
export async function pauseGet(env) { const P = await env.KV.get("pausa", "json"); return P && P.from ? { from: P.from, to: P.to || null, why: P.why, note: P.note || "", icon: WHY[P.why][0], name: WHY[P.why][1] } : null; }
export async function pauseSet(env, b) {
  const today = romeDay(), why = WHY[b.why] ? b.why : "altro", old = await env.KV.get("pausa", "json");
  let from = ISO.test(b.from || "") && add(b.from, 0) === b.from ? b.from : today, to = ISO.test(b.to || "") && add(b.to, 0) === b.to ? b.to : +b.days > 0 ? add(from, Math.min(120, Math.round(+b.days)) - 1) : null;
  if (from < today) from = today; if (from > add(today, 120)) return { ok: false, msg: "Il giorno d'inizio è troppo lontano" };
  if (to && to < from) return { ok: false, msg: "La fine viene prima dell'inizio" };
  if (to && gap(from, to) > 180) return { ok: false, msg: "Pausa troppo lunga: lasciala senza data di fine" };
  const plan = await rawPlan(env);
  if (old && old.from) { lay(plan, old, add(old.from, -1)); if (old.from < from && (!old.to || old.to >= add(from, -1))) from = old.from; }
  const snap = plan.filter((p) => !p.done && !p.off && !p.gid && p.d >= from && (run(p) || p.kind === "gym")).map((p) => ({ id: p.id, d: p.d, ...Object.fromEntries(CONT.filter((k) => p[k] !== undefined).map((k) => [k, p[k]])) }));
  const P = { at: Date.now(), from, to, why, note: String(b.note || "").replace(/[<>]/g, "").slice(0, 160), snap }; P.eff = effOf(P, today);
  lay(plan, P, P.eff); await savePlan(env, plan); await env.KV.put("pausa", JSON.stringify(P));
  return { ok: true, warn: [], msg: `${WHY[why][0]} Pausa ${from > today ? "da " + it(from) : "da oggi"}${to ? " a " + it(to) : ": quando stai bene tocca Riprendo"}. Programma e Garmin si sistemano da soli${why === "malato" ? ". Con la febbre niente sport; se dura o peggiora senti il medico" : ""}` };
}
export async function pauseEnd(env, last = null) {
  const P = await env.KV.get("pausa", "json"); if (!P || !P.from) return { ok: false, msg: "Non c'è nessuna pausa attiva" };
  const plan = await rawPlan(env), eff = last || add(romeDay(), -1);
  lay(plan, P, eff); await savePlan(env, plan); await env.KV.put("pausa", "null");
  if (eff >= P.from) { const L = (await env.KV.get("pausa_log", "json")) || []; L.push({ from: P.from, to: eff, why: P.why, note: P.note }); await env.KV.put("pausa_log", JSON.stringify(L.slice(-100))); }
  const nx = plan.filter((p) => run(p) && !p.off && !p.done && p.d >= romeDay()).sort((a, b) => a.d.localeCompare(b.d))[0];
  return { ok: true, warn: [], msg: `▶ Si riparte, per gradi.${nx ? ` Prossima corsa: ${it(nx.d)}${nx.min ? ", " + nx.min + " minuti" : ""}` : ""}` };
}
/** Senza data di fine la pausa si allunga un giorno alla volta; con la data finisce da sola. */
export async function pauseTick(env) {
  const P = await env.KV.get("pausa", "json"); if (!P || !P.from) return;
  const today = romeDay(); if (P.to && P.to < today) {
    // il dolore è ancora segnato: la pausa resta aperta finché non dice che è passato
    if (P.why !== "dolore" || !((await env.KV.get("body_marks", "json")) || []).some((x) => painRule(x.m, x.level).open || painRule(x.m, x.level).days)) { await pauseEnd(env, P.to); return; }
    P.to = null;
  }
  const e = effOf(P, today); if (e === P.eff) return;
  const plan = await rawPlan(env); lay(plan, P, e); P.eff = e; await savePlan(env, plan); await env.KV.put("pausa", JSON.stringify(P));
}

// ---------- 🩹 un dolore segnato da qualunque parte cambia anche il programma ----------
const LEGS = ["quads", "hams", "calves", "shins", "glutes", "adductors", "lowback"], BELLY = ["abs", "obliques"];
export function painRule(m, lv) {
  if (m === "chest" && lv >= 3) return { open: true, msg: "Dolore al petto: niente sport finché non hai sentito il medico. Se è forte, improvviso o con fiato corto chiama il 112." };
  if (lv >= 6 && (LEGS.includes(m) || BELLY.includes(m)) || (BELLY.includes(m) && lv >= 4)) return { open: true, msg: "Corse e forza ferme finché non passa: prima senti il medico." };
  if (LEGS.includes(m) && lv >= 4) return { days: 2, msg: "Due giorni di stop. Se tra due giorni c'è ancora, o peggiora, senti il medico o il fisioterapista." };
  if (lv >= 6) return { msg: "È forte: senti il medico prima di allenare quella zona." };
  return { msg: LEGS.includes(m) ? "Per ora il programma resta: se aumenta mentre corri, fermati." : "Segnato: evita gli esercizi che lo fanno sentire." };
}
export async function bodyEdit(env, b) {
  const r = await gymEdit(env, b); if (!r.ok) return r;
  if (b.op === "pain") {
    const q = painRule(r.m, r.level), P = await env.KV.get("pausa", "json"), has = P && P.from && P.from <= romeDay() && (!P.to || (!q.open && P.to >= add(romeDay(), 1)));
    if ((q.open || q.days) && !has) await pauseSet(env, { why: "dolore", days: q.days || 0, note: MUS[r.m][0] });
    r.stop = !!(q.open || q.days); r.msg += `. ${q.msg}`;
  }
  if (b.op === "heal") {
    const [P, M] = await Promise.all([env.KV.get("pausa", "json"), env.KV.get("body_marks", "json")]);
    if (P && P.from && P.why === "dolore" && !(M || []).some((x) => painRule(x.m, x.level).open || painRule(x.m, x.level).days)) r.msg += ". " + (await pauseEnd(env)).msg;
  }
  return r;
}
/** Dal Coach: {"pain":[{"where","level"}],"healed":["ginocchio"],"pause":{…},"resume":true} */
export async function coachHealth(env, h) {
  const out = [], put = (op, r) => out.push({ op, ok: !!r.ok, msg: String(r.msg || "").slice(0, 300) });
  for (const x of (Array.isArray(h.pain) ? h.pain : []).slice(0, 5)) { const lv = Math.round(+x.level); put("dolore", lv >= 1 && lv <= 10 ? await bodyEdit(env, { op: "pain", text: String(x.where || "").replace(/[<>]/g, "").slice(0, 80), level: lv }) : { ok: false, msg: "serve level da 1 a 10" }); }
  const hl = h.healed === "all" ? ["all"] : Array.isArray(h.healed) ? h.healed.slice(0, 5) : [];
  for (const w of hl) {
    if (w === "all") { put("guarito", await bodyEdit(env, { op: "heal" })); continue; }
    const M = (await env.KV.get("body_marks", "json")) || [], q = String(w).toLowerCase(), m = M.find((x) => x.m === q || MUS[x.m][0].toLowerCase() === q || String(x.note).toLowerCase().includes(q) || q.includes(String(x.note).toLowerCase()));
    put("guarito", m ? await bodyEdit(env, { op: "heal", m: m.m }) : { ok: false, msg: `nessun dolore segnato per "${q.slice(0, 40)}"` });
  }
  if (h.feel) put("come sta", await (await import("./signal.js")).feelSave(env, h.feel, h.feelNote));
  if (h.resume) put("riprendo", await pauseEnd(env)); else if (h.pause && typeof h.pause === "object") put("pausa", await pauseSet(env, h.pause));
  return out;
}
