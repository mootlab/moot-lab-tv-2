// 🗻 La stagione: dalla settimana di oggi alla prossima gara vera, una colonna per settimana. È una traccia, non un obbligo:
// il programma vero lo fa plan.js una settimana alla volta, in base a com'è andata. Crescita circa 8% a settimana, una leggera ogni quattro, scarico finale.
import { isRun } from "./metrics.js";
import { planApi, KINDS } from "./plan.js";
import { gateOf, ladder } from "./gate.js";

const DAY = 864e5, r1 = (x) => Math.round(x * 10) / 10, romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10), gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / DAY), mon = (d) => add(d, -((new Date(d + "T12:00:00Z").getUTCDay() + 6) % 7));
/** Dove conviene arrivare per una distanza: km a settimana e uscita più lunga (riferimenti indicativi, gli stessi della tenuta). */
export const goalOf = (km) => (km <= 12 ? [24, 11] : km <= 18 ? [28, 13] : km <= 24 ? [35, 17] : km <= 35 ? [45, 22] : km <= 52 ? [60, 32] : [70, 38]);
export function season({ today, race, acts, plan, back }) {
  const M0 = mon(today), R = (acts || []).filter((a) => isRun(a) && a.km && a.start), kmIn = (a, b) => R.filter((x) => { const d = x.start.slice(0, 10); return d >= a && d <= b; }), sum = (v, k) => v.reduce((s, x) => s + (x[k] || 0), 0);
  const pl = (a, b) => (plan || []).filter((p) => p.d >= a && p.d <= b && !p.off && (KINDS[p.kind] || [])[2] === "run"), pkm = (p) => p.km || (p.min ? p.min / 6.9 : 0);
  const end = race ? mon(race.date) : add(M0, 77), n = Math.max(1, Math.min(40, Math.round(gap(M0, end) / 7) + 1)), [goal, long] = race ? goalOf(race.km || 10) : [24, 11], mi = race ? Math.round((race.dplus || 0) / (race.km || 1)) : 0, W = [];
  const real4 = [1, 2, 3, 4].map((i) => sum(kmIn(add(M0, -7 * i), add(M0, -7 * i + 6)), "km")), long30 = Math.max(4, ...kmIn(add(today, -30), today).map((x) => x.km));
  let v = Math.max(9, ...real4.slice(0, 2)), L = long30, load = 0, climb = 0;
  for (let i = 0; i < n; i++) {
    const a = add(M0, 7 * i), b = add(a, 6), left = race ? n - 1 - i : 99, P = pl(a, b), done = kmIn(a, b), raceWk = race && left === 0, restart = back && b <= back;
    const light = !raceWk && left > 2 && load === 3; if (light) load = 0; else load++;
    if (i > 0 && !light) { v = Math.min(goal, v * 1.08); L = Math.min(long, L * 1.08); }
    let km = light ? v * 0.8 : v, lg = light ? L * 0.8 : L, ph = restart ? "Ripartenza" : left <= 1 ? "Scarico" : left <= 5 ? "Specifico" : left <= 11 && mi >= 12 ? "Salite" : "Base"; if (left === 1) { km = v * 0.7; lg = L * 0.6; } if (raceWk) { km = v * 0.45; lg = 0; }
    if (P.length) { const todo = P.filter((p) => !p.done && p.d >= today && !done.some((x) => x.start.slice(0, 10) === p.d)); km = sum(done, "km") + sum(todo.map((p) => ({ k: pkm(p) })), "k"); lg = Math.max(...P.map(pkm), ...done.map((x) => x.km)); if (left > 1) { v = Math.min(goal, km); L = Math.min(long, Math.max(L, lg)); } } // dove c'è già il programma vero, comanda lui
    if (!restart && mi >= 8 && left >= 1 && !light) climb = Math.min(mi, climb + mi / Math.max(6, Math.min(12, n - 6)));
    W.push({ a, ph, km: r1(km), long: lg ? r1(lg) : null, mi: raceWk ? mi : Math.round(restart ? 0 : light ? climb * 0.6 : climb), light, race: raceWk ? race.name.split(" · ")[0] : null, set: P.length > 0, real: i === 0 ? r1(sum(done, "km")) : null });
  }
  const past = [4, 3, 2, 1].map((i) => { const a = add(M0, -7 * i), q = kmIn(a, add(a, 6)); return { a, km: r1(sum(q, "km")), n: q.length }; });
  const peak = Math.max(...W.map((x) => x.long || 0));
  return { race: race ? { name: race.name, d: race.date, left: gap(today, race.date), km: race.km, mi } : null, weeks: W, past, goal, long, ready: { km: Math.min(100, Math.round((Math.max(...W.map((x) => x.km)) / goal) * 100)), long: Math.min(100, Math.round((peak / long) * 100)) } };
}
/** 🔥 Costanza: settimane dall'ultimo stop di almeno 3 settimane, confrontate con la durata solita. */
export function streak(acts, today, hist) {
  const D = [...new Set((acts || []).filter((a) => isRun(a) && a.start).map((a) => a.start.slice(0, 10)))].sort(); if (!D.length || gap(D[D.length - 1], today) >= 21) return { w: 0, usual: hist ? hist.med : null, best: hist ? hist.max : null };
  let s = D[D.length - 1]; for (let i = D.length - 1; i > 0; i--) { if (gap(D[i - 1], D[i]) >= 21) break; s = D[i - 1]; }
  return { w: Math.floor(gap(s, today) / 7) + 1, from: s, idle: gap(D[D.length - 1], today), usual: hist ? hist.med : null, best: hist ? hist.max : null };
}
export async function seasonApi(env) {
  const today = romeDay(), M0 = mon(today), [G, P, RC, L, REC, F] = await Promise.all([env.KV.get("garmin_ext", "json"), env.KV.get("plan", "json"), env.KV.get("races", "json"), env.KV.get("lab", "json"), env.KV.get("recupero", "json"), env.KV.get("rpe_run", "json")]);
  const A = ((G && G.activities) || []).filter((a) => a.start), races = (Array.isArray(RC) ? RC : []).filter((r) => r.date >= today).sort((a, b) => a.date.localeCompare(b.date)), race = races.find((r) => !r.easy && r.date > add(today, 13)) || races.find((r) => !r.easy) || null, back = REC && REC.cleared && REC.clearedAt ? add(REC.clearedAt, 35) : null;
  const S = season({ today, race, acts: A, plan: Array.isArray(P) ? P : [], back }), pa = await planApi(env, M0, 7), I = Object.values(pa.days || {}).flatMap((x) => x.plan), ring = (f) => { const v = I.filter(f); return [v.filter((p) => p.done).length, v.length]; };
  const runs = A.filter(isRun), last = runs[runs.length - 1], ask = last && gap(last.start.slice(0, 10), today) <= 2 && !(F && F[last.id]) ? { id: String(last.id), d: last.start.slice(0, 10), name: last.name || "Corsa", km: last.km } : null;
  const GT = await gateOf(env).catch(() => null), SK = streak(runs, today, L && L.story ? L.story.streaks : null), XL = (await env.KV.get("exam_log", "json")) || [];
  return { today, gate: GT, exams: XL.slice(0, 8), steps: ladder({ today, acts: A, back: REC && REC.cleared ? REC.clearedAt : null, weeks: S.weeks, streakW: SK.w, runsWk: pa.runs }), ...S, week: { runs: ring((p) => p.fam === "run" || p.fam === "hard"), gym: ring((p) => p.fam === "gym"), km: S.weeks[0].real, kmGoal: S.weeks[0].km }, streak: SK, ask, easy: races.filter((r) => r.easy).map((r) => ({ name: r.name.split(" · ")[0], d: r.date })) };
}
export const streakTxt = (s) => (!s || !s.w ? "" : `Costanza: settimana ${s.w}${s.usual ? (s.w <= s.usual ? `, di solito ti fermi dopo ${s.usual}` : s.best && s.w >= s.best ? ", è il tuo record" : `, hai già superato le tue solite ${s.usual}`) : ""}.`);
