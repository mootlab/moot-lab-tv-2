// 🏃 Calendario gare (per The Singletracks): tutte le gare di trail che riusciamo a raccogliere (Italia e mondo),
// UTMB World Series con un colore suo, Veneto in grassetto, 📺 "in diretta" per quelle in corso, e le maratone Majors.
// I dati stanno nel database (`trail_calendar`): li aggiorna l'aggiornamento settimanale (con le fonti pubbliche:
// UTMB, gotrail.run, ITRA, siti delle gare) e si possono aggiungere a mano dal PC.
// Telegram: SOLO gare in Lessinia o a Verona città (2 giorni prima e il giorno stesso) e le Majors la mattina della gara.

const ISO = /^\d{4}-\d{2}-\d{2}$/;
const romeISO = (d = new Date()) => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(d);
const addDays = (iso, n) => new Date(Date.parse(iso + "T12:00:00Z") + n * 864e5).toISOString().slice(0, 10);
const daysTo = (iso, today) => Math.round((Date.parse(iso + "T12:00:00Z") - Date.parse(today + "T12:00:00Z")) / 864e5);
const esc = (x) => String(x == null ? "" : x).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
const str = (x, n = 120) => String(x == null ? "" : x).slice(0, n).trim();

// paesi della Lessinia (per gli avvisi): basta che compaia nel luogo o nel nome della gara
const LESSINIA = /lessinia|velo veronese|erbezzo|bosco chiesanuova|cerro veronese|rover[eè] veronese|sant'?anna d'?alfaedo|selva di progno|giazza|badia calavena|bolca|vestenanova|san mauro di saline|tregnago|grezzana|fumane|negrar|marano di valpolicella|san giovanni ilarione|sprea|camposilvano|malga san giorgio|corno d'?aquilio/i;
const VERONA_CITY = /^verona$|verona \(vr\)|\bverona città\b|mura urban trail|torricelle|toresin/i;

export function tagRace(r) {
  const where = (r.town || "") + " " + (r.name || "");
  return {
    ...r,
    veneto: r.veneto != null ? !!r.veneto : /veneto/i.test(r.region || ""),
    lessinia: LESSINIA.test(where),
    verona: VERONA_CITY.test((r.town || "").trim()) || /verona/i.test(r.town || "") && /urban|mura|città|city/i.test(r.name || ""),
  };
}

export async function trailsApi(env, today = romeISO()) {
  const d = (await env.KV.get("trail_calendar", "json")) || { items: [] };
  const items = (d.items || [])
    .filter((r) => r && ISO.test(r.from || "") && (r.to || r.from) >= addDays(today, -1))
    .map((r) => {
      const t = tagRace(r);
      const to = ISO.test(r.to || "") ? r.to : r.from;
      // forme corte salvate nel database: g:slug = gotrail.run, u = elenco UTMB; diretta predefinita per UTMB e Majors
      const url = /^g:/.test(r.url || "") ? "https://gotrail.run/it/evento/" + r.url.slice(2) : r.url === "u" ? "https://utmb.world/it/open-registrations" : r.url || "";
      const liveUrl = r.liveUrl || (r.utmb ? "https://live.utmb.world" : r.type === "marathon" ? "https://www.worldmarathonmajors.com" : "");
      return { ...t, url, liveUrl, country: r.country || "Italia", type: r.type || "trail", to, live: r.from <= today && today <= to, days: daysTo(r.from, today) };
    })
    .sort((a, b) => a.from.localeCompare(b.from) || (b.utmb ? 1 : 0) - (a.utmb ? 1 : 0) || a.name.localeCompare(b.name));
  return { at: d.at || null, src: d.src || [], today, items, live: items.filter((x) => x.live) };
}

/** Dal PC: { op: "add", name, from, to, town, region, country, km, url, live, utmb, major, type } · { op: "del", id } */
export async function trailsEdit(env, b) {
  const d = (await env.KV.get("trail_calendar", "json")) || { items: [] };
  d.items = d.items || [];
  if (b.op === "del") d.items = d.items.filter((x) => x.id !== b.id);
  else if (b.op === "add") {
    if (!str(b.name) || !ISO.test(b.from || "")) return { ok: false, msg: "Servono almeno nome e data" };
    d.items.push({ id: "m" + crypto.randomUUID().slice(0, 7), name: str(b.name, 90), from: b.from, to: ISO.test(b.to || "") ? b.to : b.from, town: str(b.town, 60), region: str(b.region, 40), country: str(b.country, 40) || "Italia",
      km: str(b.km, 60), url: /^https?:\/\//.test(b.url || "") ? str(b.url, 300) : "", liveUrl: /^https?:\/\//.test(b.liveUrl || "") ? str(b.liveUrl, 300) : "", utmb: !!b.utmb, major: !!b.major, type: b.type === "marathon" ? "marathon" : "trail", manual: true });
  } else return { ok: false, msg: "Operazione non valida" };
  await env.KV.put("trail_calendar", JSON.stringify(d));
  return { ok: true, msg: "Fatto" };
}

/** Righe per il buongiorno di Cri: solo Lessinia / Verona città (oggi e tra 2 giorni) e le Majors di oggi. */
export async function trailsLines(env, today = romeISO()) {
  const { items } = await trailsApi(env, today);
  const out = [];
  for (const r of items) {
    if (r.type === "marathon" && r.major && r.from === today) out.push(`🏅 <b>Oggi la maratona di ${esc(r.town || r.name)}</b> (Major)${r.liveUrl ? ` · <a href="${esc(r.liveUrl)}">segui live</a>` : ""}`);
    else if (r.type !== "marathon" && (r.lessinia || r.verona)) {
      if (r.live) out.push(`🏃 <b>Oggi si corre: ${esc(r.name)}</b> · ${esc(r.town)}${r.km ? " · " + esc(r.km) : ""}`);
      else if (r.days === 2) out.push(`🏃 Dopodomani <b>${esc(r.name)}</b> · ${esc(r.town)}${r.km ? " · " + esc(r.km) : ""}`);
    }
  }
  return out;
}
