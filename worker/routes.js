// 🧭 Percorsi e piano gara. Un percorso arriva da un GPX (letto nel browser) o da una corsa già fatta.
//  · "routes" = elenco con impostazioni · "route_<id>" = punti [lat, lon, quota, km]. Tutto solo nel database.
// Il piano è una PREVISIONE: livello attuale, pendenza (Minetti 2002), terreno, caldo, stanchezza. Più la gara è lunga rispetto ai tuoi lunghi, più la forchetta è larga.
import { cost, heat, stamina, isRun } from "./metrics.js";
import { currentVdot, raceTime } from "./training.js";

const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" }), add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10);
const r1 = (x) => Math.round(x * 10) / 10, OK = /^[a-z0-9]{4,20}$/, str = (x, n) => String(x || "").replace(/[<>\u0000-\u001f]/g, " ").replace(/\s+/g, " ").trim().slice(0, n);
export const TERR = { liscio: ["Strada o sterrato liscio", 1], misto: ["Misto: sentieri facili", 1.06], tecnico: ["Tecnico: sassi, radici", 1.16] };
const hm = (s) => { const t = Math.round(s / 60); return `${String(Math.floor(t / 60) % 24).padStart(2, "0")}:${String(t % 60).padStart(2, "0")}`; }, pc = (s) => { s = Math.round(s); return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`; };
/** Dislivello con soglia di 4 metri: le piccole oscillazioni del GPS non contano. */
export function updown(P) { let u = 0, d = 0, r = P[0][2]; for (const p of P) { if (p[2] == null) return { up: null, down: null }; const x = p[2] - r; if (x >= 4) { u += x; r = p[2]; } else if (x <= -4) { d -= x; r = p[2]; } } return { up: Math.round(u), down: Math.round(d) }; }
/** Alba e tramonto in minuti locali (formula breve, errore di pochi minuti). */
export function sun(d, lat, lon) {
  const J = Math.floor((Date.parse(d + "T12:00:00Z") - Date.UTC(+d.slice(0, 4), 0, 0)) / 864e5), B = (2 * Math.PI * (J - 81)) / 364, eq = 9.87 * Math.sin(2 * B) - 7.53 * Math.cos(B) - 1.5 * Math.sin(B), dec = 0.4093 * Math.sin((2 * Math.PI * (284 + J)) / 365), f = (lat * Math.PI) / 180, h = (Math.acos(Math.max(-1, Math.min(1, (Math.sin(-0.01454) - Math.sin(f) * Math.sin(dec)) / (Math.cos(f) * Math.cos(dec))))) * 180) / Math.PI;
  const z = new Date(d + "T12:00:00Z"), off = Math.round((Date.parse(z.toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).replace(" ", "T") + "Z") - +z) / 60000), noon = 720 - 4 * lon - eq + off; return { rise: noon - 4 * h, set: noon + 4 * h };
}
/** Il piano: tempi per tratto, arrivi ai ristori, margine sui cancelli, cibo e acqua. */
export function racePlan(R, P, me) {
  const n = P.length, tot = P[n - 1][3], alt = P.every((p) => p[2] != null), tf = (TERR[R.terr] || TERR.misto)[1], S = [];
  for (let i = 1; i < n; i++) { const A = Math.max(0, i - 3), B = Math.min(n - 1, i + 2), dx = (P[B][3] - P[A][3]) * 1000, g = alt && dx > 20 ? Math.max(-0.45, Math.min(0.45, (P[B][2] - P[A][2]) / dx)) : 0, m = (P[i][3] - P[i - 1][3]) * 1000; S.push({ k: P[i][3], m, g, w: m * cost(g) * (g < -0.18 ? 1.12 : 1) }); }
  const eqm = S.reduce((s, x) => s + x.w, 0), ht = heat(R.temp ?? null); let base = null;
  if (me.vdot) { base = eqm <= 42195 ? raceTime(me.vdot, eqm) : raceTime(me.vdot, 42195) * (eqm / 42195) ** 1.1; base *= tf * (1 + ht); }
  // quanto i lunghi recenti coprono la gara: se sono corti, il tempo cresce e la forchetta si allarga
  const cover = me.long ? Math.min(1, me.long / (eqm / 1000)) : 0, slow = base ? 1 + (1 - Math.min(1, cover / 0.65)) * 0.18 : 1, est = base ? base * slow : null;
  const goal = R.target ? String(R.target).split(":").map(Number).reduce((s, x) => s * 60 + x, 0) * (String(R.target).split(":").length === 2 ? 60 : 1) : null, stops = (R.aid || []).reduce((s, x) => s + (+x.stop || 0) * 60, 0), move = goal ? Math.max(600, goal - stops) : est; if (!move) return null;
  const fade = move < 5400 ? 0 : Math.min(0.14, ((move - 5400) / 36000) * 0.14 + 0.02); let acc = 0; for (const x of S) { x.w *= 1 + fade * (acc / tot); acc += x.m / 1000; } const W = S.reduce((s, x) => s + x.w, 0); for (const x of S) x.t = (x.w / W) * move;
  const st = /^\d\d:\d\d$/.test(R.time || "") ? +R.time.slice(0, 2) * 3600 + +R.time.slice(3) * 60 : 9 * 3600, SU = R.date && P[0][0] ? sun(R.date, P[0][0], P[0][1]) : null, hrs = move / 3600;
  const ch = hrs < 1.25 ? 0 : hrs < 2.5 ? 45 : 60, ml = Math.round((450 + Math.max(0, (R.temp ?? 14) - 12) * 18) / 50) * 50;
  const aid = (R.aid || []).filter((x) => x.km > 0 && x.km < tot).sort((a, b) => a.km - b.km), marks = aid.length ? aid.map((x) => ({ ...x })) : (() => { const q = tot > 30 ? 10 : tot > 12 ? 5 : tot > 6 ? 3 : 2, v = []; for (let k = q; k < tot - q * 0.4; k += q) v.push({ km: k, name: `Km ${k}`, soft: true }); return v; })();
  let t = 0, i = 0, k0 = 0; const rows = []; for (const M of [...marks, { km: tot, name: "Arrivo", end: true }]) { let up = 0, dn = 0, sec = 0, m = 0, walk = 0; while (i < S.length && S[i].k <= M.km + 1e-6) { const x = S[i++]; sec += x.t; m += x.m; if (x.g > 0) up += x.g * x.m; else dn -= x.g * x.m; if (x.g > 0.13) walk += x.t; } t += sec; const clock = st + t, o = { from: r1(k0), to: r1(M.km), name: M.name, up: alt ? Math.round(up) : null, down: alt ? Math.round(dn) : null, sec: Math.round(sec), pace: m > 50 ? pc((sec / m) * 1000) : null, tot: Math.round(t), clock: hm(clock), day: Math.floor(clock / 86400), dark: SU ? (clock / 60) % 1440 > SU.set || (clock / 60) % 1440 < SU.rise : null, carbs: ch ? Math.round((ch * sec) / 3600 / 5) * 5 : 0, ml: Math.round((ml * sec) / 3600 / 50) * 50, walk: sec ? Math.round((100 * walk) / sec) : 0, stop: +M.stop || 0, soft: !!M.soft, end: !!M.end };
    if (/^\d\d:\d\d$/.test(M.cut || "")) { let c = +M.cut.slice(0, 2) * 3600 + +M.cut.slice(3) * 60; while (c < st) c += 86400; o.cut = M.cut; o.margin = Math.round((c - clock) / 60); }
    o.tip = o.walk > 45 ? "Cammina forte: mani sulle cosce, passo corto" : up / m > 0.03 && dn / m > 0.03 ? "Saliscendi: piano in salita, sciolto in discesa" : up / m > 0.05 ? "Salita: sforzo costante, il passo non conta" : dn / m > 0.07 ? "Discesa: passi corti e leggeri, risparmia le cosce" : o.end ? "Se ne hai, è qui che si spinge" : k0 === 0 ? "Parti più piano di quanto vorresti" : "Regolare, respira"; rows.push(o); t += o.stop * 60; k0 = M.km; }
  const lo = goal ? null : est * 0.96, hi = goal ? null : est * (1.06 + (1 - cover) * 0.2);
  return { km: r1(tot), eq: r1(eqm / 1000), time: Math.round(t), lo: lo && Math.round(lo + stops), hi: hi && Math.round(hi + stops), goal: !!goal, est: est && Math.round(est + stops), rows, carbs: ch, ml, totC: Math.round((ch * hrs) / 10) * 10, totMl: Math.round((ml * hrs) / 100) * 100, cover: Math.round(cover * 100), temp: R.temp ?? null, heat: r1(ht * 100), alt, sunset: SU ? hm(SU.set * 60) : null, night: rows.some((x) => x.dark) };
}
async function me(env) {
  const [G, F] = await Promise.all([env.KV.get("garmin_ext", "json"), env.KV.get("fuel_run", "json")]), V = G ? currentVdot(G) : null, s = stamina((G && G.activities) || [], romeDay()), v = Object.values(F || {}).filter((x) => x.ch && (x.gut || 0) >= 4);
  return { vdot: V ? V.vdot : null, long: s.long, wk: s.wk, best: v.length ? Math.max(...v.map((x) => x.ch)) : null };
}
async function tempAt(R, p) { // meteo vero solo negli ultimi 14 giorni prima
  if (!R.date || !p[0] || R.date < romeDay() || R.date > add(romeDay(), 14)) return null;
  try { const j = await (await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${p[0].toFixed(2)}&longitude=${p[1].toFixed(2)}&start_date=${R.date}&end_date=${R.date}&hourly=apparent_temperature,precipitation_probability&timezone=auto`, { cf: { cacheTtl: 3600 }, signal: AbortSignal.timeout(7000) })).json(), h = Math.min(23, +(R.time || "09").slice(0, 2)), v = j.hourly.apparent_temperature.slice(h, h + 4).filter((x) => x != null), q = j.hourly.precipitation_probability.slice(h, h + 4); return v.length ? { t: Math.round(v.reduce((a, b) => a + b, 0) / v.length), rain: Math.max(0, ...q) } : null; } catch (e) { return null; }
}
export async function routesApi(env, id) {
  const [L, PU, RC] = await Promise.all([env.KV.get("routes", "json"), env.KV.get("garmin_pushed", "json"), env.KV.get("races", "json")]), C = (PU && PU.courses) || {}, gar = (x) => { const c = C[x.id]; return !x.gw ? null : c && c.at >= x.gw ? (c.c ? "ok" : "err") : "wait"; };
  if (!id) return { ideas: ((await env.KV.get("run_ideas", "json")) || []).map(({ id, n, why, icon }) => ({ id, n, why, icon })), list: (L || []).map((x) => ({ ...x, gar: gar(x) })), races: (RC || []).filter((r) => r.date >= romeDay()).map((r) => ({ id: r.id, name: r.name, date: r.date, time: r.time, km: r.km, trail: r.trail })), terr: Object.entries(TERR).map(([k, v]) => [k, v[0]]) };
  const R = (L || []).find((x) => x.id === id), P = R && (await env.KV.get("route_" + id, "json")); if (!P) return { empty: true };
  const w = await tempAt(R, P[0]), M = await me(env), pl = racePlan(w ? { ...R, temp: w.t } : R, P, M), st = Math.max(1, Math.floor(P.length / 400));
  return { ...R, gar: gar(R), plan: pl, wx: w, gear: R.gear || ["Pettorale e spille", "Documento", "Telefono carico", "Acqua e bicchiere", "Gel o cibo già provato", ...(R.km > 12 || (R.up || 0) > 400 ? ["Giacca antivento o antipioggia", "Telo termico", "Fischietto"] : []), ...(pl && pl.night ? ["Frontale con batterie di scorta"] : []), "Cambio asciutto per dopo"].map((t) => ({ t, ok: false })), me: { long: M.long, wk: M.wk, best: M.best }, pts: P.filter((_, i) => i % st === 0 || i === P.length - 1), races: (RC || []).filter((r) => r.date >= romeDay()).map((r) => ({ id: r.id, name: r.name })), terrs: Object.entries(TERR).map(([k, v]) => [k, v[0]]) };
}
// 🧭 Un giro da casa passando per i posti che scrivi: posti cercati su OpenStreetMap (Photon), strada e quote da BRouter.
// Il punto di partenza sta solo nel database ("run_start"), come le idee già pronte ("run_ideas").
const UA = { "user-agent": "MOOT-LAB personal app" };
export function joinLegs(L) { const O = []; let k = 0; for (const c of L.flat()) { const l = O[O.length - 1]; if (l) { const q = Math.cos((c[1] * Math.PI) / 180), y = (c[1] - l[0]) * 111.32, x = (c[0] - l[1]) * 111.32 * q, d = Math.sqrt(x * x + y * y); if (d < 0.004) continue; k += d; } O.push([c[1], c[0], c[2] ?? null, k]); } const st = Math.max(0.01, k / 1400), R = [O[0]]; for (const p of O) if (p[3] - R[R.length - 1][3] >= st) R.push(p); if (R[R.length - 1] !== O[O.length - 1]) R.push(O[O.length - 1]); return R; }
async function makeRoute(env, b) {
  const S = await env.KV.get("run_start", "json"); if (!S) return { ok: false, msg: "Manca il punto di partenza" };
  const I = (await env.KV.get("run_ideas", "json")) || [], idea = I.find((q) => q.id === b.idea), names = (idea ? idea.via : String(b.via || "").split(/[,;\n]/)).map((q) => (Array.isArray(q) ? q : str(q, 60))).filter((q) => q.length).slice(0, 4); if (!names.length) return { ok: false, msg: "Scrivi almeno un posto, per esempio un castello, un ponte o una frazione" };
  const V = [[S[0], S[1]]]; for (const n of names) { if (Array.isArray(n)) { V.push(n); continue; }
    try { const j = await (await fetch(`https://photon.komoot.io/api/?q=${encodeURIComponent(n)}&limit=5&lat=${S[0].toFixed(2)}&lon=${S[1].toFixed(2)}`, { headers: UA, cf: { cacheTtl: 86400 }, signal: AbortSignal.timeout(8000) })).json(), f = (j.features || []).map((q) => q.geometry.coordinates).find((c) => Math.hypot((c[1] - S[0]) * 111, (c[0] - S[1]) * 78) < 30); if (!f) return { ok: false, msg: `Non trovo "${n}" entro 30 km: prova a scriverlo in un altro modo` }; V.push([f[1], f[0]]); } catch (e) { return { ok: false, msg: "La ricerca dei posti non risponde: riprova tra poco" }; } }
  const prof = (idea ? idea.prof : b.prof) === "hill" ? "hiking-mountain" : "trekking", leg = async (A, B, alt) => { const go = () => fetch(`https://brouter.de/brouter?lonlats=${A[1]},${A[0]}|${B[1]},${B[0]}&profile=${prof}&alternativeidx=${alt}&format=geojson`, { headers: UA, signal: AbortSignal.timeout(12000) }); let r = await go().catch(() => null); if (!r || (!r.ok && !alt)) { await new Promise((z) => setTimeout(z, 2000)); r = await go(); } if (!r.ok) throw new Error("percorso " + r.status); const f = (await r.json()).features[0]; return { c: f.geometry.coordinates, m: +f.properties["track-length"] }; };
  const want = Math.max(0, Math.min(60, parseFloat(String(b.km || "").replace(",", ".")) || 0)); let L; try { L = []; for (let i = 1; i < V.length; i++) L.push(await leg(V[i - 1], V[i], 0)); const z = V[V.length - 1], back = await leg(z, V[0], 0); // il ritorno per un'altra strada, se non allunga troppo
    const other = V.length === 2 ? await leg(z, V[0], 1).catch(() => null) : null; L.push(other && other.m <= back.m * 1.3 ? other : back); } catch (e) { console.log("giro", String(e).slice(0, 80)); return { ok: false, msg: "Il servizio che disegna i percorsi non risponde: riprova tra poco" }; }
  // se hai scelto i chilometri: vai verso il posto e torni indietro a metà, sulla stessa strada
  if (want >= 2) { const O = joinLegs(L.slice(0, -1).map((x) => x.c)), i = O.findIndex((p) => p[3] >= want / 2); if (i > 5) { const go = O.slice(0, i + 1).map((p) => [p[1], p[0], p[2]]); L = [{ c: go }, { c: [...go].reverse() }]; } }
  const P = joinLegs(L.map((x) => x.c)), km = P[P.length - 1][3]; if (km > 60) return { ok: false, msg: `Verrebbe di ${Math.round(km)} km: troppo lungo` };
  return routesEdit(env, { op: "add", name: idea ? idea.n + (want >= 2 && km <= want + 0.6 ? ` ${Math.round(km)} km` : "") : str(b.name, 60) || "Giro: " + names.filter((q) => !Array.isArray(q)).join(", "), pts: P });
}
export async function routesEdit(env, b) {
  if (b.op === "make") return makeRoute(env, b);
  const L = (await env.KV.get("routes", "json")) || [], x = L.find((q) => q.id === b.id), save = () => env.KV.put("routes", JSON.stringify(L)), num = (v, a, z) => { const q = parseFloat(String(v ?? "").replace(",", ".")); return isNaN(q) ? null : Math.max(a, Math.min(z, q)); };
  if (b.op === "add" || b.op === "fromrun") {
    let P = b.pts, name = str(b.name, 60) || "Percorso", km = null; if (L.length >= 60) return { ok: false, msg: "Hai già 60 percorsi: togline qualcuno" };
    if (b.op === "fromrun") { const [RX, G] = await Promise.all([env.KV.get("garmin_runs_ext", "json"), env.KV.get("garmin_ext", "json")]), X = ((RX && RX.list) || {})[b.run], a = ((G && G.activities) || []).find((q) => String(q.id) === String(b.run)); if (!X || !X.path || !X.chart || X.path.length !== (X.chart.km || []).length) return { ok: false, msg: "Di questa corsa non ho la traccia completa" }; P = X.path.map((p, i) => [p[0], p[1], (X.chart.alt || [])[i] ?? null, X.chart.km[i]]); name = str(b.name, 60) || `Giro da ${r1(a.km)} km`; km = a.km; }
    if (!Array.isArray(P) || P.length < 10 || P.length > 2000) return { ok: false, msg: "Nel file non trovo un percorso valido" };
    P = P.map((p) => [+(+p[0]).toFixed(5), +(+p[1]).toFixed(5), p[2] == null || isNaN(p[2]) ? null : r1(+p[2]), +(+p[3]).toFixed(3)]); if (P.some((p) => !(Math.abs(p[0]) <= 90 && Math.abs(p[1]) <= 180 && p[3] >= 0)) || P.some((p, i) => i && p[3] < P[i - 1][3])) return { ok: false, msg: "Il percorso contiene punti non validi" };
    const id = Date.now().toString(36) + Math.random().toString(36).slice(2, 5), o = { id, name, km: r1(km || P[P.length - 1][3]), ...updown(P), at: Date.now(), terr: "misto", aid: (Array.isArray(b.aid) ? b.aid : []).slice(0, 40).map((q) => ({ km: r1(num(q.km, 0, 500) || 0), name: str(q.name, 40), stop: 0, cut: "" })).filter((q) => q.km > 0), race: null, date: null, time: "", target: "", temp: null, src: b.op === "add" ? "gpx" : "run" };
    await env.KV.put("route_" + id, JSON.stringify(P)); L.unshift(o); await save(); return { ok: true, id, msg: "Percorso salvato" };
  }
  if (!x) return { ok: false, msg: "Percorso non trovato" };
  if (b.op === "save") {
    if (b.name !== undefined) x.name = str(b.name, 60) || x.name; if (TERR[b.terr]) x.terr = b.terr; if (b.target !== undefined) x.target = /^\d{1,2}:\d\d(:\d\d)?$/.test(b.target) ? b.target : ""; if (b.temp !== undefined) x.temp = b.temp === "" ? null : num(b.temp, -20, 45); if (b.date !== undefined) x.date = /^\d{4}-\d\d-\d\d$/.test(b.date) ? b.date : null; if (b.time !== undefined) x.time = /^\d\d:\d\d$/.test(b.time) ? b.time : "";
    if (b.race !== undefined) { const r = ((await env.KV.get("races", "json")) || []).find((q) => q.id === b.race); x.race = r ? r.id : null; if (r) { x.date = r.date; if (/^\d\d:\d\d$/.test(r.time || "")) x.time = r.time; } }
    if (Array.isArray(b.aid)) x.aid = b.aid.slice(0, 40).map((q) => ({ km: r1(num(q.km, 0, 500) || 0), name: str(q.name, 40) || "Ristoro", stop: num(q.stop, 0, 180) || 0, cut: /^\d\d:\d\d$/.test(q.cut || "") ? q.cut : "" })).filter((q) => q.km > 0).sort((a, c) => a.km - c.km);
    await save(); return { ok: true, id: x.id, msg: "Piano aggiornato" };
  }
  if (b.op === "gear") { x.gear = (Array.isArray(b.gear) ? b.gear : []).slice(0, 40).map((q) => ({ t: str(q.t, 60), ok: !!q.ok })).filter((q) => q.t); await save(); return { ok: true, msg: "Materiale aggiornato" }; }
  if (b.op === "garmin") { x.gw = Date.now(); await save(); return { ok: true, msg: "Lo mando al Garmin: ci mette qualche minuto" }; }
  if (b.op === "del") { await env.KV.put("routes", JSON.stringify(L.filter((q) => q !== x))); await env.KV.delete("route_" + x.id); return { ok: true, msg: "Percorso tolto" }; }
  return { ok: false, msg: "Operazione non valida" };
}
/** Per l'invio al Garmin: percorsi da creare (solo quelli chiesti col pulsante) e nostri da togliere. */
export async function courseWant(env, PU) {
  const L = (await env.KV.get("routes", "json")) || [], C = (PU && PU.courses) || {}, out = [];
  for (const x of L.filter((q) => q.gw && !(C[q.id] && C[q.id].at >= q.gw)).slice(0, 2)) { const P = await env.KV.get("route_" + x.id, "json"); if (P) out.push({ id: x.id, gw: x.gw, name: "MOOT LAB - " + x.name, pts: P.map((p) => p.slice(0, 3)), old: (C[x.id] || {}).c || null }); }
  return { add: out, drop: Object.keys(C).filter((id) => C[id].c && !L.some((x) => x.id === id)) };
}
