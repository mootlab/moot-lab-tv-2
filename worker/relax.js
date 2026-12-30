// 🧘 Esercizi: respiro, stretching e yoga facile, una posizione alla volta, con cosa impostare sull'orologio.
// Il tocco "Attività completata" si unisce da solo all'attività Garmin della stessa ora: resta una riga sola.
// Diario solo nel database: "relax_log" [{id, r, who, s, e, feel}]. Niente diagnosi: solo confronti sui propri giorni.
import { gymAdd } from "./body.js";
const DAY = 86400000, r1 = (x) => Math.round(x * 10) / 10, avg = (v) => (v.length ? v.reduce((a, b) => a + b, 0) / v.length : null);
const romeDay = (t = Date.now()) => new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Rome" }).format(new Date(t));
const romeLocal = (t) => new Date(t).toLocaleString("sv-SE", { timeZone: "Europe/Rome" });
const add = (d, n) => new Date(Date.parse(d + "T12:00:00Z") + n * DAY).toISOString().slice(0, 10);
const asUtc = (s) => Date.parse(String(s).replace(" ", "T") + "Z"); // ora locale trattata come numero, per confrontare due ore locali

// disegni: testa [x,y], linee del corpo, "b" = seconda posizione (il disegno si muove piano tra le due), P = oggetti, C = palla
const LEGS = [[88, 128], [92, 95], [108, 95], [112, 128]], SEAT = [[90, 86], [124, 88], [124, 126]], CHAIR = [[[70, 44], [70, 90], [112, 92], [112, 128]], [[70, 90], [70, 128]]];
export const POSES = {
  neck: { h: [100, 38], L: [[[100, 52], [100, 95]], [[72, 95], [76, 62], [124, 62], [128, 95]], LEGS], b: { h: [115, 42], L: [[[100, 52], [100, 95]], [[72, 95], [76, 62], [124, 62], [128, 95]], LEGS] } },
  shoulders: { h: [100, 38], L: [[[100, 52], [100, 95]], [[72, 98], [76, 66], [124, 66], [128, 98]], LEGS], b: { h: [100, 38], L: [[[100, 52], [100, 95]], [[74, 88], [78, 53], [122, 53], [126, 88]], LEGS] } },
  side: { h: [100, 38], L: [[[100, 52], [100, 95]], [[128, 95], [124, 62], [76, 62], [70, 36], [84, 14]], LEGS], b: { h: [116, 43], L: [[[112, 56], [100, 95]], [[128, 94], [128, 66], [91, 57], [94, 30], [122, 18]], LEGS] } },
  chest: { h: [100, 30], L: [[[98, 44], [98, 88], [98, 128]], [[98, 52], [86, 72], [80, 92]]], b: { h: [101, 28], L: [[[100, 43], [98, 88], [98, 128]], [[99, 51], [78, 64], [62, 76]]] } },
  cat: { h: [50, 76], L: [[[62, 78], [79, 77], [96, 77], [113, 77], [130, 78]], [[64, 79], [66, 126]], [[130, 78], [130, 124], [160, 126]]], b: { h: [54, 96], L: [[[64, 84], [79, 65], [97, 57], [115, 63], [130, 80]], [[65, 84], [66, 126]], [[130, 80], [130, 124], [160, 126]]] } },
  child: { h: [58, 112], L: [[[68, 108], [100, 94], [136, 106]], [[68, 110], [44, 121], [22, 126]], [[136, 106], [106, 123], [152, 126]]], b: { h: [58, 112], L: [[[68, 107], [100, 88], [136, 105]], [[68, 110], [44, 121], [22, 126]], [[136, 105], [106, 123], [152, 126]]] } },
  dog: { h: [70, 100], L: [[[34, 126], [68, 86], [104, 48]], [[104, 48], [134, 88], [146, 126]]], b: { h: [72, 98], L: [[[34, 126], [70, 84], [106, 44]], [[106, 44], [132, 86], [146, 126]]] } },
  sphinx: { h: [50, 88], L: [[[60, 98], [88, 118], [122, 124], [184, 126]], [[62, 100], [64, 125], [40, 126]]], b: { h: [50, 80], L: [[[60, 91], [88, 115], [122, 124], [184, 126]], [[62, 94], [64, 125], [40, 126]]] } },
  lunge: { h: [102, 26], L: [[[102, 40], [102, 82]], [[102, 82], [68, 86], [64, 126]], [[102, 82], [124, 123], [160, 126]], [[102, 50], [90, 70], [74, 82]]], b: { h: [92, 26], L: [[[93, 40], [94, 86]], [[94, 86], [60, 88], [64, 126]], [[94, 86], [124, 123], [160, 126]], [[93, 50], [80, 70], [66, 84]]] } },
  hug: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [178, 125]], [[100, 120], [92, 84], [120, 98]], [[54, 115], [76, 98], [94, 90]]], b: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [178, 125]], [[100, 120], [76, 86], [104, 92]], [[54, 115], [66, 98], [80, 90]]] } },
  sway: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [120, 84], [140, 125]], [[54, 117], [60, 126], [84, 126]]], b: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [132, 104], [140, 125]], [[54, 117], [60, 126], [84, 126]]] } },
  ham: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [122, 92], [140, 125]], [[100, 120], [126, 58]], [[54, 115], [82, 98], [110, 92]]], b: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [122, 92], [140, 125]], [[100, 120], [104, 52]], [[54, 115], [78, 96], [101, 86]]] } },
  wall: { h: [58, 116], L: [[[70, 120], [136, 122]], [[136, 122], [146, 40]], [[78, 119], [94, 126], [112, 126]]], P: [[[152, 16], [152, 128]]] },
  calf: { h: [80, 36], L: [[[86, 49], [104, 86]], [[88, 55], [66, 58], [44, 52]], [[104, 86], [84, 102], [86, 126]], [[104, 86], [130, 108], [152, 126]]], b: { h: [74, 38], L: [[[80, 51], [98, 87]], [[82, 57], [62, 62], [44, 52]], [[98, 87], [78, 102], [86, 126]], [[98, 87], [126, 108], [152, 126]]] }, P: [[[42, 10], [42, 128]]] },
  four: { h: [90, 30], L: [[[90, 44], [90, 86]], SEAT, [[90, 86], [124, 76], [114, 95]], [[90, 54], [104, 68], [120, 76]]], b: { h: [108, 38], L: [[[104, 50], [90, 86]], SEAT, [[90, 86], [124, 76], [114, 95]], [[103, 58], [114, 70], [122, 77]]] }, P: CHAIR },
  sit: { h: [90, 30], L: [[[90, 44], [90, 86]], SEAT, [[90, 54], [102, 70], [95, 79]]], b: { h: [90, 28], L: [[[90, 42], [90, 86]], SEAT, [[90, 52], [104, 68], [97, 77]]] }, P: CHAIR },
  ball: { h: [92, 22], L: [[[92, 36], [92, 72]], [[92, 72], [126, 80], [126, 126]], [[92, 46], [104, 60], [116, 74]]], b: { h: [96, 23], L: [[[95, 37], [100, 73]], [[100, 73], [130, 81], [126, 126]], [[96, 47], [108, 61], [120, 75]]] }, C: [90, 100, 27] },
  tall: { h: [100, 38], L: [[[100, 52], [100, 95]], [[74, 96], [80, 62], [120, 62], [126, 96]], LEGS], b: { h: [100, 36], L: [[[100, 50], [100, 95]], [[82, 6], [82, 58], [118, 58], [118, 6]], LEGS] } },
  stand: { h: [100, 30], L: [[[100, 44], [99, 84]], [[99, 84], [101, 105], [98, 126]], [[100, 52], [106, 70], [102, 88]]], b: { h: [100, 29], L: [[[100, 43], [99, 84]], [[99, 84], [101, 105], [98, 126]], [[100, 51], [107, 69], [102, 87]]] } },
  squat: { h: [100, 30], L: [[[100, 44], [99, 84]], [[99, 84], [101, 105], [98, 126]], [[100, 54], [114, 66], [130, 66]]], b: { h: [114, 54], L: [[[107, 66], [80, 102]], [[80, 102], [118, 100], [98, 126]], [[106, 72], [126, 76], [146, 74]]] } },
  rlunge: { h: [92, 26], L: [[[92, 40], [92, 82]], [[92, 82], [92, 104], [90, 126]], [[92, 82], [96, 104], [96, 126]], [[92, 50], [100, 66], [94, 80]]], b: { h: [96, 42], L: [[[96, 56], [98, 96]], [[98, 96], [72, 98], [72, 126]], [[98, 96], [114, 122], [142, 122]], [[96, 64], [104, 80], [98, 92]]] } },
  bridge: { h: [34, 112], L: [[[46, 117], [98, 122]], [[98, 122], [124, 90], [134, 126]], [[54, 119], [74, 126], [92, 126]]], b: { h: [34, 113], L: [[[46, 118], [104, 94]], [[104, 94], [130, 86], [134, 126]], [[54, 119], [74, 126], [92, 126]]] } },
  calfr: { h: [100, 36], L: [[[100, 50], [100, 88]], [[100, 88], [100, 126], [113, 126]], [[100, 58], [82, 62], [64, 60]]], b: { h: [102, 26], L: [[[102, 40], [102, 78]], [[102, 78], [102, 115], [113, 126]], [[102, 48], [84, 56], [64, 56]]] }, P: [[[60, 10], [60, 128]]] },
  deadbug: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [102, 88], [130, 86]], [[100, 120], [106, 90], [134, 90]], [[56, 115], [56, 92], [57, 70]]], b: { h: [34, 112], L: [[[46, 117], [100, 120]], [[100, 120], [102, 88], [130, 86]], [[100, 120], [134, 112], [170, 110]], [[56, 115], [38, 98], [16, 90]]] } },
  bird: { h: [50, 76], L: [[[62, 78], [96, 77], [130, 78]], [[64, 79], [66, 126]], [[130, 78], [130, 124], [160, 126]], [[64, 79], [60, 102], [58, 126]], [[130, 78], [134, 124], [164, 126]]], b: { h: [50, 74], L: [[[62, 78], [96, 78], [130, 78]], [[64, 79], [66, 126]], [[130, 78], [130, 124], [160, 126]], [[64, 79], [40, 82], [16, 80]], [[130, 78], [160, 78], [190, 76]]] } },
  plank: { h: [42, 88], L: [[[54, 94], [104, 102], [172, 114]], [[60, 96], [62, 126], [38, 126]], [[172, 114], [178, 126]]], b: { h: [42, 86], L: [[[54, 92], [104, 101], [172, 114]], [[60, 95], [62, 126], [38, 126]], [[172, 114], [178, 126]]] } },
  splank: { h: [54, 66], L: [[[62, 78], [96, 104], [128, 122]], [[128, 122], [162, 126]], [[66, 82], [64, 126], [40, 126]], [[68, 82], [90, 80], [98, 100]]], b: { h: [54, 62], L: [[[62, 74], [98, 94], [128, 120]], [[128, 120], [162, 126]], [[66, 78], [64, 126], [40, 126]], [[68, 78], [92, 72], [100, 92]]] } },
  backx: { h: [42, 114], L: [[[54, 118], [90, 122], [130, 124], [186, 126]], [[60, 119], [82, 126], [104, 126]]], b: { h: [42, 98], L: [[[54, 106], [88, 119], [130, 124], [186, 126]], [[60, 109], [84, 112], [108, 114]]] } },
  rest: { h: [30, 114], L: [[[42, 119], [104, 121], [182, 125]], [[52, 119], [66, 127], [90, 127]]], b: { h: [30, 114], L: [[[42, 117], [104, 121], [182, 125]], [[52, 118], [66, 127], [90, 127]]] } },
};
const T = {
  neck: ["Collo di lato", "Porta l'orecchio verso la spalla. L'altra spalla resta giù, morbida."],
  shoulders: ["Spalle su e giù", "Alza le spalle verso le orecchie, poi lasciale cadere soffiando fuori l'aria."],
  side: ["Allungati di lato", "Un braccio in alto, inclinati piano. Senti aprirsi il fianco."],
  chest: ["Apri il petto", "Mani dietro la schiena, allontanale piano. Petto avanti, collo lungo."],
  cat: ["Gatto", "Soffia fuori e arrotonda la schiena. Prendi aria e torna piatto."],
  child: ["Riposo sulle ginocchia", "Siediti sui talloni e allunga le braccia avanti. Se tira troppo, cuscino sotto il sedere."],
  dog: ["Montagna con le mani a terra", "Spingi il sedere in alto. Ginocchia piegate quanto vuoi, talloni anche sollevati."],
  sphinx: ["Sfinge", "Pancia a terra, gomiti sotto le spalle. Solo fin dove è comodo per schiena e pancia."],
  lunge: ["Apri l'anca", "Un ginocchio a terra sul morbido. Spingi il bacino avanti, busto dritto."],
  hug: ["Ginocchio al petto", "Sdraiato, abbraccia un ginocchio. L'altra gamba resta lunga e rilassata."],
  sway: ["Dondola le ginocchia", "Piedi a terra, lascia cadere piano le ginocchia a destra e a sinistra."],
  ham: ["Dietro la coscia", "Una gamba verso l'alto, tenila da dietro. Il ginocchio può restare piegato."],
  wall: ["Gambe al muro", "Sedere vicino al muro, gambe in alto. Non fare niente: respira."],
  calf: ["Polpaccio al muro", "Mani al muro, una gamba dietro. Tallone a terra, ginocchio dritto."],
  four: ["Gluteo da seduto", "Caviglia sul ginocchio opposto. Schiena lunga, inclinati appena in avanti."],
  sit: ["Respira da seduto", "Schiena appoggiata, spalle giù. Lascia che la pancia si muova da sola."],
  ball: ["Cerchi sulla palla", "Piedi larghi e ben a terra, palla vicino al muro. Cerchi lenti col bacino."],
  tall: ["In piedi, alto", "Piedi larghi come i fianchi. Alza le braccia prendendo aria, scendi soffiando."],
  stand: ["Riposa", "Cammina sul posto e respira. Le gambe tornano fresche."],
  squat: ["Squat", "Siediti indietro come su una sedia, poi risali. Talloni a terra, scendi solo fin dove è comodo."],
  rlunge: ["Affondo indietro", "Un passo indietro e scendi piano. Ginocchio davanti sopra il piede. Se serve, una mano al muro."],
  bridge: ["Ponte", "Spingi sui talloni e alza il sedere. Un secondo fermo in alto, scendi piano."],
  calfr: ["Polpacci in punta", "Sali in punta in un secondo, scendi in tre. Mani al muro per l'equilibrio."],
  deadbug: ["Braccio e gamba lontani", "Allunga un braccio e la gamba opposta, poi cambia. La schiena resta attaccata a terra."],
  bird: ["Allungati a quattro zampe", "Braccio avanti e gamba opposta indietro. Fermo due secondi, senza ruotare il bacino."],
  plank: ["Plank", "Corpo dritto, glutei stretti. Respira: se trattieni il fiato o la pancia si gonfia, ginocchia a terra."],
  splank: ["Plank di lato, ginocchia a terra", "Gomito sotto la spalla, alza il fianco. Spalle, anche e ginocchia in linea."],
  backx: ["Alza il petto", "Pancia a terra, stacca appena il petto guardando il pavimento. Piccolo movimento, collo lungo."],
  rest: ["Lascia andare tutto", "Sdraiato, un cuscino sotto la testa. Molla mandibola, spalle e pancia."],
};
// "neck:25x2" = 25 secondi per lato; "~" = respiro guidato
const parse = (s) => s.split(" ").flatMap((x) => { const br = x[0] === "~", m = x.replace("~", "").match(/^(\w+):(\d+)(x2)?$/), [t, d] = T[m[1]]; return (m[3] ? ["da un lato", "cambia lato"] : [""]).map((side) => ({ p: m[1], t, d, side, s: +m[2], br })); });
const R = [
  { id: "respiro", c: ["sit", "sit"], icon: "🫁", name: "Respiro", why: "Per calmarti in fretta, di giorno o prima di dormire", need: "Una sedia o il letto", w: "breath", full: "~sit:300", soft: "~sit:300" },
  { id: "stretching", c: ["side", "side"], icon: "🤸", name: "Stretching facile", why: "Scioglie collo, spalle, schiena, anche e polpacci", need: "Tappetino, una sedia e un muro", w: "yoga",
    full: "neck:25x2 shoulders:40 chest:30 side:25x2 lunge:30x2 four:30x2 calf:30x2 hug:25x2", soft: "neck:25x2 shoulders:40 chest:30 side:20x2 four:30x2 calf:30x2 ball:60" },
  { id: "yoga", c: ["cat", "cat"], icon: "🧘", name: "Yoga per principianti", why: "Posizioni semplici, per una schiena meno rigida", need: "Tappetino e un cuscino", w: "yoga",
    full: "tall:60 cat:75 child:60 dog:40 sphinx:40 child:45 sway:60 rest:120", soft: "tall:60 shoulders:40 cat:75 ball:90 four:30x2 ~sit:120" },
  { id: "sera", c: ["wall", "neck"], icon: "🌙", name: "Prima di dormire", why: "Lento, per staccare dalla giornata", need: "Tappetino e un cuscino, luci basse", w: "yoga",
    full: "neck:25x2 sway:60 hug:30x2 ham:30x2 wall:90 ~rest:240", soft: "neck:25x2 shoulders:40 four:30x2 calf:30x2 ~sit:240" },
];
// 💪 forza a casa: parte leggera e cresce da sola contando le sedute fatte davvero (0-5, 6-13, da 14 in poi)
const F = [
  { id: "forzagambe", c: ["squat", "squat"], icon: "🦵", name: "Forza gambe", why: "Gambe più forti per salite, discese e corsa più economica", need: "Un muro e scarpe comode", w: "strength", warm: "stand:40 squat:30", end: "calf:25x2", rounds: [2, 3, 3], set: ["squat:35 stand:25 rlunge:25x2 stand:25 bridge:35 stand:20 calfr:35 stand:30", "squat:40 stand:20 rlunge:30x2 stand:25 bridge:40 stand:20 calfr:40 stand:30", "squat:45 stand:20 rlunge:40x2 stand:20 bridge:50 stand:15 calfr:50 stand:30"], log: (n, s) => `squat ${n}x${s[0]}s, affondi ${n * 2}x${s[1]}s, ponte ${n}x${s[2]}s, polpacci ${n}x${s[3]}s`, secs: [[35, 25, 35, 35], [40, 30, 40, 40], [45, 40, 50, 50]] },
  { id: "forzacore", c: ["plank", "plank"], icon: "🔥", name: "Forza addominali e schiena", why: "Un centro forte tiene la corsa composta anche da stanco", need: "Tappetino", w: "strength", warm: "cat:40 bridge:30", end: "child:40", rounds: [2, 3, 3], set: ["deadbug:35 rest:20 bird:25x2 rest:20 plank:15 rest:25 splank:15x2 rest:20 backx:25 rest:30", "deadbug:40 rest:20 bird:30x2 rest:15 plank:25 rest:20 splank:20x2 rest:20 backx:30 rest:30", "deadbug:50 rest:15 bird:35x2 rest:15 plank:40 rest:20 splank:30x2 rest:15 backx:35 rest:30"], log: (n, s) => `dead bug ${n}x${s[0]}s, plank ${n}x${s[1]}s, plank laterale ${n * 2}x${s[2]}s, superman ${n}x${s[3]}s, bird dog ${n * 2}x${s[4]}s`, secs: [[35, 15, 15, 25, 25], [40, 25, 20, 30, 30], [50, 40, 30, 35, 35]] },
];
const LVL = ["Livello 1 · si riparte", "Livello 2 · ci sei", "Livello 3 · forte"];
const levelOf = (log) => { const k = log.filter((x) => /^forza/.test(x.r) && Date.now() - x.s < 60 * DAY).length; return k < 6 ? 0 : k < 14 ? 1 : 2; };
const strength = (l) => F.map((x) => { const set = x.set[l], full = [x.warm, ...Array(x.rounds[l]).fill(set), x.end].join(" "); return { ...x, full, soft: full, why: `${x.why}. ${LVL[l]}: ${x.rounds[l]} giri` }; });
const WATCH = {
  cri: { name: "Fenix 7S",
    yoga: ["Premi START (in alto a destra) e scegli Yoga", "Aspetta i battiti, poi premi ancora START", "Non toccare LAP (in basso a destra)", "Alla fine premi START/STOP e scegli Salva"],
    strength: ["Premi START (in alto a destra) e scegli Forza", "Aspetta i battiti, poi premi ancora START", "Le serie dell'orologio non servono: ignorale", "Alla fine premi START/STOP e scegli Salva"],
    breath: ["Premi START (in alto a destra) e scegli Respirazione", "Di giorno scegli Coerenza, la sera Tranquillità", "Premi START e segui il ritmo dell'orologio", "Alla fine premi START/STOP e scegli Salva"] },
  giulia: { name: "Vivoactive 5",
    yoga: ["Premi il tasto in alto a destra e tocca Yoga", "Aspetta i battiti, poi premi ancora il tasto in alto", "Alla fine premi il tasto in alto e tocca Salva"],
    breath: ["Premi il tasto in alto a destra e tocca Respirazione", "Di giorno scegli Coerenza, la sera Tranquillità", "Premi il tasto in alto e segui il ritmo dell'orologio", "Alla fine premi il tasto in alto e tocca Salva"] },
};
const PAUSE = 6; // secondi per cambiare posizione
const build = (soft, who, l) => (who === "cri" ? [...strength(l || 0), ...R] : R).map((x) => { const steps = parse(soft ? x.soft : x.full); return { id: x.id, cover: x.c[soft ? 1 : 0], icon: x.icon, name: x.name, why: x.why, need: x.need, steps, pause: PAUSE, min: Math.round((steps.reduce((s, q) => s + q.s, 0) + (steps.length - 1) * PAUSE) / 60), watch: WATCH[who] ? { name: WATCH[who].name, act: x.w === "breath" ? "Respirazione" : x.w === "strength" ? "Forza" : "Yoga", steps: WATCH[who][x.w] } : null }; });
const SAFE = "Deve tirare in modo piacevole, mai far male. Respira sempre. Se una posizione dà fastidio, saltala. Con un dolore che non passa senti il medico.";
const FIT = /yoga|breath|pilates|mobility|stretch|meditation|flexib/i;

/** Unisce ogni tocco all'attività Garmin della stessa ora (una sola volta ciascuna). */
export function joinRelax(log, acts) {
  const free = (acts || []).filter((a) => a.start && FIT.test(a.type || "")), used = new Set();
  return log.map((x) => {
    const s = asUtc(romeLocal(x.s)), e = asUtc(romeLocal(x.e));
    const pool = /^forza/.test(x.r) ? (acts || []).filter((a) => a.start && /strength|fitness_equip/i.test(a.type || "")) : free;
    const c = pool.filter((a) => !used.has(a.id)).map((a) => { const p = asUtc(a.start), q = p + (a.min || 0) * 60000; return [a, Math.min(q, e) - Math.max(p, s), Math.abs(p - s)]; }).filter(([, ov, gap]) => ov > 0 || gap < 15 * 60000).sort((p, q) => p[2] - q[2])[0];
    if (c) used.add(c[0].id);
    return { ...x, d: romeDay(x.s), act: c ? c[0] : null };
  });
}
const getLog = async (env) => { const l = await env.KV.get("relax_log", "json"); return Array.isArray(l) ? l : []; };
export const relaxLog = async (env, who) => (await getLog(env)).filter((x) => x.who === who);

function effect(D, L) {
  // sera dell'esercizio → notte dopo (il Garmin la segna col giorno del risveglio); stress dello stesso giorno
  const on = new Set(L.map((x) => x.d)), first = L.length ? L.map((x) => x.d).sort()[0] : null, W = D.filter((x) => first && x.date >= add(first, -14)), facts = [];
  const cmp = (key, name, unit, tol, f, prev) => {
    const val = (x) => (x[key] == null ? null : f(x[key])), a = [], b = [];
    for (const x of W) { const v = val(x); if (v != null) (on.has(prev ? add(x.date, -1) : x.date) ? a : b).push(v); }
    if (a.length < 8 || b.length < 8) return; const p = avg(a), q = avg(b), n = (v) => String(unit === "ore" ? r1(v) : Math.round(v)).replace(".", ",");
    facts.push(Math.abs(p - q) < tol ? `${name}: per ora nessuna differenza (${n(p)}${unit ? " " + unit : ""})` : `${name}: ${n(p)}${unit ? " " + unit : ""} con gli esercizi, ${n(q)} senza`);
  };
  cmp("sleepSec", "Sonno della notte dopo", "ore", 0.3, (x) => x / 3600, true); cmp("hrv", "HRV della notte dopo", "ms", 3, (x) => x, true); cmp("stress", "Stress dello stesso giorno", "", 3, (x) => x, false);
  const need = Math.max(0, 8 - on.size);
  return { facts, need, note: facts.length ? "Due cose che capitano insieme non sono per forza causa una dell'altra: conta anche come ti senti." : need ? `Ancora ${need} ${need === 1 ? "giorno" : "giorni"} con gli esercizi e ti dico se si vede una differenza.` : "Servono ancora un po' di notti registrate per confrontare." };
}

export async function relaxApi(env, who) {
  if (!who) return { routines: build(true, ""), poses: POSES, safe: SAFE, log: [] }; // versione dei genitori: solo gli esercizi
  const g = who === "giulia" ? ["garmin2_ext", "garmin2_runs_ext"] : ["garmin_ext", "garmin_runs_ext"], [log, G, RX] = await Promise.all([relaxLog(env, who), env.KV.get(g[0], "json"), env.KV.get(g[1], "json")]);
  // anche yoga e respiro registrati solo con l'orologio, senza il tocco
  const today = romeDay(), J0 = joinRelax(log.slice(-120), G && G.activities), took = new Set(J0.map((x) => x.act && x.act.id)), off = asUtc(romeLocal(Date.now())) - Date.now();
  const J = J0.concat(((G && G.activities) || []).filter((a) => a.start && FIT.test(a.type || "") && !took.has(a.id)).map((a) => { const s = asUtc(a.start) - off; return { id: "g" + a.id, r: /breath|medit/i.test(a.type) ? "respiro" : "yoga", s, e: s + (a.min || 0) * 60000, d: a.start.slice(0, 10), act: a, watch: true }; })).sort((x, y) => x.s - y.s), X = (RX && RX.list) || {}, wd = (new Date(today + "T12:00:00Z").getUTCDay() + 6) % 7, mon = add(today, -wd);
  const items = J.slice().reverse().slice(0, 20).map((x) => {
    const r = F.find((q) => q.id === x.r) || R.find((q) => q.id === x.r) || R[0], a = x.act, q = (a && X[a.id]) || {}, m = q.more || {}, hr = ((q.chart && q.chart.hr) || []).filter((v) => v), k = Math.max(3, Math.round(hr.length / 8)), h0 = hr.length >= 12 ? Math.round(avg(hr.slice(0, k))) : null, h1 = hr.length >= 12 ? Math.round(avg(hr.slice(-k))) : null, say = [];
    if (h0 != null) say.push(h1 <= h0 - 3 ? `Battiti da ${h0} a ${h1}: ti sei calmato`.replace("ti sei calmato", "il corpo si è calmato") : `Battiti da ${h0} a ${h1}`); else if (a && a.hr) say.push(`Battiti medi ${Math.round(a.hr)}`);
    if (m.st0 != null && m.st1 != null && m.st0 >= 0 && m.st1 >= 0) say.push(`Stress da ${Math.round(m.st0)} a ${Math.round(m.st1)}`);
    if (m.respAvg) say.push(`${Math.round(m.respAvg)} respiri al minuto`);
    return { id: x.id, d: x.d, h: romeLocal(x.s).slice(11, 16), icon: r.icon, name: r.name, min: Math.max(1, Math.round(a ? a.min : (x.e - x.s) / 60000)), feel: x.feel || null, watch: !!x.watch, act: a ? String(a.id) : null, state: a ? "ok" : Date.now() - x.e < 20 * 3600000 ? "wait" : "none", say };
  });
  return { routines: build(who === "giulia", who, levelOf(log)), poses: POSES, safe: SAFE, week: new Set(J.filter((x) => x.d >= mon).map((x) => x.d)).size, goal: 3, today: J.some((x) => x.d === today), log: items, effect: effect((G && G.days) || [], J) };
}

export async function relaxEdit(env, b, who) {
  const log = await getLog(env), now = Date.now();
  if (b.op === "del") { await env.KV.put("relax_log", JSON.stringify(log.filter((x) => !(x.id === b.id && x.who === who)))); return { ok: true, msg: "Tolto" }; }
  if (b.op === "feel") { const x = log.find((q) => q.id === b.id && q.who === who); if (!x) return { ok: false, msg: "Non trovo l'esercizio" }; x.feel = Math.max(1, Math.min(3, +b.feel || 2)); await env.KV.put("relax_log", JSON.stringify(log)); return { ok: true, msg: "Segnato" }; }
  const fz = who === "cri" ? F.find((x) => x.id === b.r) : null;
  if (b.op !== "done" || !(fz || R.some((x) => x.id === b.r))) return { ok: false, msg: "Richiesta non valida" };
  const dur = Math.max(30, Math.min(3600, +b.sec || 300)) * 1000, e = now, s = e - dur;
  const same = log.find((x) => x.who === who && x.r === b.r && Math.abs(x.e - e) < 3 * 60000); // doppio clic
  if (same) return { ok: true, id: same.id, msg: "Già segnata" };
  const id = "x" + now.toString(36), l = levelOf(log.filter((x) => x.who === who));
  // la forza entra anche nel diario dei muscoli, ma solo se è stata fatta almeno per metà
  if (fz) { const tot = parse(strength(l).find((x) => x.id === fz.id).full).reduce((s, q) => s + q.s, 0), q = dur / 1000 / tot; if (q >= 0.5) await gymAdd(env, fz.log(q >= 0.9 ? fz.rounds[l] : Math.max(1, Math.round(fz.rounds[l] * q)), fz.secs[l]), "casa").catch(() => {}); }
  log.push({ id, r: b.r, who, s, e, feel: null });
  await env.KV.put("relax_log", JSON.stringify(log.slice(-800)));
  return { ok: true, id, msg: "Attività completata 👏" };
}
