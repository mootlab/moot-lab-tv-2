// I miei turni di lavoro: regole a rotazione nel KV "turni_io" (privato), qui solo il calcolo.
// Formato: { phases: [{ from, to?, rotation: [{ "1": "7-16", ..., "6": "7-12" }, ...], note? }] }  (1 = lunedì … 7 = domenica)
const DAY = 864e5;
const iso = (t) => new Date(t).toISOString().slice(0, 10);
const add = (d, n) => iso(Date.parse(d + "T12:00:00Z") + n * DAY);
const wd = (d) => new Date(d + "T12:00:00Z").getUTCDay() || 7;

function easter(y) {
  const a = y % 19, b = Math.floor(y / 100), c = y % 100, d = Math.floor(b / 4), e = b % 4, f = Math.floor((b + 8) / 25), g = Math.floor((b - f + 1) / 3), h = (19 * a + b - d - g + 15) % 30, i = Math.floor(c / 4), k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, m = Math.floor((a + 11 * h + 22 * l) / 451), mo = Math.floor((h + l - 7 * m + 114) / 31), da = ((h + l - 7 * m + 114) % 31) + 1;
  return `${y}-${String(mo).padStart(2, "0")}-${String(da).padStart(2, "0")}`;
}
/** Giorni rossi in Italia più il patrono di Verona (San Zeno, 21 maggio). */
export function redDay(d) {
  const md = d.slice(5), y = +d.slice(0, 4);
  const fixed = { "01-01": "Capodanno", "01-06": "Epifania", "04-25": "Liberazione", "05-01": "Festa del lavoro", "05-21": "San Zeno", "06-02": "Festa della Repubblica", "08-15": "Ferragosto", "11-01": "Ognissanti", "12-08": "Immacolata", "12-25": "Natale", "12-26": "Santo Stefano" };
  if (fixed[md]) return fixed[md];
  const e = easter(y);
  if (d === e) return "Pasqua";
  if (d === add(e, 1)) return "Pasquetta";
  return null;
}

export function myShift(cfg, d) {
  const ph = ((cfg && cfg.phases) || []).find((p) => d >= p.from && (!p.to || d <= p.to));
  if (!ph) return null;
  const red = redDay(d);
  const rot = ph.rotation || [];
  const mon = add(ph.from, 1 - wd(ph.from));
  const w = Math.floor((Date.parse(d) - Date.parse(mon)) / (7 * DAY));
  const v = (rot[((w % rot.length) + rot.length) % rot.length] || {})[String(wd(d))] || null;
  if (red) return { date: d, v: null, off: red, note: ph.note || "" };
  return { date: d, v, off: v ? null : "a casa", note: ph.note || "" };
}

/** I prossimi n giorni, per TV, pannello e Telegram. */
export async function myShifts(env, from, n = 45) {
  const cfg = await env.KV.get("turni_io", "json");
  if (!cfg) return null;
  const days = {};
  for (let i = 0; i < n; i++) { const d = add(from, i); const s = myShift(cfg, d); if (s) days[d] = s; }
  return { who: cfg.who || "Io", days, changes: (cfg.phases || []).map((p) => ({ from: p.from, to: p.to || null, label: p.label || "" })) };
}
