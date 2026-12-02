// Named geography, from the pack's own data: the forms of geography/voices.json, the ring_voices weights of
// geography/overworld.json, and the words of Exile Core's cultures (a stem is a culture's `land` part, a landmark's
// place its `place` part, as world/places/PeopleWords has it). Read from the source tree, so this runs in Node only.
import { readFileSync } from 'node:fs';
import { ihash } from './hash.js';
import { RINGS } from './rings.js';
import { apply as fill, capitalise, glue, makeCulture, rng } from './naming.js';

const MODS = new URL('../../../mods/', import.meta.url);
const read = (path) => JSON.parse(readFileSync(new URL(path, MODS), 'utf8'));
const GEOGRAPHY = 'exile-wilderness/src/main/resources/data/exile_wilderness/geography/';
const NAMING = 'exile-core/src/main/resources/data/exile_core/exile/naming/';

const { voices: VOICES, fallback: FALLBACK } = read(`${GEOGRAPHY}voices.json`);
const BY_RING = read(`${GEOGRAPHY}overworld.json`).ring_voices;
const PEOPLES = read(`${NAMING}peoples.json`);
const CULTURES = Object.fromEntries(Object.keys(VOICES).map((id) => [id, makeCulture(read(`${NAMING}cultures/${id}.json`), PEOPLES)]));

const TRIES = 48; // NameBook's: draws before a taken name is set apart with a numeral
const NUMERALS = ['II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII', 'IX', 'X'];
const GLUED_MAX = 12; // Voice's: a longer glued name is set apart, when its ending can stand as a word
const SHORT_MAX = 10; // a longer one leaves off an ending too short to stand as a word
const STANDALONE = 4;

/** Glues an ending on, sets it apart or leaves it off when too long: Ashton, Witchridge Dale, Silverhallow. */
function join(stem, after) {
  const end = /^[a-z]+/i.exec(after)[0].length;
  const length = stem.length + end;
  if (end >= STANDALONE) return length > GLUED_MAX ? `${stem} ${capitalise(after)}` : glue(stem, after);
  return length > SHORT_MAX ? stem + after.slice(end) : glue(stem, after);
}

/** How names compare: case, spacing and hyphens aside. */
const keyOf = (name) => name.toLowerCase().replace(/[\s-]+/g, ' ').trim();

/** A namer for one seed: every name it hands out is distinct. */
export function makeNamer(s) {
  const used = new Set();
  const pick = (list, h) => list[Math.floor(h * list.length) % list.length];
  const word = (voice, part, x, z, salt) => CULTURES[voice].word(part, rng(Math.floor(ihash(s, x, z, salt) * 4294967296)));

  function voiceFor(ring, x, z) {
    const weights = BY_RING[RINGS[ring]?.id] || BY_RING.default;
    const total = Object.values(weights).reduce((a, b) => a + b, 0);
    let h = ihash(s, x, z, 7001) * total;
    for (const [v, w] of Object.entries(weights)) {
      if ((h -= w) < 0) return v;
    }
    return FALLBACK;
  }

  const formsOf = (voice, kind) => VOICES[voice].forms?.[kind] || VOICES[FALLBACK].forms[kind] || ['%s'];

  function claim(name) {
    const key = keyOf(name);
    if (used.has(key)) return false;
    used.add(key);
    return true;
  }

  /** A distinct name for a feature of `kind` at (x, z), in `voice`, on a stem of its own or the one given first. */
  function name(voice, kind, x, z, given) {
    let first = null;
    for (let tries = 0; tries < TRIES; tries++) {
      const salt = 9000 + tries * 211;
      const stem = given && tries < 4 ? given : word(voice, 'land', x, z, salt);
      const full = fill(pick(formsOf(voice, kind), ihash(s, x, z, salt + 97)), stem, join);
      first ||= { name: full, stem };
      if (claim(full)) return { name: full, stem };
    }
    for (let i = 0; ; i++) {
      const full = `${first.name} ${NUMERALS[i] || i + 2}`;
      if (claim(full)) return { name: full, stem: first.stem };
    }
  }

  /** A landmark's own place word. */
  const place = (voice, x, z) => word(voice, 'place', x, z, 4400);

  return { voiceFor, name, place };
}
