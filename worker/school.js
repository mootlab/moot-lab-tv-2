// Scuola di Edo: menù della mensa a rotazione, chiusure, ponti e orari.
// Tutti i dati stanno nel KV "scuola" (privato): qui solo la logica. Si aggiornano mandando al bot la foto del menù o del calendario.
import { romeParts } from "./city.js";

const DAY = 86400000;
const iso = (t) => new Date(t).toISOString().slice(0, 10);
const add = (d, n) => iso(Date.parse(d + "T12:00:00Z") + n * DAY);
const wd = (d) => new Date(d + "T12:00:00Z").getUTCDay() || 7; // 1 = lunedì
const monday = (d) => add(d, 1 - wd(d));

export async function getSchool(env) {
  return (await env.KV.get("scuola", "json")) || null;
}

/** Il giorno d è di scuola? Ritorna null oppure il motivo della chiusura. */
export function closedReason(sc, d) {
  if (wd(d) >= 6) return "weekend";
  if (sc.start && d < sc.start) return "prima dell'inizio";
  if (sc.end && d > sc.end) return "scuola finita";
  const c = (sc.closed || []).find((x) => d >= x.from && d <= (x.to || x.from));
  return c ? c.name : null;
}

/** Settimana del menù (1..n) per il giorno d: si conta dalla settimana "anchor" (lunedì in cui vale la settimana anchorWeek). */
export function menuWeek(sc, d) {
  const n = (sc.weeks || []).length || 1;
  const w = Math.round((Date.parse(monday(d)) - Date.parse(sc.anchor || "2026-09-07")) / (7 * DAY));
  return ((((w + (sc.anchorWeek || 1) - 1) % n) + n) % n) + 1;
}

export function menuFor(sc, d) {
  if (wd(d) >= 6 || !sc.weeks) return null;
  const k = menuWeek(sc, d);
  const m = ((sc.weeks[k - 1] || [])[wd(d) - 1]) || null;
  return m ? { week: k, ...m } : null;
}

/** Riepilogo pronto per TV, pannello e Telegram. */
export function schoolSummary(sc, today = romeParts().iso) {
  if (!sc) return null;
  const day = (d) => { const why = closedReason(sc, d); return { date: d, open: !why, why: why && why !== "weekend" ? why : "", menu: why ? null : menuFor(sc, d) }; };
  let next = add(today, 1);
  for (let i = 0; i < 30 && closedReason(sc, next); i++) next = add(next, 1);
  const upcoming = [...(sc.closed || []).filter((x) => (x.to || x.from) >= today).map((x) => ({ from: x.from, to: x.to || x.from, name: x.name, closed: true })),
    ...(sc.events || []).filter((x) => x.date >= today).map((x) => ({ from: x.date, to: x.date, name: x.name }))].sort((a, b) => a.from.localeCompare(b.from)).slice(0, 12);
  const week = [];
  for (let i = 0; i < 5; i++) week.push(day(add(monday(today), i)));
  const nextWeek = [];
  for (let i = 7; i < 12; i++) nextWeek.push(day(add(monday(today), i)));
  return { who: sc.who || "Edo", school: sc.name || "Scuola", hours: sc.hours || "", today: day(today), next: day(next), week, nextWeek, menuWeek: menuWeek(sc, today), weeks: (sc.weeks || []).length, upcoming, start: sc.start, end: sc.end, updated: sc.updated || 0 };
}

/** Lettura con l'AI della foto: menù a settimane oppure calendario scolastico. */
export async function readSchoolPhoto(env, bytes, kind) {
  const prompt = kind === "menu"
    ? `È il menù della mensa di una scuola dell'infanzia, organizzato in settimane (prima, seconda, ...), dal lunedì al venerdì, con colonne primo, secondo, contorno. Trascrivi tutto senza gli allergeni tra parentesi. Rispondi SOLO con JSON: {"weeks":[[{"p":"primo","s":"secondo o vuoto","c":"contorno"} ×5 giorni] ×N settimane]}`
    : `È il calendario scolastico di una scuola dell'infanzia. Le righe cancellate a penna sono già passate: includile comunque. Rispondi SOLO con JSON: {"start":"AAAA-MM-GG","end":"AAAA-MM-GG fine scuola infanzia","end2":"AAAA-MM-GG fine altro servizio o vuoto","closed":[{"from":"AAAA-MM-GG","to":"AAAA-MM-GG","name":"motivo"}]}. Per le vacanze "inizio" e "ripresa": from = data di inizio, to = giorno prima della ripresa.`;
  for (const model of ["@cf/meta/llama-4-scout-17b-16e-instruct", "@cf/mistralai/mistral-small-3.1-24b-instruct"]) {
    try {
      const r = await env.AI.run(model, { messages: [{ role: "user", content: [{ type: "text", text: prompt }, { type: "image_url", image_url: { url: "data:image/jpeg;base64," + toB64(bytes) } }] }], max_tokens: 4000 });
      let j = r && typeof r.response === "object" && r.response ? r.response : null;
      if (!j) { const t = String(r?.response ?? r?.choices?.[0]?.message?.content ?? ""); j = JSON.parse(t.slice(t.indexOf("{"), t.lastIndexOf("}") + 1)); }
      if (kind === "menu" ? Array.isArray(j.weeks) && j.weeks.length : Array.isArray(j.closed)) return j;
    } catch (e) { /* provo il modello successivo */ }
  }
  return null;
}
function toB64(bytes) {
  const u = new Uint8Array(bytes); let s = "";
  for (let i = 0; i < u.length; i += 0x8000) s += String.fromCharCode(...u.subarray(i, i + 0x8000));
  return btoa(s);
}
