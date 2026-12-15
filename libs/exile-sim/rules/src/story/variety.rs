//! Keeps questlines from telling the same story again (docs/quest-script.md § Variety, #1729). As a plan grows it
//! picks, for each lead, the telling least like what the plan and the memory already hold. A telling that repeats one
//! is only taken when nothing else is left, so a world never goes without.

use super::director::Choices;
use super::model::*;
use super::refs::Ref;
use super::tellings;
use super::world::StoryWorld;
use crate::realm::model::SiteKind;
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};

/// What makes a questline feel like one already told: its kind (an order line's is its crisis's), shape, tenor,
/// mood, the verbs its roads end in, what started it, the kind of storied place it goes to and the part its reversal
/// turns on.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Signature {
    pub kind: Archetype,
    pub shape: ArcShape,
    pub tenor: Tenor,
    pub mood: Mood,
    pub roads: BTreeSet<Verb>,
    pub hook: HookKind,
    pub place: Option<SiteKind>,
    pub twist: Option<Role>,
}

impl Signature {
    pub fn of(q: &Questline, w: &StoryWorld) -> Signature {
        let place = match q.role(Role::Site) {
            Some(Ref::SiteRef { id }) => w.site(*id).map(|s| s.kind),
            _ => None,
        };
        let twist = q
            .undertakings
            .iter()
            .find(|u| u.beat == Beat::Reversal)
            .map(|u| u.stages[0].objectives[0].target)
            .and_then(|t| q.cast.iter().find(|c| c.reference == t).map(|c| c.role));
        Signature {
            kind: q.wraps.unwrap_or(q.archetype),
            shape: q.shape,
            tenor: q.telling.tenor,
            mood: q.telling.mood,
            roads: q.endings.iter().map(|e| e.verb).collect(),
            hook: q.hook.kind,
            place,
            twist,
        }
    }

    /// V1: the same story, told the same way.
    fn same_telling(&self, o: &Signature) -> bool {
        self.kind == o.kind && self.shape == o.shape && self.tenor == o.tenor && self.mood == o.mood
    }

    /// V2: the same kind with fewer than two of its shape, tenor, roads, place and twist changed, or with the same
    /// roads and either its tenor or its mood unchanged.
    fn again(&self, o: &Signature) -> bool {
        if self.kind != o.kind {
            return false;
        }
        let same_roads = self.roads == o.roads;
        let changed = [self.shape != o.shape, self.tenor != o.tenor, !same_roads, self.place != o.place, self.twist != o.twist]
            .iter()
            .filter(|x| **x)
            .count();
        changed < 2 || same_roads && (self.tenor == o.tenor || self.mood == o.mood)
    }

    fn told_again(&self, o: &Signature) -> bool {
        self.same_telling(o) || self.again(o)
    }

    /// How alike two questlines are, 0 (nothing in common) to 1 (the same story again).
    pub fn likeness(&self, o: &Signature) -> f64 {
        let part = |weight: f64, same: bool| if same { weight } else { 0.0 };
        let sum = part(3.0, self.kind == o.kind)
            + part(2.0, self.shape == o.shape)
            + part(3.0, self.tenor == o.tenor)
            + part(3.0, self.mood == o.mood)
            + 3.0 * shared(&self.roads, &o.roads)
            + part(2.0, self.hook == o.hook)
            + part(1.0, self.place == o.place)
            + part(1.0, self.twist == o.twist);
        sum / 18.0
    }
}

fn shared(a: &BTreeSet<Verb>, b: &BTreeSet<Verb>) -> f64 {
    let any = a.union(b).count();
    if any == 0 { 1.0 } else { a.intersection(b).count() as f64 / any as f64 }
}

/// A questline told: to a character, or in the world. Kept as rows by the SpacetimeDB module (#2437).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Told {
    pub questline: String,
    pub signature: Signature,
    pub turn: i32,
}

/// What has been told, oldest first: the character's last [`Memory::CHARACTER`], the world's last [`Memory::WORLD`].
#[derive(Debug, Clone, Default, PartialEq, Serialize, Deserialize)]
pub struct Memory {
    pub character: Vec<Told>,
    pub world: Vec<Told>,
}

impl Memory {
    pub const CHARACTER: usize = 12;
    pub const WORLD: usize = 48;

    pub fn new(character: Vec<Told>, world: Vec<Told>) -> Memory {
        Memory { character: last(character, Self::CHARACTER), world: last(world, Self::WORLD) }
    }

    /// The memory once a questline has been told to the character.
    pub fn told(&self, q: &Questline, w: &StoryWorld) -> Memory {
        let t = Told { questline: q.id.clone(), signature: Signature::of(q, w), turn: w.turn() };
        let mut mine = self.character.clone();
        mine.push(t.clone());
        let mut all = self.world.clone();
        all.push(t);
        Memory::new(mine, all)
    }
}

fn last(mut l: Vec<Told>, n: usize) -> Vec<Told> {
    let cut = l.len().saturating_sub(n);
    l.drain(..cut);
    l
}

/// The telling chosen, and whether it tells something again because nothing else was left.
pub(super) struct Pick {
    pub questline: Questline,
    pub repeat: bool,
}

/// Seasons after which a memory weighs half.
const FADE: f64 = 8.0;
/// No mood or tenor takes more than one in this many of a plan.
const SHARE: usize = 4;

pub(super) struct Variety<'m, 'w, 'a> {
    memory: &'m Memory,
    w: &'w StoryWorld<'a>,
    plan: Vec<Signature>,
    moods: BTreeMap<Mood, i32>,
    tenors: BTreeMap<Tenor, i32>,
    led: BTreeSet<Tenor>,
}

impl<'m, 'w, 'a> Variety<'m, 'w, 'a> {
    pub fn new(memory: &'m Memory, w: &'w StoryWorld<'a>) -> Self {
        Variety { memory, w, plan: vec![], moods: BTreeMap::new(), tenors: BTreeMap::new(), led: BTreeSet::new() }
    }

    /// The option least like what has been told; a repeat only if every option is one.
    pub fn pick(&self, l: &Lead, options: &[Questline], choices: &dyn Choices) -> Pick {
        let best = choices.shape(l);
        let scored = options.iter().map(|q| {
            let s = Signature::of(q, self.w);
            let cost = self.alike(&s) - 0.15 * tellings::fit(l, s.tenor, self.w)
                + if s.shape == best { 0.0 } else { 0.05 }
                - 0.1 * choices.suits(l, s.shape, &q.telling);
            (q, self.repeats(&s), self.crowded(&s, q.storyline()), cost)
        });
        let (q, repeat, ..) = scored
            .min_by(|a, b| a.1.cmp(&b.1).then(a.2.cmp(&b.2)).then(a.3.total_cmp(&b.3)))
            .unwrap_or_else(|| panic!("no telling of {}", l.subject));
        Pick { questline: q.clone(), repeat }
    }

    /// V1 and V2 in this plan and the character's memory; the very same signature anywhere in the world's.
    fn repeats(&self, s: &Signature) -> bool {
        self.plan.iter().any(|p| s.told_again(p))
            || self.memory.character.iter().any(|t| s.told_again(&t.signature))
            || self.memory.world.iter().any(|t| t.signature == *s)
    }

    /// V4 and V5: a mood or tenor past its share of the plan so far, or a storyline's tenor another already leads.
    fn crowded(&self, s: &Signature, storyline: bool) -> i32 {
        let cap = (self.plan.len() / SHARE + 1) as i32;
        i32::from(self.moods.get(&s.mood).copied().unwrap_or(0) >= cap)
            + i32::from(self.tenors.get(&s.tenor).copied().unwrap_or(0) >= cap)
            + i32::from(storyline && self.led.contains(&s.tenor))
    }

    /// The closest match told before, the older ones weighing less.
    fn alike(&self, s: &Signature) -> f64 {
        // Likeness is never below 0, so starting from 0 is the Java's `max().orElse(0)`.
        let mut most = self.plan.iter().map(|p| s.likeness(p)).fold(0.0_f64, f64::max);
        for t in self.memory.character.iter().chain(&self.memory.world) {
            let age = f64::from(self.w.turn() - t.turn).max(0.0);
            most = most.max(s.likeness(&t.signature) * FADE / (FADE + age));
        }
        most
    }

    pub fn take(&mut self, q: &Questline) {
        let s = Signature::of(q, self.w);
        *self.moods.entry(s.mood).or_default() += 1;
        *self.tenors.entry(s.tenor).or_default() += 1;
        if q.storyline() {
            self.led.insert(s.tenor);
        }
        self.plan.push(s);
    }

    /// V5: a storyline told outside the plan (the saga, #1664) leads with this tenor, so no order line may.
    pub fn leads(&mut self, t: Tenor) {
        self.led.insert(t);
    }

    /// V5: the telling a crisis can become an order line in: its own when no other storyline leads with its tenor,
    /// else the least familiar of those in a tenor no storyline leads with. None when there is none.
    pub fn leading(&mut self, crisis: &Questline, options: &[Questline]) -> Option<Questline> {
        if crisis.storyline() || !self.led.contains(&crisis.telling.tenor) {
            return Some(crisis.clone());
        }
        self.drop(crisis);
        let best = options
            .iter()
            .filter(|q| !self.led.contains(&q.telling.tenor))
            .map(|q| (q, Signature::of(q, self.w)))
            .filter(|(_, s)| !self.repeats(s))
            .min_by(|(_, a), (_, b)| self.crowded(a, true).cmp(&self.crowded(b, true)).then(self.alike(a).total_cmp(&self.alike(b))))
            .map(|(q, _)| q.clone());
        self.take(crisis);
        best
    }

    /// The plan without a questline it took, so it can be told another way.
    pub fn drop(&mut self, q: &Questline) {
        let s = Signature::of(q, self.w);
        if let Some(i) = self.plan.iter().position(|p| *p == s) {
            self.plan.remove(i);
        }
        *self.moods.entry(s.mood).or_default() -= 1;
        *self.tenors.entry(s.tenor).or_default() -= 1;
    }
}

/// A storyline's closing mood: the first its shape allows that is not the one it opens in (V5).
pub fn moved(q: &Questline) -> Questline {
    let end = tellings::closes(q.shape).into_iter().find(|m| *m != q.telling.mood).expect("a mood to close in");
    q.told(Telling { close: end, ..q.telling })
}

/// V3: which of a plan's questlines to offer a character next, in the plan's order: the first that differs from their
/// last in mood and in tenor, from each of their last three in one of them, and tells nothing they remember again.
/// When none does, the one least like all they remember. Never one they have been told.
pub fn offer<'q>(open: &'q [Questline], m: &Memory, w: &StoryWorld) -> Option<&'q Questline> {
    let heard: BTreeSet<&str> = m.character.iter().map(|t| t.questline.as_str()).collect();
    let fresh: Vec<&Questline> = open.iter().filter(|q| !heard.contains(q.id.as_str())).collect();
    let past: Vec<&Signature> = m.character.iter().map(|t| &t.signature).collect();
    let Some(last) = past.last() else { return fresh.first().copied() };
    let three = &past[past.len().saturating_sub(3)..];
    let picked = fresh.iter().copied().find(|q| {
        let s = Signature::of(q, w);
        s.mood != last.mood
            && s.tenor != last.tenor
            && three.iter().all(|p| s.mood != p.mood || s.tenor != p.tenor)
            && past.iter().all(|p| !s.told_again(p))
    });
    picked.or_else(|| {
        let likeness = |q: &Questline| {
            let s = Signature::of(q, w);
            past.iter().map(|p| s.likeness(p)).fold(0.0_f64, f64::max)
        };
        fresh.iter().copied().min_by(|a, b| likeness(a).total_cmp(&likeness(b)))
    })
}
