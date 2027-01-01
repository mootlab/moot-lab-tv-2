import { signalApi, feelSave } from "./signal.js";
import { pollenApi } from "./pollini.js";
import { quadroApi } from "./quadro.js";
import { dailyApi, raceDayApi, stopSave } from "./daily.js";
import { eventsApi, eventJoin } from "./events.js";
import { deskApi, deskDone } from "./redazione.js";
import { simApi } from "./sim.js";
import { archiveApi, archiveDone } from "./archive.js";
import { voiceApi, voiceAudio } from "./voice.js";
import { shoesApi, shoeEdit } from "./shoes.js";
import { gymApi, gymDone } from "./machines.js";
import { progress } from "./progress.js";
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
const PC_VER = (() => { let h = 0; for (let i = 0; i < PC_HTML.length; i++) h = (h * 31 + PC_HTML.charCodeAt(i)) | 0; return (h >>> 0).toString(36) + PC_HTML.length.toString(36); })();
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
import { metricsApi } from "./metrics.js";
import { labApi, labEdit, compareApi, labCsv } from "./labtick.js";
import { routesApi, routesEdit } from "./routes.js";
import { seasonApi } from "./season.js";
import { debriefOf } from "./debrief.js";
import { bodyEdit } from "./pausa.js";
import { relaxApi, relaxEdit } from "./relax.js";
import { coachHub, compareEdit, careHub, runsApi, runApi } from "./study.js";
import { bodyApi } from "./body.js";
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
// 📱 l'app della corsa apre solo le sue pagine: tolgo dal file quelle che non può raggiungere, così sul telefono pesa meno
let CH = null;
export function coachHtml(html = PC_HTML) {
  if (CH && html === PC_HTML) return CH;
  const ok = new Set(((html.match(/const COACHP = new Set\(\[([^\]]+)\]/) || [])[1] || "").match(/\w+/g) || []); if (ok.size < 10) return html;
  const out = html.replace(/^R\.(\w+) = async \(\) => \{\n[\s\S]*?^\};\n/gm, (m, id) => (ok.has(id) || id === "dash" ? m : `R.${id} = () => "";\n`));
  if (html === PC_HTML) CH = out; return out;
}
const OGGI_SVG = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs><linearGradient id="a" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#16306f"/><stop offset="1" stop-color="#0a1020"/></linearGradient></defs><rect width="512" height="512" fill="url(#a)"/><circle cx="256" cy="256" r="150" fill="none" stroke="#fff" stroke-opacity=".14" stroke-width="40"/><path d="M256 106a150 150 0 1 1-142.700 103.600" fill="none" stroke="#3ddc97" stroke-width="40" stroke-linecap="round"/><circle cx="256" cy="256" r="62" fill="#ffd43b"/></svg>`;
const OGGI_PNG = "iVBORw0KGgoAAAANSUhEUgAAALQAAAC0CAIAAACyr5FlAAAQAElEQVR4AexdCWBbxbWd97TYlmzLsuM9dhw7+56wt0Apa4ECYWtaSgsB+ssOhZKylg+UwG/50A+U/LYshQTKVrYSoHxSSptCIASyJ07iJHZiO95t2ZJtbfPPnZFkxU6cJ+lJdmw5T1dXV/PucubOnXnzJEXNnX1j3pyb8uYIGuDx8qakPI9gGdU4qIrCGOeM0RMRBp5BlJQDhVGOgyoTg3M/YSESg5MokDA8KQcmCtAYjfgEKoeCooGcUDBUOAjAkJVDScoViQklCMAgZDCMOB8N+KByYGhgLuFMUTjnFDheERQhPikHInwU4qPSwGAcVI4JHuAZJEGe3g3ySTmhwZAqKChM8kRHJD6qiErWBhQOxBnkKfIgz5NyjmQAQAoLYjIK8AlWDswjjGEepVyRPMBA/JInysW7TEnKFYZMGQ040JqD4qTagImFJ/kkAiEEVIZKgMxAbeAYDyI/knwSE5EDSA5O8wXnyBdgEuDpBQ/wSB8W5JNygRqQ6cNq5OKD5KBqgQCx2iDKA/Wjj2cDJLJNUj7ScVCRGsgDGgd4EtFCIgoE5URSDjQAzOjEQRWXH5QHVDmQFMgPVE5UBckDlRCflEtMRg0OonLImDFARGYExkqSBwKjGxMV4fdlA16EEImCT547shCgHVKkAc0eslqKF5hraJYhnofxLIxPyjmjPx6GCQvjR4KcdkgpMygsjulF8CAhHikT4pNyBgjwQK0NYjWS8cEOqQyWPq8QLIpJPokJ5YBK+zmcK4oYARgOSZ4QQIFIYsJROcTsyJM0iUB/BFRRLDhocDsjyWP9hUVFEgdGVysKU8S1CaoHEEnyicWBDV/MReUg/xhnYsQw+MqSPEaLgoXH6MaE1hyEAhc5kaRJBMIQoB1SzjmKRoiKCxfOMG6SciAwinFAcnBkAxZgIYosIZ4l5QKBUYwDkgOJEawTcpQkaRIBgYC4K4spBOMDVFRRyLEKQcpAkORHMw4qVhvIAOQB1udJPolDeA4EK4esGcOJop8Co1ZXr1AUzSajJdWUmZFmz7RkZ6WPsacXHV8w7rLx5fdOrVg8reI/p46/Y3LZrRNLry0fu7CsYH6xfZ49xWZSFLrDECev4hFp7DpF5QD6wCxEAUCIP/zliMBqScnJSi8qyC4tyikryS0usOfnZkGSZbPaStKzF5XZbiuxXDAmZV66ebrVPDc99djMtBOzrGfkZMzPtS8sKrh3QvkLcya/MGfSr2eWXzeh8Ixi65hURRW5Au0hrEYWbsgt2udAUOAYBctBaZaRPN4QkeP65bCTp5iNdpu1MC8L2ZA7JhN1IsVsMBhoRxhhUYx4KjCa7yo2TEsDe8hDyTQapqSlnG7Puq649JmZk56YPf76iQUn5qXaUg5HfMhnxDxo/yL/qQkeyA8MA1CGROCceMYZ/iTPwVPKDHO50aDabeklhTlF+fYsmyU1xYQ8CPqM57C4VG5emKemqQgxikMtMaeebrffWlb27KyJ900vOKXAmGoCerABi6SQC1v88MANnrMB/R6oHDKPEAdDZOI3OQISik3mCE6ne/zDUw63062pBfn2kqIcW2aa0XjouIxn2tViM06M8VBMimluuv3G0gnPzx6/aHL20WOQFAGUhGp+GOLJRb+rioJc5yC4WgGH3FAUPEMiKTKDgxu2cqPRkJ1lHTd2zJicjDRZJ7T5rx6bLvpON6KkGVKPz8q/u2Ly03OLzxurmDASoZwrCvAL0eGOp6JIb8nP0AijSGS+7E+Hr9xkNOTmZI4tzLFlWhT8IX9Fvmv1P9OArovHYcg1264aO/npeWMvKjWlGbX6E6n/8W+vUp5w5DVmjUAeKLS0GNa8QVUoLYqyrZZUBAD0o/BZMSD0eORGQKdiN2X8uLDiD3NKfzheTYGbQDjuOEeBA+cH7WtavSviN32IMHhPvz8h0iPIQzCc5FhSjC3KwQqDcgKAh3yL0E9fTU+gG+P5pNiM6d/Pn/T0vNwT8g4vnJEPgYwGPqEMIh6I91WtQGYNudxsNmISwbYVKgcyI1Z/9rihITEHUmTMovKKX05Py00b/jgHsOWM1hyoExiBKLKQgiIrFIZhyIeV3G6zFudnmYyBbFaoV+Fh9H76PungPk5qEvUwH5lR9uTM4vNK/Ryewypo9P4DgXj3l4qywAGRSATB4wXDlYvgGVG8wrvUCBwnCU+oHDtXhQV2m81CLsATeAFKL8DxqP3x1/Z6P2hlif1TLAbbVcWTHp5lshpheVjhPNAfureiiCTEe1Q/BA8S4odWbrGkjC3ITjUbkQjCT3InxAs/WdRy7/I279/bhMaEEtOM9PLH52ROsgn/ufCfkwc8wA8TuQqfUJ1AkQ2gkg+nQyjH8iJ/jE1VMffBNekIJr0+ngcgJQkyBk/hEskPLve83tLzm72+Hd04N5GHmmcqfmhqwXeKYVSiLcOTfDgdQjmSQwDMRM6yAM9E6sJvdAXl9VDIC/Pt2MCQPujrj8/n73W7u7t7HZ3Oto6u5q8aa+/eXP291Xtv2VB//9amx6paluxue36v49U654oW95Yuf7tXuKEzUcyq/bpx42+aIvQOO/zR70gO+EY5IbMV2YDXMlsln3i5qrIiTCW03QlfyLeY/WF+v8/p6mlq7qje21hT21i3r3VfU1tLW2d7R5ej09XV1e109Tq2dbR90dy0or5h+d7613bvfWFn9WNbdty2duulq7Zc/Nnun69re3Gve1MnfNLxSDstZ+LiWapKK1OhVp94Zd/FiButOcgnWYIFDWSD4APaBZ8YOa5GCvLsKSZar0nrsdj1er0dDmf9vpbqvU0NTe1dzm6/zx9FvNzldW3trH9p145frNs8/9/7flXp/KDJ79CnophmZVQ8PNuQGuiLWOKViEkaux6VKjb6HvNIkKKekPYwiWyTALlBVYoKcygzwqxHYdfn9bU5uvbWNe2pa25t6+xxexBRFHpwlox9P+r1t37WWP3k1i2XfLbnno3OFU3+Lh8lXAwP07T0iofnGNOx7hbzS7Avwu3q5b92PVjrcXhAWSavD4O9Ei6RvERK8uFUL7lBUQoLsnHPPRZ/fH4/sqGmrqmtvcvj9cXDz1C8gMrxVWv1Y1u3XvpZ+wt7YywkxgmWcsoPuu/fDwEZRchuv3fjJ0cVh3KOOPEkKRPGwcMn0ITJ8/PsJpQOzJY8Sn+wgNhT29ThcEmfE+Y/8/jrXtm5beEXjldquSv6KmIcn1bxm9lqOuUHkE+Y/7AFxAb2u7i3gv4Q1yOc0R9nNCtzRj0EClEC5IX52WYz3SaFRfgKGpFdZ3dPTW1TW4cTgPKh8B/e+no8e1+oqvrp6t5V0e+dGErTKhbPYgaFJxZ/+M8H4IbK0eeH7BUFe+fkWeLkBblZKSnG6Oz6vP76xtbGpnavz6eILFcS7r8SZtfd6t7xwPp9D2zxt3uAeBSHqcJaftt0JRAF4ywwSoOSxPUL1hx+BbFxJqjkhTdc8nGXY6crLdUkrEds1+Xq2VPX1NPj5kPnv/BcYtXnf8tnjdt+8kX3x82oZFHkR+oJ2YUXjROa446/sNLff4Enw9UKXWFjBUth4DYt54nkLWlmW4aFRW7X7+fNrY6GpnZOmZ1QnzXi43N6dj6yqfm/t3MPTdORpkjWZaVZc3M02opT39G1tfQAFKsSUFgCTQBvNKq5ObYobPn9/n1NrZ1drijOTUBc8CqEYdPHdXtvX887I94RUVSl8I6p5rxUaEuwz7Ao/VeR0RyjT4y/BPN5Y+yhnUHtPvh8/vp9rT09NKMjhgT7rN3PkG+OLe1VN37pq4v4s0WK1VB2z8yQHhEpdVUUPkR3LlUOJAYOhSmCkh4FPLkAVzjxDFRnOZYaKXR5As2Kdrten69uX6vb48E54izanAGDQ4HPcfAToxbKccSi393QU/WzL321EeeHsdwy9qJyYV1n/LXEpRKksAv7DKmAR5AqQhofOa5NgjfVwixKWwe36/Z4a+ubPV4q0VjDwz+iB2+PBjiojdQs6RC193R6qhat8TX1wqWIjsxLSiy5lr4oEui/rByAjXIC2USmqWb0SSgSjvHdXxKLHEsNJIXQQAS8sBvg6Um4Ey7Hjvi+xjZ/8M6IaC8a8f3ocJZ72ty7bvsq0ktcJVUde8vUIYlLVI4QvlSkOdUSSOAOKDoKVFe5zWY1GgzCCrQj5xh4GAFFNgQo20+OnMBmBvIDYmQw2tBMLD2UFG9Aha5+woq0RVQn/b0N3dW/+NrvpOIHlRoP0+zMvFOL4+EPOXBw3ETlAL7oloHIxkFuMKr2TGtfnBrscj9tc3k8XjpLQ3vqS3guYqYU0z0uqVnSyP1x7emqfWAj93PqGM2PnKvKTbgtl9i4VHIPceKJ6zx3QCX1E564AIKT/tzsTEWh7oI49C5CDvED5Y3N7W7cVsUbvE/PIO3RsN+7g+tPfHvHupaWp6vIruaHkmks/vGkBMelBlY6Avd482azMS1VfCedRjT1NM0Og/IdnU6nixb58fYtwfob3qx2rmjUnBvU0HJqbqo9LZF+4t4KDHMMZvQRjTAWR95us5IVMsOJHMoWCkZrmyMxvmnxR982ux/dENHmh5JqKLi4TF8fBscW91bCRrCsH/GhJhOVDcpEbfppG7SRvjoQqC7aztKuf+hb+vw1D63nkXx3xnJ6vgk39DHCEoIGVQ6gTxnEaTTHj8/KsCDrtetvbunARYr29piPI9I/HNq7tnd0vF6DNNV4YM+06ILyhGFCaw5kBuzBP8xnAR5LRlHz9ZIbVDXdSvMl6TcrSlkaKzKz1GDdCtkK2u3pdWOpET9/9Iordj17n6v0VrsAvsaDiofJELvdPmxRhwbgL/Wjcoi7srIFC/JURYI8zoxZnplBmWE8Osv8i3LrEzPS7pxg+c/J1senp95azsalKgP0Nzd3kPcD5Eqc/RwS/bVPbNaYGWim5pizj8pLjJ8Yu+JePqNNBC4/wxEtLzw+sJ70dIv5kuKUq0qN5ViTstCfYXK65a6JposL+s5l/g5Hl9vrJUnc/ME6S+qfVe6Z/82eG+Y7H77K8eKd7cvubP+vn3ReP7/r/G/2zCinOzjxwyTkQ9fG1u7VLSFMDsnYTioMnUtRsANjHnsblcnPUogRGSc+xWxKu7rMdFIOO8if6bRc9SibiJNzzto7uiQfJ38qijzXnedEHuxc1vyPR9ueuc1x3+XOn3y3+8yj3Th+cnY3XkL4yaNtVUubXryr45pznROKPKhkcfIHMdc9XXkQbA4gNh2VlWZNias/En/aIaV1AKfVKK3RMOvrzeccU2A6MusAUYaJzJeV8AwDfHJ0is+B6u2DjHHsGN+SGztWPdn6wEIn8iArA6MrzIkBLBqg2a+ucOKUJTc5SnK9Ug/81Ber7t2drk8aBtg/sEBJM2SfQLVWXx+Qo/3iUmGfC4jwXpz4zB+Pg+bBD9WsGmdmwIcOB5KD2oLHk16+5WX5Hrqq88slrQtO03PMoQAAEABJREFU7lWx0ILqSA6csuDbvaufal18ZWeOza+vbzLGuj9t0+5R+rcL4uFDP51IDqQGHYqCvCEGM4yi6Manj80wlFi0hK3OyOxy9vh8PjiAQ1F082F2hWfl420/PafHbNLiyEHb4HQo+eyJ1rkTvPBQHoqij5+99a7ulU0Htb3/G6bZNmteunQAVFH08UFR9tOD5IBZ5ARKFFG8wCEzCFbDeLChNtQy2OYQ8sxjcqmFhoeaacScIhpGoP+Q7c8+pmf5Q+05maRTNI6VjLHxvy5uP2WeWxd8hDfkG/Bs/bBWvNREMo/qAxbninMCegRPJEY5rTkYo4UGw58scH1UB7l1zkHXoTAYfvha3b24wUbWdbCLRGZMueos1/O3d1pSmL5/UPjy3Y6rz+kRVpAk1CthfJT+t62q97ci5zQ5a5llD7MofYjS7sH0qEgMeo/KCSeeCYoeCkkkH5UcWyXmWTZNsTLW2+Dcz5MY7Eo9R09xP3il+BCyRg8iaWYwMFzUHDONvoUbC250roxU0C7Ny1LzlExFhcd69pfELUSxz9GnPVCFhJfEB/ODeHKDWhKvWW6bPQa3i3CqlqNjXTOQikj/IO3LC73L7uw0GbVYjrINlC+9o7MoV3wjFzr0wK39X3XQpOUwFKSm5YtNIz3sksUBesTCHVK8yQNXs2CRO0gA0Bj59Ola5xTu5x2rG2FRF7sZqf6X7+nE4oD8j+cDJl66szPNjE0HTnZixtCxqYX3YElOyg75sM3LBWLULGa7B9SjIixojxNNKcOKGuoPfXgqO/29uATA7EUox+jPHT90TSiO5qtEh3Z0QItZFb5F36ebIzH6DMWkgTP3pg7wWo60mdloRmdhyQHk9KaicjBRM+JATaWaLmIRoeurZgVPevhQYPdfdkbEH/Im49E+Fn7HnWmlb+qid2KPwrW2WaMj5nJMK/HqO8Qi1hx45mK86k0NpfBeU6SO1Q202tDDE2xFpOl9eTJ4DLZ0fs25vXr537lZ65f0DXmpcEwvuwP1qNj2gBQUsw5ogMcIpssiDknUcktJumIUAwkRDHpwjx9zLdmK2W6GxY9xPKi1uLx59Tm9SBHkNqIIYMgJvQAfSVzOKq3JoViMJnsKLOpid6AeqhyQIga58g/wsBaMLWp52nitF7G+xh5pBf0GTwI+BLMTEu3y047wiE7CGQk9YPSUubRFAW9j8R/nep0efwep0hKAtYTuOaBl7HahoZ8eFUMb0iDFxgQP8igZIT4aeWqh1gWHr7Y7zAdpV9KI7Z51jFZYAYS+x9nHegZEEbH/UoO3TuvvoqYUW/Xqr4F66GqFpAxDl3EW9tkOJjIjBrkhw8y0/blr5T166UP0do1G36lH0iWPNrM6tzrlCK/ZyHnMuGH159lDlz9a/MO0gvaiB6PHjR+k37HH1vdLMfCGB2Iji2E8C+O1tjeka73N5WnqiUK/RISxPn9OnOXN1FqtmO5/Nis7YZaHhfnDMDsz2WeR4elt68G5Wg7VSss6oMf0sNtPD91bIZQ5xcC4GLsBniQ8wEcjV9O1bk/6HPIzV2QR00nU/sws17p9xOLzNwsOCMRiwQ3n+l1a658q/icoIBYLbgfrdxXdzjkTlA+gMclVzZXD3yWuA8UKVPgQpd18O2dD+pcHBygKJqLgA6hWuV/8+gjT8Ed3J8iitMUGWIxJTpVDFCSuKGQE2ikHAzzKTPRyVDym7c/b4dHFbl5WgnZFDxZWXhYhFjuevm6tJRCVQ6/+GqhHpTipdOAtLnhBhAQivECVA0XlAQ3y1DLIQ4yGJMETXoTkCn3qD4JDH97O3ij0Q2/QFlkHn2+HbCiPQOkS6MEfcoVcAzCBJ0i0yH0uD1pqOSg5sLIRFmEGp2jRH2xDXgV5nAoFJMETXkCO5MBrUTMgkF3UR2OSY2uLVGp4cC5HPDxBa9CY7ELFkB6x+88Z7TBoDwIW0ZgzFiNu/fUgOYResaQBhyzcj8Yg13530ZCKpWvIM9jnNMv05aiQgEAyqD8NbfQ2NRyiR0NgbzNK/4XXHJR+BB1PGg5/t1y60lnUdwRAkKfTg3xUctohFUpICz9AdYpe7u/VPHFaxEWvsB6LDw1DnRyN7frgaUjXukXEkRwx43YwzEX9gnZkFucgNN/gSQ9e+7RitNKvfVO1iM1u41AnR80+rOQxgHmMsWhfy9PqRKf+Gugz7ZBCSrmDCUvUbb14f4+seFSYBn+oqQZdfFi/EzgNbiq+727YRTtyscdisGCe1eQqKode/TVQT6ByAFS8B4rKAaoL72vTepvDlJemi91/rTN0ODVhGo9GDhdbtVkfPA35aRo99Dm9evXXQD2BORKX5/I9+KQX31un9X+8Mpdm6GLX7WErvpRLbOhL9PHRatXrpTttMBwjhuYirZ+D8Tp6Y7Q1SL+rmCS5mOnJBmYW/fjePZqTY5xVLx/e/cyAvhmSY/kqgz4YqsxQpPUWUXe1g3qX8Xj0I1WOPr3IjFB+xMy79mj9LKShJF2lrVpOccZmd8UaA+cDciP+AhStD79QY/cffWEuTldIkyanXTvbAuOKc5yrL09FGBrhCKiCjV9O0IKXEkmjk/e2dHNtN5Bwg8BSTt+0jt0u1hz3/ckAtxN8LF5m6OwOzilBDKPDLX281o1ef4fbjc1lujzar9eiswvE+uGP5OAKxIxR3jH6PAdjxMNi7HL6iBfT9Jd1dCHawYfY7S55y9gQ2IyCykQcTe3sf9+i6wtd/Ldq/j6Ht84V6qPYcQNS/fxHcjCOf9At811X3luv9eLBMjcPzgUyNzYfej3Kw8uoq6AwMcfipUZ5G1UX/61zcjW67a11xq/vEAumeqbAFy7qB9eZ79nRDt1ajpQZdtgWnuCZUjUW/vkP1JXrSYEW0zG2+XSD8qf3xRpBDwyx5WOsoGs3LV51b2mlIPWwe0A9KrqCsk+sQ4nnlCDIGuIxgmOTO76o1xIk2igpBtu8fL3s+v1s4cOmGq2/hgL7UR57GtmPHzQCsoDnEr0YcLMfW6wo1FNaHHJ8Lb7PEeqjGOwe0H9UDk5+UFRkBDlB+1HwDxK8ASp5OMy5oog2muWOLc28S+vd55yTxylKZPoV5aDtm9rYjx40erRu0iKkiA8o/+H9xmaHwDAqfBSlv/9Z3yrR6Ie/pbdrd5u+/aUo+/mjkis8mB94EWADTxAgVwQVZL+Wss1gcr/P796kdWaxfquIGYExzSlSqaCCRGiXxgFj67Yrv3wmjlcui5YY1leJzICPEoyo/AwizOmq7bgCKNNy9K5voTD1sEvmBurhHMkBsbgjEGqC6hTgdZC71mn9hW/FYsz9TjlSg+GKus8HJiSSRuzPU2+p591hbHXgdD0PKDzndsNz79Gul9ALDPEcohH7STM7Y7mnlilm9AhUHfpwrm0KQwbtYT1KuwfTI13hcsDCQr92scu1Lztg3X72eFD4ELvdkJ5P1ion3WDctkcI9CDb97Jv3WD81zpApzNu9tNl+Jq8dHwufwYIOYH2AaojbugF2iEl3aIeUpmCTFe+o6rFV6f1Wxgpk+2WafSrDfp6Ut3ATrzeeN9zaqcLsUZ/4PQHnlePv86wp7H/fheU8thwM+dazLhkgyINh3d7h7OxK0aLsDO4BlUsQTgosgIUrUExC4IGeEbvBngexmuTQ23XhxH8vPfYn84N2NKmX6Of3b3ssVfVOQsNS/+m+P1ynAEcrYfXy55Zrsy5wvDIn9VeN63aNNoNxKIBt6IfTlcUMfI1ONX18R7O/WjOhWYd+6tPJ+NUOeRruCQtgWINDKqXvOWDKq65P1Jn5WTOy4P1ePjT4lCuf0w99mrDw8uUdTtg4dDH+ir+Xy8qR/2HeuuThuZ2FsCE0iMwTqAC3sYoN2WnZZxZBlVaDu71N/1tJ1rGbhcaBtGjIlfRIq60c5/D83UznNB4FP10blz9qazBFqp64vWGqZeqtz2lPPG68vwH7K1/shVr2N/XsDf/yfASQrw15VL1xOuMi5equ+poHomfVyVXzNa+FHWvae5ucca716CfPglGMaOGYwKIG3V8WK0xM9AMKw/b0YUJ8Kqumf3xHfXup5Wbfmu4bLF64V2G8+9SFy423Phb9Z6n1T+8o+xrVnjcMAlptuRnpJ+ttWwAH8cHu0PnxhUlLLlZyBIMx4lv/HuV36H1g2FwY+zPjmZizyNO/khMYSgK/bqfW/rzo+GJxsPf1NO4cpfuPhwQB9rDIUtY18A7QVFPIKE1DmqJkMTOe9xe53u7YUHjYSi0lFw1J3a78YhFX535p1ekHEU3HTUi43h9u89Dv1+oex8NjEtlYm2VAFq7bIPGj3dImLIunmSpyILHCfBtqKyYbKl5N86T8WqhqL51b29NmLeiciAJOcN6m0Zq3Hh3V0/nGxH8f5mKQS275wThVdx9E1bo6gNTbCL58bcdq6aL7+xoSQ3GnG/v9HT3Cg8TgYkKrygTxQwSb77+zxv8nRGsPEzjM8ddc2S8vRoq/cXnTk09vgjWNR6821v32iY0Tlh/UXKgWCA3YDV4cMnoLu9B8Xhd2/aC9IAx24LJY04sla9090eqDcWeSP1ZcwtzbpoTdEDTs/P93T0d9HNQCfOTkgMrVeGdzIk+Gg/53qVr/a2R/Uho4Z3HWcvEJ0xR9MnRPg9lv8bDT6lZUt31W0psJQ+eoBgJfApIwwOrjZo/rY2TP8J+H6qheGmHlN7jeI+WpiFe1i6sQhjTU+71+Zqf/IpF8qemGcf/+mSTNYVOSpSfIVu645BakFnx2KmqVeu3YckTxpp/v87TjrJBe3EkSQgOKtUoWMITKMyCCh6EMgNPkGiSI605EonOGrR9/YodvZ/uQxPthyHfMumxU41pJi36ZRs4Tp7gSW//Y9GfUpA+4cnT1VytX2iTEHm2tNX/dUssduW5pA1oCExADokP7ZAy8X8AMtGcBXmOGh7k0e36ymse/czf6SFfNT+Mk+2TfnuGQeZHmG9x9ZOhaIbZihGHlIKMib/7jiHCzOBuX82DK1mwLxIZb6ByiMTg1FOcSz6c6i53NXa2/nE9qY3kYZpin/I/Z5hlQU6InxhbeuGQlpceRWYAno6Xt3bVtPXzRHqFd+MqD6w5KB8xLjjlR2L4vW9udK+P4G4cAcEY6sfEp860FGbiZWL8lGuOGG1lTsmd+PuzIq0ZiNG7p7P62a908QHaItWjYkcF51AmMp5gvurej/2af3ATscnDWJZZ8YezsucUDYnPUWBVeOakst+doebQj9jLEDRSTCg77/qY+YOf26DTEtpHVDlkTsA0RY5ZVtYPHvAjfnJ3i2vP3Z9o/40XeCIP1WYe++jJY8+bjpcJ9jkyrBQ+8bbj8+84TjGpcDXSo27xp65drThrqGJUMf7ItphTEs+3r69veXwN4o/0wCZBzq1HTl58Wmq2ZQj9HwQxS7l9xnPnW8+tiDQ02b7j1a1NK6oG0Z+AqOlqhTxgok6AIr+nOdIAAAkFSURBVEtAUT9AE8LXvr2p6+0dEpFIKbafJy2dX3TOFKwJaEwnyufBbamphnG3HDfhmXOM5Yf8fyMOHHHv1427nvhsaPsFMVK5I2SRBzywGiWfEstXPboyisWpxFXNNOctOnbak99NC65SE+8/PAlhmP3NcdNfuTjr/Mnaf4YVp4cfvgbXtts/hCSkc6h4VV4LyRo1VDz3+bcv+sBT2QYUojvMs3MnLD1v4u0nWoptQxVLakH65EfOKH34ZEN2xGvPUNS+lu7K65f7XZ6h6otwuyoTMwhRVIuh4z1Od+X178aSH6rZYD27YuKL8yf96lTrhByKiHGi8Y8rY3rexPtOmfTSBWnHRHCXNZQQIQaZse3a5e59nchv8jxR/h/MFlUOcg4winI8hLy327PthuWeTS3kQ7QPxaBaTiqtePacac/ML/7RXOMYK+ZOjAbSp3uMJrXgnGnTnj2/4vfftZxcqpgMZCXaBzJj+7XLe+sclBJD3RfSB5ViwdgKrjkkjpS5eCPhco+rd+vNy90bI94cg7Phh6Io5knZuf8xd8abC6Y+d37xwnkp42htqFdc1mJb+c3Hz3rzkoJFx5on2cNNR8f7Wnoqr/5rT23H0OLfDx+RHMhTxsOiCvJDIfd1e7bc9K57fVOYPzGx5gn23CvnTl124YzXFpT//ISc48alFqZjLIQpPXS8RqNqn1lU8oM5k+4/beafL57w8oWZF01WbZHdWQ2zuB/rrmzdcsUb7vrQ7+sd2p9I/Y+uvUgOUSGC50vPBB0iOe/1br72na736Hs7+6EY2wtjoTVz/qSS35w65bUFs/5++fQXLpz08BllNxxXuvCI4gUzC747dcy3K7KPLc07bWLhhTNKrzhi/E3fmHjvKVP++6wZf7xg2oc/GrfkzJzrjsD0YSjR+uMqWvzterdq85VveFtwO15gHhilgh8i/GX1Qj7QDinFQH7s91mBsAozFHLOdyz+uOmRz7nXT+7p/cDq1VSeZTl+bNaCadlXzsm94eiC278x9v6TSh85rejeE/N/dkz2FXNsF0+1nlaWekyhcYod7fV2gXG3r3Hxp9sf+pg0Dz/8GVNUBXMHPANltA9GWTNs+Nq3NlRf/14U91/YsP/zNbp2Xf1u3XubhzP+KlUI+VkB1BHKkkCdGCby9o37tlz+pnsb3WIY9j2u1cHuj2u2Xv6Xjkr65ZJhgjM7UA6ookzw4Uw9zV2brnyj9dn1XPP/0aG1lxLezt/c3XDnPyrv/puno2c4Yy59o3srgIgzWgENW6r4efUzq6ouf8ut+XeCENSwOrjf71q+c9uP/lL/yfZhizMQC/eNKgdeU6Ywqh/Dme+sadl87VsNi1f627X+t6uIdjgcvtrOups/rFz8UY/DhdkbaA9nnEO+0ZqDfMVqA15zkR9cVBE+TPn65Zs3f+9lx9IN/q4Ivh81VCni2+dse3z1xktebfyy+vDCGYipWC1jTXR4Ua+zt2rJp9sXvOJYtnHYpoi3vqvtt6u3/OCV6le+8nu8iUAY4xl3x/SjonLoqjFhKLjanDuX/HvrRS91DLMU8dV2tT66Cmmx+9U1XrfnsBt7oR6kHVJ4jxoSouHVb/jLex09O59aufG8pQ2//nfv2gas++DzkBzc6en+aHfdoo82LHip+vW1SAu4AVQPLzylz5IiOWhtgfUGYpA0tB4JSYa/3Nftrn9rw+Zr39h6wZ/bnv3aW6P3L48CrYMc3O3r/byu6cF/bTz3hcpfftCwcjvzY1e3D9XDEU/Z40gOBu8R+MigPY2O3U+v2vD9F3dc+lrLU1/0fF7rd0X27SlAoeXw7XO63t/RcP8nlect2/yzt/cu3+jtdo8MDENRhH2eA5Bwuk5BslDNOMz5zqqmmmVrttz8zobTnqm54d32pet7Vu7x7tb6n0cBjIGHr74L2db61JdV3391wwUvVD7wf3Xvb+7pcNE9B7TmbATgFh4LVQ56LdakCHDk8X6/v+XLml1Prdyy6N0NP3hx7TeWbLvk5b33rGh5ek3Hq5s6/1rZ9X87Xf+s7v6itnddQ8/ahu5Ve53/2N31/o6ON7e0v7i+8dFPa255v/J7L6/9xpL1F7yw5ea3q5etdlQ3YzEx8rCioJAEqAsiH0RyIOHFa8jZSOcRv3N3a9NHlTXPfr7zsU92PLRi+y8/qLx9+dab3t58zV+2XPOXrbe8s+2O97Y/8OHOX3+863cra19b27Jql2tPqyy2Ix6f8BwQyYHMgGzkUgRHoxxPyRgjQYD2OQAaVqeMBe7HJnkuEcTia3RjQjukgVHFOHY/RGYwUOKDGBHPOKRJORAYPTiIyhF+Lz84Vmj0JOXIBYyQ0YqDigUoKgcosoEqBOfgpUTSpHzU4tD3eQ5kBvIANZOW5biSEfMI+KRcYjIKcaDKQRkg6idqRpLHCEniQAhwTmsOySVpEoFwBMCrVC0xg2AewWoDNMkncQjmQKBy0JoLmQFcaILllDFJHgiMbkxohxSzrEgJ2skgXiCyn0SsSLBzTO9KPpwm20s0RhwOSA6O2QXRIRtAUTOoitCLpDyAwKjFB8mBGYZqBjIDKRGoDZDR66ScEMAVHJAhPPDgfZIRLz/w5zkIC4ECkoTGTZBPygUCRFBf6YljsqWUkbygXNCRIFcpCPQ95kuZCIJHuEk5IRCGCdUJDJTRhA8qByMUEDOjlAAvZxbAAj40PsAn5QITQBKoDcAELwDbSJWrIjYZbYBieARjDkhkm6R8tOHQd28FkVPlxBMGAu5DglIpofxIyiUCkhIqowMfFfUAMYMiKwSlbEDlAJ+Uj3Ic5A6p/AwYFhXIDMkDFlzlSz4pH6U4qNj1QucLygTlA2hSLjEZdTiIyoHrWC7jT9IkAn0I0NUKVQ6ssjjmFDmbEMUSJCkHAqMZByQHD1t7xsCz5LmEAEbZiMETycFwVULjA8+ILEmTCAQRwA4pzSaYSJDv/Sgypp9EtknKRwkOVDmQAUysSdHrNMsG+aSc0BCgjE58kBwckcs8wKyC69gQn5QTAqixKBRYrYMyPqrwQXIgJTiGB+UEsX28lEjaN4bQFEgFaVI+gvH5fwAAAP//xTPzmgAAAAZJREFUAwAqYxsqQfFTAQAAAABJRU5ErkJggg==";
const COACH_PNG = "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"; // icona per la schermata Home di iPhone

/** ⚡ la pagina resta sul dispositivo: se non è cambiata rispondo solo "è la stessa" (pochi byte invece di tutto il file). */
function page(req, html) { const tag = `W/"${PC_VER}-${new URL(req.url).pathname}"`, H = { ...PC_HEAD, "cache-control": "private, no-cache", etag: tag }; return (req.headers.get("if-none-match") || "").includes(tag) ? new Response(null, { status: 304, headers: H }) : new Response(html(), { headers: H }); }

export async function pcHandle(req, env, ctx, inner, send) {
  const url = new URL(req.url);
  const p = url.pathname;
  const ip = req.headers.get("cf-connecting-ip") || "";
  const badKey = "pcbad:" + ip + ":" + Math.floor(Date.now() / 3600000);

  if (p === "/pc/ver") return json({ v: PC_VER });
  if (p === "/pc" || p === "/pc/") return page(req, () => PC_HTML);
  // 💻 "MOOT LAB Coach": la stessa pagina, solo allenamento e salute, installabile come programma a parte
  if (p === "/pc/coach") return page(req, () => coachHtml().replace('<html lang="it">', '<html lang="it" data-app="coach">').replace("/pc/manifest.webmanifest", "/pc/coach.webmanifest").replace('href="/pc/icon.svg"', 'href="/pc/coach.svg"').replace("<title>MOOT LAB · Verona Panel</title>", "<title>MOOT LAB Coach</title>").replace('<link rel="apple-touch-icon" href="/app/icon.png">', '<link rel="apple-touch-icon" href="/pc/coach.png">').replace('content="MOOT Panel"', 'content="MOOT Coach"'));
  if (p === "/pc/oggi") return page(req, () => coachHtml().replace('<html lang="it">', '<html lang="it" data-app="coach" data-shell="oggi">').replace("/pc/manifest.webmanifest", "/pc/oggi.webmanifest").replace('href="/pc/icon.svg"', 'href="/pc/oggi.svg"').replace("<title>MOOT LAB · Verona Panel</title>", "<title>MOOT LAB Oggi</title>").replace('<link rel="apple-touch-icon" href="/app/icon.png">', '<link rel="apple-touch-icon" href="/pc/oggi.png">').replace('content="MOOT Panel"', 'content="MOOT Oggi"'));
  if (p === "/pc/oggi.webmanifest") return new Response(JSON.stringify({ id: "/pc/oggi", name: "MOOT LAB Oggi", short_name: "MOOT Oggi", description: "Come sto, cosa faccio, prossime gare", lang: "it", start_url: "/pc/oggi", scope: "/pc/oggi", display: "standalone", background_color: "#0a1020", theme_color: "#0a1020", icons: [{ src: "/pc/oggi.svg", sizes: "any", type: "image/svg+xml", purpose: "any" }, { src: "/pc/oggi.png", sizes: "180x180", type: "image/png" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/oggi.png") return new Response(Uint8Array.from(atob(OGGI_PNG), (c) => c.charCodeAt(0)), { headers: { "content-type": "image/png", "cache-control": "public, max-age=604800" } });
  if (p === "/pc/oggi.svg") return new Response(OGGI_SVG, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });
  if (p === "/pc/giulia") return page(req, () => PC_HTML.replace('<html lang="it">', '<html lang="it" data-app="giulia">').replace("/pc/manifest.webmanifest", "/pc/giulia.webmanifest").replace('href="/pc/icon.svg"', 'href="/pc/giulia.svg"').replace("<title>MOOT LAB · Verona Panel</title>", "<title>Giulia · benessere</title>").replace('content="MOOT Panel"', 'content="Giulia"'));
  if (p === "/pc/giulia.webmanifest") return new Response(JSON.stringify({ id: "/pc/giulia", name: "Giulia · benessere", short_name: "Giulia", lang: "it", start_url: "/pc/giulia", scope: "/pc/giulia", display: "standalone", background_color: "#14183a", theme_color: "#14183a", icons: [{ src: "/pc/giulia.svg", sizes: "any", type: "image/svg+xml", purpose: "any" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/giulia.svg") return new Response(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs><linearGradient id="a" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#b0559f"/><stop offset="1" stop-color="#2a2466"/></linearGradient></defs><rect width="512" height="512" rx="110" fill="url(#a)"/><path d="M256 400C120 310 96 236 122 184c26-50 98-54 134 8 36-62 108-58 134-8 26 52 2 126-134 216z" fill="none" stroke="#fff" stroke-width="22" stroke-linejoin="round"/><path d="M130 268h70l26-54 44 98 28-44h84" fill="none" stroke="#ffd6e8" stroke-width="18" stroke-linecap="round" stroke-linejoin="round"/></svg>`, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });
  if (p === "/pc/coach.png") return new Response(Uint8Array.from(atob(COACH_PNG), (c) => c.charCodeAt(0)), { headers: { "content-type": "image/png", "cache-control": "public, max-age=604800" } });
  if (p === "/pc/coach.webmanifest") return new Response(JSON.stringify({ id: "/pc/coach", name: "MOOT LAB Coach", short_name: "MOOT Coach", description: "Allenamento, salute e gare in un posto solo", lang: "it", start_url: "/pc/coach", scope: "/pc/coach", display: "standalone", background_color: "#0a1020", theme_color: "#0a1020", icons: [{ src: "/pc/coach.svg", sizes: "any", type: "image/svg+xml", purpose: "any" }, { src: "/pc/coach.png", sizes: "180x180", type: "image/png" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/coach.svg") return new Response(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512"><defs><linearGradient id="a" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2447b8"/><stop offset="1" stop-color="#0a1020"/></linearGradient></defs><rect width="512" height="512" rx="110" fill="url(#a)"/><path d="M40 420 180 250l60 60L350 130l122 290z" fill="#0d1730"/><path d="m350 130-34 56 26 16 20-14 22 22z" fill="#fff"/><path d="M80 404 190 300l60 44 100-206" fill="none" stroke="#ffd43b" stroke-width="20" stroke-linecap="round" stroke-linejoin="round"/><path d="M350 138V62l62 24-62 24" fill="#ffd43b" stroke="#ffd43b" stroke-width="8" stroke-linejoin="round"/></svg>`, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });
  if (p === "/pc/manifest.webmanifest") return new Response(JSON.stringify({ name: "MOOT LAB · Verona Panel", short_name: "MOOT Panel", start_url: "/pc", display: "standalone", background_color: "#0a1020", theme_color: "#0a1020", icons: [{ src: "/pc/icon.svg", sizes: "any", type: "image/svg+xml" }] }), { headers: { "content-type": "application/manifest+json" } });
  if (p === "/pc/icon.svg") return new Response(`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="14" fill="#0a1020"/><path d="M14 46V18l18 16 18-16v28" fill="none" stroke="#7cc4ff" stroke-width="6" stroke-linejoin="round" stroke-linecap="round"/></svg>`, { headers: { "content-type": "image/svg+xml", "cache-control": "max-age=86400" } });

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
  if (p === "/pc/api/voice.mp3" && req.method === "GET") return voiceAudio(env, req, url.searchParams.get("v")); // il lettore audio non manda x-pc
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
  if (p === "/pc/api/body" && req.method === "POST") return json(await bodyEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/body") return json(await bodyApi(env, await coachApi(env)));
  if (p === "/pc/api/lab" && req.method === "POST") return json(await labEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/lab") return json(await labApi(env));
  if (p === "/pc/api/gym" && req.method === "POST") return json(await gymDone(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/gym") return json(await gymApi(env));
  if (p === "/pc/api/shoes" && req.method === "POST") return json(await shoeEdit(env, await req.json().catch(() => ({}))));
  if (p === "/pc/api/shoes") return json(await shoesApi(env));
  if (p === "/pc/api/daily") return json(req.method === "POST" ? await stopSave(env, await req.json().catch(() => ({}))) : await dailyApi(env));
  if (p === "/pc/api/segnale") return json(req.method === "POST" ? await feelSave(env, (await req.json().catch(() => ({}))).v) : (await signalApi(env)) || {});
  if (p === "/pc/api/pollini") return json(await pollenApi(env));
  if (p === "/pc/api/quadro") return json(await quadroApi(env));
  if (p === "/pc/api/garaday") return json(await raceDayApi(env, url.searchParams.get("id")));
  if (p === "/pc/api/eventi") return json(req.method === "POST" ? await eventJoin(env, await req.json().catch(() => ({}))) : await eventsApi(env));
  if (p === "/pc/api/redazione") return json(req.method === "POST" ? await deskDone(env, await req.json().catch(() => ({}))) : await deskApi(env));
  if (p === "/pc/api/sim") return json(await simApi(env, url.searchParams));
  if (p === "/pc/api/archive") return json(req.method === "POST" ? await archiveDone(env) : await archiveApi(env));
  if (p === "/pc/api/voice") return json(await voiceApi(env));
  if (p === "/pc/api/progress") return json(await progress(env));
  if (p === "/pc/api/season") return json(await seasonApi(env));
  if (p === "/pc/api/compare") return json(await compareApi(env, url.searchParams.get("ids")));
  if (p === "/pc/api/corse.csv") return new Response(await labCsv(env), { headers: { "content-type": "text/csv; charset=utf-8", "content-disposition": 'attachment; filename="corse-moot-lab.csv"', "cache-control": "no-store" } });
  if (p === "/pc/api/routes" && req.method === "POST") { if (+(req.headers.get("content-length") || 0) > 400000) return json({ ok: false, msg: "File troppo grande" }, 413); return json(await routesEdit(env, await req.json().catch(() => ({})))); }
  if (p === "/pc/api/routes") return json(await routesApi(env, url.searchParams.get("id")));
  if (p === "/pc/api/metrics") return json(await metricsApi(env));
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
  if (p === "/pc/api/gara") { const id = url.searchParams.get("id") || "", z = await raceDetail(env, id); return json(z.error ? z : { ...z, talk: await debriefOf(env, id).catch(() => ({})) }); }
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

/** Dal cron: tengo pronti Hellas e albo, così il pannello si apre subito. */
export async function pcWarm(env) {
  await hellas(env).catch((e) => console.log("pc hellas", e));
  await alboApi(env, false).catch((e) => console.log("pc albo", e));
}
