// 🧱 Costruzioni LEGO (TV e PC): una sezione scenografica per le costruzioni fatte insieme.
// Foto da Telegram (didascalia che inizia con "lego"; "lego copertina …" = sfondo a tutto schermo) o dal PC.
// Immagini in KV ("lego:<id>"), elenco e testi nel database ("lego_index"). Tutto privato: niente nel codice.

const MAX = 120;
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);

export async function legoIndex(env) {
  const d = (await env.KV.get("lego_index", "json")) || {};
  d.photos = Array.isArray(d.photos) ? d.photos : [];
  if (!d.title) d.title = "Costruzioni LEGO";
  if (d.cover && !d.photos.some((p) => p.id === d.cover)) d.cover = null;
  if (!d.cover && d.photos.length) d.cover = d.photos[0].id;
  return d;
}

/** Aggiunge una foto (ArrayBuffer). cap = testo libero; cover = diventa lo sfondo. */
export async function legoAdd(env, buf, type, cap, cover) {
  if (!buf || buf.byteLength < 1000) return { ok: false, msg: "Foto non valida" };
  if (buf.byteLength > 8 * 1024 * 1024) return { ok: false, msg: "Foto troppo grande (max 8 MB)" };
  const d = await legoIndex(env);
  if (d.photos.length >= MAX) return { ok: false, msg: "Album pieno (" + MAX + " foto): togline qualcuna dal PC" };
  const id = newId();
  await env.KV.put("lego:" + id, buf, { metadata: { type: type || "image/jpeg" } });
  d.photos.push({ id, at: Date.now(), cap: String(cap || "").slice(0, 120) });
  if (cover || !d.cover) d.cover = id;
  d.at = Date.now();
  await env.KV.put("lego_index", JSON.stringify(d));
  return { ok: true, id, cover: d.cover === id, count: d.photos.length };
}

/** Dal PC: { op: "del", id } · { op: "cover", id } · { op: "cap", id, cap } · { op: "text", title, sub } · { op: "up", id } */
export async function legoEdit(env, b) {
  const d = await legoIndex(env);
  const i = d.photos.findIndex((p) => p.id === b.id);
  if (b.op === "del" && i >= 0) { d.photos.splice(i, 1); await env.KV.delete("lego:" + b.id).catch(() => {}); if (d.cover === b.id) d.cover = d.photos[0] ? d.photos[0].id : null; }
  else if (b.op === "cover" && i >= 0) d.cover = b.id;
  else if (b.op === "cap" && i >= 0) d.photos[i].cap = String(b.cap || "").slice(0, 120);
  else if (b.op === "up" && i > 0) d.photos.splice(i - 1, 0, d.photos.splice(i, 1)[0]);
  else if (b.op === "text") { d.title = String(b.title || "Costruzioni LEGO").slice(0, 40); d.sub = String(b.sub || "").slice(0, 120); }
  else return { ok: false, msg: "Operazione non valida" };
  d.at = Date.now();
  await env.KV.put("lego_index", JSON.stringify(d));
  return { ok: true, msg: "Fatto" };
}

export async function legoImage(env, id) {
  const { value, metadata } = await env.KV.getWithMetadata("lego:" + String(id).replace(/[^a-z0-9]/g, ""), "arrayBuffer");
  if (!value) return new Response("non trovata", { status: 404 });
  return new Response(value, { headers: { "content-type": (metadata && metadata.type) || "image/jpeg", "cache-control": "private, max-age=2592000, immutable" } });
}
