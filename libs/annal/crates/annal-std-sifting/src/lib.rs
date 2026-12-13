//! Sifting, a tier-4 standard pack with no setting: story sifting in the manner of Winnow (Kreminski, Dickinson and
//! Mateas, AIIDE 2021). A **pattern** is a sequence of steps, each an event of a kind whose roles bind variables; a
//! step may require that the previous match of an earlier step be among its causes, and a pattern may have to finish
//! within a span of time. The [`Sifter`] keeps **partial matches** and advances them as each row arrives, so a year's
//! rows cost what they touch, not the whole record. A finished match is a **digest**: the rows it matched, which a
//! renderer turns into prose through handles, never free text.
//!
//! A partial match that finishes is spent, so each story is told once, by the first row that ends it.
//!
//! A **temperament** is data: which patterns a world cares about and how much, and how many digests an era surfaces.
//!
//! Laws (draft, T4): feeding rows one at a time or in batches finds the same digests; a digest's rows match its
//! pattern's steps in order.
#![forbid(unsafe_code)]

use annal_det::{Hash, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use annal_store::Row;
use std::collections::{BTreeMap, HashMap};

pub const DIGEST: u32 = 2300;
pub const PATTERN: u32 = 1;

pub fn kinds() -> Vec<Kind> {
    vec![Kind::new(DIGEST, "sifting.digest", &[(PATTERN, "pattern")])]
}

/// The most variables a pattern binds.
pub const VARS: usize = 8;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Step {
    pub kind: u32,
    /// (role, variable): the row's entity in that role binds, or must equal, the variable.
    pub binds: Vec<(u32, usize)>,
    /// An earlier step whose row must be among this row's causes.
    pub after: Option<usize>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Pattern {
    pub name: String,
    pub steps: Vec<Step>,
    /// The longest time from the first step's row to the last's, if bounded.
    pub within: Option<u32>,
    /// Variable names, by index.
    pub vars: Vec<String>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct PatternError {
    pub line: usize,
    pub what: String,
}

/// Reads patterns from text, kinds and roles by name against `schema`:
///
/// ```text
/// pattern debt_war_won within 6720
///   economy.lent lender=L borrower=B
///   economy.defaulted after 0 lender=L borrower=B
///   polity.war after 1 attacker=L defender=B
///   polity.conquered after 2 taker=L loser=B
/// ```
pub fn patterns(schema: &Schema, text: &str) -> Result<Vec<Pattern>, PatternError> {
    let mut out: Vec<Pattern> = Vec::new();
    for (n, line) in text.lines().enumerate().map(|(n, l)| (n + 1, l.trim())) {
        let err = |what: String| PatternError { line: n, what };
        if line.is_empty() || line.starts_with('#') {
            continue;
        }
        let words: Vec<&str> = line.split_whitespace().collect();
        if words[0] == "pattern" {
            let name = words.get(1).ok_or_else(|| err("a pattern's name".into()))?.to_string();
            let within = match words.get(2..) {
                Some(["within", t]) => Some(t.parse().map_err(|_| err("a span of time".into()))?),
                Some([]) | None => None,
                _ => return Err(err("`within N` or nothing".into())),
            };
            out.push(Pattern { name, steps: Vec::new(), within, vars: Vec::new() });
            continue;
        }
        let p = out.last_mut().ok_or_else(|| err("a step before any pattern".into()))?;
        let kind: &Kind = schema.named(words[0]).ok_or_else(|| err(format!("no kind {}", words[0])))?;
        let mut step = Step { kind: kind.id, binds: Vec::new(), after: None };
        let mut i = 1;
        while i < words.len() {
            if words[i] == "after" {
                let k: usize = words.get(i + 1).and_then(|w| w.parse().ok()).ok_or_else(|| err("`after N`".into()))?;
                if k >= p.steps.len() {
                    return Err(err(format!("after {k}: no such earlier step")));
                }
                step.after = Some(k);
                i += 2;
                continue;
            }
            let (role, var) = words[i].split_once('=').ok_or_else(|| err(format!("`role=VAR`, not {}", words[i])))?;
            let role = kind.roles.iter().find(|(_, n)| n == role).map(|(id, _)| *id).ok_or_else(|| err(format!("{} has no role {role}", kind.name)))?;
            let v = match p.vars.iter().position(|x| x == var) {
                Some(v) => v,
                None if p.vars.len() < VARS => {
                    p.vars.push(var.to_string());
                    p.vars.len() - 1
                }
                None => return Err(err(format!("more than {VARS} variables"))),
            };
            step.binds.push((role, v));
            i += 1;
        }
        p.steps.push(step);
    }
    if let Some(p) = out.iter().find(|p| p.steps.is_empty()) {
        return Err(PatternError { line: 0, what: format!("pattern {} has no steps", p.name) });
    }
    Ok(out)
}

/// A finished match: the pattern, the rows of its steps in order, and the variables' entities.
#[derive(Clone, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub struct Digest {
    pub pattern: usize,
    pub seqs: Vec<u64>,
    pub vars: Vec<Option<u64>>,
    pub time: u32,
}

#[derive(Clone, Debug)]
struct Partial {
    seqs: Vec<u64>,
    vars: [Option<u64>; VARS],
    start: u32,
}

/// Incremental matching: partial matches by pattern, indexed by the kind their next step wants.
pub struct Sifter {
    pub patterns: Vec<Pattern>,
    partials: Vec<Vec<Partial>>,
    /// Kind -> (pattern, step) pairs that want it.
    wants: HashMap<u32, Vec<(usize, usize)>>,
    /// The most partial matches kept for a pattern; the oldest go first.
    pub cap: usize,
    pub seen: u64,
}

impl Sifter {
    pub fn new(patterns: Vec<Pattern>) -> Sifter {
        let mut wants: HashMap<u32, Vec<(usize, usize)>> = HashMap::new();
        for (p, pat) in patterns.iter().enumerate() {
            for (s, st) in pat.steps.iter().enumerate() {
                wants.entry(st.kind).or_default().push((p, s));
            }
        }
        let n = patterns.len();
        Sifter { patterns, partials: vec![Vec::new(); n], wants, cap: 4_096, seen: 0 }
    }

    fn fits(step: &Step, row: &Row, vars: &mut [Option<u64>; VARS], seqs: &[u64]) -> bool {
        if let Some(k) = step.after {
            if !row.causes.contains(&seqs[k]) {
                return false;
            }
        }
        for &(role, v) in &step.binds {
            let Some(&(_, e)) = row.roles.iter().find(|(r, _)| *r == role) else { return false };
            match vars[v] {
                Some(x) if x != e => return false,
                _ => vars[v] = Some(e),
            }
        }
        true
    }

    /// Takes one row; returns the digests it finishes.
    pub fn feed(&mut self, row: &Row) -> Vec<Digest> {
        self.seen += 1;
        let mut done = Vec::new();
        let Some(wanted) = self.wants.get(&row.kind) else { return done };
        for &(p, s) in wanted {
            let pat = &self.patterns[p];
            let mut grown = Vec::new();
            let mut used = Vec::new();
            if s == 0 {
                let mut vars = [None; VARS];
                if Self::fits(&pat.steps[0], row, &mut vars, &[]) {
                    grown.push(Partial { seqs: vec![row.seq], vars, start: row.time });
                }
            } else {
                for (i, part) in self.partials[p].iter().enumerate().filter(|(_, q)| q.seqs.len() == s) {
                    if pat.within.is_some_and(|w| row.time > part.start + w) {
                        continue;
                    }
                    let mut vars = part.vars;
                    if Self::fits(&pat.steps[s], row, &mut vars, &part.seqs) {
                        let mut seqs = part.seqs.clone();
                        seqs.push(row.seq);
                        grown.push(Partial { seqs, vars, start: part.start });
                        if s + 1 == pat.steps.len() {
                            used.push(i);
                        }
                    }
                }
            }
            // A partial match that finishes is spent: its story is told once, by the first row that ends it.
            for i in used.into_iter().rev() {
                self.partials[p].remove(i);
            }
            for g in grown {
                if g.seqs.len() == pat.steps.len() {
                    done.push(Digest { pattern: p, seqs: g.seqs, vars: g.vars[..pat.vars.len()].to_vec(), time: row.time });
                } else {
                    self.partials[p].push(g);
                }
            }
        }
        // Forget partials that can no longer finish in time, and the oldest past the cap.
        for (p, parts) in self.partials.iter_mut().enumerate() {
            if let Some(w) = self.patterns[p].within {
                parts.retain(|q| row.time <= q.start + w);
            }
            if parts.len() > self.cap {
                parts.drain(..parts.len() - self.cap);
            }
        }
        done
    }

    /// Feeds rows in order.
    pub fn feed_all(&mut self, rows: &[Row]) -> Vec<Digest> {
        rows.iter().flat_map(|r| self.feed(r)).collect()
    }

    pub fn partial_count(&self) -> usize {
        self.partials.iter().map(Vec::len).sum()
    }
}

/// How a world's history is told: which patterns matter and how much, and how many digests an era surfaces.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Temperament {
    pub name: String,
    /// Pattern name -> weight; a pattern not named is not surfaced.
    pub weights: BTreeMap<String, u32>,
    pub per_era: usize,
}

impl Temperament {
    /// The digests an era surfaces: the heaviest patterns first, then the earliest.
    pub fn surface<'a>(&self, patterns: &[Pattern], digests: &'a [Digest]) -> Vec<&'a Digest> {
        let w = |d: &Digest| self.weights.get(&patterns[d.pattern].name).copied().unwrap_or(0);
        let mut picked: Vec<&Digest> = digests.iter().filter(|d| w(d) > 0).collect();
        picked.sort_by(|a, b| w(b).cmp(&w(a)).then(a.cmp(b)));
        picked.truncate(self.per_era);
        picked
    }
}

/// Three presets: a chronicler of wars and debts, a teller of rise and ruin, and one that keeps an eye on plots.
pub fn presets() -> Vec<Temperament> {
    let t = |name: &str, per_era: usize, w: &[(&str, u32)]| Temperament { name: name.into(), weights: w.iter().map(|(n, x)| (n.to_string(), *x)).collect(), per_era };
    vec![
        t("martial", 6, &[("debt_war_won", 5), ("debt_war", 3), ("betrayal", 4), ("plague_after_war", 2), ("fall_after_defeat", 2)]),
        t("elegiac", 6, &[("ruin_and_return", 5), ("plague_after_war", 4), ("debt_war", 1)]),
        t("intrigue", 4, &[("coup", 6), ("fall_after_defeat", 6), ("betrayal", 5), ("foiled_plot", 3), ("debt_war_won", 2)]),
    ]
}

/// The standard patterns over the standard packs' kinds. Times are in the record's units (days for the slice:
/// 6,720 is forty years of 168 days).
pub const STANDARD: &str = "
pattern debt_war
  economy.lent lender=L borrower=B
  economy.defaulted after 0 lender=L borrower=B
  polity.war after 1 attacker=L defender=B

pattern debt_war_won within 6720
  economy.lent lender=L borrower=B
  economy.defaulted after 0 lender=L borrower=B
  polity.war after 1 attacker=L defender=B
  polity.conquered after 2 taker=L loser=B

# the borrower turns on the lender
pattern betrayal within 3360
  economy.lent lender=L borrower=B
  polity.war attacker=B defender=L

pattern ruin_and_return
  artifacts.ruined site=S
  artifacts.laid site=S

pattern plague_after_war within 1680
  polity.war attacker=A defender=D
  demography.epidemic

# a plot strikes and its plotter rules
pattern coup within 1680
  polity.plotted polity=P plotter=X
  polity.struck after 0 polity=P plotter=X
  polity.crowned after 1 polity=P ruler=X

# a ruler loses a place, is plotted against for it, and falls to the plotter
pattern fall_after_defeat within 3360
  polity.conquered loser=P
  polity.plotted after 0 polity=P plotter=X
  polity.crowned polity=P ruler=X

# a plot found out before it could rule
pattern foiled_plot within 1680
  polity.plotted polity=P plotter=X
  polity.exposed after 0 polity=P plotter=X
";

/// Records a digest as an event whose causes are its rows.
pub fn record(schema: &Schema, lane: &mut Lane, time: u32, pattern: u64, d: &Digest) -> Result<Cause, SchemaError> {
    let body = Value::List(d.vars.iter().map(|v| Value::Int(v.map_or(-1, |e| e as i64))).collect());
    Ok(lane.propose(Proposal::new(DIGEST, time, vec![(PATTERN, pattern)], d.seqs.iter().map(|&s| Cause::Seq(s)).collect(), schema.write(DIGEST, body)?)))
}

/// The pack's vectors: a seeded stream of rows of a small schema, sifted by two patterns, every digest a line.
pub fn vectors() -> String {
    let schema = Schema::new(vec![Kind::new(1, "v.lent", &[(1, "lender"), (2, "borrower")]), Kind::new(2, "v.war", &[(1, "attacker"), (2, "defender")])]).expect("two kinds");
    let pats = patterns(&schema, "pattern grudge within 50\n v.lent lender=L borrower=B\n v.war after 0 attacker=L defender=B\npattern turn\n v.lent lender=L borrower=B\n v.war attacker=B defender=L\n").expect("the vectors' patterns");
    let s = annal_det::Stream::new(0x51F7, 0);
    let mut sifter = Sifter::new(pats);
    let mut out = String::new();
    let mut lent: Vec<u64> = Vec::new();
    for seq in 0..3_000u64 {
        let kind = 1 + s.below(seq * 4, 2) as u32;
        let (a, b) = (1 + s.below(seq * 4 + 1, 6), 1 + s.below(seq * 4 + 2, 6));
        let causes = if kind == 2 && !lent.is_empty() { vec![lent[s.below(seq * 4 + 3, lent.len() as u64) as usize]] } else { vec![] };
        let row = Row { seq, kind, time: (seq / 3) as u32, precision: 0, roles: vec![(1, a), (2, b)], causes, payload: vec![] };
        if kind == 1 {
            lent.push(seq);
        }
        for d in sifter.feed(&row) {
            out.push_str(&format!("{} {:?} {:?}\n", d.pattern, d.seqs, d.vars));
        }
    }
    out
}

pub fn vectors_digest() -> Hash {
    Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn rows() -> (Schema, Vec<Row>) {
        let schema = Schema::new(vec![Kind::new(1, "v.lent", &[(1, "lender"), (2, "borrower")]), Kind::new(2, "v.war", &[(1, "attacker"), (2, "defender")])]).unwrap();
        let r = |seq: u64, kind: u32, a: u64, b: u64, causes: Vec<u64>| Row { seq, kind, time: seq as u32, precision: 0, roles: vec![(1, a), (2, b)], causes, payload: vec![] };
        (schema, vec![r(0, 1, 7, 8, vec![]), r(1, 2, 8, 7, vec![]), r(2, 2, 7, 8, vec![0]), r(3, 2, 7, 9, vec![0]), r(4, 1, 5, 6, vec![]), r(5, 2, 5, 6, vec![]), r(90, 2, 6, 5, vec![])])
    }

    #[test]
    fn patterns_match_in_order_with_causes_and_time() {
        let (schema, rows) = rows();
        let pats = patterns(&schema, "pattern grudge\n v.lent lender=L borrower=B\n v.war after 0 attacker=L defender=B\npattern turn within 50\n v.lent lender=L borrower=B\n v.war attacker=B defender=L\n").unwrap();
        let mut sifter = Sifter::new(pats.clone());
        let found = sifter.feed_all(&rows);
        let of = |p: usize| found.iter().filter(|d| d.pattern == p).map(|d| d.seqs.clone()).collect::<Vec<_>>();
        assert_eq!(of(0), vec![vec![0, 2]], "the war caused by the loan, between the same two; not the one with 9, nor 5's uncaused war");
        assert_eq!(of(1), vec![vec![0, 1]], "8 turned on 7; 6 turned on 5 too late (time 90 > 4 + 50)");
        // One at a time or all at once: the same digests.
        let mut again = Sifter::new(pats);
        let one: Vec<Digest> = rows.iter().flat_map(|r| again.feed(r)).collect();
        assert_eq!(one, found);
    }

    #[test]
    fn bad_patterns_are_refused() {
        let (schema, _) = rows();
        assert!(patterns(&schema, "pattern x\n v.nope a=B\n").is_err());
        assert!(patterns(&schema, "pattern x\n v.lent lord=B\n").is_err());
        assert!(patterns(&schema, "pattern x\n v.lent after 0 lender=B\n").is_err());
        assert!(patterns(&schema, "pattern x\n").is_err());
        assert!(patterns(&schema, " v.lent lender=B\n").is_err());
    }

    #[test]
    fn temperaments_surface_what_they_weigh() {
        let (schema, rows) = rows();
        let pats = patterns(&schema, "pattern grudge\n v.lent lender=L borrower=B\n v.war after 0 attacker=L defender=B\npattern turn\n v.lent lender=L borrower=B\n v.war attacker=B defender=L\n").unwrap();
        let found = Sifter::new(pats.clone()).feed_all(&rows);
        let t = Temperament { name: "x".into(), weights: [("turn".to_string(), 3)].into(), per_era: 1 };
        let up = t.surface(&pats, &found);
        assert_eq!(up.len(), 1);
        assert_eq!(pats[up[0].pattern].name, "turn");
    }

    #[test]
    fn the_vectors_hold() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/vectors.txt");
        let now = vectors();
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(path, &now).unwrap();
        }
        assert_eq!(std::fs::read_to_string(path).expect("vectors.txt (bless with ANNAL_BLESS=1)"), now);
    }
}
