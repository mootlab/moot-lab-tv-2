// 🚦 L'esame di passaggio: si cresce quando il corpo ha assorbito, non perché è arrivato lunedì.
// Tre risposte (si sale, si resta, si scende), come nello studio dove il carico veniva deciso da HRV, recupero percepito e rapporto battiti-passo
// (Nuuttila e altri, Med Sci Sports Exerc 2022: discesa del 25%, salita a piccoli passi). Soglie nostre, prudenti. Non è una diagnosi.
import { partyNight } from "./feste.js";
import { isRun } from "./metrics.js";

const DAY = 864e5, r1 = (x) => Math.round(x * 10) / 10, n = (x) => String(r1(x)).replace(".", ",");
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" }), add = (d, k) => new Date(Date.parse(d + "T12:00:00Z") + k * DAY).toISOString().slice(0, 10), gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / DAY);
const avg = (v) => { v = v.filter((x) => x != null && !isNaN(x)); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; }, sd = (v) => { v = v.filter((x) => x != null); const m = avg(v); return v.length < 14 ? null : Math.sqrt(avg(v.map((x) => (x - m) ** 2))); };
const dt = (d, o) => new Date(d + "T12:00:00Z").toLocaleDateString("it-IT", { day: "numeric", month: "long", timeZone: "UTC", ...o });
const RK = ["easy", "long", "quality", "hills", "trail"];

/** runs = archivio del laboratorio · days = giorni Garmin · back = da quando si è ripartiti. Ogni voce: s = 0 bene, 1 segnale, 2 forte, null = non so. */
export function gate({ today, acts, runs, days, plan, rpe, marks, weights, back }) {
  const A = (acts || []).filter((a) => isRun(a) && a.start && a.min >= 12), last10 = A.filter((a) => a.start.slice(0, 10) > add(today, -10)), I = [], put = (id, name, s, txt, soft) => I.push({ id, name, s, txt, ...(soft ? { soft: true } : {}) });
  const R = Object.values(runs || {}).sort((a, b) => (a.d + a.h).localeCompare(b.d + b.h)), long = last10.length ? last10.reduce((a, b) => (b.min > a.min ? b : a)) : null, L = long && R.find((x) => x.id === String(long.id)), F = (id) => (rpe && rpe[id] && rpe[id].r) || null;
  // 1. fatto quello che c'era
  const P = (plan || []).filter((p) => !p.off && RK.includes(p.kind) && p.d < today && p.d >= add(today, -10)), ok = P.filter((p) => p.done || A.some((a) => a.start.slice(0, 10) === p.d)).length;
  put("fatto", "Corse fatte", !P.length ? (last10.length >= 2 ? 0 : 1) : ok / P.length >= 0.66 ? 0 : 1, P.length ? `${ok} su ${P.length} in programma, ultimi 10 giorni` : `${last10.length} negli ultimi 10 giorni`);
  // 2. l'uscita più lunga: finita, e con il cuore stabile
  if (long) { const dr = L && L.drift != null ? L.drift : null, short = L && L.plan && L.plan.pct != null && L.plan.pct < 80; put("lunga", "Uscita più lunga", dr != null && dr > 8 ? 2 : short || (dr != null && dr > 5) ? 1 : dr == null ? null : 0, `${dt(long.start.slice(0, 10), { weekday: "long" })}, ${Math.round(long.min)} minuti: ${short ? "accorciata rispetto al programma" : dr == null ? "deriva del cuore non leggibile" : dr > 5 ? `cuore salito a parità di passo (deriva ${n(dr)}%)` : "cuore stabile fino in fondo"}`); }
  // 3. fatica detta nelle corse facili e lunghe
  const E = last10.filter((a) => { const p = (plan || []).find((q) => q.d === a.start.slice(0, 10)); return !p || ["easy", "long"].includes(p.kind); }).map((a) => F(a.id)).filter(Boolean), m = E.length ? Math.max(...E.slice(-3)) : null;
  put("fatica", "Fatica percepita", m == null ? null : m >= 8 ? 2 : m >= 6 ? 1 : 0, m == null ? "non me l'hai detta: basta un tocco dopo la corsa" : m >= 6 ? `una corsa facile ti è costata ${m} su 10` : "le facili sono rimaste facili");
  // 4. rendimento: solo corse dopo la ripartenza, per non confrontarsi con prima dello stop
  const Q = R.filter((x) => x.ef && (!back || x.d >= back) && !(x.plan && ["quality", "hills"].includes(x.plan.kind))), now = avg(Q.slice(-2).map((x) => x.ef)), was = Q.length >= 5 ? avg(Q.slice(-8, -2).map((x) => x.ef)) : null, pc = was ? (now / was - 1) * 100 : null;
  put("rendimento", "Rendimento", pc == null ? null : pc <= -4 ? 1 : 0, pc == null ? "servono 5 corse dalla ripartenza per giudicarlo" : pc <= -4 ? `serve più cuore del solito per lo stesso passo (${n(pc)}%)` : pc >= 2 ? `in crescita (+${n(pc)}%)` : "stabile");
  // 5-6. recupero: conta la tua normalità, non quella degli altri
  const D = (days || []).filter((x) => x.date <= today), w7 = D.slice(-7), b60 = D.slice(-67, -7), hv = avg(w7.map((x) => x.hrv)), hm = avg(b60.map((x) => x.hrv)), hs = sd(b60.map((x) => x.hrv)), rh = avg(w7.map((x) => x.rhr)), rm = avg(b60.map((x) => x.rhr));
  const lowH = hv != null && hs && hv < hm - 0.75 * hs, hiR = rh != null && rm != null && rh > rm + 4, no = hv == null && rh == null; put("recupero", "HRV e battiti a riposo", no ? null : lowH && hiR ? 2 : lowH || hiR ? 1 : 0, no ? "mancano le notti" : lowH || hiR ? [lowH ? `HRV ${Math.round(hv)}, sotto la tua norma` : "", hiR ? `battiti a riposo ${Math.round(rh)}, ${Math.round(rh - rm)} sopra il solito` : ""].filter(Boolean).join(" e ") : `nella tua norma (HRV ${hv == null ? "–" : Math.round(hv)}, ${rh == null ? "–" : Math.round(rh)} battiti)`);
  const sl = avg(w7.filter((x) => !partyNight(x.date)).map((x) => x.sleepSec)); put("sonno", "Sonno", sl == null ? null : sl < 6.3 * 3600 ? 1 : 0, sl == null ? "mancano le notti" : `${n(sl / 3600)} ore di media in 7 notti`, true);
  // 7. dolori
  const M = (marks || []).filter((x) => x.level), pm = M.length ? M.reduce((a, b) => (b.level > a.level ? b : a)) : null; put("dolore", "Dolori", !pm ? 0 : pm.level >= 4 ? 3 : 1, pm ? `${pm.note} ${pm.level} su 10` : "nessuno segnato");
  // 8. energia: se il peso scende senza volerlo, aumentare il carico non conviene
  const W = (weights || []).filter((x) => x.kg && x.date > add(today, -45)), wl = W[W.length - 1], w0 = wl && W.filter((x) => gap(x.date, wl.date) >= 20)[0], wd = w0 ? (wl.kg / w0.kg - 1) * 100 : null;
  if (wd != null && gap(wl.date, today) <= 21) put("energia", "Energia", wd <= -3 ? 1 : 0, wd <= -3 ? "peso in calo: mangia abbastanza, soprattutto nei giorni di corsa. Se continua parlane col medico" : "peso stabile", true);
  const S = I.filter((x) => x.s).sort((a, b) => b.s - a.s), pts = S.reduce((s, x) => s + x.s, 0), stop = S.some((x) => x.s >= 3), thin = last10.length < 2, know = I.filter((x) => x.s != null).length;
  const v = stop || pts >= 4 ? "down" : thin || S.some((x) => !x.soft) || S.length >= 2 ? "hold" : "up";
  return { v, at: today, items: I, know, tot: I.length, why: v === "up" ? "hai assorbito il carico, si può salire di un gradino" : v === "down" ? S.slice(0, 2).map((x) => `${x.name.toLowerCase()}: ${x.txt}`).join("; ") : thin ? "poche corse negli ultimi 10 giorni, prima si ritrova il ritmo" : `${S[0].name.toLowerCase()}: ${S[0].txt}` };
}
export const GV = { up: ["🟢", "Si sale", 1.1], hold: ["🟡", "Si resta", 1], down: ["🔴", "Si scende", 0.75] };
export async function gateOf(env) {
  const g = (k) => env.KV.get(k, "json"), today = romeDay(), [G, R, P, F, M, REC] = await Promise.all([g("garmin_ext"), g("lab_runs"), g("plan"), g("rpe_run"), g("body_marks"), g("recupero")]); if (!G) return null;
  return gate({ today, acts: G.activities, runs: R, days: G.days, plan: Array.isArray(P) ? P : [], rpe: F, marks: M, weights: G.weights, back: REC && REC.cleared ? REC.clearedAt : null });
}
/** 🪜 I prossimi gradini: cosa serve per arrivarci, contando solo quello che è stato corso davvero. */
export function ladder({ today, acts, back, weeks, streakW, runsWk }) {
  const A = (acts || []).filter((a) => isRun(a) && a.start && a.km), B = back ? A.filter((a) => a.start.slice(0, 10) >= back) : A, lm = Math.max(0, ...A.filter((a) => a.start.slice(0, 10) > add(today, -30)).map((a) => a.km)), O = [], d35 = back ? add(back, 35) : null, base = !back || (B.length >= 12 && today >= d35);
  O.push({ icon: "⚡", t: "Prime salite e ripetute", ok: base, how: base ? "sbloccate: una sola seduta così a settimana" : `${Math.min(12, B.length)} corse su 12, e non prima del ${dt(d35)}`, pct: base ? 100 : Math.min(99, Math.round((Math.min(12, B.length) / 12) * 100)) });
  const KM = [8, 10, 13, 16, 21, 25, 30, 42, 50], done = KM.filter((k) => lm >= k).pop(), next = KM.filter((k) => lm < k).slice(0, 3);
  for (const k of [...(done ? [done] : []), ...next]) { const w = (weeks || []).find((x) => x.long >= k); O.push({ icon: "🛣", km: k, t: `Uscita da ${k} km`, ok: lm >= k, how: lm >= k ? "fatta nell'ultimo mese" : w ? `se tutto fila, verso la settimana del ${dt(w.a)}` : "quando avrai una gara che la richiede", pct: Math.min(lm >= k ? 100 : 99, Math.round((lm / k) * 100)) }); }
  O.push({ icon: "🔥", t: "Quarta corsa a settimana", ok: runsWk >= 4, how: runsWk >= 4 ? "attiva" : `dopo 12 settimane di fila: sei a ${streakW || 0}`, pct: runsWk >= 4 ? 100 : Math.min(99, Math.round(((streakW || 0) / 12) * 100)) }); return O;
}
