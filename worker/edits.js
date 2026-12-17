// ✏️ Inserimenti dal PC (la TV mostra soltanto): scadenze (mie e dei miei), gare, documenti sport, cibo, casa nuova, calendario.
// Tutto finisce nel database e nel backup.

const ISO = /^\d{4}-\d{2}-\d{2}$/;
const str = (x, n = 120) => String(x == null ? "" : x).slice(0, n).trim();
const uid = () => crypto.randomUUID().slice(0, 8);

export function nextDate(date, repeat) {
  const m = { "6m": 6, "1y": 12, "2y": 24 }[repeat];
  if (!m) return "";
  const [y, mo, d] = date.split("-").map(Number);
  const t = new Date(Date.UTC(y, mo - 1 + m, 1));
  const last = new Date(Date.UTC(t.getUTCFullYear(), t.getUTCMonth() + 1, 0)).getUTCDate();
  t.setUTCDate(Math.min(d, last));
  return t.toISOString().slice(0, 10);
}
function romeISO() { return new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" }).slice(0, 10); }
const daysTo = (d) => Math.round((Date.parse(d + "T12:00:00Z") - Date.parse(romeISO() + "T12:00:00Z")) / 864e5);

/** ⏰ Scadenze: lista completa (anche oltre 12 mesi) + modifica. who: "mine" | "fam" */
export async function deadlinesApi(env, b) {
  const K = b && b.who === "fam" ? "deadlines_fam" : "deadlines";
  let list = (await env.KV.get(K, "json")) || [];
  if (b && b.action) {
    const i = list.findIndex((x) => x.id && x.id === b.id);
    if (b.action === "add") {
      if (!str(b.title) || !ISO.test(b.date || "")) return { ok: false, msg: "Servono cosa e data" };
      list.push({ id: uid(), title: str(b.title, 80), group: str(b.group, 40), date: b.date, repeat: ["6m", "1y", "2y"].includes(b.repeat) ? b.repeat : "", note: str(b.note, 200) });
    } else if (b.action === "edit" && i >= 0) {
      for (const k of ["title", "group", "note"]) if (b[k] !== undefined) list[i][k] = str(b[k], k === "note" ? 200 : 80);
      if (ISO.test(b.date || "")) list[i].date = b.date;
      if (b.repeat !== undefined) list[i].repeat = ["6m", "1y", "2y"].includes(b.repeat) ? b.repeat : "";
    } else if (b.action === "done" && i >= 0) {
      const n = nextDate(list[i].date, list[i].repeat);
      if (n) list[i].date = n; else list.splice(i, 1);
    } else if (b.action === "del" && i >= 0) list.splice(i, 1);
    else return { ok: false, msg: "Voce non trovata" };
    // vecchie voci senza id: gliene do uno
    list = list.map((x) => (x.id ? x : { ...x, id: uid() }));
    list.sort((a, c) => a.date.localeCompare(c.date));
    await env.KV.put(K, JSON.stringify(list));
  } else if (list.some((x) => !x.id)) {
    list = list.map((x) => (x.id ? x : { ...x, id: uid() }));
    await env.KV.put(K, JSON.stringify(list));
  }
  return { ok: true, who: K === "deadlines_fam" ? "fam" : "mine", list: list.map((x) => ({ ...x, days: daysTo(x.date) })) };
}

/** 🏁 Gare: aggiungi, correggi, togli. */
export async function racesEdit(env, b) {
  const L = (await env.KV.get("races", "json")) || [];
  if (b.action === "del") { const n = L.filter((x) => x.id !== b.id); await env.KV.put("races", JSON.stringify(n)); return { ok: true, msg: "Gara tolta" }; }
  if (!str(b.name) || !ISO.test(b.date || "")) return { ok: false, msg: "Servono nome e data" };
  const id = b.id || "r" + Date.now().toString(36);
  const cur = L.find((x) => x.id === id);
  const v = { ...(cur || {}), id, name: str(b.name, 100), date: b.date, time: str(b.time, 5), km: b.km ? +b.km : null, dplus: b.dplus ? +b.dplus : 0, city: str(b.city, 60), trail: !!b.trail, registered: !!b.registered, insurance: !!b.insurance, url: str(b.url, 300), circuit: str(b.circuit, 60), history: str(b.history, 2000) || (cur && cur.history) || "" };
  if (b.lat && b.lon) { v.lat = +b.lat; v.lon = +b.lon; }
  if (cur) Object.assign(cur, v); else L.push(v);
  L.sort((a, c) => a.date.localeCompare(c.date));
  await env.KV.put("races", JSON.stringify(L));
  return { ok: true, msg: cur ? "Gara aggiornata" : "Gara aggiunta" };
}

/** 🏅 Documenti sport (palestra, piscina, certificato, tessera): uno per tipo. */
export async function sportDocEdit(env, b) {
  const D = (await env.KV.get("sport_docs", "json")) || {};
  const k = str(b.kind, 20).replace(/[^a-z0-9_]/gi, "") || "doc" + Date.now().toString(36);
  if (b.action === "del") delete D[k];
  else {
    if (!ISO.test(b.to || "")) return { ok: false, msg: "Serve la data di scadenza" };
    D[k] = { ...(D[k] || {}), name: str(b.name, 80), what: str(b.desc, 300) || (D[k] && D[k].what) || "", card: str(b.card, 40) || (D[k] && D[k].card) || "", code: str(b.code, 20) || (D[k] && D[k].code) || "", from: ISO.test(b.from || "") ? b.from : "", to: b.to };
  }
  await env.KV.put("sport_docs", JSON.stringify(D));
  return { ok: true, msg: "Salvato" };
}

/** 🍽 Cibo: locale nuovo o modifica (orari e telefono). */
export async function foodEdit(env, b) {
  const D = (await env.KV.get("pizze", "json")) || { list: [] };
  D.list = D.list || [];
  if (b.action === "del") D.list = D.list.filter((x) => x.name !== b.name);
  else {
    if (!str(b.name)) return { ok: false, msg: "Serve il nome" };
    const cur = D.list.find((x) => x.name === (b.orig || b.name));
    const v = { ...(cur || {}), name: str(b.name, 80), cat: str(b.cat, 40) || (cur && cur.cat) || "🍕 Pizzerie", address: str(b.address, 120), phones: str(b.phone, 60) ? str(b.phone, 60).split(/\s*[,;]\s*/) : (cur && cur.phones) || [], hours: str(b.hours, 200), delivery: str(b.note, 300) || (cur && cur.delivery) || "", web: str(b.url, 300) || (cur && cur.web) || "" };
    if (cur) Object.assign(cur, v); else D.list.push(v);
  }
  D.updated = romeISO();
  await env.KV.put("pizze", JSON.stringify(D));
  return { ok: true, msg: "Salvato" };
}

/** 🔧 Scadenza di un mezzo (bollo, revisione, assicurazione, superbollo…) → finisce nelle Scadenze col nome del mezzo. */
export async function vehicleDeadline(env, b) {
  const V = (await env.KV.get(b.fam ? "vehicles_fam" : "vehicles", "json")) || { list: [] };
  const v = (V.list || []).find((x) => x.id === b.id);
  if (!v) return { ok: false, msg: "Mezzo non trovato" };
  const group = v.name.split(" ")[0] === "Ford" ? "Fiesta" : v.name.split(" ")[0];
  const rep = { Bollo: "1y", Revisione: "2y", Assicurazione: "1y" }[b.kind] || "";
  // se c'è già (es. il bollo dell'anno scorso) aggiorno la data invece di duplicare
  const L = (await deadlinesApi(env, { who: b.fam ? "fam" : "mine" })).list;
  const old = L.find((x) => x.title === b.kind && x.group === group);
  if (old) { const r = await deadlinesApi(env, { who: b.fam ? "fam" : "mine", action: "edit", id: old.id, date: b.date, note: str(b.note, 200) || old.note }); return r.ok ? { ok: true, msg: `${b.kind} ${group}: scadenza aggiornata` } : r; }
  const r = await deadlinesApi(env, { who: b.fam ? "fam" : "mine", action: "add", title: str(b.kind, 40), group, date: b.date, repeat: b.repeat !== undefined ? b.repeat : rep, note: str(b.note, 200) });
  return r.ok ? { ok: true, msg: `${b.kind} ${group} aggiunto alle scadenze` } : r;
}
