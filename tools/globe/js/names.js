// Named geography: the voices of data/exile_wilderness/geography/voices.json and the ring_voices weights of
// geography/overworld.json. A stem is built from a voice's recipe; a form wraps it for the feature it names.
import { ihash } from './hash.js';

const S = (parts, chance = 1) => ({ parts, chance });

const SETTLER_FORMS = {
  sea: ['%s Sea', '%s Deeps', '%s Water'],
  coast: ['%s Strand', '%s Shore', '%s Sands', '%s Ness'],
  range: ['%s Edges', '%s Crags', '%s Mountains', '%s Raise'],
  fells: ['%s Fells', '%s Fell', '%s Heights', '%s Moor'],
  snowfield: ['%s Snows', '%s Rime', '%s Whitefield'],
  waste: ['%s Barrens', '%s Waste', '%s Scar'],
  marsh: ['%s Fens', '%s Marsh', '%s Carr', '%s Moss'],
  vale: ['%sdale', 'Vale of %s', '%s Vale', '%s Bottom'],
  wood: ['%swood', '%s Forest', '%s Holt', '%shurst'],
  downs: ['%s Downs', '%s Lea', '%s Fields', '%s Wold'],
  river: ['%sbourne', '%s Water', '%sbrook', 'River %s', '%s Beck'],
  lake: ['%smere', '%s Tarn', 'Lake %s', '%s Water'],
  peak: ['%s Pike', '%s Knott', '%s Top', '%s Beacon', 'Mount %s'],
  settlement_river: ['%sford', '%sbridge', '%s Cross'],
  settlement_lake: ['%smere', '%s Staithe', '%sby'],
  settlement_coast: ['%shythe', '%s Haven', '%smouth'],
  settlement_high: ['%scombe', '%sthwaite', '%s Edge'],
  settlement_wood: ['%sley', '%shurst', '%sden'],
  settlement_marsh: ['%sholm', '%sey', '%s Fen'],
  settlement: ['%sby', '%sham', '%sthorpe', '%sstead', '%swick', '%ston'],
};

export const VOICES = {
  settler: {
    stem: [
      S(['Ash', 'Brack', 'Cold', 'Thorn', 'Fen', 'Marl', 'Hollin', 'Stan', 'Elder', 'Rook', 'Kettle', 'Wynd', 'Harrow', 'Oak', 'Salt', 'Mill', 'Bram', 'Cinder', 'Dun', 'Grey', 'Heron', 'Lark', 'Rush', 'Sedge', 'Yarrow', 'Alder', 'Birk', 'Black', 'Hazel', 'Ling', 'Rowan', 'Wether', 'Stone', 'Crow', 'Whin', 'Rede', 'Swale', 'Otter']),
      S(['wether', 'thorn', 'ling', 'stone', 'barrow', 'dun', 'hart', 'moss', 'wynd', 'low'], 0.35),
    ],
    place: [
      S(['Ash', 'Cold', 'Brack', 'Fen', 'Holl', 'Stone', 'Thorn', 'Wether', 'Grey', 'Mill', 'Rook', 'Elder']),
      S(['ford', 'holm', 'wick', 'stead', 'mere', 'by', 'ridge', 'fall', 'hollow', 'watch', 'cote', 'ley']),
    ],
    forms: SETTLER_FORMS,
  },
  starwatch: {
    stem: [
      S(['Ael', 'Ser', 'Lum', 'Ys', 'Ori', 'Sel', 'Nae', 'Thal', 'Ves', 'Eir', 'Caer', 'Ama']),
      S(['a', 'e', 'ia', 'ae', 'il', 'en', 'ar', 'ou'], 0.45),
      S(['wen', 'is', 'ion', 'eth', 'ara', 'ys', 'ael', 'iel', 'or', 'une']),
    ],
    forms: {
      sea: ['Sea of %s', '%s Deep'],
      coast: ['%s Shore', 'Strand of %s'],
      range: ['%s Spires', 'Heights of %s', '%s Range'],
      fells: ['%s Uplands', 'High %s', '%s Rise'],
      snowfield: ['%s Snows', 'White %s'],
      waste: ['%s Waste', 'Empty %s'],
      marsh: ['%s Mire', 'Mere of %s'],
      vale: ['Vale of %s', '%s Vale'],
      wood: ['%s Wood', 'Groves of %s'],
      downs: ['%s Plain', 'Fields of %s'],
      river: ['%s', 'River %s'],
      lake: ['Lake %s', 'Mirror of %s'],
      peak: ['Mount %s', '%s Spire', 'Watch of %s'],
    },
  },
  artificer: {
    stem: [
      S(['Aur', 'Vel', 'Cass', 'Tor', 'Brax', 'Hel', 'Ostr', 'Var', 'Quel', 'Desm', 'Cor', 'Ith']),
      S(['a', 'e', 'i', 'o', 'an', 'er', 'is', 'ul', 'or'], 0.55),
      S(['ium', 'ara', 'ex', 'ant', 'ion', 'us', 'ith', 'orum', 'ae', 'ent']),
    ],
    forms: {
      sea: ['%s Sea', 'Mare %s'],
      coast: ['%s Littoral', '%s Shore'],
      range: ['%s Massif', '%s Range'],
      fells: ['%s Plateau', '%s Heights'],
      snowfield: ['%s Icefield', '%s Glacis'],
      waste: ['%s Flats', '%s Basin'],
      marsh: ['%s Sump', '%s Bog'],
      vale: ['%s Valley', '%s Cut'],
      wood: ['%s Forest', '%s Wood'],
      downs: ['%s Plain', '%s Steppe'],
      river: ['%s', '%s Channel'],
      lake: ['Lake %s', '%s Basin'],
      peak: ['Mount %s', '%s Point', '%s Summit'],
    },
  },
  hollowed: {
    stem: [
      S(['Gh', 'Vrak', 'Mor', 'Skarr', 'Ul', 'Dread', 'Khor', 'Nax', 'Grim', 'Vex', 'Thur', 'Zul']),
      S(['a', 'o', 'u', 'ag', 'ok', 'ur'], 0.5),
      S(['gath', 'mok', 'rak', 'doth', 'kul', 'gorr', 'nath', 'zir', 'vek', 'thar']),
    ],
    forms: {},
  },
};

/** Which culture names the land in each ring, by weight (index BEYOND is 'default'). */
export const RING_VOICES = [
  { settler: 1 },
  { settler: 3, starwatch: 1 },
  { settler: 2, starwatch: 1, artificer: 1 },
  { artificer: 2, starwatch: 1, settler: 1 },
  { starwatch: 2, artificer: 2 },
  { starwatch: 1, artificer: 1 },
];

/** A namer for one seed: every name it hands out is distinct. */
export function makeNamer(s) {
  const used = new Set();

  const pick = (list, h) => list[Math.floor(h * list.length) % list.length];

  function voiceFor(ring, x, z) {
    const weights = RING_VOICES[Math.min(ring, RING_VOICES.length - 1)];
    const total = Object.values(weights).reduce((a, b) => a + b, 0);
    let h = ihash(s, x, z, 7001) * total;
    for (const [v, w] of Object.entries(weights)) {
      if ((h -= w) < 0) return v;
    }
    return 'settler';
  }

  function build(recipe, x, z, salt) {
    let out = '';
    recipe.forEach((slot, i) => {
      if (slot.chance < 1 && ihash(s, x, z, salt + 31 * i + 1) >= slot.chance) return;
      out += pick(slot.parts, ihash(s, x, z, salt + 31 * i + 2));
    });
    return out;
  }

  /** Glues a stem into a form, tidying a doubled letter at the seam. */
  function apply(form, stem) {
    const at = form.indexOf('%s');
    const after = form.slice(at + 2);
    let st = stem;
    if (after && /^[a-z]/.test(after) && st.slice(-1).toLowerCase() === after[0]) st = st.slice(0, -1);
    return form.slice(0, at) + st + after;
  }

  function formsOf(voice, kind) {
    return VOICES[voice].forms[kind] || SETTLER_FORMS[kind] || ['%s'];
  }

  /** A distinct name for a feature of `kind` at (x, z), in `voice`; returns {name, stem}. */
  function name(voice, kind, x, z, stemOverride) {
    for (let tries = 0; tries < 12; tries++) {
      const salt = 9000 + tries * 211;
      const stem = stemOverride || build(VOICES[voice].stem, x, z, salt);
      const form = pick(formsOf(voice, kind), ihash(s, x, z, salt + 97));
      const full = apply(form, stem);
      if (!used.has(full)) {
        used.add(full);
        return { name: full, stem };
      }
      if (stemOverride && tries > 2) stemOverride = null;
    }
    const stem = build(VOICES[voice].stem, x + 1, z - 1, 7777);
    const full = `${apply(pick(formsOf(voice, kind), 0.5), stem)} ${used.size}`;
    used.add(full);
    return { name: full, stem };
  }

  /** A landmark's own place word: its culture's 'place' recipe, or its stem when the voice has none. */
  function place(voice, x, z) {
    const v = VOICES[voice];
    return build(v.place || v.stem, x, z, 4400);
  }

  return { voiceFor, name, place, apply };
}
