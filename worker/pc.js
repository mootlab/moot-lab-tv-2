// Pannello di controllo per il PC: /pc
// Accesso: codice a 6 cifre mandato sul Telegram di Cri (valido 5 minuti, 5 tentativi), poi cookie di sessione
// HttpOnly/Secure/SameSite=Strict per 90 giorni. Nessuna chiave nell'indirizzo.
// I dati sono gli stessi della TV: il pannello chiama le stesse API del Worker, quindi è sempre sincronizzato.

import PC_HTML from "./pc.html";
import { romeParts } from "./city.js";
import { commuteLines, romeMs } from "./bot.js";

const SESSION_DAYS = 90;
const te = new TextEncoder();
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
const sha = async (s) => hex(await crypto.subtle.digest("SHA-256", te.encode(s)));
const json = (o, status = 200, extra = {}) => new Response(JSON.stringify(o), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...extra } });
const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));

// API del Worker che il pannello può leggere (solo lettura, con la chiave aggiunta qui dentro)
const READ = { state: "/api/state", city: "/api/city", trains: "/api/trains", calendar: "/api/calendar", data: "/api/data", air: "/api/air", hotflights: "/api/hotflights", news: "/api/news", pharmacies: "/api/pharmacies", sitehealth: "/api/sitehealth", visits: "/api/visits", status: "/api/status" };

function cookie(req, name) {
  const m = (req.headers.get("cookie") || "").match(new RegExp("(?:^|;\\s*)" + name + "=([^;]+)"));
  return m ? m[1] : "";
}

async function session(req, env) {
  const tok = cookie(req, "pc");
  if (!tok || tok.length < 40) return null;
  const s = await env.KV.get("pcsess:" + (await sha(tok)), "json");
  if (!s) return null;
  const gen = +(await env.KV.get("pc_gen")) || 0;
  return s.gen === gen ? s : null;
}

function where(req) {
  const cf = req.cf || {};
  const ua = req.headers.get("user-agent") || "";
  const br = /Edg\//.test(ua) ? "Edge" : /Chrome\//.test(ua) ? "Chrome" : /Firefox\//.test(ua) ? "Firefox" : /Safari\//.test(ua) ? "Safari" : "browser";
  const os = /Windows/.test(ua) ? "Windows" : /Mac OS/.test(ua) ? "Mac" : /Android/.test(ua) ? "Android" : /iPhone|iPad/.test(ua) ? "iPhone" : /Linux/.test(ua) ? "Linux" : "";
  return `${br}${os ? " su " + os : ""}${cf.city ? " · " + cf.city : ""}${cf.country ? " (" + cf.country + ")" : ""}`;
}

/** Codice usa-e-getta: 6 cifre da crypto.getRandomValues. */
function code6() {
  const a = new Uint32Array(1);
  crypto.getRandomValues(a);
  return String(a[0] % 1000000).padStart(6, "0");
}

export async function pcHandle(req, env, ctx, inner, send) {
  const url = new URL(req.url);
  const p = url.pathname;
  const ip = req.headers.get("cf-connecting-ip") || "";
  const badKey = "pcbad:" + ip + ":" + Math.floor(Date.now() / 3600000);

  if (p === "/pc" || p === "/pc/") return new Response(PC_HTML, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "content-security-policy": "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https:; connect-src 'self' https://api.open-meteo.com; frame-ancestors 'none'; base-uri 'none'; form-action 'self'" } });
  if (p === "/pc/manifest.webmanifest") return new Response(JSON.stringify({ name: "MOOT LAB · Verona Panel", short_name: "MOOT Panel", start_url: "/pc", display: "standalone", background_color: "#0b0f14", theme_color: "#0b0f14", icons: [{ src: "/pc/icon.svg", sizes: "any", type: "image/svg+xml" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/icon.svg") return new Response(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="14" fill="#0b0f14"/><path d="M14 46V18l18 16 18-16v28" fill="none" stroke="#7cc4ff" stroke-width="6" stroke-linejoin="round" stroke-linecap="round"/></svg>`, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });

  // tutte le altre chiamate: solo dal pannello stesso (header personalizzato → niente richieste da altri siti)
  if (req.method !== "GET" && req.headers.get("x-pc") !== "1") return json({ error: "richiesta non valida" }, 403);
  if ((+(await env.KV.get(badKey)) || 0) >= 15) return json({ error: "Troppi tentativi, riprova tra un'ora" }, 429);

  // ---- accesso
  if (p === "/pc/login/code" && req.method === "POST") {
    const last = +(await env.KV.get("pccode_last")) || 0;
    if (Date.now() - last < 45000) return json({ ok: true, wait: true });
    const code = code6();
    await env.KV.put("pccode", JSON.stringify({ h: await sha(code + ":" + env.APP_KEY), exp: Date.now() + 5 * 60000, tries: 0 }), { expirationTtl: 600 });
    await env.KV.put("pccode_last", String(Date.now()), { expirationTtl: 120 });
    await send(env, `🖥 <b>Codice per il pannello PC: ${code}</b>\nVale 5 minuti. Richiesto da: ${h(where(req))}\n\nSe non sei stato tu, non fare niente: senza questo codice non entra nessuno.`);
    return json({ ok: true });
  }
  if (p === "/pc/login" && req.method === "POST") {
    const b = await req.json().catch(() => ({}));
    const c = await env.KV.get("pccode", "json");
    const code = String(b.code || "").replace(/\D/g, "");
    if (!c || Date.now() > c.exp || c.tries >= 5) { await env.KV.delete("pccode").catch(() => {}); return json({ error: "Codice scaduto: chiedine uno nuovo" }, 401); }
    if ((await sha(code + ":" + env.APP_KEY)) !== c.h) {
      c.tries++;
      await env.KV.put("pccode", JSON.stringify(c), { expirationTtl: 600 });
      await env.KV.put(badKey, String((+(await env.KV.get(badKey)) || 0) + 1), { expirationTtl: 3700 });
      return json({ error: `Codice sbagliato (${5 - c.tries} tentativi rimasti)` }, 401);
    }
    await env.KV.delete("pccode");
    const raw = new Uint8Array(32); crypto.getRandomValues(raw);
    const tok = hex(raw);
    const gen = +(await env.KV.get("pc_gen")) || 0;
    const name = String(b.name || "").slice(0, 40);
    await env.KV.put("pcsess:" + (await sha(tok)), JSON.stringify({ at: Date.now(), gen, where: where(req), name }), { expirationTtl: SESSION_DAYS * 86400 });
    await send(env, `🖥 <b>Nuovo accesso al pannello PC</b>\n${h(where(req))}${name ? " · " + h(name) : ""}\n\nNon sei stato tu? Scrivi /escipc e butto fuori tutti i PC.`);
    return json({ ok: true }, 200, { "set-cookie": `pc=${tok}; Path=/pc; Max-Age=${SESSION_DAYS * 86400}; HttpOnly; Secure; SameSite=Strict` });
  }
  if (p === "/pc/logout" && req.method === "POST") {
    const tok = cookie(req, "pc");
    if (tok) await env.KV.delete("pcsess:" + (await sha(tok))).catch(() => {});
    return json({ ok: true }, 200, { "set-cookie": "pc=; Path=/pc; Max-Age=0; HttpOnly; Secure; SameSite=Strict" });
  }

  const s = await session(req, env);
  if (p === "/pc/me") return json({ ok: !!s, where: s && s.where });
  if (!s) return json({ error: "non autorizzato" }, 401);
  if (req.method === "GET" && req.headers.get("x-pc") !== "1") return json({ error: "richiesta non valida" }, 403);

  // ---- lettura: stesse API della TV
  const m = p.match(/^\/pc\/api\/([a-z]+)$/);
  if (m && READ[m[1]] && req.method === "GET") {
    const r = new Request(url.origin + READ[m[1]] + url.search, { headers: { "X-App-Key": env.APP_KEY } });
    const res = await inner(r);
    return new Response(res.body, { status: res.status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" } });
  }
  // calendario (turni, eventi, compleanni): stessa API della pagina del telefono
  if (p === "/pc/api/cal" && req.method === "POST") {
    const body = await req.text();
    const r = new Request(url.origin + "/impostazioni/calendario/api?key=" + encodeURIComponent(env.APP_KEY), { method: "POST", headers: { "X-App-Key": env.APP_KEY, "content-type": "application/json" }, body });
    const res = await inner(r);
    return new Response(res.body, { status: res.status, headers: { "content-type": "application/json; charset=utf-8" } });
  }
  // tragitto: quando uscire (stesse stime della TV e del bot)
  if (p === "/pc/api/work") {
    const c = await env.KV.get("commute", "json");
    const rp = romeParts();
    let iso = rp.iso;
    for (let i = 0; i < 10; i++) { const x = new Date(Date.parse(rp.iso + "T12:00:00Z") + i * 86400000).toISOString().slice(0, 10); const cl = commuteLines(c, x); if (cl.work && (i > 0 || rp.hh * 60 + rp.mm < 9 * 60)) { iso = x; break; } }
    const cl = commuteLines(c, iso);
    return json({ day: iso, from: c && c.from, start: c && c.start, end: c && c.end, lines: cl.lines, work: cl.work });
  }
  // lista della spesa (la stessa del bot)
  if (p === "/pc/api/spesa") {
    const l = (await env.KV.get("spesa", "json")) || [];
    if (req.method === "POST") {
      const b = await req.json().catch(() => ({}));
      if (b.add) for (const t of String(b.add).split(/\s*[,;\n]\s*/).map((x) => x.trim()).filter(Boolean)) if (!l.some((x) => x.t.toLowerCase() === t.toLowerCase())) l.push({ id: (Date.now() + l.length).toString(36), t: t.slice(0, 40) });
      if (b.del) { const i = l.findIndex((x) => x.id === b.del); if (i >= 0) l.splice(i, 1); }
      if (b.clear) l.length = 0;
      await env.KV.put("spesa", JSON.stringify(l.slice(0, 60)));
    }
    return json({ items: l });
  }
  // promemoria (gli stessi del bot: arrivano su Telegram all'ora giusta)
  if (p === "/pc/api/promemoria") {
    let l = (await env.KV.get("reminders", "json")) || [];
    if (req.method === "POST") {
      const b = await req.json().catch(() => ({}));
      if (b.del) l = l.filter((x) => x.id !== b.del);
      const mm = String(b.when || "").match(/^(\d{4}-\d{2}-\d{2})T(\d{2}):(\d{2})/);
      if (mm && String(b.text || "").trim()) {
        const at = romeMs(mm[1], +mm[2], +mm[3]);
        if (at > Date.now() - 60000 && l.length < 50) l.push({ id: Date.now().toString(36), at, text: String(b.text).trim().slice(0, 200) });
      }
      l.sort((a, b) => a.at - b.at);
      await env.KV.put("reminders", JSON.stringify(l));
    }
    return json({ items: l });
  }
  return json({ error: "non trovato" }, 404);
}

/** Dal bot: /escipc butta fuori tutti i PC collegati. */
export async function pcLogoutAll(env) {
  const g = (+(await env.KV.get("pc_gen")) || 0) + 1;
  await env.KV.put("pc_gen", String(g));
  return g;
}
