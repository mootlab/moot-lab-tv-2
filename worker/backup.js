// 💾 Backup di tutti i miei dati: lo stesso contenuto per il backup manuale dal PC (cifrato col PIN nel browser)
// e per la copia automatica settimanale (GitHub, cifrata con la chiave del backend).
// Dentro: tutto quello che ho inserito o che non si può riscaricare. Fuori: cache rigenerabili e segreti.

// cose che si rigenerano da sole o che non devono MAI finire in un file (token, chiavi)
const DENY = new Set(["state", "epg_ext", "sports_ext", "esports_ext", "prices_ext", "fun_ext", "wp_ext", "seriec_ext", "cyber_ext", "topsites_ext", "speed_ext", "apkver_ext", "backup_ext", "utmbme_ext",
  "aovr", "aovr_seen", "cyber_seen", "cyber_pending", "down", "dlNotified", "status_check_at", "status_stale", "guard_hist", "guard_state", "gh_runs", "ig_watch_state", "tv_watch_sent", "rem_morn",
  "alerts_seeded", "pharm_cache", "steam_cache", "cs_servers", "markets", "osm_speedcams", "world_atlas", "vapid", "tg_hook", "tg_cmds", "tg_user", "pc_hellas_err", "recupero_src", "extmeta",
  "backup_safety", "backup_manual", "tg_gcode", "gaming", "fedi", "voice_mp3_sara", "voice_mp3_nicola", "voice_meta", "utmbme_ext", "news_watch", "traffic", "train_week_sent", "learn", "sim_cal", "sc_pages", "arpav_pollini", "arpav_hist", "pollen_day", "night_ok", "pred_day", "wp_posts", "red_day", "lab", "lab_sig"]);
const DENY_RE = /^(airlog|portscan|pcsess|tmpdl|hl|gh_dispatch|gh_now|sent|bad|pcbad|actlink|race_clim|brief|waste_sent|aovr_run|scores_|siteweek|geo_|trains_|city_cache|pc_)/;

export const SECTIONS = [
  ["mezzi", "🔧", "Mezzi, garage e pieni", ["vehicles", "vehicles_fam", "veicoli", "garage", "fuel_log", "ev_cfg", "fuel_hist"]],
  ["scadenze", "⏰", "Scadenze", ["deadlines", "deadlines_fam"]],
  ["calendario", "📅", "Calendario, turni e tragitti", ["calendar", "turni_io", "commute", "torte", "ricordi", "annunci"]],
  ["casa", "🏡", "Casa, casa nuova e bollette", ["casa_nuova", "energy", "rifiuti"]],
  ["lavoro", "🪪", "Lavoro, carriera e dati base", ["my_job", "me", "salary_cfg", "contract_state", "work_study", "work_study_prog"]],
  ["sport", "🏃", "Sport, gare e allenamento", ["races", "trail_calendar", "sport_docs", "athlete", "train_cfg", "train_hist", "gear", "gear_installed"]],
  ["cibo", "🍽", "Cibo, ricette e cantina", ["pizze", "recipes", "cellar", "kitchen_prefs"]],
  ["famiglia", "👨‍👩‍👦", "Edo, scuola e giochi", ["scuola", "games", "kids_pokemon", "lego_index"]],
  ["svago", "📺", "TV, social e foto", ["tv_watch", "tv_shows", "tv_upcoming", "tv_bells", "bus_times", "ig_watch", "social", "album_index", "albumg_index", "visits_log", "manual"]],
  ["impostazioni", "⚙️", "Impostazioni e collegamenti", ["tg_chat", "tg_chat_g", "sleep_habits"]],
  ["salute", "❤️", "Salute (Cri, Giulia)", ["garmin_ext", "garmin2_ext", "garmin_hist", "garmin_acts_ext", "garmin2_acts_ext", "salute_prefs", "salute_prefs_g", "recupero", "diary_g", "health_notes", "gym_log", "pausa", "pausa_log", "coach_road", "coach_notes", "coach_reviews", "lab_runs", "garmin_life_ext", "coach_mem", "dna_hist", "fuel_run", "rpe_run", "exam_log", "coach_who", "race_reviews", "race_prep", "tests_man", "month_rep", "routes", "act_weather", "vo2_hist", "garmin_pushed", "body_marks", "body_learn", "athlete_goals", "plan", "plan_auto", "job_compare", "care_tips", "bike_routes", "site_week", "relax_log", "garmin_push", "garmin_pushed", "coach_week", "coach_study", "coach_sources"]],
];
const SEC_OF = Object.fromEntries(SECTIONS.flatMap(([id, , , keys]) => keys.map((k) => [k, id])));

export function keep(k) { return !DENY.has(k) && !DENY_RE.test(k) && !k.includes(":"); }

/** Tutti i dati da salvare: { k: valore } */
export async function collectAll(env) {
  const out = {};
  if (env.DB) {
    const r = await env.DB.prepare("SELECT k, v FROM kv WHERE exp IS NULL").all();
    for (const row of r.results || []) {
      if (!keep(row.k)) continue;
      try { out[row.k] = JSON.parse(row.v); } catch (e) { out[row.k] = row.v; }
    }
  }
  return out;
}

// quanti "elementi" ci sono dentro (per l'anteprima): liste contate per voce, oggetti per somma delle loro liste
const count = (v) => {
  if (Array.isArray(v)) return v.length;
  if (!v || typeof v !== "object") return 1;
  const arrs = Object.values(v).filter(Array.isArray);
  return arrs.length ? arrs.reduce((n, a) => n + a.length, 0) : Object.keys(v).length;
};

/** Il backup completo, diviso per sezioni (stesso formato per manuale e automatico). */
export async function backupApi(env) {
  const data = await collectAll(env);
  const sections = SECTIONS.map(([id, icon, label, keys]) => ({ id, icon, label, keys: keys.filter((k) => k in data) }));
  const other = Object.keys(data).filter((k) => !SEC_OF[k]).sort();
  if (other.length) sections.splice(sections.length - 1, 0, { id: "altro", icon: "📦", label: "Altro", keys: other });
  for (const s of sections) s.items = s.keys.reduce((n, k) => n + count(data[k]), 0);
  return { format: "mootlab-backup", v: 1, at: Date.now(), app: "MOOT LAB", sections: sections.filter((s) => s.keys.length), data };
}

// unisce senza cancellare: aggiunge quello che manca, le liste si sommano senza doppioni
function merge(cur, bak) {
  if (cur == null || cur === "" || (Array.isArray(cur) && !cur.length)) return bak;
  if (Array.isArray(cur) && Array.isArray(bak)) {
    const id = (x) => (x && typeof x === "object" ? x.id || x.k || JSON.stringify(x) : JSON.stringify(x));
    const seen = new Set(cur.map(id));
    return cur.concat(bak.filter((x) => !seen.has(id(x))));
  }
  if (cur && bak && typeof cur === "object" && typeof bak === "object" && !Array.isArray(cur) && !Array.isArray(bak)) {
    const o = { ...cur };
    for (const [k, v] of Object.entries(bak)) o[k] = k in cur ? merge(cur[k], v) : v;
    return o;
  }
  return cur;
}

/** Ripristino: prima salvo una copia di sicurezza di quello che c'è adesso, poi scrivo. */
export async function restoreApi(env, body) {
  const data = (body && body.data) || {};
  const mode = body && body.mode === "replace" ? "replace" : "merge";
  const keys = Object.keys(data).filter(keep);
  if (!keys.length) return { ok: false, msg: "Nel file non ci sono dati da ripristinare" };
  const now = await collectAll(env);
  await env.KV.put("backup_safety", JSON.stringify({ at: Date.now(), data: now }), { expirationTtl: 60 * 86400 });
  let changed = 0;
  for (const k of keys) {
    const v = mode === "replace" ? data[k] : merge(now[k], data[k]);
    const s = typeof v === "string" ? v : JSON.stringify(v);
    const before = now[k] === undefined ? undefined : typeof now[k] === "string" ? now[k] : JSON.stringify(now[k]);
    if (s !== before) { await env.KV.put(k, s); changed++; }
  }
  return { ok: true, mode, keys: keys.length, changed, msg: `${mode === "replace" ? "Sostituiti" : "Uniti"} ${keys.length} archivi (${changed} cambiati). Copia di sicurezza di prima salvata.` };
}

/** Le copie automatiche settimanali (file cifrati nella release "backup-store" su GitHub). */
export async function autoListApi(env) {
  const [info, safety] = await Promise.all([env.KV.get("backup_ext", "json"), env.KV.get("backup_safety")]);
  let assets = [];
  try {
    const r = await fetch("https://api.github.com/repos/mootlab/moot-lab-tv-2/releases/tags/backup-store", { headers: { "user-agent": "MootLab-TV", accept: "application/vnd.github+json" }, cf: { cacheTtl: 600 } });
    if (r.ok) assets = ((await r.json()).assets || []).map((a) => ({ name: a.name, size: a.size, at: a.updated_at })).sort((a, b) => b.name.localeCompare(a.name));
  } catch (e) { /* GitHub non risponde */ }
  const manual = await env.KV.get("backup_manual", "json");
  return { info, assets, manual, archive: await env.KV.get("archive_at", "json").catch(() => null), safetyAt: safety ? (JSON.parse(safety).at || null) : null };
}

const b64 = (buf) => { let s = ""; const u = new Uint8Array(buf); for (let i = 0; i < u.length; i += 0x8000) s += String.fromCharCode(...u.subarray(i, i + 0x8000)); return btoa(s); };

/** Apre una copia settimanale (chiave derivata da APP_KEY, come scripts/backup.py) e la rimette nel formato del backup. */
export async function autoFetchApi(env, name) {
  if (name === "safety") {
    const s = await env.KV.get("backup_safety", "json");
    if (!s) return { error: "Nessuna copia di sicurezza" };
    return wrap(s.data, s.at, "Copia di sicurezza prima dell'ultimo ripristino");
  }
  if (!/^backup-\d{4}-\d{2}-\d{2}\.bin$/.test(name || "")) return { error: "nome non valido" };
  const r = await fetch(`https://github.com/mootlab/moot-lab-tv-2/releases/download/backup-store/${name}`, { headers: { "user-agent": "MootLab-TV" } });
  if (!r.ok) return { error: "File non trovato su GitHub (" + r.status + ")" };
  const raw = new Uint8Array(await r.arrayBuffer());
  const kb = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(String(env.__realKey || env.APP_KEY).trim() + ":backup"));
  const key = await crypto.subtle.importKey("raw", kb, "AES-GCM", false, ["decrypt"]);
  let txt;
  try { txt = new TextDecoder().decode(await crypto.subtle.decrypt({ name: "AES-GCM", iv: raw.slice(0, 12) }, key, raw.slice(12))); } catch (e) { return { error: "Non riesco ad aprire il file (chiave diversa?)" }; }
  const j = JSON.parse(txt);
  return wrap(j.data || {}, j.at, "Copia automatica " + name.slice(7, 17).split("-").reverse().join("/"));
}

function wrap(data, at, label) {
  const sections = SECTIONS.map(([id, icon, lab, keys]) => ({ id, icon, label: lab, keys: keys.filter((k) => k in data) }));
  const other = Object.keys(data).filter((k) => !SEC_OF[k]);
  if (other.length) sections.push({ id: "altro", icon: "📦", label: "Altro", keys: other });
  for (const s of sections) s.items = s.keys.reduce((n, k) => n + count(data[k]), 0);
  return { format: "mootlab-backup", v: 1, at, app: "MOOT LAB", label, sections: sections.filter((s) => s.keys.length), data };
}

export { b64 };
