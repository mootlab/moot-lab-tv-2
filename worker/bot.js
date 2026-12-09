// Bot Telegram "di casa": turni di Giulia ed eventi scritti direttamente nel calendario delle TV,
// e un colpo d'occhio su treni, smog, bus, rifiuti, farmacie. Più il buongiorno delle 6:30.
// Nessun dato personale qui: tutto sta nel KV (calendar, commute, rifiuti, veicoli).

import { romeParts, cityApi, trainsApi } from "./city.js";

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
  { command: "rifiuti", description: "Quale bidone stasera" },
  { command: "farmacie", description: "Farmacie di turno" },
  { command: "meteo", description: "Meteo Verona oggi e domani" },
  { command: "notizie", description: "Le notizie del momento" },
  { command: "hellas", description: "Hellas: partita e notizie" },
  { command: "sito", description: "The Singletracks: stato e visite" },
  { command: "buongiorno", description: "Messaggio delle 6:30 on/off" },
];
export const BOT_COMMANDS_VER = "2";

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

function commuteLines(c, iso) {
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
    const w = await (await fetch("https://api.open-meteo.com/v1/forecast?latitude=45.44&longitude=11.0&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=Europe%2FRome&forecast_days=2", { cf: { cacheTtl: 1800 } })).json();
    return w.daily || null;
  } catch (e) { return null; }
}

// ---------- il punto della giornata ----------
export async function briefing(env, auto = false) {
  const p = romeParts();
  const today = p.iso, tom = isoAdd(today, 1);
  const [cal, city, w] = await Promise.all([getCal(env), cityApi(env, false).catch(() => ({})), weather()]);
  const out = [`☀️ <b>Buongiorno!</b> ${nice(today)}`];
  let useful = false;

  const sh = cal.shifts.days, who = cal.shifts.who || "Giulia";
  if (sh[today] || sh[tom]) { out.push(`👩‍⚕️ ${h(who)}: oggi <b>${h(sh[today] || "–")}</b> · domani ${h(sh[tom] || "–")}`); useful = true; }
  const md = today.slice(5);
  const bd = cal.birthdays.filter((b) => b.md === md);
  for (const b of bd) { out.push(`${b.kind === "anniversary" ? "💍" : "🎂"} ${h(b.name)}${b.year ? " (" + (p.y - b.year) + ")" : ""}`); useful = true; }
  const ev = cal.events.filter((e) => e.date === today);
  if (ev.length) { out.push("📅 Oggi: " + ev.map((e) => h(e.title)).join(" · ")); useful = true; }

  if (w && w.temperature_2m_min) {
    const tmin = Math.round(w.temperature_2m_min[0]), tmax = Math.round(w.temperature_2m_max[0]);
    out.push(`🌤 ${tmin}° / ${tmax}°, pioggia ${w.precipitation_probability_max[0]}%`);
    if (tmin <= 1) out.push("🧊 Minima sotto 1°: possibile ghiaccio su strade e marciapiedi, occhio col Beverly.");
  }
  if (city.rain && city.rain.day === today && city.rain.prob >= 50) out.push(`🌧 Pioggia probabile tra le 6 e le 8 (${city.rain.prob}%): esci 5-10 minuti prima.`);

  const sm = city.smog;
  if (sm && sm.season && p.wd <= 5) {
    const col = { verde: "🟢", arancio: "🟠", rosso: "🔴" }[sm.level] || "⚪";
    out.push(`${col} Smog: ${sm.level}${sm.estimated ? " (stima)" : ""} — ${h(sm.forUs)}`);
    if (sm.level !== "verde") useful = true;
  }
  if (city.strike) { out.push(`⚠️ Sciopero: ${h(city.strike.title)}`); useful = true; }

  const cm = commuteLines(city.commute, today);
  if (cm.work) { out.push("🚌 <b>Lavoro</b> (inizio " + h(city.commute.start) + ")", ...cm.lines); useful = true; }

  const casa = ((city.waste || {}).places || []).find((x) => x.who === "casa");
  if (casa && casa.tomorrow) { out.push(`♻️ Stasera fuori il bidone: domani passa <b>${h(casa.tomorrow)}</b>`); useful = true; }

  if (auto && !useful && p.wd >= 6) return null; // weekend tranquillo: niente messaggio
  return out.join("\n");
}

/** Dal cron: alle 6:30 il punto della giornata, una volta al giorno. */
export async function morningBriefing(env, send) {
  const p = romeParts();
  if (p.hh !== 6 || p.mm < 30) return;
  if (await env.KV.get("brief_off")) return;
  const flag = "brief_" + p.iso;
  if (await env.KV.get(flag)) return;
  await env.KV.put(flag, "1", { expirationTtl: 86400 });
  const t = await briefing(env, true);
  if (t) await send(env, t);
}

// ---------- comandi ----------
const HELP = `🏠 <b>MOOT LAB · bot di casa</b>

👩‍⚕️ <b>Turni di Giulia</b> (finiscono sulle TV)
/turno domani 7-14
/turno 15/12 14-21, 16/12 riposo, sab notte
/turni — i prossimi · /cancella 15/12

📅 /evento 20/12 Cena dai miei · /calendario
☀️ /oggi — il punto della giornata
🚆 /treni (Porta Nuova) · /treni pv (Porta Vescovo)
🚌 /bus · 🚦 /smog · ♻️ /rifiuti · 💊 /farmacie
🌤 /meteo · 📰 /notizie · 💛💙 /hellas · 🌲 /sito
🔔 /buongiorno on|off — messaggio delle 6:30

Puoi anche scrivere senza barra: <i>turno domani 7-14</i>`;

export async function botCommand(env, cmd, raw, send, deps = {}) {
  const p = romeParts();
  const today = p.iso;
  const arg = raw.replace(/^\/?\S+\s*/, "").trim();

  if (cmd === "turno" || cmd === "turni" && arg) {
    if (!arg) return send(env, "Scrivi la data e l'orario, es.\n/turno domani 7-14\n/turno 15/12 14-21, 16/12 riposo"), true;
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
    const ev = cal.events.filter((e) => e.date >= today && e.date <= end).slice(0, 12).map((e) => `📅 ${short(e.date)} ${h(e.title)}`);
    const bd = [];
    for (let i = 0; i <= 30; i++) { const iso = isoAdd(today, i); for (const b of cal.birthdays) if (b.md === iso.slice(5)) bd.push(`${b.kind === "anniversary" ? "💍" : "🎂"} ${short(iso)} ${h(b.name)}${b.year ? " (" + (+iso.slice(0, 4) - b.year) + ")" : ""}`); }
    await send(env, `🗓 <b>Prossimi 30 giorni</b>\n` + ([...ev, ...bd.slice(0, 10)].join("\n") || "Niente in programma"));
    return true;
  }
  if (cmd === "oggi") { await send(env, await briefing(env, false)); return true; }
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
  if (cmd === "smog") {
    const s = (await cityApi(env, false)).smog || {};
    const col = { verde: "🟢", arancio: "🟠", rosso: "🔴" }[s.level] || "⚪";
    await send(env, `${col} <b>Semaforo antismog: ${h(s.level)}</b>${s.estimated ? " (stima dai dati PM10)" : ""}\n${h(s.forUs)}\n\n` +
      (s.cars || []).map((v) => `${v.blocked ? "❌" : v.blocked === false ? "✅" : "❓"} ${h(v.name)}${v.rule ? " — " + h(v.rule) : ""}`).join("\n") + `\n\n<i>${h(s.hours)}</i>`);
    return true;
  }
  if (cmd === "rifiuti") {
    const w = (await cityApi(env, false)).waste || {};
    const lines = (w.places || []).map((x) => x.set ? `<b>${h(x.label)}</b>: ${x.week.map((d) => d.day + " " + h(d.what)).join(" · ")}${x.tomorrow ? `\n👉 Stasera fuori: <b>${h(x.tomorrow)}</b>` : ""}` : `<b>${h(x.label)}</b>: giorni non impostati`);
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
  if (cmd === "aiuto" || cmd === "help" || cmd === "start") { await send(env, HELP); return true; }
  return false;
}
