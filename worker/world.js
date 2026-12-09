// Tornado (allerte NWS, segnalazioni SPC, trombe d'aria in Italia ed Europa dalle notizie)
// e atlante: nazioni e capitali con nomi in italiano.

async function gnews(q, days) {
  try {
    const r = await fetch("https://news.google.com/rss/search?q=" + encodeURIComponent(q + " when:" + days + "d") + "&hl=it&gl=IT&ceid=IT:it", { cf: { cacheTtl: 900 } });
    const x = await r.text();
    const out = [];
    for (const m of x.matchAll(/<item>([\s\S]*?)<\/item>/g)) {
      const g = (t) => ((m[1].match(new RegExp("<" + t + "[^>]*>([\\s\\S]*?)</" + t + ">")) || [])[1] || "").replace(/<!\[CDATA\[|\]\]>/g, "").replace(/&amp;/g, "&").replace(/&quot;/g, '"').replace(/&#39;/g, "'").trim();
      let title = g("title");
      const src = g("source");
      if (src && title.endsWith(" - " + src)) title = title.slice(0, -(src.length + 3));
      out.push({ title, link: g("link"), src, at: Date.parse(g("pubDate")) || 0 });
    }
    return out;
  } catch (e) { return []; }
}

const US_STATES = { AL: "Alabama", AR: "Arkansas", AZ: "Arizona", CA: "California", CO: "Colorado", FL: "Florida", GA: "Georgia", IA: "Iowa", IL: "Illinois", IN: "Indiana", KS: "Kansas", KY: "Kentucky", LA: "Louisiana", MI: "Michigan", MN: "Minnesota", MO: "Missouri", MS: "Mississippi", NC: "North Carolina", ND: "North Dakota", NE: "Nebraska", NY: "New York", OH: "Ohio", OK: "Oklahoma", PA: "Pennsylvania", SC: "South Carolina", SD: "South Dakota", TN: "Tennessee", TX: "Texas", VA: "Virginia", WI: "Wisconsin" };

async function spc(day) {
  try {
    const r = await fetch("https://www.spc.noaa.gov/climo/reports/" + day + "_torn.csv", { headers: { "user-agent": "MootLabTV (tv di casa)" }, cf: { cacheTtl: 900 } });
    if (!r.ok) return [];
    const rows = (await r.text()).trim().split("\n").slice(1);
    return rows.map((l) => {
      // Time,F_Scale,Location,County,State,Lat,Lon,Comments
      const p = l.match(/("([^"]*)"|[^,]*)(,|$)/g).map((x) => x.replace(/,$/, "").replace(/^"|"$/g, ""));
      return { time: p[0], scale: p[1], place: p[2], county: p[3], state: US_STATES[p[4]] || p[4], lat: +p[5], lon: +p[6], note: (p[7] || "").slice(0, 200), day };
    }).filter((x) => x.time && !isNaN(x.lat));
  } catch (e) { return []; }
}

async function nws() {
  try {
    const r = await fetch("https://api.weather.gov/alerts/active?event=Tornado%20Warning,Tornado%20Watch", { headers: { "user-agent": "MootLabTV (tv di casa)", accept: "application/geo+json" }, cf: { cacheTtl: 300 } });
    const j = await r.json();
    return (j.features || []).map((f) => ({ event: f.properties.event === "Tornado Warning" ? "Allerta tornado (in corso o imminente)" : "Vigilanza tornado (condizioni favorevoli)", warning: f.properties.event === "Tornado Warning",
      area: f.properties.areaDesc, ends: f.properties.ends || f.properties.expires, sent: f.properties.sent })).slice(0, 30);
  } catch (e) { return []; }
}

export async function tornadoApi(env) {
  const c = await env.KV.get("tornado_cache", "json");
  if (c && Date.now() - c.at < 15 * 60000) return c;
  const [today, yesterday, alerts, it, eu, world] = await Promise.all([spc("today"), spc("yesterday"), nws(),
    gnews("tromba d'aria OR tornado Italia", 10), gnews("tornado Europa", 10), gnews("tornado", 7)]);
  const seen = new Set();
  const uniq = (l, re) => l.filter((x) => (!re || re.test(x.title)) && !seen.has(x.title.slice(0, 50).toLowerCase()) && seen.add(x.title.slice(0, 50).toLowerCase())).sort((a, b) => b.at - a.at).slice(0, 10);
  const out = { at: Date.now(), alerts, today, yesterday,
    italy: uniq(it, /tromb|tornado/i), europe: uniq(eu, /tornado|tromb/i), world: uniq(world, /tornado/i) };
  await env.KV.put("tornado_cache", JSON.stringify(out), { expirationTtl: 3600 });
  return out;
}

// ---------- atlante ----------
const CAP_IT = { "Rome": "Roma", "London": "Londra", "Paris": "Parigi", "Berlin": "Berlino", "Lisbon": "Lisbona", "Brussels": "Bruxelles", "Athens": "Atene", "Moscow": "Mosca", "Warsaw": "Varsavia", "Prague": "Praga", "Copenhagen": "Copenaghen", "Stockholm": "Stoccolma", "Bucharest": "Bucarest", "Belgrade": "Belgrado", "Kyiv": "Kiev", "Kiev": "Kiev", "Beijing": "Pechino", "New Delhi": "Nuova Delhi", "Cairo": "Il Cairo", "Washington, D.C.": "Washington", "Mexico City": "Città del Messico", "Brasília": "Brasilia", "Algiers": "Algeri", "Tunis": "Tunisi", "Tehran": "Teheran", "Damascus": "Damasco", "Jerusalem": "Gerusalemme", "Riyadh": "Riad", "Bern": "Berna", "Luxembourg": "Lussemburgo", "Valletta": "La Valletta", "Dublin": "Dublino", "Vatican City": "Città del Vaticano", "Ljubljana": "Lubiana", "Zagreb": "Zagabria", "Jakarta": "Giacarta", "Addis Ababa": "Addis Abeba", "Havana": "L'Avana", "Khartoum": "Khartum", "Mogadishu": "Mogadiscio", "Yerevan": "Erevan", "Muscat": "Mascate", "Kuwait City": "Kuwait", "Ulan Bator": "Ulan Bator", "Ulaanbaatar": "Ulan Bator", "Bogotá": "Bogotà", "Asunción": "Asunción", "Chișinău": "Chișinău", "Nicosia": "Nicosia", "Reykjavik": "Reykjavík", "City of San Marino": "San Marino", "Monaco": "Monaco", "Andorra la Vella": "Andorra la Vella", "Vilnius": "Vilnius", "Belmopan": "Belmopan", "Sana'a": "Sana'a", "Abu Dhabi": "Abu Dhabi", "Seoul": "Seul", "Pyongyang": "Pyongyang", "Kathmandu": "Katmandu", "Dhaka": "Dacca", "Kabul": "Kabul", "Tripoli": "Tripoli", "Baghdad": "Baghdad", "Beirut": "Beirut", "Amman": "Amman", "Ankara": "Ankara", "Tbilisi": "Tbilisi", "Baku": "Baku", "Astana": "Astana", "Tashkent": "Tashkent", "Hanoi": "Hanoi", "Manila": "Manila", "Singapore": "Singapore", "Taipei": "Taipei", "Canberra": "Canberra", "Wellington": "Wellington", "Ottawa": "Ottawa", "Lima": "Lima", "Caracas": "Caracas", "Santiago": "Santiago del Cile", "Montevideo": "Montevideo", "Quito": "Quito", "Kinshasa": "Kinshasa", "Pretoria": "Pretoria", "Nairobi": "Nairobi", "Dakar": "Dakar", "Rabat": "Rabat", "Accra": "Accra", "Abuja": "Abuja", "Luanda": "Luanda", "Antananarivo": "Antananarivo", "Bangkok": "Bangkok", "Kuala Lumpur": "Kuala Lumpur", "Islamabad": "Islamabad", "Doha": "Doha", "Minsk": "Minsk", "Sofia": "Sofia", "Skopje": "Skopje", "Tirana": "Tirana", "Podgorica": "Podgorica", "Sarajevo": "Sarajevo", "Bratislava": "Bratislava", "Budapest": "Budapest", "Vienna": "Vienna", "Amsterdam": "Amsterdam", "Oslo": "Oslo", "Helsinki": "Helsinki", "Tallinn": "Tallinn", "Riga": "Riga", "Madrid": "Madrid", "Tokyo": "Tokyo", "Buenos Aires": "Buenos Aires" };

export async function worldApi(env) {
  const c = await env.KV.get("world_atlas", "json");
  if (c && c.list?.length > 150 && Date.now() - c.at < 30 * 86400000) return c;
  let list = [];
  try {
    const r = await fetch("https://restcountries.com/v3.1/all?fields=name,capital,capitalInfo,latlng,translations,flag,area,population,region,subregion,cca3");
    const j = await r.json();
    list = j.map((x) => ({ id: x.cca3, n: x.translations?.ita?.common || x.name?.common, en: x.name?.common, cap: (x.capital || []).map((k) => CAP_IT[k] || k).join(" / "),
      clat: x.capitalInfo?.latlng?.[0] ?? x.latlng?.[0], clon: x.capitalInfo?.latlng?.[1] ?? x.latlng?.[1], lat: x.latlng?.[0], lon: x.latlng?.[1],
      area: Math.round(x.area || 0), pop: x.population || 0, flag: x.flag || "", region: x.region, sub: x.subregion || "" }));
  } catch (e) { }
  if (list.length < 150) {
    try {
      const r = await fetch("https://cdn.jsdelivr.net/npm/world-countries@5/countries.json");
      const j = await r.json();
      list = j.map((x) => ({ id: x.cca3, n: x.translations?.ita?.common || x.name?.common, en: x.name?.common, cap: (x.capital || []).map((k) => CAP_IT[k] || k).join(" / "),
        clat: x.latlng?.[0], clon: x.latlng?.[1], lat: x.latlng?.[0], lon: x.latlng?.[1], area: Math.round(x.area || 0), pop: 0, flag: x.flag || "", region: x.region, sub: x.subregion || "" }));
    } catch (e) { }
  }
  list = list.filter((x) => x.n && x.lat != null).sort((a, b) => a.n.localeCompare(b.n, "it"));
  const out = { at: Date.now(), list };
  if (list.length > 150) await env.KV.put("world_atlas", JSON.stringify(out));
  return out;
}
