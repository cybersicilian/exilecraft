//! Deeds earn epithets (three sieges taken: the Breaker; a contest won in defence: the Unbowed), and the season's events
//! are budgeted so each realm has only so many major (told) events; the rest are quieted just below the major line.
//! Rumours spread for salience/10 seasons in the glue.

use super::{Ctx, vitals};
use crate::realm::event::{Event, RealmEvent, Side};
use crate::realm::ids::{HouseId, LandId};
use crate::realm::index::Index;
use crate::realm::model::{Casus, Person};
use std::cmp::Reverse;
use std::collections::{BTreeMap, BTreeSet};

pub const BREAKER: &str = "epithet.the_breaker";
pub const UNBOWED: &str = "epithet.the_unbowed";

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut named = BTreeSet::new();
    let mut earn = |x: &mut Ctx, p: &Person, key: &str| {
        if p.epithet_key.is_none() && named.insert(p.id) {
            let head = x.head(40, vitals::home(ix, p.house), &[], &[p.id.l()]);
            x.emit(head, Event::EpithetEarned { person: p.id, epithet: key.to_string() });
        }
    };
    for e in x.prior {
        if let Event::PeaceMade { casus: Casus::Contest, winner: Side::Defender, .. } = e.what
            && let Some(p) = ix.ruler(HouseId::new(e.figure(1)))
        {
            earn(x, p, UNBOWED);
        }
    }
    for p in ix.s.people.values().filter(|p| p.alive() && p.deed_count("siege") >= 3) {
        earn(x, p, BREAKER);
    }
}

/// Quiets events past each realm's season budget of major events, most salient kept first.
pub fn budget(ix: &Index, all: &mut [RealmEvent]) {
    let tuning = &ix.c.tuning;
    let mut loud: Vec<&mut RealmEvent> = all.iter_mut().filter(|e| e.head.salience >= tuning.major_salience).collect();
    loud.sort_by_key(|e| (Reverse(e.head.salience), e.head.id));
    // A realm's house, else the unheld land itself, else nowhere.
    let realm = |at: LandId| match ix.realm_house(at) {
        _ if at == LandId::NONE => (None, None),
        Some(h) => (Some(h), None),
        None => (None, Some(at)),
    };
    let mut told: BTreeMap<(Option<HouseId>, Option<LandId>), i32> = BTreeMap::new();
    for e in loud {
        let n = told.entry(realm(e.head.at)).or_default();
        *n += 1;
        if *n > tuning.majors_per_realm {
            e.head.salience = tuning.major_salience - 1;
        }
    }
}
