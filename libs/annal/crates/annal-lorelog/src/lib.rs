//! Lorelog (U10, #3175): a Datalog over a world record. The record gives four relations:
//!
//! - `event(Seq, Kind, Time)`, one per row;
//! - `role(Seq, Role, Entity)`, one per role of a row;
//! - `cause(Seq, Cause)`, one per cause of a row;
//! - `believes(Holder, Subject, Property, Value)`, what each holder (0 for the record itself) believes of each
//!   claim kind given, by the ranks of `annal_model::claims` (whole-number values only).
//!
//! Rules derive more; `not` negates an atom whose predicate is defined in a lower stratum (or is a base relation).
//! Every question is asked **as of** a sequence number: only rows below it count. A derived answer carries **why**: the
//! rows it rests on (one witness set, the first derivation found). Asked as a yes-or-no question an answer is
//! **three-valued**: yes when derived; no when not derived and the record is complete up to the "as of"; unknown when
//! the question reaches past what is recorded, or asks a holder's belief where the holder holds no view. Since only
//! rows below "as of" count, a yes or a no never reverses as the record grows. Past what is recorded a yes is given
//! only to a question that rests on no negation and no belief (a later row could take such a yes back); any other
//! question is unknown there (#3208).
//!
//! Evaluation is bottom-up by strata, with an index on every argument position. Results do not depend on the order
//! of a body's atoms (only the witness chosen for "why" may). [`standing`] keeps aggregates by deltas.
#![forbid(unsafe_code)]

pub mod parse;
pub mod standing;

use annal_det::Value;
use annal_model::claims::{believed, Answer, Claim, ClaimKind};
use annal_model::{ModelError, Schema};
use annal_store::Row;
use parse::{Atom, Program, Term};
use std::collections::{BTreeMap, BTreeSet, HashMap};

pub use parse::{program, query, ParseError};

pub type Tuple = Vec<i64>;

#[derive(Clone, Debug, PartialEq)]
pub enum EvalError {
    Model(ModelError),
    /// A string that names no kind in the schema.
    UnknownName(String),
    UnknownPredicate(String),
    /// A predicate used with two numbers of arguments.
    Arity(String),
    /// A variable in a head or under `not` that no positive atom of the body binds.
    Unsafe(String),
    /// Negation through recursion.
    NotStratified(String),
}

impl From<ModelError> for EvalError {
    fn from(e: ModelError) -> EvalError {
        EvalError::Model(e)
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Truth {
    Yes,
    No,
    Unknown,
}

/// What a question is asked of: rows, how to read them, which kinds are claims, and "as of".
pub struct Facts<'a> {
    pub rows: &'a [Row],
    pub schema: &'a Schema,
    pub claims: &'a [ClaimKind],
    /// Only rows below this sequence number count.
    pub as_of: u64,
}

#[derive(Default, Clone, Debug)]
struct Rel {
    arity: Option<usize>,
    tuples: Vec<(Tuple, Vec<u64>)>,
    seen: HashMap<Tuple, usize>,
    index: HashMap<(usize, i64), Vec<usize>>,
}

impl Rel {
    fn insert(&mut self, t: Tuple, why: Vec<u64>) -> bool {
        if self.seen.contains_key(&t) {
            return false;
        }
        let at = self.tuples.len();
        for (i, v) in t.iter().enumerate() {
            self.index.entry((i, *v)).or_default().push(at);
        }
        self.seen.insert(t.clone(), at);
        self.tuples.push((t, why));
        true
    }

    /// Indices of tuples with these values at these positions.
    fn matching(&self, bound: &[(usize, i64)]) -> Vec<usize> {
        let Some(&(p, v)) = bound.iter().min_by_key(|(p, v)| self.index.get(&(*p, *v)).map_or(0, Vec::len)) else {
            return (0..self.tuples.len()).collect();
        };
        let Some(list) = self.index.get(&(p, v)) else { return Vec::new() };
        list.iter().copied().filter(|&i| bound.iter().all(|(p, v)| self.tuples[i].0[*p] == *v)).collect()
    }
}

/// The answers to a query: its variables in order of first appearance, and each binding with why it holds.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Answers {
    pub vars: Vec<String>,
    pub rows: Vec<(Tuple, Vec<u64>)>,
}

/// A record evaluated under a program.
pub struct Db {
    rels: BTreeMap<String, Rel>,
    claims: Vec<Claim>,
    schema: Schema,
    complete: bool,
    /// Predicates whose answers a longer record may change: `believes` (a holder may restate) and every predicate
    /// that rests, however far down, on a negated atom or on one of these.
    unsettled: BTreeSet<String>,
}

const BASE: [(&str, usize); 4] = [("event", 3), ("role", 3), ("cause", 2), ("believes", 4)];

type Binding = Vec<(String, i64)>;

fn get(b: &Binding, v: &str) -> Option<i64> {
    b.iter().find(|(n, _)| n == v).map(|(_, x)| *x)
}

impl Db {
    /// Evaluates `program` over `facts`.
    pub fn new(program: &Program, facts: &Facts<'_>) -> Result<Db, EvalError> {
        let mut rels: BTreeMap<String, Rel> = BTreeMap::new();
        for (name, arity) in BASE {
            rels.insert(name.into(), Rel { arity: Some(arity), ..Rel::default() });
        }
        let rows: Vec<&Row> = facts.rows.iter().filter(|r| r.seq < facts.as_of).collect();
        let mut claims = Vec::new();
        for ck in facts.claims {
            let mine: Vec<Row> = rows.iter().filter(|r| r.kind == ck.kind).map(|r| (*r).clone()).collect();
            claims.extend(ck.among(facts.schema, &mine)?);
        }
        {
            let base = |n: &str| n.to_string();
            for r in &rows {
                rels.get_mut(&base("event")).expect("base").insert(vec![r.seq as i64, i64::from(r.kind), i64::from(r.time)], vec![r.seq]);
                for (role, e) in &r.roles {
                    rels.get_mut("role").expect("base").insert(vec![r.seq as i64, i64::from(*role), *e as i64], vec![r.seq]);
                }
                for c in &r.causes {
                    rels.get_mut("cause").expect("base").insert(vec![r.seq as i64, *c as i64], vec![r.seq]);
                }
            }
            let keys: BTreeSet<(Option<u64>, u64, u32)> = claims.iter().map(|c| (c.holder, c.subject, c.property)).collect();
            for (holder, subject, property) in keys {
                let about: Vec<Claim> = claims.iter().filter(|c| c.subject == subject).cloned().collect();
                if let Some(Value::Int(v)) = believed(&about, holder, property) {
                    let seq = about.iter().filter(|c| c.holder == holder && c.property == property && c.value == Value::Int(*v)).map(|c| c.seq).max().unwrap_or(0);
                    rels.get_mut("believes").expect("base").insert(vec![holder.unwrap_or(0) as i64, subject as i64, i64::from(property), *v], vec![seq]);
                }
            }
        }
        let horizon = facts.rows.iter().map(|r| r.seq + 1).max().unwrap_or(0);
        let mut db = Db { rels, claims, schema: facts.schema.clone(), complete: facts.as_of <= horizon, unsettled: BTreeSet::from(["believes".to_string()]) };
        db.run(program)?;
        Ok(db)
    }

    fn resolve(&self, t: &Term) -> Result<Term, EvalError> {
        Ok(match t {
            Term::Str(s) => Term::Int(i64::from(self.schema.named(s).ok_or_else(|| EvalError::UnknownName(s.clone()))?.id)),
            other => other.clone(),
        })
    }

    fn run(&mut self, program: &Program) -> Result<(), EvalError> {
        let rules: Vec<(Atom, Vec<Atom>)> = program
            .rules
            .iter()
            .map(|r| Ok((self.atom(&r.head)?, order(r.body.iter().map(|a| self.atom(a)).collect::<Result<Vec<_>, _>>()?))))
            .collect::<Result<_, EvalError>>()?;
        for (head, body) in &rules {
            check_safe(head, body)?;
            for a in std::iter::once(head).chain(body) {
                let rel = self.rels.entry(a.pred.clone()).or_default();
                match rel.arity {
                    None => rel.arity = Some(a.args.len()),
                    Some(n) if n != a.args.len() => return Err(EvalError::Arity(a.pred.clone())),
                    Some(_) => {}
                }
            }
        }
        let defined: BTreeSet<&str> = rules.iter().map(|(h, _)| h.pred.as_str()).collect();
        for (_, body) in &rules {
            if let Some(a) = body.iter().find(|a| !defined.contains(a.pred.as_str()) && !BASE.iter().any(|(n, _)| *n == a.pred)) {
                return Err(EvalError::UnknownPredicate(a.pred.clone()));
            }
        }
        // Strata: a predicate sits above what it negates and at least as high as what it uses.
        let mut stratum: BTreeMap<&str, usize> = defined.iter().map(|p| (*p, 0)).collect();
        let limit = defined.len() + 1;
        loop {
            let mut changed = false;
            for (head, body) in &rules {
                for a in body.iter().filter(|a| defined.contains(a.pred.as_str())) {
                    let need = stratum[a.pred.as_str()] + usize::from(a.negated);
                    if stratum[head.pred.as_str()] < need {
                        if need > limit {
                            return Err(EvalError::NotStratified(head.pred.clone()));
                        }
                        stratum.insert(head.pred.as_str(), need);
                        changed = true;
                    }
                }
            }
            if !changed {
                break;
            }
        }
        loop {
            let more: Vec<String> = rules.iter().filter(|(h, body)| !self.unsettled.contains(&h.pred) && body.iter().any(|a| a.negated || self.unsettled.contains(&a.pred))).map(|(h, _)| h.pred.clone()).collect();
            if more.is_empty() {
                break;
            }
            self.unsettled.extend(more);
        }
        let top = stratum.values().copied().max().unwrap_or(0);
        for level in 0..=top {
            let mine: Vec<&(Atom, Vec<Atom>)> = rules.iter().filter(|(h, _)| stratum[h.pred.as_str()] == level).collect();
            loop {
                let mut new: Vec<(String, Tuple, Vec<u64>)> = Vec::new();
                for (head, body) in &mine {
                    for (b, why) in self.join(body)? {
                        let t = head.args.iter().map(|a| match a {
                            Term::Int(v) => *v,
                            Term::Var(v) => get(&b, v).expect("safe"),
                            _ => unreachable!("resolved and safe"),
                        });
                        new.push((head.pred.clone(), t.collect(), why));
                    }
                }
                let mut changed = false;
                for (p, t, why) in new {
                    changed |= self.rels.get_mut(&p).expect("declared").insert(t, why);
                }
                if !changed {
                    break;
                }
            }
        }
        Ok(())
    }

    fn atom(&self, a: &Atom) -> Result<Atom, EvalError> {
        Ok(Atom { pred: a.pred.clone(), args: a.args.iter().map(|t| self.resolve(t)).collect::<Result<_, _>>()?, negated: a.negated })
    }

    /// Every binding of the body's variables, with the rows it rests on.
    fn join(&self, body: &[Atom]) -> Result<Vec<(Binding, Vec<u64>)>, EvalError> {
        let mut out = Vec::new();
        self.extend(body, Vec::new(), Vec::new(), &mut out)?;
        Ok(out)
    }

    fn extend(&self, body: &[Atom], b: Binding, why: Vec<u64>, out: &mut Vec<(Binding, Vec<u64>)>) -> Result<(), EvalError> {
        let Some((a, rest)) = body.split_first() else {
            let mut why = why;
            why.sort_unstable();
            why.dedup();
            out.push((b, why));
            return Ok(());
        };
        let rel = self.rels.get(&a.pred).ok_or_else(|| EvalError::UnknownPredicate(a.pred.clone()))?;
        if rel.arity.is_some_and(|n| n != a.args.len()) {
            return Err(EvalError::Arity(a.pred.clone()));
        }
        let bound: Vec<(usize, i64)> = a
            .args
            .iter()
            .enumerate()
            .filter_map(|(i, t)| match t {
                Term::Int(v) => Some((i, *v)),
                Term::Var(v) => get(&b, v).map(|x| (i, x)),
                _ => None,
            })
            .collect();
        let hits = rel.matching(&bound);
        if a.negated {
            return if hits.is_empty() { self.extend(rest, b, why, out) } else { Ok(()) };
        }
        for i in hits {
            let (t, w) = &rel.tuples[i];
            let mut nb = b.clone();
            let mut ok = true;
            for (term, v) in a.args.iter().zip(t) {
                if let Term::Var(name) = term {
                    match get(&nb, name) {
                        Some(x) if x != *v => {
                            ok = false;
                            break;
                        }
                        Some(_) => {}
                        None => nb.push((name.clone(), *v)),
                    }
                }
            }
            if ok {
                let mut nw = why.clone();
                nw.extend(w);
                self.extend(rest, nb, nw, out)?;
            }
        }
        Ok(())
    }

    /// The answers to a query, sorted by their values.
    pub fn query(&self, q: &[Atom]) -> Result<Answers, EvalError> {
        let body = order(q.iter().map(|a| self.atom(a)).collect::<Result<Vec<_>, _>>()?);
        let mut vars: Vec<String> = Vec::new();
        for a in q {
            for t in &a.args {
                if let Term::Var(v) = t {
                    if !vars.contains(v) {
                        vars.push(v.clone());
                    }
                }
            }
        }
        check_safe(&Atom { pred: "?".into(), args: vars.iter().cloned().map(Term::Var).collect(), negated: false }, &body)?;
        let mut found: BTreeMap<Tuple, Vec<u64>> = BTreeMap::new();
        for (b, why) in self.join(&body)? {
            let t: Tuple = vars.iter().map(|v| get(&b, v).expect("safe")).collect();
            found.entry(t).or_insert(why);
        }
        Ok(Answers { vars, rows: found.into_iter().collect() })
    }

    /// A query as a yes-or-no question.
    pub fn ask(&self, q: &[Atom]) -> Result<Truth, EvalError> {
        if let [a] = q {
            if a.pred == "believes" && !a.negated {
                if let [Term::Int(h), Term::Int(s), Term::Int(p), Term::Int(v)] = a.args.as_slice() {
                    let about: Vec<Claim> = self.claims.iter().filter(|c| c.subject as i64 == *s).cloned().collect();
                    let holder = (*h != 0).then_some(*h as u64);
                    if !self.complete {
                        // Past what is recorded a holder may yet say otherwise: neither a yes nor a no would stand.
                        return Ok(Truth::Unknown);
                    }
                    return Ok(match annal_model::claims::ask(&about, holder, *p as u32, &Value::Int(*v)) {
                        Answer::Yes => Truth::Yes,
                        Answer::No => Truth::No,
                        Answer::Unknown => Truth::Unknown,
                    });
                }
            }
        }
        // Past what is recorded, a yes stands only when nothing it rests on can be taken back by a later row: no
        // negation and no belief anywhere beneath it. Otherwise the answer is not yet known.
        let settled = q.iter().all(|a| !a.negated && !self.unsettled.contains(&a.pred));
        Ok(if !self.complete && !settled {
            Truth::Unknown
        } else if !self.query(q)?.rows.is_empty() {
            Truth::Yes
        } else if self.complete {
            Truth::No
        } else {
            Truth::Unknown
        })
    }

    /// Why a query holds: the rows of its first answer, or `None` when it does not.
    pub fn why(&self, q: &[Atom]) -> Result<Option<Vec<u64>>, EvalError> {
        Ok(self.query(q)?.rows.into_iter().next().map(|(_, w)| w))
    }

    /// The tuples of a relation, in the order they were derived.
    pub fn relation(&self, pred: &str) -> Vec<Tuple> {
        self.rels.get(pred).map(|r| r.tuples.iter().map(|(t, _)| t.clone()).collect()).unwrap_or_default()
    }
}

/// Positive atoms first, in their order; then the negated ones, which test bindings the positives made.
fn order(body: Vec<Atom>) -> Vec<Atom> {
    let (pos, neg): (Vec<Atom>, Vec<Atom>) = body.into_iter().partition(|a| !a.negated);
    pos.into_iter().chain(neg).collect()
}

fn check_safe(head: &Atom, body: &[Atom]) -> Result<(), EvalError> {
    let bound: BTreeSet<&String> = body.iter().filter(|a| !a.negated).flat_map(|a| a.args.iter()).filter_map(|t| if let Term::Var(v) = t { Some(v) } else { None }).collect();
    for a in std::iter::once(head).chain(body.iter().filter(|a| a.negated)) {
        for t in &a.args {
            if let Term::Var(v) = t {
                if !bound.contains(v) {
                    return Err(EvalError::Unsafe(v.clone()));
                }
            }
        }
    }
    Ok(())
}

impl Db {
    /// Parses and evaluates in one step: the program's text over `facts`.
    pub fn from_text(text: &str, facts: &Facts<'_>) -> Result<Db, String> {
        let p = program(text).map_err(|e| e.to_string())?;
        Db::new(&p, facts).map_err(|e| format!("{e:?}"))
    }

    /// Asks a query's text.
    pub fn ask_text(&self, text: &str) -> Result<Truth, String> {
        let q = query(text).map_err(|e| e.to_string())?;
        self.ask(&q).map_err(|e| format!("{e:?}"))
    }

    /// The answers to a query's text.
    pub fn query_text(&self, text: &str) -> Result<Answers, String> {
        let q = query(text).map_err(|e| e.to_string())?;
        self.query(&q).map_err(|e| format!("{e:?}"))
    }
}
