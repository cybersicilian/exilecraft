//! What every planned questline must satisfy before anyone sees it (docs/exile-ai.md § Checks): one to seven
//! undertakings, besides an order line's authored beats (one per act band, #2111); a step's choice two or more endings
//! by different verbs; two or more endings, each by a different verb and between them two approaches; every reference in
//! the ledger; every objective one the server can test; a living patron; titles of a house, or Reeve of a town.
//! The reasons are worded as the Java's, refs printed as its records.

use super::model::*;
use super::refs::Ref;
use super::tellings::java_name;
use super::world::StoryWorld;
use std::collections::BTreeSet;

/// The act bands an order line's authored beats fill, one beat a band (the Java's `OrderBeats.BANDS`).
pub const ORDER_BANDS: usize = 5;

pub fn check(q: &Questline, w: &StoryWorld) -> Vec<String> {
    let mut bad = vec![];
    let beats = q.undertakings.iter().filter(|u| u.beat == Beat::Order).count();
    let n = q.undertakings.len() - beats;
    if !(1..=7).contains(&n) {
        bad.push(format!("{n} undertakings"));
    }
    if beats > ORDER_BANDS {
        bad.push(format!("{beats} order beats"));
    }
    for u in &q.undertakings {
        if u.choice.is_empty() {
            continue;
        }
        if u.choice.len() < 2 {
            bad.push(format!("{}: a choice of one", u.key));
        }
        if u.choice.iter().map(|e| e.verb).collect::<BTreeSet<_>>().len() != u.choice.len() {
            bad.push(format!("{}: two choices share a verb", u.key));
        }
    }
    if q.endings.len() < 2 {
        bad.push(format!("{} endings", q.endings.len()));
    }
    if q.endings.iter().map(|e| e.verb).collect::<BTreeSet<_>>().len() != q.endings.len() {
        bad.push("two endings share a verb".into());
    }
    if q.endings.iter().map(|e| e.verb.approach()).collect::<BTreeSet<_>>().len() < 2 {
        bad.push("every ending by one approach".into());
    }
    for r in q.refs() {
        if !w.resolves(&r) {
            bad.push(format!("not in the ledger: {r}"));
        }
    }
    if !q.role(Role::Patron).is_some_and(|r| w.alive_ref(r)) {
        bad.push("no living patron".into());
    }
    for o in q.objectives() {
        if !fits(o, w) {
            let (v, c) = (java_name(o.verb), java_name(o.carry));
            bad.push(format!("{v} cannot act on {} carrying {c}", o.target));
        }
        if q.role(Role::Fallen) == Some(&o.target) {
            bad.push("the fallen as a target".into());
        }
    }
    let rewards = q.undertakings.iter().flat_map(|u| &u.rewards).chain(q.all_endings().flat_map(|e| &e.rewards));
    for r in rewards {
        if let Reward::Title { rank, of } = r {
            let fits = if *rank == Rank::Reeve {
                matches!(of, Ref::TownRef { .. })
            } else {
                matches!(of, Ref::HouseRef { .. })
            };
            if !fits {
                bad.push(format!("{} of {of}", java_name(*rank)));
            }
        }
    }
    bad
}

/// Whether the server can test an objective: its target the kind its verb acts on, and what it carries the kind its
/// verb moves.
pub fn fits(o: &Objective, w: &StoryWorld) -> bool {
    let t = &o.target;
    let target = match o.verb.target() {
        Aim::Land => matches!(t, Ref::LandRef { .. } | Ref::SiteRef { .. }),
        Aim::Living => {
            let kind = matches!(t, Ref::PersonRef { .. })
                || (matches!(t, Ref::BeastRef { .. }) && matches!(o.verb, Verb::Slay | Verb::Find));
            kind && w.alive_ref(t)
        }
        Aim::Artifact => matches!(t, Ref::ArtifactRef { .. }),
        Aim::Town => matches!(t, Ref::TownRef { .. }),
        Aim::ArtifactOrProof => {
            matches!(t, Ref::ArtifactRef { .. }) || (o.carry == Carry::Proof && matches!(t, Ref::LandRef { .. }))
        }
    };
    let moved = match o.carry {
        Carry::None => o.verb != Verb::Deliver && o.verb != Verb::Escort && o.with.is_none(),
        Carry::Heirloom => o.verb == Verb::Deliver && matches!(o.with, Some(Ref::ArtifactRef { .. })),
        Carry::Person => o.verb == Verb::Escort && o.with.is_some_and(|x| matches!(x, Ref::PersonRef { .. }) && w.alive_ref(&x)),
        Carry::Proof => o.verb == Verb::Take || o.verb == Verb::Deliver,
        Carry::Relief | Carry::Levy => o.verb == Verb::Escort,
        Carry::Petition | Carry::EnvoyOffer | Carry::Weregild | Carry::Warning => o.verb == Verb::Deliver,
    };
    target && moved
}
