// MOOT News per iPhone (stile Column): pagina dell'app, lettore pulito degli articoli,
// notifiche push dell'app (Web Push con chiavi VAPID) e avvisi/comandi del bot Telegram.
import APP_HTML from "./app.html";
import { botCommand, botCallback, botMedia, BOT_COMMANDS, BOT_COMMANDS_VER, BOT_HOOK_VER, BOT_MENU, KEYS, KEYBOARD, gymText } from "./bot.js";

const ORIGIN = "https://mootlab-tv.mootlab.workers.dev";
const UA = { "user-agent": "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1", "accept-language": "it-IT,it;q=0.9", accept: "text/html,application/xhtml+xml,*/*" };

const ent = (s) => String(s || "").replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1").replace(/&amp;/g, "&").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#39;|&#039;|&apos;|&#x27;/g, "'").replace(/&#(\d+);/g, (_, n) => String.fromCharCode(+n)).replace(/&#x([0-9a-f]+);/gi, (_, n) => String.fromCharCode(parseInt(n, 16))).replace(/&nbsp;/g, " ").replace(/&rsquo;|&lsquo;/g, "'").replace(/&rdquo;|&ldquo;|&laquo;|&raquo;/g, '"').replace(/&hellip;/g, "…").replace(/&egrave;/g, "è").replace(/&eacute;/g, "é").replace(/&agrave;/g, "à").replace(/&ograve;/g, "ò").replace(/&ugrave;/g, "ù").replace(/&igrave;/g, "ì");
const clean = (s) => ent(String(s || "").replace(/<[^>]+>/g, " ")).replace(/\s+/g, " ").trim();
const hash = (t) => { let h = 5381; for (let i = 0; i < t.length; i++) h = ((h << 5) + h + t.charCodeAt(i)) | 0; return (h >>> 0).toString(36); };
const b64u = (buf) => btoa(String.fromCharCode(...new Uint8Array(buf))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const unb64u = (s) => Uint8Array.from(atob(String(s).replace(/-/g, "+").replace(/_/g, "/") + "===".slice((String(s).length + 3) % 4)), (c) => c.charCodeAt(0));

// ------------------------------------------------------------------ pagina dell'app

export function appPage(key) {
  return APP_HTML.replace("__KEY__", JSON.stringify(String(key)).slice(1, -1));
}

export function swScript() {
  return `const K=new URL(location).searchParams.get("k")||"";
self.addEventListener("install",e=>self.skipWaiting());
self.addEventListener("activate",e=>e.waitUntil(clients.claim()));
self.addEventListener("push",e=>{let d={};try{d=e.data.json()}catch(x){d={title:"MOOT News",body:e.data?e.data.text():""}}
e.waitUntil(self.registration.showNotification(d.title||"MOOT News",{body:d.body||"",icon:"/app/icon.png",badge:"/app/icon.png",tag:d.tag||undefined,data:{url:d.url||""}}))});
self.addEventListener("notificationclick",e=>{e.notification.close();const u=(e.notification.data||{}).url||"";
const target="/app?key="+encodeURIComponent(K)+(u?"#read="+encodeURIComponent(u):"");
e.waitUntil(clients.matchAll({type:"window",includeUncontrolled:true}).then(cs=>{for(const c of cs){c.postMessage({open:u});return c.focus()}return clients.openWindow(target)}))});`;
}

// ------------------------------------------------------------------ lettore pulito

const BAD = /cookie|consent|gdpr|banner|newsletter|related|correlat|comment|share|social|footer|header|menu|navbar|sidebar|widget|advert|adv-|-adv|\bads?\b|promo|abbon|paywall|breadcrumb|tags?-|author-box|subscribe|popup|modal|leggi-anche|leggianche|potrebbe|outbrain|taboola|recommend|sponsor/i;
const GOOD = /article|content|post|entry|story|testo|corpo|body|text|news-txt|detail/i;
const SKIP_TXT = /^(leggi anche|leggi pure|potrebbe interessarti|riproduzione riservata|©|tutti i diritti|iscriviti|abbonati|clicca qui|segui .* su|condividi|pubblicità|accetta|cookie)/i;

/** Scarica un articolo e lo restituisce pulito: titolo, foto, testo a paragrafi. Cache 12 ore. */
export async function readArticle(env, link) {
  const ck = "read:" + hash(link);
  const c = await env.KV.get(ck, "json");
  if (c) return c;
  const r = await fetch(link, { headers: UA, redirect: "follow", signal: AbortSignal.timeout(9000) });
  if (!r.ok) throw new Error("HTTP " + r.status);
  const base = r.url;
  const abs = (u) => { try { return u ? new URL(u, base).toString() : ""; } catch (e) { return ""; } };
  const meta = {}, blocks = [], imgs = [], ld = [];
  const stack = [];
  let cur = null;
  const flush = () => {
    if (!cur) return;
    const t = clean(cur.text);
    if (t) blocks.push({ t: cur.tag, x: t, bad: cur.bad, good: cur.good });
    cur = null;
  };
  const container = {
    element(el) {
      const sig = (el.getAttribute("class") || "") + " " + (el.getAttribute("id") || "") + " " + (el.getAttribute("role") || "");
      const tag = el.tagName;
      const node = {
        bad: /^(nav|aside|footer|form|header)$/.test(tag) || BAD.test(sig),
        good: tag === "article" || tag === "main" || el.getAttribute("itemprop") === "articleBody" || GOOD.test(sig),
      };
      stack.push(node);
      try { el.onEndTag(() => { const i = stack.lastIndexOf(node); if (i >= 0) stack.splice(i, 1); }); } catch (e) { stack.pop(); }
    },
  };
  const para = (tag) => ({
    element(el) {
      flush();
      const sig = (el.getAttribute("class") || "") + " " + (el.getAttribute("id") || "");
      cur = { tag, text: "", bad: stack.some((s) => s.bad) || BAD.test(sig), good: stack.some((s) => s.good) };
      try { el.onEndTag(() => flush()); } catch (e) {}
    },
    text(t) { if (cur) cur.text += t.text; },
  });
  let ldBuf = "";
  const rw = new HTMLRewriter()
    .on("meta", { element(el) {
      const p = (el.getAttribute("property") || el.getAttribute("name") || "").toLowerCase();
      const v = el.getAttribute("content") || "";
      if (["og:title", "og:image", "og:site_name", "og:description", "article:published_time", "author", "twitter:image", "description"].includes(p) && !meta[p]) meta[p] = v;
    } })
    .on("title", { text(t) { meta.title = (meta.title || "") + t.text; } })
    .on('script[type="application/ld+json"]', { element() { ldBuf = ""; }, text(t) { ldBuf += t.text; if (t.lastInTextNode) { ld.push(ldBuf); ldBuf = ""; } } })
    .on("div,section,article,main,aside,nav,footer,form,header", container)
    .on("p", para("p")).on("h2", para("h")).on("h3", para("h")).on("blockquote", para("q"))
    .on("img", { element(el) {
      if (!stack.some((s) => s.good) || stack.some((s) => s.bad)) return;
      const src = el.getAttribute("data-src") || el.getAttribute("data-lazy-src") || el.getAttribute("data-original") || (el.getAttribute("srcset") || "").split(",").pop().trim().split(" ")[0] || el.getAttribute("src");
      const w = parseInt(el.getAttribute("width") || "999", 10);
      if (src && !/^data:/.test(src) && w >= 200 && !/logo|icon|avatar|sprite|pixel|banner/i.test(src)) { flush(); blocks.push({ t: "img", x: abs(src), good: true }); imgs.push(abs(src)); }
    } });
  await rw.transform(new Response(await r.text())).text();
  flush();
  // 1) testo completo dai dati strutturati (molti giornali lo mettono qui)
  let ldBody = "", ldAuthor = "", ldDate = "";
  for (const s of ld) {
    try {
      const walk = (o) => {
        if (!o || typeof o !== "object") return;
        if (Array.isArray(o)) return o.forEach(walk);
        if (typeof o.articleBody === "string" && o.articleBody.length > ldBody.length) ldBody = o.articleBody;
        if (!ldAuthor && o.author) ldAuthor = Array.isArray(o.author) ? (o.author[0]?.name || "") : (o.author.name || (typeof o.author === "string" ? o.author : ""));
        if (!ldDate && o.datePublished) ldDate = o.datePublished;
        if (o["@graph"]) walk(o["@graph"]);
      };
      walk(JSON.parse(s));
    } catch (e) {}
  }
  let out = [];
  const okText = (b) => b.x.length >= (b.t === "h" ? 8 : 40) && !SKIP_TXT.test(b.x);
  const good = blocks.filter((b) => b.good && !b.bad && (b.t === "img" || okText(b)));
  const goodLen = good.filter((b) => b.t !== "img").reduce((t, b) => t + b.x.length, 0);
  if (goodLen >= 500) out = good;
  else {
    const any = blocks.filter((b) => !b.bad && b.t !== "img" && okText(b));
    const anyLen = any.reduce((t, b) => t + b.x.length, 0);
    out = anyLen > goodLen ? any : good;
  }
  const textLen = out.filter((b) => b.t !== "img").reduce((t, b) => t + b.x.length, 0);
  if (ldBody.length > Math.max(600, textLen * 1.2)) {
    const paras = clean(ldBody.replace(/\r/g, "").replace(/\n{1,}/g, " ")).split(" ").map((x) => x.trim()).filter(Boolean);
    const split = paras.length > 1 ? paras : clean(ldBody).match(/[^.!?]+[.!?]+["»”]?\s*/g)?.reduce((acc, s, i) => { if (i % 3 === 0) acc.push(s); else acc[acc.length - 1] += s; return acc; }, []) || [clean(ldBody)];
    out = split.map((x) => ({ t: "p", x: x.trim() }));
  }
  // niente doppioni e niente foto ripetute (la copertina va in alto)
  const cover = abs(meta["og:image"] || meta["twitter:image"] || imgs[0] || "");
  const seen = new Set([cover]);
  out = out.filter((b) => { const k = b.t === "img" ? b.x : b.x.slice(0, 80); if (seen.has(k)) return false; seen.add(k); return true; }).slice(0, 80).map(({ t, x }) => ({ t, x }));
  const words = out.filter((b) => b.t !== "img").reduce((t, b) => t + b.x.split(/\s+/).length, 0);
  const res = {
    link: base, title: clean(meta["og:title"] || meta.title || ""), site: clean(meta["og:site_name"] || new URL(base).hostname.replace(/^www\./, "")),
    image: cover, author: clean(meta.author || ldAuthor), time: Date.parse(meta["article:published_time"] || ldDate) || 0,
    description: clean(meta["og:description"] || meta.description || ""),
    blocks: out, words, minutes: Math.max(1, Math.round(words / 220)), short: words < 120,
  };
  await env.KV.put(ck, JSON.stringify(res), { expirationTtl: 12 * 3600 });
  return res;
}

// ------------------------------------------------------------------ notifiche push (Web Push + VAPID)

async function vapid(env) {
  let v = await env.KV.get("vapid", "json");
  if (v) return v;
  const kp = await crypto.subtle.generateKey({ name: "ECDSA", namedCurve: "P-256" }, true, ["sign", "verify"]);
  v = { pub: b64u(await crypto.subtle.exportKey("raw", kp.publicKey)), jwk: await crypto.subtle.exportKey("jwk", kp.privateKey) };
  await env.KV.put("vapid", JSON.stringify(v));
  return v;
}

export async function pushPublicKey(env) { return (await vapid(env)).pub; }

export async function pushSubscribe(env, sub) {
  if (!sub || !sub.endpoint || !sub.keys || !sub.keys.p256dh || !sub.keys.auth) throw new Error("iscrizione non valida");
  const list = ((await env.KV.get("push_subs", "json")) || []).filter((s) => s.endpoint !== sub.endpoint);
  list.push({ endpoint: sub.endpoint, keys: sub.keys, at: Date.now() });
  await env.KV.put("push_subs", JSON.stringify(list.slice(-10)));
  return list.length;
}

async function hkdf(salt, ikm, info, len) {
  const k = await crypto.subtle.importKey("raw", ikm, "HKDF", false, ["deriveBits"]);
  return new Uint8Array(await crypto.subtle.deriveBits({ name: "HKDF", hash: "SHA-256", salt, info }, k, len * 8));
}
const cat = (...a) => { const n = a.reduce((t, x) => t + x.length, 0), o = new Uint8Array(n); let i = 0; for (const x of a) { o.set(x, i); i += x.length; } return o; };
const te = new TextEncoder();

async function sendPush(env, sub, payload) {
  const v = await vapid(env);
  // cifratura del messaggio (RFC 8291, aes128gcm)
  const uaPub = unb64u(sub.keys.p256dh), auth = unb64u(sub.keys.auth);
  const eph = await crypto.subtle.generateKey({ name: "ECDH", namedCurve: "P-256" }, true, ["deriveBits"]);
  const asPub = new Uint8Array(await crypto.subtle.exportKey("raw", eph.publicKey));
  const uaKey = await crypto.subtle.importKey("raw", uaPub, { name: "ECDH", namedCurve: "P-256" }, false, []);
  const shared = new Uint8Array(await crypto.subtle.deriveBits({ name: "ECDH", public: uaKey }, eph.privateKey, 256));
  const ikm = await hkdf(auth, shared, cat(te.encode("WebPush: info\0"), uaPub, asPub), 32);
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const cek = await hkdf(salt, ikm, te.encode("Content-Encoding: aes128gcm\0"), 16);
  const nonce = await hkdf(salt, ikm, te.encode("Content-Encoding: nonce\0"), 12);
  const key = await crypto.subtle.importKey("raw", cek, "AES-GCM", false, ["encrypt"]);
  const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv: nonce }, key, cat(te.encode(JSON.stringify(payload)), new Uint8Array([2]))));
  const body = cat(salt, new Uint8Array([0, 0, 16, 0]), new Uint8Array([65]), asPub, ct);
  // firma VAPID (JWT ES256)
  const aud = new URL(sub.endpoint).origin;
  const head = b64u(te.encode(JSON.stringify({ typ: "JWT", alg: "ES256" })));
  const claims = b64u(te.encode(JSON.stringify({ aud, exp: Math.floor(Date.now() / 1000) + 12 * 3600, sub: "mailto:info@thesingletracks.com" })));
  const priv = await crypto.subtle.importKey("jwk", v.jwk, { name: "ECDSA", namedCurve: "P-256" }, false, ["sign"]);
  const sig = b64u(await crypto.subtle.sign({ name: "ECDSA", hash: "SHA-256" }, priv, te.encode(head + "." + claims)));
  const r = await fetch(sub.endpoint, { method: "POST", body, headers: { "content-encoding": "aes128gcm", "content-type": "application/octet-stream", ttl: "86400", urgency: "high", authorization: `vapid t=${head}.${claims}.${sig}, k=${v.pub}` } });
  return r.status;
}

async function pushAll(env, payload) {
  const list = (await env.KV.get("push_subs", "json")) || [];
  if (!list.length) return 0;
  const keep = [];
  let ok = 0;
  for (const s of list) {
    try {
      const st = await sendPush(env, s, payload);
      if (st === 404 || st === 410) continue; // iscrizione scaduta
      if (st < 300) ok++;
      keep.push(s);
    } catch (e) { keep.push(s); }
  }
  if (keep.length !== list.length) await env.KV.put("push_subs", JSON.stringify(keep));
  return ok;
}

export async function pushTest(env) { return pushAll(env, { title: "🔔 MOOT News", body: "Le notifiche funzionano!", tag: "test" }); }

// ------------------------------------------------------------------ Telegram

/** Chat di Cri: dal secret TELEGRAM_CHAT_ID oppure collegata dall'app con /start <codice>. */
export async function tgChat(env) { return env.TELEGRAM_CHAT_ID || (await env.KV.get("tg_chat")) || ""; }
async function pairCode(env) {
  const d = new Uint8Array(await crypto.subtle.digest("SHA-256", te.encode(String(env.APP_KEY || "").trim() + ":tgpair")));
  return String(((d[0] << 16) | (d[1] << 8) | d[2]) % 1000000).padStart(6, "0");
}
/** Per l'app: il bot è configurato? è collegato? link per collegarlo con un tocco. */
export async function tgInfo(env) {
  if (!env.TELEGRAM_BOT_TOKEN) return { configured: false };
  let user = await env.KV.get("tg_user");
  if (!user) {
    const r = await fetch(`https://api.telegram.org/bot${env.TELEGRAM_BOT_TOKEN}/getMe`).then((x) => x.json()).catch(() => ({}));
    user = r.result && r.result.username;
    if (user) await env.KV.put("tg_user", user);
  }
  return { configured: true, linked: !!(await tgChat(env)), bot: user || "", link: user ? `https://t.me/${user}?start=${await pairCode(env)}` : "" };
}

// ---------- fascia oraria: messaggi solo dalle 7 alle 22 ----------
// Di notte i messaggi automatici non urgenti finiscono in coda e arrivano tutti insieme alle 7:05 ("🌙 Stanotte").
// Passano subito solo i veri urgenti (terremoti e alluvioni a Verona o a Villa Basilica) con tgUrgent.
const romeHour = () => +new Date().toLocaleString("en-GB", { timeZone: "Europe/Rome", hour: "2-digit", hour12: false }) % 24;
export const quietNow = () => { const x = romeHour(); return x < 7 || x >= 22; };
async function queueNight(env, chat, text) {
  if (!chat) return;
  const k = "tg_night:" + chat, q = (await env.KV.get(k, "json")) || [];
  q.push(String(text).slice(0, 1200));
  await env.KV.put(k, JSON.stringify(q.slice(-12)), { expirationTtl: 36 * 3600 });
}
/** Tastiera fissa del bot nuova (es. il tasto 👥 Ospiti): la rimando una volta a Cri quando cambia. */
export async function tgKeyboardRefresh(env) {
  const V = "5";
  if ((await env.KV.get("tg_kb_ver")) === V) return;
  if (quietNow()) return;
  await env.KV.put("tg_kb_ver", V);
  await tg(env, "🆕 <b>Nuovi tasti qui sotto</b>\n🏋️ <b>Allenamento</b>: scrivi o tocca quello che hai fatto in palestra o di cardio, lo unisco al Garmin.\n🧍 <b>Il mio corpo</b>: muscoli stanchi, da allenare e dolori.", false, undefined, KEYBOARD);
}
export async function tgSend(env, text) { if (quietNow()) return queueNight(env, await tgChat(env), text); return tg(env, text); }
/** Messaggio a Giulia (se ha collegato il bot), con la stessa fascia oraria. */
export async function tgGiulia(env, text) { const c = await env.KV.get("tg_chat_g"); if (!c) return; if (quietNow()) return queueNight(env, c, text); return tg(env, text, false, c); }
/** Urgente: parte anche di notte. */
export async function tgUrgent(env, text) { return tg(env, text); }
export async function tgUrgentGiulia(env, text) { const c = await env.KV.get("tg_chat_g"); if (c) return tg(env, text, false, c); }
/** Alle 7:05 manda in un solo messaggio quello che è arrivato di notte. */
export async function nightDigest(env) {
  const now = new Date(), hh = romeHour(), mm = +now.toLocaleString("en-GB", { timeZone: "Europe/Rome", minute: "2-digit" });
  if (hh !== 7 || mm < 5) return;
  for (const chat of [await tgChat(env), await env.KV.get("tg_chat_g")]) {
    if (!chat) continue;
    const k = "tg_night:" + chat, q = await env.KV.get(k, "json");
    if (!q || !q.length) continue;
    await env.KV.delete(k);
    await tg(env, "🌙 <b>Stanotte</b> (" + q.length + (q.length === 1 ? " avviso" : " avvisi") + ")\n\n" + q.join("\n\n— — —\n\n"), false, chat);
  }
}

/** Messaggio con bottoni (es. 🔓 Sblocca PIN): arriva anche di notte, è una cosa di sicurezza. */
export async function tgButtons(env, text, markup) { return tg(env, text, false, undefined, markup); }

async function tg(env, text, preview = false, chat, markup) {
  chat = chat || await tgChat(env);
  if (!env.TELEGRAM_BOT_TOKEN || !chat) return;
  await fetch(`https://api.telegram.org/bot${env.TELEGRAM_BOT_TOKEN}/sendMessage`, {
    method: "POST", headers: { "content-type": "application/json" },
    body: JSON.stringify({ chat_id: chat, text: String(text).slice(0, 4000), parse_mode: "HTML", disable_web_page_preview: !preview, ...(markup ? { reply_markup: markup } : {}) }),
  }).catch(() => {});
}
const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));

/** Un avviso: Telegram + notifica dell'app, una volta sola per chiave. */
async function alert(env, key, tgText, push, ttlH = 72) {
  const k = "sent:" + key;
  if (await env.KV.get(k)) return false;
  await env.KV.put(k, "1", { expirationTtl: ttlH * 3600 });
  if (quietNow()) { if (!/^hl:/.test(key)) await queueNight(env, await tgChat(env), tgText); } // gol dell'Hellas dopo le 22: inutili la mattina dopo
  else await tg(env, tgText, !!push.url);
  await pushAll(env, push).catch(() => {});
  return true;
}

async function hookPath(env) {
  const d = await crypto.subtle.digest("SHA-256", te.encode(String(env.APP_KEY || "").trim() + ":tg"));
  return "/tg/" + b64u(d).slice(0, 24);
}

/** Collega il bot alla pagina del Worker (una volta) e aggiorna il menu dei comandi quando cambia. */
export async function ensureWebhook(env) {
  if (!env.TELEGRAM_BOT_TOKEN) return;
  const path = await hookPath(env);
  if ((await env.KV.get("tg_hook")) !== path + "|" + BOT_HOOK_VER) {
    const r = await fetch(`https://api.telegram.org/bot${env.TELEGRAM_BOT_TOKEN}/setWebhook`, {
      method: "POST", headers: { "content-type": "application/json" },
      body: JSON.stringify({ url: ORIGIN + path, allowed_updates: ["message", "callback_query"], secret_token: await hookSecret(env), drop_pending_updates: false }),
    });
    if (!r.ok) return;
    await env.KV.put("tg_hook", path + "|" + BOT_HOOK_VER);
  }
  if ((await env.KV.get("tg_cmds")) === BOT_COMMANDS_VER) return;
  const r = await fetch(`https://api.telegram.org/bot${env.TELEGRAM_BOT_TOKEN}/setMyCommands`, {
    method: "POST", headers: { "content-type": "application/json" },
    body: JSON.stringify({ commands: BOT_MENU }),
  }).catch(() => null);
  if (r && r.ok) await env.KV.put("tg_cmds", BOT_COMMANDS_VER);
}

async function hookSecret(env) {
  const d = await crypto.subtle.digest("SHA-256", te.encode(String(env.APP_KEY || "").trim() + ":tgsecret"));
  return b64u(d).replace(/[^A-Za-z0-9_-]/g, "").slice(0, 48);
}
/** La richiesta arriva davvero da Telegram: indirizzo segreto + token segreto nell'header (impostato con setWebhook). */
export async function isHook(env, pathname, secret) {
  if (!pathname.startsWith("/tg/") || pathname !== await hookPath(env)) return false;
  return secret === await hookSecret(env);
}

export async function telegramUpdate(env, upd, deps = {}) {
  const send = (e, t, mk) => tg(e, t, false, undefined, mk);
  if (upd && upd.callback_query) {
    const cq = upd.callback_query;
    if (!cq.message || String(cq.message.chat.id) !== String(await tgChat(env))) return;
    try { await botCallback(env, cq, send, deps); } catch (e) { await tg(env, "😕 " + h(String(e.message || e)).slice(0, 200)); }
    return;
  }
  const m = upd && upd.message;
  if (!m || !m.chat) return;
  // collegamento dall'app: /start <codice> (il codice lo conosce solo chi ha la chiave dell'app)
  const txt = String(m.text || "").trim();
  if (/^\/start/.test(txt) && !env.TELEGRAM_CHAT_ID && !(await env.KV.get("tg_chat"))) {
    // collegamento possibile una volta sola; dopo 10 codici sbagliati si blocca
    const fails = +(await env.KV.get("tg_fail")) || 0;
    if (fails >= 10 || txt.split(/\s+/)[1] !== await pairCode(env)) { await env.KV.put("tg_fail", String(fails + 1)); return; }
    await env.KV.put("tg_chat", String(m.chat.id));
    await env.KV.delete("tg_fail").catch(() => {});
    await tg(env, "✅ Collegato! Ti avviso qui solo per le cose urgenti: sito offline o meno sicuro, terremoti forti vicino a Verona, allerte meteo gravi, grandine sulle zone di casa. Più il punto della giornata alle 6:30.\nScrivi /aiuto per tutti i comandi (turni di Giulia compresi).", false, String(m.chat.id));
    return;
  }
  // Giulia: si collega con il link che Cri genera con /giulia (codice monouso, 48 ore)
  const gcode = await env.KV.get("tg_gcode");
  if (/^\/start\s+g/.test(txt) && gcode && txt.split(/\s+/)[1] === "g" + gcode) {
    await env.KV.put("tg_chat_g", String(m.chat.id));
    await env.KV.delete("tg_gcode");
    await tg(env, "💜 Ciao Giulia! Da domani alle <b>7:10</b> ti arriva il buongiorno: meteo e allerte, pollini, il tuo turno, il menù di Edo, strade chiuse verso il lavoro, farmacia di turno e le cose del giorno.\nScrivi <b>buongiorno</b> quando vuoi rivederlo, <b>stop</b> per sospenderlo.", false, String(m.chat.id));
    await tg(env, "✅ Giulia ha collegato il bot: da domani riceve il suo buongiorno alle 7:10.");
    return;
  }
  if (String(m.chat.id) === String(await env.KV.get("tg_chat_g"))) {
    const t2 = txt.toLowerCase().replace(/^\//, "");
    if (/^stop/.test(t2)) { await env.KV.put("brief_g_off", "1"); await tg(env, "Ok, buongiorno sospeso. Scrivi <b>via</b> per riattivarlo.", false, String(m.chat.id)); return; }
    if (/^(via|start)/.test(t2)) { await env.KV.delete("brief_g_off"); await tg(env, "💜 Buongiorno riattivato: alle 7:10.", false, String(m.chat.id)); return; }
    // diario di Giulia: "cena 20:30", "reflusso" / "niente reflusso" (riferito alla notte appena passata)
    const dm = t2.match(/cena\s*(?:alle\s*)?(\d{1,2})(?:[:.,](\d{2}))?/);
    const rf = /reflusso|bruciore|acidit/.test(t2) ? !/(niente|nessun|no|senza)\s+(reflusso|bruciore|acidit)/.test(t2) : null;
    if (dm || rf != null) {
      const D = (await env.KV.get("diary_g", "json")) || {};
      const now = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
      const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
      const dinnerDay = iso(new Date(now.getTime() + 864e5)); // la cena di stasera pesa sulla notte che finisce domani mattina
      const nightDay = now.getHours() < 14 ? iso(now) : iso(new Date(now.getTime() + 864e5));
      if (dm) D[dinnerDay] = { ...(D[dinnerDay] || {}), dinner: String(dm[1]).padStart(2, "0") + ":" + (dm[2] || "00") };
      if (rf != null) D[nightDay] = { ...(D[nightDay] || {}), reflux: rf };
      const keys = Object.keys(D).sort().slice(-90), D2 = {}; for (const k of keys) D2[k] = D[k];
      await env.KV.put("diary_g", JSON.stringify(D2));
      await tg(env, (dm ? `🍽 Segnato: cena alle <b>${D[dinnerDay].dinner}</b>. ` : "") + (rf === true ? "🫖 Segnato: notte con reflusso. Mi dispiace 💜 Tra qualche giorno ti dico cosa sembra aiutarti." : rf === false ? "🌙 Segnato: notte senza reflusso. Bene!" : "") + "\n<i>Lo trovi nella tua pagina salute.</i>", false, String(m.chat.id));
      return;
    }
    if (deps.giulia) { const b = await deps.giulia(); if (b) await tg(env, b, false, String(m.chat.id)); }
    return;
  }
  if (String(m.chat.id) !== String(await tgChat(env))) return; // risponde solo a Cri
  if (m.photo || m.voice || m.audio || m.location || (m.document && /^image\//.test(m.document.mime_type || ""))) {
    try { await botMedia(env, m, send, deps); } catch (e) { await tg(env, "😕 " + h(String(e.message || e)).slice(0, 200)); }
    return;
  }
  let raw = String(m.text || "").trim();
  if (KEYS[raw]) raw = "/" + KEYS[raw]; // tasti della tastiera fissa
  let cmd = raw.split(/\s+/)[0].replace(/@.*$/, "").toLowerCase();
  const arg = raw.split(/\s+/).slice(1).join(" ").toLowerCase();
  // anche senza barra: "turno domani 7-14", "treni", "oggi"
  if (!cmd.startsWith("/") && BOT_COMMANDS.some((c) => c.command === cmd)) cmd = "/" + cmd;
  try { if (await gymText(env, raw, send)) return; } catch (e) { await tg(env, "😕 " + h(String(e.message || e)).slice(0, 200)); return; }
  try {
    if (await botCommand(env, cmd.slice(1), raw, send, deps)) return;
  } catch (e) { await tg(env, "😕 Qualcosa non va: " + h(String(e.message || e)).slice(0, 200)); return; }
  if (cmd === "/notizie") {
    const topic = arg ? ["Mondo", "Verona", "Sport", "Tech", "Cucina", "Trail & run", "Hellas", "Italia", "Montagna"].find((t) => t.toLowerCase().startsWith(arg)) : null;
    const src = topic ? ((await env.KV.get("news:" + topic, "json")) || {}).items || [] : ((await env.KV.get("news:Mobile", "json")) || {}).items || [];
    const it = src.slice(0, 8);
    await tg(env, `📰 <b>${h(topic || "Le tue notizie")}</b>\n\n` + (it.map((i) => `• <a href="${h(i.link)}">${h(i.title)}</a> <i>${h(i.source)}</i>`).join("\n") || "Nessuna notizia ora"));
  } else if (cmd === "/hellas") {
    const live = await hellasMatch(env).catch(() => null);
    const news = (((await env.KV.get("news:Hellas", "json")) || {}).items || []).slice(0, 5);
    await tg(env, `💛💙 <b>Hellas</b>\n${live ? live.line + "\n" : ""}\n` + news.map((i) => `• <a href="${h(i.link)}">${h(i.title)}</a>`).join("\n"));
  } else if (cmd === "/sito") {
    const st = (await env.KV.get("state", "json")) || {};
    const s = st.site || {}, a = st.analytics || {};
    const top = (a.topToday || []).slice(0, 3).map((x) => `• ${h(x.title)} (${x.views})`).join("\n");
    await tg(env, `🌲 <b>The Singletracks</b>\n${s.up === false ? "🔴 OFFLINE" : "🟢 Online"}${s.ms ? " · " + s.ms + " ms" : ""}${s.uptime24h ? " · uptime 24h " + s.uptime24h + "%" : ""}\n👀 In questo momento: <b>${a.realtime ?? "–"}</b>\n📅 Oggi: ${a.today?.users ?? "–"} utenti · ${a.today?.views ?? "–"} visualizzazioni\n📆 30 giorni: ${a.d30?.users ?? "–"} utenti${a.d30?.prevUsers ? " (prima " + a.d30.prevUsers + ")" : ""}\n${top ? "\n🔥 Più letti oggi\n" + top : ""}`);
  } else if (cmd === "/meteo") {
    const w = await (await fetch("https://api.open-meteo.com/v1/forecast?latitude=45.43&longitude=11.04&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_gusts_10m_max&timezone=Europe%2FRome&forecast_days=2")).json();
    const d = w.daily || {};
    const line = (i, n) => `${n}: ${Math.round(d.temperature_2m_min[i])}° / ${Math.round(d.temperature_2m_max[i])}°, pioggia ${d.precipitation_probability_max[i]}%, raffiche ${Math.round(d.wind_gusts_10m_max[i])} km/h`;
    await tg(env, `🌤 <b>Meteo Verona</b>\n${line(0, "Oggi")}\n${line(1, "Domani")}`);
  } else {
    if (!raw.startsWith("/") && raw.length > 3 && await botCommand(env, "ai", raw, send, deps)) return;
    await botCommand(env, "aiuto", raw, send, deps);
  }
}

// ------------------------------------------------------------------ avvisi automatici

const IMPORTANT = /ultim'ora|ultima ora|breaking|allerta (rossa|arancione)|terremoto|esplosion|attentat|evacua|crollo|sciopero generale|stato di emergenza|dimission|morto .*(papa|presidente)|guerra/i;
const HELLAS_HOT = /ufficiale|esonerat|nuovo allenatore|acquist|cession|infortun|squalific|rinnov/i;
const AOUI_HOT = /aoui|borgo trento|azienda ospedaliera|contratto|ccnl|sciopero|aumenti|arretrati/i;

/** Dal cron ogni 5 minuti: notizie importanti, Hellas (mercato/infortuni), lavoro, sito che decolla. */
export async function newsAlerts(env, state) {
  const first = !(await env.KV.get("alerts_seeded"));
  const cand = [];
  const pick = async (topic, re, hours, icon) => {
    const its = ((await env.KV.get("news:" + topic, "json")) || {}).items || [];
    for (const i of its) if (i.time && Date.now() - i.time < hours * 3600000 && re.test(i.title)) cand.push({ ...i, icon, topic });
  };
  // 9/12/2026: Cri non vuole avvisi di notizie (mondo, Italia, Hellas…): solo urgenze (vedi urgent.js).
  // Le notizie restano sulla TV e a richiesta col bot (/notizie, /hellas).
  if (await env.KV.get("news_alerts_on")) {
    await pick("Italia", IMPORTANT, 2, "🚨");
    await pick("Mondo", IMPORTANT, 2, "🌍");
    await pick("Verona", IMPORTANT, 3, "📍");
    await pick("Hellas", HELLAS_HOT, 4, "💛💙");
    await pick("Lavoro AOUI", AOUI_HOT, 8, "🏥");
  }
  let sent = 0;
  for (const i of cand) {
    const key = "n:" + hash(i.title.toLowerCase().replace(/[^a-z0-9]/g, "").slice(0, 60));
    if (first) { await env.KV.put("sent:" + key, "1", { expirationTtl: 72 * 3600 }); continue; }
    if (sent >= 3) break; // mai più di 3 avvisi di notizie ogni 5 minuti
    if (await alert(env, key, `${i.icon} <b>${h(i.title)}</b>\n<i>${h(i.source)}</i>\n${h(i.link)}`, { title: `${i.icon} ${i.topic}`, body: i.title, url: i.link, tag: key })) sent++;
  }
  if (first) await env.KV.put("alerts_seeded", "1");
  // Calendario: compleanni ed eventi, il giorno prima e il giorno stesso (dalle 8 di mattina)
  const rome = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  if (rome.getHours() >= 8) {
    const cal = (await env.KV.get("calendar", "json")) || {};
    const ymd = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    const fedi = new Set((await env.KV.get("fedi", "json")) || []);
    for (const [off, word] of [[0, "Oggi"], [1, "Domani"], [7, "Tra una settimana"]]) {
      const d = new Date(rome); d.setDate(d.getDate() + off);
      const k = ymd(d), md = k.slice(5);
      for (const b of cal.birthdays || []) if (b.md === md) {
        const age = b.year ? ` (${d.getFullYear() - b.year} anni)` : "";
        if (off === 7 && !(b.kind === "anniversary" && fedi.has(md))) continue; // una settimana prima: solo il nostro anniversario
        if (b.kind === "anniversary") { await alert(env, "an:" + k + ":" + b.name + ":" + off, `💍 <b>${word}</b> è l'anniversario di matrimonio di <b>${h(b.name)}</b>${age}`, { title: "💍 Anniversario", body: `${word}: ${b.name}${age}`, tag: "an" + k }, 48); continue; }
        await alert(env, "bd:" + k + ":" + b.name + ":" + off, `🎂 <b>${word}</b> è il compleanno di <b>${h(b.name)}</b>${age}`, { title: "🎂 Compleanno", body: `${word}: ${b.name}${age}`, tag: "bd" + k }, 48);
      }
      for (const e of cal.events || []) if (off < 7 && e.tg !== false && e.date === k) {
        await alert(env, "ev:" + k + ":" + hash(e.title) + ":" + off, `📌 <b>${word}</b>${e.time ? " alle " + h(e.time) : ""}: ${h(e.title)}`, { title: "📌 Promemoria", body: `${word}${e.time ? " alle " + e.time : ""}: ${e.title}`, tag: "ev" + k }, 48);
      }
    }
  }
  // The Singletracks: articolo che decolla e picco di visitatori
  const a = (state && state.analytics) || {};
  const day = new Date().toISOString().slice(0, 10);
  if (!(await env.KV.get("site_stats_alerts_on"))) return; // articolo che decolla / picco visite: si accendono e si spengono con questa chiave (accesi il 1/1/2027)
  for (const x of a.topToday || []) {
    if (x.views >= 150) await alert(env, "top:" + day + ":" + hash(x.path), `🚀 <b>Grande, questo articolo sta decollando!</b>\n${h(x.title)}\n${x.views} visualizzazioni oggi\nhttps://thesingletracks.com${h(x.path)}`, { title: "🚀 The Singletracks", body: `${x.title}: ${x.views} visualizzazioni oggi`, url: "https://thesingletracks.com" + x.path }, 30);
  }
  if (typeof a.realtime === "number" && a.realtime >= 25) {
    await alert(env, "rt:" + day + ":" + Math.floor(new Date().getUTCHours() / 3), `📈 <b>Picco di visite</b> su The Singletracks: ${a.realtime} persone in questo momento`, { title: "📈 The Singletracks", body: `${a.realtime} persone sul sito in questo momento` }, 6);
  }
}

/** Partita del Verona di oggi (Serie A, Serie B, Coppa Italia) da ESPN. */
async function hellasMatch(env) {
  const now = new Date(Date.now() + 3600000); // ora italiana (circa)
  const d = now.toISOString().slice(0, 10).replace(/-/g, "");
  for (const lg of ["ita.1", "ita.2", "ita.coppa_italia"]) {
    const r = await fetch(`https://site.api.espn.com/apis/site/v2/sports/soccer/${lg}/scoreboard?dates=${d}`, { cf: { cacheTtl: 20 } });
    if (!r.ok) continue;
    const j = await r.json();
    for (const e of j.events || []) {
      const comp = e.competitions?.[0];
      const cs = comp?.competitors || [];
      if (!cs.some((c) => /verona/i.test(c.team?.displayName || ""))) continue;
      const home = cs.find((c) => c.homeAway === "home") || cs[0], away = cs.find((c) => c.homeAway === "away") || cs[1];
      const st = e.status?.type || {};
      const nm = (c) => (c.team?.shortDisplayName || c.team?.displayName || "").replace("Hellas ", "");
      const score = `${nm(home)} ${home.score ?? 0}–${away.score ?? 0} ${nm(away)}`;
      const time = new Date(e.date).toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit", timeZone: "Europe/Rome" });
      return { id: e.id, state: st.state, clock: st.shortDetail || "", score, home: +home.score || 0, away: +away.score || 0, start: Date.parse(e.date),
        line: st.state === "pre" ? `⏰ Oggi alle ${time}: ${nm(home)}–${nm(away)}` : st.state === "in" ? `🔴 ${score} (${st.shortDetail || "in corso"})` : `🏁 ${score}` };
    }
  }
  return null;
}

/** Dal cron ogni minuto: gol, inizio e fine della partita del Verona. */
export async function hellasLive(env) {
  if (!(await env.KV.get("hellas_alerts_on"))) return; // spenti: per il calcio Cri usa OneFootball
  const m = await hellasMatch(env).catch(() => null);
  if (!m) return;
  const k = "hl:" + m.id;
  const prev = (await env.KV.get(k, "json")) || { state: "pre", home: 0, away: 0, soon: false };
  const ups = [];
  if (m.state === "pre" && !prev.soon && m.start - Date.now() < 65 * 60000 && m.start > Date.now()) { ups.push(["soon", `⏰ <b>Tra un'ora</b>: ${h(m.line.replace(/^⏰ /, ""))}`, "Tra un'ora si gioca"]); prev.soon = true; }
  if (m.state === "in" && prev.state === "pre") ups.push(["start", `▶️ <b>Iniziata</b>: ${h(m.score)}`, "Partita iniziata"]);
  if ((m.home !== prev.home || m.away !== prev.away) && m.state !== "pre") ups.push(["g" + m.home + "-" + m.away, `⚽ <b>GOL!</b> ${h(m.score)} ${h(m.clock)}`, "⚽ GOL! " + m.score]);
  if (m.state === "post" && prev.state !== "post") ups.push(["end", `🏁 <b>Finale</b>: ${h(m.score)}`, "Finale: " + m.score]);
  for (const [key, text, body] of ups) await alert(env, "hl:" + m.id + ":" + key, text, { title: "💛💙 Hellas Verona", body: body.includes(m.score) ? body : body + " · " + m.score, tag: "hellas" }, 48);
  await env.KV.put(k, JSON.stringify({ state: m.state, home: m.home, away: m.away, soon: prev.soon }), { expirationTtl: 2 * 86400 });
}
