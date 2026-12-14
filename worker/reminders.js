// Promemoria Telegram: programmi TV da non perdere (es. MasterChef), eventi del calendario
// (sera prima alle 20 e mattina alle 7:30) e controllo del nome utente Instagram desiderato.
// Le preferenze stanno nel database (tv_watch, ig_watch), mai nel codice.

const h = (t) => String(t || "").replace(/[&<>]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;" }[c]));
const rome = () => new Date(new Date().toLocaleString("en-US", { timeZone: "Europe/Rome" }));
const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
const hm = (ms) => new Date(ms).toLocaleTimeString("it-IT", { timeZone: "Europe/Rome", hour: "2-digit", minute: "2-digit" });
const DAYS = ["domenica", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato"];

export async function watchTick(env, send) {
  if (new Date().getUTCMinutes() % 5) return;
  await igWatch(env, send).catch((e) => console.log("instagram", e));
}

// ---------- programmi TV ----------
// tv_watch: [{ q: "masterchef", label: "MasterChef" }]. Solo Sky Uno e solo prima serata (20:30-22:30):
// così niente repliche. Non manda messaggi a parte: la riga finisce nel buongiorno delle 7.
export async function tonightTv(env) {
  const watch = (await env.KV.get("tv_watch", "json")) || [{ q: "masterchef", label: "MasterChef" }, { q: "pechino express", label: "Pechino Express" }];
  const epg = (await env.KV.get("epg_ext", "json")) || {};
  const today = iso(rome()), out = [];
  for (const ch of epg.channels || []) {
    if (!/sky uno/i.test(ch.name || "")) continue;
    for (const p of ch.p || []) {
      const start = p[0] < 1e12 ? p[0] * 1000 : p[0];
      const d = new Date(new Date(start).toLocaleString("en-US", { timeZone: "Europe/Rome" }));
      if (iso(d) !== today) continue;
      const mins = d.getHours() * 60 + d.getMinutes();
      if (mins < 20 * 60 + 30 || mins > 22 * 60 + 30) continue;
      if (/replica|\(r\)|best of|il meglio|speciale/i.test((p[2] || "") + " " + (p[4] || ""))) continue; // solo puntate nuove
      const w = watch.find((x) => new RegExp(x.q, "i").test(p[2] || ""));
      if (w && !out.some((o) => o.label === w.label)) out.push({ label: w.label, time: hm(start), ch: ch.name });
    }
  }
  return out;
}

// ---------- nome utente Instagram ----------
// ig_watch: { user: "moot" }. Instagram non dice pubblicamente se un nome è "libero":
// guardo se il profilo esiste/è attivo e avviso a ogni cambio di stato.
async function igWatch(env, send) {
  const cfg = (await env.KV.get("ig_watch", "json")) || { user: "moot" };
  if (!cfg.user) return;
  const last = (await env.KV.get("ig_watch_state", "json")) || {};
  if (Date.now() - (last.at || 0) < 3 * 3600000) return;
  let state = "?";
  try {
    const r = await fetch(`https://www.instagram.com/api/v1/users/web_profile_info/?username=${encodeURIComponent(cfg.user)}`, {
      headers: { "x-ig-app-id": "936619743392459", "user-agent": "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Version/17.0 Mobile/15E148 Safari/604.1", accept: "application/json" },
      redirect: "manual",
    });
    if (r.status === 404) state = "assente";
    else if (r.status === 200) { const j = await r.json().catch(() => null); state = j && j.data && j.data.user ? "attivo" : "assente"; }
    else state = "?"; // bloccato o login richiesto: non so dire
  } catch { state = "?"; }
  const out = { at: Date.now(), state: state === "?" ? last.state || "?" : state, checked: state };
  await env.KV.put("ig_watch_state", JSON.stringify(out));
  if (state === "?" || !last.state || last.state === state) return;
  const u = "@" + cfg.user;
  await send(env, state === "assente"
    ? `📸 <b>${h(u)} su Instagram non risulta più attivo</b>\n🟢 Prova subito: app Instagram → Modifica profilo → Nome utente → <b>${h(cfg.user)}</b>. Se lo accetta è tuo.`
    : `📸 <b>${h(u)} su Instagram è di nuovo attivo</b>\n🔴 Per ora non è libero, continuo a controllare.`);
}

export async function igStatus(env) {
  const cfg = (await env.KV.get("ig_watch", "json")) || { user: "moot" };
  return { user: cfg.user, ...((await env.KV.get("ig_watch_state", "json")) || {}) };
}
