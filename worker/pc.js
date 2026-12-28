import { deadlinesApi, racesEdit, sportDocEdit, foodEdit, vehicleDeadline } from "./edits.js";
import { hailNow } from "./hail.js";
import { careerApi, careerEdit } from "./career.js";
import { backupApi, restoreApi, autoListApi, autoFetchApi } from "./backup.js";
import { actsApi } from "./acts.js";
import { dispatchNow } from "./guard.js";
import { airLive } from "./air.js";
import { vehiclesApi } from "./vehicles.js";
import { myShifts } from "./myshifts.js";
import { healthApi } from "./health.js";
import { casaNuovaApi, tripsApi, scoresApi } from "./extra.js";
import { studioApi } from "./studio.js";
import { igStatus } from "./reminders.js";
import { trainApi } from "./training.js";
import { statusApi } from "./guard.js";
import { gearApi, speedApi, wifiApi, fairsApi, racesApi, homesApi, raceDetail } from "./extra2.js";
import { getSchool, schoolSummary } from "./school.js";
// Pannello di controllo per il PC: /pc
// Accesso: codice a 6 cifre mandato sul Telegram di Cri (valido 5 minuti, 5 tentativi), poi cookie di sessione
// HttpOnly/Secure/SameSite=Strict per 90 giorni. Nessuna chiave nell'indirizzo.
// I dati sono gli stessi della TV: il pannello chiama le stesse API del Worker, quindi è sempre sincronizzato.

import PC_HTML from "./pc.html";
// versione del pannello: se cambia, il pannello aperto si ricarica da solo
const PC_VER = (() => { let h = 0; for (let i = 0; i < PC_HTML.length; i += 7) h = (h * 31 + PC_HTML.charCodeAt(i)) | 0; return (h >>> 0).toString(36) + PC_HTML.length.toString(36); })();
import { romeParts } from "./city.js";
import { commuteLines, romeMs } from "./bot.js";
import { alboApi } from "./aovr.js";
import { fuelApi, fuelEdit } from "./fuel.js";
import { tvShowsApi, tvShowsEdit } from "./tvshows.js";
import { upcomingApi, upcomingEdit } from "./upcoming.js";
import { pokemonApi, pokemonEdit } from "./kids.js";
import { workStudyApi, workStudyEdit } from "./workstudy.js";
import { trailsApi, trailsEdit } from "./trails.js";
import { cardsApi } from "./cards.js";
import { legoIndex, legoAdd, legoEdit, legoImage } from "./lego.js";
import { saverList, saverAdd, saverEdit, saverImage, saverIndex } from "./saver.js";
import { coachApi } from "./coach.js";
import { planApi, planEdit } from "./plan.js";
import { relaxApi, relaxEdit } from "./relax.js";
import { coachHub, compareEdit, careHub, runsApi, runApi } from "./study.js";
import { bodyApi, gymEdit } from "./body.js";
import { sportMeteoApi } from "./sportmeteo.js";
import { athleteApi, athleteEdit } from "./athlete.js";
import { salaryApi, salaryEdit } from "./salary.js";
import { pinCheck, guestGet, guestSet } from "./privacy.js";
import { bustaApi, ferieApi } from "./busta.js";

const SESSION_DAYS = 90;
const te = new TextEncoder();
const hex = (buf) => [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
const sha = async (s) => hex(await crypto.subtle.digest("SHA-256", te.encode(s)));
const json = (o, status = 200, extra = {}) => new Response(JSON.stringify(o), { status, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store", ...extra } });
const h = (s) => String(s || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));

// API del Worker che il pannello può leggere (solo lettura, con la chiave aggiunta qui dentro)
const READ = { state: "/api/state", city: "/api/city", trains: "/api/trains", calendar: "/api/calendar", data: "/api/data", air: "/api/air", hotflights: "/api/hotflights", news: "/api/news", pharmacies: "/api/pharmacies", sitehealth: "/api/sitehealth", visits: "/api/visits", status: "/api/status",
  traffic: "/api/traffic", sports: "/api/sports", markets: "/api/markets", down: "/api/down", editorial: "/api/editorial", gaming: "/api/gaming", steam: "/api/steam", energy: "/api/energy", utmb: "/api/utmb", tornado: "/api/tornado", csservers: "/api/csservers", kitchen: "/api/kitchen", pizze: "/api/pizze", wine: "/api/wine", epg: "/api/epg" };

// ---- Hellas (ESPN, come la TV): classifica, risultati, prossime partite
async function espn(url, ttl) {
  const r = await fetch(url, { cf: { cacheTtl: ttl, cacheEverything: true }, headers: { "user-agent": "Mozilla/5.0 MootLab" } });
  return r.ok ? r.json() : null;
}
function ev(e, teamId) {
  const comp = (e.competitions || [])[0] || {};
  const st = (e.status || comp.status || {}).type || {};
  const cs = (comp.competitors || []).map((c) => ({ id: (c.team || {}).id, name: (c.team || {}).shortDisplayName || (c.team || {}).displayName || "", logo: ((c.team || {}).logos || [])[0]?.href || (c.team || {}).logo || "", home: c.homeAway === "home", score: typeof c.score === "object" ? (c.score || {}).displayValue : c.score, winner: c.winner }));
  const home = cs.find((c) => c.home) || cs[0] || {}, away = cs.find((c) => !c.home) || cs[1] || {};
  const us = cs.find((c) => String(c.id) === String(teamId));
  return { id: e.id, date: Date.parse(e.date), state: st.state || "pre", detail: st.shortDetail || "", home, away, venue: (comp.venue || {}).fullName || "", res: us && st.state === "post" ? (us.winner ? "V" : (cs.find((c) => c !== us) || {}).winner ? "P" : "N") : "" };
}
async function hellas(env) {
  const c = await env.KV.get("pc_hellas", "json");
  // partita in corso o vicina: si rilegge ogni minuto (altrimenti ogni 5)
  const hotM = c && (c.next || []).some((m) => m.state === "in" || (m.date && Date.now() >= m.date - 15 * 60000 && Date.now() <= m.date + 3 * 3600000));
  if (c && Date.now() - c.at < (hotM ? 60000 : 5 * 60000)) return c;
  const errs = [];
  for (const lg of ["ita.2", "ita.1"]) {
    let st = null;
    for (const host of ["site.api.espn.com", "site.web.api.espn.com"]) {
      const sj = await espn(`https://${host}/apis/v2/sports/soccer/${lg}/standings?lang=it&region=it`, 300).catch((e) => { errs.push(host + " " + e); return null; });
      st = sj && (sj.standings || ((sj.children || [])[0] || {}).standings);
      if (st && st.entries) break;
      errs.push(`${lg} ${host}: ${sj ? "senza classifica" : "nessuna risposta"}`);
    }
    if (!st || !st.entries) continue;
    const table = st.entries.map((e) => { const o = { id: e.team.id, name: e.team.shortDisplayName || e.team.displayName, logo: (e.team.logos || [])[0]?.href || "", note: (e.note || {}).description || "", color: (e.note || {}).color || "" }; for (const x of e.stats || []) o[x.name] = Math.round(x.value || 0); return o; }).sort((a, b) => (a.rank || 99) - (b.rank || 99) || b.points - a.points);
    const us = table.find((t) => /verona/i.test(t.name));
    if (!us) continue;
    const [res, fix] = await Promise.all([espn(`https://site.api.espn.com/apis/site/v2/sports/soccer/${lg}/teams/${us.id}/schedule?lang=it&region=it`, hotM ? 45 : 900).catch(() => null), espn(`https://site.api.espn.com/apis/site/v2/sports/soccer/${lg}/teams/${us.id}/schedule?lang=it&region=it&fixture=true`, hotM ? 45 : 900).catch(() => null)]);
    const all = [...((res && res.events) || []), ...((fix && fix.events) || [])].map((e) => ev(e, us.id));
    const seen = new Set(), list = all.filter((m) => (seen.has(m.id) ? false : seen.add(m.id))).sort((a, b) => a.date - b.date);
    const out = { at: Date.now(), league: lg === "ita.1" ? "Serie A" : "Serie B", teamId: us.id, table: table.map((t) => ({ id: t.id, name: t.name, logo: t.logo, pos: t.rank, pts: t.points, gp: t.gamesPlayed, w: t.wins, d: t.ties, l: t.losses, gd: t.pointDifferential, note: t.note, color: t.color })),
      past: list.filter((m) => m.state === "post").slice(-8).reverse(), next: list.filter((m) => m.state !== "post").slice(0, 6), live: list.find((m) => m.state === "in") || null };
    await env.KV.put("pc_hellas", JSON.stringify(out), { expirationTtl: 86400 });
    return out;
  }
  await env.KV.put("pc_hellas_err", JSON.stringify({ at: Date.now(), errs })).catch(() => {});
  return c || { at: Date.now(), table: [], past: [], next: [], err: errs.join(" · ") };
}

// ---- Valanghe (bollettino ARPAV Veneto, rete EAWS) per le zone vicine a Verona
const AV_ZONES = [["IT-34-VR-01", "Baldo e Lessinia"], ["IT-34-VI-01", "Pasubio e Carega"], ["IT-34-BL-01", "Dolomiti (Agordino, Zoldano)"], ["IT-34-BL-02", "Cortina e Cadore"]];
const AV_PROB = { new_snow: "neve fresca", wind_slab: "neve ventata", persistent_weak_layers: "strati deboli persistenti", wet_snow: "neve bagnata", gliding_snow: "slittamento", favourable_situation: "situazione favorevole" };
const AV_LV = { low: 1, moderate: 2, considerable: 3, high: 4, very_high: 5 };
async function avalanche(env) {
  const c = await env.KV.get("pc_aval", "json");
  if (c && Date.now() - c.at < 3 * 3600000) return c;
  const iso = romeParts().iso;
  let bs = null;
  for (const d of [iso, new Date(Date.parse(iso + "T12:00:00Z") - 86400000).toISOString().slice(0, 10)]) {
    const r = await fetch(`https://static.avalanche.report/eaws_bulletins/${d}/${d}-IT-34.json`).catch(() => null);
    if (r && r.ok) { const j = await r.json().catch(() => null); if (j && j.bulletins) { bs = { day: d, list: j.bulletins }; break; } }
  }
  const zones = [];
  if (bs) for (const [id, name] of AV_ZONES) {
    const b = bs.list.find((x) => (x.regions || []).some((r) => r.regionID === id));
    if (!b) continue;
    const lv = Math.max(0, ...(b.dangerRatings || []).map((x) => AV_LV[x.mainValue] || 0));
    zones.push({ name, lv, problems: [...new Set((b.avalancheProblems || []).map((x) => AV_PROB[x.problemType] || x.problemType))], tendency: ((b.tendency || [])[0] || {}).tendencyType || "" });
  }
  const out = { at: Date.now(), day: bs ? bs.day : "", zones };
  await env.KV.put("pc_aval", JSON.stringify(out), { expirationTtl: 86400 });
  return out;
}

// ---- Terremoti: Italia (INGV, ultimi 7 giorni) e mondo (USGS)
async function quakes(env) {
  const c = await env.KV.get("pc_quakes", "json");
  if (c && Date.now() - c.at < 5 * 60000) return c;
  const st = new Date(Date.now() - 7 * 86400000).toISOString().slice(0, 19);
  const vr = [45.4384, 10.9916];
  const km = (a, b) => { const r = Math.PI / 180, x = Math.sin((b[0] - a[0]) * r / 2) ** 2 + Math.cos(a[0] * r) * Math.cos(b[0] * r) * Math.sin((b[1] - a[1]) * r / 2) ** 2; return Math.round(12742 * Math.asin(Math.sqrt(x))); };
  const it = await fetch(`https://webservices.ingv.it/fdsnws/event/1/query?starttime=${st}&minmag=2.0&format=geojson&orderby=time&limit=150&minlat=35&maxlat=48&minlon=6&maxlon=19`).then((r) => r.ok ? r.json() : null).catch(() => null);
  const near = await fetch(`https://webservices.ingv.it/fdsnws/event/1/query?lat=${vr[0]}&lon=${vr[1]}&maxradiuskm=100&starttime=${new Date(Date.now() - 30 * 86400000).toISOString().slice(0, 19)}&minmag=1.0&format=geojson&orderby=time&limit=30`).then((r) => r.ok ? r.json() : null).catch(() => null);
  const w = await fetch("https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/4.5_week.geojson").then((r) => r.ok ? r.json() : null).catch(() => null);
  const map = (f, src) => { const p = f.properties || {}, g = (f.geometry || {}).coordinates || []; return { id: p.eventId || f.id, mag: +(+p.mag).toFixed(1), place: p.place || "", time: typeof p.time === "number" ? p.time : Date.parse(p.time), depth: Math.round(g[2] || 0), lat: g[1], lon: g[0], km: km(vr, [g[1], g[0]]), url: src === "ingv" ? "https://terremoti.ingv.it/event/" + (p.eventId || "") : p.url || "", tsunami: !!p.tsunami }; };
  const out = { at: Date.now(), italy: ((it && it.features) || []).map((f) => map(f, "ingv")), near: ((near && near.features) || []).map((f) => map(f, "ingv")), world: ((w && w.features) || []).map((f) => map(f, "usgs")).sort((a, b) => b.mag - a.mag).slice(0, 40) };
  if (out.italy.length || out.world.length) await env.KV.put("pc_quakes", JSON.stringify(out), { expirationTtl: 3600 });
  return out;
}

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
  const os = /Windows/.test(ua) ? "Windows" : /iPhone|iPad/.test(ua) ? "iPhone" : /Mac OS/.test(ua) ? "Mac" : /Android/.test(ua) ? "Android" : /Linux/.test(ua) ? "Linux" : "";
  return `${br}${os ? " su " + os : ""}${cf.city ? " · " + cf.city : ""}${cf.country ? " (" + cf.country + ")" : ""}`;
}

/** Codice usa-e-getta: 6 cifre da crypto.getRandomValues. */
function code6() {
  const a = new Uint32Array(1);
  crypto.getRandomValues(a);
  return String(a[0] % 1000000).padStart(6, "0");
}

const PC_HEAD = { "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "content-security-policy": "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https:; connect-src 'self' https://api.open-meteo.com https://air-quality-api.open-meteo.com https://speed.cloudflare.com; frame-ancestors 'none'; base-uri 'none'; form-action 'self'" };
export async function pcHandle(req, env, ctx, inner, send) {
  const url = new URL(req.url);
  const p = url.pathname;
  const ip = req.headers.get("cf-connecting-ip") || "";
  const badKey = "pcbad:" + ip + ":" + Math.floor(Date.now() / 3600000);

  if (p === "/pc/ver") return json({ v: PC_VER });
  if (p === "/pc" || p === "/pc/") return new Response(PC_HTML, { headers: PC_HEAD });
  // 💻 "MOOT LAB Coach": la stessa pagina, solo allenamento e salute, installabile come programma a parte
  if (p === "/pc/coach") return new Response(PC_HTML.replace('<html lang="it">', '<html lang="it" data-app="coach">').replace("/pc/manifest.webmanifest", "/pc/coach.webmanifest").replace('href="/pc/icon.svg"', 'href="/pc/coach.svg"').replace("<title>MOOT LAB · Verona Panel</title>", "<title>MOOT LAB Coach</title>").replace('content="MOOT Panel"', 'content="MOOT Coach"'), { headers: PC_HEAD });
  if (p === "/pc/giulia") return new Response(PC_HTML.replace('<html lang="it">', '<html lang="it" data-app="giulia">').replace("/pc/manifest.webmanifest", "/pc/giulia.webmanifest").replace('href="/pc/icon.svg"', 'href="/pc/giulia.svg"').replace("<title>MOOT LAB · Verona Panel</title>", "<title>Giulia · benessere</title>").replace('content="MOOT Panel"', 'content="Giulia"'), { headers: PC_HEAD });
  if (p === "/pc/giulia.webmanifest") return new Response(JSON.stringify({ id: "/pc/giulia", name: "Giulia · benessere", short_name: "Giulia", lang: "it", start_url: "/pc/giulia", scope: "/pc/giulia", display: "standalone", background_color: "#14183a", theme_color: "#14183a", icons: [{ src: "/pc/giulia.svg", sizes: "any", type: "image/svg+xml", purpose: "any" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/giulia.svg") return new Response(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs><linearGradient id="a" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#b0559f"/><stop offset="1" stop-color="#2a2466"/></linearGradient></defs><rect width="512" height="512" rx="110" fill="url(#a)"/><path d="M256 400C120 310 96 236 122 184c26-50 98-54 134 8 36-62 108-58 134-8 26 52 2 126-134 216z" fill="none" stroke="#fff" stroke-width="22" stroke-linejoin="round"/><path d="M130 268h70l26-54 44 98 28-44h84" fill="none" stroke="#ffd6e8" stroke-width="18" stroke-linecap="round" stroke-linejoin="round"/></svg>`, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });
  if (p === "/pc/coach.webmanifest") return new Response(JSON.stringify({ id: "/pc/coach", name: "MOOT LAB Coach", short_name: "MOOT Coach", description: "Allenamento, salute e gare in un posto solo", lang: "it", start_url: "/pc/coach", scope: "/pc/coach", display: "standalone", background_color: "#0a1020", theme_color: "#0a1020", icons: [{ src: "/pc/coach.svg", sizes: "any", type: "image/svg+xml", purpose: "any" }, { src: "/app/icon.png", sizes: "180x180", type: "image/png" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/coach.svg") return new Response(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs><linearGradient id="a" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2447b8"/><stop offset="1" stop-color="#0a1020"/></linearGradient></defs><rect width="512" height="512" rx="110" fill="url(#a)"/><path d="M40 420 180 250l60 60L350 130l122 290z" fill="#0d1730"/><path d="m350 130-34 56 26 16 20-14 22 22z" fill="#fff"/><path d="M80 404 190 300l60 44 100-206" fill="none" stroke="#ffd43b" stroke-width="20" stroke-linecap="round" stroke-linejoin="round"/><path d="M350 138V62l62 24-62 24" fill="#ffd43b" stroke="#ffd43b" stroke-width="8" stroke-linejoin="round"/></svg>`, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });
  if (p === "/pc/manifest.webmanifest") return new Response(JSON.stringify({ name: "MOOT LAB · Verona Panel", short_name: "MOOT Panel", start_url: "/pc", display: "standalone", background_color: "#0b0f14", theme_color: "#0b0f14", icons: [{ src: "/pc/icon.svg", sizes: "any", type: "image/svg+xml" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/icon.svg") return new Response(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="14" fill="#0b0f14"/><path d="M14 46V18l18 16 18-16v28" fill="none" stroke="#7cc4ff" stroke-width="6" stroke-linejoin="round" stroke-linecap="round"/></svg>`, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });

  // tutte le altre chiamate: solo dal pannello stesso (header personalizzato → niente richieste da altri siti)
  if (req.method !== "GET" && req.headers.get("x-pc") !== "1") return json({ error: "richiesta non valida" }, 403);
  if ((+(await env.KV.get(badKey)) || 0) >= 15) return json({ error: "Troppi tentativi, riprova tra un'ora" }, 429);

  // ---- accesso
  if (p === "/pc/login/code" && req.method === "POST") {
    const last = +(await env.KV.get("pccode_last")) || 0;
    if (Date.now() - last < 45000) return json({ ok: true, wait: true });
    if (await env.KV.incr("pcask:" + ip, 3600) > 8) return json({ error: "Troppi codici richiesti: riprova tra un'ora" }, 429);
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
    // il tentativo si conta PRIMA di controllare: anche mille richieste nello stesso istante restano 5
    c.tries = await env.KV.incr("pctry:" + c.h.slice(0, 24), 900);
    if (c.tries > 5) { await env.KV.delete("pccode").catch(() => {}); return json({ error: "Codice scaduto: chiedine uno nuovo" }, 401); }
    if ((await sha(code + ":" + env.APP_KEY)) !== c.h) {
      await env.KV.incr(badKey, 3700);
      return json({ error: `Codice sbagliato (${5 - c.tries} tentativi rimasti)` }, 401);
    }
    await env.KV.delete("pccode");
    const raw = new Uint8Array(32); crypto.getRandomValues(raw);
    const tok = hex(raw);
    const gen = +(await env.KV.get("pc_gen")) || 0;
    const name = String(b.name || "").slice(0, 40);
    await env.KV.put("pcsess:" + (await sha(tok)), JSON.stringify({ at: Date.now(), gen, where: where(req), name, ...(b.app === "giulia" ? { scope: "giulia" } : {}) }), { expirationTtl: SESSION_DAYS * 86400 });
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
  // 🧱 foto LEGO dentro <img> (il browser non manda l'header x-pc): basta la sessione
  // 💜 telefono di Giulia: vede solo le sue pagine, tutto il resto è chiuso
  if (s.scope === "giulia") {
    if (p === "/pc/api/relax" && req.headers.get("x-pc") === "1") return json(req.method === "POST" ? await relaxEdit(env, await req.json().catch(() => ({})), "giulia") : await relaxApi(env, "giulia"));
    if (req.method !== "GET" || req.headers.get("x-pc") !== "1") return json({ error: "non disponibile qui" }, 403);
    if (p === "/pc/api/guest") return json({ on: false });
    if (p === "/pc/api/hub") return json(await careHub(env));
    if (p === "/pc/api/runs") return json(await runsApi(env, "giulia", url.searchParams.get("k")));
    if (p === "/pc/api/run") return json(await runApi(env, url.searchParams.get("id"), "giulia"));
    if (p === "/pc/api/salute") url.search = "?chi=giulia"; else return json({ error: "non disponibile qui" }, 403);
  }
  if (p.startsWith("/pc/api/legoimg/") && req.method === "GET") return legoImage(env, p.slice(16));
  if (p.startsWith("/pc/api/saverimg/") && req.method === "GET") return saverImage(env, p.slice(17));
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
  if (p === "/pc/api/hellas") return json(await hellas(env));
  // 💾 backup
  if (p === "/pc/api/backup") return json(await backupApi(env));
  if (p === "/pc/api/restore" && req.method === "POST") return json(await restoreApi(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/backup-auto") return json(await autoListApi(env));
  if (p === "/pc/api/backup-auto-fetch" && req.method === "POST") { const b = await req.json().catch(() => ({})); return json(await autoFetchApi(env, b.name)); }
  if (p === "/pc/api/backup-done" && req.method === "POST") { const b = await req.json().catch(() => ({})); await env.KV.put("backup_manual", JSON.stringify({ at: Date.now(), bytes: +b.bytes || 0, items: +b.items || 0 })); return json({ ok: true }); }
  // ✏️ inserimenti dal PC
  if (p === "/pc/api/scadenze") return json(await deadlinesApi(env, req.method === "POST" ? await req.json().catch(() => ({})) : { who: url.searchParams.get("who") }));
  if (p === "/pc/api/edit" && req.method === "POST") {
    const b = await req.json().catch(() => ({}));
    const fn = { race: racesEdit, sportdoc: sportDocEdit, food: foodEdit, vdead: vehicleDeadline }[b.what];
    return json(fn ? await fn(env, b) : { ok: false, msg: "tipo non valido" });
  }
  if (p === "/pc/api/fuel" && req.method === "POST") return json(await fuelEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/fuel") return json(await fuelApi(env, false));
  if (p === "/pc/api/tvshows" && req.method === "POST") return json(await tvShowsEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/tvshows") return json(await tvShowsApi(env));
  if (p === "/pc/api/upcoming" && req.method === "POST") {
    if ((await guestGet(env)).on) return json({ ok: false, msg: "👥 In modalità ospiti le uscite non si cambiano" });
    return json(await upcomingEdit(env, await req.json().catch(() => ({}))));
  }
  if (p === "/pc/api/upcoming") return json(await upcomingApi(env));
  if (p === "/pc/api/cards") return json(await cardsApi(env, url.searchParams.get("set") || ""));
  // 🧱 Costruzioni LEGO
  if (p.startsWith("/pc/api/legoimg/")) return legoImage(env, p.slice(16));
  if (p === "/pc/api/lego" && req.method === "POST") {
    const ct = req.headers.get("content-type") || "";
    if (ct.startsWith("image/")) return json(await legoAdd(env, await req.arrayBuffer(), ct, url.searchParams.get("build") || "", url.searchParams.get("cap") || "", url.searchParams.get("cover") === "1"));
    return json(await legoEdit(env, await req.json().catch(() => ({}))));
  }
  if (p === "/pc/api/lego") return json(await legoIndex(env));
  if (p === "/pc/api/body" && req.method === "POST") return json(await gymEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/body") return json(await bodyApi(env, await coachApi(env)));
  if (p === "/pc/api/plan" && req.method === "POST") return json(await planEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/plan") return json(await planApi(env, url.searchParams.get("from"), url.searchParams.get("n")));
  if (p === "/pc/api/hub" && req.method === "POST") return json(await compareEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/hub") return json(url.searchParams.get("who") === "giulia" ? await careHub(env) : await coachHub(env));
  if (p === "/pc/api/runs") return json(await runsApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri", url.searchParams.get("k")));
  if (p === "/pc/api/run") return json(await runApi(env, url.searchParams.get("id"), url.searchParams.get("who") === "giulia" ? "giulia" : "cri"));
  if (p === "/pc/api/relax") { const w = url.searchParams.get("who") === "giulia" ? "giulia" : "cri"; return json(req.method === "POST" ? await relaxEdit(env, await req.json().catch(() => ({})), w) : await relaxApi(env, w)); }
  if (p === "/pc/api/siteweek") return json((await env.KV.get("site_week", "json")) || {});
  if (p === "/pc/api/bikeroutes") return json((await env.KV.get("bike_routes", "json")) || { items: [] });
  if (p === "/pc/api/coach") return json(await coachApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri"));
  if (p === "/pc/api/saver" && req.method === "POST") {
    const ct = req.headers.get("content-type") || "";
    if (ct.startsWith("image/")) return json(await saverAdd(env, await req.arrayBuffer(), ct, url.searchParams.get("album") || "", url.searchParams.get("date") || "", url.searchParams.get("cap") || ""));
    return json(await saverEdit(env, await req.json().catch(() => ({}))));
  }
  if (p === "/pc/api/saver") {
    const L = await saverList(env);
    const lego = await legoIndex(env);
    L.lego = { n: lego.builds.reduce((s, b) => s + b.photos.length, 0), max: 150 };
    const A = await saverIndex(env);
    L.all = A.map((x) => ({ id: x.id, alb: x.alb || "casa", cap: x.cap || "", at: x.at }));
    return json(L);
  }
  // 🏃 calendario gare
  if (p === "/pc/api/trails" && req.method === "POST") return json(await trailsEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/trails") return json(await trailsApi(env));
  // 📲 Studio palmare (lavoro): nascosto in modalità ospiti
  if (p === "/pc/api/workstudy") {
    if ((await guestGet(env)).on) return json({ guest: true });
    return json(req.method === "POST" ? await workStudyEdit(env, await req.json().catch(() => ({}))) : await workStudyApi(env));
  }
  // ⚡ Pokémon dei bimbi: preferiti modificabili (anche in modalità ospiti: è un gioco)
  if (p === "/pc/api/pokemon" && req.method === "POST") return json(await pokemonEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/pokemon") return json(await pokemonApi(env));
  if (p === "/pc/api/sportmeteo") return json(await sportMeteoApi(env));
  // 🚏 orari della palina (Porta Vescovo 91/32/31 e il 12 da Madonna di Campagna), scritti a mano dal PC
  if (p === "/pc/api/bustimes") {
    if (req.method === "POST") {
      const b = await req.json().catch(() => ({}));
      const clean = (v) => String(v || "").split(/[\s,;]+/).map((x) => x.replace(".", ":")).filter((x) => /^\d{1,2}:\d{2}$/.test(x)).map((x) => x.padStart(5, "0")).sort();
      const T = { pv: { "91": clean(b.p91), "32": clean(b.p32), "31": clean(b.p31) }, mdc12: clean(b.m12), at: Date.now() };
      await env.KV.put("bus_times", JSON.stringify(T));
      await env.KV.delete("city_cache_o");
      return json({ ok: true, msg: "Orari salvati: " + (T.pv["91"].length + T.pv["32"].length + T.pv["31"].length + T.mdc12.length) + " corse" });
    }
    return json((await env.KV.get("bus_times", "json")) || { pv: {}, mdc12: [] });
  }
  if (p === "/pc/api/pin" && req.method === "POST") { const b = await req.json().catch(() => ({})); return json(await pinCheck(env, b.pin, "pc")); }
  if (p === "/pc/api/guest" && req.method === "POST") { const b = await req.json().catch(() => ({})); return json(await guestSet(env, !!b.on, b.pin, "pc")); }
  if (p === "/pc/api/guest") return json(await guestGet(env));
  if (p === "/pc/api/stipendio" && req.method === "POST") return json(await salaryEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/stipendio") return json(await salaryApi(env));
  if (p === "/pc/api/atleta" && req.method === "POST") return json(await athleteEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/atleta") return json(await athleteApi(env));
  if (p === "/pc/api/hail") return json(await hailNow(env));
  if (p === "/pc/api/career" && req.method === "POST") return json(await careerEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/career") return json(await careerApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri"));
  if (p === "/pc/api/acts") return json(await actsApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri"));
  if (p === "/pc/api/garmin-now") return json(await dispatchNow(env));
  if (p === "/pc/api/airlive") return json(await airLive("1"));
  if (p === "/pc/api/veicoli") return json(await vehiclesApi(env, req));
  if (p === "/pc/api/casanuova") return json(await casaNuovaApi(env, req));
  if (p === "/pc/api/viaggi") return json(await tripsApi(env, url.searchParams.get("d")));
  if (p === "/pc/api/risultati") return json(await scoresApi(env, url.searchParams.get("d")));
  if (p === "/pc/api/studio") return json(studioApi());
  if (p === "/pc/api/instagram") return json(await igStatus(env));
  if (p === "/pc/api/aval") return json(await avalanche(env));
  if (p === "/pc/api/albo") return json(await alboApi(env, url.searchParams.get("force") === "1"));
  // profili social (follower aggiornati a mano dal bot con /follower) e attrezzatura foto: nel KV, non nel codice
  if (p === "/pc/api/social") return json({ list: (await env.KV.get("social", "json")) || [] });
  if (p === "/pc/api/gear") return json({ list: (await env.KV.get("gear", "json")) || [] });
  if (p === "/pc/api/attrezzatura") {
    if (req.method === "POST") { const b = await req.json().catch(() => ({})); const m = (await env.KV.get("gear_installed", "json")) || {}; if (b.id && typeof b.v === "string") m[String(b.id).slice(0, 20)] = b.v.trim().slice(0, 20); await env.KV.put("gear_installed", JSON.stringify(m)); }
    return json(await gearApi(env));
  }
  if (p === "/pc/api/speedtest") return json(await speedApi(env, req));
  if (p === "/pc/api/wifi") return json(await wifiApi(env));
  if (p === "/pc/api/fiere") return json({ list: fairsApi() });
  if (p === "/pc/api/annunci") return json(homesApi());
  if (p === "/pc/api/gara") return json(await raceDetail(env, url.searchParams.get("id") || ""));
  if (p === "/pc/api/gare") {
    if (req.method === "POST") { const b = await req.json().catch(() => ({})); let L = (await env.KV.get("races", "json")) || [];
      if (b.result && b.id) { const r = L.find((x) => x.id === b.id); if (r) r.result = { time: String(b.result.time || "").slice(0, 10), pos: String(b.result.pos || "").slice(0, 20), cat: String(b.result.cat || "").slice(0, 60) }; }
      else if (b.del) L = L.filter((r) => r.id !== b.del);
      else if (b.name && /^\d{4}-\d{2}-\d{2}$/.test(b.date || "")) L.push({ id: Date.now().toString(36), name: String(b.name).slice(0, 80), circuit: String(b.circuit || "").slice(0, 60), date: b.date, time: String(b.time || "").slice(0, 5), km: +b.km || null, dplus: +b.dplus || 0, city: String(b.city || "").slice(0, 60), trail: !!b.trail, insurance: !!b.insurance, registered: b.registered !== false, url: /^https:\/\//.test(b.url || "") ? b.url : "" });
      await env.KV.put("races", JSON.stringify(L)); }
    const t = await trainApi(env).catch(() => null);
    return json(await racesApi(env, t && t.vdot));
  }
  if (p === "/pc/api/busta") { try { return json(await bustaApi(env, req)); } catch (e) { return json({ error: String(e.message || e) }, 400); } }
  if (p === "/pc/api/ferie") return json(await ferieApi(env, req));
  if (p === "/pc/api/turni") return json((await myShifts(env, new Date(Date.now() + 3600e3).toISOString().slice(0, 10), 60)) || {});
  if (p === "/pc/api/stato") return json(await statusApi(env));
  // 🪪 tessere sportive: dati e PDF (privati, nel database)
  if (p === "/pc/api/sportdoc") {
    const k = url.searchParams.get("k");
    if (!["gym", "pool", "cert", "club"].includes(k)) return json({ error: "documento sconosciuto" }, 400);
    const d = (await env.KV.get("sport_docs", "json")) || {};
    if (req.method === "POST") {
      const b = await req.json().catch(() => ({}));
      d[k] = d[k] || {};
      for (const f of ["card", "from", "to"]) if (typeof b[f] === "string") d[k][f] = b[f].trim().slice(0, 40);
      if (typeof b.pdf === "string" && b.pdf.length < 1400000) { const ty = /^(application\/pdf|image\/(jpeg|png|webp|heic))$/.test(b.type || "") ? b.type : "application/pdf"; await env.KV.put("sportdoc_" + k, ty + "|" + b.pdf); d[k].doc = true; }
      await env.KV.put("sport_docs", JSON.stringify(d));
      return json({ ok: true });
    }
    const b64 = await env.KV.get("sportdoc_" + k);
    if (!b64) return new Response("Nessun documento allegato", { status: 404 });
    const [ty, data] = b64.includes("|") ? b64.split("|") : ["application/pdf", b64];
    const bin = Uint8Array.from(atob(data), (c) => c.charCodeAt(0));
    return new Response(bin, { headers: { "content-type": ty, "content-disposition": `inline; filename="${k}.pdf"`, "cache-control": "private, no-store" } });
  }
  if (p === "/pc/api/piano") {
    if (req.method === "POST") { const b = await req.json().catch(() => ({})); const c = (await env.KV.get("train_cfg", "json")) || {};
      if (b.target && /^\d:\d{2}:\d{2}$/.test(b.target)) c.race = { ...(c.race || {}), target: b.target };
      if (b.strengthFrom !== undefined && (b.strengthFrom === "" || /^\d{4}-\d{2}-\d{2}$/.test(b.strengthFrom))) c.strengthFrom = b.strengthFrom;
      if (+b.runs >= 1 && +b.runs <= 7) c.runs = Math.round(+b.runs);
      if (b.target === "" && c.race) c.race.target = "";
      await env.KV.put("train_cfg", JSON.stringify(c)); }
    return json(await trainApi(env));
  }
  if (p === "/pc/api/salute") return json(await healthApi(env, url.searchParams.get("chi") === "giulia" ? "giulia" : "cri"));
  if (p === "/pc/api/scuola") return json(schoolSummary(await getSchool(env)) || {});
  if (p === "/pc/api/voti") return json({ list: (await env.KV.get("voti", "json")) || [] });
  if (p === "/pc/api/fedi") return json({ list: (await env.KV.get("fedi", "json")) || [] });
  if (p === "/pc/api/quakes") return json(await quakes(env));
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

/** Dal cron: tengo pronti Hellas e albo, così il pannello si apre subito. */
export async function pcWarm(env) {
  await hellas(env).catch((e) => console.log("pc hellas", e));
  await alboApi(env, false).catch((e) => console.log("pc albo", e));
}
