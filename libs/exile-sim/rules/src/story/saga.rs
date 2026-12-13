//! A world's saga (docs/exile-ai.md § Skyrim's part, the saga; #1664), the Java's `Saga`: one central conflict picked
//! from that world's own history (a house's old claim, a usurper's line, a beast that still raids) and threaded across
//! the acts. The Starfall spine and the act tabs stay authored; the saga gates nothing (README rule 12). Its beats are
//! the conflict's own ledger events, oldest to newest, one to each ring's act band as it opens, so the Wake hears how
//! it began and the Outlands meet how it stands. Each beat cites an event the history told and the part it is about.
//! Pure: the same history gives the same saga.
//!
//! The saga is a storyline too (docs/quest-script.md § Variety, V5): [`Saga::tenor`] is the tenor it leads with, and
//! the director lets no order line lead with the same (`director::plan_for`).

use super::director::Config;
use super::hooks;
use super::model::*;
use super::refs::Ref;
use super::tellings;
use super::world::{StoryWorld, TURNS_A_YEAR};
use crate::realm::event::RealmEvent;
use serde::{Deserialize, Serialize};
use std::collections::BTreeSet;

/// The conflicts a saga is made of.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum SagaKind {
    Claim,
    Usurper,
    Beast,
}

/// One beat: the act band it opens in, its text key, who or what it is about, and the event it tells.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SagaBeat {
    pub band: ActBand,
    pub key: String,
    pub about: Ref,
    pub fact: i64,
}

/// The saga: the conflict as the director's hooks found it (its hook, cast and weight) and three to five beats in
/// band order.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Saga {
    pub kind: SagaKind,
    pub lead: Lead,
    pub beats: Vec<SagaBeat>,
}

/// Beats a saga has at least; a conflict with a thinner history is passed over.
pub const FEWEST: usize = 3;
/// Below this an event is a household's (a birth, a match) and no beat of a saga.
const SALIENT: i32 = 20;

impl SagaKind {
    fn name(self) -> &'static str {
        match self {
            SagaKind::Claim => "claim",
            SagaKind::Usurper => "usurper",
            SagaKind::Beast => "beast",
        }
    }
}

impl Saga {
    pub fn key(&self) -> String {
        format!("story.saga.{}", self.kind.name())
    }

    /// The world's saga: the weightiest conflict, older ones first among equals, with a thread long enough to tell.
    pub fn of(w: &StoryWorld, cfg: &Config) -> Option<Saga> {
        Saga::among(&hooks::find(w, cfg), w, cfg)
    }

    /// The saga among leads the hooks already found, in the order they found them.
    pub(super) fn among(leads: &[Lead], w: &StoryWorld, cfg: &Config) -> Option<Saga> {
        let mut found: Vec<(Lead, SagaKind)> = leads.iter().filter_map(|l| kind(l).map(|k| (l.clone(), k))).collect();
        // A stable sort, as the Java's: equal scores and subjects keep the order the hooks found them in.
        found.sort_by(|a, b| score(&b.0, w).cmp(&score(&a.0, w)).then_with(|| a.0.subject.cmp(&b.0.subject)));
        found.into_iter().find_map(|(l, k)| thread(l, k, w, cfg))
    }

    /// The tenor the saga leads with: the first its conflict's first shape can be told in. None when its facts allow
    /// no tenor at all.
    pub fn tenor(&self, w: &StoryWorld) -> Option<Tenor> {
        let shape = *self.lead.shapes.first()?;
        tellings::tenors(&self.lead, shape, w).into_iter().next()
    }
}

fn kind(l: &Lead) -> Option<SagaKind> {
    match l.hook.kind {
        HookKind::Claim | HookKind::HeirDisputed => Some(SagaKind::Claim),
        HookKind::Usurped => Some(SagaKind::Usurper),
        HookKind::BeastRaided => Some(SagaKind::Beast),
        _ => None,
    }
}

/// The history's weight, and a year for every year the conflict has stood, up to a century.
fn score(l: &Lead, w: &StoryWorld) -> i32 {
    let years = (w.turn() - l.hook.turn).max(0) / TURNS_A_YEAR;
    l.weight + years.min(100)
}

/// Java's `Math.round((float) i * span / (n - 1))`: single-precision, halves up.
fn spread(i: usize, span: usize, n: usize) -> usize {
    let x = i as f32 * span as f32 / (n - 1) as f32;
    (x + 0.5).floor() as usize
}

/// The conflict's thread: the salient events its cast figures in, plus its hook, spread over the ring bands.
fn thread(l: Lead, kind: SagaKind, w: &StoryWorld, cfg: &Config) -> Option<Saga> {
    let ids: BTreeSet<i64> = l.cast.iter().map(|c| c.reference).filter(figure).map(|r| i64::from(r.v())).collect();
    let mut thread: Vec<&RealmEvent> = w
        .history()
        .iter()
        .filter(|e| e.head.id == l.hook.event || e.head.salience >= SALIENT && e.head.figures.iter().any(|f| ids.contains(f)))
        .collect();
    thread.sort_by(|a, b| a.head.turn.cmp(&b.head.turn).then(a.head.id.cmp(&b.head.id)));
    let bands = cfg.ring_acts.len();
    let n = bands.min(thread.len());
    if n < FEWEST {
        return None;
    }
    let beats = (0..n)
        .map(|i| {
            let e = thread[spread(i, thread.len() - 1, n)];
            let ring = spread(i, bands - 1, n) as i32;
            SagaBeat { band: cfg.band(ring), key: format!("story.saga.{}.{i}", kind.name()), about: about(&l, e), fact: e.head.id }
        })
        .collect();
    Some(Saga { kind, lead: l, beats })
}

/// The first of the cast the event names, else who asks.
fn about(l: &Lead, e: &RealmEvent) -> Ref {
    l.cast
        .iter()
        .filter(|c| c.role != Role::Place && c.role != Role::Home)
        .find(|c| figure(&c.reference) && e.head.figures.contains(&i64::from(c.reference.v())))
        .map(|c| c.reference)
        .or_else(|| l.role(Role::Patron).copied())
        .unwrap_or(l.cast[0].reference)
}

/// Whether an event's figures can name this ref: realm ids share one counter with the events' figures, but lands and
/// towns are numbered by the world, so a town 5 would match house 5.
fn figure(r: &Ref) -> bool {
    !matches!(r, Ref::LandRef { .. } | Ref::TownRef { .. })
}
