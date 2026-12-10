//! Culture and language, a tier-4 standard pack with no setting. A culture is a vector of traits, each from -1,000
//! to 1,000. Each year its traits drift a little; neighbours who meet pull toward each other; a culture that has
//! drifted far from where it began splits off a new one, whose language takes a new sound change. Names are
//! handles (a culture and an index): a renderer turns a handle into text with a grammar of syllables and the
//! language's sound changes, data the setting supplies, so no generator ever writes free text (paper rule 8).
//!
//! Laws (draft, T4): traits stay within bounds; contact never pushes two cultures apart; a name is a pure function of
//! its handle, the grammar and the sound changes.
#![forbid(unsafe_code)]

use annal_det::{Hash, Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};

pub const CULTURE: u32 = 1300;
pub const SPLIT: u32 = 1301;
pub const NAMED: u32 = 1302;

pub const R_CULTURE: u32 = 1;
pub const R_PLACE: u32 = 2;
pub const R_PARENT: u32 = 3;
pub const R_THING: u32 = 4;

pub const TRAITS: usize = 6;
pub const BOUND: i32 = 1_000;
/// How far from its starting point a culture drifts before it splits.
pub const SPLIT_AT: i32 = 1_500;

pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(CULTURE, "culture.snapshot", &[(R_CULTURE, "culture"), (R_PLACE, "place")]),
        Kind::new(SPLIT, "culture.split", &[(R_CULTURE, "culture"), (R_PLACE, "place"), (R_PARENT, "parent")]),
        Kind::new(NAMED, "culture.named", &[(R_CULTURE, "culture"), (R_THING, "thing")]),
    ]
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Culture {
    pub id: u64,
    pub traits: [i32; TRAITS],
    /// Where it began: a split is measured from here.
    pub origin: [i32; TRAITS],
    /// The sound changes its language has taken, as indexes into the grammar's list.
    pub changes: Vec<u32>,
}

pub fn distance(a: &[i32; TRAITS], b: &[i32; TRAITS]) -> i32 {
    a.iter().zip(b).map(|(x, y)| (x - y).abs()).sum()
}

impl Culture {
    pub fn seeded(id: u64, s: Stream, counter: u64) -> Culture {
        let traits = std::array::from_fn(|i| s.below(counter * 8 + i as u64, 2 * BOUND as u64 + 1) as i32 - BOUND);
        Culture { id, traits, origin: traits, changes: Vec::new() }
    }

    /// A year's drift: each trait moves up to `step` either way.
    pub fn drift(&mut self, s: Stream, counter: u64, step: i32) {
        for (i, t) in self.traits.iter_mut().enumerate() {
            *t = (*t + s.below(counter * 8 + i as u64, 2 * step as u64 + 1) as i32 - step).clamp(-BOUND, BOUND);
        }
    }

    /// Contact with `other`: each trait moves a sixteenth of the way toward it.
    pub fn meet(&mut self, other: &[i32; TRAITS]) {
        for (t, o) in self.traits.iter_mut().zip(other) {
            *t += (o - *t) / 16;
        }
    }

    /// Whether it has drifted far enough to split.
    pub fn ripe(&self) -> bool {
        distance(&self.traits, &self.origin) > SPLIT_AT
    }

    /// The culture that splits off: same traits, a new start, and one more sound change, drawn from `of` choices.
    pub fn split(&self, id: u64, s: Stream, counter: u64, of: u32) -> Culture {
        let mut changes = self.changes.clone();
        if of > 0 {
            changes.push(s.below(counter, u64::from(of)) as u32);
        }
        Culture { id, traits: self.traits, origin: self.traits, changes }
    }

    fn body(&self) -> Value {
        Value::List(vec![Value::List(self.traits.iter().map(|&t| Value::Int(i64::from(t))).collect()), Value::List(self.changes.iter().map(|&c| Value::Int(i64::from(c))).collect())])
    }
}

pub fn snapshot(schema: &Schema, lane: &mut Lane, time: u32, c: &Culture, place: u64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    Ok(lane.propose(Proposal::new(CULTURE, time, vec![(R_CULTURE, c.id), (R_PLACE, place)], causes, schema.write(CULTURE, c.body())?)))
}

pub fn split_off(schema: &Schema, lane: &mut Lane, time: u32, child: &Culture, parent: u64, place: u64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    Ok(lane.propose(Proposal::new(SPLIT, time, vec![(R_CULTURE, child.id), (R_PLACE, place), (R_PARENT, parent)], causes, schema.write(SPLIT, child.body())?)))
}

/// A thing is given a name: the handle (culture, index) and nothing else.
pub fn name(schema: &Schema, lane: &mut Lane, time: u32, culture: u64, thing: u64, index: u64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    Ok(lane.propose(Proposal::new(NAMED, time, vec![(R_CULTURE, culture), (R_THING, thing)], causes, schema.write(NAMED, Value::List(vec![Value::Int(index as i64)]))?)))
}

/// A grammar of names, supplied by the setting as data: syllable parts, how many syllables, and the sound changes a
/// language may take (each replaces every `from` with `to`, applied in the order the language took them).
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Grammar {
    pub onsets: Vec<String>,
    pub nuclei: Vec<String>,
    pub codas: Vec<String>,
    pub syllables: (u32, u32),
    pub changes: Vec<(String, String)>,
}

impl Grammar {
    pub fn from_value(v: &Value) -> Option<Grammar> {
        let Value::List(f) = v else { return None };
        let texts = |v: &Value| match v {
            Value::List(l) => l.iter().map(|t| if let Value::Text(s) = t { Some(s.clone()) } else { None }).collect::<Option<Vec<String>>>(),
            _ => None,
        };
        let [onsets, nuclei, codas, Value::Int(lo), Value::Int(hi), Value::List(changes)] = f.as_slice() else { return None };
        let changes = changes.iter().map(|c| texts(c).filter(|p| p.len() == 2).map(|p| (p[0].clone(), p[1].clone()))).collect::<Option<Vec<_>>>()?;
        let g = Grammar { onsets: texts(onsets)?, nuclei: texts(nuclei)?, codas: texts(codas)?, syllables: (u32::try_from(*lo).ok()?, u32::try_from(*hi).ok()?), changes };
        (!g.onsets.is_empty() && !g.nuclei.is_empty() && !g.codas.is_empty() && 0 < g.syllables.0 && g.syllables.0 <= g.syllables.1).then_some(g)
    }
}

/// The text of name `index` in `culture`'s language: a pure function of the handle, the grammar, the language's
/// sound changes and the world's seed.
pub fn render(g: &Grammar, seed: u64, culture: &Culture, index: u64) -> String {
    let s = Stream::new(seed, culture.id).child(index);
    let count = g.syllables.0 + s.below(0, u64::from(g.syllables.1 - g.syllables.0 + 1)) as u32;
    let mut text = String::new();
    for i in 0..u64::from(count) {
        let pick = |list: &[String], c: u64| list[s.below(c, list.len() as u64) as usize].clone();
        text.push_str(&pick(&g.onsets, 10 + 3 * i));
        text.push_str(&pick(&g.nuclei, 11 + 3 * i));
        text.push_str(&pick(&g.codas, 12 + 3 * i));
    }
    for &c in &culture.changes {
        if let Some((from, to)) = g.changes.get(c as usize).filter(|(from, _)| !from.is_empty()) {
            text = text.replace(from.as_str(), to);
        }
    }
    text
}

/// A neutral grammar for tests and vectors; a setting brings its own.
pub fn sample_grammar() -> Grammar {
    let l = |s: &str| s.split(' ').map(str::to_owned).collect::<Vec<_>>();
    Grammar { onsets: l("k t m r s v"), nuclei: l("a e i o u"), codas: l(" n l"), syllables: (2, 3), changes: vec![("k".into(), "h".into()), ("a".into(), "o".into()), ("t".into(), "d".into()), ("n".into(), "m".into())] }
}

/// The pack's vectors: thirty seeded cultures over three centuries of drift and contact, their splits, and a few
/// names each, one line per event.
pub fn vectors() -> String {
    let g = sample_grammar();
    let mut cultures: Vec<Culture> = (0..30u64).map(|i| Culture::seeded(i, Stream::new(0xC0, 0), i)).collect();
    let mut out = String::new();
    let mut next = 30u64;
    for year in 0..300u64 {
        for i in 0..cultures.len() {
            let s = Stream::new(0xC0, 1).child(year);
            cultures[i].drift(s, i as u64, 25);
            let other = cultures[(i + 1) % cultures.len()].traits;
            cultures[i].meet(&other);
            if cultures[i].ripe() {
                let child = cultures[i].split(next, s, 1_000 + i as u64, g.changes.len() as u32);
                out.push_str(&format!("{year} split {} -> {} {:?} {}\n", cultures[i].id, child.id, child.changes, render(&g, 7, &child, 0)));
                cultures[i] = child;
                next += 1;
            }
        }
    }
    for c in &cultures {
        out.push_str(&format!("{} {:?} {} {}\n", c.id, c.traits, render(&g, 7, c, 1), render(&g, 7, c, 2)));
    }
    out
}

pub fn vectors_digest() -> Hash {
    Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn traits_stay_in_bounds_and_contact_never_pushes_apart() {
        for case in 0..200u64 {
            let s = Stream::new(3, case);
            let mut a = Culture::seeded(1, s, 0);
            let b = Culture::seeded(2, s, 1);
            for year in 0..100u64 {
                a.drift(s.child(year), 0, 60);
                assert!(a.traits.iter().all(|t| t.abs() <= BOUND));
                let before = distance(&a.traits, &b.traits);
                a.meet(&b.traits);
                assert!(distance(&a.traits, &b.traits) <= before);
            }
        }
    }

    #[test]
    fn names_are_pure_and_a_split_language_sounds_different() {
        let g = Grammar::from_value(&Value::List(vec![
            Value::List(vec![Value::Text("k".into())]),
            Value::List(vec![Value::Text("a".into())]),
            Value::List(vec![Value::Text(String::new())]),
            Value::Int(2),
            Value::Int(2),
            Value::List(vec![Value::List(vec![Value::Text("k".into()), Value::Text("h".into())])]),
        ]))
        .unwrap();
        let mother = Culture { id: 5, traits: [0; TRAITS], origin: [0; TRAITS], changes: vec![] };
        assert_eq!(render(&g, 1, &mother, 3), "kaka");
        let daughter = mother.split(6, Stream::new(1, 1), 0, 1);
        assert_eq!(render(&g, 1, &Culture { id: 5, ..daughter.clone() }, 3), "haha");
        let sample = sample_grammar();
        assert_eq!(render(&sample, 9, &mother, 1), render(&sample, 9, &mother, 1));
        assert!(Grammar::from_value(&Value::Nil).is_none());
    }

    /// Rewrite after a deliberate change of rules with `ANNAL_BLESS=1 cargo test -p annal-std-culture`.
    #[test]
    fn the_vectors_hold() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/vectors.txt");
        let now = vectors();
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(path, &now).unwrap();
        }
        assert_eq!(std::fs::read_to_string(path).expect("vectors.txt (bless with ANNAL_BLESS=1)"), now);
        assert!(now.contains("split"), "three centuries see a split");
    }
}
