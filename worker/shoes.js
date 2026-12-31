// 👟 Le tue scarpe: confronto a parità di velocità e di tipo di corsa, stato, e cosa cercare nella prossima.
// Dati: Garmin (scarpe con le loro attività, contatto, oscillazione, falcata, cadenza). Se la differenza è piccola o i periodi sono diversi, lo diciamo.
import { isRun } from "./metrics.js";

const med = (v) => { v = v.filter((x) => x != null && !isNaN(x)).sort((a, b) => a - b); return v.length ? v[Math.floor(v.length / 2)] : null; }, avg = (v) => v.reduce((a, b) => a + b, 0) / v.length, r1 = (x) => Math.round(x * 10) / 10, gap = (a, b) => Math.round((Date.parse(b + "T12:00:00Z") - Date.parse(a + "T12:00:00Z")) / 864e5);
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" }), add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10), pt = (m) => `${Math.floor(m)}:${String(Math.floor((m % 1) * 60)).padStart(2, "0")}`;
export const KIND = { lente: "🟢 Lente", lunghi: "🛣 Lunghi", veloci: "⚡ Veloci", allunghi: "🚀 Con allunghi", pista: "🏟 Pista", salita: "⛰ Trail e salite" };
export function kindOf(a, trk) {
  const n = String(a.name || "").toLowerCase(), k = a.km || 0, up = (a.elev || 0) / (k || 1);
  if (/trail/.test(a.type || "") || up > 25 || /salit|vertical/.test(n)) return "salita"; if (trk || /track/.test(a.type || "") || /\bpista\b/.test(n)) return "pista";
  if (/stride|allung/.test(n)) return "allunghi"; if (/veloce|ripetut|soglia|interval|threshold|fartlek|tempo\b|controlled|chilom|1 km|\d ?[x×] ?\d|gara|race|10k\b/.test(n)) return "veloci"; if (k >= 11.5 || /lungo|long/.test(n)) return "lunghi"; return "lente";
}
const M = { gct: ["Contatto", "ms", 0, 2], vo: ["Oscillazione", "cm", 1, 0.1], stride: ["Falcata", "cm", 0, 1], cad: ["Cadenza", "", 0, 1], hr: ["Battiti", "", 0, 2] };
export function shoeLab({ shoes, runs, recent = {}, today, notes = {}, trk = {} }) {
  const by = {}; for (const s of shoes) for (const id of s.ids || []) by[id] = s.n; for (const [id, n] of Object.entries(recent)) if (n) by[id] = n;
  const names = new Set(shoes.map((s) => s.n)), A = runs.filter((a) => isRun(a) && a.km >= 2 && a.min && !/treadmill|indoor/.test(a.type || "")).map((a) => ({ ...a, d: a.start.slice(0, 10), v: (a.km * 1000) / a.min, shoe: by[a.id] || null, kind: kindOf(a, trk[a.id]) })).filter((a) => a.shoe && names.has(a.shoe));
  // ogni misura dipende dalla velocità: tolgo l'effetto con una retta su tutte le corse in piano, poi guardo cosa resta
  const F = A.filter((a) => a.kind !== "salita" && a.gct), fit = {}; for (const k in M) { const q = F.filter((a) => a[k]); if (q.length < 25) continue; const x = avg(q.map((a) => a.v)), y = avg(q.map((a) => a[k])), b = q.reduce((s, a) => s + (a.v - x) * (a[k] - y), 0) / (q.reduce((s, a) => s + (a.v - x) ** 2, 0) || 1); fit[k] = [y - b * x, b]; }
  const res = (a, k) => (fit[k] && a[k] ? a[k] - fit[k][0] - fit[k][1] * a.v : null), vref = F.length ? med(F.slice(-60).map((a) => a.v)) : null;
  const st = (v) => { v = v.filter((x) => x != null); if (v.length < 4) return null; const m = avg(v), sd = Math.sqrt(avg(v.map((x) => (x - m) ** 2)) || 0); return { m, se: Math.max(sd / Math.sqrt(v.length), 0.01), n: v.length }; };
  const L = shoes.map((s) => { const v = A.filter((a) => a.shoe === s.n), f = v.filter((a) => a.kind !== "salita" && a.gct), last = v.length ? v[v.length - 1].d : null, w8 = v.filter((a) => a.d > add(today, -56)).reduce((t, a) => t + a.km, 0) / 8, mx = s.max || 650, left = r1(mx - s.km);
    const tech = {}; for (const k in M) { const q = st(f.map((a) => res(a, k))); if (q && fit[k]) tech[k] = { v: +(fit[k][0] + fit[k][1] * vref + q.m).toFixed(M[k][2]), m: q.m, se: q.se, n: q.n }; }
    // con i chilometri cambia qualcosa? primo terzo contro ultimo terzo della sua vita
    let wear = null; if (f.length >= 21) { const t = Math.floor(f.length / 3), a = st(f.slice(0, t).map((x) => res(x, "gct"))), b = st(f.slice(-t).map((x) => res(x, "gct"))); if (a && b) { const d = r1(b.m - a.m); wear = { d, sure: Math.abs(d) > 2 * Math.hypot(a.se, b.se) && Math.abs(d) >= 3 }; } }
    const kinds = {}; for (const k in KIND) { const q = v.filter((a) => a.kind === k); if (q.length) { const T = q.filter((a) => a.gct); kinds[k] = { n: q.length, pace: pt(med(q.map((a) => a.min / a.km))), hr: Math.round(med(q.map((a) => a.hr)) || 0) || null, gct: T.length >= 2 ? Math.round(med(T.map((a) => a.gct))) : null, vo: T.length >= 2 ? r1(med(T.map((a) => a.vo))) : null, stride: T.length >= 2 ? Math.round(med(T.map((a) => a.stride))) : null, cad: Math.round(med(q.map((a) => a.cad)) || 0) || null }; } }
    const act = !s.off && last && gap(last, today) <= 75, pct = Math.round((s.km / mx) * 100), N = notes[s.n] || null;
    return { n: s.n, model: s.model, from: s.from, last, runs: v.length, km: s.km, max: mx, pct, left, act, off: s.off, tech, wear, kinds, note: N, weeks: act && left > 0 && w8 > 1 && left / w8 <= 40 ? Math.round(left / w8) : null, trail: v.length > 0 && v.filter((a) => a.kind === "salita").length / v.length > 0.6 };
  }).sort((a, b) => (b.act - a.act) || String(b.last || "").localeCompare(String(a.last || "")));
  // confronto a coppie tra le scarpe con abbastanza corse misurate
  const C = L.filter((x) => x.tech.gct && x.tech.gct.n >= 5 && !x.trail), base = [...C].sort((a, b) => b.tech.gct.n - a.tech.gct.n)[0], cmp = []; for (const x of C) if (base && x !== base) { const T = []; for (const k of ["gct", "vo", "stride", "cad"]) { const a = x.tech[k], b = base.tech[k]; if (!a || !b) continue; const d = a.m - b.m; if (Math.abs(d) > 2 * Math.hypot(a.se, b.se) && Math.abs(d) >= M[k][3]) T.push({ k, d: +d.toFixed(M[k][2]) }); } const few = Math.min(x.tech.gct.n, base.tech.gct.n) < 12;
    const ov = A.some((a) => a.shoe === x.n && a.d >= (A.find((q) => q.shoe === base.n) || {}).d && a.d <= (base.last || "")), g = (k) => (T.find((q) => q.k === k) || {}).d || 0, sc = (g("gct") < 0 ? 1 : g("gct") > 0 ? -1 : 0) + (g("vo") < 0 ? 1 : g("vo") > 0 ? -1 : 0) + (g("stride") > 0 ? 1 : g("stride") < 0 ? -1 : 0);
    cmp.push({ a: x.n, b: base.n, few, ov, T, sc, say: few ? "Ancora poche corse per un giudizio: ne servono almeno 12." : !T.length ? "A parità di velocità corri uguale con tutte e due." : sc > 0 ? `Con le ${x.n} l'appoggio è più efficiente.` : sc < 0 ? `Con le ${base.n} l'appoggio è più efficiente.` : "Corri un po' diverso, ma nessuna delle due è chiaramente meglio." }); }
  const road = L.filter((x) => x.act && !x.trail), good = road.filter((x) => x.pct < 100), use = good.sort((a, b) => a.pct - b.pct)[0] || null, old = L.filter((x) => !x.off && x.pct >= 100 && x.last && gap(x.last, today) <= 200), pal = L.filter((x) => x.runs >= 25).sort((a, b) => ((b.note || {}).c || 0) - ((a.note || {}).c || 0) || b.km - a.km);
  const best = pal[0] || null, two = good.length < 2;
  const buy = { need: !use || use.pct >= 70, why: !use ? "Non hai un paio da strada in buono stato." : use.pct >= 70 ? `Le ${use.n} sono al ${use.pct}%: comincia a guardarti intorno.` : two ? `Le ${use.n} sono quasi nuove, quindi niente fretta. Più avanti un secondo paio da alternare è un'idea sensata.` : "Sei a posto.", like: best ? { n: best.n, km: best.km, runs: best.runs } : null };
  const gone = L.filter((x) => x.off || (!x.act && x.last)).length;
  return { today, vref: vref ? pt(1000 / vref) : null, list: L, cmp, use: use ? use.n : null, old: old.map((x) => ({ n: x.n, km: x.km, max: x.max })), buy, gone, n: A.length, kinds: Object.keys(KIND).filter((k) => L.some((x) => x.kinds[k])).map((k) => [k, KIND[k]]), M: Object.fromEntries(Object.entries(M).map(([k, v]) => [k, v.slice(0, 2)])) };
}
export async function shoesApi(env) {
  const g = (k) => env.KV.get(k, "json"), [LF, G, RX, N] = await Promise.all([g("garmin_life_ext"), g("garmin_ext"), g("garmin_runs_ext"), g("shoe_notes")]); if (!LF || !(LF.shoes || []).length) return { empty: true };
  const cur = ((G && G.activities) || []).filter((a) => a.start), ids = new Set(cur.map((a) => String(a.id))), runs = [...(LF.list || []).filter((a) => a.start && !ids.has(String(a.id))), ...cur].sort((a, b) => a.start.localeCompare(b.start)), X = (RX && RX.list) || {}, recent = {}, trk = {}, S = LF.shoes.map((s) => ({ ...s })), known = new Set(S.flatMap((s) => s.ids));
  for (const [id, x] of Object.entries(X)) { if (x.trk) trk[id] = 1; const q = (x.gear || [])[0]; if (!q || !q.name) continue; recent[id] = q.name; let s = S.find((y) => y.n === q.name); if (!s) S.push((s = { n: q.name, model: q.model || "", off: false, from: "", km: q.totalKm || 0, max: q.maxKm || null, ids: [] })); if (q.totalKm > s.km) s.km = q.totalKm; }
  return shoeLab({ shoes: S, runs, recent, today: romeDay(), notes: N || {}, trk });
}
export async function shoeEdit(env, b) {
  const n = String(b.n || "").slice(0, 60), c = Math.round(+b.c), D = await shoesApi(env); if (!(D.list || []).some((x) => x.n === n) || !(c >= 1 && c <= 5)) return { ok: false, msg: "Scarpa non trovata" };
  const N = (await env.KV.get("shoe_notes", "json")) || {}; N[n] = { c, at: romeDay() }; await env.KV.put("shoe_notes", JSON.stringify(N)); return { ok: true, msg: "Comodità segnata: conta più di ogni numero" };
}
export async function shoeLines(env) {
  const D = await shoesApi(env); if (D.empty) return []; const nn = (x) => String(x).replace(".", ",");
  return ["", "## Scarpe (a parità di velocità; se poche corse o periodi diversi, non trarre conclusioni)", ...D.list.filter((x) => x.act).map((x) => `- ${x.n}: ${nn(x.km)} km su ${x.max} (${x.pct}%)${x.note ? `, comodità ${x.note.c}/5` : ""}${x.weeks ? `, circa ${x.weeks} settimane al cambio` : ""}`), ...D.cmp.map((c) => `- ${c.a} contro ${c.b}: ${c.say} ${c.T.map((t) => `${D.M[t.k][0].toLowerCase()} ${t.d > 0 ? "+" : ""}${nn(t.d)} ${D.M[t.k][1]}`).join(", ")}`), `Oggi userei: ${D.use || "nessuna in buono stato"}. ${D.buy.why}`];
}
