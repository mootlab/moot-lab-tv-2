import { pollenApi } from "./pollini.js";
import { fillFromTelegram } from "./fuel.js";
import { bodyEdit, pauseSet, pauseEnd } from "./pausa.js";
import { guestSet, pinUnlock } from "./privacy.js";
import { careerLine } from "./career.js";
import { trailsLines } from "./trails.js";
import { legoAdd, legoCaption, legoIndex } from "./lego.js";
import { watchLines } from "./watch.js";
import { saverAdd, saverCaption, saverList, saverButton } from "./saver.js";
// Bot Telegram "di casa": turni di Giulia ed eventi scritti direttamente nel calendario delle TV,
// e un colpo d'occhio su treni, smog, bus, rifiuti, farmacie. Più il buongiorno delle 6:30.
// Nessun dato personale qui: tutto sta nel KV (calendar, commute, rifiuti, veicoli).

import { romeParts, cityApi, trainsApi } from "./city.js";
import { getSchool, schoolSummary, readSchoolPhoto } from "./school.js";
import { healthApi, healthLine } from "./health.js";
import { newsApi } from "./news.js";
import { gymAdd, gymEdit, bodyApi, exLine, cardioLine, MUS } from "./body.js";
import { coachApi } from "./coach.js";
import { myShifts } from "./myshifts.js";
import { trainLine } from "./training.js";
import { tonightTv } from "./reminders.js";

const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
const WD = ["", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato", "domenica"];
const WD_SHORT = ["", "lun", "mar", "mer", "gio", "ven", "sab", "dom"];
const MESI = ["", "gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"];

export const BOT_COMMANDS = [
  { command: "oggi", description: "Il punto della giornata" },
  { command: "turno", description: "Turno di Giulia: /turno domani 7-14" },
  { command: "turni", description: "I prossimi turni di Giulia" },
  { command: "cancella", description: "Togli un turno: /cancella 15/12" },
  { command: "evento", description: "Evento in calendario: /evento 20/12 Cena" },
  { command: "calendario", description: "Prossimi eventi e compleanni" },
  { command: "treni", description: "Partenze da Porta Nuova (/treni pv)" },
  { command: "bus", description: "Quando uscire per il lavoro" },
  { command: "smog", description: "Semaforo antismog e i nostri mezzi" },
  { command: "pollini", description: "Graminacee e olivo a casa (37132), oggi e prossimi giorni" },
  { command: "allenamento", description: "Segna palestra e cardio: /allenamento squat 4x10 40kg" },
  { command: "corpo", description: "Il mio corpo: muscoli stanchi, da allenare, dolori" },
  { command: "dolore", description: "Segna un dolore: /dolore polpaccio destro 4" },
  { command: "trail", description: "Notizie di trail running" },
  { command: "gravel", description: "Notizie di gravel e rulli" },
  { command: "rifiuti", description: "Quale bidone stasera" },
  { command: "farmacie", description: "Farmacie di turno" },
  { command: "meteo", description: "Meteo Verona oggi e domani" },
  { command: "notizie", description: "Le notizie del momento" },
  { command: "hellas", description: "Hellas: partita e notizie" },
  { command: "sito", description: "The Singletracks: stato e visite" },
  { command: "ricordami", description: "Promemoria: /ricordami domani 18:00 pacco" },
  { command: "promemoria", description: "I promemoria in attesa" },
  { command: "spesa", description: "Lista della spesa: /spesa latte, pane" },
  { command: "pieno", description: "Ho fatto il pieno: /pieno 50 1,689 km 123400" },
  { command: "menu", description: "Tutti i tasti: tocca invece di scrivere" },
  { command: "aiuto", description: "Come si usa il bot (spiegato semplice)" },
  { command: "app", description: "Link dell'app MOOT per telefono e TV" },
  { command: "pc", description: "Pannello di controllo per il PC" },
  { command: "follower", description: "Aggiorna follower: /follower thesingletracks 1520" },
  { command: "giulia", description: "Collega Giulia al suo buongiorno delle 7:10" },
  { command: "tv", description: "Programmi da non perdere (es. /tv masterchef)" },
  { command: "salute", description: "Come sto: HRV, battiti, sonno, recupero, consigli" },
  { command: "pausa", description: "Ferma gli allenamenti: /pausa influenza, /pausa viaggio 5 giorni" },
  { command: "riprendo", description: "Fine della pausa: si riparte per gradi" },
  { command: "recupero", description: "Segna un fermo (intervento, infortunio): /recupero 03/12" },
  { command: "scuola", description: "Scuola: menù di oggi e domani, chiusure" },
  { command: "voto", description: "Data elezioni: /voto 24/05/2027 comunali Verona" },
  { command: "escipc", description: "Butta fuori tutti i PC dal pannello" },
  { command: "nometurni", description: "Come è scritta Giulia sul foglio turni" },
  { command: "codice", description: "Sigla del foglio turni: /codice M 7-14" },
  { command: "buongiorno", description: "Messaggio delle 6:30 on/off" },
];
export const BOT_COMMANDS_VER = "15";
// nel menu "/" di Telegram solo questi: gli altri comandi funzionano lo stesso, ma non servono a memoria
export const BOT_MENU = ["menu", "oggi", "salute", "scuola", "turno", "allenamento", "corpo", "spesa", "ricordami", "aiuto"].map((c) => BOT_COMMANDS.find((x) => x.command === c) || { command: "aiuto", description: "Come si usa il bot (spiegato semplice)" });
// tastiera fissa in basso: si tocca invece di scrivere
export const KEYS = { "☀️ Oggi": "oggi", "❤️ Salute": "salute", "🏫 Scuola": "scuola", "👩‍⚕️ Turni": "turni", "🛒 Spesa": "spesa", "📋 Tutto": "menu", "👥 Ospiti": "ospiti", "🌾 Pollini": "pollini", "🏃 Trail": "trail", "🚴 Gravel": "gravel", "🏋️ Allenamento": "allenamento", "🧍 Il mio corpo": "corpo" };
export const KEYBOARD = { keyboard: [[{ text: "☀️ Oggi" }, { text: "❤️ Salute" }, { text: "🏫 Scuola" }], [{ text: "👩‍⚕️ Turni" }, { text: "🛒 Spesa" }, { text: "📋 Tutto" }], [{ text: "🏋️ Allenamento" }, { text: "🧍 Il mio corpo" }], [{ text: "🏃 Trail" }, { text: "🚴 Gravel" }, { text: "🌾 Pollini" }, { text: "👥 Ospiti" }]], resize_keyboard: true, is_persistent: true };
export const BOT_HOOK_VER = "3";

const MENU = { inline_keyboard: [
  [{ text: "☀️ Oggi", callback_data: "c:oggi" }, { text: "❤️ Salute", callback_data: "c:salute" }, { text: "🏫 Scuola", callback_data: "c:scuola" }],
  [{ text: "👩‍⚕️ Turni", callback_data: "c:turni" }, { text: "➕ Turno", callback_data: "c:turno" }],
  [{ text: "🚆 Porta Nuova", callback_data: "c:treni" }, { text: "🚆 P. Vescovo", callback_data: "c:treni pv" }, { text: "🚌 Bus", callback_data: "c:bus" }],
  [{ text: "🏋️ Allenamento", callback_data: "c:allenamento" }, { text: "🧍 Il mio corpo", callback_data: "c:corpo" }],
  [{ text: "🏃 Trail", callback_data: "c:trail" }, { text: "🚴 Gravel", callback_data: "c:gravel" }],
  [{ text: "🌾 Pollini", callback_data: "c:pollini" }, { text: "🚦 Smog", callback_data: "c:smog" }, { text: "♻️ Rifiuti", callback_data: "c:rifiuti" }, { text: "💊 Farmacie", callback_data: "c:farmacie" }],
  [{ text: "🛒 Spesa", callback_data: "c:spesa" }, { text: "⏰ Promemoria", callback_data: "c:promemoria" }, { text: "🗓 Calendario", callback_data: "c:calendario" }],
  [{ text: "❓ Come si usa", callback_data: "c:aiuto" }],
] };
const SHIFT_PRESETS = ["7-14", "14-21", "21-7", "8-20", "20-8", "Riposo", "Ferie", "Smonto"];

async function tgApi(env, method, body) {
  const r = await fetch(`https://api.telegram.org/bot${env.TELEGRAM_BOT_TOKEN}/${method}`, { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(body) });
  return r.json().catch(() => ({}));
}

// ---------- date ----------
const isoAdd = (iso, n) => new Date(Date.parse(iso + "T12:00:00Z") + n * 86400000).toISOString().slice(0, 10);
const wdOf = (iso) => { const d = new Date(iso + "T12:00:00Z").getUTCDay(); return d === 0 ? 7 : d; };
const nice = (iso) => `${WD[wdOf(iso)]} ${+iso.slice(8)} ${MESI[+iso.slice(5, 7)]}`;
const short = (iso) => `${WD_SHORT[wdOf(iso)]} ${iso.slice(8)}/${iso.slice(5, 7)}`;
const DAYW = { lun: 1, mar: 2, mer: 3, gio: 4, ven: 5, sab: 6, dom: 7 };

/** "oggi", "domani", "sabato", "15/12", "15-12-2026", "2026-12-15" → { iso, rest } */
export function parseDate(s, today) {
  s = String(s || "").trim();
  const low = s.toLowerCase();
  let m;
  if ((m = low.match(/^(oggi|domani|dopodomani)\b\s*/))) return { iso: isoAdd(today, { oggi: 0, domani: 1, dopodomani: 2 }[m[1]]), rest: s.slice(m[0].length) };
  if ((m = low.match(/^(lun|mar|mer|gio|ven|sab|dom)[a-zìé]*\.?(?=\s|$)\s*/))) {
    const want = DAYW[m[1]];
    let n = (want - wdOf(today) + 7) % 7 || 7;
    return { iso: isoAdd(today, n), rest: s.slice(m[0].length) };
  }
  if ((m = low.match(/^(\d{4})-(\d{2})-(\d{2})\b\s*/))) return { iso: `${m[1]}-${m[2]}-${m[3]}`, rest: s.slice(m[0].length) };
  if ((m = low.match(/^(\d{1,2})[\/.\-](\d{1,2})(?:[\/.\-](\d{2,4}))?\b\s*/))) {
    const d = +m[1], mo = +m[2];
    if (d < 1 || d > 31 || mo < 1 || mo > 12) return null;
    let y = m[3] ? (+m[3] < 100 ? 2000 + +m[3] : +m[3]) : +today.slice(0, 4);
    let iso = `${y}-${String(mo).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
    if (!m[3] && iso < isoAdd(today, -7)) iso = `${y + 1}${iso.slice(4)}`; // "5/1" a dicembre = gennaio prossimo
    if (isoAdd(iso, 0) !== iso) return null; // 31/02
    return { iso, rest: s.slice(m[0].length) };
  }
  return null;
}

async function getCal(env) {
  const cal = (await env.KV.get("calendar", "json")) || {};
  cal.events = cal.events || []; cal.birthdays = cal.birthdays || [];
  cal.shifts = cal.shifts || { who: "Giulia", days: {} }; cal.shifts.days = cal.shifts.days || {};
  return cal;
}
const putCal = (env, cal) => {
  cal.events.sort((x, y) => x.date.localeCompare(y.date));
  return env.KV.put("calendar", JSON.stringify(cal));
};

// ---------- tragitto (stesse stime della TV) ----------
const total = (steps) => (steps || []).reduce((t, l) => t + (+l.min || 0) + (l.t === "bus" ? Math.floor(((+l.every || 0) + 1) / 2) : 0), 5);
function afterFirstBus(steps) {
  let t = 0, seen = false;
  for (const l of steps || []) {
    const bus = l.t === "bus";
    if (!seen) { if (bus) { seen = true; t += +l.min || 0; } continue; }
    t += (+l.min || 0) + (bus ? Math.floor(((+l.every || 0) + 1) / 2) : 0);
  }
  return t;
}
const mins = (s) => { const m = String(s || "").match(/(\d{1,2}):(\d{2})/); return m ? +m[1] * 60 + +m[2] : 0; };
const hm = (x) => `${String(Math.floor(((x % 1440) + 1440) % 1440 / 60)).padStart(2, "0")}:${String(((x % 60) + 60) % 60).padStart(2, "0")}`;

export function commuteLines(c, iso) {
  if (!c || !c.routes) return { work: false, lines: [] };
  const work = (c.days || []).includes(wdOf(iso)) && !(c.from && iso < c.from);
  const target = mins(c.start || "08:00") - (+c.arriveBefore || 10);
  const lines = c.routes.map((r) => {
    const fb = (r.steps || []).find((l) => l.t === "bus");
    const last = target - afterFirstBus(r.steps);
    return `• <b>${h(r.name)}</b>: esci entro <b>${hm(target - total(r.steps))}</b>` + (fb ? ` — prendi il ${h(String(fb.line || "").replace(" · ", "/"))} a ${h(fb.from)} entro le ${hm(last)}` : "");
  });
  return { work, lines, target, from: c.from };
}

async function weather() {
  try {
    const w = await (await fetch("https://api.open-meteo.com/v1/forecast?latitude=45.44&longitude=11.0&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code,sunrise,sunset,wind_speed_10m_max,apparent_temperature_min,uv_index_max&timezone=Europe%2FRome&forecast_days=2", { cf: { cacheTtl: 1800 } })).json();
    return w.daily || null;
  } catch (e) { return null; }
}
async function airToday() {
  try {
    const j = await (await fetch("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=45.428&longitude=11.053&hourly=european_aqi,pm10,grass_pollen,olive_pollen,birch_pollen,alder_pollen,ragweed_pollen&timezone=Europe%2FRome&forecast_days=1", { cf: { cacheTtl: 1800 } })).json();
    const H = j.hourly || {}, mx = (k) => Math.max(0, ...(H[k] || []).filter((v) => v != null));
    return { aqi: mx("european_aqi"), pm10: mx("pm10"), pollen: { Graminacee: mx("grass_pollen"), Olivo: mx("olive_pollen"), Betulla: mx("birch_pollen"), Ontano: mx("alder_pollen"), Ambrosia: mx("ragweed_pollen") } };
  } catch (e) { return null; }
}
async function onThisDay(md) {
  try {
    const j = await (await fetch(`https://api.wikimedia.org/feed/v1/wikipedia/it/onthisday/selected/${md.slice(0, 2)}/${md.slice(3)}`, { headers: { "user-agent": "MootLab/1.0" }, cf: { cacheTtl: 43200 } })).json();
    const e = (j.selected || []).filter((x) => x.text && x.text.length < 160)[0];
    return e ? `${e.year}: ${e.text}` : "";
  } catch (e) { return ""; }
}
const WCODE = (c) => c == null ? "" : c === 0 ? "☀️ sereno" : c <= 2 ? "🌤 poco nuvoloso" : c === 3 ? "☁️ nuvoloso" : c <= 48 ? "🌫 nebbia" : c <= 57 ? "🌦 pioviggine" : c <= 67 ? "🌧 pioggia" : c <= 77 ? "❄️ neve" : c <= 82 ? "🌧 rovesci" : c <= 86 ? "🌨 rovesci di neve" : "⛈ temporali";
const AQI = (a) => a <= 20 ? ["🟢", "buona"] : a <= 40 ? ["🟢", "discreta"] : a <= 60 ? ["🟡", "moderata"] : a <= 80 ? ["🟠", "scadente"] : a <= 100 ? ["🔴", "molto scadente"] : ["🟣", "pessima"];
const FIXED = [["12-25", "🎄 Natale"], ["01-01", "🥂 Capodanno"], ["01-06", "🧹 Befana"], ["02-14", "💘 San Valentino"], ["05-21", "⛪ San Zeno"], ["08-15", "🏖 Ferragosto"], ["12-13", "🕯 Santa Lucia"]];

// ---------- 🏋️ allenamenti segnati a mano e 🧍 stato del corpo ----------
const GYM_HELP = `🏋️ <b>Cosa hai fatto?</b>

Scrivilo qui sotto, anche tutto insieme:
<code>squat 4x10 40kg, panca 3x8 50kg, plank 3x60s</code>
<code>ieri rulli 30 min, fatica 7</code>

Oppure tocca un esercizio. Se hai acceso il Garmin, battiti e minuti li prendo da lì e li unisco.`;
const PAIN_HELP = "🩹 <b>Dove ti fa male?</b>\nScrivi il punto e quanto da 1 a 10, es. <code>polpaccio destro 4</code>.";
const QUICK = ["Squat", "Affondi", "Stacchi rumeni", "Hip thrust", "Leg curl", "Polpacci", "Panca", "Rematore", "Trazioni", "Spinte alto", "Plank", "Obliqui"];
const pair = (l, n) => l.reduce((r, x, i) => { if (i % n === 0) r.push([]); r[r.length - 1].push(x); return r; }, []);
const GYM_KB = { inline_keyboard: [...pair(QUICK.map((t, i) => ({ text: t, callback_data: "gy:e:" + i })), 3),
  [{ text: "🏃 Tapis 20'", callback_data: "gy:t:tapis roulant 20 min" }, { text: "🚴 Rulli 30'", callback_data: "gy:t:rulli 30 min" }, { text: "Ellittica 20'", callback_data: "gy:t:ellittica 20 min" }],
  [{ text: "🩹 Dolore", callback_data: "c:dolore" }, { text: "🧍 Il mio corpo", callback_data: "c:corpo" }, { text: "↩️ Togli ultimo", callback_data: "gy:undo" }]] };
async function gymDone(env, r) {
  const e = r.entry, L = [...e.ex.map(exLine), ...e.cardio.map(cardioLine)];
  const rec = await env.KV.get("recupero", "json").catch(() => null);
  const inRec = rec && rec.date && !rec.cleared && (Date.now() - Date.parse(rec.date)) / 864e5 < (rec.fullDays || 42);
  return `✅ <b>Segnato</b> · ${nice(r.d)}\n${L.map((x) => "• " + h(x)).join("\n")}${r.added && r.added.unknown.length ? `\n\n❓ Non ho riconosciuto: ${h(r.added.unknown.join(", "))}` : ""}${rec && rec.cleared && (rec.hold || []).includes("gym") && e.ex.length ? "\n\n🩹 Per pesi manca ancora il via del medico." : inRec ? "\n\n🩹 <b>Sei ancora in recupero</b>: pesi e corsa solo con il via del medico." : "\n\nAltro? Scrivi o tocca un esercizio."}`;
}
async function gymSave(env, t, send) {
  const r = await gymAdd(env, t, "bot");
  if (!r.ok) return send(env, "❓ " + h(r.msg));
  await env.KV.put("gym_wait", "add", { expirationTtl: 1800 }); // puoi continuare a scrivere per mezz'ora
  return send(env, await gymDone(env, r), GYM_KB);
}
async function painSave(env, t, send) {
  const r = await bodyEdit(env, { op: "pain", text: t });
  if (!r.ok) return send(env, "❓ " + h(r.msg));
  await env.KV.delete("gym_wait").catch(() => {});
  return send(env, `🩹 Segnato: <b>${h(r.name)}</b>, ${r.level}/10. Lo vedi in rosso sulla figura.\n${h(r.msg.replace(/^Segnato: [^.]*\. /, ""))}`, { inline_keyboard: [[{ text: "✅ È passato", callback_data: "gy:h:" + r.m }]] });
}
async function bodyText(env) {
  const B = await bodyApi(env, await coachApi(env));
  const best = [...B.radar].sort((a, b) => b.v - a.v), l = B.log[0];
  const t = `🧍 <b>Il mio corpo</b>\n\n${B.line.map(h).join("\n")}${B.slow.length ? `\n⏳ Recuperi più piano: ${h(B.slow.join(", "))}` : ""}\n\n🕸 <b>Radar</b>\n${B.radar.map((r) => `${"▰".repeat(Math.round(r.v / 10))}${"▱".repeat(10 - Math.round(r.v / 10))} ${r.k} <b>${r.v}</b>`).join("\n")}\n${B.radarNote ? "<i>" + h(B.radarNote) + "</i>" : `Punto forte: ${best[0].k.toLowerCase()} · da curare: ${best[best.length - 1].k.toLowerCase()}`}${B.goals.length ? "\n\n🎯 " + B.goals.map((g) => `${h(g.name)}: oggi ~${g.now || "–"} → ${g.target}${g.next && g.next !== g.target ? ` (prossima tappa ${g.next})` : ""}`).join("\n🎯 ") : ""}${l ? `\n\n🏋️ Ultima seduta ${nice(l.d)}: ${h([...l.ex, ...l.cardio].join(", "))}` : ""}\n\n<i>Stima da allenamenti e Garmin. La figura è sulla TV e sul pannello PC/iPhone.</i>`;
  return [t, { inline_keyboard: [[{ text: "➕ Segna allenamento", callback_data: "c:allenamento" }, { text: "🩹 Dolore", callback_data: "c:dolore" }], ...B.muscles.filter((m) => m.state === "hurt").map((m) => [{ text: "✅ Passato: " + m.name, callback_data: "gy:h:" + m.id }])] }];
}
/** Testo scritto dopo aver toccato 🏋️ o 🩹 (vale mezz'ora). Se non sembra un allenamento lo lascio al resto del bot. */
export async function gymText(env, raw, send) {
  if (raw.startsWith("/")) return false;
  if (/^(palestra|cardio)\b\s*:?\s*\S/i.test(raw) && /\d/.test(raw)) { await gymSave(env, raw.replace(/^\S+\s*:?\s*/, ""), send); return true; }
  const w = await env.KV.get("gym_wait").catch(() => null);
  if (!w) return false;
  if (w === "pain") { const r = await bodyEdit(env, { op: "pain", text: raw }); if (!r.ok) return false; await painSave(env, raw, send); return true; }
  const ex = String(w).startsWith("kg:") ? w.slice(3) : null, m = raw.match(/^(\d{1,3}(?:[.,]\d+)?)\s*(?:kg)?$/i);
  if (ex && m) { await gymEdit(env, { op: "undo" }); await gymSave(env, ex + " " + m[1] + "kg", send); return true; }
  if (!/\d\s*x\s*\d|\d\s*(min|km|serie|')/i.test(raw.replace(/×/g, "x"))) return false; // non sembra un allenamento
  const p = await gymAdd(env, raw, "bot");
  if (!p.ok) return false;
  await env.KV.put("gym_wait", "add", { expirationTtl: 1800 });
  await send(env, await gymDone(env, p), GYM_KB);
  return true;
}

// ---------- 🌾 pollini di graminacee e olivo a casa (zona 37132) ----------
async function pollenText() {
  try {
    const j = await (await fetch("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=45.428&longitude=11.053&hourly=grass_pollen,olive_pollen&timezone=Europe%2FRome&forecast_days=5", { cf: { cacheTtl: 1800 } })).json();
    const H = j.hourly || {}, T = H.time || [];
    const lv = (x) => (x >= 150 ? ["🟣", "molto alta"] : x >= 50 ? ["🔴", "alta"] : x >= 10 ? ["🟠", "media"] : x >= 1 ? ["🟡", "bassa"] : ["🟢", "assente"]);
    const days = [...new Set(T.map((t) => t.slice(0, 10)))];
    const today = days[0];
    const row = (k, d) => { const v = T.map((t, i) => (t.startsWith(d) ? H[k][i] : null)).filter((x) => x != null); return v.length ? Math.max(...v) : null; };
    const fmt = (d) => new Date(d + "T12:00:00Z").toLocaleDateString("it-IT", { weekday: "short", day: "numeric", timeZone: "UTC" });
    const m = +today.slice(5, 7);
    const season = { grass: m >= 4 && m <= 7, olive: m >= 5 && m <= 6 };
    const out = ["🌾 <b>Pollini a casa</b> · zona 37132 Verona"];
    for (const [k, name, icon] of [["grass_pollen", "Graminacee", "🌾"], ["olive_pollen", "Olivo", "🫒"]]) {
      const now = row(k, today), L = lv(now || 0);
      out.push("", `${icon} <b>${name}: ${L[0]} ${L[1]}</b>${now ? ` (${Math.round(now)} granuli/m³)` : ""}`);
      // ore peggiori di oggi
      const hours = T.map((t, i) => [t, H[k][i]]).filter(([t, v]) => t.startsWith(today) && v >= 10);
      if (hours.length) out.push(`⏰ Oggi più alto tra le ${hours[0][0].slice(11, 13)} e le ${hours[hours.length - 1][0].slice(11, 13)}`);
      out.push(days.slice(1).map((d) => { const v = row(k, d); return `${fmt(d)} ${lv(v || 0)[0]}`; }).join(" · "));
      if (k === "olive_pollen" && !season.olive && !now) out.push("<i>L'olivo fiorisce di solito tra metà maggio e metà giugno.</i>");
      if (k === "grass_pollen" && !season.grass && !now) out.push("<i>Le graminacee sono di stagione da aprile a luglio.</i>");
    }
    const worst = Math.max(row("grass_pollen", today) || 0, row("olive_pollen", today) || 0);
    if (worst >= 50) out.push("", "👉 Finestre chiuse nelle ore centrali, corsa al mattino presto o dopo la pioggia, doccia e cambio dei vestiti al rientro.");
    else if (worst >= 10) out.push("", "👉 Livelli medi: meglio uscire al mattino presto o la sera.");
    out.push("", "<i>Previsioni Copernicus (CAMS) via Open-Meteo · 🟢 assente 🟡 bassa 🟠 media 🔴 alta 🟣 molto alta</i>");
    return out.join("\n");
  } catch (e) { return "⚠️ Pollini non disponibili in questo momento, riprova tra poco."; }
}

// ---------- il punto della giornata ----------
export async function briefing(env, auto = false) {
  const p = romeParts();
  const today = p.iso, tom = isoAdd(today, 1);
  const [sch, cal, city, w, air, otd, hel, votes] = await Promise.all([getSchool(env).catch(() => null), getCal(env), cityApi(env, false).catch(() => ({})), weather(), airToday(), onThisDay(today.slice(5)),
    env.KV.get("pc_hellas", "json").catch(() => null), env.KV.get("voti", "json").catch(() => null)]);
  // ordine fisso: ⚠️ avvisi (solo se servono) → 📋 oggi → 🌡 meteo → 🏫 Edo → 🏃 tu → ⏳ in arrivo
  const [ms, T, tv, hw] = await Promise.all([myShifts(env, today, 2).catch(() => null), trainLine(env).catch(() => null), tonightTv(env).catch(() => []), hourly()]);
  const out = [`☀️ <b>Buongiorno Cri!</b> ${nice(today)}`];
  const sec = (t) => t && out.push("", t);
  const warn = [];

  // ⚠️ avvisi: compaiono solo quando c'è davvero qualcosa
  const tmin = w && w.temperature_2m_min ? Math.round(w.temperature_2m_min[0]) : null;
  if (tmin != null && tmin <= 1) warn.push("🔴 <b>Ghiaccio possibile</b>: occhio col Beverly e di corsa sui ponti");
  if (city.rain && city.rain.day === today && city.rain.prob >= 50) warn.push(`🌧 <b>Pioggia tra le 6 e le 8</b> (${city.rain.prob}%): esci 5-10 minuti prima`);
  if (city.strike) warn.push(`⚠️ <b>Sciopero</b>: ${h(city.strike.title)}`);
  const sm = city.smog;
  if (sm && sm.season && p.wd <= 5 && sm.level !== "verde") warn.push(`${{ arancio: "🟠", rosso: "🔴" }[sm.level] || "⚠️"} <b>Smog ${h(sm.level)}</b>: ${h(sm.forUs)}`);
  if (air) {
    const PO = await pollenApi(env).catch(() => null), pol = Object.entries(air.pollen).filter(([k, v]) => v >= 50 && (!PO || PO.empty || !/Graminacee|Olivo/.test(k)));
    if (PO && PO.lv >= 2) warn.push(`${PO.lv === 3 ? "🔴" : "🟠"} <b>Pollini</b>: ${h(PO.say)}`);
    if (pol.length) warn.push("🌾 <b>Pollini alti</b>: " + pol.map(([k]) => k).join(", ") + " · finestre chiuse nelle ore centrali");
    if (air.aqi > 60) warn.push(`😷 <b>Aria ${AQI(air.aqi)[1]}</b>: meglio correre lontano dal traffico o al chiuso`);
  }
  const S = schoolSummary(sch, today);
  if (S) for (const u of S.upcoming.filter((u) => u.closed && u.from > today && u.from <= isoAdd(today, 7))) warn.push(`🏖 <b>Scuola chiusa</b> ${nice(u.from)}${u.to !== u.from ? " → " + nice(u.to) : ""}: ${h(u.name)}`);
  // 🧊 grandine sopra casa (le auto stanno fuori)
  { const hl = await env.KV.get("hail_now", "json").catch(() => null); if (hl && (hl.level === "red" || hl.level === "orange")) warn.unshift(`${hl.level === "red" ? "🟥" : "🟧"} <b>${h(hl.title)}</b> ${h(hl.when)}: copri le auto col telo, pluriball sui vetri`); }
  // 💾 la domenica, se il backup dal PC è vecchio
  if (p.wd === 7) { const bm = await env.KV.get("backup_manual", "json").catch(() => null); if (!bm || Date.now() - bm.at > 30 * 864e5) warn.push(`💾 <b>Fai il backup dal PC</b>: ${bm ? "l'ultimo è di " + Math.floor((Date.now() - bm.at) / 864e5) + " giorni fa" : "non l'hai ancora mai scaricato"} (Impostazioni › Backup e ripristino)`); }
  if (warn.length) sec(warn.join("\n"));

  // 📋 oggi
  const oggi = [];
  const f = (x) => (x ? (x.v ? "<b>" + h(x.v) + "</b>" : h(x.off)) : "–");
  const sh = cal.shifts.days, who = cal.shifts.who || "Giulia";
  if (ms && (ms.days[today] || ms.days[tom])) oggi.push(`${(ms.days[today] || {}).icon || "🧑‍🔧"} Tu: oggi ${f(ms.days[today])} · domani ${f(ms.days[tom])}`);
  if (sh[today] || sh[tom]) oggi.push(`💜 ${h(who)}: oggi <b>${h(sh[today] || "–")}</b> · domani <b>${h(sh[tom] || "–")}</b>`);
  const md = today.slice(5);
  for (const b of cal.birthdays.filter((b) => b.md === md)) oggi.push(`${b.kind === "anniversary" ? "💍" : "🎂"} <b>${h(b.name)}</b>${b.year ? " (" + (p.y - b.year) + ")" : ""}`);
  for (const e of cal.events.filter((e) => e.tg !== false && e.date === today)) oggi.push(`📅 <b>${h(e.title)}</b>`);
  const nx = hel && (hel.next || [])[0];
  const hDay = nx ? new Date(nx.date).toLocaleDateString("sv", { timeZone: "Europe/Rome" }) : "";
  if (nx && hDay === today) oggi.push(`💛💙 <b>Hellas</b> ${h(nx.home.name)} – ${h(nx.away.name)} ore <b>${new Date(nx.date).toLocaleTimeString("it-IT", { timeZone: "Europe/Rome", hour: "2-digit", minute: "2-digit" })}</b>`);
  for (const x of tv || []) oggi.push(x.fresh ? `📺 <b>STASERA ALLE ${x.time} · ${h(x.label.toUpperCase())}, PUNTATA NUOVA</b> · ${h(x.ch)}` : `📺 Stasera alle ${x.time} ${h(x.label)} (replica) · ${h(x.ch)}`);
  // 🏃 gare: solo Lessinia / Verona città e le maratone Majors del giorno
  for (const l of await trailsLines(env, today).catch(() => [])) oggi.push(l);
  const cm = commuteLines(city.commute, today);
  if (cm.work) oggi.push("🚌 Lavoro (inizio " + h(city.commute.start) + ")", ...cm.lines);
  const CL = await careerLine(env, "cri").catch(() => null);
  if (CL && /Oggi|Domani|Ultimo giorno/.test(CL)) oggi.unshift(CL);
  if (oggi.length) sec("<b>📋 Oggi</b>\n" + oggi.join("\n"));

  // 🌡 meteo con mattina e pomeriggio
  if (w && w.temperature_2m_min) {
    const tmax = Math.round(w.temperature_2m_max[0]);
    const m = [`<b>🌡 Meteo</b> · ${WCODE(w.weather_code && w.weather_code[0])} · <b>${tmin}° / ${tmax}°</b> · pioggia ${w.precipitation_probability_max[0]}%`];
    if (hw) m.push(`🕗 Mattina ${hw.am.icon} ${hw.am.t}°${hw.am.rain >= 30 ? " · pioggia " + hw.am.rain + "%" : ""}   🕑 Pomeriggio ${hw.pm.icon} ${hw.pm.t}°${hw.pm.rain >= 30 ? " · pioggia " + hw.pm.rain + "%" : ""}`);
    if (w.uv_index_max && w.uv_index_max[0] >= 6) m.push(`🧴 UV ${Math.round(w.uv_index_max[0])}: crema se stai fuori`);
    if (w.temperature_2m_max[1] != null) m.push(`<i>Domani ${Math.round(w.temperature_2m_min[1])}° / ${Math.round(w.temperature_2m_max[1])}°, ${WCODE(w.weather_code && w.weather_code[1]).replace(/^\S+ /, "")}</i>`);
    sec(m.join("\n"));
  }

  // 🏫 Edo
  if (S) {
    const mm = (x) => x && x.menu ? `${h(x.menu.p)}${x.menu.s ? " · " + h(x.menu.s) : ""}` : "";
    if (S.today.open) sec(`<b>🏫 ${h(S.who)}</b>${S.hours ? " · " + h(S.hours) : ""}\n🍝 ${mm(S.today)}`);
    else if (S.today.why && p.wd <= 5) sec(`<b>🏫 ${h(S.who)}</b>: scuola chiusa (${h(S.today.why)})`);
  }

  // 🏃 tu: sonno, recupero, allenamento e quando farlo
  if (T) {
    const t = [T.sleep, T.plan].filter(Boolean);
    if (hw && T.kind !== "riposo") {
      const shift = ms && ms.days[today] && ms.days[today].v ? String(ms.days[today].v).match(/(\d{1,2})(?::\d{2})?\s*[-–]\s*(\d{1,2})/) : null;
      const busyAm = shift && +shift[1] < 12, busyPm = shift && +shift[2] > 14 && +shift[1] >= 11;
      const better = busyAm ? "pm" : busyPm ? "am" : hw.am.score >= hw.pm.score ? "am" : "pm";
      const slot = hw[better];
      t.push(`${better === "am" ? "🕗 Meglio la <b>mattina</b>" : "🕑 Meglio il <b>pomeriggio</b>"} ${slot.icon} ${slot.t}°${busyAm || busyPm ? " (sei al lavoro nell'altra metà)" : ""}${slot.rain >= 50 ? " · 🔴 probabile pioggia: valuta il tapis roulant" : ""}`);
    }
    const SP = await healthApi(env, "cri").then((x) => x && x.sleepPlan).catch(() => null);
    if (SP) t.push(SP.free ? `🛏 ${SP.title}: ${SP.text}` : `🛏 Stasera luce spenta entro le <b>${SP.bed}</b> (domani sveglia ${SP.wake})`);
    sec("<b>🏃 Tu</b>\n" + t.join("\n"));
  }

  // ⏳ in arrivo (7 giorni)
  const ev = [];
  for (let i = 1; i <= 7; i++) {
    const iso = isoAdd(today, i);
    for (const b of cal.birthdays.filter((b) => b.md === iso.slice(5))) ev.push(`${b.kind === "anniversary" ? "💍" : "🎂"} ${short(iso)} ${h(b.name)}`);
    for (const e of cal.events.filter((e) => e.tg !== false && e.date === iso)) ev.push(`📅 ${short(iso)} ${h(e.title)}`);
  }
  if (nx && hDay > today && nx.date - Date.now() < 7 * 864e5) ev.push(`💛💙 ${short(hDay)} ${h(nx.home.name)} – ${h(nx.away.name)} ore ${new Date(nx.date).toLocaleTimeString("it-IT", { timeZone: "Europe/Rome", hour: "2-digit", minute: "2-digit" })}`);
  for (const v of (votes || [])) { const d = Math.round((Date.parse(v.date) - Date.parse(today)) / 864e5); if (d >= 0 && d <= 7) ev.push(`🗳 ${d ? "tra " + d + " giorni" : "<b>oggi si vota</b>"}: ${h(v.name)}`); }
  for (const [fmd, name] of FIXED) { let iso = p.y + "-" + fmd; if (iso < today) iso = (p.y + 1) + "-" + fmd; const d = Math.round((Date.parse(iso) - Date.parse(today)) / 864e5); if (d <= 14) ev.push(`${name} ${d ? "tra <b>" + d + "</b> giorni" : "<b>oggi!</b>"}`); }
  if (T && T.race) ev.push(T.race);
  if (CL && !/Oggi|Domani|Ultimo giorno/.test(CL)) ev.unshift(CL);
  // 📌 da seguire: solo i fatti grossi sugli argomenti scelti (elenco nel database), una volta sola
  if (auto) { const WL = await watchLines(env).catch(() => []); if (WL.length) sec("<b>📌 Da seguire</b>\n" + WL.join("\n")); }
  if (ev.length) sec("<b>⏳ In arrivo</b>\n" + ev.join("\n"));
  void auto; void otd;
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trim();
}

// meteo a ore: mattina (7-12) e pomeriggio (13-18), per scegliere quando allenarsi
async function hourly() {
  try {
    const j = await (await fetch("https://api.open-meteo.com/v1/forecast?latitude=45.43&longitude=11.04&hourly=temperature_2m,precipitation_probability,weather_code,wind_speed_10m&timezone=Europe%2FRome&forecast_days=1", { cf: { cacheTtl: 1800 } })).json();
    const H = j.hourly || {}, slot = (a, b) => {
      const idx = (H.time || []).map((t, i) => [+t.slice(11, 13), i]).filter(([x]) => x >= a && x <= b).map(([, i]) => i);
      if (!idx.length) return null;
      const code = Math.max(...idx.map((i) => H.weather_code[i] ?? 0)), rain = Math.max(...idx.map((i) => H.precipitation_probability[i] ?? 0));
      const t = Math.round(idx.reduce((s, i) => s + H.temperature_2m[i], 0) / idx.length), wind = Math.max(...idx.map((i) => H.wind_speed_10m[i] ?? 0));
      const icon = code >= 95 ? "⛈" : (code >= 71 && code <= 77) || code === 85 || code === 86 ? "❄️" : code >= 51 ? "🌧" : code >= 45 ? "🌫" : code === 3 ? "☁️" : code >= 1 ? "🌤" : "☀️";
      const score = 100 - rain - (code >= 95 ? 40 : 0) - Math.max(0, t - 24) * 3 - Math.max(0, 2 - t) * 3 - Math.max(0, wind - 25);
      return { icon, t, rain, score };
    };
    const am = slot(7, 12), pm = slot(13, 18);
    return am && pm ? { am, pm } : null;
  } catch (e) { return null; }
}

/** Dal cron: alle 6:30 il punto della giornata, una volta al giorno. */
// ---------- buongiorno di Giulia (7:10) ----------
const ROUTE_RE = /torricell|valdonega|santa giuliana|ponte pietra|lungadige|porta vescovo|san michele|corso venezia|borgo venezia|veronetta|ponte navi|ponte garibaldi|via mameli|borgo trento|ponte nuovo|via unit[aà] d'italia/i;
export async function giuliaBriefing(env, deps = {}) {
  const p = romeParts();
  const today = p.iso, tom = isoAdd(today, 1);
  const [cal, city, w, air, otd, hel, sch, strade, sg, vr, vis, st] = await Promise.all([getCal(env), cityApi(env, false).catch(() => ({})), weather(), airToday(), onThisDay(today.slice(5)),
    env.KV.get("pc_hellas", "json").catch(() => null), getSchool(env).catch(() => null), newsApi(env, "Verona strade").catch(() => null), newsApi(env, "Santa Giuliana").catch(() => null), newsApi(env, "Verona").catch(() => null),
    env.KV.get("visits_log", "json"), env.KV.get("state", "json")]);
  const out = [`☀️ <b>Buongiorno Giulia!</b> ${nice(today)}`];
  const sec = (t) => t && out.push("", t);
  // turno
  const sh = (cal.shifts || {}).days || {};
  if (sh[today] || sh[tom]) sec(`👩‍⚕️ <b>Il tuo turno</b>: oggi <b>${h(sh[today] || "–")}</b> · domani <b>${h(sh[tom] || "–")}</b>`);
  // meteo, allerte, aria, pollini
  if (w && w.temperature_2m_min) {
    const tmin = Math.round(w.temperature_2m_min[0]), tmax = Math.round(w.temperature_2m_max[0]);
    const m = [`🌡 <b>Meteo Verona</b> · ${WCODE(w.weather_code && w.weather_code[0])}`, `<b>${tmin}° / ${tmax}°</b> · pioggia <b>${w.precipitation_probability_max[0]}%</b>`];
    if (tmin <= 1) m.push("🔴 <b>Ghiaccio possibile</b>: attenzione in strada stamattina.");
    if (w.precipitation_probability_max[0] >= 60) m.push("☔ Porta l'ombrello.");
    sec(m.join("\n"));
  }
  const al = city.alerts || null;
  if (air) {
    const [ic, word] = AQI(air.aqi);
    const pol = Object.entries(air.pollen).filter(([k, v]) => v >= 10 && /Graminacee|Olivo/.test(k));
    // solo se c'è qualcosa da sapere: aria non buona o pollini di graminacee/olivo
    const airTxt = air.aqi > 60 ? `${ic} <b>Aria ${word}</b>: meglio finestre chiuse nelle ore di punta` : "";
    const polTxt = pol.length ? `🌾 <b>Pollini</b>: ${pol.map(([k, v]) => `${k} <b>${v >= 50 ? "🔴 alti" : "🟠 medi"}</b>`).join(" · ")}` : "";
    sec([airTxt, polTxt].filter(Boolean).join("\n"));
  }
  void al;
  // Edo
  const S = schoolSummary(sch, today);
  if (S) {
    if (S.today.open && S.today.menu) sec(`🏫 <b>${h(S.who)} a scuola</b>${S.hours ? " " + h(S.hours) : ""}\n🍝 ${h(S.today.menu.p)}${S.today.menu.s ? " · " + h(S.today.menu.s) : ""}\n🥗 ${h(S.today.menu.c)}`);
    else if (S.today.why && p.wd <= 5) sec(`🏫 <b>Scuola chiusa</b>: ${h(S.today.why)}`);
    const soon = S.upcoming.filter((u) => u.closed && u.from > today && u.from <= isoAdd(today, 7));
    for (const u of soon) out.push(`🏖 Scuola chiusa ${nice(u.from)}${u.to !== u.from ? " → " + nice(u.to) : ""}: ${h(u.name)}`);
  }
  // 🌙 la notte e un consiglio tranquillo (dal suo orologio)
  const GH = await healthApi(env, "giulia").catch(() => null);
  if (GH && !GH.empty && GH.night && GH.night.date === today) {
    const n = GH.night, hh = n.hours != null ? `${Math.floor(n.hours)}h${String(Math.round((n.hours % 1) * 60)).padStart(2, "0")}` : "";
    sec(`🌙 <b>Stanotte</b>: ${hh}${n.awake != null ? ` · ${n.awake === 0 ? "nessun risveglio" : n.awake === 1 ? "1 risveglio" : n.awake + " risvegli"}` : ""}\n${h(n.tip || "")}\n${h(GH.verdict.title)}: ${h(GH.verdict.text)}` +
      (p.wd === 1 || p.wd === 4 ? `\n<i>💬 Puoi scrivermi «cena 20:30» la sera e «reflusso» o «niente reflusso» la mattina: dopo qualche settimana ti dico cosa ti aiuta.</i>` : ""));
  }
  // calendario e conti alla rovescia
  const ev = [];
  // eventi di oggi e di domani in evidenza, gli altri della settimana sotto "In arrivo"
  const evT = (cal.events || []).filter((e) => e.tg !== false && e.date === today), evD = (cal.events || []).filter((e) => e.tg !== false && e.date === tom);
  const bdT = (cal.birthdays || []).filter((b) => b.md === today.slice(5)), bdD = (cal.birthdays || []).filter((b) => b.md === tom.slice(5));
  const agenda = [...evT.map((e) => `• ${h(e.title)}`), ...bdT.map((b) => `🎂 Compleanno di <b>${h(b.name)}</b>: fagli gli auguri!`)];
  const agendaD = [...evD.map((e) => `• ${h(e.title)}`), ...bdD.map((b) => `🎂 compleanno di ${h(b.name)}`)];
  if (agenda.length || agendaD.length) sec(`📅 <b>In calendario</b>\n${agenda.length ? "<b>Oggi</b>\n" + agenda.join("\n") : "Oggi niente di segnato"}${agendaD.length ? "\n<b>Domani</b>\n" + agendaD.join("\n") : ""}`);
  for (let i = 2; i <= 7; i++) { const d = isoAdd(today, i); for (const e of (cal.events || []).filter((e) => e.tg !== false && e.date === d)) ev.push(`📅 ${short(d)} ${h(e.title)} <i>(tra ${i} ${i === 1 ? "giorno" : "giorni"})</i>`); for (const b of (cal.birthdays || []).filter((b) => b.md === d.slice(5))) ev.push(`🎂 ${short(d)} ${h(b.name)}`); }
  for (const [fmd, name] of FIXED) { let iso = p.y + "-" + fmd; if (iso < today) iso = (p.y + 1) + "-" + fmd; const d = Math.round((Date.parse(iso) - Date.parse(today)) / 864e5); if (d <= 14) ev.push(`${name} ${d ? "tra <b>" + d + "</b> giorni" : "<b>oggi!</b>"}`); }
  const CLg = await careerLine(env, "giulia").catch(() => null);
  if (CLg) ev.unshift(CLg);
  if (ev.length) sec("<b>📅 In arrivo</b>\n" + ev.join("\n"));
  // strade chiuse e eventi (oggi e domani) sul percorso casa → Santa Giuliana
  const recent = (n, hrs) => ((n && n.items) || []).filter((x) => !x.time || Date.now() - x.time < hrs * 3600e3);
  const road = recent(strade, 48).slice(0, 8);
  const onRoute = road.filter((x) => ROUTE_RE.test(x.title));
  if (road.length) sec(`🚧 <b>Strade e eventi a Verona</b>\n` + (onRoute.length ? onRoute.slice(0, 3).map((x) => `🔴 <b>Sul tuo percorso</b>: <a href="${h(x.link)}">${h(x.title)}</a>`) : road.slice(0, 2).map((x) => `• <a href="${h(x.link)}">${h(x.title)}</a>`)).join("\n"));
  // cronaca della notte
  const night = recent(vr, 12).filter((x) => /incident|incendi|rapin|furto|arrest|chius|crollo|allagament|investit|schianto|soccors|evacuat|blackout|guasto/i.test(x.title)).slice(0, 3);
  if (night.length) sec("📰 <b>Stanotte a Verona</b>\n" + night.map((x) => `• <a href="${h(x.link)}">${h(x.title)}</a>`).join("\n"));
  // ospedale Santa Giuliana
  const sgn = recent(sg, 72).slice(0, 1);
  if (sgn.length) sec(`🏥 <b>Santa Giuliana</b>: <a href="${h(sgn[0].link)}">${h(sgn[0].title)}</a>`);
  // rifiuti stasera
  const casa = ((city.waste || {}).places || []).find((x) => x.who === "casa");
  if (casa && casa.tomorrow) sec(casa.sameDay ? `♻️ <b>Oggi pomeriggio fuori la ${h(casa.tomorrow.toLowerCase())}</b>: passano stasera tardi (alle 18 ti arriva il promemoria)` : `♻️ <b>Stasera fuori il bidone</b>: domani passa la <b>${h(casa.tomorrow.toLowerCase())}</b>`);
  // Hellas in casa
  const nx = hel && (hel.next || [])[0];
  if (nx && /verona/i.test(nx.home.name) && new Date(nx.date).toLocaleDateString("sv", { timeZone: "Europe/Rome" }) === today) {
    const ora = new Date(nx.date).toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit", timeZone: "Europe/Rome" });
    sec(`💛💙 <b>${+ora.slice(0, 2) >= 18 ? "Stasera" : "Oggi"} alle ${ora} Verona – ${h(nx.away.name)}</b> al Bentegodi: Cri è allo stadio ⚽`);
  }
  // farmacia di turno più vicina (37132)
  // 📺 solo MasterChef in prima serata su Sky Uno (niente repliche, niente altri programmi)
  const tvG = (await tonightTv(env).catch(() => [])).filter((x) => /masterchef/i.test(x.label) && x.fresh);
  if (tvG.length) sec(`📺 <b>Stasera alle ${h(tvG[0].time)} su Sky Uno c'è MasterChef</b> 👨‍🍳`);
  if (deps.pharmacies) { const ph = await deps.pharmacies(45.428, 11.053).catch(() => null); const f = ph && (ph.duty || [])[0]; if (f) sec(`💊 <b>Farmacia di turno più vicina</b>: ${h(f.name)}, ${h(f.address)} (${String(f.km.toFixed(1)).replace(".", ",")} km)${f.phone ? " · " + h(f.phone) : ""}`); }
  // sito di Cri
  const yd = isoAdd(today, -1), v = vis && vis.days && vis.days[yd];
  const up = st && st.site ? st.site.up !== false : null;
  if (v || up != null) sec(`🌲 <b>The Singletracks</b>: ${up == null ? "" : up ? "🟢 online" : "🔴 offline"}${v ? ` · ieri <b>${v[0]}</b> visitatori, ${v[1]} pagine viste` : ""}`);
  if (otd) sec(`📜 <i>Accadde oggi · ${h(otd)}</i>`);
  return out.join("\n").replace(/\n{3,}/g, "\n\n").trim();
}
export async function giuliaTick(env, sendG, deps = {}) {
  const p = romeParts();
  if (p.hh !== 7 || p.mm < 10) return;
  if (!(await env.KV.get("tg_chat_g")) || (await env.KV.get("brief_g_off"))) return;
  const flag = "brief_g_" + p.iso;
  if (await env.KV.get(flag)) return;
  await env.KV.put(flag, "1", { expirationTtl: 86400 });
  const t = await giuliaBriefing(env, deps);
  if (t) await sendG(env, t);
}

export async function morningBriefing(env, send) {
  const p = romeParts();
  if (p.hh !== 7) return; // alle 7 in punto (fascia 7-22)
  if (await env.KV.get("brief_off")) return;
  const flag = "brief_" + p.iso;
  if (await env.KV.get(flag)) return;
  await env.KV.put(flag, "1", { expirationTtl: 86400 });
  const t = await briefing(env, true);
  if (t) await send(env, t);
}

// ---------- comandi ----------
const HELP = `🏠 <b>MOOT LAB · come si usa</b>

<b>Non devi ricordarti i comandi.</b> Hai tre modi:
1️⃣ <b>Tocca i tasti</b> qui sotto (☀️ Oggi, ❤️ Salute, 🏫 Scuola…). "📋 Tutto" apre tutti gli altri.
2️⃣ <b>Scrivimi normale</b> o manda un <b>vocale</b>: "Giulia sabato fa la notte", "ricordami venerdì alle 9 il bollo", "metti in lista latte e pane".
3️⃣ <b>Mandami una foto</b> e ti chiedo cos'è: turni di Giulia, menù o calendario della scuola, salvaschermo della TV.

📍 Mandami la <b>posizione</b> → farmacie di turno vicine.

<i>Per chi vuole i comandi veri:</i> /turno domani 7-14 · /ricordami 18:00 pacco · /spesa latte · /pieno 50 1,689 km 123400 · /evento 20/12 cena · /recupero 03/12 · /scuola settimana 2 · /voto 24/05/2027 comunali · /buongiorno off

👉 Tieni premuto questo messaggio e <b>Fissalo</b> in alto: così le istruzioni sono sempre lì.`;

export async function botCommand(env, cmd, raw, send, deps = {}) {
  const p = romeParts();
  const today = p.iso;
  const arg = raw.replace(/^\/?\S+\s*/, "").trim();

  if (cmd === "pieno" || cmd === "rifornimento" || cmd === "⛽") return send(env, await fillFromTelegram(env, raw)), true;
  // 🎮 togliere lo sfondo della sezione Giochi
  if (cmd === "sfondogiochi_via") {
    const manual = (await env.KV.get("manual", "json")) || {};
    manual.gamesBgAt = 0;
    await env.KV.put("manual", JSON.stringify(manual));
    return send(env, "🎮 Sfondo dei Giochi tolto: torna quello normale."), true;
  }
  // 👥 modalità ospiti: dal tasto della tastiera la TV passa subito in modalità ospiti; il bottone sotto la toglie
  if (cmd === "ospiti") {
    const off = /fine|togli|off|stop/i.test(arg);
    const r = await guestSet(env, !off, null, "telegram", true);
    return send(env, guestText(r.on), guestKb(r.on)), true;
  }
  if (cmd === "giulia") {
    const code = String(Math.floor(100000 + Math.random() * 900000));
    await env.KV.put("tg_gcode", code, { expirationTtl: 48 * 3600 });
    const user = await env.KV.get("tg_user");
    const linked = await env.KV.get("tg_chat_g");
    return send(env, `💜 <b>Buongiorno di Giulia</b>${linked ? " (già collegata: questo link la ricollega)" : ""}\nMandale questo link e falle premere <b>Avvia</b> (vale 48 ore, una volta sola):\n${user ? `https://t.me/${user}?start=g${code}` : "(nome del bot non ancora noto: riprova tra poco)"}`), true;
  }
  if (cmd === "tv") {
    let w = (await env.KV.get("tv_watch", "json")) || [{ q: "masterchef", label: "MasterChef" }];
    const q = arg.toLowerCase().replace(/[^a-z0-9àèéìòù ]/g, "").trim();
    if (q.startsWith("togli ")) { const t = q.slice(6).trim(); w = w.filter((x) => x.q !== t); await env.KV.put("tv_watch", JSON.stringify(w)); }
    else if (q.length >= 3) { if (!w.some((x) => x.q === q)) w.push({ q, label: arg.trim() }); await env.KV.put("tv_watch", JSON.stringify(w)); }
    return send(env, `📺 <b>Programmi che ti ricordo</b> (la mattina del giorno e 15 minuti prima)\n${w.map((x) => "• " + x.label).join("\n") || "nessuno"}\n\nAggiungi: <code>/tv nome</code> · Togli: <code>/tv togli nome</code>`), true;
  }
  if (cmd === "salute") {
    const H = await healthApi(env);
    if (H.empty) return send(env, "❤️ Non ho ancora dati Garmin: servono i secrets GARMIN_EMAIL e GARMIN_PASSWORD su GitHub, poi al primo giro scarico 3 mesi di storico."), true;
    return send(env, `❤️ <b>Salute</b> · ${h(H.verdict.title)}\n${h(H.verdict.text)}\n<i>${h(H.verdict.why.join(" · "))}</i>\n\n${healthLine(H)}\n\n` + H.tips.slice(0, 4).map((t) => `${t.icon} <b>${h(t.title)}</b>\n${h(t.text)}`).join("\n\n") + "\n\nGrafici e storico: pannello → ❤️ Salute."), true;
  }
  if (cmd === "riprendo") return send(env, h((await pauseEnd(env)).msg)), true;
  if (cmd === "pausa") {
    const q = arg.toLowerCase(), g = (q.match(/(\d{1,3})\s*(?:giorn|gg)/) || [])[1], d = g ? null : parseDate((q.match(/\d{1,2}\/\d{1,2}(?:\/\d{2,4})?/) || [""])[0], today);
    const r = await pauseSet(env, { why: /influ|febb|malat|raffr|tosse|gola|virus/.test(q) ? "malato" : /viag|vacan|ferie|\bvia\b|trasfert/.test(q) ? "via" : /dolor/.test(q) ? "dolore" : "altro", days: g, to: d && d.iso, note: arg });
    return send(env, `${h(r.msg)}\n\n<i>Quando torni: /riprendo</i>`), true;
  }
  if (cmd === "recupero") {
    if (/^(fine|stop|off|-)$/i.test(arg)) { await env.KV.delete("recupero"); return send(env, "✅ Modalità recupero chiusa."), true; }
    const d = parseDate(arg, today);
    if (!d) return send(env, "Es. /recupero 03/12 intervento (giorno del fermo). Per chiudere: /recupero fine"), true;
    const prev = (await env.KV.get("recupero", "json")) || {};
    await env.KV.put("recupero", JSON.stringify({ ...prev, date: d.iso, label: (d.rest || "intervento").trim().slice(0, 40) }));
    return send(env, `🩹 Recupero dal <b>${nice(d.iso)}</b>: confronto HRV, battiti e sonno di adesso col mese prima e ti dico come procede.`), true;
  }
  if (cmd === "scuola") {
    const sc = await getSchool(env);
    if (!sc) return send(env, "🏫 Mandami la foto del menù (didascalia \"menu\") e del calendario scolastico (didascalia \"scuola\")."), true;
    let m;
    if ((m = arg.match(/^settimana\s+(\d)/i))) {
      const n = +m[1];
      if (!sc.weeks || n < 1 || n > sc.weeks.length) return send(env, `Settimana da 1 a ${(sc.weeks || []).length}`), true;
      const wdn = new Date(today + "T12:00:00Z").getUTCDay() || 7;
      sc.anchor = isoAdd(today, 1 - wdn); sc.anchorWeek = n;
      await env.KV.put("scuola", JSON.stringify(sc));
      return send(env, `✅ Questa è la <b>settimana ${n}</b> del menù: da qui si va avanti da solo.\n\n` + schoolText(schoolSummary(sc), false)), true;
    }
    if ((m = arg.match(/^orari?\s+(.+)/i))) { sc.hours = m[1].slice(0, 30); await env.KV.put("scuola", JSON.stringify(sc)); return send(env, "✅ Orari: " + h(sc.hours)), true; }
    return send(env, schoolText(schoolSummary(sc), true) + "\n\n<i>/scuola settimana 3 · /scuola orari 8-16 · foto con didascalia \"menu\" o \"scuola\" per aggiornare</i>"), true;
  }
  if (cmd === "turno" || cmd === "turni" && arg) {
    if (!arg) return send(env, "👩‍⚕️ Per quale giorno? (oppure scrivi /turno 15/12 7-14)", dayKeyboard(today)), true;
    const cal = await getCal(env);
    const done = [], bad = [];
    for (const part of arg.split(/\s*[,;\n]\s*/).filter(Boolean)) {
      const d = parseDate(part, today);
      if (!d || !d.rest.trim()) { bad.push(part); continue; }
      const txt = d.rest.trim().slice(0, 40);
      if (/^(-|x|cancella|togli|nessuno)$/i.test(txt)) { delete cal.shifts.days[d.iso]; done.push(`🗑 ${short(d.iso)} tolto`); }
      else { cal.shifts.days[d.iso] = txt; done.push(`✅ ${short(d.iso)}: <b>${h(txt)}</b>`); }
    }
    // pulizia: turni più vecchi di 60 giorni
    for (const k of Object.keys(cal.shifts.days)) if (k < isoAdd(today, -60)) delete cal.shifts.days[k];
    if (done.length) await putCal(env, cal);
    await send(env, (done.length ? `👩‍⚕️ Turni di ${h(cal.shifts.who || "Giulia")} aggiornati, li vedete sulle TV:\n` + done.join("\n") : "") +
      (bad.length ? `\n\n❓ Non ho capito: ${h(bad.join(", "))}\nEsempi: <i>domani 7-14</i>, <i>15/12 notte</i>, <i>sab riposo</i>` : ""));
    return true;
  }
  if (cmd === "turni") {
    const cal = await getCal(env);
    const days = Object.keys(cal.shifts.days).filter((k) => k >= today).sort().slice(0, 21);
    await send(env, days.length ? `👩‍⚕️ <b>Turni di ${h(cal.shifts.who || "Giulia")}</b>\n` + days.map((k) => `${k === today ? "👉 " : ""}${short(k)}: <b>${h(cal.shifts.days[k])}</b>`).join("\n")
      : "Nessun turno in calendario. Aggiungili con /turno 15/12 7-14");
    return true;
  }
  if (cmd === "cancella") {
    const d = parseDate(arg, today);
    if (!d) return send(env, "Quale giorno? es. /cancella 15/12"), true;
    const cal = await getCal(env);
    const had = cal.shifts.days[d.iso];
    delete cal.shifts.days[d.iso];
    await putCal(env, cal);
    await send(env, had ? `🗑 Tolto il turno di ${short(d.iso)} (${h(had)})` : `Nessun turno il ${short(d.iso)}`);
    return true;
  }
  if (cmd === "evento") {
    const d = parseDate(arg, today);
    const title = d && d.rest.trim().slice(0, 80);
    if (!d || !title) return send(env, "Es. /evento 20/12 Cena dai miei\n(per toglierlo: /evento 20/12 - Cena dai miei)"), true;
    const cal = await getCal(env);
    if (/^-\s*/.test(title)) {
      const t = title.replace(/^-\s*/, "").toLowerCase();
      const i = cal.events.findIndex((e) => e.date === d.iso && e.title.toLowerCase().startsWith(t));
      if (i >= 0) { const e = cal.events.splice(i, 1)[0]; await putCal(env, cal); return send(env, `🗑 Tolto: ${short(d.iso)} ${h(e.title)}`), true; }
      return send(env, "Non trovo quell'evento"), true;
    }
    cal.events.push({ date: d.iso, title });
    await putCal(env, cal);
    await send(env, `📅 Aggiunto: <b>${nice(d.iso)}</b> — ${h(title)}\nLo vedete sulle TV (anche dai tuoi).`);
    return true;
  }
  if (cmd === "calendario") {
    const cal = await getCal(env);
    const end = isoAdd(today, 30);
    const ev = cal.events.filter((e) => e.tg !== false && e.date >= today && e.date <= end).slice(0, 12).map((e) => `📅 ${short(e.date)} ${h(e.title)}`);
    const bd = [];
    for (let i = 0; i <= 30; i++) { const iso = isoAdd(today, i); for (const b of cal.birthdays) if (b.md === iso.slice(5)) bd.push(`${b.kind === "anniversary" ? "💍" : "🎂"} ${short(iso)} ${h(b.name)}${b.year ? " (" + (+iso.slice(0, 4) - b.year) + ")" : ""}`); }
    await send(env, `🗓 <b>Prossimi 30 giorni</b>\n` + ([...ev, ...bd.slice(0, 10)].join("\n") || "Niente in programma"));
    return true;
  }
  if (cmd === "oggi") { await send(env, await briefing(env, false), MENU); return true; }
  if (cmd === "treni") {
    const st = /^pv|vescovo/i.test(arg) ? "pv" : "pn";
    const t = await trainsApi(env, st);
    const rows = (t.dep || []).slice(0, 10).map((x) => {
      const late = +x.ritardo > 0 ? ` <b>+${x.ritardo}'</b>` : "";
      const bin = x.binarioEffettivoPartenzaDescrizione ? ` · bin ${h(x.binarioEffettivoPartenzaDescrizione)}` : "";
      return `${h(x.compOrarioPartenza)} ${h(x.categoriaDescrizione)} ${h(x.numeroTreno)} → ${h(x.destinazione)}${late}${bin}${x.provvedimento ? " ❌ " + h(x.provvedimento) : ""}`;
    });
    const al = [t.strike ? "⚠️ " + h(t.strike.title) : "", ...(t.alerts || []).slice(0, 2).map((a) => "• " + h(a.title))].filter(Boolean);
    await send(env, `🚆 <b>Partenze ${st === "pv" ? "Porta Vescovo" : "Porta Nuova"}</b>\n` + (rows.join("\n") || "Tabellone non disponibile ora") + (al.length ? "\n\n" + al.join("\n") : ""));
    return true;
  }
  if (cmd === "bus") {
    const city = await cityApi(env, false);
    const c = city.commute;
    if (!c) return send(env, "Tragitto non impostato"), true;
    let iso = today;
    const cm0 = commuteLines(c, today);
    if (!cm0.work || p.hh * 60 + p.mm > mins(c.start)) for (let i = 1; i < 10; i++) { const x = isoAdd(today, i); if (commuteLines(c, x).work) { iso = x; break; } }
    const cm = commuteLines(c, iso);
    const notYet = c.from && iso < c.from;
    await send(env, `🚌 <b>Al lavoro</b> · ${nice(c.from && today < c.from ? c.from : iso)} · inizio ${h(c.start)}\n` +
      (notYet || (c.from && today < c.from) ? `<i>(si parte dal ${short(c.from)})</i>\n` : "") + cm.lines.join("\n") +
      (city.strike ? `\n⚠️ ${h(city.strike.title)}` : "") + `\n🏠 Ritorno: fine alle ${h(c.end)}\n<i>Stime: per gli orari veri usa il QR sulla TV (Google Maps).</i>`);
    return true;
  }
  if (cmd === "pollini") { await send(env, await pollenText()); return true; }
  if (cmd === "allenamento" || cmd === "palestra" || cmd === "cardio") {
    const t = raw.replace(/^\/?\S+\s*:?\s*/, "").trim();
    if (!t) { await env.KV.put("gym_wait", "add", { expirationTtl: 1800 }); await send(env, GYM_HELP, GYM_KB); return true; }
    return await gymSave(env, t, send), true;
  }
  if (cmd === "dolore") {
    const t = raw.replace(/^\/?\S+\s*:?\s*/, "").trim();
    if (!t) { await env.KV.put("gym_wait", "pain", { expirationTtl: 1800 }); await send(env, PAIN_HELP); return true; }
    return await painSave(env, t, send), true;
  }
  if (cmd === "corpo") { const [t, kb] = await bodyText(env); await send(env, t, kb); return true; }
  if (cmd === "trail" || cmd === "gravel") {
    const topic = cmd === "trail" ? "Trail & run" : "Gravel & bici";
    const r = await newsApi(env, topic).catch(() => null);
    const its = ((r && r.items) || []).filter((i) => i.title).slice(0, 8);
    const ago = (t) => { const m = Math.round((Date.now() - t) / 60000); return m < 60 ? m + " min fa" : m < 1440 ? Math.round(m / 60) + " h fa" : Math.round(m / 1440) + " g fa"; };
    await send(env, `${cmd === "trail" ? "🏃 <b>Trail running</b>" : "🚴 <b>Gravel e rulli</b>"} · le ultime\n\n` + (its.length ? its.map((i) => `• <b>${h(i.title)}</b>\n<i>${h(i.source || "")}${i.time ? " · " + ago(i.time) : ""}</i> · <a href="${h(i.link)}">leggi</a>`).join("\n\n") : "Nessuna notizia in questo momento, riprova più tardi."));
    return true;
  }
  if (cmd === "smog") {
    const s = (await cityApi(env, false)).smog || {};
    const col = { verde: "🟢", arancio: "🟠", rosso: "🔴" }[s.level] || "⚪";
    await send(env, `${col} <b>Semaforo antismog: ${h(s.level)}</b>${s.estimated ? " (stima dai dati PM10)" : ""}\n${h(s.forUs)}\n\n` +
      (s.cars || []).map((v) => `${v.blocked ? "❌" : v.blocked === false ? "✅" : "❓"} ${h(v.name)}${v.rule ? " — " + h(v.rule) : ""}`).join("\n") + `\n\n<i>${h(s.hours)}</i>`);
    return true;
  }
  if (cmd === "rifiuti") {
    const w = (await cityApi(env, false)).waste || {};
    const lines = (w.places || []).map((x) => x.set ? `<b>${h(x.label)}</b>: ${x.week.map((d) => d.day + " " + h(d.what)).join(" · ")}${x.tomorrow ? `\n👉 Stasera fuori: <b>${h(x.tomorrow)}</b> (${h(x.when || "")})` : ""}` : `<b>${h(x.label)}</b>: giorni non impostati`);
    await send(env, "♻️ <b>Rifiuti</b>\n" + lines.join("\n\n") + "\n\n<i>Ti ricordo il bidone alle 19 della sera prima.</i>");
    return true;
  }
  if (cmd === "farmacie") {
    if (!deps.pharmacies) return false;
    const f = await deps.pharmacies(45.438, 10.992);
    const row = (x) => `• <b>${h(x.name)}</b> — ${h(x.address)}${x.place ? " (" + h(x.place) + ")" : ""}${x.phone ? " · " + h(x.phone) : ""}`;
    await send(env, `💊 <b>Farmacie di turno</b> (${h(f.now || "")})\n` + ((f.duty || []).slice(0, 6).map(row).join("\n") || "Nessuna trovata") +
      ((f.open || []).length ? "\n\n<b>Aperte ora</b>\n" + f.open.slice(0, 4).map(row).join("\n") : ""));
    return true;
  }
  if (cmd === "buongiorno") {
    if (/off|no|stop/i.test(arg)) { await env.KV.put("brief_off", "1"); await send(env, "🔕 Niente più messaggio delle 6:30. Riattivalo con /buongiorno on"); }
    else if (/on|si|sì/i.test(arg)) { await env.KV.delete("brief_off"); await send(env, "🔔 Ok: ogni mattina alle 6:30 il punto della giornata (nel weekend solo se c'è qualcosa)."); }
    else await send(env, `Messaggio delle 6:30: ${(await env.KV.get("brief_off")) ? "🔕 spento" : "🔔 acceso"}\n/buongiorno on · /buongiorno off`);
    return true;
  }
  if (cmd === "aiuto" || cmd === "help" || cmd === "start") { await send(env, HELP, KEYBOARD); await send(env, "📋 Tutto quello che posso fare:", MENU); return true; }
  if (cmd === "app") {
    // link con la chiave: solo qui, nella chat privata di Cri (il bot risponde solo a lui)
    const o = "https://mootlab-tv.mootlab.workers.dev", k = encodeURIComponent(String(env.APP_KEY || "").trim());
    await send(env, `📱 <b>App MOOT sul telefono</b>\n${o}/app?key=${k}\nAprilo col telefono → menu del browser → <i>Aggiungi a schermata Home</i>.\n\n📺 <b>App per la chiavetta (APK)</b>\n${o}/tv/${k}.apk\n\n🔒 Link personali: non inoltrarli a nessuno.`);
    return true;
  }
  if (cmd === "pc") {
    await send(env, "🖥 <b>Pannello PC</b>\nhttps://mootlab-tv.mootlab.workers.dev/pc\nAprilo dal PC, premi <i>Mandami il codice</i> e ti arriva qui.\nPer buttare fuori tutti i PC: /escipc");
    return true;
  }
  if (cmd === "follower") {
    const list = (await env.KV.get("social", "json")) || [];
    const m = arg.match(/^@?([\w.]+)\s+([\d.,]+\s*[kKmM]?)$/);
    if (m) {
      let n = m[2].replace(/\s/g, "").toLowerCase(), mul = n.endsWith("k") ? 1000 : n.endsWith("m") ? 1e6 : 1;
      n = Math.round(parseFloat(n.replace(/[km]$/, "").replace(/\./g, "").replace(",", ".")) * mul);
      let it = list.find((x) => x.h.toLowerCase() === m[1].toLowerCase());
      if (!it) { it = { h: m[1], net: "ig" }; list.push(it); }
      it.hist = (it.hist || []).concat([{ d: romeParts().iso, n }]).slice(-60);
      it.followers = n; it.at = Date.now();
      await env.KV.put("social", JSON.stringify(list));
    }
    await send(env, "📸 <b>Follower</b>\n" + (list.map((x) => `@${h(x.h)}: <b>${x.followers != null ? x.followers.toLocaleString("it-IT") : "–"}</b>`).join("\n") || "nessun profilo") + "\n\nPer aggiornare: /follower thesingletracks 1520");
    return true;
  }
  if (cmd === "voto") {
    let list = (await env.KV.get("voti", "json")) || [];
    const d = parseDate(arg, today);
    if (d && d.rest.trim()) {
      const name = d.rest.trim().slice(0, 60);
      if (/^-\s*/.test(name)) list = list.filter((x) => !x.name.toLowerCase().includes(name.replace(/^-\s*/, "").toLowerCase()));
      else list = list.filter((x) => x.name.toLowerCase() !== name.toLowerCase()).concat([{ date: d.iso, name }]);
      list = list.filter((x) => x.date >= isoAdd(today, -2)).sort((x, y) => x.date.localeCompare(y.date));
      await env.KV.put("voti", JSON.stringify(list));
    }
    await send(env, "🗳 <b>Elezioni in calendario</b>\n" + (list.map((x) => `• ${nice(x.date)}: ${h(x.name)}`).join("\n") || "nessuna data ancora") + "\n\nAggiungi quando la data è ufficiale: /voto 24/05/2027 comunali Verona\nTogli: /voto 24/05/2027 - comunali\nSulla TV il conto alla rovescia parte una settimana prima.");
    return true;
  }
  if (cmd === "escipc") {
    const g = (+(await env.KV.get("pc_gen")) || 0) + 1;
    await env.KV.put("pc_gen", String(g));
    await send(env, "🔒 Fatto: tutti i PC sono stati scollegati dal pannello. Per rientrare serve un nuovo codice.");
    return true;
  }
  if (cmd === "menu") { await send(env, "🏠 Cosa ti serve?", MENU); return true; }
  if (cmd === "ricordami") return remindAdd(env, arg, send);
  if (cmd === "promemoria") return remindList(env, send);
  if (cmd === "spesa") return shopping(env, arg, send);
  if (cmd === "ai") return aiRoute(env, raw, send, deps, "");
  if (cmd === "nometurni") {
    if (arg) await env.KV.put("shift_name", arg.slice(0, 60));
    await send(env, `👩‍⚕️ Sul foglio turni cerco la riga di: <b>${h((await env.KV.get("shift_name")) || "Giulia")}</b>
Per cambiarlo: /nometurni Cognome Nome (come è scritto sul foglio)`);
    return true;
  }
  if (cmd === "codice" || cmd === "codici") {
    const codes = (await env.KV.get("shift_codes", "json")) || {};
    const m = arg.match(/^(\S+)\s+(.+)$/);
    if (m) { if (/^(-|x|togli)$/i.test(m[2])) delete codes[m[1].toUpperCase()]; else codes[m[1].toUpperCase()] = m[2].slice(0, 30); await env.KV.put("shift_codes", JSON.stringify(codes)); }
    const list = Object.entries(codes).map(([k, v]) => `<b>${h(k)}</b> = ${h(v)}`).join("\n");
    await send(env, "🔤 <b>Sigle del foglio turni</b>\n" + (list || "nessuna ancora") + "\n\nAggiungi: /codice M 7-14 · togli: /codice M -");
    return true;
  }
  return false;
}


// ---------- tastiere ----------
function dayKeyboard(today) {
  const rows = [];
  for (let w = 0; w < 3; w++) {
    const row = [];
    for (let i = 0; i < 5; i++) { const iso = isoAdd(today, w * 5 + i); row.push({ text: (w === 0 && i === 0 ? "oggi" : w === 0 && i === 1 ? "domani" : short(iso)), callback_data: "d:" + iso }); }
    rows.push(row);
  }
  return { inline_keyboard: rows };
}
function shiftKeyboard(iso) {
  const rows = [];
  for (let i = 0; i < SHIFT_PRESETS.length; i += 4) rows.push(SHIFT_PRESETS.slice(i, i + 4).map((t, j) => ({ text: t, callback_data: `s:${iso}:${i + j}` })));
  rows.push([{ text: "🗑 Togli turno", callback_data: `s:${iso}:x` }, { text: "« Giorni", callback_data: "c:turno" }]);
  return { inline_keyboard: rows };
}

const guestText = (on) => on ? "👥 <b>Modalità ospiti attiva</b>\nSulla TV restano solo guida TV, notizie, sport, meteo, Verona e giochi: le vostre cose personali sono nascoste.\nResta attiva finché non la togli tu." : "✅ <b>Modalità ospiti tolta</b>\nLa TV è tornata normale.";
const guestKb = (on) => ({ inline_keyboard: [[on ? { text: "✅ Togli modalità ospiti", callback_data: "g:off" } : { text: "👥 Rimetti modalità ospiti", callback_data: "g:on" }]] });

export async function botCallback(env, cq, send, deps = {}) {
  const data = String(cq.data || "");
  const chat = cq.message.chat.id, mid = cq.message.message_id;
  const edit = (text, markup) => tgApi(env, "editMessageText", { chat_id: chat, message_id: mid, text, parse_mode: "HTML", disable_web_page_preview: true, ...(markup ? { reply_markup: markup } : {}) });
  let toast = "";
  if (data === "pin:reset") {
    await pinUnlock(env);
    await edit("🔓 <b>PIN sbloccato</b>: si può riprovare subito su TV e PC.");
    toast = "PIN sbloccato";
  } else if (data === "g:off" || data === "g:on") {
    const r = await guestSet(env, data === "g:on", null, "telegram", true);
    await edit(guestText(r.on), guestKb(r.on));
    toast = r.on ? "Modalità ospiti attiva" : "TV tornata normale";
  } else if (data.startsWith("gy:")) {
    const [, k, ...rest] = data.split(":"), v = rest.join(":");
    if (k === "e") {
      const n = QUICK[+v] || "", iso = /plank|obliqui/i.test(n);
      await edit(`🏋️ <b>${h(n)}</b>: quante serie?`, { inline_keyboard: [...pair((iso ? ["3x30s", "3x45s", "3x60s", "4x45s", "3x15", "3x20"] : ["3x8", "3x10", "3x12", "3x15", "4x6", "4x8", "4x10", "4x12", "5x5"]).map((x) => ({ text: x.replace("x", "×"), callback_data: "gy:s:" + v + ":" + x })), 3), [{ text: "‹ Indietro", callback_data: "gy:back" }]] });
    } else if (k === "s") {
      const [i, sr] = rest, t = QUICK[+i] + " " + sr, r = await gymAdd(env, t, "bot");
      if (r.ok) { await env.KV.put("gym_wait", "kg:" + t, { expirationTtl: 1800 }); await edit(await gymDone(env, r) + `\n\n⚖️ Con che peso? Scrivi solo il numero, es. <code>40</code>. A corpo libero non serve.`, GYM_KB); toast = "Segnato"; } else toast = r.msg.slice(0, 180);
    } else if (k === "t") { const r = await gymAdd(env, v, "bot"); await env.KV.put("gym_wait", "add", { expirationTtl: 1800 }); if (r.ok) await edit(await gymDone(env, r), GYM_KB); toast = r.ok ? "Segnato" : r.msg.slice(0, 180); }
    else if (k === "undo") { const r = await gymEdit(env, { op: "undo" }); toast = r.msg; if (r.ok) await edit("↩️ " + h(r.msg) + "\n\n" + GYM_HELP, GYM_KB); }
    else if (k === "back") await edit(GYM_HELP, GYM_KB);
    else if (k === "h" && MUS[v]) { const r = await bodyEdit(env, { op: "heal", m: v }); toast = r.msg; await edit(`✅ ${MUS[v][0]}: dolore passato, tolto dalla figura.`); }
  } else if (data.startsWith("c:")) {
    const line = data.slice(2);
    const cmd = line.split(" ")[0];
    if (cmd === "turno") await edit("👩‍⚕️ Per quale giorno?", dayKeyboard(romeParts().iso));
    else await botCommand(env, cmd, "/" + line, send, deps);
  } else if (data.startsWith("d:")) {
    const iso = data.slice(2);
    const cal = await getCal(env);
    await edit(`👩‍⚕️ <b>${nice(iso)}</b>${cal.shifts.days[iso] ? " (ora: " + h(cal.shifts.days[iso]) + ")" : ""}\nChe turno fa Giulia? Per un orario diverso scrivi <i>/turno ${iso.slice(8)}/${iso.slice(5, 7)} 9-15</i>`, shiftKeyboard(iso));
  } else if (data.startsWith("s:")) {
    const [, iso, k] = data.split(":");
    const cal = await getCal(env);
    if (k === "x") delete cal.shifts.days[iso]; else cal.shifts.days[iso] = SHIFT_PRESETS[+k] || "";
    await putCal(env, cal);
    toast = k === "x" ? "Turno tolto" : "Salvato: " + SHIFT_PRESETS[+k];
    await edit(`✅ ${nice(iso)}: <b>${h(cal.shifts.days[iso] || "nessun turno")}</b> — già sulle TV.\nAltro giorno?`, dayKeyboard(romeParts().iso));
  } else if (data.startsWith("ph:")) {
    const [, where, key] = data.split(":");
    if (where === "t") {
      const big = await env.KV.get("tgphb_" + key);
      await tgApi(env, "answerCallbackQuery", { callback_query_id: cq.id, text: "Leggo il foglio…" });
      if (!big) return edit("Foto scaduta, rimandala");
      await edit("👀 Leggo il foglio turni, ci metto qualche secondo…");
      return readShifts(env, big, key, "", send, edit);
    }
    if (where === "l") {
      const big = await env.KV.get("tgphb_" + key);
      await tgApi(env, "answerCallbackQuery", { callback_query_id: cq.id, text: "La metto nelle Costruzioni LEGO…" });
      if (!big) return edit("Foto scaduta, rimandala");
      return edit(await legoFrom(env, big, "").catch((e) => "⚠️ Non riesco: " + h(e.message)));
    }
    if (where === "w") {
      const big = await env.KV.get("tgphb_" + key);
      await tgApi(env, "answerCallbackQuery", { callback_query_id: cq.id, text: "Metto lo sfondo dei Giochi…" });
      if (!big) return edit("Foto scaduta, rimandala");
      return edit(await wallpaperFrom(env, big).catch((e) => "⚠️ Non riesco: " + h(e.message)));
    }
    if (where === "m" || where === "s") {
      const big = await env.KV.get("tgphb_" + key);
      await tgApi(env, "answerCallbackQuery", { callback_query_id: cq.id, text: "Leggo…" });
      if (!big) return edit("Foto scaduta, rimandala");
      await edit(where === "m" ? "👀 Leggo il menù, ci metto qualche secondo…" : "👀 Leggo il calendario scolastico…");
      return schoolPhoto(env, big, where === "m" ? "menu" : "cal", send, edit);
    }
    const fid = await env.KV.get("tgph_" + key);
    if (!fid) { toast = "Foto scaduta, rimandala"; }
    else {
      const res = [];
      for (const pre of where === "e" ? ["album", "albumg"] : [where === "g" ? "albumg" : "album"]) res.push(await albumAdd(env, pre, fid));
      await env.KV.delete("tgph_" + key).catch(() => {});
      await edit(res.join("\n"));
    }
  } else if (data.startsWith("ts:")) {
    const [, act, key] = data.split(":");
    const pend = await env.KV.get("tgshift_" + key, "json");
    if (!pend) toast = "Scaduto, rimanda la foto";
    else if (act === "no") { await env.KV.delete("tgshift_" + key); await edit("❌ Lasciato perdere, non ho toccato il calendario."); }
    else {
      const cal = await getCal(env);
      for (const [iso, t] of Object.entries(pend.days)) { if (t) cal.shifts.days[iso] = t; }
      await putCal(env, cal);
      await env.KV.delete("tgshift_" + key);
      toast = "Turni salvati";
      await edit(`✅ <b>${Object.keys(pend.days).length} turni di ${MESI[pend.month]}</b> messi sulle TV (vostra e dei tuoi).\nSe un giorno è sbagliato: /turno ${"gg/mm"} orario giusto.`);
    }
  } else if (data.startsWith("sp:")) {
    const list = (await env.KV.get("spesa", "json")) || [];
    const k = data.slice(3);
    if (k === "all") list.length = 0; else { const i = list.findIndex((x) => x.id === k); if (i >= 0) { toast = "✅ " + list[i].t; list.splice(i, 1); } }
    await env.KV.put("spesa", JSON.stringify(list));
    await edit(shopText(list), shopKeyboard(list));
  } else if (data.startsWith("sk:") || data.startsWith("sd:")) {
    await edit(await saverButton(env, data));
  } else if (data.startsWith("rm:")) {
    const list = (await env.KV.get("reminders", "json")) || [];
    const left = list.filter((x) => x.id !== data.slice(3));
    await env.KV.put("reminders", JSON.stringify(left));
    toast = "Promemoria tolto";
    await edit(remText(left), remKeyboard(left));
  }
  await tgApi(env, "answerCallbackQuery", { callback_query_id: cq.id, ...(toast ? { text: toast } : {}) });
}

// ---------- foto → salvaschermo, posizione → farmacie, vocali → comandi ----------
async function tgFile(env, fileId) {
  const f = await tgApi(env, "getFile", { file_id: fileId });
  if (!f.ok) throw new Error("file non scaricabile da Telegram (max 20 MB)");
  const r = await fetch(`https://api.telegram.org/file/bot${env.TELEGRAM_BOT_TOKEN}/${f.result.file_path}`);
  return { buf: await r.arrayBuffer(), path: f.result.file_path };
}
async function albumAdd(env, pre, fid) {
  const label = pre === "albumg" ? "TV dei tuoi" : "TV nostra";
  const idx = (await env.KV.get(pre + "_index", "json")) || [];
  if (idx.length >= 300) return `⚠️ ${label}: album pieno (300 foto)`;
  const { buf } = await tgFile(env, fid);
  if (buf.byteLength > 1.8 * 1024 * 1024) return `⚠️ ${label}: foto troppo grande, mandala come foto e non come file`;
  const id = Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
  await env.KV.put(pre + ":" + id, buf, { metadata: { type: "image/jpeg" } });
  idx.push({ id, at: Date.now(), name: "telegram" });
  await env.KV.put(pre + "_index", JSON.stringify(idx));
  return `🖼 Aggiunta al salvaschermo della ${label} (${idx.length} foto)`;
}

/** 🧱 foto → Costruzioni LEGO: "lego <costruzione>" oppure "lego <costruzione> - <scritta>"; senza nome va nell'ultima usata. */
async function legoFrom(env, fid, caption) {
  const { buf, path } = await tgFile(env, fid);
  const c = legoCaption(caption);
  const r = await legoAdd(env, buf, /\.png$/i.test(path || "") ? "image/png" : "image/jpeg", c.build, c.cap, c.cover);
  if (!r.ok) return "⚠️ " + h(r.msg);
  return `🧱 ${r.created ? "Nuova costruzione <b>" + h(r.build) + "</b> creata! " : ""}Foto aggiunta a <b>${h(r.build)}</b>${r.cover ? " (è la prima che compare)" : ""} · ${r.count} foto. Sulla TV: Giochi → 🧱 Costruzioni LEGO.`;
}

/** 🖼 foto → album del salvaschermo: "salva Gardaland 26/12/2026 - scritta". L'album si attiva solo quando lo sceglie Cri. */
async function saverFrom(env, fid, caption) {
  const c = saverCaption(caption);
  if (!c.album) return "⚠️ Scrivi anche il nome dell'album, es. <b>salva Gardaland 26/12/2026</b>";
  const { buf, path } = await tgFile(env, fid);
  const r = await saverAdd(env, buf, /\.png$/i.test(path || "") ? "image/png" : "image/jpeg", c.album, c.date, c.cap);
  if (!r.ok) return "⚠️ " + h(r.msg);
  return `🖼 Foto aggiunta all'album <b>${h(r.name)}</b> · ${r.count} foto.` + saverHint(r.name, r.active);
}
const saverHint = (name, active) => active ? " È già l'album attivo sul salvaschermo." : `\nPer farlo girare: TV → ⚙️ Impostazioni → 🌙 Salvaschermo → <b>${h(name)}</b> (oppure dal PC, pagina Foto).`;
async function saverSummary(env, caption) {
  const c = saverCaption(caption);
  const L = await saverList(env);
  const id = String(c.album).toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, "").slice(0, 40);
  const a = L.albums.find((x) => x.id === id) || { name: c.album, n: 0, date: "" };
  const d = a.date ? " (" + new Date(a.date + "T12:00:00Z").toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long", year: "numeric", timeZone: "UTC" }) + ")" : "";
  return `🖼 Album <b>${h(a.name)}</b>${d}: <b>${a.n} foto</b> pronte. Resta 30 giorni, poi si toglie da sola (ti avviso 3 giorni prima; 📌 per tenerla).` + saverHint(a.name, L.active === id);
}

/** 🎮 foto → sfondo della sezione Giochi della TV nostra (la Home non cambia). */
async function wallpaperFrom(env, fid) {
  const { buf, path } = await tgFile(env, fid);
  if (buf.byteLength < 1000 || buf.byteLength > 8 * 1024 * 1024) return "⚠️ Foto troppo grande (max 8 MB): mandala come foto e non come file";
  await env.KV.put("games_bg_img", buf, { metadata: { type: /\.png$/i.test(path || "") ? "image/png" : "image/jpeg" } });
  const manual = (await env.KV.get("manual", "json")) || {};
  manual.gamesBgAt = Date.now();
  delete manual.wallpaperPhoto;
  await env.KV.put("manual", JSON.stringify(manual));
  return "🎮 <b>Fatto!</b> È lo sfondo della sezione Giochi sulla TV (la Home resta com'è). Per toglierlo scrivi /sfondogiochi_via";
}

export async function botMedia(env, m, send, deps = {}) {
  if (m.photo || m.document) {
    let fid;
    if (m.photo) { const ok = m.photo.filter((p) => !p.file_size || p.file_size < 1.8 * 1024 * 1024); fid = (ok[ok.length - 1] || m.photo[0]).file_id; }
    else fid = m.document.file_id;
    if (m.photo) { const big = m.photo[m.photo.length - 1]; if (big.file_size < 8 * 1024 * 1024) m._big = big.file_id; }
    const key = String(m.message_id);
    await env.KV.put("tgph_" + key, fid, { expirationTtl: 86400 });
    await env.KV.put("tgphb_" + key, m._big || fid, { expirationTtl: 86400 });
    // più foto mandate insieme: la scritta sta solo sulla prima, la uso per tutte ("salva …", "lego …")
    if (m.media_group_id && !env.FAMILY) {
      const gk = "tgmg_" + m.media_group_id;
      if (m.caption) await env.KV.put(gk, m.caption, { expirationTtl: 600 });
      else {
        let gc = null;
        for (let i = 0; i < 12 && !gc; i++) { gc = await env.KV.get(gk); if (!gc) await new Promise((r) => setTimeout(r, 800)); }
        if (gc && /^\s*(salva|album|lego)\b/i.test(gc)) { m.caption = gc.replace(/\b(copertina|sfondo)\b/ig, " "); m._inherit = true; }
      }
    }
    if (/^\s*(salva|album)\b/i.test(m.caption || "") && !env.FAMILY) {
      const best = m.photo ? (m.photo.filter((p) => !p.file_size || p.file_size < 3 * 1024 * 1024).pop() || m.photo[0]).file_id : fid; // la qualità più alta che sta nei limiti
      const r = await saverFrom(env, best, m.caption).catch((e) => "⚠️ Non riesco: " + h(e.message));
      if (r.startsWith("⚠️")) return send(env, r);
      if (m._inherit) return; // risponde la prima foto del gruppo, con il totale
      if (m.media_group_id) { await new Promise((ok) => setTimeout(ok, 9000)); return send(env, await saverSummary(env, m.caption)); }
      return send(env, r);
    }
    if (/^\s*lego/i.test(m.caption || "") && !env.FAMILY) {
      const r = await legoFrom(env, m._big || fid, m.caption).catch((e) => "⚠️ Non riesco: " + h(e.message));
      if (r.startsWith("⚠️")) return send(env, r);
      if (m._inherit) return; // risponde la prima foto del gruppo, con il totale
      if (m.media_group_id) {
        await new Promise((ok) => setTimeout(ok, 9000));
        const L = await legoIndex(env), c = legoCaption(m.caption);
        const b = L.builds.find((x) => x.id === L.cur) || {};
        return send(env, `🧱 Foto aggiunte a <b>${h(b.name || c.build)}</b>: ora ci sono <b>${(b.photos || []).length} foto</b>. Sulla TV: Giochi → 🧱 Costruzioni LEGO.`);
      }
      return send(env, r);
    }
    if (/sfondo|giochi/i.test(m.caption || "") && !env.FAMILY) return send(env, await wallpaperFrom(env, m._big || fid).catch((e) => "⚠️ Non riesco: " + h(e.message)));
    if (/men[uù]|mensa/i.test(m.caption || "")) return schoolPhoto(env, m._big || fid, "menu", send, null);
    if (/scuol|calendario/i.test(m.caption || "")) return schoolPhoto(env, m._big || fid, "cal", send, null);
    if (/turn/i.test(m.caption || "")) return readShifts(env, m._big || fid, key, String(m.caption || ""), send, null);
    return send(env, "📷 Cos'è?", { inline_keyboard: [[{ text: "👩‍⚕️ Foglio turni di Giulia", callback_data: "ph:t:" + key }], [{ text: "🍝 Menù scuola", callback_data: "ph:m:" + key }, { text: "🏫 Calendario scuola", callback_data: "ph:s:" + key }], [{ text: "📺 Salvaschermo TV nostra", callback_data: "ph:o:" + key }, { text: "👴 TV dei tuoi", callback_data: "ph:g:" + key }], [{ text: "📺👴 Salvaschermo su tutte e due", callback_data: "ph:e:" + key }]].concat(env.FAMILY ? [] : [[{ text: "🎮 Sfondo dei Giochi", callback_data: "ph:w:" + key }, { text: "🧱 Costruzioni LEGO", callback_data: "ph:l:" + key }]]) });
  }
  if (m.location) {
    if (!deps.pharmacies) return;
    const f = await deps.pharmacies(m.location.latitude, m.location.longitude);
    const row = (x) => `• <b>${h(x.name)}</b> — ${(+x.km).toFixed(1)} km\n   ${h(x.address)}${x.phone ? " · " + h(x.phone) : ""}  <a href="https://maps.google.com/?q=${x.lat},${x.lng}">mappa</a>`;
    return send(env, `💊 <b>Di turno vicino a te</b>\n` + ((f.duty || []).slice(0, 5).map(row).join("\n") || "Nessuna trovata") + ((f.open || []).length ? "\n\n<b>Aperte adesso</b>\n" + f.open.slice(0, 3).map(row).join("\n") : ""));
  }
  if (m.voice || m.audio) {
    const v = m.voice || m.audio;
    if ((v.duration || 0) > 60) return send(env, "🎙 Vocale troppo lungo: massimo un minuto.");
    const { buf } = await tgFile(env, v.file_id);
    let bin = ""; const u8 = new Uint8Array(buf);
    for (let i = 0; i < u8.length; i += 0x8000) bin += String.fromCharCode.apply(null, u8.subarray(i, i + 0x8000));
    const r = await env.AI.run("@cf/openai/whisper-large-v3-turbo", { audio: btoa(bin), language: "it" });
    const text = String(r && r.text || "").trim();
    if (!text) return send(env, "🎙 Non ho capito il vocale, riprova.");
    if (!(await aiRoute(env, text, send, deps, `🎙 <i>"${h(text)}"</i>\n`))) await send(env, `🎙 <i>"${h(text)}"</i>\nNon so cosa farci: prova con "Giulia domani fa 7-14" o "ricordami alle 18 il pacco".`);
  }
}

/** Frase libera o vocale → uno dei nostri comandi (con l'AI di Cloudflare). */
async function aiRoute(env, text, send, deps, prefix) {
  if (!env.AI) return false;
  const p = romeParts();
  const sys = `Converti la richiesta in UN solo comando del bot, in italiano. Oggi è ${WD[p.wd]} ${p.iso}, ore ${hm(p.hh * 60 + p.mm)}.
Comandi possibili:
/turno <data> <turno>  (turni di lavoro di Giulia; data: oggi, domani, lun..dom, gg/mm; turno es. 7-14, 14-21, notte, riposo, ferie; più giorni separati da virgola)
/cancella <data>  (togli turno)
/evento <data> <titolo>
/ricordami <data opzionale> <HH:MM> <testo>  oppure  /ricordami tra <N> min|ore <testo>
/spesa <cosa1>, <cosa2>
/ospiti (o /ospiti fine)  (modalità ospiti della TV: nasconde le cose personali)
/pieno <euro> <prezzo al litro opzionale> km <contachilometri opzionale> <fiesta|mitsubishi opzionale>  (rifornimento di carburante)
/oggi /turni /treni /treni pv /bus /smog /rifiuti /farmacie /meteo /calendario /promemoria /hellas /notizie
Rispondi SOLO con la riga del comando. Se non c'entra niente rispondi NO.`;
  let out = "";
  for (const model of ["@cf/meta/llama-3.3-70b-instruct-fp8-fast", "@cf/meta/llama-3.1-8b-instruct-fast"]) {
    try { const r = await env.AI.run(model, { messages: [{ role: "system", content: sys }, { role: "user", content: text }], max_tokens: 80 }); out = String(r?.response ?? r?.choices?.[0]?.message?.content ?? "").trim(); if (out) break; } catch (e) { /* prossimo */ }
  }
  const line = (out.split("\n").find((l) => l.trim().startsWith("/")) || "").trim();
  if (!line) return false;
  const cmd = line.split(/\s+/)[0].slice(1).toLowerCase();
  const allowed = ["turno", "cancella", "evento", "ricordami", "spesa", "pieno", "ospiti", "oggi", "turni", "treni", "bus", "smog", "rifiuti", "farmacie", "calendario", "promemoria"];
  if (!allowed.includes(cmd)) return false;
  await send(env, `${prefix}🤖 Faccio: <code>${h(line)}</code>`);
  return botCommand(env, cmd, line, send, deps);
}

// ---------- promemoria ----------
export function romeMs(iso, hh, mm) {
  const guess = Date.UTC(+iso.slice(0, 4), +iso.slice(5, 7) - 1, +iso.slice(8, 10), hh, mm);
  const r = romeParts(new Date(guess));
  const asUtc = Date.UTC(r.y, r.m - 1, r.d, r.hh, r.mm);
  return guess - (asUtc - guess);
}
const remText = (l) => l.length ? "⏰ <b>Promemoria</b>\n" + l.map((x) => { const r = romeParts(new Date(x.at)); return `• ${short(r.iso)} ${hm(r.hh * 60 + r.mm)} — ${h(x.text)}`; }).join("\n") + "\n\nTocca per togliere:" : "Nessun promemoria. Es. /ricordami domani 18:00 ritirare il pacco";
const remKeyboard = (l) => ({ inline_keyboard: l.slice(0, 10).map((x) => [{ text: "🗑 " + x.text.slice(0, 30), callback_data: "rm:" + x.id }]) });

async function remindAdd(env, arg, send) {
  const p = romeParts();
  let at = 0, text = "";
  let m = arg.match(/^tra\s+(\d+)\s*(m|min|minuti|h|ora|ore)\b\s*(.*)$/i);
  if (m) { at = Date.now() + +m[1] * (/^h|or/i.test(m[2]) ? 3600000 : 60000); text = m[3]; }
  else {
    const d = parseDate(arg, p.iso);
    let iso = d ? d.iso : p.iso, rest = d ? d.rest : arg;
    m = rest.match(/^(?:alle\s+|ore\s+)?(\d{1,2})(?:[:.](\d{2}))?\b\s*(.*)$/i);
    if (!m || +m[1] > 23) return send(env, "Quando? Es.\n/ricordami domani 18:00 ritirare il pacco\n/ricordami tra 30 min forno\n/ricordami 15/12 alle 9 bollo auto"), true;
    at = romeMs(iso, +m[1], +(m[2] || 0)); text = m[3];
    if (!d && at < Date.now()) at += 86400000; // "alle 7" passato → domani
  }
  text = String(text || "").replace(/^(di|che)\s+/i, "").trim().slice(0, 200) || "⏰ promemoria";
  if (at < Date.now() - 60000) return send(env, "Quell'ora è già passata."), true;
  const list = (await env.KV.get("reminders", "json")) || [];
  if (list.length >= 50) return send(env, "Troppi promemoria in attesa (50)."), true;
  list.push({ id: Date.now().toString(36), at, text });
  list.sort((a, b) => a.at - b.at);
  await env.KV.put("reminders", JSON.stringify(list));
  const r = romeParts(new Date(at));
  await send(env, `⏰ Ok, ${nice(r.iso)} alle <b>${hm(r.hh * 60 + r.mm)}</b> ti ricordo: ${h(text)}`);
  return true;
}
async function remindList(env, send) {
  const l = (await env.KV.get("reminders", "json")) || [];
  await send(env, remText(l), l.length ? remKeyboard(l) : undefined);
  return true;
}
/** Dal cron di ogni minuto. */
export async function reminderTick(env, send) {
  const l = (await env.KV.get("reminders", "json")) || [];
  if (!l.length || l[0].at > Date.now()) return;
  const due = l.filter((x) => x.at <= Date.now());
  await env.KV.put("reminders", JSON.stringify(l.filter((x) => x.at > Date.now())));
  for (const x of due) { const [t, ...r] = String(x.text).split("\n"); await send(env, `⏰ <b>${h(t)}</b>${r.length ? "\n\n" + h(r.join("\n")) : ""}`); } // prima riga in grassetto
}

// ---------- spesa ----------
const shopText = (l) => l.length ? `🛒 <b>Spesa</b> (${l.length})\nTocca quello che hai preso:` : "🛒 Lista vuota. Aggiungi con /spesa latte, pane, uova";
const shopKeyboard = (l) => ({ inline_keyboard: [...l.slice(0, 40).map((x) => [{ text: "⬜ " + x.t, callback_data: "sp:" + x.id }]), ...(l.length ? [[{ text: "🧹 Svuota tutto", callback_data: "sp:all" }]] : [])] });
async function shopping(env, arg, send) {
  const l = (await env.KV.get("spesa", "json")) || [];
  if (arg) {
    for (const t of arg.split(/\s*[,;\n]\s*|\s+e\s+/).map((x) => x.trim()).filter(Boolean)) if (!l.some((x) => x.t.toLowerCase() === t.toLowerCase())) l.push({ id: (Date.now() + l.length).toString(36), t: t.slice(0, 40) });
    await env.KV.put("spesa", JSON.stringify(l.slice(0, 60)));
  }
  await send(env, shopText(l), l.length ? shopKeyboard(l) : undefined);
  return true;
}


// ---------- foto del foglio turni → calendario ----------
function b64(buf) {
  let bin = ""; const u8 = new Uint8Array(buf);
  for (let i = 0; i < u8.length; i += 0x8000) bin += String.fromCharCode.apply(null, u8.subarray(i, i + 0x8000));
  return btoa(bin);
}
function jsonIn(t) {
  const s = String(t || ""), a = s.indexOf("{"), b = s.lastIndexOf("}");
  if (a < 0 || b <= a) return null;
  try { return JSON.parse(s.slice(a, b + 1)); } catch (e) { return null; }
}

const dIt = (d) => d ? `${+d.slice(8)}/${+d.slice(5, 7)}` : "";
function schoolText(S, full) {
  const row = (x) => x.menu ? `🍝 ${h(x.menu.p)}${x.menu.s ? " · " + h(x.menu.s) : ""}${x.menu.c ? "\n   🥗 " + h(x.menu.c) : ""}` : x.why ? `🏖 chiusa: ${h(x.why)}` : "";
  const out = [`🏫 <b>${h(S.who)} a scuola</b>${S.hours ? " · " + h(S.hours) : ""}`];
  out.push(S.today.open ? `<b>Oggi</b> (settimana ${S.menuWeek} del menù)\n` + row(S.today) : `<b>Oggi</b>: ${S.today.why ? "chiusa, " + h(S.today.why) : "niente scuola"}`);
  out.push(`<b>${nice(S.next.date)}</b>\n` + row(S.next));
  if (full && S.upcoming.length) out.push("<b>Chiusure e ponti</b>\n" + S.upcoming.slice(0, 6).map((u) => `• ${dIt(u.from)}${u.to !== u.from ? "–" + dIt(u.to) : ""} ${h(u.name)}`).join("\n"));
  return out.join("\n\n");
}
async function schoolPhoto(env, fid, kind, send, edit) {
  const out = (t, mk) => (edit ? edit(t, mk) : send(env, t, mk));
  if (!env.AI) return out("AI non disponibile");
  const { buf } = await tgFile(env, fid);
  if (buf.byteLength > 8 * 1024 * 1024) return out("Foto troppo grande (max 8 MB).");
  const r = await readSchoolPhoto(env, buf, kind);
  if (!r) return out("😕 Non riesco a leggerla bene: rifalla dritta, con più luce e senza riflessi.");
  const sc = (await getSchool(env)) || { who: "Bimbo", hours: "8:00-16:00", anchor: "2026-09-07", anchorWeek: 1 };
  if (kind === "menu") {
    sc.weeks = r.weeks.map((w) => (w || []).slice(0, 5).map((d) => ({ p: String(d.p || "").slice(0, 90), s: String(d.s || "").slice(0, 90), c: String(d.c || "").slice(0, 90) })));
  } else {
    if (r.start) sc.start = r.start;
    if (r.end) sc.end = r.end;
    sc.closed = r.closed.filter((x) => /^\d{4}-\d{2}-\d{2}$/.test(x.from)).map((x) => ({ from: x.from, to: /^\d{4}-\d{2}-\d{2}$/.test(x.to || "") ? x.to : x.from, name: String(x.name || "").slice(0, 60) }));
    if (r.end2) sc.events = [...(sc.events || []).filter((e) => !/fine/i.test(e.name)), { date: r.end2, name: "Fine spazio gioco" }];
  }
  sc.updated = Date.now();
  await env.KV.put("scuola", JSON.stringify(sc));
  const S = schoolSummary(sc);
  return out((kind === "menu" ? `✅ Menù aggiornato: ${sc.weeks.length} settimane. Già su TV e pannello.\nSe la settimana non torna: /scuola settimana 2` : `✅ Calendario aggiornato: ${sc.closed.length} chiusure e ponti. Già su TV e pannello.`) + "\n\n" + schoolText(S, kind !== "menu"));
}

async function readShifts(env, fid, key, caption, send, edit) {
  const out = (t, mk) => (edit ? edit(t, mk) : send(env, t, mk));
  if (!env.AI) return out("AI non disponibile");
  const { buf, path } = await tgFile(env, fid);
  if (buf.byteLength > 8 * 1024 * 1024) return out("Foto troppo grande (max 8 MB).");
  const mime = /\.png$/i.test(path) ? "image/png" : "image/jpeg";
  const name = (await env.KV.get("shift_name")) || "Giulia";
  const p = romeParts();
  const guessM = p.d >= 15 ? (p.m % 12) + 1 : p.m, guessY = p.d >= 15 && p.m === 12 ? p.y + 1 : p.y;
  const prompt = `Questa è la foto di un foglio turni di lavoro (ospedale). Trova la riga o colonna della persona "${name}" (può essere scritta col cognome, con l'iniziale o come Giulia). Leggi per ogni giorno del mese la sigla o l'orario del suo turno, esattamente come è scritto (es. M, P, N, R, S, F, 7-14, 14-21). Se una cella è vuota non metterla.
Se sul foglio c'è una legenda delle sigle con gli orari, riportala.
Mese probabile: ${guessM}/${guessY}${caption ? ` (nota: "${caption}")` : ""}.
Rispondi SOLO con JSON: {"found":true,"row":"nome come scritto","month":1-12,"year":2027,"days":{"1":"M","2":"P"},"legend":{"M":"7-14"}}
Se non trovi la persona: {"found":false,"names":["primi nomi che vedi"]}`;
  let res = null, used = "";
  const img = `data:${mime};base64,${b64(buf)}`;
  for (const model of ["@cf/meta/llama-4-scout-17b-16e-instruct", "@cf/mistralai/mistral-small-3.1-24b-instruct", "@cf/google/gemma-3-12b-it"]) {
    try {
      const r = await env.AI.run(model, { messages: [{ role: "user", content: [{ type: "text", text: prompt }, { type: "image_url", image_url: { url: img } }] }], max_tokens: 1500, temperature: 0 });
      res = jsonIn(r?.response ?? r?.choices?.[0]?.message?.content ?? (typeof r?.response === "object" ? JSON.stringify(r.response) : ""));
      if (r && typeof r.response === "object" && r.response) res = r.response;
      if (res && (res.found === false || (res.days && Object.keys(res.days).length))) { used = model; break; }
    } catch (e) { console.log("turni ai", model, String(e).slice(0, 150)); }
  }
  if (!res) return out("😕 Non riesco a leggere il foglio. Prova una foto più dritta e vicina, oppure mandala <b>come file</b> (graffetta → File) così non perde qualità.");
  if (res.found === false || !res.days) return out(`🔍 Non trovo <b>${h(name)}</b> sul foglio.${res.names && res.names.length ? "\nVedo per esempio: " + h(res.names.slice(0, 8).join(", ")) : ""}\nDimmi come è scritta con /nometurni Cognome Nome e rimanda la foto.`);
  const month = +res.month >= 1 && +res.month <= 12 ? +res.month : guessM;
  const year = +res.year >= 2025 && +res.year <= 2035 ? +res.year : guessY;
  const codes = (await env.KV.get("shift_codes", "json")) || {};
  const legend = {};
  for (const [k, v] of Object.entries(res.legend || {})) if (k && v && String(k).length <= 4) legend[String(k).toUpperCase()] = String(v).slice(0, 30);
  // la legenda letta sul foglio la ricordo per le prossime volte (senza sovrascrivere quelle scritte da te)
  let learned = false;
  for (const [k, v] of Object.entries(legend)) if (!codes[k]) { codes[k] = v; learned = true; }
  if (learned) await env.KV.put("shift_codes", JSON.stringify(codes));
  const days = {};
  const dim = new Date(Date.UTC(year, month, 0)).getUTCDate();
  for (const [d, raw] of Object.entries(res.days)) {
    const n = +String(d).replace(/\D/g, "");
    const v = String(raw || "").trim();
    if (!n || n > dim || !v) continue;
    const iso = `${year}-${String(month).padStart(2, "0")}-${String(n).padStart(2, "0")}`;
    const c = codes[v.toUpperCase()];
    days[iso] = (c ? (c.toLowerCase() === v.toLowerCase() ? c : `${v} ${c}`) : v).slice(0, 40);
  }
  if (!Object.keys(days).length) return out("😕 Ho trovato la riga ma non riesco a leggere i turni. Prova con una foto più nitida o mandala come file.");
  await env.KV.put("tgshift_" + key, JSON.stringify({ month, year, days }), { expirationTtl: 86400 });
  const isos = Object.keys(days).sort();
  const lines = isos.map((iso) => `${WD_SHORT[wdOf(iso)]} ${iso.slice(8)}: <b>${h(days[iso])}</b>`);
  const unknown = [...new Set(Object.values(res.days).map((v) => String(v).trim().toUpperCase()).filter((v) => v && !codes[v] && !/\d/.test(v)))];
  return out(`👩‍⚕️ <b>Turni di ${MESI[month]} ${year}</b> — riga "${h(res.row || name)}" (${isos.length} giorni)\n\n${lines.join("\n")}\n` +
    (unknown.length ? `\n❓ Sigle senza orario: ${h(unknown.join(", "))} — puoi dirmele con /codice ${h(unknown[0])} 7-14 (vale per le prossime volte)\n` : "") +
    `\n<b>Controlla che sia giusto</b>: l'AI può sbagliare qualche casella.`,
    { inline_keyboard: [[{ text: "✅ Metti sulle TV", callback_data: "ts:ok:" + key }, { text: "❌ Annulla", callback_data: "ts:no:" + key }]] });
}

const SITE_GOAL = 10000; // primo traguardo 2027: visualizzazioni in 30 giorni
/** Strada verso il traguardo e, solo quando è vero, i complimenti per la settimana migliore del periodo che ho in archivio. */
export function siteGoal(a) {
  const D = (a && a.days) || [], n = D.length, v30 = +((a && a.d30 && a.d30.views) || 0);
  const week = (end) => D.slice(end - 7, end).reduce((x, d) => x + (+d.users || 0), 0);
  let best = 0; for (let e = 7; e <= n - 7; e++) best = Math.max(best, week(e));
  const now = n >= 7 ? week(n) : 0, top = n >= 28 && best > 0 && now > best;
  return (v30 ? `\n🎯 Verso ${SITE_GOAL.toLocaleString("it-IT")} visite in 30 giorni: <b>${v30.toLocaleString("it-IT")}</b> (${Math.round((v30 / SITE_GOAL) * 100)}%)${v30 >= SITE_GOAL ? " 🎉 traguardo raggiunto!" : ""}` : "") +
    (top ? `\n🏆 La settimana migliore degli ultimi ${n} giorni: complimenti, state andando fortissimo!` : "");
}

/** Messaggi dalla redazione (attività del mattino): solo urgenze del sito. Chiave "site_msg" = { id, text, at }.
 *  Una volta sola per id, testo semplice, al massimo 2 al giorno; dopo 12 ore non serve più. */
export async function siteInbox(env, send) {
  const m = await env.KV.get("site_msg", "json");
  if (!m || !m.id || !m.text) return;
  const id = String(m.id).slice(0, 60), old = Date.now() - Date.parse(m.at);
  if (!(old > -600000 && old < 12 * 3600000) || (await env.KV.get("sent:sitemsg:" + id))) return;
  const k = "sitemsg_n_" + romeParts().iso, n = +(await env.KV.get(k)) || 0;
  if (n >= 2) return;
  await env.KV.put("sent:sitemsg:" + id, "1", { expirationTtl: 7 * 86400 });
  await env.KV.put(k, String(n + 1), { expirationTtl: 2 * 86400 });
  await send(env, `🌲 <b>The Singletracks</b>\n\n${h(String(m.text).slice(0, 900))}`);
}

/** La domenica sera (21:30, dopo l'analisi): come è andato The Singletracks in settimana, con frecce verdi e rosse. */
export async function siteWeekly(env, send) {
  const p = romeParts();
  if (p.wd !== 7 || p.hh !== 21 || p.mm < 30) return;
  const flag = "siteweek_" + p.iso;
  if (await env.KV.get(flag)) return;
  await env.KV.put(flag, "1", { expirationTtl: 3 * 86400 });
  const st = (await env.KV.get("state", "json")) || {};
  const a = st.analytics || {}, D = a.days || [], n = D.length;
  if (n < 14) return;
  const sum = (f, t, k = "users") => D.slice(f, t).reduce((x, d) => x + (+d[k] || 0), 0);
  const ar = (c, pv) => { if (!pv) return ""; const v = Math.round(((c - pv) / pv) * 100); return v > 0 ? `🟢▲ +${v}%` : v < 0 ? `🔴▼ ${v}%` : "⚪ = 0%"; };
  const u7 = sum(n - 7, n), u7p = sum(n - 14, n - 7), v7 = sum(n - 7, n, "views"), v7p = sum(n - 14, n - 7, "views");
  const ts = (await env.KV.get("topsites_ext", "json")) || {};
  const me = ((ts.trail && ts.trail.it) || []).find((x) => x.us);
  const top = (a.top || []).slice(0, 3).map((x, i) => `${i + 1}. ${h(x.title)} (${x.views})`).join("\n");
  const W = await env.KV.get("site_week", "json"), fresh = W && W.sum && Date.now() - Date.parse(W.at) < 2 * 86400000;
  await send(env, `🌲 <b>The Singletracks · la settimana</b>\n\n👥 Utenti: <b>${u7}</b> ${ar(u7, u7p)}\n👀 Visite: <b>${v7}</b> ${ar(v7, v7p)}\n📅 30 giorni: <b>${a.d30 ? a.d30.users : "–"}</b> ${a.d30 ? ar(a.d30.users, a.d30.prevUsers) : ""}` +
    (a.seo ? `\n🔎 Google: ${a.seo.clicks} clic, posizione media ${(+a.seo.position).toFixed(1)}` : "") + siteGoal(a) +
    `\n🥇 Classifica mondiale: ${me && me.rank ? `<b>${me.rank.toLocaleString("it-IT")}°</b>${me.change ? (me.change > 0 ? ` 🟢▲ ${me.change}` : ` 🔴▼ ${-me.change}`) : ""}` : "ancora oltre il milione"}` +
    (top ? `\n\n🏆 Più letti:\n${top}` : "") + (fresh ? `\n\n📝 ${h(W.sum)}${(W.ideas || [])[0] ? `\n\n💡 ${h(W.ideas[0])}` : ""}` : "") + `\n\nDettagli: pannello → The Singletracks`);
}
