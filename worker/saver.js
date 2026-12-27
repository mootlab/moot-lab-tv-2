// 🖼 Salvaschermo ad album (TV nostra; quella dei genitori resta un album unico).
// Foto da Telegram con didascalia "salva <album> [data] [- scritta]" (anche più foto mandate insieme), o dal PC.
// L'album attivo lo sceglie Cri (TV o PC): un album nuovo NON si attiva da solo.
// Pulizia: le foto sono momentanee. Un album scade 30 giorni dopo la sua data (prima se lo spazio si riempie oltre il 60%);
// 3 giorni prima arriva un avviso su Telegram con "📌 Tienilo". Resta solo ciò che Cri protegge.
// Immagini in KV ("<pre>:<id>"), elenco in "<pre>_index", album in "<pre>_albums". Niente dati personali nel codice.

import { photoSweep } from "./lego.js";

const DAY = 86400000;
export const KEEP_DAYS = 30;
const WARN_DAYS = 3;
const MAX = 400;
const norm = (s) => String(s || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, "").slice(0, 40);
const romeDay = (t = Date.now()) => new Date(t).toLocaleDateString("sv-SE", { timeZone: "Europe/Rome" });
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);

async function db(env, sql, ...args) { return env.DB.prepare(sql).bind(...args).run(); }

/** Album + attivo. Le foto vecchie senza album stanno in "casa" (Foto di casa, da tenere). */
export async function saverAlbums(env, pre = "album") {
  const d = (await env.KV.get(pre + "_albums", "json")) || {};
  d.albums = d.albums && typeof d.albums === "object" ? d.albums : {};
  if (!d.albums.casa) d.albums.casa = { name: "Foto di casa", date: "", keep: false };
  d.active = d.active || "all";
  return d;
}

export async function saverIndex(env, pre = "album") {
  const idx = (await env.KV.get(pre + "_index", "json")) || [];
  return Array.isArray(idx) ? idx : [];
}

const albOf = (p) => p.alb || "casa";
export const expiryOf = (a) => (a.keep ? 0 : Math.min(Date.parse((a.date || romeDay(a.at || Date.now())) + "T12:00:00Z") + KEEP_DAYS * DAY, a.expAt || Infinity));

/** Elenco per TV/PC: foto dell'album attivo + riepilogo album. */
export async function saverList(env, pre = "album") {
  const [idx, A] = await Promise.all([saverIndex(env, pre), saverAlbums(env, pre)]);
  const albums = Object.entries(A.albums).map(([id, a]) => ({ id, name: a.name, date: a.date || "", keep: !!a.keep, exp: expiryOf(a), n: idx.filter((p) => albOf(p) === id).length }))
    .filter((a) => a.n > 0 || a.id !== "casa").sort((x, y) => (y.date || "").localeCompare(x.date || ""));
  const act = A.active === "recent" || A.active === "all" || A.albums[A.active] ? A.active : "all";
  const cut = Date.now() - 30 * DAY;
  const photos = idx.filter((p) => act === "all" || (act === "recent" ? p.at >= cut : albOf(p) === act))
    .map((p) => ({ ...p, alb: albOf(p), album: (A.albums[albOf(p)] || {}).name || "", date: (A.albums[albOf(p)] || {}).date || "" }));
  const bytes = idx.reduce((s, p) => s + (p.size || 350000), 0);
  return { at: Date.now(), active: act, photos, albums, total: idx.length, bytes, max: MAX };
}

/** Crea l'album se non c'è (senza toccare gli altri, anche con più foto in arrivo insieme). */
async function ensureAlbum(env, pre, id, name, date) {
  const k = pre + "_albums";
  const meta = JSON.stringify({ name: String(name).slice(0, 40), date: date || romeDay(), keep: false, at: Date.now() });
  if (env.DB) {
    await db(env, "INSERT INTO kv (k, v, exp) VALUES (?, ?, NULL) ON CONFLICT(k) DO NOTHING", k, JSON.stringify({ active: "all", albums: {} }));
    await db(env, `UPDATE kv SET v = json_set(v, '$.albums."${id}"', json(?)) WHERE k = ? AND json_extract(v, '$.albums."${id}"') IS NULL`, meta, k);
    return;
  }
  const A = await saverAlbums(env, pre);
  if (!A.albums[id]) { A.albums[id] = JSON.parse(meta); await env.KV.put(k, JSON.stringify(A)); }
}

/** Aggiunge una foto (ArrayBuffer) all'album. Ritorna { ok, count, total, name }. */
export async function saverAdd(env, buf, type, albumName, date, cap, pre = "album") {
  if (!buf || buf.byteLength < 1000) return { ok: false, msg: "Foto non valida" };
  if (buf.byteLength > 3 * 1024 * 1024) return { ok: false, msg: "Foto troppo grande: mandala come foto e non come file" };
  const idx = await saverIndex(env, pre);
  if (idx.length >= MAX) return { ok: false, msg: `Salvaschermo pieno (${MAX} foto): liberiamo qualche album dal PC` };
  const name = String(albumName || "").trim() || "Foto di casa";
  let id = norm(name) || "casa";
  if (id === "fotodicasa") id = "casa";
  if (id !== "casa") await ensureAlbum(env, pre, id, name, date);
  const pid = newId();
  await env.KV.put(pre + ":" + pid, buf, { metadata: { type: type || "image/jpeg" } });
  const entry = { id: pid, at: Date.now(), name: "telegram", alb: id, size: buf.byteLength, cap: String(cap || "").slice(0, 100) };
  const k = pre + "_index";
  if (env.DB) {
    await db(env, "INSERT INTO kv (k, v, exp) VALUES (?, '[]', NULL) ON CONFLICT(k) DO NOTHING", k);
    await db(env, "UPDATE kv SET v = json_insert(v, '$[#]', json(?)) WHERE k = ?", JSON.stringify(entry), k); // aggiunta atomica
  } else { idx.push(entry); await env.KV.put(k, JSON.stringify(idx)); }
  const now = await saverIndex(env, pre);
  const A = await saverAlbums(env, pre);
  return { ok: true, id: pid, alb: id, name: (A.albums[id] || {}).name || name, count: now.filter((p) => albOf(p) === id).length, total: now.length, active: A.active === id };
}

/** Didascalia: "salva Gardaland 26/12/2026 - Edo sul bruco" → { album, date, cap }. Anche "album …", "ieri", "oggi". */
export function saverCaption(caption, now = Date.now()) {
  let c = String(caption || "").replace(/^\s*(salva(schermo)?|album)\s*/i, "");
  let cap = "";
  const dash = c.match(/^(.*?)\s+[-–]\s+(.*)$/);
  if (dash) { c = dash[1]; cap = dash[2].trim(); }
  let date = "";
  const today = romeDay(now);
  let mm;
  const m = c.match(/\b(\d{1,2})[\/.\-](\d{1,2})(?:[\/.\-](\d{2,4}))?\b/);
  if (m) {
    let y = m[3] ? +m[3] : +today.slice(0, 4);
    if (y < 100) y += 2000;
    date = `${y}-${String(+m[2]).padStart(2, "0")}-${String(+m[1]).padStart(2, "0")}`;
    if (!m[3] && date > today) date = `${y - 1}${date.slice(4)}`;
    c = c.replace(m[0], " ");
  } else if ((mm = c.match(/\b(\d{1,2})\s+(gennaio|febbraio|marzo|aprile|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre)(?:\s+(\d{4}))?\b/i))) {
    const mo = ["gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno", "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre"].indexOf(mm[2].toLowerCase()) + 1;
    let y = mm[3] ? +mm[3] : +today.slice(0, 4);
    date = `${y}-${String(mo).padStart(2, "0")}-${String(+mm[1]).padStart(2, "0")}`;
    if (!mm[3] && date > today) date = `${y - 1}${date.slice(4)}`;
    c = c.replace(mm[0], " ");
  } else if (/\bieri\b/i.test(c)) { date = romeDay(now - DAY); c = c.replace(/\bieri\b/i, " "); }
  else if (/\boggi\b/i.test(c)) { date = today; c = c.replace(/\boggi\b/i, " "); }
  c = c.replace(/\b(del|di|il|sabato|domenica|luned[iì]|marted[iì]|mercoled[iì]|gioved[iì]|venerd[iì])\s*$/i, "").replace(/\s+/g, " ").trim();
  return { album: c, date, cap };
}

/** Modifiche (TV/PC): active · keep · rename · del · delalbum · move · cap. */
export async function saverEdit(env, b, pre = "album") {
  const A = await saverAlbums(env, pre);
  let idx = await saverIndex(env, pre);
  const k = pre + "_albums";
  if (b.op === "active") {
    if (!(b.active === "all" || b.active === "recent" || A.albums[b.active])) return { ok: false, msg: "Album non trovato" };
    A.active = b.active;
  } else if (b.op === "keep" && A.albums[b.alb]) { A.albums[b.alb].keep = !!b.keep; A.albums[b.alb].warned = false; delete A.albums[b.alb].expAt; }
  else if (b.op === "rename" && A.albums[b.alb]) { if (b.name) A.albums[b.alb].name = String(b.name).slice(0, 40); if (/^\d{4}-\d\d-\d\d$/.test(b.date || "")) { A.albums[b.alb].date = b.date; A.albums[b.alb].warned = false; } }
  else if (b.op === "del" || b.op === "cap" || b.op === "move") {
    const p = idx.find((x) => x.id === b.id);
    if (!p) return { ok: false, msg: "Foto non trovata" };
    if (b.op === "del") { await env.KV.delete(pre + ":" + p.id).catch(() => {}); idx = idx.filter((x) => x !== p); }
    else if (b.op === "cap") p.cap = String(b.cap || "").slice(0, 100);
    else if (A.albums[b.alb]) p.alb = b.alb; else return { ok: false, msg: "Album non trovato" };
    await env.KV.put(pre + "_index", JSON.stringify(idx));
    return { ok: true, msg: "Fatto" };
  } else if (b.op === "delalbum" && A.albums[b.alb]) {
    const n = await dropAlbum(env, pre, b.alb);
    return { ok: true, msg: `Tolte ${n} foto` };
  } else return { ok: false, msg: "Operazione non valida" };
  await env.KV.put(k, JSON.stringify(A));
  return { ok: true, msg: "Fatto" };
}

/** Elimina l'album e le sue foto (libera spazio). */
async function dropAlbum(env, pre, alb) {
  const idx = await saverIndex(env, pre);
  const gone = idx.filter((p) => albOf(p) === alb);
  for (const p of gone) await env.KV.delete(pre + ":" + p.id).catch(() => {});
  await env.KV.put(pre + "_index", JSON.stringify(idx.filter((p) => albOf(p) !== alb)));
  const A = await saverAlbums(env, pre);
  if (alb !== "casa") delete A.albums[alb];
  if (A.active === alb) A.active = "all";
  await env.KV.put(pre + "_albums", JSON.stringify(A));
  return gone.length;
}

const fmt = (d) => (d ? new Date(d + "T12:00:00Z").toLocaleDateString("it-IT", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" }) : "");

/** Una volta al giorno (mattina): avvisi di scadenza, pulizia dopo 30 giorni (prima se serve spazio), controllo spazio. */
export async function saverTick(env, send) {
  const h = +new Date().toLocaleString("en-GB", { timeZone: "Europe/Rome", hour: "2-digit", hour12: false });
  const today = romeDay();
  if (h < 10 || (await env.KV.get("saver_tick")) === today) return;
  await env.KV.put("saver_tick", today, { expirationTtl: 3 * 86400 });
  const pre = "album";
  const A = await saverAlbums(env, pre);
  const idx = await saverIndex(env, pre);
  let changed = false;
  for (const [id, a] of Object.entries(A.albums)) {
    if (a.keep || id === "casa") continue;
    const exp = expiryOf(a), n = idx.filter((p) => albOf(p) === id).length;
    if (!n) continue;
    if (Date.now() >= exp) {
      const gone = await dropAlbum(env, pre, id);
      await send(env, `🧹 <b>Salvaschermo</b>: tolte le ${gone} foto dell'album <b>${a.name}</b> (${fmt(a.date)}), erano lì da più di ${KEEP_DAYS} giorni. Spazio liberato.`).catch(() => {});
      continue;
    }
    if (!a.warned && Date.now() >= exp - WARN_DAYS * DAY) {
      a.warned = true; changed = true;
      await send(env, `🧹 <b>Salvaschermo</b>: tra ${WARN_DAYS} giorni (il ${new Date(exp).toLocaleDateString("it-IT", { day: "numeric", month: "long", timeZone: "Europe/Rome" })}) tolgo le ${n} foto di <b>${a.name}</b>. Vuoi tenerle?`, { inline_keyboard: [[{ text: "📌 Tienilo", callback_data: "sk:" + id }, { text: "🗑 Togli ora", callback_data: "sd:" + id }]] }).catch(() => {});
    }
  }
  // 🏠 "Foto di casa" (foto senza album): ognuna resta 30 giorni dal caricamento, se l'album non è protetto
  if (!A.albums.casa.keep) {
    const all = await saverIndex(env, pre);
    const gone = all.filter((p) => albOf(p) === "casa" && p.at && p.at < Date.now() - KEEP_DAYS * DAY);
    if (gone.length) {
      for (const p of gone) await env.KV.delete(pre + ":" + p.id).catch(() => {});
      await env.KV.put(pre + "_index", JSON.stringify(all.filter((p) => !gone.includes(p))));
      await send(env, `🧹 <b>Salvaschermo</b>: tolte ${gone.length} foto di casa più vecchie di ${KEEP_DAYS} giorni.`).catch(() => {});
    }
  }
  // 📦 oltre il 60% dello spazio: l'album più vecchio non protetto scade prima, con 3 giorni di preavviso
  const live = await saverIndex(env, pre);
  if (live.length >= MAX * 0.6) {
    const old = Object.entries(A.albums).filter(([id, a]) => id !== "casa" && !a.keep && !a.expAt && live.some((p) => albOf(p) === id)).sort((x, y) => expiryOf(x[1]) - expiryOf(y[1]))[0];
    if (old && expiryOf(old[1]) > Date.now() + WARN_DAYS * DAY) {
      old[1].expAt = Date.now() + WARN_DAYS * DAY; old[1].warned = true; changed = true;
      const n = live.filter((p) => albOf(p) === old[0]).length;
      await send(env, `📦 <b>Salvaschermo: spazio oltre il 60%</b> (${live.length}/${MAX} foto): per tenere tutto veloce tolgo tra ${WARN_DAYS} giorni l'album più vecchio, <b>${old[1].name}</b> (${n} foto). Vuoi tenerlo?`, { inline_keyboard: [[{ text: "📌 Tienilo", callback_data: "sk:" + old[0] }, { text: "🗑 Togli ora", callback_data: "sd:" + old[0] }]] }).catch(() => {});
    }
  }
  if (changed) { const B = await saverAlbums(env, pre); for (const [id, a] of Object.entries(A.albums)) if (B.albums[id]) { if (a.warned) B.albums[id].warned = true; if (a.expAt) B.albums[id].expAt = a.expAt; } await env.KV.put(pre + "_albums", JSON.stringify(B)); }
  await photoSweep(env).catch(() => 0); // immagini rimaste fuori dagli elenchi: via
  // 📦 spazio: avviso al massimo una volta a settimana
  const lego = (await env.KV.get("lego_index", "json")) || {};
  const nl = (lego.builds || []).reduce((s, b) => s + ((b.photos || []).length), 0);
  const ns = (await saverIndex(env, pre)).length;
  if ((ns >= MAX * 0.85 || nl >= 130) && !(await env.KV.get("saver_full_warn"))) {
    await env.KV.put("saver_full_warn", "1", { expirationTtl: 7 * 86400 });
    await send(env, `📦 <b>Spazio foto</b>: salvaschermo ${ns}/${MAX}, LEGO ${nl}/150. Quando vuoi liberiamo qualcosa dal PC (Foto → Salvaschermo).`).catch(() => {});
  }
}

/** Pulsanti dell'avviso: 📌 Tienilo / 🗑 Togli ora. */
export async function saverButton(env, data) {
  const alb = data.slice(3);
  if (data.startsWith("sk:")) { const r = await saverEdit(env, { op: "keep", alb, keep: true }); return r.ok ? "📌 Fatto: questo album resta finché non lo togli tu." : "⚠️ " + r.msg; }
  const r = await saverEdit(env, { op: "delalbum", alb });
  return r.ok ? "🗑 " + r.msg + ": spazio liberato." : "⚠️ " + r.msg;
}

export async function saverImage(env, id, pre = "album") {
  const { value, metadata } = await env.KV.getWithMetadata(pre + ":" + String(id).replace(/[^a-z0-9]/g, ""), "arrayBuffer");
  if (!value) return new Response("non trovata", { status: 404 });
  return new Response(value, { headers: { "content-type": (metadata && metadata.type) || "image/jpeg", "cache-control": "private, max-age=2592000, immutable" } });
}
