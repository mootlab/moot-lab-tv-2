// Busta paga: lettura con l'AI (PDF o foto), archivio mese per mese, ferie e permessi segnati a mano.
// Dati personali: solo nel database privato (KV "buste", "ferie"), mai nel codice.

const PROMPT = `Sei un esperto di buste paga del pubblico impiego italiano (comparto Sanità, CCNL). Leggi questa busta paga e rispondi SOLO con un JSON valido, senza testo prima o dopo, con questi campi (metti null se un dato non c'è):
{"mese":"YYYY-MM","ente":"","profilo":"","area":"","inquadramento":"","data_assunzione":"YYYY-MM-DD","ore_settimanali":36,"part_time":false,
"lordo":0,"netto":0,"imponibile_fiscale":0,"irpef":0,"addizionali":0,"contributi":0,
"tabellare":0,"differenziali":0,"indennita":[{"voce":"","importo":0}],"straordinari":{"ore":0,"importo":0},"turni_notti_festivi":0,
"tredicesima":0,"arretrati":0,"altre_competenze":[{"voce":"","importo":0}],"trattenute":[{"voce":"","importo":0}],
"ferie":{"spettanti":0,"godute":0,"residue":0,"residue_anno_prec":0},"festivita_soppresse":{"spettanti":0,"godute":0,"residue":0},
"permessi_ore":{"spettanti":0,"godute":0,"residue":0},"banca_ore":0,"note":""}
Gli importi in euro come numeri (punto decimale). Le ferie in giorni.`;

function jsonIn(t) {
  const s = String(t || ""), a = s.indexOf("{"), b = s.lastIndexOf("}");
  if (a < 0 || b <= a) return null;
  try { return JSON.parse(s.slice(a, b + 1)); } catch (e) { return null; }
}
function b64(buf) {
  let bin = ""; const u8 = new Uint8Array(buf);
  for (let i = 0; i < u8.length; i += 0x8000) bin += String.fromCharCode.apply(null, u8.subarray(i, i + 0x8000));
  return btoa(bin);
}
const out = (r) => r?.response && typeof r.response === "object" ? r.response : jsonIn(r?.response ?? r?.choices?.[0]?.message?.content ?? "");

export async function readPayslip(env, name, type, data) {
  if (!env.AI) throw new Error("AI non disponibile");
  const bytes = Uint8Array.from(atob(data), (c) => c.charCodeAt(0));
  if (bytes.length > 8 * 1024 * 1024) throw new Error("file troppo grande (max 8 MB)");
  let res = null;
  if (/pdf/i.test(type) || /\.pdf$/i.test(name)) {
    const md = await env.AI.toMarkdown([{ name: name || "busta.pdf", blob: new Blob([bytes], { type: "application/pdf" }) }]);
    const text = String((md && md[0] && md[0].data) || "").slice(0, 60000);
    if (text.trim().length < 50) throw new Error("PDF senza testo leggibile: prova con una foto o uno screenshot");
    for (const model of ["@cf/meta/llama-3.3-70b-instruct-fp8-fast", "@cf/mistralai/mistral-small-3.1-24b-instruct"]) {
      try { res = out(await env.AI.run(model, { messages: [{ role: "system", content: PROMPT }, { role: "user", content: text }], max_tokens: 2500, temperature: 0 })); if (res) break; } catch (e) { console.log("busta pdf", model, String(e).slice(0, 120)); }
    }
  } else {
    const img = `data:${type || "image/jpeg"};base64,${b64(bytes)}`;
    for (const model of ["@cf/meta/llama-4-scout-17b-16e-instruct", "@cf/mistralai/mistral-small-3.1-24b-instruct"]) {
      try { res = out(await env.AI.run(model, { messages: [{ role: "user", content: [{ type: "text", text: PROMPT }, { type: "image_url", image_url: { url: img } }] }], max_tokens: 2500, temperature: 0 })); if (res) break; } catch (e) { console.log("busta foto", model, String(e).slice(0, 120)); }
    }
  }
  if (!res || !res.mese) throw new Error("non riesco a leggere la busta: prova con un'immagine più nitida");
  res.mese = String(res.mese).slice(0, 7);
  res.at = Date.now();
  res.file = String(name || "").slice(0, 80);
  return res;
}

export async function bustaApi(env, req) {
  let list = (await env.KV.get("buste", "json")) || [];
  if (req.method === "POST") {
    const b = await req.json().catch(() => ({}));
    if (b.del) list = list.filter((x) => x.mese !== b.del);
    if (b.data) {
      const r = await readPayslip(env, b.name, b.type, b.data);
      list = list.filter((x) => x.mese !== r.mese).concat([r]);
    }
    if (b.fix && b.fix.mese) { const i = list.findIndex((x) => x.mese === b.fix.mese); if (i >= 0) list[i] = { ...list[i], ...b.fix.set }; }
    list.sort((x, y) => x.mese.localeCompare(y.mese));
    await env.KV.put("buste", JSON.stringify(list.slice(-60)));
  }
  return { list, start: (await env.KV.get("lavoro_inizio")) || "2027-02-01" };
}

/** Ferie, festività soppresse e permessi segnati a mano dal pannello. */
export async function ferieApi(env, req) {
  let list = (await env.KV.get("ferie", "json")) || [];
  if (req.method === "POST") {
    const b = await req.json().catch(() => ({}));
    if (b.del) list = list.filter((x) => x.id !== b.del);
    if (b.add && /^\d{4}-\d{2}-\d{2}$/.test(b.add.from)) {
      const to = /^\d{4}-\d{2}-\d{2}$/.test(b.add.to || "") ? b.add.to : b.add.from;
      list.push({ id: Date.now().toString(36), from: b.add.from, to, kind: ["ferie", "festivita", "permesso", "malattia", "recupero"].includes(b.add.kind) ? b.add.kind : "ferie", hours: +b.add.hours || 0, days: +b.add.days || 0, note: String(b.add.note || "").slice(0, 80) });
    }
    list.sort((x, y) => x.from.localeCompare(y.from));
    await env.KV.put("ferie", JSON.stringify(list.slice(-400)));
  }
  return { list };
}
