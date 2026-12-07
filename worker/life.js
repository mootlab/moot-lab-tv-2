import { SAFE_RECIPES } from "./recipes_safe.js";
// Cucina e vino: ricette del giorno (GialloZafferano, Gambero Rosso) con ingredienti letti dalla pagina
// e controllo uovo/lattosio, le mie ricette (scritte in chat, in D1), la cantina e la guida ai vini.

const UA = { "user-agent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Safari/605.1.15", accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8", "accept-language": "it-IT,it;q=0.9" };
const ent = (s) => String(s || "").replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, "$1").replace(/&amp;/g, "&").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#39;|&#039;|&apos;|&#8217;/g, "'").replace(/&#(\d+);/g, (_, n) => String.fromCharCode(+n)).replace(/&nbsp;/g, " ");
const tag = (x, t) => { const m = x.match(new RegExp(`<${t}[^>]*>([\\s\\S]*?)</${t}>`, "i")); return m ? ent(m[1]).trim() : ""; };
const strip = (h) => ent(h).replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim();

async function cached(env, key, maxAgeMs, fn) {
  const c = await env.KV.get(key, "json");
  if (c && Date.now() - c.at < maxAgeMs) return c.v;
  try {
    const v = await fn();
    await env.KV.put(key, JSON.stringify({ at: Date.now(), v }), { expirationTtl: 7 * 86400 });
    return v;
  } catch (e) { return c ? c.v : null; }
}

// ------------------------------------------------------------------ allergeni: uovo e lattosio
// "forte" = l'ingrediente li contiene; "forse" = spesso li contiene (pasta fresca, cioccolato, pane dolce…): da controllare
const EGG = [/\buov[ao]\b/, /\buova\b/, /tuorl/, /\balbum[ei]\b/, /maionese/, /meringh/, /zabaion/, /frittat/, /all'uovo/, /savoiard/, /pan di spagna/, /\bcarbonara/];
const EGG_MAYBE = [/tagliatell/, /fettuccin/, /pappardell/, /tagliolin/, /tajarin/, /lasagn/, /pasta fresca/, /\bgnocchi\b/, /pangrattato/, /\bbrioche/, /\bpanettone/, /\bpandoro/, /biscott/, /frolla/, /sfoglia/, /\bcrêpe|\bcrepe/, /\bpastella/, /impanat/];
const MILK = [/\blatte\b(?!\s+(di|d')\s*(cocco|mandorl|soia|riso|avena|nocciol))/, /\bburro\b(?!\s+(di|d')\s*(arachid|cacao|karit|mandorl))/, /\bpanna\b(?!\s+vegetal)/, /formagg/, /parmigian/, /\bgrana\b/, /pecorin/, /mozzarell/, /ricott/, /mascarpon/, /stracchin/, /gorgonzol/, /besciamell|besciamella|balsamella/, /yogurt|yoghurt/, /fontina/, /asiago/, /scamorz/, /provol/, /taleggi/, /caciocaval/, /burrat/, /crescenz/, /robiola/, /emmental/, /groviera|gruy/, /\bfeta\b/, /\bbrie\b/, /cheddar/, /philadelphia/, /spalmabil/, /crème fraîche|creme fraiche/, /latticin/, /siero di latte/, /al latte/, /monte veronese/, /montasio/, /stracciatell/, /primo sale/, /caprino/, /squacquer/, /casatella/, /fiordilatte|fior di latte/, /\bkefir/, /\bghee\b/];
const MILK_MAYBE = [/cioccolat/, /\bbrioche/, /\bpanettone/, /\bpandoro/, /biscott/, /sfoglia/, /\bpane al latte/, /\bpesto\b/, /\bcrema\b/];

export function allergens(text) {
  // "senza latte", "senza uova", "vegano": non sono ingredienti, li tolgo prima di cercare
  const t = String(text || "").toLowerCase()
    .replace(/senza (latte|lattosio|uova|uovo|burro|formaggio)(,? (e|né|o) (latte|lattosio|uova|uovo|burro|formaggio))*/g, " ")
    .replace(/formaggios[oa]/g, " ")
    .replace(/(biscott\w*|frollin\w*|panna|crema|cioccolat\w*) (vegan\w*|vegetal\w*)/g, " ");
  if (/senza lattosio|delattosat|lactose.free/.test(t)) return { egg: EGG.some((r) => r.test(t)) ? "si" : EGG_MAYBE.some((r) => r.test(t)) ? "forse" : "", milk: "" };
  return {
    egg: EGG.some((r) => r.test(t)) ? "si" : EGG_MAYBE.some((r) => r.test(t)) ? "forse" : "",
    milk: MILK.some((r) => r.test(t)) ? "si" : MILK_MAYBE.some((r) => r.test(t)) ? "forse" : "",
  };
}

function markIngredients(list) {
  const out = list.map((t) => { const a = allergens(t); return { t, egg: a.egg, milk: a.milk }; });
  const lvl = (k) => (out.some((x) => x[k] === "si") ? "si" : out.some((x) => x[k] === "forse") ? "forse" : "no");
  return { ingredients: out, egg: lvl("egg"), milk: lvl("milk") };
}

// ------------------------------------------------------------------ lettura ricetta (JSON-LD schema.org/Recipe)
function findRecipe(node) {
  if (!node || typeof node !== "object") return null;
  if (Array.isArray(node)) { for (const n of node) { const r = findRecipe(n); if (r) return r; } return null; }
  const t = node["@type"];
  if (t === "Recipe" || (Array.isArray(t) && t.includes("Recipe"))) return node;
  if (node["@graph"]) return findRecipe(node["@graph"]);
  return null;
}

function steps(ins) {
  const out = [];
  const walk = (x) => {
    if (!x) return;
    if (typeof x === "string") { const s = strip(x); if (s) out.push(s); return; }
    if (Array.isArray(x)) { x.forEach(walk); return; }
    if (x.itemListElement) { walk(x.itemListElement); return; }
    if (x.text) { const s = strip(x.text); if (s) out.push(s); }
  };
  walk(ins);
  return out.slice(0, 30);
}

const isoMin = (d) => { const m = String(d || "").match(/P(?:\d+D)?T?(?:(\d+)H)?(?:(\d+)M)?/); return m ? (+m[1] || 0) * 60 + (+m[2] || 0) : 0; };

export async function readRecipe(url) {
  const r = await fetch(url, { headers: UA, cf: { cacheTtl: 21600 } });
  if (!r.ok) throw new Error("http " + r.status);
  const html = await r.text();
  let rec = null;
  for (const m of html.matchAll(/<script[^>]+application\/ld\+json[^>]*>([\s\S]*?)<\/script>/gi)) {
    try { rec = findRecipe(JSON.parse(m[1].trim())); } catch (e) {}
    if (rec) break;
  }
  if (!rec) return null;
  const img = Array.isArray(rec.image) ? (typeof rec.image[0] === "string" ? rec.image[0] : rec.image[0]?.url) : typeof rec.image === "string" ? rec.image : rec.image?.url;
  const ing = (rec.recipeIngredient || rec.ingredients || []).map((x) => strip(x)).filter(Boolean);
  return {
    title: strip(rec.name || ""), img: img || "", link: url,
    time: isoMin(rec.totalTime) || isoMin(rec.cookTime) + isoMin(rec.prepTime),
    serves: strip(Array.isArray(rec.recipeYield) ? rec.recipeYield[0] : rec.recipeYield || ""),
    category: strip(Array.isArray(rec.recipeCategory) ? rec.recipeCategory[0] : rec.recipeCategory || ""),
    difficulty: strip(rec.difficulty || ""),
    ...markIngredients(ing), steps: steps(rec.recipeInstructions),
  };
}

async function feedLinks(url, n, only) {
  const r = await fetch(url, { headers: { ...UA, accept: "application/rss+xml, application/xml, text/xml, */*" } });
  if (!r.ok) return [];
  const xml = await r.text();
  const out = [];
  for (const m of xml.matchAll(/<item[\s>][\s\S]*?<\/item>/gi)) {
    const x = m[0];
    const link = tag(x, "link");
    if (!link || (only && !link.includes(only))) continue;
    const desc = tag(x, "description") + " " + tag(x, "content:encoded");
    out.push({ title: strip(tag(x, "title")), link, time: Date.parse(tag(x, "pubDate")) || 0, img: (x.match(/<(?:enclosure|media:content|media:thumbnail)[^>]+url="([^"]+)"/i) || [])[1] || (desc.match(/<img[^>]+src="([^"]+)"/i) || [])[1] || "", text: strip(desc).slice(0, 4000) });
    if (out.length >= n) break;
  }
  return out;
}

async function dailyRecipes() {
  const sources = [
    ["GialloZafferano", "https://www.giallozafferano.it/feed/", 12],
    ["Gambero Rosso", "https://www.gamberorosso.it/feed/", 6, "/ricette/"],
    ["Misya", "https://www.misya.info/feed", 6],
  ];
  const lists = await Promise.all(sources.map(async ([src, url, n, only]) => (await feedLinks(url, n, only).catch(() => [])).map((x) => ({ ...x, source: src }))));
  const all = lists.flat();
  const out = await Promise.all(all.map(async (x) => {
    try {
      const r = await readRecipe(x.link);
      if (r && r.ingredients.length) return { ...r, title: r.title || x.title, img: r.img || x.img, source: x.source, published: x.time, read: true };
    } catch (e) {}
    // ingredienti non letti dalla pagina: controllo almeno il testo del feed, ma lo segnalo
    const a = allergens(x.title + " " + x.text);
    return { title: x.title, link: x.link, img: x.img, source: x.source, published: x.time, read: false, ingredients: [], steps: [], egg: a.egg || "?", milk: a.milk || "?" };
  }));
  return out.filter((x) => x.title);
}

export async function kitchenApi(env, force) {
  const daily = (await cached(env, "kitchen_daily", force ? 0 : 3 * 3600000, dailyRecipes)) || [];
  const mine = (await env.KV.get("recipes", "json")) || [];
  return { at: Date.now(), daily, mine: mine.map((r) => ({ ...r, ...markIngredients(r.ingredients || []) })), safe: SAFE_RECIPES.map((r) => ({ ...r, ...markIngredients(r.ingredients || []) })) };
}

// ------------------------------------------------------------------ vino: guida (dati pubblici, aggiornati da Claude) + cantina (in D1)
export const WINE_GUIDE = {
  note: "Annate e finestre di beva da critica (Vinous, Wine Advocate, Gambero Rosso, Decanter). Prezzi: forbici di mercato indicative, cambiano spesso.",
  vintages: [
    { wine: "Brunello di Montalcino", top: "2010, 2015, 2016, 2019", good: "2004, 2006, 2012, 2013, 2021", weak: "2014 (piovosa), 2017 (siccità)", note: "Esce 5 anni dopo la vendemmia (Riserva 6). Il 2021 è uscito a gennaio 2026: annata molto buona." },
    { wine: "Barolo", top: "2010, 2013, 2016, 2019", good: "2001, 2004, 2006, 2008, 2015, 2021", weak: "2014, 2017", note: "Esce dopo 4 anni (Riserva 6). 2016 e 2019 da lungo invecchiamento." },
    { wine: "Amarone e Valpolicella", top: "2010, 2015, 2016, 2019", good: "2011, 2013, 2017, 2021", weak: "2014", note: "Ripasso: si beve prima (3–10 anni). Amarone dei grandi (Quintarelli, Dal Forno) esce anche 8–10 anni dopo." },
    { wine: "Bolgheri (Sassicaia, Ornellaia)", top: "1985, 2015, 2016, 2019, 2021", good: "2008, 2010, 2013, 2018", weak: "2014, 2017", note: "Sassicaia 2021: una delle annate più premiate degli ultimi anni." },
    { wine: "Champagne", top: "2002, 2008, 2012, 2013", good: "2004, 2015, 2018", weak: "2011", note: "Il millesimato si beve da 8–10 anni dopo la vendemmia in poi." },
  ],
  invest: [
    { wine: "Sassicaia (Tenuta San Guido)", why: "Il vino italiano più scambiato alle aste: liquido, prezzo che sale nelle grandi annate.", years: "2015, 2016, 2019, 2021", price: "250–450 € (annate recenti)" },
    { wine: "Masseto e Ornellaia", why: "Merlot di culto (Masseto) e Bolgheri di riferimento, domanda internazionale forte.", years: "Masseto 2015, 2016, 2019 · Ornellaia 2016, 2019", price: "Masseto 700–1.000 € · Ornellaia 200–300 €" },
    { wine: "Biondi-Santi e Soldera (Brunello)", why: "Brunello storici con lunghissima vita; le Riserve salgono molto col tempo.", years: "2010, 2015, 2016, 2019", price: "Biondi-Santi 180–300 € · Riserva 450–600 €" },
    { wine: "Giacomo Conterno Monfortino, Bartolo Mascarello, Giacosa", why: "Barolo tradizionali introvabili: offerta piccolissima, quotazioni in crescita costante.", years: "2010, 2013, 2016, 2019", price: "Monfortino 1.000–1.600 € · Mascarello 200–350 €" },
    { wine: "Quintarelli e Dal Forno (Amarone)", why: "I due nomi di Verona che valgono alle aste: alle aste recenti l'Amarone Quintarelli è salito di circa il 4–5%.", years: "solo annate grandi (es. 2015, 2017, 2018)", price: "Amarone Quintarelli 400–600 € · Dal Forno 400–550 €" },
    { wine: "Gaja (Barbaresco, Sorì)", why: "Marchio mondiale, i cru Sorì San Lorenzo / Tildìn sono beni da collezione.", years: "2010, 2016, 2019", price: "Barbaresco 250–350 € · Sorì 600–900 €" },
  ],
  investTips: [
    "Compra da enoteche serie o dalla cantina, con fattura: la provenienza vale quanto il vino.",
    "Cassa di legno originale (OWC) e bottiglie mai mosse valgono di più alle aste.",
    "Cantina buia, 12–14 °C, umidità 65–75 %, bottiglie coricate: senza questo il valore crolla.",
    "È un investimento lento (5–15 anni) e poco liquido: compra solo quello che berresti volentieri.",
    "Non è un consiglio finanziario: le quotazioni possono anche scendere (es. Brunello alle aste 2024).",
  ],
  // vini della nascita del figlio: annata 2021 (da confermare se 2021 o 2022)
  birth: [
    { wine: "Sassicaia 2021", status: "Già uscito", note: "Annata tra le più premiate di Sassicaia: si trova ancora in enoteca, poi solo alle aste.", drink: "2030–2060" },
    { wine: "Brunello di Montalcino 2021", status: "Uscito a gennaio 2026", note: "Annata molto buona: Biondi-Santi, Poggio di Sotto, Salvioni, Il Marroneto.", drink: "2028–2050" },
    { wine: "Brunello Riserva 2021", status: "Esce a gennaio 2027", note: "Il pezzo più bello per i 18 anni: Biondi-Santi Riserva o Poggio di Sotto Riserva.", drink: "2031–2060" },
    { wine: "Barolo 2021", status: "Uscito a gennaio 2025", note: "Classico ed elegante: Giacomo Conterno Cascina Francia, Bartolo Mascarello, Vietti.", drink: "2029–2055" },
    { wine: "Barolo Riserva 2021", status: "Esce nel 2027", note: "Monfortino 2021 uscirà più tardi (di solito 7–8 anni dopo).", drink: "2033–2070" },
    { wine: "Amarone della Valpolicella 2021", status: "In uscita 2025–2026 (Quintarelli più tardi, verso il 2029)", note: "Veronese come noi: Quintarelli, Dal Forno, Bertani, Allegrini.", drink: "2028–2050" },
    { wine: "Valpolicella Ripasso 2021", status: "Già uscito", note: "Bello da bere, non da tenere 18 anni: meglio Amarone o Recioto per i compleanni importanti.", drink: "2024–2031" },
    { wine: "Champagne millesimato 2021", status: "Uscita prevista dal 2028–2030", note: "Annata difficile in Champagne (gelo e pioggia): pochi millesimati, scegliere bene.", drink: "dal 2030" },
  ],
};

export async function wineApi(env) {
  const cellar = (await env.KV.get("cellar", "json")) || [];
  return { at: Date.now(), cellar, guide: WINE_GUIDE };
}
