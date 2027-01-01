import { deskTick } from "./redazione.js";
import { voiceWant, voiceSave } from "./voice.js";
import { eveningEvents } from "./eve.js";
import { careerApi, careerEvening , privateContractTick } from "./career.js";
import { collectAll, autoListApi } from "./backup.js";
import { actsApi } from "./acts.js";
import { dispatchNow } from "./guard.js";
import { airLive } from "./air.js";
import { vehiclesApi } from "./vehicles.js";
import { connect } from "cloudflare:sockets";
import { kitchenApi, wineApi } from "./life.js";
import { airWatch, airLog } from "./air.js";
import { cityApi, trainsApi, wasteReminder } from "./city.js";
import { morningBriefing, reminderTick, siteWeekly, siteInbox, giuliaTick, giuliaBriefing } from "./bot.js";
import { getSchool, schoolSummary } from "./school.js";
import { healthApi } from "./health.js";
import { myShifts } from "./myshifts.js";
import { MENUS } from "./pizzemenu.js";
import { urgentAlerts } from "./urgent.js";
import { pcHandle, pcWarm } from "./pc.js";
import { alboTick, alboApi } from "./aovr.js";
import { watchTick } from "./reminders.js";
import { casaNuovaApi, tripsApi, scoresApi } from "./extra.js";
import { studioApi } from "./studio.js";
import { trainApi, trainWeekly, trueForm } from "./training.js";
import { studyTick, coachHub, careHub, runsApi, runApi } from "./study.js";
import { planApi, planEdit, planTick } from "./plan.js";
import { relaxApi, relaxEdit } from "./relax.js";
import { monthTick } from "./labtick.js";
import { linkTick, linkSlow, garminWant, onTv, hubTv } from "./link.js";
import { guardTick, dispatchTick, wakeSync } from "./guard.js";
import { raceDetail } from "./extra2.js";
import { gearApi, speedApi, wifiApi, fairsApi, racesApi } from "./extra2.js";
import { tornadoApi, worldApi, hotFlightsApi } from "./world.js";
import { fuelApi, fuelHistAppend } from "./fuel.js";
import { pinCheck, guestGet, guestSet } from "./privacy.js";
import { salaryApi, contractTick } from "./salary.js";
import { coachApi } from "./coach.js";
import { bodyApi } from "./body.js";
import { tvShowsApi } from "./tvshows.js";
import { upcomingApi, upcomingEdit, bellsTick } from "./upcoming.js";
import { pokemonApi } from "./kids.js";
import { workStudyApi, workStudyEdit } from "./workstudy.js";
import { trailsApi } from "./trails.js";
import { cardsApi } from "./cards.js";
import { legoIndex, legoImage } from "./lego.js";
import { saverList, saverEdit, saverTick } from "./saver.js";
import { athleteApi } from "./athlete.js";
import { sportMeteoApi } from "./sportmeteo.js";
import { newsApi, appHtml, manifest, ICON_PNG, warmNews, trafficApi, gamingApi, utmbApi, sportsApi } from "./news.js";
import { appPage, swScript, readArticle, pushPublicKey, pushSubscribe, pushTest, ensureWebhook, isHook, telegramUpdate, newsAlerts, hellasLive, tgChat, tgInfo, tgSend, tgGiulia, tgUrgent, tgUrgentGiulia, nightDigest, tgKeyboardRefresh } from "./mobile.js";
/**
 * MOOT LAB TV — Worker Cloudflare (piano gratuito)
 *
 * Ogni 5 minuti: controlla thesingletracks.com e legge gli utenti in tempo reale di Google Analytics.
 * A rotazione (un compito per giro, per restare nei limiti CPU del piano gratuito):
 *   GA4 completo · Strava · avvisi meteo Veneto · WordPress
 * La TV legge tutto con una sola chiamata: GET /api/state  (header X-App-Key)
 *
 * Binding richiesti:  KV (KV namespace)
 * Secret richiesti:   APP_KEY
 * Facoltativi:        GA_PROPERTY_ID, GA_SA_JSON, SITE_SINCE (AAAA-MM-GG)
 *                     STRAVA_CLIENT_ID, STRAVA_CLIENT_SECRET
 *                     TELEGRAM_BOT_TOKEN, TELEGRAM_CHAT_ID   (avviso sul telefono se il sito va giù)
 */

const SITE = "https://thesingletracks.com/";
const ALERT_AREA = "Veneto";
const METEOALARM = "https://feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-italy";
// host consentiti dal proxy → secondi di cache su Cloudflare
const PROXY_HOSTS = {
  "site.api.espn.com": 15, "site.web.api.espn.com": 120, "a.espncdn.com": 86400,
  "api.coingecko.com": 120, "api.open-meteo.com": 300,
  "news.google.com": 240, "www.ansa.it": 240, "www.hellaslive.it": 240, "www.hellas1903.it": 240, "thesingletracks.com": 60,
  "air-quality-api.open-meteo.com": 900, "store-site-backend-static.epicgames.com": 1800, "ll.thespacedevs.com": 3600,
  "www.gamerpower.com": 1800, "webservices.ingv.it": 120,
};

export { buildRunProfile, enrichDeadlines, nextDate, deadlinesPage };
const sid = (env) => String(env.STRAVA_CLIENT_ID || "").trim();
const ssec = (env) => String(env.STRAVA_CLIENT_SECRET || "").trim();
const worker = {
  async fetch(req, env, ctx) {
    env = withStore(env);
    const url = new URL(req.url);
    // link di installazione temporaneo (48 ore, senza chiave): /t/<codice> → APK casa o genitori
    // protezione dai tentativi: chiavi o codici sbagliati da uno stesso indirizzo → blocco per un'ora dopo 20 errori
    const ip = req.headers.get("cf-connecting-ip") || "";
    const badKey = "bad:" + ip + ":" + Math.floor(Date.now() / 3600000);
    if (url.pathname.startsWith("/t/")) {
      if ((+(await env.KV.get(badKey)) || 0) >= 20) return new Response("Troppi tentativi, riprova più tardi", { status: 429 });
      const pin = url.pathname.slice(3).replace(/\.apk$/, "").replace(/[^a-z0-9]/gi, "").slice(0, 40);
      // più link temporanei insieme (uno per chiave "tmpdl:<codice>"); "tmpdl" è il formato del primo link creato
      let c = pin ? await env.KV.get("tmpdl:" + pin, "json") : null;
      if (!c) { const old = await env.KV.get("tmpdl", "json"); if (old && old.pin === pin) c = old; }
      if (!c || !pin || c.pin !== pin || Date.now() > c.exp) {
        await env.KV.put(badKey, String((+(await env.KV.get(badKey)) || 0) + 1), { expirationTtl: 3700 });
        return new Response("Codice scaduto o non valido", { status: 404 });
      }
      const apk = await apkFromGitHub(env, c.name).catch(() => null);
      if (!apk) return new Response("APK non disponibile", { status: 503 });
      return new Response(apk, { headers: { "content-type": "application/vnd.android.package-archive", "content-disposition": `attachment; filename="MOOT-LAB-TV${c.name === "apk_genitori" ? "-genitori" : ""}.apk"`, "cache-control": "no-store" } });
    }
    // versione dei genitori: chiave propria (derivata da APP_KEY), solo le pagine consentite, nessun dato personale
    const famKey = await familyKey(env);
    const reqKey = req.headers.get("X-App-Key") || url.searchParams.get("key") || url.searchParams.get("state") || decodeURIComponent((url.pathname.match(/^\/tv\/(.+)\.apk$/) || [])[1] || "");
    const family = !!famKey && reqKey === famKey;
    const isTmp = url.pathname.startsWith("/t/");
    // vecchia chiave (sostituita il 7/12/2026): le app non ancora reinstallate non devono far bloccare la rete di casa
    if (reqKey && reqKey !== env.APP_KEY && !family) {
      const hk = [...new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(reqKey)))].map((b) => b.toString(16).padStart(2, "0")).join("").slice(0, 16);
      if (hk === "294630df7bd3e195") return new Response(JSON.stringify({ error: "app da aggiornare: chiave vecchia" }), { status: 401, headers: { "content-type": "application/json" } });
    }
    if ((reqKey && reqKey !== env.APP_KEY && !family) || isTmp) {
      const n = +(await env.KV.get(badKey)) || 0;
      if (n >= 20) return new Response("Troppi tentativi, riprova più tardi", { status: 429 });
      if (reqKey && reqKey !== env.APP_KEY && !family && !url.pathname.startsWith("/tg/")) await env.KV.put(badKey, String(n + 1), { expirationTtl: 3700 });
    }
    if (family) {
      const ok = ["/api/state", "/api/down", "/api/news", "/api/traffic", "/api/sports", "/api/sitehealth", "/api/markets", "/api/epg", "/api/calendar", "/api/kitchen", "/api/wine", "/api/gaming", "/api/data", "/api/air", "/api/games", "/api/version", "/api/status", "/api/visits", "/impostazioni/calendario", "/impostazioni/calendario/api", "/impostazioni/album", "/impostazioni/album/api", "/api/album", "/api/pharmacies", "/api/pizze", "/api/city", "/api/trains", "/api/tornado", "/api/world", "/api/hotflights", "/p", "/strava/connect", "/strava/callback", "/api/veicoli", "/api/energy", "/api/studio", "/api/scores", "/api/fuel", "/api/tvshows", "/api/upcoming", "/api/bikeroutes", "/api/relax"].includes(url.pathname) || url.pathname.startsWith("/tv/") || url.pathname.startsWith("/scadenze");
      if (!ok) return new Response("Non disponibile in questa versione", { status: 404 });
      env = new Proxy(env, { get: (t, p) => (p === "APP_KEY" ? famKey : p === "FAMILY" ? true : p === "__realKey" ? t.APP_KEY : t[p]) });
    }
    const json = (o, s = 200) => new Response(JSON.stringify(o), { status: s, headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" } });

    if (url.pathname === "/api/state") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const state = (await env.KV.get("state", "json")) || {};
      // se il cron è fermo da più di 15 minuti, aggiorna subito
      if (!state.updatedAt || Date.now() - state.updatedAt > 15 * 60000) ctx.waitUntil(run(env, true));
      const dl = (await env.KV.get(env.FAMILY ? "deadlines_fam" : "deadlines", "json")) || [];
      const manual = (await env.KV.get("manual", "json")) || { vo2max: 51, vo2maxDate: "2026-12-06" };
      if (env.FAMILY) {
        const { site, analytics, alerts, wordpress, updatedAt } = publicState(state);
        return json({ site, analytics, alerts, wordpress, updatedAt, strava: state.stravaFamily || null, family: true, deadlines: enrichDeadlines(dl) }); // le loro scadenze, lista separata
      }
      const out = { ...publicState(state), deadlines: enrichDeadlines(dl), manual };
      out.garage = buildGarage((await env.KV.get("garage", "json")) || {}, state.strava && state.strava.bike);
      // VO2max: se Garmin non lo fornisce via API, uso quello inserito a mano (dalla pagina Impostazioni)
      if (manual.vo2max && !(out.garmin && out.garmin.vo2max)) out.garmin = { ...(out.garmin || {}), vo2max: manual.vo2max, vo2maxDate: manual.vo2maxDate, vo2maxManual: true };
      // 🧊 grandine sopra casa (calcolata ogni 20 minuti dal cron)
      const hl = await env.KV.get("hail_now", "json").catch(() => null);
      if (hl && hl.level && hl.level !== "none") out.hail = { level: hl.level, title: hl.title, when: hl.when, tips: hl.tips };
      return json(out);
    }

    // ---- scadenze: pagina privata dal telefono + API
    if (url.pathname.startsWith("/scadenze")) {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY) return new Response("Non autorizzato", { status: 401 });
      const DK = env.FAMILY ? "deadlines_fam" : "deadlines"; // i miei hanno la loro lista
      let list = (await env.KV.get(DK, "json")) || [];
      const save = async () => { list.sort((a, b) => a.date.localeCompare(b.date)); await env.KV.put(DK, JSON.stringify(list)); };
      if (url.pathname === "/scadenze/import") {
        try {
          const b = (url.searchParams.get("d") || "").replace(/-/g, "+").replace(/_/g, "/");
          const items = JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(b), (c) => c.charCodeAt(0))));
          for (const it of items) if (it.title && /^\d{4}-\d{2}-\d{2}$/.test(it.date) && !list.some((x) => x.title === it.title && x.group === (it.group || ""))) list.push({ id: crypto.randomUUID().slice(0, 8), repeat: "", note: "", group: "", ...it });
          await save();
        } catch (e) { return new Response("Dati non validi: " + e.message, { status: 400 }); }
        return Response.redirect(`${url.origin}/scadenze?key=${encodeURIComponent(key)}`, 302);
      }
      if (url.pathname === "/scadenze/api" && req.method === "POST") {
        const b = await req.json().catch(() => ({}));
        const i = list.findIndex((x) => x.id === b.id);
        if (b.action === "add" && b.title && /^\d{4}-\d{2}-\d{2}$/.test(b.date)) list.push({ id: crypto.randomUUID().slice(0, 8), title: String(b.title).slice(0, 80), group: String(b.group || "").slice(0, 40), date: b.date, repeat: b.repeat || "", note: String(b.note || "").slice(0, 160) });
        else if (b.action === "del" && i >= 0) list.splice(i, 1);
        else if (b.action === "done" && i >= 0) { const n = nextDate(list[i].date, list[i].repeat); if (n) { list[i].date = n; list[i].note = (list[i].note || "").replace(/\s*·?\s*da (confermare|verificare)[^·]*/i, ""); } else list.splice(i, 1); }
        else if (b.action === "edit" && i >= 0) { for (const k of ["title", "group", "date", "repeat", "note"]) if (b[k] !== undefined) list[i][k] = String(b[k]); }
        await save();
        return json({ ok: true, list: enrichDeadlines(list) });
      }
      return new Response(deadlinesPage(enrichDeadlines(list)), { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
    }

    // Proxy dati per la TV: alcune fonti non rispondono bene dalla chiavetta, da Cloudflare sì (con cache)
    if (url.pathname === "/api/down") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const cached = await env.KV.get("down", "json");
      if (cached && Date.now() - cached.at < 60000) return json(cached);
      const fresh = await downCheck();
      await env.KV.put("down", JSON.stringify(fresh));
      return json(fresh);
    }
    // ---- MOOT LAB News per iPhone (web app da aggiungere alla schermata Home)
    // 🏃 indirizzo corto dell'app della corsa
    if (url.pathname === "/oggi") return Response.redirect(url.origin + "/pc/oggi", 302);
    if (url.pathname === "/corsa" || url.pathname === "/coach") return Response.redirect(url.origin + "/pc/coach", 302);
    if (url.pathname === "/app/icon.png") {
      return new Response(Uint8Array.from(atob(ICON_PNG), (c) => c.charCodeAt(0)), { headers: { "content-type": "image/png", "cache-control": "public, max-age=604800" } });
    }
    // ---- dati calcolati da GitHub (classifiche F1/MotoGP, velocità del sito): li salva il backend su D1
    // GitHub rilegge lo storico Garmin per aggiungere solo gli ultimi giorni (dati privati: solo con la chiave, mai nella versione genitori)
    if (url.pathname === "/api/ext" && req.method === "GET") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY || !["garmin_ext", "garmin2_ext", "garmin_acts_ext", "garmin2_acts_ext", "garmin_runs_ext", "garmin2_runs_ext", "garmin_life_ext", "garmin_push", "garmin_pushed", "voice_text"].includes(url.searchParams.get("name"))) return json({ error: "unauthorized" }, 401);
      if (url.searchParams.get("name") === "garmin_push") return json(await garminWant(env)); // calcolato al momento dal programma
      if (url.searchParams.get("name") === "voice_text") return json(await voiceWant(env)); // il discorso del coach, scritto adesso
      return json((await env.KV.get(url.searchParams.get("name"), "json")) || {});
    }
    // studio di Edo (anche per i miei), viaggi, risultati, casa nuova (solo la nostra)
    if (["/api/studio", "/api/trips", "/api/scores", "/api/casanuova", "/api/train", "/api/races", "/api/gear", "/api/speedtest", "/api/wifi", "/api/fairs", "/api/runmap", "/api/coach", "/api/body", "/api/hub", "/api/plan", "/api/runs", "/api/run", "/api/bikeroutes", "/api/siteweek", "/api/relax"].includes(url.pathname)) {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      if (url.pathname === "/api/fairs") return json({ list: fairsApi() });
      if (url.pathname === "/api/studio") return json(studioApi());
      if (url.pathname === "/api/scores") return json(await scoresApi(env, url.searchParams.get("d")));
      if (url.pathname === "/api/relax") { const w = env.FAMILY ? "" : url.searchParams.get("who") === "giulia" ? "giulia" : "cri"; return json(req.method === "POST" ? (w ? await relaxEdit(env, await req.json().catch(() => ({})), w) : { ok: true, msg: "Ben fatto 👏" }) : await relaxApi(env, w)); }
      // percorsi in bici: ai genitori solo la zona di Verona, senza i miei appunti
      if (url.pathname === "/api/bikeroutes" && env.FAMILY) { const B = (await env.KV.get("bike_routes", "json")) || {}; return json({ at: B.at, intro: "Si comincia dai verdi: corti, piatti e facili.", items: (B.items || []).filter((x) => /verona|montorio|lessinia/i.test(x.area)) }); }
      if (env.FAMILY) return json({ error: "non disponibile" }, 404);
      if (url.pathname === "/api/train") return json(await trainApi(env));
      if (url.pathname === "/api/hub") return json(url.searchParams.get("who") === "giulia" ? await careHub(env) : await hubTv(await coachHub(env), env));
      if (url.pathname === "/api/siteweek") return json((await env.KV.get("site_week", "json")) || {});
      if (url.pathname === "/api/bikeroutes") return json((await env.KV.get("bike_routes", "json")) || { items: [] });
      if (url.pathname === "/api/runs") return json(await runsApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri", url.searchParams.get("k")));
      if (url.pathname === "/api/run") return json(onTv(await runApi(env, url.searchParams.get("id"), url.searchParams.get("who") === "giulia" ? "giulia" : "cri")));
      if (url.pathname === "/api/plan") return req.method === "POST" ? json(await planEdit(env, await req.json().catch(() => ({})))) : json(await planApi(env, url.searchParams.get("from"), url.searchParams.get("n")));
      if (url.pathname === "/api/body") return env.FAMILY ? json({ error: "non disponibile" }, 404) : json(await bodyApi(env, await coachApi(env)));
      if (url.pathname === "/api/coach") return env.FAMILY ? json({ error: "non disponibile" }, 404) : json(await coachApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri"));
      if (url.pathname === "/api/races" && url.searchParams.get("id")) return json(await raceDetail(env, url.searchParams.get("id")));
      if (url.pathname === "/api/races") { const t = await trainApi(env).catch(() => null); return json(await racesApi(env, t && t.vdot)); }
      if (url.pathname === "/api/gear") return json(await gearApi(env));
      if (url.pathname === "/api/speedtest") return json(await speedApi(env, req));
      if (url.pathname === "/api/wifi") return json(await wifiApi(env));
      if (url.pathname === "/api/runmap") { const st = (await env.KV.get("state", "json")) || {}; return json({ map: (st.strava || {}).map || [] }); }
      if (url.pathname === "/api/trips") return json(await tripsApi(env, url.searchParams.get("d")));
      return json(await casaNuovaApi(env, null));
    }
    // 📋 link temporaneo (2 ore, codice casuale) per copiare il testo dell'attività dal telefono inquadrando il QR della TV
    if (url.pathname.startsWith("/a/") && req.method === "GET") {
      const code = url.pathname.slice(3).replace(/[^a-zA-Z0-9]/g, "");
      const t = code.length >= 20 ? await env.KV.get("actlink:" + code) : null;
      if (!t) return new Response("Link scaduto: rigeneralo dalla TV.", { status: 404, headers: { "content-type": "text/plain; charset=utf-8" } });
      const esc = (x) => x.replace(/&/g, "&amp;").replace(/</g, "&lt;");
      return new Response(`<!doctype html><html lang="it"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="robots" content="noindex"><title>Attività Garmin</title><body style="margin:0;background:#0b0f14;color:#e8eef5;font:15px system-ui"><div style="position:sticky;top:0;background:#141c26;padding:12px;display:flex;gap:10px;align-items:center"><button id="c" style="font-size:18px;padding:12px 18px;border-radius:12px;border:0;background:#4fa3ff;color:#fff">📋 Copia tutto</button><span id="m"></span></div><pre id="t" style="white-space:pre-wrap;padding:12px;font-size:13px">${esc(t)}</pre><script>document.getElementById("c").onclick=async()=>{try{await navigator.clipboard.writeText(document.getElementById("t").textContent);document.getElementById("m").textContent="✅ Copiato"}catch(e){const r=document.createRange();r.selectNodeContents(document.getElementById("t"));getSelection().removeAllRanges();getSelection().addRange(r);document.getElementById("m").textContent="Selezionato: tieni premuto e copia"}}</script></body></html>`, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store", "x-robots-tag": "noindex" } });
    }
    if (url.pathname === "/api/acts-link") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const A = await actsApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri");
      const a = (A.list || [])[+url.searchParams.get("i") || 0];
      if (!a) return json({ error: "nessuna attività" }, 404);
      const code = [...crypto.getRandomValues(new Uint8Array(16))].map((b) => b.toString(16).padStart(2, "0")).join("");
      await env.KV.put("actlink:" + code, a.text, { expirationTtl: 2 * 3600 });
      return json({ url: url.origin + "/a/" + code });
    }
    // 🎉 novità di MOOT LAB (solo la nostra)
    if (url.pathname === "/api/changes") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      return json({ list: ((await env.KV.get("changelog", "json")) || []).slice(0, 30) });
    }
    // 🪪 la mia carriera (solo la nostra)
    if (url.pathname === "/api/career") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      return json(await careerApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri"));
    }
    // 📋 ultime 2 attività Garmin complete + 🔄 aggiorna Garmin adesso (solo la nostra)
    if (url.pathname === "/api/acts" || url.pathname === "/api/garmin-now") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      if (url.pathname === "/api/garmin-now") return json(await dispatchNow(env));
      return json(await actsApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri"));
    }
    // ⛽ carburanti con storico e petrolio (per tutti); pieni e conto elettrica solo per noi
    if (url.pathname === "/api/fuel") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await fuelApi(env, !!env.FAMILY));
    }
    // 📺 schede dei programmi in evidenza (conduttori, edizione, quando inizia e finisce, esterne)
    if (url.pathname === "/api/tvshows") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await tvShowsApi(env));
    }
    // 📲 Studio per il lavoro (guide del palmare): solo nostro, non nell'app dei miei, niente in modalità ospiti
    if (url.pathname === "/api/workstudy") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      if (env.FAMILY) return json({ error: "non disponibile" }, 404);
      if ((await guestGet(env)).on) return json({ guest: true });
      if (req.method === "POST") return json(await workStudyEdit(env, await req.json().catch(() => ({}))));
      return json(await workStudyApi(env));
    }
    // 🏃 calendario gare di trail e maratone Majors (dati pubblici)
    if (url.pathname === "/api/trails") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await trailsApi(env));
    }
    // 🧱 Costruzioni LEGO: elenco e foto (solo TV nostra)
    if (url.pathname === "/api/lego" || url.pathname.startsWith("/lego/")) {
      const k = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || k !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      if (env.FAMILY) return json({ error: "non disponibile" }, 404);
      if (url.pathname.startsWith("/lego/")) return legoImage(env, url.pathname.slice(6));
      return json(await legoIndex(env));
    }
    // 🃏 schede per i bimbi: montagne del mondo, One Piece
    if (url.pathname === "/api/cards") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await cardsApi(env, url.searchParams.get("set") || ""));
    }
    // ⚡ Pokémon per i bimbi (Giochi): elenco e preferiti (anche nell'app dei miei: nessun dato privato)
    if (url.pathname === "/api/pokemon") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await pokemonApi(env));
    }
    // 🍿 prossimamente in uscita (per piattaforma) e 🔔 campanelle (in modalità ospiti le campanelle non si toccano)
    if (url.pathname === "/api/upcoming") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      if (req.method === "POST") {
        const b = await req.json().catch(() => ({}));
        if (!env.FAMILY && (await guestGet(env)).on) return json({ ok: false, msg: "👥 In modalità ospiti le campanelle non si cambiano" });
        return json(await upcomingEdit(env, { op: "bell", id: b.id }));
      }
      return json(await upcomingApi(env));
    }
    // 🔒 PIN e 👥 modalità ospiti (solo nostra)
    if (url.pathname === "/api/pin" && req.method === "POST") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const b = await req.json().catch(() => ({}));
      return json(await pinCheck(env, b.pin, "tv"));
    }
    if (url.pathname === "/api/guest") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      if (req.method === "POST") { const b = await req.json().catch(() => ({})); return json(await guestSet(env, !!b.on, b.pin, "tv")); }
      return json(await guestGet(env));
    }
    // 💶 stipendio, contratto e carriera in AOUI (solo nostra)
    if (url.pathname === "/api/stipendio") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      return json(await salaryApi(env));
    }
    // 📁 documenti dell'atleta e dati per le iscrizioni (solo nostra)
    if (url.pathname === "/api/atleta") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      return json(await athleteApi(env));
    }
    // 🌦 meteo per correre e pedalare (solo nostra)
    if (url.pathname === "/api/sportmeteo") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      return json(await sportMeteoApi(env));
    }
    // 🔧 garage auto e moto (anche per i miei, con la loro lista)
    if (url.pathname === "/api/veicoli") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await vehiclesApi(env, req));
    }
    // albo AOUI per la TV (solo la nostra)
    if (url.pathname === "/api/albo") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const d = await alboApi(env);
      return json({ at: d.at, all: d.all, mine: d.mine, job: d.job, items: (d.items || []).slice(0, 60) });
    }
    // salute per la TV (solo la nostra)
    if (url.pathname === "/api/health") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const H = await healthApi(env, url.searchParams.get("who") === "giulia" ? "giulia" : "cri");
      if (H.series) H.series = H.series.slice(-30);
      for (const k in H.metrics || {}) H.metrics[k].series = H.metrics[k].series.slice(-30);
      if (H.history) { delete H.history.running; H.history.sleep.series = []; H.history.rhr.series = []; }
      return json(H);
    }
    if (url.pathname === "/api/ext" && req.method === "POST") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const name = url.searchParams.get("name") || "";
      if (name === "voice_audio") { const r = await voiceSave(env, await req.json().catch(() => ({}))); return json(r, r.ok ? 200 : 400); }
      if (!["sports_ext", "speed_ext", "epg_ext", "topsites_ext", "prices_ext", "fun_ext", "esports_ext", "wp_ext", "wp_posts", "arpav_pollini", "arpav_hist", "seriec_ext", "cyber_ext", "utmbme_ext", "apkver_ext", "backup_ext", "garmin_ext", "garmin2_ext", "garmin_acts_ext", "garmin2_acts_ext", "garmin_runs_ext", "garmin2_runs_ext", "garmin_life_ext", "garmin_pushed"].includes(name)) return json({ error: "nome non valido" }, 400);
      const body = await req.text();
      try { JSON.parse(body); } catch (e) { return json({ error: "JSON non valido" }, 400); }
      let save = body;
      if (name === "cyber_ext") {
        // sito che ha risposto con la verifica anti-bot: tengo i controlli dell'ultima volta buona, segnati come "non ricontrollato"
        const nu = JSON.parse(body), old = (await env.KV.get("cyber_ext", "json")) || {};
        for (const s of nu.sites || []) if (s.blocked) {
          const o = (old.sites || []).find((x) => x.host === s.host);
          if (o) Object.assign(s, { ...o, blocked: true, checkedAt: o.checkedAt || old.at, ssl_days: s.ssl_days || o.ssl_days, checks: (o.checks || []).map((x) => x.what === "Certificato SSL" ? (s.checks || []).find((y) => y.what === x.what) || x : x) });
        } else s.checkedAt = nu.at;
        save = JSON.stringify(nu);
      }
      if (name === "prices_ext") {
        // carburanti non arrivati (fonte MIMIT giù o cambiata): tengo gli ultimi prezzi buoni, segnati con la loro data
        const nu = JSON.parse(save);
        if (!nu.fuel || !Object.keys(nu.fuel).length) {
          const old = (await env.KV.get("prices_ext", "json")) || {};
          if (old.fuel && Object.keys(old.fuel).length) { nu.fuel = old.fuel; nu.fuelAt = old.fuelAt || old.at; }
          else {
            const H = (await env.KV.get("fuel_hist", "json")) || {}, last = (H.days || []).slice(-1)[0];
            if (last) { nu.fuel = {}; for (const k of ["benzina", "diesel", "gpl", "metano"]) if (last[k] != null) nu.fuel[k] = { self: last[k], min: last[k + "Near"] || last[k] }; nu.fuelAt = Date.parse(last.d + "T08:00:00+01:00"); }
          }
          nu.fuelStale = true;
          save = JSON.stringify(nu);
        } else nu.fuelAt = nu.at;
        if (!nu.fuelStale) save = JSON.stringify(nu);
      }
      await env.KV.put(name, save);
      if (name === "prices_ext" && !JSON.parse(save).fuelStale) await fuelHistAppend(env, JSON.parse(save)).catch(() => {});
      const meta = (await env.KV.get("extmeta", "json")) || {};
      meta[name] = Date.now();
      await env.KV.put("extmeta", JSON.stringify(meta));
      return json({ ok: true, bytes: body.length });
    }

    // ---- guida TV (canali in chiaro) e calendario di casa (compleanni, eventi, turni di Giulia, scadenze)
    // dati preparati da GitHub (siti più visitati, carburanti e costi, svago): pubblici, nessun dato personale
    if (url.pathname === "/api/data") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const name = url.searchParams.get("name") || "";
      if (!["topsites", "prices", "fun", "esports", "wp", "seriec", "cyber", "utmbme"].includes(name)) return json({ error: "nome non valido" }, 400);
      // WordPress (programmati, bozze): solo per Cri, non nell'app dei genitori
      if ((name === "wp" || name === "cyber" || name === "utmbme") && env.FAMILY) return json({ error: "non disponibile" }, 404);
      return json((await env.KV.get(name + "_ext", "json")) || {});
    }

    // chi sono su internet: IP pubblico, operatore e città visti da Cloudflare (per la scheda Cyber sicurezza; solo mia)
    // ---- Steam: il mio profilo, giochi recenti e più giocati (solo mio; la chiave sta nei secret)
    if (url.pathname === "/api/csservers") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      return json(await csServers(env));
    }

    if (url.pathname === "/api/steam") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      return json(await steamApi(env));
    }

    // ---- visitatori di thesingletracks.com giorno per giorno (archivio che non si perde)
    if (url.pathname === "/api/visits") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const log = (await env.KV.get("visits_log", "json")) || { days: {} };
      return json({ at: log.at || 0, days: Object.entries(log.days || {}).sort().map(([d, v]) => ({ d, users: v[0], views: v[1] })) });
    }

    // ---- versione dell'app sul server (per l'aggiornamento dalla TV)
    if (url.pathname === "/api/version") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const v = (await env.KV.get("apkver_ext", "json")) || {};
      return json({ code: v.code || 0, at: v.at || 0, notes: v.notes || "" });
    }

    // ---- stato dei dati: quando si è aggiornata ogni fonte, e i lavori automatici su GitHub
    if (url.pathname === "/api/status") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await dataStatus(env, url.searchParams.get("fresh") === "1"));
    }

    // ---- backup dei miei dati (lo scarica GitHub una volta a settimana e lo salva cifrato)
    if (url.pathname === "/api/backup") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      // tutti i miei dati (stesso elenco del backup dal PC: niente cache rigenerabili, niente segreti)
      return json({ at: Date.now(), data: await collectAll(env) });
    }

    // 💾 stato dei backup per la TV (Impostazioni)
    if (url.pathname === "/api/backup-info") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const L = await autoListApi(env);
      return json({ manual: L.manual, auto: L.info, copies: L.assets.length, last: L.assets[0] || null });
    }
    if (url.pathname === "/api/whoami") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const cf = req.cf || {};
      return json({ ip: req.headers.get("cf-connecting-ip") || "", isp: cf.asOrganization || "", asn: cf.asn || 0, city: cf.city || "", country: cf.country || "", colo: cf.colo || "", tls: cf.tlsVersion || "", http: cf.httpProtocol || "" });
    }

    // controllo del firewall di casa: provo dall'esterno le porte più a rischio sul NOSTRO IP pubblico (solo il mio, solo chi chiama)
    if (url.pathname === "/api/portscan") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      const ip = req.headers.get("cf-connecting-ip") || "";
      const cached = await env.KV.get("portscan:" + ip, "json");
      if (cached && Date.now() - cached.at < 30 * 60000) return json(cached);
      return json(await portScan(ip, env));
    }

    // ---- farmacie di turno (Federfarma Verona) e pizzerie di casa
    if (url.pathname === "/api/pharmacies") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const lat = +url.searchParams.get("lat") || 45.43, lon = +url.searchParams.get("lon") || 11.04;
      return json(await pharmacies(env, lat, lon));
    }
    if (url.pathname === "/api/city") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await cityApi(env, !!env.FAMILY));
    }
    if (url.pathname === "/api/tornado") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await tornadoApi(env));
    }
    if (url.pathname === "/api/hotflights") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await hotFlightsApi(env));
    }
    if (url.pathname === "/api/world") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await worldApi(env));
    }
    if (url.pathname === "/api/trains") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      return json(await trainsApi(env, url.searchParams.get("st") || "pn"));
    }
    if (url.pathname === "/api/pizze") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const pz = (await env.KV.get("pizze", "json")) || { list: [] };
      for (const x of pz.list || []) if (MENUS[x.name]) x.menu = MENUS[x.name];
      const ORD = ["🍕 Pizzerie", "🥡 Cinese e sushi", "🍽 Ristoranti e locali", "🥩 Macellerie e spacci", "🛒 Supermercati"];
      const ci = (x) => { const i = ORD.indexOf(x.cat || "🍕 Pizzerie"); return i < 0 ? 99 : i; };
      pz.list = (pz.list || []).map((x, i) => [x, i]).sort((a, b) => ci(a[0]) - ci(b[0]) || a[1] - b[1]).map((x) => x[0]);
      return json(pz);
    }

    if (url.pathname === "/api/air") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      if (url.searchParams.get("live")) return json(await airLive(url.searchParams.get("live")));
      return json(await airLog(env));
    }

    // bollette di casa (solo mia): tariffe bloccate e confronto col mercato
    if (url.pathname === "/api/energy") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const mine = env.FAMILY ? {} : (await env.KV.get("energy", "json")) || {}; // genitori: solo i prezzi di mercato, niente le nostre bollette
      const p = (await env.KV.get("prices_ext", "json")) || {};
      const ttf = (p.costs || []).find((c) => c.name.startsWith("Gas TTF"));
      return json({ at: Date.now(), mine, power: p.power || null, ttf: ttf || null, costs: p.costs || [] });
    }

    if (url.pathname === "/api/kitchen" || url.pathname === "/api/wine") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      if (url.pathname === "/api/wine") { const w = await wineApi(env); return json(env.FAMILY ? { at: w.at, cellar: [], guide: w.guide } : w); } // genitori: niente la mia cantina
      const k = await kitchenApi(env, url.searchParams.get("fresh") === "1");
      // genitori: niente segni sugli allergeni (sono miei) e niente le mie ricette
      if (env.FAMILY) return json({ at: k.at, daily: k.daily.map(({ egg, milk, ...r }) => ({ ...r, ingredients: (r.ingredients || []).map((i) => ({ t: i.t })) })), mine: [], safe: k.safe || [] }); // la sezione senza uova e lattosio serve per cucinare per Cri
      return json(k);
    }

    // ---- giochi della TV: giocatori e classifiche (condivise fra le due TV)
    if (url.pathname === "/api/games") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const GAMES = ["breakout", "blocks", "snake", "g2048", "astro", "mancala"];
      const g = (await env.KV.get("games", "json")) || {};
      const players = Array.isArray(g.players) && g.players.length ? g.players : ["Ospite 1", "Ospite 2", "Ospite 3"];
      const top = g.top || {};
      if (req.method === "POST") {
        let b = {};
        try { b = await req.json(); } catch { return json({ error: "json" }, 400); }
        const score = Math.floor(+b.score || 0);
        if (!GAMES.includes(b.game) || !players.includes(b.player) || !(score > 0) || score > 10000000) return json({ error: "dati non validi" }, 400);
        const list = (top[b.game] || []).concat([{ p: b.player, s: score, at: Date.now(), tv: env.FAMILY ? "genitori" : "casa" }]);
        list.sort((x, y) => y.s - x.s);
        top[b.game] = list.slice(0, 40);
        await env.KV.put("games", JSON.stringify({ ...g, players, top }));
        const rank = top[b.game].findIndex((x) => x.p === b.player && x.s === score) + 1;
        return json({ ok: true, rank, players, top });
      }
      return json({ at: Date.now(), players, top });
    }

    if (url.pathname === "/api/epg" || url.pathname === "/api/calendar") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      if (url.pathname === "/api/epg") return json((await env.KV.get("epg_ext", "json")) || { channels: [] });
      const cal = (await env.KV.get("calendar", "json")) || {};
      // versione genitori: compleanni, eventi di famiglia e turni di Giulia (per il nipote); niente scadenze personali
      // torte di compleanno della famiglia (giorni "MM-GG", nel KV "torte"): la home le disegna accanto all'orologio
      const cakes = (await env.KV.get("torte", "json")) || [];
      const rings = (await env.KV.get("fedi", "json")) || []; // anniversario di matrimonio: due fedi accanto all'orologio
      const votes = (await env.KV.get("voti", "json")) || []; // elezioni: conto alla rovescia sulla TV dalla settimana prima
      const todayR = new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(new Date());
      const announce = ((await env.KV.get("annunci", "json")) || []).filter((x) => x && x.date === todayR); // 🎉 notizie belle del giorno, in Home anche dai genitori
      const memorials = (await env.KV.get("ricordi", "json")) || []; // 🕯 in ricordo (es. un nonno): tortina con candelina, niente auguri né Telegram
      if (env.FAMILY) {
        // genitori: anche i turni di Cri (cartiera/ospedale) e la scuola di Edo con il menù
        const mineF = await myShifts(env, new Date(Date.now() + 3600e3).toISOString().slice(0, 10)).catch(() => null);
        const schoolF = schoolSummary(await getSchool(env).catch(() => null));
        return json({ at: Date.now(), birthdays: cal.birthdays || [], events: (cal.events || []).filter((e) => e && e.family !== false), shifts: cal.shifts || {}, deadlines: [], cakes, rings, votes, memorials, announce, mine: mineF, school: schoolF });
      }
      const dl = (await env.KV.get("deadlines", "json")) || [];
      if ((await guestGet(env)).on) {
        // 👥 ospiti: calendario e turni restano (es. la mamma di Giulia vede i turni), ma niente visite mediche né scadenze
        const PRIVATE = /dentist|medic|visita|esam[ei]|analisi|prelievo|terapi|fisio|ginecolog|oculist|dermatolog|cardiolog|psicolog|odontoiatr|ortodont|vaccin|ecografi|radiograf|risonanz|tac\b|specialist|farmac|bite\b|avvocat|notaio|banca|mutuo/i;
        return json({ at: Date.now(), guest: true, birthdays: cal.birthdays || [], events: (cal.events || []).filter((e) => e && !e.private && !PRIVATE.test((e.title || "") + " " + (e.note || "") + " " + (e.place || ""))), shifts: cal.shifts || {}, cakes, rings, votes, memorials, announce, school: null, mine, deadlines: [] });
      }
      const school = schoolSummary(await getSchool(env).catch(() => null));
      const mine = await myShifts(env, new Date(Date.now() + 3600e3).toISOString().slice(0, 10)).catch(() => null);
      return json({ at: Date.now(), ...cal, cakes, rings, votes, memorials, announce, school, mine, deadlines: enrichDeadlines(dl).map((d) => ({ title: d.title, date: d.date, next: d.next || d.date, days: d.days, group: d.group || "" })) });
    }

    // ---- app iPhone (MOOT News): service worker, lettore, notifiche, bot Telegram
    if (url.pathname === "/app-sw.js") return new Response(swScript(), { headers: { "content-type": "text/javascript; charset=utf-8", "cache-control": "no-cache", "service-worker-allowed": "/" } });
    if (url.pathname.startsWith("/tg/") && req.method === "POST") {
      if (!(await isHook(env, url.pathname, req.headers.get("x-telegram-bot-api-secret-token")))) return new Response("no", { status: 404 });
      const upd = await req.json().catch(() => null);
      ctx.waitUntil(telegramUpdate(env, upd, { pharmacies: (lat, lon) => pharmacies(env, lat, lon), giulia: () => giuliaBriefing(env, { pharmacies: (lat, lon) => pharmacies(env, lat, lon) }) }).catch((e) => console.log("tg", e)));
      return new Response("ok");
    }
    if (url.pathname === "/api/read" || url.pathname.startsWith("/api/push/")) {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY || env.FAMILY) return json({ error: "unauthorized" }, 401);
      try {
        if (url.pathname === "/api/read") {
          const u = url.searchParams.get("url") || "";
          if (!/^https?:\/\//.test(u)) return json({ error: "url non valido" }, 400);
          return json(await readArticle(env, u));
        }
        if (url.pathname === "/api/push/key") return json({ key: await pushPublicKey(env), telegram: await tgInfo(env).catch(() => ({ configured: false })) });
        if (url.pathname === "/api/push/subscribe" && req.method === "POST") return json({ ok: true, n: await pushSubscribe(env, await req.json()) });
        if (url.pathname === "/api/push/test" && req.method === "POST") return json({ ok: true, sent: await pushTest(env) });
      } catch (e) { return json({ error: String(e.message || e) }, 502); }
      return json({ error: "not found" }, 404);
    }
    if (url.pathname === "/app" || url.pathname === "/app/manifest.webmanifest" || url.pathname === "/api/news") {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY) return new Response("Non autorizzato", { status: 401 });
      if (url.pathname === "/app") return new Response(env.FAMILY ? appHtml(key) : appPage(key), { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
      if (url.pathname === "/app/manifest.webmanifest") return new Response(manifest(key), { headers: { "content-type": "application/manifest+json" } });
      // risposta immediata con l'ultima versione salvata; se è vecchia la aggiorno in sottofondo
      const topic = url.searchParams.get("topic") || "Per te";
      if (url.searchParams.get("fresh") === "1") return json(await newsApi(env, topic, true));
      const saved = await env.KV.get("news:" + topic, "json");
      if (saved && saved.items && saved.items.length) {
        if (Date.now() - saved.at > 6 * 60000) ctx.waitUntil(newsApi(env, topic, true).catch(() => {}));
        return json(saved);
      }
      return json(await newsApi(env, topic));
    }

    if (url.pathname === "/api/traffic" || url.pathname === "/api/gaming" || url.pathname === "/api/utmb" || url.pathname === "/api/sports" || url.pathname === "/api/sitehealth" || url.pathname === "/api/editorial") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      // risposta immediata con l'ultima versione salvata, aggiornamento in sottofondo
      const kind = url.pathname.slice(5);
      const run = () => (kind === "traffic" ? trafficApi(env, true) : kind === "gaming" ? gamingApi(env, true) : kind === "sports" ? sportsApi(env)
        : kind === "sitehealth" ? siteHealth(env) : kind === "editorial" ? editorial(env) : utmbApi(env));
      const saved = await env.KV.get("fast:" + kind, "json");
      const maxAge = { traffic: 3, gaming: 8, sports: 60, sitehealth: 360, editorial: 10 }[kind] * 60000 || 20 * 60000;
      const refreshSave = async () => { const v = await run(); await env.KV.put("fast:" + kind, JSON.stringify(v), { expirationTtl: 3 * 86400 }); return v; };
      // UTMB: date di iscrizione e sorteggio di Chamonix (D1 "utmb_lottery", aggiornate a mano o dal guardiano)
      const plus = async (v) => kind === "utmb" && v && !v.error ? { ...v, lottery: await env.KV.get("utmb_lottery", "json") } : v;
      if (saved && !url.searchParams.get("fresh")) {
        if (Date.now() - (saved.at || 0) > maxAge) ctx.waitUntil(refreshSave().catch((e) => console.log("refresh " + kind, e)));
        return json(await plus(saved));
      }
      try { return json(await plus(await refreshSave())); } catch (e) { return saved ? json(await plus(saved)) : json({ error: String(e.message || e) }, 500); }
    }

    // ---- Garage: bici, km e manutenzione (pagina dal telefono)
    if (url.pathname.startsWith("/impostazioni/garage")) {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY) return new Response("Non autorizzato", { status: 401 });
      const g = (await env.KV.get("garage", "json")) || { bikes: [] };
      const st = (await env.KV.get("state", "json")) || {};
      const bk = st.strava && st.strava.bike;
      if (url.pathname === "/impostazioni/garage/api" && req.method === "POST") {
        const b = await req.json().catch(() => ({}));
        const today = new Date().toISOString().slice(0, 10);
        const cur = buildGarage(g, bk);
        if (b.action === "save") {
          let x = g.bikes.find((y) => y.id === b.id);
          if (!x) { x = { id: crypto.randomUUID().slice(0, 8), log: [], since: today }; g.bikes.push(x); }
          for (const f of ["name", "model", "year", "size", "notes", "stravaId", "type"]) if (b[f] !== undefined) x[f] = String(b[f]).slice(0, 200);
          if (b.km !== undefined && b.km !== "") { x.baseKm = Math.max(0, parseFloat(String(b.km).replace(",", ".")) || 0); x.baseDate = today; }
        } else if (b.action === "done") {
          const x = g.bikes.find((y) => y.id === b.id);
          const c = cur.find((y) => y.id === b.id);
          if (x) { x.log = x.log || []; x.log.push({ k: String(b.k).slice(0, 30), what: String(b.what || "").slice(0, 120), km: c ? c.km : 0, date: b.date && /^\d{4}-\d{2}-\d{2}$/.test(b.date) ? b.date : today, note: String(b.note || "").slice(0, 200) }); }
        } else if (b.action === "dellog") {
          const x = g.bikes.find((y) => y.id === b.id);
          if (x && x.log) { const i = x.log.findIndex((l) => l.k === b.k && l.date === b.date && l.km === +b.km); if (i >= 0) x.log.splice(i, 1); }
        } else if (b.action === "delete") {
          g.bikes = g.bikes.filter((y) => y.id !== b.id);
        }
        await env.KV.put("garage", JSON.stringify(g));
        return json({ ok: true, garage: buildGarage(g, bk) });
      }
      const data = { garage: buildGarage(g, bk), raw: g.bikes, strava: ((bk && bk.bikes) || []).map((x) => ({ id: x.id, name: x.name, km: x.km })), service: SERVICE };
      return new Response(garageHtml(key, data), { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
    }

    // ---- Album per il salvaschermo: foto caricate dal PC o dal telefono (album separati per le due TV)
    if (url.pathname.startsWith("/impostazioni/album") || url.pathname === "/api/album" || url.pathname.startsWith("/album/")) {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY) return new Response("Non autorizzato", { status: 401 });
      const pre = env.FAMILY ? "albumg" : "album";
      const idx = (await env.KV.get(pre + "_index", "json")) || [];
      if (url.pathname.startsWith("/album/") && url.pathname !== "/album/active") {
        const id = url.pathname.slice(7).replace(/[^a-z0-9]/g, "");
        const { value, metadata } = await env.KV.getWithMetadata(pre + ":" + id, "arrayBuffer");
        if (!value) return new Response("non trovata", { status: 404 });
        return new Response(value, { headers: { "content-type": metadata?.type || "image/jpeg", "cache-control": "private, max-age=2592000, immutable" } });
      }
      if (url.pathname === "/api/album") return json(env.FAMILY ? { at: Date.now(), photos: idx } : await saverList(env));
      if (url.pathname === "/album/active" && req.method === "POST" && !env.FAMILY) return json(await saverEdit(env, { op: "active", active: String(((await req.json().catch(() => ({}))) || {}).active || "") }));
      if (url.pathname === "/impostazioni/album/api" && req.method === "POST") {
        const ct = req.headers.get("content-type") || "";
        if (ct.startsWith("image/")) {
          if (idx.length >= 300) return json({ error: "album pieno (300 foto): cancellane qualcuna" }, 400);
          const buf = await req.arrayBuffer();
          if (buf.byteLength < 1000 || buf.byteLength > 1.8 * 1024 * 1024) return json({ error: "foto troppo grande" }, 400);
          const id = Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
          await env.KV.put(pre + ":" + id, buf, { metadata: { type: ct } });
          idx.push({ id, at: Date.now(), name: (url.searchParams.get("name") || "").slice(0, 60) });
          await env.KV.put(pre + "_index", JSON.stringify(idx));
          return json({ ok: true, id, count: idx.length });
        }
        const b = await req.json().catch(() => ({}));
        const ids = b.op === "delAll" ? idx.map((x) => x.id) : b.op === "del" ? [String(b.id || "")] : [];
        for (const id of ids) await env.KV.delete(pre + ":" + id);
        const left = idx.filter((x) => !ids.includes(x.id));
        await env.KV.put(pre + "_index", JSON.stringify(left));
        return json({ ok: true, count: left.length });
      }
      return new Response(albumHtml(key, idx), { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
    }

    // ---- Dal telefono: calendario, turni di Giulia, compleanni (anche i genitori, solo i loro eventi) e cantina (solo mia)
    if (url.pathname.startsWith("/impostazioni/calendario") || url.pathname.startsWith("/impostazioni/cantina")) {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY) return new Response("Non autorizzato", { status: 401 });
      const fam = !!env.FAMILY;
      if (url.pathname.startsWith("/impostazioni/cantina") && fam) return new Response("Non disponibile", { status: 404 });
      if (url.pathname.endsWith("/api") && req.method === "POST") {
        const b = await req.json().catch(() => ({}));
        const str = (v, n = 120) => String(v ?? "").trim().slice(0, n);
        const isDate = (d) => /^\d{4}-\d{2}-\d{2}$/.test(d);
        if (url.pathname.startsWith("/impostazioni/cantina")) {
          const cel = (await env.KV.get("cellar", "json")) || [];
          if (b.op === "qty") { const w = cel.find((x) => x.id === b.id); if (w) w.qty = Math.max(0, Math.min(999, (+w.qty || 0) + (+b.d || 0))); }
          if (b.op === "del") { const i = cel.findIndex((x) => x.id === b.id); if (i >= 0) cel.splice(i, 1); }
          if (b.op === "add" && str(b.name)) cel.push({ id: "w" + Date.now().toString(36), name: str(b.name), producer: str(b.producer), year: +b.year || 0, region: str(b.region), value: str(b.value, 40), qty: Math.max(1, +b.qty || 1), drink: str(b.drink, 80) });
          await env.KV.put("cellar", JSON.stringify(cel));
          return json({ ok: true, cellar: cel });
        }
        const cal = (await env.KV.get("calendar", "json")) || {};
        cal.events = cal.events || []; cal.birthdays = cal.birthdays || []; cal.shifts = cal.shifts || { who: "Giulia", days: {} }; cal.shifts.days = cal.shifts.days || {};
        if (b.op === "addEvent" && isDate(b.date) && str(b.title)) cal.events.push({ date: b.date, title: str(b.title), ...(fam ? { by: "genitori" } : b.family === false ? { family: false } : {}) });
        if (b.op === "delEvent") {
          const i = cal.events.findIndex((e) => e.date === b.date && e.title === b.title && (!fam || e.by === "genitori"));
          if (i >= 0) cal.events.splice(i, 1);
        }
        if (!fam && b.op === "setShift" && isDate(b.date)) { if (str(b.text, 40)) cal.shifts.days[b.date] = str(b.text, 40); else delete cal.shifts.days[b.date]; }
        if (!fam && b.op === "addBday" && /^\d{2}-\d{2}$/.test(b.md) && str(b.name)) cal.birthdays.push({ md: b.md, name: str(b.name), ...(+b.year ? { year: +b.year } : {}), ...(b.kind === "anniversary" ? { kind: "anniversary" } : {}) });
        if (!fam && b.op === "delBday") { const i = cal.birthdays.findIndex((x) => x.md === b.md && x.name === b.name); if (i >= 0) cal.birthdays.splice(i, 1); }
        cal.birthdays.sort((x, y) => x.md.localeCompare(y.md));
        cal.events.sort((x, y) => x.date.localeCompare(y.date));
        await env.KV.put("calendar", JSON.stringify(cal));
        return json({ ok: true });
      }
      const page = url.pathname.startsWith("/impostazioni/cantina") ? "cantina" : "calendario";
      const data = page === "cantina" ? { cellar: (await env.KV.get("cellar", "json")) || [] } : (await env.KV.get("calendar", "json")) || {};
      if (fam && page === "calendario") { data.birthdays = data.birthdays || []; data.shifts = { days: {} }; }
      return new Response(phoneEditHtml(page, key, data, fam), { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
    }

    // ---- Impostazioni dal telefono: VO2max a mano, foto per lo sfondo della TV
    if (url.pathname === "/sfondo" || url.pathname.startsWith("/impostazioni")) {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY) return new Response("Non autorizzato", { status: 401 });
      const manual = (await env.KV.get("manual", "json")) || { vo2max: 51, vo2maxDate: "2026-12-06" };
      if (url.pathname === "/sfondo") {
        const { value, metadata } = await env.KV.getWithMetadata(url.searchParams.get("k") === "giochi" ? "games_bg_img" : "wallpaper_img", "arrayBuffer");
        if (!value) return new Response("nessuna foto", { status: 404 });
        return new Response(value, { headers: { "content-type": metadata?.type || "image/jpeg", "cache-control": "private, max-age=86400" } });
      }
      if (url.pathname === "/impostazioni/foto" && req.method === "POST") {
        const buf = await req.arrayBuffer();
        if (buf.byteLength < 1000 || buf.byteLength > 8 * 1024 * 1024) return json({ error: "foto troppo grande (max 8 MB)" }, 400);
        await env.KV.put("wallpaper_img", buf, { metadata: { type: req.headers.get("content-type") || "image/jpeg" } });
        manual.wallpaperAt = Date.now();
        await env.KV.put("manual", JSON.stringify(manual));
        return json({ ok: true });
      }
      if (url.pathname === "/impostazioni/codice" && req.method === "POST") {
        const b = await req.json().catch(() => ({}));
        // codice lungo e casuale (impossibile da indovinare): 16 caratteri
        const pin = [...crypto.getRandomValues(new Uint8Array(16))].map((b) => "abcdefghijkmnpqrstuvwxyz23456789"[b % 32]).join("");
        const c = { pin, name: b.per === "casa" ? "apk" : "apk_genitori", exp: Date.now() + 48 * 3600000 };
        await env.KV.put("tmpdl:" + pin, JSON.stringify(c), { expirationTtl: 48 * 3600 });
        return json({ ok: true, url: `${url.origin}/t/${pin}`, exp: c.exp, per: b.per === "casa" ? "casa" : "genitori" });
      }
      if (url.pathname === "/impostazioni/api" && req.method === "POST") {
        const b = await req.json().catch(() => ({}));
        const v = parseFloat(String(b.vo2max || "").replace(",", "."));
        if (v > 15 && v < 95) { manual.vo2max = v; manual.vo2maxDate = new Date().toISOString().slice(0, 10); }
        if (b.vo2max === "") { delete manual.vo2max; }
        await env.KV.put("manual", JSON.stringify(manual));
        return json({ ok: true });
      }
      const st = (await env.KV.get("state", "json")) || {};
      const gv = st.garmin?.vo2max;
      const esc = (t) => String(t ?? "").replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
      return new Response(`<!doctype html><html lang="it"><head><meta charset="utf-8"><meta name="referrer" content="no-referrer"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Impostazioni · MOOT LAB</title><style>html{background:#0a1020}body{font-family:-apple-system,system-ui,sans-serif;background:#0a1020;color:#eef;margin:0 auto;padding:18px;max-width:560px}
.c{background:#131d36;border-radius:14px;padding:14px;margin:12px 0}h1{font-size:22px}h2{font-size:16px;margin:0 0 8px}p{color:#9fb0cc;font-size:14px}
input{background:#0a1020;color:#fff;border:1px solid #2b3b5c;border-radius:8px;padding:10px;font-size:16px;width:100%;box-sizing:border-box}
button{background:#7cc0ff;color:#000;border:0;border-radius:10px;padding:11px 14px;font-size:15px;font-weight:700;margin-top:8px}#m{color:#3ddc97}</style></head><body>
<h1>⚙️ Impostazioni MOOT LAB</h1><div id="m"></div>
<div class="c"><h2>📲 Codice per installare l'app</h2><p>Crea un link valido <b>48 ore</b> (senza la tua chiave). Poi incollalo su <a style="color:#7cc0ff" href="https://go.aftvnews.com/" target="_blank">go.aftvnews.com</a>: ti dà un codice di poche cifre da scrivere in Downloader.</p>
<button onclick="cod('genitori')">Versione genitori</button> <button onclick="cod('casa')" style="background:#2a2f38;color:#eef">Versione nostra</button><p id="cd" style="word-break:break-all;color:#eef"></p></div>
<script>let LU="";async function cod(p){const r=await fetch("/impostazioni/codice?key="+encodeURIComponent(${JSON.stringify(key)}),{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({per:p})});const j=await r.json();LU=j.url;document.getElementById("cd").innerHTML="Link ("+j.per+", valido fino a "+new Date(j.exp).toLocaleString("it-IT")+"):<br><b>"+j.url+"</b>";document.getElementById("cp").style.display="inline-block"}
function cpy(b){navigator.clipboard.writeText(LU);b.textContent="✓ Copiato"}</script><button id="cp" style="display:none" onclick="cpy(this)">Copia link</button>
<div class="c"><h2>📷 Foto per il salvaschermo</h2><p>Carica una cartella intera di foto dal PC o le foto del telefono: girano sulla TV quando è ferma.</p><a href="/impostazioni/album?key=${encodeURIComponent(key)}"><button>Apri l'album</button></a></div>
<div class="c"><h2>📅 Calendario e turni</h2><p>Eventi, turni di Giulia, compleanni e anniversari: si vedono subito sulla TV.</p><a href="/impostazioni/calendario?key=${encodeURIComponent(key)}"><button>Apri il calendario</button></a></div>
<div class="c"><h2>🍷 La mia cantina</h2><p>Aggiungi bottiglie, cambia le quantità quando ne apri una.</p><a href="/impostazioni/cantina?key=${encodeURIComponent(key)}"><button>Apri la cantina</button></a></div>
<div class="c"><h2>🚲 Il mio garage</h2><p>Bici, km e manutenzione (catena, freni, copertoni, tagliando).</p><a href="/impostazioni/garage?key=${encodeURIComponent(key)}"><button>Apri il garage</button></a></div>
<div class="c"><h2>🫁 VO₂max</h2><p>${gv ? "Da Garmin (automatico): <b>" + esc(gv) + "</b>. Il valore a mano serve solo se Garmin non lo manda." : "Garmin non lo sta mandando in automatico: inserisci qui quello che vedi in Garmin Connect → Report → VO₂ Max."}</p>
<input id="v" inputmode="decimal" value="${esc(manual.vo2max ?? "")}" placeholder="es. 51"><p>Ultimo inserito: ${esc(manual.vo2maxDate || "-")}</p><button onclick="sv()">Salva VO₂max</button></div>
<div class="c"><h2>🖼 Sfondo della TV</h2><p>Scegli una foto: sulla TV seleziona poi lo sfondo <b>"Foto mia"</b> (⚙️ Impostazioni). Max 8 MB.</p>
<input type="file" id="f" accept="image/*"><button onclick="up()">Carica foto</button>${manual.wallpaperAt ? '<p>Foto attuale:</p><img src="/sfondo?key=' + encodeURIComponent(key) + "&t=" + manual.wallpaperAt + '" style="width:100%;border-radius:10px">' : ""}</div>
<script>const K=new URLSearchParams(location.search).get("key");const m=t=>document.getElementById("m").textContent=t;
async function sv(){await fetch("/impostazioni/api?key="+encodeURIComponent(K),{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify({vo2max:document.getElementById("v").value})});m("✓ VO₂max salvato");}
async function up(){const f=document.getElementById("f").files[0];if(!f)return m("Scegli prima una foto");m("Carico…");
const img=await createImageBitmap(f);const sc=Math.min(1,1920/img.width,1080/img.height);const cv=document.createElement("canvas");cv.width=img.width*sc;cv.height=img.height*sc;cv.getContext("2d").drawImage(img,0,0,cv.width,cv.height);
const b=await new Promise(r=>cv.toBlob(r,"image/jpeg",.85));const r=await fetch("/impostazioni/foto?key="+encodeURIComponent(K),{method:"POST",headers:{"content-type":"image/jpeg"},body:b});m(r.ok?"✓ Foto caricata: sulla TV scegli lo sfondo Foto mia":"Errore nel caricamento");setTimeout(()=>location.reload(),1500)}</script></body></html>`, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "no-store" } });
    }

    if (url.pathname === "/api/markets") {
      if (!env.APP_KEY || req.headers.get("X-App-Key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const cached = await env.KV.get("markets", "json");
      if (cached && cached.eurusd !== undefined && Date.now() - cached.at < 5 * 60000) return json(cached);
      const fresh = await markets();
      if (fresh.items.some((i) => i.price)) await env.KV.put("markets", JSON.stringify(fresh));
      return json(fresh.items.some((i) => i.price) || !cached ? fresh : cached);
    }

    if (url.pathname === "/netatmo/connect") {
      if (url.searchParams.get("key") !== env.APP_KEY) return new Response("Aggiungi ?key=LA_TUA_APP_KEY", { status: 401 });
      if (!env.NETATMO_CLIENT_ID) return new Response("Manca NETATMO_CLIENT_ID nei secret di GitHub", { status: 400 });
      const redirect = `${url.origin}/netatmo/callback`;
      return Response.redirect(`https://api.netatmo.com/oauth2/authorize?client_id=${encodeURIComponent(env.NETATMO_CLIENT_ID.trim())}&redirect_uri=${encodeURIComponent(redirect)}&scope=read_thermostat&state=${encodeURIComponent(env.APP_KEY)}`, 302);
    }
    if (url.pathname === "/netatmo/callback") {
      if (url.searchParams.get("state") !== env.APP_KEY) return new Response("Richiesta non valida", { status: 401 });
      const body = new URLSearchParams({ grant_type: "authorization_code", client_id: env.NETATMO_CLIENT_ID.trim(), client_secret: (env.NETATMO_CLIENT_SECRET || "").trim(), code: url.searchParams.get("code") || "", redirect_uri: `${url.origin}/netatmo/callback`, scope: "read_thermostat" });
      const r = await fetch("https://api.netatmo.com/oauth2/token", { method: "POST", body });
      const t = await r.json().catch(() => ({}));
      if (!t.refresh_token) return new Response("Errore Netatmo: " + JSON.stringify(t), { status: 400 });
      await env.KV.put("netatmo_refresh", t.refresh_token);
      ctx.waitUntil(run(env, false));
      return new Response("<h2>Netatmo collegato ✔</h2><p>Tra qualche minuto le temperature compaiono nella pagina Casa della TV.</p>", { headers: { "content-type": "text/html; charset=utf-8" } });
    }

    if (url.pathname === "/p") {
      const key = req.headers.get("X-App-Key") || url.searchParams.get("key");
      if (!env.APP_KEY || key !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      let target;
      try { target = new URL(url.searchParams.get("u")); } catch { return json({ error: "bad url" }, 400); }
      const ttl = PROXY_HOSTS[target.hostname];
      if (target.protocol !== "https:" || ttl === undefined) return json({ error: "host non consentito" }, 403);
      const r = await fetch(target.toString(), {
        headers: { "user-agent": "Mozilla/5.0 (Linux; Android 11) AppleWebKit/537.36 Chrome/120 Safari/537.36", "accept-language": "it-IT,it;q=0.9" },
        cf: { cacheTtl: ttl, cacheEverything: true },
      });
      const h = new Headers();
      h.set("content-type", r.headers.get("content-type") || "application/octet-stream");
      if (r.headers.get("last-modified")) h.set("last-modified", r.headers.get("last-modified"));
      h.set("cache-control", "no-store");
      return new Response(r.body, { status: r.status, headers: h });
    }

    if (url.pathname === "/api/refresh") {
      if (url.searchParams.get("key") !== env.APP_KEY) return json({ error: "unauthorized" }, 401);
      const s = await run(env, true);
      return json(publicState(s));
    }

    // APK sempre aggiornato per la TV (app Downloader): /tv/<APP_KEY>.apk
    if (url.pathname.startsWith("/tv/") && url.pathname.endsWith(".apk")) {
      const k = decodeURIComponent(url.pathname.slice(4, -4));
      if (!env.APP_KEY || k !== env.APP_KEY) return new Response("Non trovato", { status: 404 });
      // prima la copia cifrata su GitHub (nessun limite di scritture), poi quella vecchia su KV
      let apk = await apkFromGitHub(env, env.FAMILY ? "apk_genitori" : "apk").catch(() => null);
      if (!apk) apk = await env.KV.get(env.FAMILY ? "apk_genitori" : "apk", "arrayBuffer");
      if (!apk) return new Response("APK non ancora caricato", { status: 404 });
      return new Response(apk, { headers: { "content-type": "application/vnd.android.package-archive", "content-disposition": 'attachment; filename="MOOT-LAB-TV' + (env.FAMILY ? "-genitori" : "") + '.apk"', "cache-control": "no-store" } });
    }

    if (url.pathname === "/strava/connect") {
      if (url.searchParams.get("key") !== env.APP_KEY) return new Response("Aggiungi ?key=LA_TUA_APP_KEY", { status: 401 });
      const redirect = `${url.origin}/strava/callback`;
      const auth = `https://www.strava.com/oauth/authorize?client_id=${sid(env)}&response_type=code&redirect_uri=${encodeURIComponent(redirect)}&approval_prompt=auto&scope=read,activity:read_all,profile:read_all&state=${encodeURIComponent(env.APP_KEY)}`;
      return Response.redirect(auth, 302);
    }

    if (url.pathname === "/strava/callback") {
      if (url.searchParams.get("state") !== env.APP_KEY) return new Response("Richiesta non valida", { status: 401 });
      const code = url.searchParams.get("code");
      const r = await fetch("https://www.strava.com/oauth/token", {
        method: "POST",
        headers: { "content-type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ client_id: sid(env), client_secret: ssec(env), code, grant_type: "authorization_code" }),
      });
      const t = await r.json();
      if (!t.refresh_token) return new Response("Errore Strava: " + JSON.stringify(t), { status: 500 });
      const sk = env.FAMILY ? "strava_refresh_family" : "strava_refresh";
      await env.KV.put(sk, t.refresh_token);
      const state = (await env.KV.get("state", "json")) || {};
      if (env.FAMILY) state.stravaFamily = await strava(env, sk).catch((e) => ({ error: String(e) }));
      else state.strava = await strava(env).catch((e) => ({ error: String(e) }));
      await env.KV.put("state", JSON.stringify(state));
      return new Response("<h2>Strava collegato ✔</h2><p>Puoi chiudere questa pagina: la TV mostrerà le tue corse.</p>", { headers: { "content-type": "text/html; charset=utf-8" } });
    }

    return new Response("MOOT LAB TV backend attivo", { headers: { "content-type": "text/plain; charset=utf-8" } });
  },

  async scheduled(event, env, ctx) {
    env = withStore(env);
    if (event.cron === "* * * * *") {
      // ogni minuto: partita del Verona (gol in tempo reale) e notizie sempre fresche
      ctx.waitUntil(Promise.all([linkTick(env, tgSend).catch((e) => console.log("coach", e)), reminderTick(env, tgSend).catch((e) => console.log("promemoria", e)), watchTick(env, tgSend).catch((e) => console.log("promemoria tv", e)), hellasLive(env).catch((e) => console.log("hellas", e)), warmNews(env).catch((e) => console.log("news", e)), airWatch(env).catch((e) => console.log("air", e))]));
      return;
    }
    ctx.waitUntil(run(env, false));
  },
};

// Header di sicurezza su tutte le risposte: HTTPS obbligato, niente iframe altrui, niente sniffing dei tipi,
// niente Referer (le pagine di impostazioni hanno la chiave nell'indirizzo), niente microfono/fotocamera.
const SEC_HEADERS = {
  "strict-transport-security": "max-age=31536000; includeSubDomains",
  "x-content-type-options": "nosniff",
  "x-frame-options": "DENY",
  "referrer-policy": "no-referrer",
  "permissions-policy": "camera=(), microphone=(), payment=(), usb=()",
  "cross-origin-opener-policy": "same-origin",
};
function secure(res) {
  if (!res || res.status === 101 || res.webSocket) return res;
  const r = new Response(res.body, res);
  for (const [k, v] of Object.entries(SEC_HEADERS)) if (!r.headers.has(k)) r.headers.set(k, v);
  r.headers.delete("x-powered-by");
  return r;
}

export default {
  ...worker,
  async fetch(req, env, ctx) {
    try {
      const p = new URL(req.url).pathname;
      if (p === "/pc" || p.startsWith("/pc/")) {
        const e2 = withStore(env);
        return secure(await pcHandle(req, e2, ctx, (r) => worker.fetch(r, env, ctx), tgUrgent)); // codice e avvisi di accesso: sempre subito, anche di notte
      }
      return secure(await worker.fetch(req, env, ctx));
    }
    catch (e) { console.log("errore", e); return secure(new Response("Errore interno", { status: 500 })); }
  },
};

function publicState(s) {
  const { gaToken, garminToken, netatmoToken, stravaFamily, ...rest } = s || {};
  return rest;
}

/**
 * Archivio: i testi (stato, cache, notizie…) vanno su D1, che regge 100.000 scritture al giorno.
 * KV (1.000 scritture al giorno sul piano gratuito) resta per i file (APK, foto) e come riserva in lettura
 * per i dati salvati prima del passaggio a D1.
 */
function withStore(env) {
  if (!env.DB || env.__store) return env;
  const kv = env.KV, db = env.DB;
  let ready = null;
  const init = () => ready || (ready = db.prepare("CREATE TABLE IF NOT EXISTS kv (k TEXT PRIMARY KEY, v TEXT, exp INTEGER)").run().catch(() => {}));
  const isJson = (t) => t === "json" || (t && t.type === "json");
  const store = {
    async get(k, type) {
      if (type === "arrayBuffer" || type === "stream" || (type && (type.type === "arrayBuffer" || type.type === "stream"))) return kv.get(k, type);
      try {
        await init();
        const r = await db.prepare("SELECT v, exp FROM kv WHERE k = ?").bind(k).first();
        if (r && (!r.exp || r.exp > Date.now())) { if (isJson(type)) { try { return JSON.parse(r.v); } catch (e) { return null; } } return r.v; }
        if (r) return null; // scaduto
      } catch (e) {}
      return kv.get(k, type);
    },
    async put(k, v, opt) {
      if (typeof v !== "string") return kv.put(k, v, opt);
      await init();
      const exp = opt && opt.expirationTtl ? Date.now() + opt.expirationTtl * 1000 : null;
      await db.prepare("INSERT INTO kv (k, v, exp) VALUES (?, ?, ?) ON CONFLICT(k) DO UPDATE SET v = excluded.v, exp = excluded.exp").bind(k, v, exp).run();
    },
    /** Contatore in un colpo solo nel database: tante richieste insieme non possono superare un limite. */
    async incr(k, ttl) {
      await init();
      const now = Date.now(), r = await db.prepare("INSERT INTO kv (k, v, exp) VALUES (?1, '1', ?2) ON CONFLICT(k) DO UPDATE SET v = CASE WHEN exp < ?3 THEN '1' ELSE CAST(CAST(v AS INTEGER) + 1 AS TEXT) END, exp = CASE WHEN exp < ?3 THEN ?2 ELSE exp END RETURNING v").bind(k, now + ttl * 1000, now).first();
      return +(r && r.v) || 1;
    },
    /** Toglie i dati scaduti da più di un giorno. */
    async sweep() { await init(); await db.prepare("DELETE FROM kv WHERE exp IS NOT NULL AND exp < ?").bind(Date.now() - 86400000).run(); },
    async delete(k) {
      await init();
      await db.prepare("DELETE FROM kv WHERE k = ?").bind(k).run();
      try { await kv.delete(k); } catch (e) {}
    },
    getWithMetadata: (k, t) => kv.getWithMetadata(k, t),
    list: (o) => kv.list(o),
  };
  return new Proxy(env, { get: (t, p) => (p === "KV" ? store : p === "__store" ? true : p === "__realKey" ? t.APP_KEY : t[p]) });
}

/**
 * APK cifrati (AES-256-GCM) pubblicati come file della release "apk-store" su GitHub: il file pubblico è illeggibile,
 * il Worker lo decifra con una chiave derivata da APP_KEY. Formato: 12 byte IV + testo cifrato con tag.
 */
async function apkFromGitHub(env, name) {
  const r = await fetch(`https://github.com/mootlab/moot-lab-tv-2/releases/download/apk-store/${name}.bin?t=${Math.floor(Date.now() / 60000)}`, { headers: { "user-agent": "MootLabTV" } });
  if (!r.ok) return null;
  const buf = new Uint8Array(await r.arrayBuffer());
  if (buf.length < 1000) return null;
  const raw = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(String(env.__realKey || "").trim() + ":apk"));
  const key = await crypto.subtle.importKey("raw", raw, "AES-GCM", false, ["decrypt"]);
  return crypto.subtle.decrypt({ name: "AES-GCM", iv: buf.slice(0, 12) }, key, buf.slice(12));
}

/** Chiave della versione genitori: derivata da APP_KEY (stessa formula in GitHub Actions), così non serve un altro secret. */
async function familyKey(env) {
  if (!env.APP_KEY) return "";
  const d = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(String(env.APP_KEY).trim() + ":genitori"));
  return "g" + [...new Uint8Array(d)].map((b) => b.toString(16).padStart(2, "0")).join("").slice(0, 23);
}

async function run(env, all) {
  const state = (await env.KV.get("state", "json")) || {};
  const slot = Math.floor(Date.now() / 300000) % 5;

  state.site = await siteCheck(env, state.site || {}).catch((e) => ({ ...(state.site || {}), error: String(e) }));
  if (env.GA_SA_JSON && env.GA_PROPERTY_ID) {
    state.analytics = state.analytics || {};
    state.analytics.realtime = await gaRealtime(env, state).catch(() => state.analytics.realtime);
  }
  const tasks = [
    async () => {
      if (!(env.GA_SA_JSON && env.GA_PROPERTY_ID)) return;
      try { state.analytics = { ...(await gaReports(env, state)), realtime: state.analytics?.realtime }; }
      catch (e) { state.analytics = { ...(state.analytics || {}), error: String(e.message || e) }; }
    },
    async () => {
      if (!env.STRAVA_CLIENT_ID) return;
      const s = await strava(env); if (s) state.strava = env.FAMILY ? s : await trueForm(env, s).catch(() => s);
      const f = await strava(env, "strava_refresh_family").catch((e) => ({ error: String(e.message || e) })); if (f) state.stravaFamily = f;
    },
    async () => { state.alerts = await alerts(); },
    async () => { state.wordpress = await wordpress(); },
    async () => { if (env.GARMIN_API_KEY) state.garmin = await garmin(env, state).catch((e) => ({ ...(state.garmin || {}), error: String(e.message || e) })); },
  ];
  if (all) { for (const t of tasks) await t().catch((e) => console.log("task", e)); }
  else await tasks[slot]().catch((e) => console.log("task", e));

  if (env.NETATMO_CLIENT_ID) state.netatmo = await netatmo(env, state).catch((e) => ({ ...(state.netatmo || {}), error: String(e.message || e) }));
  await deadlineReminders(env).catch((e) => console.log("scadenze", e));
  await commentAlerts(env, state).catch((e) => console.log("commenti", e));
  await newsAlerts(env, state).catch((e) => console.log("avvisi", e));
  await ensureWebhook(env).catch((e) => console.log("webhook", e));
  await statusAlerts(env).catch((e) => console.log("stato", e));
  await nightDigest(env).catch((e) => console.log("notte", e));
  await trainWeekly(env, tgSend).catch((e) => console.log("settimana allenamento", e));
  await monthTick(env, tgSend).catch((e) => console.log("rapporto del mese", e));
  { const q = new Date(); if (q.getUTCHours() === 3 && q.getUTCMinutes() === 23 && env.KV.sweep) await env.KV.sweep().catch((e) => console.log("pulizia", e)); }
  if (!env.FAMILY) await planTick(env).catch((e) => console.log("calendario allenamenti", e));
  if (!env.FAMILY) await linkSlow(env, tgSend).catch((e) => console.log("ponte coach", e));
  if (!env.FAMILY) await studyTick(env).catch((e) => console.log("studio del coach", e));
  await guardTick(env, tgSend).catch((e) => console.log("guardiano", e));
  if (!env.FAMILY) await wakeSync(env).catch((e) => console.log("risveglio", String(e).slice(0, 100)));
  await dispatchTick(env).catch((e) => console.log("giri GitHub", e));
  await urgentAlerts(env, tgSend, { meteo: alerts, meteoT: () => alerts("Toscana"), giulia: tgGiulia, urgent: tgUrgent, urgentG: tgUrgentGiulia }).catch((e) => console.log("urgenti", e));
  await alboTick(env, tgSend).catch((e) => console.log("albo", e));
  if (!env.FAMILY) await contractTick(env, tgSend).catch((e) => console.log("contratto", e));
  if (!env.FAMILY) await bellsTick(env, tgSend).catch((e) => console.log("campanelle", e));
  if (!env.FAMILY) await privateContractTick(env, tgSend, tgGiulia).catch((e) => console.log("contratto Giulia", e));
  await tgKeyboardRefresh(env).catch((e) => console.log("tastiera bot", e));
  if (!env.FAMILY) await deskTick(env).catch((e) => console.log("redazione", String(e).slice(0, 120)));
  await siteWeekly(env, tgSend).catch((e) => console.log("settimana sito", e));
  if (!env.FAMILY) await siteInbox(env, tgSend).catch((e) => console.log("messaggi sito", String(e).slice(0, 120)));
  await pcWarm(env).catch((e) => console.log("pc", e));
  await wasteReminder(env, tgSend, env.FAMILY ? null : tgGiulia).catch((e) => console.log("rifiuti", e));
  if (!env.FAMILY) await saverTick(env, tgSend).catch((e) => console.log("salvaschermo", e));
  await careerEvening(env, tgSend).catch((e) => console.log("carriera", e));
  await eveningEvents(env, tgSend).catch((e) => console.log("sera", e));
  await morningBriefing(env, tgSend).catch((e) => console.log("buongiorno", e));
  await giuliaTick(env, tgGiulia, { pharmacies: (lat, lon) => pharmacies(env, lat, lon) }).catch((e) => console.log("buongiorno giulia", e));
  state.updatedAt = Date.now();
  await env.KV.put("state", JSON.stringify(state));
  return state;
}

// ------------------------------------------------------------------ sito

async function siteCheck(env, prev) {
  // Due prove: 1) la pagina come la vede un visitatore (con la cache del sito: è il tempo che conta, mostrato in Home);
  // 2) la pagina "fresca" senza cache (forza WordPress a rigenerarla: serve a capire se il server è davvero su).
  // Prima si usava solo la 2, che è sempre lenta (1,5-2 s) anche quando il sito per i visitatori vola.
  const t0 = Date.now();
  let up = false, code = 0, reason = "", ms = 0, originMs = null;
  const probe = async (u) => {
    const s0 = Date.now(), ctrl = new AbortController(), timer = setTimeout(() => ctrl.abort(), 15000);
    try {
      const r = await fetch(u, { signal: ctrl.signal, headers: { "user-agent": "Mozilla/5.0 (MOOT LAB uptime)", accept: "text/html" }, cf: { cacheTtl: 0 } });
      const head = Date.now() - s0; // tempo fino alla prima risposta (TTFB), come lo misurano i siti di velocità
      await r.text();
      return { r, head, full: Date.now() - s0 };
    } finally { clearTimeout(timer); }
  };
  try {
    const v = await probe(SITE);
    code = v.r.status;
    ms = v.head;
    up = code > 0 && code < 500 && code !== 404;
    if (!up) reason = code >= 500 ? "Errore server " + code : "HTTP " + code;
    else if (code >= 400) reason = "Protezione attiva (HTTP " + code + ")";
  } catch (e) {
    reason = e.name === "AbortError" ? "Nessuna risposta (15 s)" : "Irraggiungibile";
    ms = Date.now() - t0;
  }
  // server vero (senza cache): ogni 30 minuti, o subito se la prova normale non va
  if (!up || !prev.originAt || t0 - prev.originAt > 30 * 60000) {
    try {
      const o = await probe(SITE + "?uptime=" + Math.floor(t0 / 60000));
      originMs = o.head;
      if (!up && o.r.status > 0 && o.r.status < 500 && o.r.status !== 404) { up = true; reason = ""; code = o.r.status; ms = o.head; }
    } catch (e) { /* resta il risultato della prova normale */ }
  }
  const checks = (prev.checks || []).concat([{ t: t0, up, ms }]).slice(-288);
  const days = prev.days || {};
  const d = new Date(t0).toISOString().slice(0, 10);
  days[d] = days[d] || { ok: 0, total: 0 };
  days[d].total++; if (up) days[d].ok++;
  for (const k of Object.keys(days).sort().slice(0, -7)) delete days[k];
  const incidents = prev.incidents || [];
  const wasUp = prev.up !== false;
  if (wasUp && !up) { incidents.unshift({ start: t0, reason }); await notify(env, `🔴 ${SITE} OFFLINE: ${reason}`); }
  if (!wasUp && up) { if (incidents[0] && !incidents[0].end) incidents[0].end = t0; await notify(env, `🟢 ${SITE} di nuovo online (${ms} ms)`); }
  const pct = (arr) => arr.length ? (Math.round(arr.filter((c) => c.up).length / arr.length * 1000) / 10).toFixed(1) : "–";
  const tot = Object.values(days).reduce((a, x) => ({ ok: a.ok + x.ok, total: a.total + x.total }), { ok: 0, total: 0 });
  return {
    up, code, ms, reason, checkedAt: t0, checks, days,
    originMs: originMs != null ? originMs : prev.originMs, originAt: originMs != null ? t0 : prev.originAt,
    incidents: incidents.slice(0, 10),
    uptime24h: pct(checks),
    uptime7d: tot.total ? (Math.round(tot.ok / tot.total * 1000) / 10).toFixed(1) : "–",
  };
}

async function notify(env, text) {
  const chat = await tgChat(env);
  if (!env.TELEGRAM_BOT_TOKEN || !chat) return;
  await fetch(`https://api.telegram.org/bot${env.TELEGRAM_BOT_TOKEN}/sendMessage`, {
    method: "POST", headers: { "content-type": "application/json" },
    body: JSON.stringify({ chat_id: chat, text }),
  }).catch(() => {});
}

// ------------------------------------------------------------------ Google Analytics 4

async function gaToken(env, state) {
  if (state.gaToken && state.gaToken.exp > Date.now() + 60000) return state.gaToken.value;
  const sa = JSON.parse(env.GA_SA_JSON);
  const now = Math.floor(Date.now() / 1000);
  const enc = (o) => b64url(new TextEncoder().encode(JSON.stringify(o)));
  const unsigned = enc({ alg: "RS256", typ: "JWT" }) + "." + enc({
    iss: sa.client_email, scope: "https://www.googleapis.com/auth/analytics.readonly https://www.googleapis.com/auth/webmasters.readonly",
    aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3600,
  });
  const pem = sa.private_key.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)));
  const jwt = unsigned + "." + b64url(sig);
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST", headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: jwt }),
  });
  const t = await r.json();
  if (!t.access_token) throw new Error("GA token: " + JSON.stringify(t));
  state.gaToken = { value: t.access_token, exp: Date.now() + (t.expires_in || 3600) * 1000 };
  return t.access_token;
}

function b64url(bytes) {
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function ga(env, state, method, body) {
  const token = await gaToken(env, state);
  const r = await fetch(`https://analyticsdata.googleapis.com/v1beta/properties/${env.GA_PROPERTY_ID}:${method}`, {
    method: "POST", headers: { authorization: "Bearer " + token, "content-type": "application/json" }, body: JSON.stringify(body),
  });
  const j = await r.json();
  if (j.error) throw new Error(j.error.message);
  return j;
}

async function gaRealtime(env, state) {
  const j = await ga(env, state, "runRealtimeReport", { metrics: [{ name: "activeUsers" }] });
  return Number(j.rows?.[0]?.metricValues?.[0]?.value || 0);
}

async function gaReports(env, state) {
  const since = env.SITE_SINCE || "2020-01-01";
  const m = (n) => ({ name: n });
  const j = await ga(env, state, "batchRunReports", {
    requests: [
      { dateRanges: [{ startDate: "today", endDate: "today", name: "today" }, { startDate: "yesterday", endDate: "yesterday", name: "yesterday" }, { startDate: "7daysAgo", endDate: "yesterday", name: "d7" }, { startDate: "30daysAgo", endDate: "yesterday", name: "d30" }], metrics: [m("activeUsers"), m("screenPageViews")] },
      { dateRanges: [{ startDate: "60daysAgo", endDate: "31daysAgo" }], metrics: [m("activeUsers"), m("screenPageViews")] },
      { dateRanges: [{ startDate: since, endDate: "today" }], metrics: [m("totalUsers"), m("screenPageViews")] },
      { dateRanges: [{ startDate: "365daysAgo", endDate: "today" }], dimensions: [m("yearMonth")], metrics: [m("activeUsers"), m("screenPageViews")], orderBys: [{ dimension: { dimensionName: "yearMonth" } }] },
      { dateRanges: [{ startDate: "30daysAgo", endDate: "yesterday" }], dimensions: [m("pageTitle"), m("pagePath")], metrics: [m("screenPageViews")], orderBys: [{ metric: { metricName: "screenPageViews" }, desc: true }], limit: 8 },
    ],
  });
  const R = j.reports || [];
  const val = (row, i) => Number(row?.metricValues?.[i]?.value || 0);
  const out = { updatedAt: Date.now() };
  for (const row of R[0]?.rows || []) {
    const name = row.dimensionValues?.[0]?.value;
    out[name] = { users: val(row, 0), views: val(row, 1) };
  }
  for (const k of ["today", "yesterday", "d7", "d30"]) out[k] = out[k] || { users: 0, views: 0 };
  const prev = R[1]?.rows?.[0];
  out.d30.prevUsers = val(prev, 0);
  out.d30.prevViews = val(prev, 1);
  const tot = R[2]?.rows?.[0];
  out.total = { users: val(tot, 0), views: val(tot, 1), since: since.split("-").reverse().join("/") };
  out.months = (R[3]?.rows || []).map((r) => ({ ym: r.dimensionValues[0].value, users: val(r, 0), views: val(r, 1) })).slice(-12);
  out.top = (R[4]?.rows || []).map((r) => ({ title: r.dimensionValues[0].value, path: r.dimensionValues[1]?.value || "", views: val(r, 0) }));
  try {
    const j2 = await ga(env, state, "batchRunReports", {
      requests: [
        { dateRanges: [{ startDate: "29daysAgo", endDate: "today" }], dimensions: [m("date")], metrics: [m("activeUsers"), m("screenPageViews")], orderBys: [{ dimension: { dimensionName: "date" } }] },
        { dateRanges: [{ startDate: "30daysAgo", endDate: "yesterday" }], dimensions: [m("sessionDefaultChannelGroup")], metrics: [m("sessions")], orderBys: [{ metric: { metricName: "sessions" }, desc: true }], limit: 6 },
        { dateRanges: [{ startDate: since, endDate: "today" }], dimensions: [m("date")], metrics: [m("activeUsers")], orderBys: [{ dimension: { dimensionName: "date" } }], limit: 1 },
        { dateRanges: [{ startDate: "30daysAgo", endDate: "yesterday" }], dimensions: [m("deviceCategory")], metrics: [m("activeUsers")], orderBys: [{ metric: { metricName: "activeUsers" }, desc: true }], limit: 3 },
        { dateRanges: [{ startDate: "30daysAgo", endDate: "yesterday" }], dimensions: [m("country")], metrics: [m("activeUsers")], orderBys: [{ metric: { metricName: "activeUsers" }, desc: true }], limit: 3 },
      ],
    });
    const R2 = j2.reports || [];
    out.days = (R2[0]?.rows || []).map((r) => ({ d: r.dimensionValues[0].value, users: val(r, 0), views: val(r, 1) }));
    await visitsLog(env, state, out.days).catch((e) => console.log("visite", e));
    const tr = { "Organic Search": "Google", "Direct": "Diretti", "Organic Social": "Social", "Referral": "Altri siti", "Unassigned": "Altro", "Email": "Email", "Paid Search": "Annunci" };
    out.channels = (R2[1]?.rows || []).map((r) => ({ name: tr[r.dimensionValues[0].value] || r.dimensionValues[0].value, sessions: val(r, 0) }));
    const fd = R2[2]?.rows?.[0]?.dimensionValues?.[0]?.value; // AAAAMMGG del primo giorno con visite
    if (fd) out.total.since = `${fd.slice(6, 8)}.${fd.slice(4, 6)}.${fd.slice(2, 4)}`;
    const dev = { mobile: "📱 Smartphone", desktop: "💻 PC", tablet: "Tablet" };
    out.devices = (R2[3]?.rows || []).map((r) => ({ name: dev[r.dimensionValues[0].value] || r.dimensionValues[0].value, users: val(r, 0) }));
    const cn = { Italy: "Italia", Switzerland: "Svizzera", Germany: "Germania", France: "Francia", Spain: "Spagna", "United States": "USA", "United Kingdom": "Regno Unito", Austria: "Austria" };
    out.countries = (R2[4]?.rows || []).map((r) => ({ name: cn[r.dimensionValues[0].value] || r.dimensionValues[0].value, users: val(r, 0) }));
  } catch (e) { out.daysError = String(e.message || e); }
  try {
    // provenienza (Google, Facebook, Instagram…), più letti oggi, anno in corso contro anno scorso
    const y = new Date().getFullYear();
    const j3 = await ga(env, state, "batchRunReports", {
      requests: [
        { dateRanges: [{ startDate: "30daysAgo", endDate: "yesterday" }], dimensions: [m("sessionSource")], metrics: [m("sessions")], orderBys: [{ metric: { metricName: "sessions" }, desc: true }], limit: 8 },
        { dateRanges: [{ startDate: "today", endDate: "today" }], dimensions: [m("pageTitle"), m("pagePath")], metrics: [m("screenPageViews")], orderBys: [{ metric: { metricName: "screenPageViews" }, desc: true }], limit: 5 },
        { dateRanges: [{ startDate: `${y}-01-01`, endDate: "today" }, { startDate: `${y - 1}-01-01`, endDate: `${y - 1}-12-31` }], metrics: [m("activeUsers"), m("screenPageViews")] },
      ],
    });
    const R3 = j3.reports || [];
    const srcName = (v) => { const k = v.toLowerCase(); return k.includes("google") ? "Google" : k === "(direct)" ? "Accesso diretto" : /facebook|fb\./.test(k) ? "Facebook" : /instagram/.test(k) ? "Instagram" : /bing/.test(k) ? "Bing" : /chatgpt|openai|perplexity|claude|gemini/.test(k) ? "Assistenti AI" : /t\.co|twitter|x\.com/.test(k) ? "X" : v; };
    const agg = {};
    for (const r of R3[0]?.rows || []) { const n = srcName(r.dimensionValues[0].value); agg[n] = (agg[n] || 0) + val(r, 0); }
    out.sources = Object.entries(agg).map(([name, sessions]) => ({ name, sessions })).sort((a, b) => b.sessions - a.sessions).slice(0, 6);
    out.topToday = (R3[1]?.rows || []).map((r) => ({ title: r.dimensionValues[0].value, path: r.dimensionValues[1].value, views: val(r, 0) }));
    const yr = R3[2]?.rows || [];
    // con due periodi GA restituisce una riga per periodo (dimensione dateRange implicita)
    out.year = { users: val(yr[0], 0), views: val(yr[0], 1), prevUsers: val(yr[1], 0), prevViews: val(yr[1], 1), year: y };
  } catch (e) { out.sourcesError = String(e.message || e); }
  out.seo = await searchConsole(env, state).catch((e) => ({ error: String(e.message || e) }));
  return out;
}

// ------------------------------------------------------------------ Search Console

async function searchConsole(env, state) {
  // prova la proprietà con prefisso URL e quella di dominio: usa la prima a cui l'account ha accesso
  const candidates = [env.SC_SITE, "https://thesingletracks.com/", "sc-domain:thesingletracks.com"].filter(Boolean);
  const token = await gaToken(env, state);
  const d = (n) => new Date(Date.now() - n * 86400000).toISOString().slice(0, 10);
  let lastErr = "";
  for (const prop of candidates) {
    const site = encodeURIComponent(prop);
    const q = async (body) => {
      const r = await fetch(`https://searchconsole.googleapis.com/webmasters/v3/sites/${site}/searchAnalytics/query`, {
        method: "POST", headers: { authorization: "Bearer " + token, "content-type": "application/json" }, body: JSON.stringify(body),
      });
      const j = await r.json();
      if (j.error) throw new Error(j.error.message);
      return j.rows || [];
    };
    try {
      const range = { startDate: d(31), endDate: d(3) };
      const tot = (await q({ ...range }))[0] || {};
      const queries = await q({ ...range, dimensions: ["query"], rowLimit: 250 });
      const pages = await q({ ...range, dimensions: ["page"], rowLimit: 10 });
      const r1 = (x) => Math.round(x * 10) / 10;
      // ✍️ per la Redazione: una volta al giorno tutte le pagine, ultime 4 settimane contro le 4 prima
      try { const old = await env.KV.get("sc_pages", "json"); if (!old || Date.now() - old.at > 20 * 3600e3) { const [A, B, Q5] = await Promise.all([q({ ...range, dimensions: ["page"], rowLimit: 500 }), q({ startDate: d(59), endDate: d(32), dimensions: ["page"], rowLimit: 500 }), q({ ...range, dimensions: ["query"], rowLimit: 600 })]), M = {}; for (const r of A) if (!r.keys[0].includes("#")) M[r.keys[0]] = { c: r.clicks, i: r.impressions, p: r1(r.position), c0: 0, i0: 0, p0: 0 }; for (const r of B) if (!r.keys[0].includes("#")) Object.assign((M[r.keys[0]] ||= { c: 0, i: 0, p: 0 }), { c0: r.clicks, i0: r.impressions, p0: r1(r.position) }); await env.KV.put("sc_pages", JSON.stringify({ at: Date.now(), pages: M, q: Q5.map((r) => ({ q: r.keys[0], c: r.clicks, i: r.impressions, p: r1(r.position) })) })); } } catch (e) { console.log("redazione", String(e).slice(0, 120)); }
      // Radar SEO: ricerche in posizione 5–15 con impressioni → basta poco per salire in prima pagina
      const opp = queries.filter((r) => r.position >= 4.5 && r.position <= 15 && r.impressions >= 20)
        .map((r) => ({ q: r.keys[0], clicks: r.clicks, impressions: r.impressions, position: r1(r.position), ctr: r1(r.ctr * 100) }))
        .sort((a, b) => b.impressions - a.impressions).slice(0, 10);
      return {
        clicks: tot.clicks || 0, impressions: tot.impressions || 0,
        ctr: Math.round((tot.ctr || 0) * 1000) / 10, position: Math.round((tot.position || 0) * 10) / 10,
        queries: queries.slice(0, 10).map((r) => ({ q: r.keys[0], clicks: r.clicks, impressions: r.impressions, position: r1(r.position) })),
        opportunities: opp,
        pages: pages.map((r) => ({ url: r.keys[0], clicks: r.clicks, impressions: r.impressions, position: r1(r.position) })),
        period: "ultimi 28 giorni", property: prop,
      };
    } catch (e) { lastErr = String(e.message || e); }
  }
  throw new Error(lastErr);
}

// ------------------------------------------------------------------ Strava

async function strava(env, kvKey = "strava_refresh") {
  const refresh = await env.KV.get(kvKey);
  if (!refresh) return null;
  const tr = await fetch("https://www.strava.com/oauth/token", {
    method: "POST", headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ client_id: sid(env), client_secret: ssec(env), grant_type: "refresh_token", refresh_token: refresh }),
  });
  const t = await tr.json();
  if (!t.access_token) throw new Error("Strava token: " + JSON.stringify(t));
  if (t.refresh_token && t.refresh_token !== refresh) await env.KV.put(kvKey, t.refresh_token);
  const H = { authorization: "Bearer " + t.access_token };
  const api = (p) => fetch("https://www.strava.com/api/v3" + p, { headers: H }).then((r) => r.json());
  const me = await api("/athlete");
  const stats = await api(`/athletes/${me.id}/stats`);
  // attività dal 1° gennaio dell'anno scorso (fino a 600)
  const now = new Date();
  const lastYear = now.getUTCFullYear() - 1;
  const after = Math.floor(Date.UTC(lastYear, 0, 1) / 1000);
  let list = [];
  for (let page = 1; page <= 3; page++) {
    const chunk = await api(`/athlete/activities?per_page=200&page=${page}&after=${after}`);
    if (!Array.isArray(chunk) || chunk.length === 0) break;
    list = list.concat(chunk);
    if (chunk.length < 200) break;
  }
  return buildRunProfile(me, stats, list, now);
}

/** Calcoli "da allenatore" sulle corse: VDOT (stima VO2max), previsioni gara, carico, trend. */
function buildRunProfile(me, stats, list, now) {
  const isRun = (a) => /Run/.test(a.sport_type || a.type || "");
  const runs = list.filter(isRun).sort((a, b) => a.start_date.localeCompare(b.start_date));
  // classificazione delle corse: scarico, lento/base, qualità, lungo, gara
  const recentRuns = runs.filter((a) => (Date.now() - new Date(a.start_date)) / 86400000 <= 90 && a.distance > 2000 && a.moving_time > 0);
  const paces = recentRuns.map((a) => a.moving_time / (a.distance / 1000)).sort((x, y) => x - y);
  const medPace = paces.length ? paces[Math.floor(paces.length / 2)] : 0;
  const maxHr = Math.max(185, ...runs.map((a) => a.max_heartrate || 0));
  const avgDist = recentRuns.length ? recentRuns.reduce((t, a) => t + a.distance, 0) / recentRuns.length : 8000;
  const runKind = (a) => {
    if (a.workout_type === 1) return "Gara";
    const pace = a.distance > 0 ? a.moving_time / (a.distance / 1000) : 0;
    const hrPct = a.average_heartrate ? a.average_heartrate / maxHr : 0;
    if (a.workout_type === 2 || (a.distance >= 1.5 * avgDist && a.distance >= 14000)) return "Lungo";
    if (a.workout_type === 3 || (medPace && pace < medPace * 0.93) || hrPct >= 0.85) return "Qualità";
    if ((hrPct && hrPct < 0.72) || (medPace && pace > medPace * 1.1 && a.distance < avgDist)) return "Scarico";
    return "Lento";
  };
  // bici: gravel, strada, MTB, rulli (VirtualRide)
  const isBike = (a) => /Ride/.test(a.sport_type || a.type || "");
  const bikeList = list.filter(isBike).sort((a, b) => a.start_date.localeCompare(b.start_date));
  const bAge = (a) => (Date.now() - new Date(a.start_date).getTime()) / 86400000;
  const bsum = (arr) => ({ km: Math.round(arr.reduce((t, a) => t + (a.distance || 0), 0) / 100) / 10, hours: Math.round(arr.reduce((t, a) => t + (a.moving_time || 0), 0) / 360) / 10, elev: Math.round(arr.reduce((t, a) => t + (a.total_elevation_gain || 0), 0)), rides: arr.length });
  const indoor = (a) => /Virtual/.test(a.sport_type || a.type || "") || a.trainer;
  const bWeeks = [];
  for (let i = 7; i >= 0; i--) { const s = bikeList.filter((a) => bAge(a) > i * 7 && bAge(a) <= (i + 1) * 7); bWeeks.push({ km: bsum(s).km, indoor: Math.round(s.filter(indoor).reduce((t, a) => t + (a.moving_time || 0), 0) / 60) }); }
  const last30 = bikeList.filter((a) => bAge(a) <= 30), prev30 = bikeList.filter((a) => bAge(a) > 30 && bAge(a) <= 60);
  const spd = (arr) => { const out = arr.filter((a) => !indoor(a) && a.moving_time > 0); const d = out.reduce((t, a) => t + a.distance, 0), tm = out.reduce((t, a) => t + a.moving_time, 0); return tm ? Math.round(d / tm * 3.6 * 10) / 10 : 0; };
  const bikes = (me.bikes || []).filter((b) => !b.retired).map((b) => {
    const km = Math.round((b.distance || 0) / 1000);
    const next = (every) => Math.ceil((km + 1) / every) * every;
    return { id: b.id, name: b.name || "Bici", km, primary: !!b.primary, service: [
      { what: "Pulire e lubrificare la catena", every: 250, next: next(250) },
      { what: "Controllare usura catena (calibro)", every: 1500, next: next(1500) },
      { what: "Controllare pastiglie freni", every: 1000, next: next(1000) },
      { what: "Controllare copertoni e lattice", every: 2000, next: next(2000) },
      { what: "Tagliando completo (cuscinetti, cavi, serraggi)", every: 5000, next: next(5000) },
    ] };
  });
  const bike = bikeList.length || bikes.length ? {
    total: bsum(bikeList), last30: bsum(last30), prev30: bsum(prev30), week: bsum(bikeList.filter((a) => bAge(a) <= 7)),
    indoor30: bsum(last30.filter(indoor)), outdoor30: bsum(last30.filter((a) => !indoor(a))), speed30: spd(last30), speedPrev: spd(prev30),
    weeks: bWeeks, bikes,
    rideLog: bikeList.map((a) => [a.start_date.slice(0, 10), Math.round((a.distance || 0) / 100) / 10, a.gear_id || ""]),
    types: (() => {
      const t = {};
      last30.forEach((a) => {
        const st = a.sport_type || a.type || "";
        const k = /Virtual/.test(st) || a.trainer ? (/zwift/i.test(a.name || "") || /zwift/i.test(a.device_name || "") ? "Zwift" : "Rulli") : /Gravel/.test(st) ? "Gravel" : /Mountain/.test(st) ? "MTB" : /EBike/.test(st) ? "E-bike" : "Strada";
        t[k] = t[k] || { km: 0, min: 0, n: 0 };
        t[k].km += (a.distance || 0) / 1000; t[k].min += (a.moving_time || 0) / 60; t[k].n++;
      });
      for (const k in t) { t[k].km = Math.round(t[k].km); t[k].min = Math.round(t[k].min); }
      return t;
    })(),
    last: bikeList.slice(-5).reverse().map((a) => {
      const h = (a.moving_time || 0) / 3600, kg = me.weight || 75, ind = !!indoor(a);
      // kcal: dai kJ del misuratore di potenza (1 kJ ≈ 1 kcal in bici), altrimenti stima da durata e peso
      const kcal = a.kilojoules ? Math.round(a.kilojoules) : Math.round((ind ? 7 : 8) * kg * h);
      return { name: a.name, date: a.start_date, km: Math.round(a.distance / 100) / 10, min: Math.round(a.moving_time / 60), elev: Math.round(a.total_elevation_gain || 0), indoor: ind, hr: a.average_heartrate || 0, watts: a.average_watts || 0, type: a.sport_type || a.type,
        kcal, kcalEst: !a.kilojoules, fluids: Math.round((ind ? 0.9 : 0.6) * h * 10) / 10, poly: a.map?.summary_polyline || "" };
    }),
    form: (() => {
      // carico combinato corsa + bici (minuti): ultima settimana contro media delle 4 precedenti
      const mins = (from, to) => list.filter((a) => (isRun(a) || isBike(a)) && bAge(a) > from && bAge(a) <= to).reduce((t, a) => t + (a.moving_time || 0), 0) / 60;
      const acute = Math.round(mins(0, 7)), chronic = Math.round(mins(7, 35) / 4);
      const r = chronic ? acute / chronic : 0;
      return { acute, chronic, status: !chronic ? "servono più settimane di dati" : r > 1.5 ? "carico in forte aumento: attenzione" : r > 1.15 ? "stai costruendo forma" : r >= 0.8 ? "carico stabile" : "settimana di scarico" };
    })(),
  } : null;
  // palestra / forza / altri allenamenti (non corsa)
  const isGym = (a) => /WeightTraining|Workout|Crossfit|Yoga|Pilates|HighIntensityIntervalTraining|StairStepper|Elliptical|Rowing/.test(a.sport_type || a.type || "");
  const gymList = list.filter(isGym);
  const ageD = (a) => (Date.now() - new Date(a.start_date).getTime()) / 86400000;
  const gym = {
    week: gymList.filter((a) => ageD(a) <= 7).length,
    month: gymList.filter((a) => ageD(a) <= 30).length,
    prevMonth: gymList.filter((a) => ageD(a) > 30 && ageD(a) <= 60).length,
    minutesMonth: Math.round(gymList.filter((a) => ageD(a) <= 30).reduce((t, a) => t + (a.moving_time || 0), 0) / 60),
    last: gymList.length ? gymList.reduce((m, a) => (a.start_date > m.start_date ? a : m)).start_date : "",
  };
  const yearOf = (a) => new Date(a.start_date).getUTCFullYear();
  const Y = now.getUTCFullYear();
  const dayOfYear = Math.floor((now - Date.UTC(Y, 0, 1)) / 86400000);
  const sum = (arr, f) => arr.reduce((s, a) => s + f(a), 0);
  const km = (arr) => Math.round(sum(arr, (a) => a.distance) / 100) / 10;
  const thisYear = runs.filter((a) => yearOf(a) === Y);
  const prevYear = runs.filter((a) => yearOf(a) === Y - 1);
  const prevYearToDate = prevYear.filter((a) => (new Date(a.start_date) - Date.UTC(Y - 1, 0, 1)) / 86400000 <= dayOfYear);

  // VDOT di Jack Daniels da distanza e tempo
  const vdotOf = (meters, sec) => {
    const tmin = sec / 60, v = meters / tmin;
    const vo2 = -4.6 + 0.182258 * v + 0.000104 * v * v;
    const pct = 0.8 + 0.1894393 * Math.exp(-0.012778 * tmin) + 0.2989558 * Math.exp(-0.1932605 * tmin);
    return vo2 / pct;
  };
  const valid = (a) => a.distance >= 3000 && a.distance <= 43000 && a.moving_time > 600;
  const day = 86400000;
  const recent = (d) => runs.filter((a) => now - new Date(a.start_date) <= d * day);
  const bestVdot = (arr) => { let b = 0; for (const a of arr) if (valid(a)) b = Math.max(b, vdotOf(a.distance, a.moving_time)); return b; };
  const vdot = bestVdot(recent(42)) || bestVdot(recent(120));
  const vdotPrev = bestVdot(runs.filter((a) => { const age = (now - new Date(a.start_date)) / day; return age > 42 && age <= 84; }));
  // trend: miglior VDOT per blocchi di 4 settimane (ultimi 6 mesi)
  const trend = [];
  for (let i = 5; i >= 0; i--) {
    const from = now - (i + 1) * 28 * day, to = now - i * 28 * day;
    const v = bestVdot(runs.filter((a) => { const t = new Date(a.start_date); return t > from && t <= to; }));
    const d = new Date(to);
    trend.push({ label: `${d.getUTCDate()}/${d.getUTCMonth() + 1}`, vdot: Math.round(v * 10) / 10 });
  }
  // previsioni gara dal VDOT (ricerca del tempo che dà lo stesso VDOT)
  const predict = (meters) => {
    if (!vdot) return 0;
    let lo = 60, hi = 8 * 3600;
    for (let k = 0; k < 60; k++) { const mid = (lo + hi) / 2; if (vdotOf(meters, mid) > vdot) lo = mid; else hi = mid; }
    return Math.round((lo + hi) / 2);
  };
  // carico: ultima settimana vs media delle 4 precedenti
  const acute = km(recent(7));
  const chronic = Math.round(km(runs.filter((a) => { const age = (now - new Date(a.start_date)) / day; return age > 7 && age <= 35; })) / 4 * 10) / 10;
  const ratio = chronic > 0 ? Math.round(acute / chronic * 100) / 100 : 0;
  let load = "Dati insufficienti";
  const lastRun = runs.reduce((m, a) => Math.max(m, new Date(a.start_date).getTime()), 0);
  const idleDays = lastRun ? Math.floor((now - lastRun) / day) : 0;
  if (idleDays >= 7) load = `Fermo da ${idleDays} giorni: riparti con calma`;
  else if (chronic > 0) load = ratio > 1.5 ? "Carico in forte aumento: rischio infortuni" : ratio > 1.15 ? "In crescita: stai costruendo" : ratio >= 0.8 ? "Mantenimento: carico stabile" : "Scarico / recupero";
  const vTrend = vdot && vdotPrev ? (vdot - vdotPrev > 0.5 ? "in crescita" : vdot - vdotPrev < -0.5 ? "in calo" : "stabile") : "";
  // settimane (12)
  const monday = (d) => { const x = new Date(d); const w = (x.getUTCDay() + 6) % 7; x.setUTCDate(x.getUTCDate() - w); x.setUTCHours(0, 0, 0, 0); return x.getTime(); };
  const thisWeek = monday(now);
  const weeks = [];
  for (let i = 11; i >= 0; i--) {
    const start = thisWeek - i * 7 * day;
    const d = new Date(start);
    weeks.push({ label: `${d.getUTCDate()}/${d.getUTCMonth() + 1}`, km: km(runs.filter((a) => monday(a.start_date) === start)) });
  }
  const last4 = recent(28);
  const hrRuns = last4.filter((a) => a.average_heartrate);
  const avgHr = hrRuns.length ? Math.round(sum(hrRuns, (a) => a.average_heartrate) / hrRuns.length) : 0;
  const avgPace = km(last4) > 0 ? Math.round(sum(last4, (a) => a.moving_time) / (sum(last4, (a) => a.distance) / 1000)) : 0;
  // ---------- attributi stile videogioco (0-100) su finestre di 6 settimane: ora vs prima
  const clamp = (v) => Math.max(0, Math.min(100, Math.round(v)));
  const win = (a0, a1) => runs.filter((a) => { const age = (now - new Date(a.start_date)) / day; return age > a0 && age <= a1; });
  const attrs = (a0, a1) => {
    const rs = win(a0, a1), weeks = (a1 - a0) / 7;
    const kmTot = sum(rs, (a) => a.distance) / 1000;
    const vd = bestVdot(rs);
    const longest = rs.reduce((m, a) => Math.max(m, a.distance / 1000), 0);
    const elev = sum(rs, (a) => a.total_elevation_gain || 0);
    const elevPerKm = kmTot > 0 ? elev / kmTot : 0;
    const wk = new Set(rs.map((a) => Math.floor((now - new Date(a.start_date)) / (7 * day))));
    const withHr = rs.filter((a) => a.average_heartrate && a.average_speed);
    const eff = withHr.length ? sum(withHr, (a) => a.average_speed / a.average_heartrate) / withHr.length * 1000 : 0;
    return {
      speed: clamp((vd - 30) / 35 * 100),
      endurance: clamp(longest / 30 * 60 + (kmTot / weeks) / 60 * 40),
      hill: clamp(elevPerKm / 30 * 70 + (elev / weeks) / 700 * 30),
      consistency: clamp(wk.size / weeks * 60 + Math.min(1, (rs.length / weeks) / 5) * 40),
      raw: { vdot: Math.round(vd * 10) / 10, longest: Math.round(longest * 10) / 10, kmWeek: Math.round(kmTot / weeks * 10) / 10,
        elevPerKm: Math.round(elevPerKm * 10) / 10, elevWeek: Math.round(elev / weeks), runsWeek: Math.round(rs.length / weeks * 10) / 10, eff: Math.round(eff * 100) / 100 },
    };
  };
  const nowA = attrs(0, 42), prevA = attrs(42, 84);
  // verdetto: cosa migliora e cosa peggiora
  const reasons = [];
  let score = 0;
  const cmp = (label, a, b, unit, better, g = "o", fmt = (x) => x) => {
    if (!a || !b) return;
    const d = a - b, rel = b ? d / b : 0;
    if (Math.abs(rel) < 0.04) return;
    const good = better === "up" ? d > 0 : d < 0;
    score += good ? 1 : -1;
    reasons.push({ good, text: `${label} ${good ? "migliorat" + g : "peggiorat" + g}: ${fmt(b)} → ${fmt(a)}${unit}` });
  };
  cmp("Velocità (VDOT)", nowA.raw.vdot, prevA.raw.vdot, "", "up", "a");
  cmp("Volume settimanale", nowA.raw.kmWeek, prevA.raw.kmWeek, " km", "up", "o");
  cmp("Corsa lunga", nowA.raw.longest, prevA.raw.longest, " km", "up", "a");
  cmp("Dislivello settimanale", nowA.raw.elevWeek, prevA.raw.elevWeek, " m", "up", "o");
  if (nowA.raw.eff && prevA.raw.eff) {
    const e = (nowA.raw.eff - prevA.raw.eff) / prevA.raw.eff * 100;
    if (Math.abs(e) >= 2) { score += e > 0 ? 1 : -1; reasons.unshift({ good: e > 0, text: `A parità di battito corri ${Math.abs(Math.round(e))}% ${e > 0 ? "più veloce" : "più lento"}` }); }
  }
  if (gym.month + gym.prevMonth > 0 && Math.abs(gym.month - gym.prevMonth) >= 2) {
    const g = gym.month > gym.prevMonth;
    score += g ? 1 : -1;
    reasons.push({ good: g, text: `Palestra: ${gym.prevMonth} → ${gym.month} sedute al mese` });
  }
  const verdict = score >= 2 ? "Stai migliorando" : score <= -2 ? "In calo" : "Stabile";

  const tot = (x) => x ? { count: x.count, distance: x.distance, moving: x.moving_time, elev: x.elevation_gain } : null;
  const allKm = stats.all_run_totals ? stats.all_run_totals.distance / 1000 : km(runs);
  const typeIt = { Run: "Corsa", TrailRun: "Trail", Walk: "Camminata", Hike: "Escursione", Ride: "Bici", MountainBikeRide: "MTB", Workout: "Allenamento" };
  return {
    at: Date.now(), // ultimo aggiornamento Strava
    athlete: { name: `${me.firstname || ""} ${me.lastname || ""}`.trim(), photo: me.profile, city: [me.city, me.country].filter(Boolean).join(", "), weight: me.weight || 0, sex: me.sex || "", since: me.created_at ? me.created_at.slice(0, 4) : "" },
    // mappa delle uscite: punto di partenza di ogni attività (tipo "foto" di Apple ma per le corse)
    map: list.filter((a) => Array.isArray(a.start_latlng) && a.start_latlng.length === 2).slice(-600).map((a) => [Math.round(a.start_latlng[0] * 1000) / 1000, Math.round(a.start_latlng[1] * 1000) / 1000, String(a.id), (a.start_date_local || a.start_date || "").slice(0, 10), typeIt[a.sport_type || a.type] || a.sport_type || a.type || "", Math.round((a.distance || 0) / 100) / 10, String(a.name || "").slice(0, 60), Math.round(a.total_elevation_gain || 0)]),
    level: Math.floor(allKm / 250) + 1, levelProgress: Math.round((allKm % 250) / 250 * 100), allKm: Math.round(allKm),
    ytd: tot(stats.ytd_run_totals), recent: tot(stats.recent_run_totals), all: tot(stats.all_run_totals),
    monthKm: km(thisYear.filter((a) => new Date(a.start_date).getUTCMonth() === new Date(now).getUTCMonth())),
    monthRuns: thisYear.filter((a) => new Date(a.start_date).getUTCMonth() === new Date(now).getUTCMonth()).length,
    yearKm: km(thisYear), prevYearKm: km(prevYear), prevYearToDateKm: km(prevYearToDate), yearRuns: thisYear.length,
    vdot: Math.round(vdot * 10) / 10, vdotTrend: vTrend, trend,
    attributes: { now: nowA, prev: prevA }, verdict: { status: verdict, score, reasons: reasons.slice(0, 4) },
    predictions: { "5 km": predict(5000), "10 km": predict(10000), "Mezza": predict(21097.5), "Maratona": predict(42195) },
    load: { acute, chronic, ratio, status: load, idleDays }, gym, bike,
    avgHr, avgPace,
    shoes: (me.shoes || []).map((sh) => {
      const used = runs.filter((a) => a.gear_id === sh.id);
      const last = used.length ? used[used.length - 1].start_date : "";
      const recentKm = Math.round(used.filter((a) => (Date.now() - new Date(a.start_date)) / 86400000 <= 60).reduce((t, a) => t + a.distance, 0) / 1000);
      const usedRecently = last && (Date.now() - new Date(last)) / 86400000 <= 120;
      const km = Math.round(sh.distance / 1000);
      // attive: usate negli ultimi 4 mesi, appena comprate (pochi km) o principali
      return { name: sh.name, km, primary: !!sh.primary, retired: !!sh.retired, last, recentKm, active: !sh.retired && (km >= 700
        ? !!last && (Date.now() - new Date(last)) / 86400000 <= 21 // scarpe "a fine vita": attive solo se usate nelle ultime 3 settimane
        : (usedRecently || km < 150 || !!sh.primary)) };
    }).filter((x) => !x.retired).sort((a, b) => (b.active - a.active) || (b.recentKm - a.recentKm) || (b.last || "").localeCompare(a.last || "")).slice(0, 6),
    weeks,
    activities: list.slice().sort((a, b) => b.start_date.localeCompare(a.start_date)).slice(0, 8).map((a) => ({
      name: a.name, type: typeIt[a.sport_type] || a.sport_type, date: Date.parse(a.start_date),
      distance: a.distance, moving: a.moving_time, elev: a.total_elevation_gain, hr: Math.round(a.average_heartrate || 0),
      kind: isRun(a) ? runKind(a) : "",
    })),
    // tutte le attività insieme (camminata, bici, palestra, corsa…): per la pagina "Il mio sport" dei genitori
    allSports: (() => {
      const name = (a) => ({ Run: "Corsa", TrailRun: "Trail", Walk: "Camminata", Hike: "Escursione", Ride: "Bici", GravelRide: "Bici", MountainBikeRide: "MTB", EBikeRide: "E-bike", EMountainBikeRide: "E-bike", VirtualRide: "Rulli", WeightTraining: "Palestra", Workout: "Allenamento", Crossfit: "Palestra", Elliptical: "Ellittica", Swim: "Nuoto", Yoga: "Yoga", Pilates: "Pilates", StairStepper: "Palestra", Rowing: "Vogatore" }[a.sport_type || a.type] || "Altro");
      const icon = { Corsa: "🏃", Trail: "⛰", Camminata: "🚶", Escursione: "🥾", Bici: "🚲", MTB: "🚵", "E-bike": "🔋", Rulli: "🚴", Palestra: "🏋", Allenamento: "💪", Ellittica: "🏃", Nuoto: "🏊", Yoga: "🧘", Pilates: "🧘", Vogatore: "🚣", Altro: "✨" };
      const age = (a) => (Date.now() - new Date(a.start_date).getTime()) / 86400000;
      const sum = (arr) => ({ n: arr.length, km: Math.round(arr.reduce((t, a) => t + (a.distance || 0), 0) / 100) / 10, min: Math.round(arr.reduce((t, a) => t + (a.moving_time || a.elapsed_time || 0), 0) / 60), elev: Math.round(arr.reduce((t, a) => t + (a.total_elevation_gain || 0), 0)), kcal: Math.round(arr.reduce((t, a) => t + (a.kilojoules || a.calories || 0), 0)) });
      const l30 = list.filter((a) => age(a) <= 30), p30 = list.filter((a) => age(a) > 30 && age(a) <= 60);
      const per = {};
      l30.forEach((a) => { const k = name(a); (per[k] = per[k] || []).push(a); });
      const weeks = [];
      for (let i = 7; i >= 0; i--) weeks.push(Math.round(list.filter((a) => age(a) > i * 7 && age(a) <= (i + 1) * 7).reduce((t, a) => t + (a.moving_time || a.elapsed_time || 0), 0) / 60));
      const week = weeks[7], avg4 = Math.round((weeks[3] + weeks[4] + weeks[5] + weeks[6]) / 4);
      // stato di forma semplice: minuti attivi della settimana contro i 150 consigliati dall'OMS e contro le settimane prima
      const status = week >= 150 && week >= avg4 * 0.8 ? "In forma" : week >= 150 ? "Attivo, settimana più leggera" : week >= 75 ? "Abbastanza attivo" : week > 0 ? "Poco movimento" : "Fermo questa settimana";
      const daysSince = list.length ? Math.floor(Math.min(...list.map(age))) : null;
      const yr = list.filter((a) => new Date(a.start_date).getUTCFullYear() === new Date().getUTCFullYear());
      return { last30: sum(l30), prev30: sum(p30), year: sum(yr), weeks, week, avg4, status, daysSince,
        per: Object.entries(per).map(([k, v]) => ({ name: k, icon: icon[k] || "✨", ...sum(v) })).sort((x, y) => y.min - x.min),
        last: list.slice().sort((a, b) => b.start_date.localeCompare(a.start_date)).slice(0, 10).map((a) => ({ name: a.name, type: name(a), icon: icon[name(a)] || "✨", date: a.start_date, km: Math.round((a.distance || 0) / 100) / 10, min: Math.round((a.moving_time || a.elapsed_time || 0) / 60), elev: Math.round(a.total_elevation_gain || 0), hr: Math.round(a.average_heartrate || 0) })) };
    })(),
    runMix: (() => {
      // tipo di allenamento delle ultime 4 settimane (corsa): per capire se c'è equilibrio tra lento e qualità
      const mix = {};
      runs.filter((a) => (Date.now() - new Date(a.start_date)) / 86400000 <= 28).forEach((a) => { const k = runKind(a); mix[k] = (mix[k] || 0) + 1; });
      return mix;
    })(),
    updatedAt: Date.now(),
  };
}

// ------------------------------------------------------------------ Garmin (Personal API ufficiale)

const GARMIN = "https://personal.connectapi.garmin.com";

async function garminToken(env, state) {
  if (state.garminToken && state.garminToken.exp > Date.now() + 10 * 60000) return state.garminToken.value;
  const r = await fetch(GARMIN + "/personalapitoken-service/personal-api/personal-api-key/token", {
    method: "POST", headers: { authorization: "ApiKey " + env.GARMIN_API_KEY.trim() },
  });
  const txt = (await r.text()).trim();
  if (!r.ok) throw new Error("Garmin token HTTP " + r.status);
  let tok = txt;
  try { const j = JSON.parse(txt); tok = j.access_token || j.token || j.accessToken || txt; } catch {}
  state.garminToken = { value: tok, exp: Date.now() + 23 * 3600000 };
  return tok;
}

async function garmin(env, state) {
  const tok = await garminToken(env, state);
  const status = {};
  const get = async (name, path) => {
    try {
      const r = await fetch(GARMIN + path, { headers: { authorization: "Bearer " + tok, accept: "application/json" } });
      status[name] = r.status;
      if (!r.ok) return null;
      return await r.json();
    } catch (e) { status[name] = "err"; return null; }
  };
  const iso = (d) => d.toISOString().slice(0, 10);
  const today = new Date(Date.now() + 3600000); // ora italiana (circa)
  const yday = new Date(today - 86400000);
  const from = new Date(today - 28 * 86400000);
  const pick = (o, ...keys) => { for (const k of keys) if (o && o[k] != null) return o[k]; return null; };

  const sum = (await get("summary", `/usersummary-service/usersummary/daily?calendarDate=${iso(today)}`)) || {};
  const sumY = (await get("summaryIeri", `/usersummary-service/usersummary/daily?calendarDate=${iso(yday)}`)) || {};
  const sleepRaw = await get("sleep", `/sleep-service/sleep/dailySleep?date=${iso(today)}`);
  const hrvRaw = await get("hrv", `/hrv-service/hrv/daily/${iso(from)}/${iso(today)}`);
  const prof = await get("profile", `/userprofile-service/userprofile/user-settings`);
  const fit = await get("fitnessAge", `/fitnessage-service/fitnessage/${iso(today)}`);
  // VO2max ufficiale Garmin: prima "maxmet" (storico giornaliero), poi lo stato di allenamento
  const maxmet = await get("vo2max", `/metrics-service/metrics/maxmet/daily/${iso(new Date(today - 60 * 86400000))}/${iso(today)}`);
  const ts = await get("trainingStatus", `/metrics-service/metrics/trainingstatus/aggregated/${iso(today)}`);
  const vlist = (Array.isArray(maxmet) ? maxmet : []).map((m) => ({ d: m.generic?.calendarDate || m.calendarDate, run: m.generic?.vo2MaxPreciseValue ?? m.generic?.vo2MaxValue, bike: m.cycling?.vo2MaxPreciseValue ?? m.cycling?.vo2MaxValue })).filter((x) => x.run || x.bike);
  const tsV = ts?.mostRecentVO2Max || null;
  const tsStatus = ts?.mostRecentTrainingStatus?.latestTrainingStatusData ? Object.values(ts.mostRecentTrainingStatus.latestTrainingStatusData)[0] : null;

  const sl = sleepRaw ? (sleepRaw.dailySleepDTO || sleepRaw) : null;
  const hrvList = hrvRaw ? (hrvRaw.hrvSummaries || hrvRaw.hrvSummaryList || (Array.isArray(hrvRaw) ? hrvRaw : [])) : [];
  const hrvLast = hrvList.length ? hrvList[hrvList.length - 1] : null;
  const ud = prof ? (prof.userData || prof) : null;
  const s = sum.totalSteps != null ? sum : sumY;
  return {
    steps: pick(s, "totalSteps"), stepGoal: pick(s, "dailyStepGoal"),
    restingHr: pick(sum, "restingHeartRate") ?? pick(sumY, "restingHeartRate"),
    restingHr7: pick(sum, "lastSevenDaysAvgRestingHeartRate") ?? pick(sumY, "lastSevenDaysAvgRestingHeartRate"),
    stress: pick(s, "averageStressLevel"),
    bodyBattery: pick(sum, "bodyBatteryMostRecentValue") ?? pick(sumY, "bodyBatteryMostRecentValue"),
    bodyBatteryHigh: pick(s, "bodyBatteryHighestValue"),
    activeKcal: pick(s, "activeKilocalories"),
    sleepHours: sl && pick(sl, "sleepTimeSeconds") ? Math.round(pick(sl, "sleepTimeSeconds") / 360) / 10 : null,
    sleepScore: sl?.sleepScores?.overall?.value ?? null,
    hrvLast: hrvLast ? pick(hrvLast, "lastNightAvg", "lastNight5MinHigh") : null,
    hrvWeekly: hrvLast ? pick(hrvLast, "weeklyAvg") : null,
    hrvStatus: hrvLast ? pick(hrvLast, "status") : null,
    hrvTrend: hrvList.slice(-14).map((h) => ({ d: (h.calendarDate || "").slice(5), v: h.lastNightAvg || 0 })),
    fitnessAge: fit ? Math.round(pick(fit, "fitnessAge", "achievableFitnessAge") || 0) || null : null,
    chronoAge: fit ? pick(fit, "chronologicalAge") : null,
    heightCm: ud ? pick(ud, "height") : null,
    weightKg: ud && pick(ud, "weight") ? Math.round(pick(ud, "weight") / 100) / 10 : null,
    vo2max: (vlist.length ? vlist[vlist.length - 1].run : null) ?? tsV?.generic?.vo2MaxPreciseValue ?? tsV?.generic?.vo2MaxValue ?? (ud ? pick(ud, "vo2MaxRunning", "vO2MaxRunning") : null),
    vo2maxBike: (vlist.length ? vlist[vlist.length - 1].bike : null) ?? tsV?.cycling?.vo2MaxPreciseValue ?? tsV?.cycling?.vo2MaxValue ?? null,
    vo2maxDate: vlist.length ? vlist[vlist.length - 1].d : (tsV?.generic?.calendarDate || null),
    vo2maxTrend: vlist.filter((x) => x.run).slice(-30).map((x) => ({ d: (x.d || "").slice(5), v: Math.round(x.run * 10) / 10 })),
    trainingStatus: tsStatus ? (tsStatus.trainingStatusFeedbackPhrase || tsStatus.trainingStatus || null) : null,
    lthr: ud ? pick(ud, "lactateThresholdHeartRate") : null,
    endpoints: status,
    updatedAt: Date.now(),
  };
}

// ------------------------------------------------------------------ Avvisi meteo (Meteoalarm / MeteoAM)

async function alerts(area = ALERT_AREA) {
  const r = await fetch(METEOALARM, { cf: { cacheTtl: 600 } });
  const xml = await r.text();
  const items = [];
  const now = Date.now();
  let i = 0;
  while ((i = xml.indexOf("<entry>", i)) >= 0) {
    const j = xml.indexOf("</entry>", i);
    if (j < 0) break;
    const e = xml.slice(i, j);
    i = j;
    const tag = (n) => { const m = e.match(new RegExp(`<${n}[^>]*>([\\s\\S]*?)</${n}>`)); return m ? m[1].trim() : ""; };
    if (!tag("cap:areaDesc").includes(area)) continue;
    const expires = Date.parse(tag("cap:expires"));
    if (expires && expires < now) continue;
    const aw = tag("cap:awareness_level").toLowerCase();
    const level = aw.includes("red") ? "red" : aw.includes("orange") ? "orange" : aw.includes("yellow") ? "yellow" : "";
    if (!level) continue;
    const onset = Date.parse(tag("cap:onset"));
    const type = (tag("cap:awareness_type").split(";")[1] || tag("cap:event")).trim();
    const f = (t) => new Date(t).toLocaleString("it-IT", { timeZone: "Europe/Rome", weekday: "short", day: "numeric", hour: "2-digit", minute: "2-digit" });
    items.push({ level, event: `Allerta ${{ yellow: "gialla", orange: "arancione", red: "rossa" }[level]} · ${tradType(type)}`, when: onset ? `dal ${f(onset)} al ${f(expires)}` : "", onset });
  }
  const rank = { red: 3, orange: 2, yellow: 1 };
  items.sort((a, b) => rank[b.level] - rank[a.level] || a.onset - b.onset);
  const uniq = [];
  for (const it of items) if (!uniq.find((u) => u.event === it.event && u.when === it.when)) uniq.push(it);
  return {
    items: uniq.slice(0, 5),
    headline: uniq[0] ? `${uniq[0].event} ${ALERT_AREA} · ${uniq[0].when}` : "",
    level: uniq[0]?.level || "",
    source: "Meteoalarm/MeteoAM (avvisi meteo; l'allerta ufficiale è quella della Protezione Civile del Veneto)",
    updatedAt: now,
  };
}

function tradType(t) {
  const m = { wind: "vento", "snow-ice": "neve e ghiaccio", thunderstorm: "temporali", fog: "nebbia", "high-temperature": "caldo", "low-temperature": "freddo", rain: "pioggia", flooding: "alluvioni", "rain-flood": "piogge e allagamenti", avalanches: "valanghe", "forest-fire": "incendi" };
  const k = (t || "").toLowerCase().trim();
  return m[k] || t;
}

// ------------------------------------------------------------------ WordPress (dati pubblici)

function decode(t) {
  return String(t || "")
    .replace(/<[^>]+>/g, " ")
    .replace(/&#(\d+);/g, (_, n) => String.fromCharCode(Number(n)))
    .replace(/&#x([0-9a-f]+);/gi, (_, n) => String.fromCharCode(parseInt(n, 16)))
    .replace(/&nbsp;/g, " ").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&lt;/g, "<").replace(/&gt;/g, ">")
    .replace(/&rsquo;|&lsquo;/g, "'").replace(/&hellip;/g, "…")
    .replace(/\s+/g, " ").trim();
}

async function wordpress() {
  const base = SITE.replace(/\/$/, "") + "/wp-json/wp/v2/";
  const p = await fetch(base + "posts?per_page=6&_fields=id,title,link,date_gmt,jetpack_featured_media_url,excerpt");
  const c = await fetch(base + "comments?per_page=5&_fields=id,author_name,date_gmt,content,post,link");
  const posts = p.ok ? await p.json() : [];
  const comments = c.ok ? await c.json() : [];
  return {
    posts: Number(p.headers.get("X-WP-Total") || 0),
    comments: Number(c.headers.get("X-WP-Total") || 0),
    latestPosts: (Array.isArray(posts) ? posts : []).map((x) => ({
      title: decode(x.title?.rendered), link: x.link, date: Date.parse(x.date_gmt + "Z"),
      image: x.jetpack_featured_media_url || "", excerpt: decode(x.excerpt?.rendered).slice(0, 220),
    })),
    latestComments: (Array.isArray(comments) ? comments : []).map((x) => ({
      author: decode(x.author_name), date: Date.parse(x.date_gmt + "Z"), link: x.link || "",
      excerpt: decode(x.content?.rendered).slice(0, 300),
    })),
    updatedAt: Date.now(),
  };
}


// ------------------------------------------------------------------ servizi down

const STATUSPAGES = [
  ["Cloudflare", "www.cloudflarestatus.com"], ["Discord", "discordstatus.com"], ["GitHub", "www.githubstatus.com"],
  ["Reddit", "www.redditstatus.com"], ["Epic Games", "status.epicgames.com"], ["Twitch", "status.twitch.com"],
  ["Strava", "status.strava.com"], ["Claude", "status.anthropic.com"], ["ChatGPT", "status.openai.com"],
  ["Dropbox", "status.dropbox.com"], ["Zoom", "status.zoom.us"], ["Signal", "status.signal.org"],
];
const PINGS = [
  ["The Singletracks", "https://thesingletracks.com/", "web"],
  ["Google", "https://www.google.com/", "web"], ["YouTube", "https://www.youtube.com/", "video"], ["Netflix", "https://www.netflix.com/it/", "video"],
  ["Prime Video", "https://www.primevideo.com/", "video"], ["DAZN", "https://www.dazn.com/it-IT/home", "video"], ["Spotify", "https://open.spotify.com/", "video"],
  ["Instagram", "https://www.instagram.com/", "social"], ["WhatsApp", "https://web.whatsapp.com/", "social"], ["Facebook", "https://www.facebook.com/", "social"],
  ["TikTok", "https://www.tiktok.com/", "social"], ["Telegram", "https://web.telegram.org/", "social"], ["X / Twitter", "https://x.com/", "social"],
  ["Amazon", "https://www.amazon.it/", "web"], ["Steam", "https://store.steampowered.com/", "gaming"], ["PlayStation", "https://www.playstation.com/it-it/", "gaming"],
  ["Xbox", "https://www.xbox.com/it-IT", "gaming"], ["iCloud", "https://www.icloud.com/", "web"], ["Outlook", "https://outlook.live.com/", "web"],
  ["Garmin Connect", "https://connect.garmin.com/", "web"],
  ["Rockstar (GTA)", "https://www.rockstargames.com/", "gaming"], ["EA (Battlefield)", "https://www.ea.com/", "gaming"],
  ["Call of Duty", "https://www.callofduty.com/", "gaming"], ["Battle.net (Blizzard)", "https://www.blizzard.com/it-it/", "gaming"],
  ["Signal", "https://signal.org/", "social"], ["Gmail", "https://mail.google.com/", "web"], ["Google Drive", "https://drive.google.com/", "web"],
  ["Claude", "https://claude.ai/", "web"], ["ChatGPT", "https://chatgpt.com/", "web"], ["Gemini", "https://gemini.google.com/", "web"],
  ["Disney+", "https://www.disneyplus.com/it-it", "video"], ["PayPal", "https://www.paypal.com/it/home", "web"], ["Poste Italiane", "https://www.poste.it/", "web"],
  ["DJI", "https://www.dji.com/it", "web"], ["Booking", "https://www.booking.com/", "web"], ["Ryanair", "https://www.ryanair.com/it/it", "web"],
];

async function downCheck() {
  const withTimeout = (p, ms) => Promise.race([p, new Promise((_, r) => setTimeout(() => r(new Error("timeout")), ms))]);
  const sp = STATUSPAGES.map(async ([name, host]) => {
    try {
      const r = await withTimeout(fetch(`https://${host}/api/v2/status.json`, { headers: { "user-agent": "MootLabTV/2" } }), 7000);
      const j = await r.json();
      const ind = j.status?.indicator || "none";
      if (ind === "maintenance") return { name, kind: "ufficiale", level: 0, text: "Manutenzione programmata" };
      const level = ind === "none" ? 0 : ind === "minor" ? 1 : 2;
      const tr = { "Partially Degraded Service": "Rallentamenti parziali", "Minor Service Outage": "Disservizio lieve", "Major Service Outage": "Disservizio grave", "Partial System Outage": "Disservizio parziale" };
      const d = j.status?.description || "";
      return { name, kind: "ufficiale", level, text: level === 0 ? "Tutto ok" : (tr[d] || d || "Problemi in corso") };
    } catch (e) {
      return { name, kind: "ufficiale", level: -1, text: "stato non disponibile" };
    }
  });
  const pg = PINGS.map(async ([name, url, cat]) => {
    const t0 = Date.now();
    try {
      const r = await withTimeout(fetch(url, { method: "GET", redirect: "follow", headers: { "user-agent": "Mozilla/5.0 (MootLabTV)" } }), 8000);
      const ms = Date.now() - t0;
      try { r.body?.cancel(); } catch (e) {}
      const level = r.status >= 500 ? 2 : ms > 4000 ? 1 : 0;
      return { name, cat, kind: "test", level, ms, code: r.status, text: level === 2 ? `Errore server (${r.status})` : level === 1 ? `Lento: ${(ms / 1000).toFixed(1)} s` : `Risponde in ${ms} ms` };
    } catch (e) {
      return { name, cat, kind: "test", level: 2, ms: Date.now() - t0, text: String(e.message) === "timeout" ? "Non risponde (8 s)" : "Non raggiungibile" };
    }
  });
  // Google Workspace (Gmail, Drive, Meet…): incidenti ancora aperti
  const gw = (async () => {
    try {
      const r = await withTimeout(fetch("https://www.google.com/appsstatus/dashboard/incidents.json"), 7000);
      const list = await r.json();
      const open = (list || []).filter((i) => !i.end).slice(0, 3);
      return open.map((i) => ({ name: "Google " + ((i.affected_products || [])[0]?.title || i.service_name || "Workspace"), kind: "ufficiale", level: i.severity === "high" ? 2 : 1, text: (i.external_desc || "Problema in corso").split("\n")[0].slice(0, 120) }));
    } catch (e) { return []; }
  })();
  const items = [...(await Promise.all(sp)), ...(await Promise.all(pg)), ...(await gw)];
  items.sort((a, b) => b.level - a.level || a.name.localeCompare(b.name));
  return { at: Date.now(), items, problems: items.filter((i) => i.level >= 1).length };
}


// ------------------------------------------------------------------ scadenze

function nextDate(date, repeat) {
  const m = { "6m": 6, "1y": 12, "2y": 24 }[repeat];
  if (!m) return "";
  const [y, mo, d] = date.split("-").map(Number);
  const t = new Date(Date.UTC(y, mo - 1 + m, 1));
  const last = new Date(Date.UTC(t.getUTCFullYear(), t.getUTCMonth() + 1, 0)).getUTCDate();
  t.setUTCDate(Math.min(d, last));
  return t.toISOString().slice(0, 10);
}

function enrichDeadlines(list) {
  const today = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  today.setHours(0, 0, 0, 0);
  return (list || []).map((x) => {
    const [y, m, d] = x.date.split("-").map(Number);
    const days = Math.round((new Date(y, m - 1, d) - today) / 86400000);
    return { ...x, days, level: days < 0 ? 3 : days <= 7 ? 2 : days <= 30 ? 1 : 0 };
  }).filter((x) => x.days <= 366) // anno per anno: quelle oltre i prossimi 12 mesi (es. 2028) compaiono quando scadono le attuali
    .sort((a, b) => a.days - b.days);
}

async function deadlineReminders(env) {
  if (!env.TELEGRAM_BOT_TOKEN || !(await tgChat(env))) return;
  const now = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  if (now.getHours() < 8) return;
  const day = now.toISOString().slice(0, 10);
  if ((await env.KV.get("dlNotified")) === day) return;
  await env.KV.put("dlNotified", day);
  const items = enrichDeadlines((await env.KV.get("deadlines", "json")) || []).filter((x) => [30, 14, 7, 3, 1, 0].includes(x.days) || x.days === -1 || (x.days < 0 && x.days % 7 === 0));
  if (!items.length) return;
  const fmt = (x) => `${x.days < 0 ? "🔴 SCADUTA da " + -x.days + " gg" : x.days === 0 ? "🔴 OGGI" : x.days <= 7 ? "🟠 tra " + x.days + " gg" : "🟡 tra " + x.days + " gg"} · ${x.title}${x.group ? " (" + x.group + ")" : ""} · ${x.date.split("-").reverse().join("/")}`;
  await notify(env, "📅 Scadenze MOOT LAB\n" + items.map(fmt).join("\n"));
}

function deadlinesPage(list) {
  const esc = (t) => String(t || "").replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
  const rep = { "": "una volta", "6m": "ogni 6 mesi", "1y": "ogni anno", "2y": "ogni 2 anni" };
  const col = ["#2ecc71", "#f5c542", "#f39c12", "#e74c3c"];
  const rows = list.map((x) => `<div class="it" style="border-left:5px solid ${col[x.level]}">
  <div class="t"><b>${esc(x.title)}</b> <span class="g">${esc(x.group)}</span></div>
  <div class="d">${x.date.split("-").reverse().join("/")} · <b style="color:${col[x.level]}">${x.days < 0 ? "scaduta da " + -x.days + " gg" : x.days === 0 ? "oggi" : "tra " + x.days + " gg"}</b> · ${rep[x.repeat] || ""}</div>
  ${x.note ? `<div class="n">${esc(x.note)}</div>` : ""}
  <div class="b"><button onclick="act('done','${x.id}')">✓ Fatto${x.repeat ? " → prossima" : ""}</button>
  <button onclick="chg('${x.id}','${x.date}')">📅 Cambia data</button>
  <button class="del" onclick="if(confirm('Eliminare?'))act('del','${x.id}')">🗑</button></div></div>`).join("");
  return `<!doctype html><html lang="it"><head><meta charset="utf-8"><meta name="referrer" content="no-referrer"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Scadenze · MOOT LAB</title><style>
html{background:#0a1020}body{font-family:-apple-system,system-ui,sans-serif;background:#0a1020;color:#eef;margin:0;padding:16px;max-width:640px;margin:auto}
h1{font-size:22px}.it{background:#131d36;border-radius:12px;padding:12px;margin:10px 0}.g{color:#9fb0cc;font-size:13px}
.d{font-size:14px;margin-top:4px}.n{font-size:13px;color:#9fb0cc;margin-top:4px}.b{margin-top:8px;display:flex;gap:6px}
button{background:#2a2f37;color:#fff;border:0;border-radius:8px;padding:8px 10px;font-size:14px}button.del{margin-left:auto}
form{background:#131d36;border-radius:12px;padding:12px;margin-top:18px;display:grid;gap:8px}
input,select{background:#0a1020;color:#fff;border:1px solid #2b3b5c;border-radius:8px;padding:10px;font-size:16px}
.add{background:#7cc0ff;color:#000;font-weight:700}</style></head><body>
<h1>📅 Scadenze</h1>${rows || "<p>Nessuna scadenza.</p>"}
<form onsubmit="add(event)"><b>Aggiungi</b>
<input id="title" placeholder="Cosa (es. Bollo, Revisione, Tagliando)" required>
<input id="group" placeholder="Per cosa (es. Mitsubishi, Beverly, Casa)">
<input id="date" type="date" required>
<select id="repeat"><option value="1y">Ogni anno</option><option value="2y">Ogni 2 anni</option><option value="6m">Ogni 6 mesi</option><option value="">Una volta</option></select>
<input id="note" placeholder="Nota (facoltativa)">
<button class="add">Salva</button></form>
<script>
const K=new URLSearchParams(location.search).get("key");
async function post(b){await fetch("/scadenze/api?key="+encodeURIComponent(K),{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify(b)});location.reload()}
function act(a,id){post({action:a,id})}
function chg(id,d){const n=prompt("Nuova data (AAAA-MM-GG)",d);if(n&&/^\\d{4}-\\d{2}-\\d{2}$/.test(n))post({action:"edit",id,date:n})}
function add(e){e.preventDefault();const v=i=>document.getElementById(i).value;post({action:"add",title:v("title"),group:v("group"),date:v("date"),repeat:v("repeat"),note:v("note")})}
</script></body></html>`;
}


// ------------------------------------------------------------------ Netatmo (termostato)

async function netatmo(env, state) {
  const refresh = await env.KV.get("netatmo_refresh");
  if (!refresh) return { error: "non collegato" };
  let tok = state.netatmoToken;
  if (!tok || Date.now() > tok.exp - 120000) {
    const r = await fetch("https://api.netatmo.com/oauth2/token", { method: "POST", body: new URLSearchParams({ grant_type: "refresh_token", refresh_token: refresh, client_id: env.NETATMO_CLIENT_ID.trim(), client_secret: (env.NETATMO_CLIENT_SECRET || "").trim() }) });
    const t = await r.json();
    if (!t.access_token) throw new Error("token: " + JSON.stringify(t).slice(0, 120));
    if (t.refresh_token && t.refresh_token !== refresh) await env.KV.put("netatmo_refresh", t.refresh_token);
    tok = state.netatmoToken = { v: t.access_token, exp: Date.now() + (t.expires_in || 10800) * 1000 };
  }
  const api = async (path) => {
    const r = await fetch("https://api.netatmo.com/api/" + path, { headers: { authorization: "Bearer " + tok.v } });
    const j = await r.json();
    if (j.error) throw new Error(path + ": " + (j.error.message || JSON.stringify(j.error)));
    return j.body;
  };
  const hd = await api("homesdata");
  const home = (hd.homes || []).find((h) => (h.modules || []).some((m) => /NATherm1|OTH|OTM|NRV|NAPlug|BNS/.test(m.type))) || (hd.homes || [])[0];
  if (!home) return { error: "nessuna casa nell'account" };
  const st = (await api("homestatus?home_id=" + encodeURIComponent(home.id))).home || {};
  const roomName = Object.fromEntries((home.rooms || []).map((r) => [r.id, r.name]));
  const modInfo = Object.fromEntries((home.modules || []).map((m) => [m.id, m]));
  const rooms = (st.rooms || []).filter((r) => r.therm_measured_temperature !== undefined).map((r) => ({
    name: roomName[r.id] || "Stanza", temp: r.therm_measured_temperature, set: r.therm_setpoint_temperature,
    mode: r.therm_setpoint_mode, heating: (r.heating_power_request || 0) > 0, reachable: r.reachable !== false,
    openWindow: !!r.open_window,
  }));
  const modules = (st.modules || []).map((m) => ({
    name: modInfo[m.id]?.name || m.type, type: m.type, boiler: m.boiler_status, battery: m.battery_state || "", reachable: m.reachable !== false,
    wifi: m.wifi_strength, rf: m.rf_strength,
  }));
  const boilerOn = modules.some((m) => m.boiler === true) || rooms.some((r) => r.heating);
  return { updatedAt: Date.now(), home: home.name, mode: home.therm_mode || st.therm_mode || "", rooms, modules, boilerOn, lowBattery: modules.filter((m) => /low|very_low/.test(m.battery)).map((m) => m.name) };
}

// ------------------------------------------------------------------ Borsa

const MARKETS = [
  // [simbolo Yahoo, nome, categoria, simbolo Stooq di riserva]
  ["BTC-EUR", "Bitcoin", "crypto", "btc.v"], ["ETH-EUR", "Ethereum", "crypto", "eth.v"], ["SOL-EUR", "Solana", "crypto", ""],
  // le mie azioni
  ["MSFT", "Microsoft", "mie", "msft.us"], ["XPEV", "XPeng", "mie", "xpev.us"], ["NIO", "NIO", "mie", "nio.us"],
  ["NVO", "Novo Nordisk", "mie", "nvo.us"], ["AI", "C3.ai", "mie", "ai.us"], ["KURA", "Kura Oncology", "mie", "kura.us"],
  // big tech
  ["NVDA", "NVIDIA", "usa", "nvda.us"], ["TSLA", "Tesla", "usa", "tsla.us"], ["AAPL", "Apple", "usa", "aapl.us"],
  ["AMZN", "Amazon", "usa", "amzn.us"], ["GOOGL", "Alphabet (Google)", "usa", "googl.us"], ["META", "Meta", "usa", "meta.us"],
  // indici e valute
  ["FTSEMIB.MI", "FTSE MIB", "indice", ""], ["^GSPC", "S&P 500", "indice", "^spx"], ["^IXIC", "Nasdaq", "indice", "^ndq"],
  ["EURUSD=X", "Euro / Dollaro", "valuta", "eurusd"],
  // materie prime
  ["GC=F", "Oro", "materia", "xauusd"], ["SI=F", "Argento", "materia", "xagusd"], ["HG=F", "Rame", "materia", ""],
  ["PL=F", "Platino", "materia", ""], ["BZ=F", "Petrolio Brent", "materia", ""], ["NG=F", "Gas naturale", "materia", ""],
  // alimenti di base (future USA: prezzi in dollari, unità di borsa)
  ["ZW=F", "Grano", "cibo", ""], ["ZC=F", "Mais", "cibo", ""], ["ZS=F", "Soia", "cibo", ""], ["ZR=F", "Riso", "cibo", ""],
  ["KC=F", "Caffè", "cibo", ""], ["CC=F", "Cacao", "cibo", ""], ["SB=F", "Zucchero", "cibo", ""], ["LE=F", "Bovini", "cibo", ""],
];

async function markets() {
  const one = async ([sym, name, cat, stooq]) => {
    try {
      const r = await fetch(`https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(sym)}?range=1mo&interval=1d`, { headers: { "user-agent": "Mozilla/5.0" } });
      const j = await r.json();
      const res = j.chart?.result?.[0];
      const m = res?.meta;
      if (!m?.regularMarketPrice) throw new Error("vuoto");
      const closes = (res.indicators?.quote?.[0]?.close || []).filter((x) => x != null);
      const prev = m.chartPreviousClose && closes.length < 2 ? m.chartPreviousClose : (closes.length >= 2 ? closes[closes.length - 2] : m.previousClose);
      const price = m.regularMarketPrice;
      const live = Date.now() / 1000 - (m.regularMarketTime || 0) < 20 * 60;
      return { sym, name, cat, price, currency: m.currency || "", change: prev ? (price - prev) / prev * 100 : 0, spark: closes.slice(-22), live, time: (m.regularMarketTime || 0) * 1000, src: "Yahoo" };
    } catch (e) {
      if (!stooq) return { sym, name, cat };
      try {
        const r = await fetch(`https://stooq.com/q/d/l/?s=${encodeURIComponent(stooq)}&i=d`);
        const rows = (await r.text()).trim().split("\n").slice(1).map((l) => l.split(",")).filter((x) => x.length >= 5 && !isNaN(+x[4]));
        const closes = rows.slice(-22).map((x) => +x[4]);
        if (closes.length < 2) return { sym, name, cat };
        const price = closes[closes.length - 1], prev = closes[closes.length - 2];
        return { sym, name, cat, price, currency: /\.us$|\^|xau|eurusd/.test(stooq) ? "USD" : "", change: (price - prev) / prev * 100, spark: closes, live: false, src: "Stooq" };
      } catch (e2) { return { sym, name, cat }; }
    }
  };
  const items = await Promise.all(MARKETS.map(one));
  // tutto in euro: converto i prezzi in dollari (e in centesimi di dollaro dei future agricoli) col cambio del momento
  const fx = items.find((i) => i.sym === "EURUSD=X" && i.price);
  const eurusd = fx ? fx.price : 0;
  if (eurusd) for (const it of items) {
    if (!it.price || it.cat === "indice" || it.cat === "valuta") continue;
    const cur = it.currency || "";
    const div = cur === "USD" ? eurusd : cur === "USX" ? eurusd * 100 : 0;
    if (!div) continue;
    it.origPrice = it.price; it.origCurrency = cur === "USX" ? "USD" : cur;
    it.price = it.price / div;
    if (it.spark) it.spark = it.spark.map((v) => v / div);
    it.currency = "EUR";
  }
  // unità di borsa scritte di fianco al prezzo (in euro), con l'equivalente per capirsi
  const UNIT = {
    "ZW=F": "bushel (≈27 kg)", "ZC=F": "bushel (≈25 kg)", "ZS=F": "bushel (≈27 kg)", "ZR=F": "quintale USA (≈45 kg)",
    "KC=F": "libbra (≈0,45 kg)", "SB=F": "libbra (≈0,45 kg)", "LE=F": "libbra peso vivo", "CC=F": "tonnellata", "HG=F": "libbra (≈0,45 kg)",
    "GC=F": "oncia (31,1 g)", "SI=F": "oncia (31,1 g)", "PL=F": "oncia (31,1 g)", "BZ=F": "barile (159 litri)", "NG=F": "MMBtu (≈0,29 MWh)",
  };
  for (const it of items) if (UNIT[it.sym] && it.price && it.currency === "EUR") it.unit = UNIT[it.sym];
  // IPO in arrivo (Nasdaq): nuove società che si quotano a breve
  let ipos = [];
  try {
    const ym = new Date().toISOString().slice(0, 7);
    const r = await fetch(`https://api.nasdaq.com/api/ipo/calendar?date=${ym}`, { headers: { "user-agent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15", accept: "application/json, text/plain, */*", origin: "https://www.nasdaq.com", referer: "https://www.nasdaq.com/" } });
    const j = await r.json();
    const up = j.data?.upcoming?.upcomingTable?.rows || [];
    const fil = j.data?.filed?.rows || [];
    ipos = up.map((x) => ({ name: x.companyName, ticker: x.proposedTickerSymbol, exchange: x.proposedExchange, price: x.proposedSharePrice, date: x.expectedPriceDate, size: x.dollarValueOfSharesOffered, status: "in arrivo" }))
      .concat(fil.slice(0, 6).map((x) => ({ name: x.companyName, ticker: x.proposedTickerSymbol, exchange: "", price: "", date: x.filedDate, size: x.dollarValueOfSharesOffered, status: "domanda depositata" })))
      .slice(0, 10);
  } catch (e) {}
  return { at: Date.now(), items, ipos, eurusd, source: [...new Set(items.map((i) => i.src).filter(Boolean))].join("+") || "nessuna" };
}


// ------------------------------------------------------------------ avviso nuovi commenti (Telegram), ogni 5 minuti

async function commentAlerts(env, state) {
  const r = await fetch(SITE.replace(/\/$/, "") + "/wp-json/wp/v2/comments?per_page=5&_fields=id,author_name,date_gmt,content,link");
  if (!r.ok) return;
  const list = await r.json();
  if (!Array.isArray(list) || !list.length) return;
  const lastSeen = Number(await env.KV.get("lastCommentId")) || 0;
  const maxId = Math.max(...list.map((x) => x.id || 0));
  if (!lastSeen) { await env.KV.put("lastCommentId", String(maxId)); return; } // prima volta: solo memorizza
  const fresh = list.filter((x) => x.id > lastSeen).reverse();
  if (!fresh.length) return;
  await env.KV.put("lastCommentId", String(maxId));
  // aggiorna anche la pagina Sito senza aspettare il giro completo
  if (state.wordpress) state.wordpress.latestComments = list.map((x) => ({ author: decode(x.author_name), date: Date.parse(x.date_gmt + "Z"), link: x.link || "", excerpt: decode(x.content?.rendered).slice(0, 300) }));
  if (await env.KV.get("comment_alerts_on")) for (const x of fresh.slice(0, 3)) await notify(env, `💬 Nuovo commento su The Singletracks\n${decode(x.author_name)}: ${decode(x.content?.rendered).slice(0, 300)}\n${x.link || ""}`);
}


// ------------------------------------------------------------------ The Singletracks: salute tecnica e redazione

async function siteHealth(env) {
  const out = { at: Date.now() };
  const base = SITE.replace(/\/$/, "");
  const t = async (fn) => { try { return await fn(); } catch (e) { return null; } };
  out.rest = await t(async () => (await fetch(base + "/wp-json/")).status === 200);
  const feed = await t(async () => { const r = await fetch(base + "/feed/"); return { ok: r.status === 200, text: await r.text() }; });
  out.rss = !!feed?.ok;
  out.wpVersion = (feed?.text?.match(/wordpress\.org\/\?v=([\d.]+)/) || [])[1] || null;
  out.wpLatest = await t(async () => (await (await fetch("https://api.wordpress.org/core/version-check/1.7/")).json()).offers?.[0]?.version);
  out.domainExpires = await t(async () => {
    const j = await (await fetch("https://rdap.verisign.com/com/v1/domain/thesingletracks.com")).json();
    return (j.events || []).find((e) => e.eventAction === "expiration")?.eventDate || null;
  });
  out.sslExpires = await t(async () => {
    const j = await (await fetch("https://api.certspotter.com/v1/issuances?domain=thesingletracks.com&expand=dns_names", { headers: { "user-agent": "MootLab" } })).json();
    const nb = (Array.isArray(j) ? j : []).map((c) => c.not_after).filter(Boolean).sort();
    return nb.length ? nb[nb.length - 1] : null;
  });
  // velocità: misurata da GitHub ogni 3 ore (da Cloudflare PageSpeed non risponde), salvata in "speed_ext"
  out.speed = await t(async () => {
    const e = await env.KV.get("speed_ext", "json");
    const m = e && e.mobile;
    if (!m || m.score == null) return null;
    return { score: m.score, lcp: m.lcp ? m.lcp.toLocaleString("it-IT") + " s" : "", cls: m.cls != null ? String(m.cls) : "", desktop: e.desktop && e.desktop.score, at: e.at,
      fcp: m.fcp, tbt: m.tbt, si: m.si, ttfb: m.ttfb, weightKb: m.weightKb, requests: m.requests, opps: m.opps || [], dOpps: (e.desktop && e.desktop.opps) || [] };
  });
  return out;
}

/** Redazione: articoli programmati, bozze e commenti da moderare (serve una "password per le applicazioni" di WordPress). */
async function editorial(env) {
  const base = SITE.replace(/\/$/, "") + "/wp-json/wp/v2/";
  const out = { at: Date.now() };
  // pubblicati questa settimana (pubblici)
  const monday = new Date(); monday.setUTCHours(0, 0, 0, 0); monday.setUTCDate(monday.getUTCDate() - ((monday.getUTCDay() + 6) % 7));
  try {
    const r = await fetch(base + "posts?per_page=20&after=" + monday.toISOString() + "&_fields=id,title,date,link");
    out.published = (r.ok ? await r.json() : []).map((p) => ({ title: decode(p.title?.rendered), date: p.date, link: p.link, status: "pubblicato" }));
  } catch (e) { out.published = []; }
  if (!env.WP_USER || !env.WP_APP_PASSWORD) { out.auth = false; return out; }
  out.auth = true;
  const h = { authorization: "Basic " + btoa(env.WP_USER.trim() + ":" + env.WP_APP_PASSWORD.replace(/\s+/g, "")) };
  try {
    const r = await fetch(base + "posts?status=future&per_page=20&context=edit&_fields=id,title,date,status", { headers: h });
    out.scheduled = (r.ok ? await r.json() : []).map((p) => ({ title: decode(p.title?.raw || p.title?.rendered), date: p.date, status: "programmato" }));
    out.scheduledTotal = Number(r.headers.get("X-WP-Total") || out.scheduled.length);
    if (!r.ok) out.authError = r.status;
  } catch (e) { out.scheduled = []; }
  try {
    const r = await fetch(base + "posts?status=draft&per_page=5&context=edit&_fields=id,title,modified", { headers: h });
    out.drafts = (r.ok ? await r.json() : []).map((p) => ({ title: decode(p.title?.raw || p.title?.rendered) || "(senza titolo)", date: p.modified }));
    out.draftsTotal = Number(r.headers.get("X-WP-Total") || out.drafts.length);
  } catch (e) {}
  try {
    const r = await fetch(base + "comments?status=hold&per_page=5&context=edit&_fields=id,author_name,content,date,link", { headers: h });
    out.pending = (r.ok ? await r.json() : []).map((c) => ({ author: decode(c.author_name), text: decode(c.content?.raw || c.content?.rendered).slice(0, 200), date: c.date, link: c.link }));
    out.pendingTotal = Number(r.headers.get("X-WP-Total") || out.pending.length);
  } catch (e) {}
  try {
    const r = await fetch(base + "plugins?_fields=plugin,name,status,version", { headers: h });
    if (r.ok) { const pl = await r.json(); out.plugins = { total: pl.length, active: pl.filter((p) => p.status === "active").length }; }
  } catch (e) {}
  return out;
}


// ------------------------------------------------------------------ Garage bici

const SERVICE = [
  { k: "lube", what: "Pulizia e lubrificazione catena", km: 250 },
  { k: "pads", what: "Pastiglie freni", km: 1500 },
  { k: "chain", what: "Catena (controllo usura / cambio)", km: 3000 },
  { k: "tyres", what: "Copertoni", km: 4000 },
  { k: "sealant", what: "Lattice tubeless", days: 120 },
  { k: "service", what: "Tagliando completo", km: 5000, days: 365 },
  { k: "cassette", what: "Pacco pignoni e corone", km: 9000 },
  { k: "cables", what: "Cavi e guaine / spurgo freni", km: 6000, days: 365 },
  { k: "bolts", what: "Controllo serraggi e ruote", km: 1000, days: 90 },
  { k: "fit", what: "Messa in sella (bike fit)", days: 730 },
];

function buildGarage(g, bk) {
  const rides = (bk && bk.rideLog) || [], sb = (bk && bk.bikes) || [];
  const linked = new Set((g.bikes || []).map((b) => b.stravaId).filter(Boolean));
  const dayMs = 86400000;
  return (g.bikes || []).map((b) => {
    const s = b.stravaId ? sb.find((x) => x.id === b.stravaId) : null;
    let km;
    if (s) km = s.km;
    else {
      const from = b.baseDate || b.since || "9999";
      km = Math.round((+b.baseKm || 0) + rides.filter((r) => r[0] > from && !linked.has(r[2])).reduce((t, r) => t + r[1], 0));
    }
    const log = (b.log || []).slice().sort((x, y) => x.date.localeCompare(y.date));
    const items = SERVICE.map((sv) => {
      const last = log.filter((l) => l.k === sv.k).pop();
      const lastKm = last ? last.km : 0;
      const lastDate = last ? last.date : (b.since || "");
      const sinceKm = Math.max(0, km - lastKm);
      const days = lastDate ? Math.floor((Date.now() - Date.parse(lastDate)) / dayMs) : 0;
      const pct = Math.max(sv.km ? sinceKm / sv.km : 0, sv.days && last ? days / sv.days : 0);
      return { k: sv.k, what: sv.what, every: sv.km || 0, everyDays: sv.days || 0, done: !!last, lastKm, lastDate: last ? last.date : "", sinceKm, days,
        leftKm: sv.km ? sv.km - sinceKm : null, leftDays: sv.days && last ? sv.days - days : null, pct: Math.round(pct * 100), status: pct >= 1 ? "due" : pct >= 0.85 ? "soon" : "ok" };
    }).sort((x, y) => y.pct - x.pct);
    return { id: b.id, name: b.name || "Bici", model: b.model || "", year: b.year || "", size: b.size || "", type: b.type || "", notes: b.notes || "", km, linked: !!s, stravaName: s ? s.name : "",
      dream: !!b.dream, since: b.since || "",
      items, log: log.slice(-8).reverse(), due: items.filter((i) => i.status === "due").length, soon: items.filter((i) => i.status === "soon").length };
  });
}

function garageHtml(key, data) {
  const K = JSON.stringify(key), D = JSON.stringify(data).replace(/</g, "\\u003c");
  return `<!doctype html><html lang="it"><head><meta charset="utf-8"><meta name="referrer" content="no-referrer"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Garage · MOOT LAB</title><style>html{background:#0a1020}body{font-family:-apple-system,system-ui,sans-serif;background:#0a1020;color:#eef;margin:0 auto;padding:16px;max-width:620px}
.c{background:#131d36;border-radius:14px;padding:14px;margin:12px 0}h1{font-size:22px}h2{font-size:17px;margin:0 0 6px}p,.mu{color:#9fb0cc;font-size:13px}
input,select,textarea{background:#0a1020;color:#fff;border:1px solid #2b3b5c;border-radius:8px;padding:9px;font-size:16px;width:100%;box-sizing:border-box;margin:3px 0}
label{font-size:12px;color:#9fb0cc}button{background:#7cc0ff;color:#000;border:0;border-radius:10px;padding:9px 12px;font-size:14px;font-weight:700;margin:6px 6px 0 0}
button.s{background:#22335c;color:#eef}.it{display:flex;align-items:center;gap:8px;padding:7px 0;border-top:1px solid #252a33}.it .t{flex:1;font-size:14px}
.bar{height:6px;border-radius:3px;background:#22335c;margin-top:4px;overflow:hidden}.bar i{display:block;height:100%}#m{color:#3ddc97;position:sticky;top:0}</style></head><body>
<h1>🚲 Il mio garage</h1><div id="m"></div><div id="g"></div>
<div class="c"><h2>➕ Aggiungi una bici</h2><div id="new"></div></div>
<script>const K=${K};let D=${D};
const e=s=>String(s??"").replace(/[&<>"]/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;"}[c]));
const m=t=>{document.getElementById("m").textContent=t;setTimeout(()=>document.getElementById("m").textContent="",2500)};
async function api(b){const r=await fetch("/impostazioni/garage/api?key="+encodeURIComponent(K),{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify(b)});const j=await r.json();if(j.garage){D.garage=j.garage;}return j}
function form(b){const raw=(D.raw||[]).find(x=>x.id===(b&&b.id))||{};const id=b?b.id:"";
const opts='<option value="">— non collegata (km a mano + uscite Strava) —</option>'+D.strava.map(s=>'<option value="'+e(s.id)+'"'+(raw.stravaId===s.id?" selected":"")+'>'+e(s.name)+' · '+s.km+' km (Strava)</option>').join("");
return '<label>Nome</label><input id="n'+id+'" value="'+e(raw.name||"")+'" placeholder="es. La gravel">'+
'<label>Modello</label><input id="mo'+id+'" value="'+e(raw.model||"")+'" placeholder="es. Specialized Diverge E5">'+
'<label>Tipo</label><select id="ty'+id+'">'+["Gravel","Strada","MTB","E-bike","Rulli","Città"].map(t=>'<option'+(raw.type===t?" selected":"")+'>'+t+'</option>').join("")+'</select>'+
'<label>Anno · Taglia</label><div style="display:flex;gap:6px"><input id="y'+id+'" value="'+e(raw.year||"")+'" placeholder="2026"><input id="sz'+id+'" value="'+e(raw.size||"")+'" placeholder="M / 54"></div>'+
'<label>Collega a una bici di Strava (i km si aggiornano da soli)</label><select id="sv'+id+'">'+opts+'</select>'+
'<label>Km attuali (solo se non collegata a Strava)</label><input id="k'+id+'" inputmode="decimal" placeholder="'+(b?b.km:"0")+'">'+
'<label>Note (gomme, rapporti, misure…)</label><textarea id="no'+id+'" rows="2">'+e(raw.notes||"")+'</textarea>'+
'<button onclick="save(\\''+id+'\\')">Salva</button>'}
async function save(id){const v=x=>document.getElementById(x+id).value;await api({action:"save",id,name:v("n"),model:v("mo"),type:v("ty"),year:v("y"),size:v("sz"),stravaId:v("sv"),km:v("k"),notes:v("no")});m("✓ Salvato");location.reload()}
async function done(id,k,what){const d=prompt("Fatto quando? (AAAA-MM-GG, vuoto = oggi)","");if(d===null)return;await api({action:"done",id,k,what,date:d.trim()});m("✓ Segnato: "+what);render()}
async function dellog(id,k,date,km){if(!confirm("Cancello questa voce?"))return;await api({action:"dellog",id,k,date,km});render()}
async function del(id){if(!confirm("Elimino la bici dal garage?"))return;await api({action:"delete",id});location.reload()}
function render(){document.getElementById("g").innerHTML=D.garage.map(b=>'<div class="c"><h2>'+e(b.name)+' <span class="mu">'+e(b.model)+'</span></h2>'+
'<p><b style="color:#ffd43b;font-size:20px">'+b.km.toLocaleString("it-IT")+' km</b> '+(b.linked?"· da Strava ("+e(b.stravaName)+")":"· km a mano + uscite Strava")+'</p>'+
b.items.map(i=>{const col=i.status==="due"?"#ff5a5a":i.status==="soon"?"#ffa23f":"#2ecc71";const left=i.leftKm!=null?(i.leftKm>0?"tra "+i.leftKm+" km":"da fare ("+(-i.leftKm)+" km oltre)"):(i.leftDays!=null?(i.leftDays>0?"tra "+i.leftDays+" gg":"da fare"):"mai segnato");
return '<div class="it"><div class="t">'+e(i.what)+'<div class="mu">'+(i.done?"ultima: "+e(i.lastDate)+" a "+i.lastKm+" km · ":"")+left+'</div><div class="bar"><i style="width:'+Math.min(100,i.pct)+'%;background:'+col+'"></i></div></div><button class="s" onclick="done(\\''+b.id+'\\',\\''+i.k+'\\',\\''+e(i.what).replace(/'/g,"")+'\\')">✓ Fatto</button></div>'}).join("")+
(b.log.length?'<h2 style="margin-top:12px">📒 Registro</h2>'+b.log.map((l,ix)=>'<div class="it"><div class="t">'+e(l.what)+'<div class="mu">'+e(l.date)+' · '+l.km+' km</div></div><button class="s" onclick="dellog(\\''+b.id+'\\',\\''+l.k+'\\',\\''+l.date+'\\','+l.km+')">✕</button></div>').join(""):"")+
'<details style="margin-top:10px"><summary class="mu">Modifica dati bici</summary>'+form(b)+'<button class="s" onclick="del(\\''+b.id+'\\')">Elimina bici</button></details></div>').join("")||'<p>Ancora nessuna bici: aggiungila qui sotto.</p>';
document.getElementById("new").innerHTML=form(null)}
render();</script></body></html>`;
}


// ------------------------------------------------------------------ Steam
async function steamApi(env) {
  if (!env.STEAM_KEY) return { at: Date.now(), error: "chiave Steam non configurata" };
  const cached = await env.KV.get("steam_cache", "json");
  if (cached && Date.now() - cached.at < 15 * 60_000) return cached;
  const k = encodeURIComponent(env.STEAM_KEY);
  const get = async (u) => { try { const r = await fetch(u, { headers: { "user-agent": "MootLab" } }); return r.ok ? await r.json() : null; } catch { return null; } };
  let id = (env.STEAM_ID || "").trim();
  if (!/^\d{17}$/.test(id)) {
    const v = await get(`https://api.steampowered.com/ISteamUser/ResolveVanityURL/v1/?key=${k}&vanityurl=${encodeURIComponent(id || "ku84")}`);
    id = v?.response?.steamid || "";
  }
  if (!id) { await env.KV.put("steam_err", JSON.stringify({ at: Date.now(), e: "vanity non risolto" })); return { at: Date.now(), error: "profilo Steam non trovato: aggiungi il secret STEAM_ID con il numero di 17 cifre" }; }
  const [sum, recent, owned, lvl, friends] = await Promise.all([
    get(`https://api.steampowered.com/ISteamUser/GetPlayerSummaries/v2/?key=${k}&steamids=${id}`),
    get(`https://api.steampowered.com/IPlayerService/GetRecentlyPlayedGames/v1/?key=${k}&steamid=${id}&count=8`),
    get(`https://api.steampowered.com/IPlayerService/GetOwnedGames/v1/?key=${k}&steamid=${id}&include_appinfo=1&include_played_free_games=1`),
    get(`https://api.steampowered.com/IPlayerService/GetSteamLevel/v1/?key=${k}&steamid=${id}`),
    get(`https://api.steampowered.com/ISteamUser/GetFriendList/v1/?key=${k}&steamid=${id}&relationship=friend`),
  ]);
  const p = sum?.response?.players?.[0] || {};
  if (!p.steamid) { await env.KV.put("steam_err", JSON.stringify({ at: Date.now(), e: "summary vuoto", id: id.slice(0, 4) })); return { at: Date.now(), error: "Steam non risponde o la chiave non è valida" }; }
  const img = (g) => `https://cdn.cloudflare.steamstatic.com/steam/apps/${g.appid}/header.jpg`;
  const games = owned?.response?.games || [];
  const out = {
    at: Date.now(),
    name: p.personaname || "", avatar: p.avatarfull || "", state: p.personastate ?? 0, playing: p.gameextrainfo || "",
    country: p.loccountrycode || "", created: (p.timecreated || 0) * 1000, lastOff: (p.lastlogoff || 0) * 1000,
    private: p.communityvisibilitystate !== 3,
    level: lvl?.response?.player_level ?? null,
    friends: friends?.friendslist?.friends?.length ?? null,
    count: owned?.response?.game_count ?? games.length,
    totalHours: Math.round(games.reduce((s, g) => s + (g.playtime_forever || 0), 0) / 60),
    recent: (recent?.response?.games || []).map((g) => ({ id: g.appid, name: g.name, h2w: Math.round((g.playtime_2weeks || 0) / 6) / 10, h: Math.round((g.playtime_forever || 0) / 60), img: img(g) })),
    top: games.slice().sort((a, b) => (b.playtime_forever || 0) - (a.playtime_forever || 0)).slice(0, 12).map((g) => ({ id: g.appid, name: g.name, h: Math.round((g.playtime_forever || 0) / 60), last: (g.rtime_last_played || 0) * 1000, img: img(g) })),
    never: games.filter((g) => !g.playtime_forever).length,
  };
  await env.KV.put("steam_cache", JSON.stringify(out));
  return out;
}


// ------------------------------------------------------------------ stato dei dati e backup

/** {nome, dove si legge il momento dell'aggiornamento, ore oltre le quali è "fermo", solo mio} */
const SOURCES = [
  ["Backend (sito, avvisi, notizie)", "state:updatedAt", 0.5],
  ["Strava", "state:strava.updatedAt", 6, true],
  ["Garmin", "state:garmin.updatedAt", 4, true],
  ["Netatmo", "state:netatmo.updatedAt", 3, true],
  ["Notizie Verona", "kv:news:Verona.at", 2],
  ["F1 e MotoGP", "ext:sports_ext", 8],
  ["Velocità del sito", "ext:speed_ext", 8, true],
  ["Guida TV", "ext:epg_ext", 8],
  ["Carburanti e prezzi", "ext:prices_ext", 8],
  ["Siti più visitati", "ext:topsites_ext", 8],
  ["Film, serie e Spotify", "ext:fun_ext", 8],
  ["Esports CS", "ext:esports_ext", 8],
  ["Serie C", "ext:seriec_ext", 8],
  ["Cyber sicurezza", "ext:cyber_ext", 8, true],
  ["WordPress", "ext:wp_ext", 3, true],
  ["Il mio profilo UTMB", "ext:utmbme_ext", 8, true],
  ["Steam", "kv:steam_cache.at", 0, true],
  ["Versione app sul server", "ext:apkver_ext", 0],
  ["Copia di sicurezza", "ext:backup_ext", 24 * 8, true],
];

async function dataStatus(env, fresh) {
  const state = (await env.KV.get("state", "json")) || {};
  const meta = (await env.KV.get("extmeta", "json")) || {};
  const pick = (o, path) => path.split(".").reduce((x, k) => (x == null ? x : x[k]), o);
  const items = [];
  for (const [name, src, maxH, mine] of SOURCES) {
    if (mine && env.FAMILY) continue;
    let at = 0;
    const [kind, rest] = [src.slice(0, src.indexOf(":")), src.slice(src.indexOf(":") + 1)];
    if (kind === "state") at = +pick(state, rest) || 0;
    else if (kind === "ext") at = +meta[rest] || 0;
    else { const i = rest.lastIndexOf("."); at = +pick((await env.KV.get(rest.slice(0, i), "json")) || {}, rest.slice(i + 1)) || 0; }
    if (name === "Strava" && !env.STRAVA_CLIENT_ID) continue;
    if (name === "Garmin" && !env.GARMIN_API_KEY) continue;
    if (name === "Netatmo" && !env.NETATMO_CLIENT_ID) continue;
    if (name === "Steam" && !env.STEAM_KEY) continue;
    const age = at ? (Date.now() - at) / 3600000 : null;
    items.push({ name, at, maxH, ok: !maxH || (at > 0 && age <= maxH), never: !at });
  }
  // lavori automatici su GitHub (repo pubblico: nessuna chiave)
  let runs = (await env.KV.get("gh_runs", "json")) || null;
  if (fresh || !runs || Date.now() - runs.at > 10 * 60000) {
    try {
      const r = await fetch("https://api.github.com/repos/mootlab/moot-lab-tv-2/actions/runs?per_page=40", { headers: { "user-agent": "MootLab", accept: "application/vnd.github+json" } });
      const j = await r.json();
      const seen = {}, list = [];
      for (const x of j.workflow_runs || []) {
        if (seen[x.name]) continue;
        seen[x.name] = 1;
        list.push({ name: x.name, ok: x.conclusion === "success", running: x.status !== "completed", conclusion: x.conclusion || x.status, at: Date.parse(x.updated_at) || 0 });
      }
      runs = { at: Date.now(), list };
      await env.KV.put("gh_runs", JSON.stringify(runs));
    } catch (e) { runs = runs || { at: 0, list: [] }; }
  }
  const bad = items.filter((i) => !i.ok).length + runs.list.filter((r) => !r.ok && !r.running).length;
  return { at: Date.now(), items, runs: runs.list, bad };
}

/** Una volta all'ora: se una fonte si ferma (o un lavoro su GitHub fallisce) avviso su Telegram, una volta sola. */
async function statusAlerts(env) {
  const last = +(await env.KV.get("status_check_at")) || 0;
  if (Date.now() - last < 3600000) return;
  await env.KV.put("status_check_at", String(Date.now()));
  const st = await dataStatus(env, true);
  const stale = st.items.filter((i) => !i.ok && !i.never).map((i) => "📡 " + i.name).concat(st.runs.filter((r) => !r.ok && !r.running).map((r) => "⚙️ " + r.name));
  const prev = (await env.KV.get("status_stale", "json")) || [];
  const fresh = stale.filter((x) => !prev.includes(x));
  const fixed = prev.filter((x) => !stale.includes(x));
  await env.KV.put("status_stale", JSON.stringify(stale));
  const techOn = !!(await env.KV.get("tech_alerts_on")); // fonti dati della TV ferme: si vede sulla TV, niente Telegram
  if (techOn && fresh.length) await tgSend(env, "⚠️ <b>MOOT LAB · dati fermi</b>\n" + fresh.join("\n") + "\n\nDettagli sulla TV: ⚙️ Impostazioni → Stato dei dati.");
  if (techOn && fixed.length && !stale.length) await tgSend(env, "✅ <b>MOOT LAB</b>: tutte le fonti sono tornate a posto.");
}


/** Paginetta per il telefono: calendario (eventi, turni, compleanni) o cantina. */
function phoneEditHtml(page, key, d, fam) {
  const E = (t) => String(t ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const J = (o) => JSON.stringify(o).replace(/</g, "\\u003c");
  const today = new Date(Date.now() + 3600000).toISOString().slice(0, 10);
  const head = `<!doctype html><html lang="it"><head><meta charset="utf-8"><meta name="referrer" content="no-referrer"><meta name="viewport" content="width=device-width,initial-scale=1"><title>MOOT LAB · ${page}</title>
<style>html{background:#0a1020}body{font-family:-apple-system,system-ui,sans-serif;background:#0a1020;color:#eef;margin:0 auto;padding:16px;max-width:560px}.c{background:#131d36;border-radius:14px;padding:14px;margin:12px 0}
h1{font-size:22px}h2{font-size:16px;margin:0 0 8px}p,small{color:#9fb0cc;font-size:14px}input,select{background:#0a1020;color:#fff;border:1px solid #2b3b5c;border-radius:8px;padding:10px;font-size:16px;width:100%;box-sizing:border-box;margin:4px 0}
button{background:#7cc0ff;color:#000;border:0;border-radius:10px;padding:10px 14px;font-size:15px;font-weight:700;margin-top:6px}.x{background:#22335c;color:#eef;padding:6px 10px;margin:0 0 0 6px}
.r{display:flex;align-items:center;justify-content:space-between;border-bottom:1px solid #2b3b5c;padding:8px 0}.r b{font-weight:600}#m{position:sticky;top:0;color:#3ddc97;background:#0a1020;padding:4px 0}a{color:#7cc0ff}</style></head><body>
<a href="/impostazioni?key=${encodeURIComponent(key)}">‹ Impostazioni</a><div id="m"></div>`;
  const js = `<script>const K=${J(key)};const m=t=>document.getElementById("m").textContent=t;
async function api(b){const r=await fetch(location.pathname.replace(/\\/$/,"")+"/api?key="+encodeURIComponent(K),{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify(b)});if(!r.ok){m("Errore");return}m("✓ Salvato");setTimeout(()=>location.reload(),500)}
const v=id=>document.getElementById(id).value;</script>`;
  if (page === "cantina") {
    const rows = (d.cellar || []).map((w) => `<div class="r"><span><b>${E(w.year || "")} ${E(w.name)}</b><br><small>${E(w.producer)} · ${E(w.value || "")}</small></span><span><button class="x" onclick='api({op:"qty",id:${J(w.id)},d:-1})'>−</button> <b>${E(w.qty ?? 1)}</b> <button class="x" onclick='api({op:"qty",id:${J(w.id)},d:1})'>+</button><button class="x" onclick='confirm("Togliere questa bottiglia?")&&api({op:"del",id:${J(w.id)}})'>🗑</button></span></div>`).join("");
    return head + `<h1>🍷 La mia cantina</h1><div class="c">${rows || "<p>Nessuna bottiglia.</p>"}</div>
<div class="c"><h2>Aggiungi una bottiglia</h2><input id="n" placeholder="Nome del vino (es. Amarone Classico)"><input id="p" placeholder="Produttore"><input id="y" inputmode="numeric" placeholder="Annata (es. 2015)"><input id="g" placeholder="Zona (es. Valpolicella)"><input id="val" placeholder="Valore indicativo (es. 80–120 €)"><input id="q" inputmode="numeric" value="1" placeholder="Quante bottiglie">
<button onclick='api({op:"add",name:v("n"),producer:v("p"),year:v("y"),region:v("g"),value:v("val"),qty:v("q")})'>Aggiungi</button><p>Storia, abbinamenti e quando berla li aggiungo io quando me lo chiedi in chat.</p></div>` + js + "</body></html>";
  }
  const ev = (d.events || []).filter((e) => e.date >= new Date(Date.now() - 30 * 86400000).toISOString().slice(0, 10) && (!fam || e.family !== false));
  const evRows = ev.map((e) => `<div class="r"><span><b>${E(e.date.split("-").reverse().join("/"))}</b> ${E(e.title)}${e.family === false ? " <small>(solo nostra TV)</small>" : ""}${e.by === "genitori" ? " <small>(dai genitori)</small>" : ""}</span>${!fam || e.by === "genitori" ? `<button class="x" onclick='confirm("Cancellare?")&&api({op:"delEvent",date:${J(e.date)},title:${J(e.title)}})'>🗑</button>` : ""}</div>`).join("");
  let out = head + `<h1>📅 Calendario</h1>
<div class="c"><h2>Aggiungi un evento</h2><input id="d" type="date" value="${today}"><input id="t" placeholder="Cosa (es. 🎂 Festa di Edoardo, 🏥 Visita, ✈️ Partenza)">${fam ? "" : `<label><input id="f" type="checkbox" checked style="width:auto"> Visibile anche sulla TV dei genitori</label>`}
<button onclick='api({op:"addEvent",date:v("d"),title:v("t")${fam ? "" : ',family:document.getElementById("f").checked'}})'>Aggiungi</button></div>
<div class="c"><h2>Eventi</h2>${evRows || "<p>Nessun evento in programma.</p>"}</div>`;
  if (!fam) {
    const days = Object.entries((d.shifts || {}).days || {}).filter(([k]) => k >= today).sort().slice(0, 60);
    out += `<div class="c"><h2>👩‍⚕️ Turni di ${E((d.shifts || {}).who || "Giulia")}</h2><input id="sd" type="date" value="${today}"><input id="st" placeholder="es. 14:00-18:00, riposo, notte"><button onclick='api({op:"setShift",date:v("sd"),text:v("st")})'>Salva turno</button><p>Per cancellare un turno: scegli il giorno e salva con il campo vuoto.</p>
${days.map(([k, t]) => `<div class="r"><span><b>${E(k.split("-").reverse().join("/"))}</b> ${E(t)}</span><button class="x" onclick='api({op:"setShift",date:${J(k)},text:""})'>🗑</button></div>`).join("") || "<p>Nessun turno inserito.</p>"}</div>
<div class="c"><h2>🎂 Compleanni e anniversari</h2><input id="bd" type="date"><input id="bn" placeholder="Nome (es. Zio Fausto)"><select id="bk"><option value="birthday">Compleanno</option><option value="anniversary">Anniversario di matrimonio</option></select><label><input id="by" type="checkbox" style="width:auto"> Conosco l'anno (per contare gli anni)</label>
<button onclick='const x=v("bd");if(!x)return m("Scegli la data");api({op:"addBday",md:x.slice(5),name:v("bn"),year:document.getElementById("by").checked?x.slice(0,4):0,kind:v("bk")})'>Aggiungi</button>
${(d.birthdays || []).map((b) => `<div class="r"><span><b>${E(b.md.split("-").reverse().join("/"))}</b> ${b.kind === "anniversary" ? "💍 " : "🎂 "}${E(b.name)}${b.year ? " <small>(" + E(b.year) + ")</small>" : ""}</span><button class="x" onclick='confirm("Cancellare?")&&api({op:"delBday",md:${J(b.md)},name:${J(b.name)}})'>🗑</button></div>`).join("")}</div>`;
  } else out += `<p>Gli eventi che aggiungete voi compaiono anche sulla TV di Cri. Potete cancellare solo i vostri.</p>`;
  return out + js + "</body></html>";
}


/** Archivio dei visitatori giorno per giorno: unisco gli ultimi 30 giorni di GA a quello che c'è già; la prima volta recupero tutto lo storico. */
async function visitsLog(env, state, recent) {
  const log = (await env.KV.get("visits_log", "json")) || { days: {} };
  log.days = log.days || {};
  const key = (d) => `${d.slice(0, 4)}-${d.slice(4, 6)}-${d.slice(6, 8)}`;
  if (!log.full) {
    const since = env.SITE_SINCE || "2020-01-01";
    const j = await ga(env, state, "runReport", { dateRanges: [{ startDate: since, endDate: "today" }], dimensions: [{ name: "date" }], metrics: [{ name: "activeUsers" }, { name: "screenPageViews" }], orderBys: [{ dimension: { dimensionName: "date" } }], limit: 10000 });
    for (const r of j.rows || []) log.days[key(r.dimensionValues[0].value)] = [Number(r.metricValues[0].value || 0), Number(r.metricValues[1].value || 0)];
    log.full = true;
  }
  for (const r of recent || []) log.days[key(r.d)] = [r.users, r.views];
  log.at = Date.now();
  await env.KV.put("visits_log", JSON.stringify(log));
}


// ------------------------------------------------------------------ firewall di casa visto da fuori
const PORTS = [
  [21, "FTP", "trasferimento file senza cifratura"], [22, "SSH", "accesso remoto ai comandi"], [23, "Telnet", "accesso remoto vecchio e senza cifratura"],
  [80, "HTTP", "pannello web del router o di un dispositivo"], [443, "HTTPS", "pannello web cifrato"], [445, "SMB", "cartelle condivise di Windows"],
  [554, "RTSP", "video delle telecamere"], [1883, "MQTT", "domotica"], [3389, "Desktop remoto", "controllo a distanza di un PC Windows"],
  [5900, "VNC", "controllo a distanza dello schermo"], [7547, "TR-069", "gestione del router da parte dell'operatore"], [8080, "HTTP alternativo", "pannelli web di dispositivi"],
  [8443, "HTTPS alternativo", "pannelli web di dispositivi"], [32400, "Plex", "server multimediale"],
];

async function portScan(ip, env) {
  const out = { at: Date.now(), ip, v6: ip.includes(":"), ports: [] };
  if (!ip) return { ...out, error: "IP non rilevato" };
  const host = out.v6 ? `[${ip}]` : ip;
  const probe = async ([port, name, what]) => {
    let state = "chiusa";
    try {
      const sock = connect({ hostname: host.replace(/^\[|\]$/g, ""), port });
      const r = await Promise.race([sock.opened.then(() => "aperta"), new Promise((res) => setTimeout(() => res("filtrata"), 2500))]);
      state = r;
      try { sock.close(); } catch {}
    } catch (e) { state = "chiusa"; }
    return { port, name, what, state };
  };
  out.ports = await Promise.all(PORTS.map(probe));
  out.open = out.ports.filter((p) => p.state === "aperta").length;
  await env.KV.put("portscan:" + ip, JSON.stringify(out), { expirationTtl: 3600 });
  return out;
}


// ------------------------------------------------------------------ Counter-Strike 2: server italiani e datacenter Valve vicini
async function csServers(env) {
  const c = await env.KV.get("cs_servers", "json");
  if (c && Date.now() - c.at < 5 * 60000) return c;
  const out = { at: Date.now(), servers: [], datacenters: [], players: 0 };
  const get = async (u) => { try { const r = await fetch(u, { headers: { "user-agent": "MootLab" } }); return r.ok ? await r.json() : null; } catch { return null; } };
  if (env.STEAM_KEY) {
    const k = encodeURIComponent(env.STEAM_KEY);
    const seen = new Set();
    for (const f of ["\\appid\\730\\name_match\\*ita*", "\\appid\\730\\name_match\\*italia*", "\\appid\\730\\name_match\\*[IT]*", "\\appid\\730\\gametype\\*ita*"]) {
      const j = await get(`https://api.steampowered.com/IGameServersService/GetServerList/v1/?key=${k}&limit=200&filter=${encodeURIComponent(f)}`);
      for (const sv of j?.response?.servers || []) {
        if (seen.has(sv.addr) || /hong|taiwan|brasil|brazil/i.test(sv.name || "")) continue;
        seen.add(sv.addr);
        out.servers.push({ name: (sv.name || "").slice(0, 70), map: sv.map || "", players: sv.players || 0, max: sv.max_players || 0, bots: sv.bots || 0, secure: !!sv.secure, pw: false, addr: sv.addr });
      }
    }
    out.servers.sort((a, b) => b.players - a.players);
    out.servers = out.servers.slice(0, 40);
    const st = await get(`https://api.steampowered.com/ICSGOServers_730/GetGameServersStatus/v1/?key=${k}`);
    const r = st?.result || {};
    const near = ["Vienna", "Frankfurt", "Madrid", "Paris", "Amsterdam", "Warsaw", "Stockholm", "London", "Luxembourg", "Helsinki"];
    for (const [name, d] of Object.entries(r.datacenters || {})) if (near.some((n) => name.toLowerCase().includes(n.toLowerCase()))) out.datacenters.push({ name, capacity: d.capacity, load: d.load });
    out.matchmaking = r.matchmaking || null;
    out.services = r.services || null;
  }
  const cur = await get("https://api.steampowered.com/ISteamUserStats/GetNumberOfCurrentPlayers/v1/?appid=730");
  out.players = cur?.response?.player_count || 0;
  await env.KV.put("cs_servers", JSON.stringify(out));
  return out;
}


/** Pagina per caricare le foto del salvaschermo: scegli una cartella (PC) o più foto (telefono); le rimpicciolisco prima di caricarle. */
function albumHtml(key, idx) {
  const J = (o) => JSON.stringify(o).replace(/</g, "\\u003c");
  const thumbs = idx.slice().reverse().map((p) => `<div class="t"><img loading="lazy" src="/album/${p.id}?key=${encodeURIComponent(key)}"><button class="x" onclick='del(${J(p.id)})'>🗑</button></div>`).join("");
  return `<!doctype html><html lang="it"><head><meta charset="utf-8"><meta name="referrer" content="no-referrer"><meta name="viewport" content="width=device-width,initial-scale=1"><title>MOOT LAB · Album</title>
<style>html{background:#0a1020}body{font-family:-apple-system,system-ui,sans-serif;background:#0a1020;color:#eef;margin:0 auto;padding:16px;max-width:900px}.c{background:#131d36;border-radius:14px;padding:14px;margin:12px 0}
h1{font-size:22px}p{color:#9fb0cc;font-size:14px}button,label.b{background:#7cc0ff;color:#000;border:0;border-radius:10px;padding:12px 16px;font-size:15px;font-weight:700;margin:6px 6px 0 0;display:inline-block;cursor:pointer}
.g{display:grid;grid-template-columns:repeat(auto-fill,minmax(140px,1fr));gap:8px}.t{position:relative}.t img{width:100%;aspect-ratio:16/9;object-fit:cover;border-radius:8px;background:#222}
.x{position:absolute;top:4px;right:4px;background:#000a;color:#fff;padding:4px 8px;margin:0}#m{color:#3ddc97;min-height:20px}progress{width:100%}input{display:none}a{color:#7cc0ff}</style></head><body>
<a href="/impostazioni?key=${encodeURIComponent(key)}">‹ Impostazioni</a><h1>📷 Le nostre foto · salvaschermo</h1>
<div class="c"><p>Dal <b>PC</b>: "Scegli una cartella" e carica tutte le foto dentro. Dal <b>telefono</b>: "Scegli le foto". Le rimpicciolisco per la TV (Full HD), quindi vanno su veloci. Sulla TV: ⚙️ Impostazioni → Salvaschermo → Sfondo "Le nostre foto".</p>
<label class="b">📁 Scegli una cartella<input id="dir" type="file" webkitdirectory multiple accept="image/*"></label><label class="b">🖼 Scegli le foto<input id="files" type="file" multiple accept="image/*"></label>
<div id="m"></div><progress id="pg" value="0" max="1" style="display:none"></progress></div>
<div class="c"><p><b>${idx.length}</b> foto nell'album (massimo 300). ${idx.length ? `<button class="x" style="position:static;background:#2a2f38" onclick='if(confirm("Cancellare TUTTE le foto?"))api({op:"delAll"})'>Svuota l'album</button>` : ""}</p><div class="g">${thumbs}</div></div>
<script>const K=${J(key)};const m=t=>document.getElementById("m").textContent=t;
async function api(b){await fetch("/impostazioni/album/api?key="+encodeURIComponent(K),{method:"POST",headers:{"content-type":"application/json"},body:JSON.stringify(b)});location.reload()}
function del(id){api({op:"del",id})}
async function shrink(f){const bmp=await createImageBitmap(f,{imageOrientation:"from-image"}).catch(()=>null);if(!bmp)return null;const s=Math.min(1,1920/Math.max(bmp.width,bmp.height));const cv=document.createElement("canvas");cv.width=Math.round(bmp.width*s);cv.height=Math.round(bmp.height*s);cv.getContext("2d").drawImage(bmp,0,0,cv.width,cv.height);return await new Promise(r=>cv.toBlob(r,"image/jpeg",.85))}
async function up(list){const fs=[...list].filter(f=>/^image\\//.test(f.type)||/\\.(jpe?g|png|heic|webp)$/i.test(f.name));if(!fs.length)return m("Nessuna foto trovata");const pg=document.getElementById("pg");pg.style.display="block";pg.max=fs.length;let ok=0,ko=0;
for(let i=0;i<fs.length;i++){m("Carico "+(i+1)+" di "+fs.length+"…");try{const b=await shrink(fs[i]);if(!b){ko++;continue}const r=await fetch("/impostazioni/album/api?key="+encodeURIComponent(K)+"&name="+encodeURIComponent(fs[i].name),{method:"POST",headers:{"content-type":"image/jpeg"},body:b});if(r.ok)ok++;else{ko++;const j=await r.json().catch(()=>({}));if(j.error){m(j.error);break}}}catch(e){ko++}pg.value=i+1}
m("✓ Caricate "+ok+" foto"+(ko?" ("+ko+" non riuscite, ad es. formati non supportati)":""));setTimeout(()=>location.reload(),1500)}
document.getElementById("dir").onchange=e=>up(e.target.files);document.getElementById("files").onchange=e=>up(e.target.files);</script></body></html>`;
}


// ------------------------------------------------------------------ farmacie di turno (farmamiaverona.it, Federfarma Verona)
async function pharmacies(env, lat, lon) {
  let all = await env.KV.get("pharm_cache", "json");
  if (!all || Date.now() - all.at > 20 * 60000) {
    try {
      const r = await fetch("https://www.farmamiaverona.it/", { headers: { "user-agent": "Mozilla/5.0 (MootLab TV)" } });
      const s = await r.text();
      const i = s.indexOf("window.locationData = ");
      const e = s.indexOf("];", i);
      let js = s.slice(i + 22, e + 1).replace(/\/\/[^\n]*/g, "").replace(/,\s*([\]}])/g, "$1");
      const arr = JSON.parse(js);
      const dec = (t) => String(t || "").replace(/&amp;/g, "&").replace(/&#039;|&apos;/g, "'").replace(/&quot;/g, '"').trim();
      const list = arr.filter((a) => a.show !== false && a.lat && a.lng).map((a) => ({
        name: dec(a.name), address: dec(a.address), location: dec(a.location), city: dec(a.city), phone: dec(a.phone),
        lat: +a.lat, lng: +a.lng, duty: !!(a.state && (a.state.shift === 1 || a.state.type === "SHIFT")),
        openings: (a.openings || []).map((o) => [o.weekday, o.closed ? 1 : 0, o.nonstop ? 1 : 0, o.morning_start, o.morning_end, o.afternoon_start, o.afternoon_end]),
      }));
      all = { at: Date.now(), list };
      await env.KV.put("pharm_cache", JSON.stringify(all));
    } catch (e) { if (!all) return { at: 0, error: "farmacie non disponibili ora", duty: [], open: [] }; }
  }
  const km = (a) => { const R = 6371, d1 = (a.lat - lat) * Math.PI / 180, d2 = (a.lng - lon) * Math.PI / 180; const x = Math.sin(d1 / 2) ** 2 + Math.cos(lat * Math.PI / 180) * Math.cos(a.lat * Math.PI / 180) * Math.sin(d2 / 2) ** 2; return Math.round(R * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x)) * 10) / 10; };
  // ora di Roma
  const now = new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
  const wd = now.getDay() === 0 ? 7 : now.getDay(), hm = now.getHours() * 100 + now.getMinutes();
  const t = (x) => (x ? +x.slice(0, 2) * 100 + +x.slice(3, 5) : null);
  const today = (a) => a.openings.find((o) => o[0] === wd);
  const hoursTxt = (o) => !o ? "" : o[1] ? "chiusa oggi" : o[2] ? `${(o[3] || "").slice(0, 5)}–${(o[6] || o[4] || "").slice(0, 5)} continuato` : [o[3] && o[4] ? `${o[3].slice(0, 5)}–${o[4].slice(0, 5)}` : "", o[5] && o[6] ? `${o[5].slice(0, 5)}–${o[6].slice(0, 5)}` : ""].filter(Boolean).join(" · ");
  const isOpen = (o) => { if (!o || o[1]) return false; const ms = t(o[3]), me = t(o[4]), as = t(o[5]), ae = t(o[6]); if (o[2] && ms != null) return hm >= ms && hm < (ae ?? me); return (ms != null && hm >= ms && hm < me) || (as != null && hm >= as && hm < ae); };
  const out = (a) => ({ name: a.name, address: a.address, place: a.location && a.location.toUpperCase() !== a.city.toUpperCase() ? a.location : "", city: a.city, phone: a.phone, km: km(a), lat: a.lat, lng: a.lng, hours: a.duty ? "di turno: aperta giorno e notte" : hoursTxt(today(a)) });
  const duty = all.list.filter((a) => a.duty).map(out).sort((x, y) => x.km - y.km);
  const open = all.list.filter((a) => !a.duty && isOpen(today(a))).map(out).sort((x, y) => x.km - y.km).slice(0, 12);
  return { at: all.at, duty, open, now: `${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}` };
}
