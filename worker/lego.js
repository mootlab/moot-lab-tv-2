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
    b = { id: newId(), name, sub: "", bg: bgFor(name), cover: null, photos: [] };
    d.builds.push(b);
    created = true;
  }
  const id = newId();
  await env.KV.put("lego:" + id, buf, { metadata: { type: type || "image/jpeg" } });
  b.photos.push({ id, at: Date.now(), cap: String(cap || "").slice(0, 120) });
  if (cover || !b.cover) b.cover = id;
  d.cur = b.id;
  await save(env, d);
  return { ok: true, id, build: b.name, created, cover: b.cover === id, count: b.photos.length };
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
