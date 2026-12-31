// 🧭 Come stiamo andando: le ultime 4 settimane contro le 4 prima. Poche righe, dette chiare: cosa cresce, cosa guardare, dove andiamo.
// Un dato entra solo se c'è abbastanza materiale per dirlo. Niente voti inventati e niente giudizi medici.
import { isRun } from "./metrics.js";
import { seasonApi } from "./season.js";
import { GV } from "./gate.js";

const DAY = 864e5, romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" }), add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10);
const avg = (v) => { v = v.filter((x) => x != null && !isNaN(x)); return v.length ? v.reduce((a, b) => a + b, 0) / v.length : null; }, r1 = (x) => Math.round(x * 10) / 10, n1 = (x) => String(r1(x)).replace(".", ",");
/** Confronto secco: s 1 meglio, 0 uguale, -1 da guardare. */
export function compare({ today, runs, days, vo2, eff, gym, streakW, back }) {
  const O = [], put = (k, icon, name, s, t) => O.push({ k, icon, name, s, t }), W = (lo, hi) => runs.filter((a) => a.start.slice(0, 10) > add(today, lo) && a.start.slice(0, 10) <= add(today, hi)), N = W(-28, 0), P = W(-56, -28), km = (v) => v.reduce((s, a) => s + (a.km || 0), 0), up = (v) => v.reduce((s, a) => s + (a.elev || 0), 0);
  if (streakW) put("cost", "🔥", "Costanza", streakW >= 2 ? 1 : 0, `${streakW} ${streakW === 1 ? "settimana" : "settimane"} di fila con almeno una corsa`);
  if (N.length || P.length) { const a = km(N), b = km(P); put("vol", "🛣", "Chilometri", a > b * 1.08 ? 1 : a < b * 0.8 ? (back ? 0 : -1) : 0, `${n1(a)} km in ${N.length} corse, ${b ? `prima ${n1(b)} in ${P.length}` : "prima niente corse"}`); }
  if (N.length && P.length) { const a = Math.max(...N.map((x) => x.km || 0)), b = Math.max(...P.map((x) => x.km || 0)); if (a > b * 1.05) put("long", "📏", "Uscita lunga", 1, `${n1(a)} km, prima ${n1(b)}`); if (up(N) > Math.max(150, up(P) * 1.15)) put("up", "⛰", "Salita", 1, `${Math.round(up(N))} m, prima ${Math.round(up(P))}`); }
  if (eff && eff.pct != null && eff.n >= 3) put("eff", "🫀", "Motore", eff.pct >= 1 ? 1 : eff.pct <= -2 ? (back ? 0 : -1) : 0, eff.pct >= 1 ? `con lo stesso cuore fai ${n1(eff.pct)}% di strada in più` : eff.pct <= -2 ? `con lo stesso cuore fai ${n1(-eff.pct)}% di strada in meno${back ? ", normale quando si riparte" : ""}` : "stabile");
  if (vo2 && vo2.length > 1) { const l = vo2[vo2.length - 1], p = [...vo2].reverse().find((x) => x[0] <= add(today, -25)); if (p) { const d = r1(l[1] - p[1]); put("vo2", "🏅", "VO2max", d >= 0.4 ? 1 : d <= -0.8 ? (back ? 0 : -1) : 0, `${n1(l[1])}, un mese fa ${n1(p[1])}`); } }
  const D = (k, a, b) => { const v = days.filter((x) => x.date > add(today, a) && x.date <= add(today, b)).map((x) => x[k]).filter((x) => x); return v.length >= 7 ? avg(v) : null; };
  { const a = D("rhr", -14, 0), b = D("rhr", -42, -14); if (a && b) put("rhr", "💤", "Battiti a riposo", a <= b - 1.5 ? 1 : a >= b + 3 ? -1 : 0, `${Math.round(a)}, prima ${Math.round(b)}`); }
  { const a = D("hrv", -14, 0), b = D("hrv", -42, -14); if (a && b) put("hrv", "🌿", "HRV, il recupero", a >= b * 1.05 ? 1 : a <= b * 0.9 ? -1 : 0, `${Math.round(a)} ms, prima ${Math.round(b)}`); }
  { const a = D("sleepSec", -14, 0), b = D("sleepSec", -42, -14), h = (s) => `${Math.floor(s / 3600)}h${String(Math.floor((s % 3600) / 60)).padStart(2, "0")}`; if (a && b) put("sleep", "🌙", "Sonno", a >= b + 900 ? 1 : a < 6.5 * 3600 || a <= b - 1800 ? -1 : 0, `${h(a)} a notte, prima ${h(b)}`); }
  { const G = (gym || []).filter((e) => (e.ex || []).length), a = G.filter((e) => e.d > add(today, -28)).length, b = G.filter((e) => e.d > add(today, -56) && e.d <= add(today, -28)).length, best = {}; for (const e of G) for (const x of e.ex) if (x.kg && x.mk) (best[x.mk] = best[x.mk] || []).push([e.d, x.kg, x.n]);
    if (a || b) put("gym", "🏋️", "Palestra", a > b ? 1 : a < b ? -1 : 0, `${a} ${a === 1 ? "seduta" : "sedute"}, prima ${b}`); const g = Object.values(best).filter((v) => v.length > 1).map((v) => ({ n: v[0][2], a: v[0][1], b: v[v.length - 1][1] })).filter((x) => x.b > x.a).sort((x, y) => y.b / y.a - x.b / x.a)[0]; if (g) put("kg", "💪", g.n, 1, `da ${n1(g.a)} a ${n1(g.b)} kg`); }
  return O;
}
export async function progress(env, S0) {
  const g = (k) => env.KV.get(k, "json"), today = romeDay(), [G, L, V, GL, REC, RV, RC] = await Promise.all([g("garmin_ext"), g("lab"), g("vo2_hist"), g("gym_log"), g("recupero"), g("race_reviews"), g("races")]); if (!G) return { empty: true };
  const S = S0 || (await seasonApi(env)), back = !!(REC && REC.cleared && REC.clearedAt && add(REC.clearedAt, 90) > today), L0 = compare({ today, runs: (G.activities || []).filter((a) => a.start && isRun(a)), days: (G.days || []).filter((d) => d.date), vo2: V, eff: L && L.mx && L.mx.eff, gym: GL, streakW: S.streak ? S.streak.w : 0, back });
  const up = L0.filter((x) => x.s > 0), watch = L0.filter((x) => x.s < 0), last = Object.entries(RV || {}).map(([id, v]) => ({ ...v, r: (RC || []).find((x) => x.id === id) })).filter((x) => x.r).sort((a, b) => b.r.date.localeCompare(a.r.date))[0], GT = S.gate, nx = (S.steps || []).find((x) => !x.done && !x.ok);
  const race = (RC || []).filter((r) => r.date >= today && !r.easy).sort((a, b) => a.date.localeCompare(b.date))[0], left = race ? Math.round((Date.parse(race.date) - Date.parse(today)) / DAY) : null;
  const say = back && up.length >= watch.length ? "Stai ripartendo, e nel verso giusto." : up.length >= 3 && up.length > watch.length ? "Stai crescendo." : watch.length > up.length ? "Periodo da gestire con calma." : "Stai tenendo: la base si costruisce così.";
  return { today, say, back, up, watch, flat: L0.filter((x) => !x.s), dir: { exam: GT ? { v: GT.v, icon: GV[GT.v][0], t: GV[GT.v][1], why: GT.why } : null, race: race ? { id: race.id, name: race.name.split(" · ")[0], left } : null, step: nx ? nx.t || nx.name || null : null }, race: last && last.r.date > add(today, -120) ? { name: last.r.name.split(" · ")[0], built: last.built || "", next: last.next || "" } : null };
}
export async function progressLines(env) {
  const P = await progress(env); if (P.empty) return []; const f = (v) => v.map((x) => `${x.name}: ${x.t}`).join(" · ") || "niente di netto";
  return ["", "## Come stiamo andando (4 settimane contro le 4 prima; lui lo legge in Atleta)", `${P.say} Cresce → ${f(P.up)}. Da guardare → ${f(P.watch)}. Stabile → ${f(P.flat)}.`, ...(P.race ? [`Ultima gara, ${P.race.name}: costruito → ${P.race.built || "da scrivere"}; prossimo passo → ${P.race.next || "da scrivere"}`] : [])];
}
