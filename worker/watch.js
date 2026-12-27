// 📌 Da seguire: notizie importanti su argomenti scelti da Cri (elenco SOLO nel database: "news_watch").
// Solo i fatti grossi (crisi, cassa integrazione, chiusure, licenziamenti, vendite…), mai il resto.
// Finiscono nel buongiorno, al massimo 2 alla volta, e ognuna una volta sola.

const HOT = /cassa integrazione|\bcig\b|chiusur|chiude|chiuder|crisi|licenzi|esuber|sciopero|stabiliment|ristruttur|vendut|vendita|cede |cessione|acquisi|acquista|fallim|concordato|delocalizz|tagli|posti di lavoro|sindacat|mobilità|fusione|nuovo proprietario|dazi|perdite|bilancio in rosso/i;
const decode = (s) => String(s || "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#39;|&apos;/g, "'").replace(/&lt;/g, "<").replace(/&gt;/g, ">").trim();
const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
const hash = (s) => { let x = 0; for (const c of s) x = (x * 31 + c.charCodeAt(0)) | 0; return (x >>> 0).toString(36); };

async function search(q) {
  const r = await fetch("https://news.google.com/rss/search?q=" + encodeURIComponent(q + " when:3d") + "&hl=it&gl=IT&ceid=IT:it", { headers: { "user-agent": "Mozilla/5.0 MootLab" }, cf: { cacheTtl: 1800 } });
  if (!r.ok) return [];
  const xml = await r.text(), out = [];
  for (const m of xml.matchAll(/<item[\s>][\s\S]*?<\/item>/gi)) {
    const it = m[0], tag = (t) => decode((it.match(new RegExp(`<${t}[^>]*>([\\s\\S]*?)</${t}>`, "i")) || [])[1]);
    const title = tag("title"), time = Date.parse(tag("pubDate"));
    out.push({ title: title.replace(/\s+-\s+[^-]+$/, ""), source: tag("source") || (title.match(/-\s+([^-]+)$/) || [])[1] || "", link: tag("link"), time });
  }
  return out;
}

/** Righe per il buongiorno (e segna come già dette). */
export async function watchLines(env, max = 2) {
  const W = (await env.KV.get("news_watch", "json")) || [];
  const lines = [];
  for (const w of Array.isArray(W) ? W : []) {
    if (!w || !w.q || lines.length >= max) continue;
    const re = w.hot ? new RegExp(w.hot, "i") : HOT;
    const name = new RegExp(String(w.match || w.q).replace(/[.*+?^${}()|[\]\\]/g, "\\$&"), "i");
    let items = [];
    try { items = await search(w.q); } catch (e) { items = []; }
    for (const i of items.filter((x) => x.time && Date.now() - x.time < 3 * 86400000 && name.test(x.title) && re.test(x.title)).sort((a, b) => b.time - a.time)) {
      const k = "watch_sent:" + hash(i.title.toLowerCase().replace(/[^a-z0-9]/g, "").slice(0, 70));
      if (await env.KV.get(k)) continue;
      await env.KV.put(k, "1", { expirationTtl: 45 * 86400 });
      lines.push(`${w.icon || "📌"} <b>${h(i.title)}</b>${i.source ? ` <i>(${h(i.source)})</i>` : ""}${i.link ? `\n<a href="${h(i.link)}">leggi</a>` : ""}`);
      if (lines.length >= max) break;
    }
  }
  return lines;
}
