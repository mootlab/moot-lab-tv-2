// 🧱 Costruzioni LEGO (TV e PC): una sezione per ogni costruzione fatta insieme, con le sue foto e il suo sfondo animato.
// Foto da Telegram con didascalia "lego <costruzione>" (es. "lego Star Wars", "lego Star Wars - finita!") o dal PC.
// Immagini in KV ("lego:<id>"), elenco e testi nel database ("lego_index"). Tutto privato: niente nel codice.

const MAX = 150;
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
const norm = (s) => String(s || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, "");
const bgFor = (name) => (/star|space|spazi|nav|razzo|astro|galass/i.test(name) ? "space" : "future");

export async function legoIndex(env) {
  const d = (await env.KV.get("lego_index", "json")) || {};
  if (!Array.isArray(d.builds)) {
    // vecchio formato (un solo album): diventa la prima costruzione
    d.builds = Array.isArray(d.photos) && d.photos.length ? [{ id: "b1", name: "Ritorno al futuro", sub: d.sub || "", bg: "future", cover: d.cover || null, photos: d.photos }] : [];
    delete d.photos; delete d.cover; delete d.sub;
  }
  { const seen = {}; d.builds = d.builds.filter((b) => { if (!b || !b.id) return false; if (seen[b.id]) { seen[b.id].photos = (seen[b.id].photos || []).concat(b.photos || []); return false; } seen[b.id] = b; return true; }); }
  if (!d.title) d.title = "Costruzioni LEGO";
  for (const b of d.builds) {
    b.photos = Array.isArray(b.photos) ? b.photos : [];
    if (b.cover && !b.photos.some((p) => p.id === b.cover)) b.cover = null;
    if (!b.cover && b.photos.length) b.cover = b.photos[0].id;
    if (!b.bg) b.bg = bgFor(b.name);
  }
  if (!d.builds.some((b) => b.id === d.cur)) d.cur = d.builds.length ? d.builds[d.builds.length - 1].id : null;
  return d;
}

const save = (env, d) => { d.at = Date.now(); return env.KV.put("lego_index", JSON.stringify(d)); };
const count = (d) => d.builds.reduce((n, b) => n + b.photos.length, 0);

function findBuild(d, name) {
  const n = norm(name);
  if (!n) return null;
  return d.builds.find((b) => norm(b.name) === n) || d.builds.find((b) => n.length >= 4 && (norm(b.name).includes(n) || n.includes(norm(b.name)))) || null;
}

/** Aggiunge una foto (ArrayBuffer) alla costruzione "build" (creata se non c'è; vuota = l'ultima usata). */
export async function legoAdd(env, buf, type, build, cap, cover) {
  if (!buf || buf.byteLength < 1000) return { ok: false, msg: "Foto non valida" };
  if (buf.byteLength > 8 * 1024 * 1024) return { ok: false, msg: "Foto troppo grande (max 8 MB)" };
  const d = await legoIndex(env);
  if (count(d) >= MAX) return { ok: false, msg: "Album pieno (" + MAX + " foto): togline qualcuna dal PC" };
  let b = findBuild(d, build) || (!String(build || "").trim() ? d.builds.find((x) => x.id === d.cur) : null);
  let created = false;
  if (!b) {
    const name = String(build || "").trim().slice(0, 40) || "Nuova costruzione";
    b = { id: "n" + (norm(name) || newId()), name, sub: "", bg: bgFor(name), cover: null, photos: [] }; // id fisso dal nome: niente doppioni se arrivano più foto insieme
    d.builds.push(b);
    created = true;
    await save(env, d);
  }
  const id = newId();
  await env.KV.put("lego:" + id, buf, { metadata: { type: type || "image/jpeg" } });
  const entry = { id, at: Date.now(), cap: String(cap || "").slice(0, 120) };
  if (env.DB) {
    // aggiunta atomica: più foto mandate insieme non si cancellano a vicenda
    const i = (await legoIndex(env)).builds.findIndex((x) => x.id === b.id);
    const path = "$.builds[" + i + "]";
    const r0 = await env.DB.prepare(`UPDATE kv SET v = json_set(json_insert(v, '${path}.photos[#]', json(?)), '$.cur', ?, '$.at', ?${cover ? `, '${path}.cover', ?` : ""}) WHERE k = 'lego_index' AND json_extract(v, '${path}.id') = ?`)
      .bind(...[JSON.stringify(entry), b.id, Date.now()].concat(cover ? [id] : []), b.id).run();
    if (!(r0 && r0.meta && r0.meta.changes)) { const d2 = await legoIndex(env); const b2 = d2.builds.find((x) => x.id === b.id); if (b2) { b2.photos.push(entry); if (cover) b2.cover = id; d2.cur = b2.id; await save(env, d2); } }
  } else {
    b.photos.push(entry);
    if (cover) b.cover = id;
    d.cur = b.id;
    await save(env, d);
  }
  const now = (await legoIndex(env)).builds.find((x) => x.id === b.id) || b;
  return { ok: true, id, build: now.name, created, cover: now.cover === id, count: now.photos.length };
}

/** Pulizia: immagini rimaste fuori dall'elenco (più vecchie di 2 ore) per LEGO e salvaschermo. */
export async function photoSweep(env) {
  const lego = await legoIndex(env);
  const keepL = new Set(lego.builds.flatMap((b) => b.photos.map((p) => p.id)));
  const alb = (await env.KV.get("album_index", "json")) || [];
  const keepA = new Set(alb.map((p) => p.id));
  let n = 0;
  for (const [pre, keep] of [["lego:", keepL], ["album:", keepA]]) {
    let cursor;
    do {
      const r = await env.KV.list({ prefix: pre, cursor });
      for (const k of r.keys) {
        const id = k.name.slice(pre.length);
        const t = parseInt(id.slice(0, 8), 36);
        if (!keep.has(id) && t && Date.now() - t > 2 * 3600000) { await env.KV.delete(k.name).catch(() => {}); n++; }
      }
      cursor = r.list_complete ? null : r.cursor;
    } while (cursor);
  }
  return n;
}

/**
 * Dal PC: { op: "del"|"cover"|"cap"|"up", id, cap } sulle foto ·
 * { op: "text", build, name, sub } · { op: "delbuild", build } · { op: "move", id, build } · { op: "bg", build, bg }
 */
export async function legoEdit(env, x) {
  const d = await legoIndex(env);
  const owner = d.builds.find((b) => b.photos.some((p) => p.id === x.id));
  const b = d.builds.find((y) => y.id === x.build);
  const i = owner ? owner.photos.findIndex((p) => p.id === x.id) : -1;
  if (x.op === "del" && owner) { owner.photos.splice(i, 1); await env.KV.delete("lego:" + x.id).catch(() => {}); if (owner.cover === x.id) owner.cover = null; }
  else if (x.op === "cover" && owner) owner.cover = x.id;
  else if (x.op === "cap" && owner) owner.photos[i].cap = String(x.cap || "").slice(0, 120);
  else if (x.op === "up" && owner && i > 0) owner.photos.splice(i - 1, 0, owner.photos.splice(i, 1)[0]);
  else if (x.op === "move" && owner && b && b !== owner) { const [p] = owner.photos.splice(i, 1); b.photos.push(p); if (owner.cover === x.id) owner.cover = null; }
  else if (x.op === "text" && b) { b.name = String(x.name || b.name).slice(0, 40); b.sub = String(x.sub || "").slice(0, 120); }
  else if (x.op === "bg" && b && /^(future|space)$/.test(x.bg)) b.bg = x.bg;
  else if (x.op === "delbuild" && b) {
    for (const p of b.photos) await env.KV.delete("lego:" + p.id).catch(() => {});
    d.builds = d.builds.filter((y) => y !== b);
  } else return { ok: false, msg: "Operazione non valida" };
  await save(env, d);
  return { ok: true, msg: "Fatto" };
}

/** Didascalia Telegram → { build, cap, cover }. "lego Star Wars - la navicella finita" · "lego copertina Star Wars". */
export function legoCaption(caption) {
  let c = String(caption || "").replace(/^\s*lego\s*/i, "");
  const cover = /\b(copertina|sfondo)\b/i.test(c);
  c = c.replace(/\b(copertina|sfondo)\b/ig, " ").replace(/\s+/g, " ").trim();
  const m = c.match(/^(.*?)\s*[-–:|]\s+(.*)$/) || c.match(/^(.*?)\s*[:|]\s*(.*)$/);
  return m ? { build: m[1].trim(), cap: m[2].trim(), cover } : { build: c, cap: "", cover };
}

export async function legoImage(env, id) {
  const { value, metadata } = await env.KV.getWithMetadata("lego:" + String(id).replace(/[^a-z0-9]/g, ""), "arrayBuffer");
  if (!value) return new Response("non trovata", { status: 404 });
  return new Response(value, { headers: { "content-type": (metadata && metadata.type) || "image/jpeg", "cache-control": "private, max-age=2592000, immutable" } });
}
