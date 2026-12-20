// ⚡ Pokémon per i bimbi (Giochi): a tutto schermo con il nome grande e detto ad alta voce, per impararli.
// Elenco della prima generazione (dati pubblici: numero, nome, tipi in italiano) + i preferiti, salvati nel database
// (`kids_pokemon`: { who, fav: [{ id, name, types }] }) e modificabili dal PC: si può aggiungere qualsiasi Pokémon per nome.
// Immagini ufficiali dal progetto PokéAPI (GitHub), caricate direttamente da TV e PC.

const G1 = "Bulbasaur:Erba/Veleno|Ivysaur:Erba/Veleno|Venusaur:Erba/Veleno|Charmander:Fuoco|Charmeleon:Fuoco|Charizard:Fuoco/Volante|Squirtle:Acqua|Wartortle:Acqua|Blastoise:Acqua|Caterpie:Coleottero|Metapod:Coleottero|Butterfree:Coleottero/Volante|Weedle:Coleottero/Veleno|Kakuna:Coleottero/Veleno|Beedrill:Coleottero/Veleno|Pidgey:Normale/Volante|Pidgeotto:Normale/Volante|Pidgeot:Normale/Volante|Rattata:Normale|Raticate:Normale|Spearow:Normale/Volante|Fearow:Normale/Volante|Ekans:Veleno|Arbok:Veleno|Pikachu:Elettro|Raichu:Elettro|Sandshrew:Terra|Sandslash:Terra|Nidoran♀:Veleno|Nidorina:Veleno|Nidoqueen:Veleno/Terra|Nidoran♂:Veleno|Nidorino:Veleno|Nidoking:Veleno/Terra|Clefairy:Folletto|Clefable:Folletto|Vulpix:Fuoco|Ninetales:Fuoco|Jigglypuff:Normale/Folletto|Wigglytuff:Normale/Folletto|Zubat:Veleno/Volante|Golbat:Veleno/Volante|Oddish:Erba/Veleno|Gloom:Erba/Veleno|Vileplume:Erba/Veleno|Paras:Coleottero/Erba|Parasect:Coleottero/Erba|Venonat:Coleottero/Veleno|Venomoth:Coleottero/Veleno|Diglett:Terra|Dugtrio:Terra|Meowth:Normale|Persian:Normale|Psyduck:Acqua|Golduck:Acqua|Mankey:Lotta|Primeape:Lotta|Growlithe:Fuoco|Arcanine:Fuoco|Poliwag:Acqua|Poliwhirl:Acqua|Poliwrath:Acqua/Lotta|Abra:Psico|Kadabra:Psico|Alakazam:Psico|Machop:Lotta|Machoke:Lotta|Machamp:Lotta|Bellsprout:Erba/Veleno|Weepinbell:Erba/Veleno|Victreebel:Erba/Veleno|Tentacool:Acqua/Veleno|Tentacruel:Acqua/Veleno|Geodude:Roccia/Terra|Graveler:Roccia/Terra|Golem:Roccia/Terra|Ponyta:Fuoco|Rapidash:Fuoco|Slowpoke:Acqua/Psico|Slowbro:Acqua/Psico|Magnemite:Elettro/Acciaio|Magneton:Elettro/Acciaio|Farfetch'd:Normale/Volante|Doduo:Normale/Volante|Dodrio:Normale/Volante|Seel:Acqua|Dewgong:Acqua/Ghiaccio|Grimer:Veleno|Muk:Veleno|Shellder:Acqua|Cloyster:Acqua/Ghiaccio|Gastly:Spettro/Veleno|Haunter:Spettro/Veleno|Gengar:Spettro/Veleno|Onix:Roccia/Terra|Drowzee:Psico|Hypno:Psico|Krabby:Acqua|Kingler:Acqua|Voltorb:Elettro|Electrode:Elettro|Exeggcute:Erba/Psico|Exeggutor:Erba/Psico|Cubone:Terra|Marowak:Terra|Hitmonlee:Lotta|Hitmonchan:Lotta|Lickitung:Normale|Koffing:Veleno|Weezing:Veleno|Rhyhorn:Terra/Roccia|Rhydon:Terra/Roccia|Chansey:Normale|Tangela:Erba|Kangaskhan:Normale|Horsea:Acqua|Seadra:Acqua|Goldeen:Acqua|Seaking:Acqua|Staryu:Acqua|Starmie:Acqua/Psico|Mr. Mime:Psico/Folletto|Scyther:Coleottero/Volante|Jynx:Ghiaccio/Psico|Electabuzz:Elettro|Magmar:Fuoco|Pinsir:Coleottero|Tauros:Normale|Magikarp:Acqua|Gyarados:Acqua/Volante|Lapras:Acqua/Ghiaccio|Ditto:Normale|Eevee:Normale|Vaporeon:Acqua|Jolteon:Elettro|Flareon:Fuoco|Porygon:Normale|Omanyte:Roccia/Acqua|Omastar:Roccia/Acqua|Kabuto:Roccia/Acqua|Kabutops:Roccia/Acqua|Aerodactyl:Roccia/Volante|Snorlax:Normale|Articuno:Ghiaccio/Volante|Zapdos:Elettro/Volante|Moltres:Fuoco/Volante|Dratini:Drago|Dragonair:Drago|Dragonite:Drago/Volante|Mewtwo:Psico|Mew:Psico";

// 🔁 catene evolutive della prima generazione: ogni catena è una lista di stadi, ogni stadio una lista di numeri
const EVO = [[[1],[2],[3]],[[4],[5],[6]],[[7],[8],[9]],[[10],[11],[12]],[[13],[14],[15]],[[16],[17],[18]],[[19],[20]],[[21],[22]],[[23],[24]],[[25],[26]],[[27],[28]],[[29],[30],[31]],[[32],[33],[34]],[[35],[36]],[[37],[38]],[[39],[40]],[[41],[42]],[[43],[44],[45]],[[46],[47]],[[48],[49]],[[50],[51]],[[52],[53]],[[54],[55]],[[56],[57]],[[58],[59]],[[60],[61],[62]],[[63],[64],[65]],[[66],[67],[68]],[[69],[70],[71]],[[72],[73]],[[74],[75],[76]],[[77],[78]],[[79],[80]],[[81],[82]],[[84],[85]],[[86],[87]],[[88],[89]],[[90],[91]],[[92],[93],[94]],[[96],[97]],[[98],[99]],[[100],[101]],[[102],[103]],[[104],[105]],[[109],[110]],[[111],[112]],[[116],[117]],[[118],[119]],[[120],[121]],[[129],[130]],[[133],[134,135,136]],[[138],[139]],[[140],[141]],[[147],[148],[149]]];
const evoOf = (id) => EVO.find((c) => c.some((st) => st.includes(id))) || [[id]];
export const POKEMON = G1.split("|").map((s, i) => { const [name, t] = s.split(":"); return { id: i + 1, name, types: t.split("/"), evo: evoOf(i + 1) }; });

// colori dei tipi (come nei giochi)
export const TYPE_COLOR = { Normale: "#A8A77A", Fuoco: "#EE8130", Acqua: "#6390F0", Elettro: "#F7D02C", Erba: "#7AC74C", Ghiaccio: "#96D9D6", Lotta: "#C22E28", Veleno: "#A33EA1", Terra: "#E2BF65", Volante: "#A98FF3", Psico: "#F95587", Coleottero: "#A6B91A", Roccia: "#B6A136", Spettro: "#735797", Drago: "#6F35FC", Buio: "#705746", Acciaio: "#B7B7CE", Folletto: "#D685AD" };
const TYPE_IT = { normal: "Normale", fire: "Fuoco", water: "Acqua", electric: "Elettro", grass: "Erba", ice: "Ghiaccio", fighting: "Lotta", poison: "Veleno", ground: "Terra", flying: "Volante", psychic: "Psico", bug: "Coleottero", rock: "Roccia", ghost: "Spettro", dragon: "Drago", dark: "Buio", steel: "Acciaio", fairy: "Folletto" };
const DEFAULT_FAV = [7, 6, 25, 4, 1];
export const art = (id) => `https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/${id}.png`;

async function load(env) {
  const d = (await env.KV.get("kids_pokemon", "json")) || {};
  if (!Array.isArray(d.fav)) d.fav = DEFAULT_FAV.map((id) => POKEMON[id - 1]);
  return d;
}

export async function pokemonApi(env) {
  const d = await load(env);
  return { who: d.who || "", fav: d.fav.map((p) => (p.id <= 151 ? { ...p, evo: evoOf(p.id) } : p)), all: POKEMON, chains: EVO, colors: TYPE_COLOR, art: art("{id}") };
}

/** Dal PC: { op: "add", name } (qualsiasi Pokémon, anche delle generazioni dopo) · { op: "del", id } · { op: "who", who } · { op: "up", id } */
export async function pokemonEdit(env, b) {
  const d = await load(env);
  if (b.op === "who") d.who = String(b.who || "").slice(0, 30).trim();
  else if (b.op === "del") d.fav = d.fav.filter((x) => x.id !== +b.id);
  else if (b.op === "up") { const i = d.fav.findIndex((x) => x.id === +b.id); if (i > 0) d.fav.splice(i - 1, 0, d.fav.splice(i, 1)[0]); }
  else if (b.op === "add") {
    const q = String(b.name || b.id || "").trim();
    if (!q) return { ok: false, msg: "Scrivi il nome o il numero" };
    let p = POKEMON.find((x) => x.name.toLowerCase() === q.toLowerCase() || String(x.id) === q);
    if (!p) {
      // non è della prima generazione: chiedo a PokéAPI (nome inglese = nome italiano per quasi tutti)
      try {
        const r = await fetch("https://pokeapi.co/api/v2/pokemon/" + encodeURIComponent(q.toLowerCase().replace(/\s+/g, "-").replace(/[.']/g, "")), { cf: { cacheTtl: 86400 } });
        if (!r.ok) return { ok: false, msg: "Non trovo \u201c" + q + "\u201d: controlla come si scrive" };
        const j = await r.json();
        const nm = j.species && j.species.name ? j.species.name : j.name;
        p = { id: j.id, name: nm.split("-").map((w) => w[0].toUpperCase() + w.slice(1)).join(" "), types: (j.types || []).map((t) => TYPE_IT[t.type.name] || t.type.name) };
      } catch (e) { return { ok: false, msg: "PokéAPI non risponde, riprova tra poco" }; }
    }
    if (d.fav.some((x) => x.id === p.id)) return { ok: false, msg: p.name + " c'è già" };
    d.fav.push(p);
  } else return { ok: false, msg: "Operazione non valida" };
  await env.KV.put("kids_pokemon", JSON.stringify(d));
  return { ok: true, msg: "Fatto", fav: d.fav };
}
