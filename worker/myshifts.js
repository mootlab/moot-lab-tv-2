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
  const base = { date: d, icon: ph.icon || "🏭", place: ph.label || "", note: ph.note || "" };
  if (red) return { ...base, v: null, off: red, red: true, home: true, hours: 0 };
  return { ...base, v, off: v ? null : "a casa", home: !v, hours: v ? hoursOf(v, ph.pause ?? 60) : 0 };
}
/** "7-16" o "8:00-15:42" → ore lavorate tolta la pausa (in minuti; solo se il turno supera le 6 ore). */
function hoursOf(v, pause) {
  const m = String(v).match(/(\d{1,2})(?::(\d{2}))?\s*[-–]\s*(\d{1,2})(?::(\d{2}))?/);
  if (!m) return 0;
  const a = +m[1] * 60 + +(m[2] || 0), b = +m[3] * 60 + +(m[4] || 0);
  const span = b - a;
  return Math.round(((span > 360 ? span - pause : span) / 60) * 100) / 100;
}

/** I prossimi n giorni, per TV, pannello e Telegram. */
export async function myShifts(env, from, n = 45) {
  const cfg = await env.KV.get("turni_io", "json");
  if (!cfg) return null;
  const days = {};
  const start = add(from, 1 - wd(from)); // dal lunedì, per le ore della settimana
  for (let i = 0; i < n + 7; i++) { const d = add(start, i); const s = myShift(cfg, d); if (s) days[d] = s; }
  // ore per settimana (chiave = lunedì)
  const weeks = {};
  for (const d of Object.keys(days)) { const k = add(d, 1 - wd(d)); weeks[k] = Math.round(((weeks[k] || 0) + days[d].hours) * 100) / 100; }
  // giorni a casa di fila (3 o più)
  const runs = [];
  let cur = null;
  for (const d of Object.keys(days).sort()) {
    if (days[d].home) { if (cur && add(cur.to, 1) === d) { cur.to = d; cur.n++; if (days[d].red) cur.red = true; } else { cur = { from: d, to: d, n: 1, red: !!days[d].red }; runs.push(cur); } }
    else cur = null;
  }
  const cut = Object.fromEntries(Object.entries(days).filter(([d]) => d >= from));
  const now = cut[from] || Object.values(cut)[0] || {};
  return { who: cfg.who || "Io", days: cut, weeks, runs: runs.filter((r) => r.n >= 3 && r.to >= from), icon: now.icon || "🏭", place: now.place || "", note: now.note || "",
    changes: (cfg.phases || []).map((p) => ({ from: p.from, to: p.to || null, label: p.label || "", icon: p.icon || "" })) };
}
