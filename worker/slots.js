// 🕔 Quando si riesce davvero ad allenarsi: incrocia i turni di Cri con quelli della moglie (chi lavora non può stare col bimbo).
// Orari solo dal database ("turni_io" e "calendar".shifts), qui c'è solo il calcolo.
const mins = (t) => { const [h, m] = String(t).split(":").map(Number); return h * 60 + (m || 0); };
const hhmm = (m) => String(Math.floor(m / 60)).padStart(2, "0") + ":" + String(m % 60).padStart(2, "0");
/** "7-16", "8:00-15:42", "09:30-12:30,14:00-18:30", "notte", "R" → [[inizio, fine], …] in minuti. */
export function spans(v) {
  if (!v) return [];
  const out = [...String(v).matchAll(/(\d{1,2}(?::\d{2})?)\s*[-–]\s*(\d{1,2}(?::\d{2})?)/g)].map((m) => { const a = mins(m[1]), b = mins(m[2]); return [a, b <= a ? 1440 : b]; });
  return out.length ? out : /notte/i.test(v) ? [[1260, 1440]] : [];
}
/** Un'ora e un quarto libera (corsa e doccia): preferisco dopo il lavoro, poi la mattina. wife = null se il turno non è ancora scritto. */
export function slotFor(mine, wife, need = 75, day = "") {
  const md = day.slice(5), hot = md >= "06-10" && md <= "09-15"; // d'estate niente corse tra le 11 e le 18:30
  const a = spans(mine).map(([x, y]) => [x - 45, y + 20]), w = spans(wife).map(([x, y]) => [x - 35, y + 35]), hit = (s, v) => v.some(([x, y]) => s < y && s + need > x), sun = hot ? [[660, 1110]] : [];
  const end = Math.max(0, ...spans(mine).map((x) => x[1])), order = [];
  for (let s = end ? Math.max(480, Math.ceil((end + 20) / 15) * 15) : 540; s <= (hot ? 1230 : 1170); s += 15) order.push(s);
  const t = order.find((s) => !hit(s, a) && !hit(s, w) && !hit(s, sun)), W = spans(wife), morn = W.length > 0 && W.every(([, y]) => y <= 15 * 60);
  // best = lei lavora la mattina o è a casa: il pomeriggio è libero per tutti
  if (t != null) return { ok: true, t: hhmm(t), known: wife != null, best: wife != null && (!W.length || morn), late: t >= 18 * 60 + 15 };
  return { ok: false, t: null, known: true, why: "quel giorno sei a casa col bimbo quando esci dal lavoro" };
}
