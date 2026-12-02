// Exile Core's name engine, ported (libs/exile-rules/.../names; docs/naming.md): a culture's part is drawn from lists,
// syllables, Markov chains, words derived from another part, and mixes of these. Land and places need no phonetic
// generator, so that kind is not ported. Pure: the same rng draws the same word (not the bits the game draws).

const TRIES = 12; // a whole word is redrawn until it reads as a name
const CHAIN_TRIES = 24;
const MAX_DEPTH = 8;
const vowel = (c) => 'aeiouy'.includes(c.toLowerCase());

/** A seeded source of doubles in [0, 1). */
export function rng(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = Math.imul(a ^ (a >>> 15), a | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** Words by weight: a list (all equal) or an object of word: weight. */
function weighted(j) {
  const pairs = (Array.isArray(j) ? j.map((w) => [w, 1]) : Object.entries(j)).filter(([, w]) => w > 0);
  return weigh(pairs);
}

function weigh(pairs) {
  let sum = 0;
  const cumulative = pairs.map(([, w]) => (sum += w));
  return (r) => {
    const at = r() * sum;
    return pairs[cumulative.findIndex((c) => c > at)][0];
  };
}

export const capitalise = (s) => s.charAt(0).toUpperCase() + s.slice(1);

/** Joins two parts, dropping a doubled letter at the seam where it would read wrong (Mill + ley). */
export function glue(a, b) {
  if (!a || !b) return a + b;
  const last = a.at(-1).toLowerCase();
  const doubled = a.length > 1 && a.at(-2).toLowerCase() === last;
  return last === b[0].toLowerCase() && (doubled || vowel(last)) ? a + b.slice(1) : a + b;
}

/** No letter three times running; a run of four or more vowels keeps its first and last. */
export const collapse = (s) => s.replace(/([a-z])\1\1+/gi, '$1$1').replace(/([aeiou])[aeiou]{2,}([aeiou])/gi, '$1$2');

/** Puts a word into a pattern at %s; an ending glued to it ("%sford") goes through `join`. */
export function apply(pattern, word, join = glue) {
  const at = pattern.indexOf('%s');
  if (at < 0) return pattern;
  const after = pattern.slice(at + 2);
  return collapse(pattern.slice(0, at) + (/^[a-z]/i.test(after) ? join(word, after) : word + after));
}

/** Spelling.ok: letters with an inner apostrophe or hyphen, sayable, within the limits, holding no denied piece. */
function speller({ deny = [], min_length: min = 2, max_length: max = 14 }) {
  const denied = deny.map((d) => d.toLowerCase()).filter((d) => d.trim());
  const wordOk = (word) => {
    if (!/^[A-Za-z]+(['-][A-Za-z]+)*$/.test(word)) return false;
    const lower = word.replace(/['-]/g, '').toLowerCase();
    if (denied.some((d) => lower.includes(d)) || lower.length > max) return false;
    if (lower.length < min && !/^[a-z]/.test(word)) return false;
    const sounds = lower.replace(/th|gh|sh|ch|ck|ph|wh|ng|qu/g, 'C');
    return !/[aeiouy]{4}|[^aeiouy]{5}/.test(sounds) && !/([a-z])\1\1/.test(lower);
  };
  return (name) => name.trim() !== '' && name.trim().split(/ +/).every(wordOk);
}

function markov(words, { order = 2, min = 3, max = 10, novel = true }) {
  const corpus = words.filter((w) => w.trim() && !w.includes(' '));
  const known = new Set(corpus.map((w) => w.toLowerCase()));
  const counts = new Map();
  for (const w of corpus) {
    const padded = '^'.repeat(order) + w.toLowerCase() + '$';
    for (let i = order; i < padded.length; i++) {
      const key = padded.slice(i - order, i);
      if (!counts.has(key)) counts.set(key, {});
      counts.get(key)[padded[i]] = (counts.get(key)[padded[i]] || 0) + 1;
    }
  }
  const next = new Map([...counts].map(([k, v]) => [k, weighted(v)]));
  return (r) => {
    for (let t = 0; t < CHAIN_TRIES; t++) {
      let out = '';
      let key = '^'.repeat(order);
      while (out.length <= max && next.has(key)) {
        const c = next.get(key)(r);
        if (c === '$') break;
        out += c;
        key = key.slice(1) + c;
      }
      if (out.length >= min && out.length <= max && !(novel && known.has(out))) return capitalise(out);
    }
    return corpus[Math.floor(r() * corpus.length)];
  };
}

/** A culture file's words: word(part, r), '' when it lacks the part. `peoples` is peoples.json (the spelling rules). */
export function makeCulture(json, peoples) {
  const ok = speller(peoples);
  const compiled = new Map();
  const corpus = (ref) => [ref].flat().flatMap((name) => {
    if (!json.corpora[name]) throw new Error(`no corpus '${name}'`);
    return json.corpora[name];
  });

  function gen(j) {
    if (Array.isArray(j) || !j.kind) return weighted(j);
    switch (j.kind) {
      case 'list':
        return weighted(j.corpus ? corpus(j.corpus) : j.names);
      case 'syllabic': {
        const slots = j.slots.map((s) => ({ parts: weighted(s.parts), chance: s.chance ?? 1 }));
        return (r) => {
          let out = '';
          for (const s of slots) if (s.chance >= 1 || r() < s.chance) out = glue(out, s.parts(r));
          return capitalise(collapse(out));
        };
      }
      case 'markov':
        return markov(j.corpus ? corpus(j.corpus) : j.names, j);
      case 'derived': {
        const forms = weighted(j.forms);
        return (r, depth) => {
          const w = draw(j.from, r, depth + 1);
          return w && apply(forms(r), w);
        };
      }
      case 'mix': {
        const of = weigh(j.of.map((g) => [gen(g), g.weight ?? 1]));
        return (r, depth) => of(r)(r, depth);
      }
      default:
        throw new Error(`naming kind '${j.kind}' is not ported`);
    }
  }

  function draw(part, r, depth) {
    if (!json.parts[part] || depth > MAX_DEPTH) return '';
    if (!compiled.has(part)) compiled.set(part, gen(json.parts[part]));
    let w = '';
    // Only the outermost word retries: a nested part is redrawn with its parent.
    for (let i = 0; i < (depth <= 1 ? TRIES : 1); i++) {
      w = compiled.get(part)(r, depth).trim();
      if (ok(w)) return w;
    }
    return w;
  }

  return { word: (part, r) => draw(part, r, 1) };
}
