// 📅 La sera prima (alle 20): cosa c'è domani in calendario, per Cri (Giulia lo vede già nel suo buongiorno).
const h = (s) => String(s || "").replace(/&/g, "&amp;").replace(/</g, "&lt;");
export async function eveningEvents(env, send) {
  const p = new Date().toLocaleString("sv-SE", { timeZone: "Europe/Rome" });
  const today = p.slice(0, 10), hh = +p.slice(11, 13);
  if (hh !== 20) return;
  const k = "eve_sent_" + today;
  if (await env.KV.get(k)) return;
  const tom = new Date(Date.parse(today + "T12:00:00Z") + 864e5).toISOString().slice(0, 10);
  const cal = (await env.KV.get("calendar", "json")) || {};
  const ev = (cal.events || []).filter((e) => e.tg !== false && e.date === tom).map((e) => "• " + h(e.title));
  const bd = (cal.birthdays || []).filter((b) => b.md === tom.slice(5)).map((b) => `${b.kind === "anniversary" ? "💍 Anniversario" : "🎂 Compleanno"} di <b>${h(b.name)}</b>${b.year ? " (" + (+tom.slice(0, 4) - b.year) + ")" : ""}`);
  const dl = ((await env.KV.get("deadlines", "json")) || []).filter((d) => d.date === tom).map((d) => `⏰ Scade <b>${h(d.title)}</b>${d.group ? " · " + h(d.group) : ""}`);
  const all = [...ev, ...bd, ...dl];
  await env.KV.put(k, "1", { expirationTtl: 2 * 86400 });
  if (!all.length) return;
  await send(env, `🌙 <b>Domani</b> ${tom.slice(8, 10)}/${tom.slice(5, 7)}\n${all.join("\n")}`);
}
