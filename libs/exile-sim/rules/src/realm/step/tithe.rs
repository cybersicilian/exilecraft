//! Each vassal's seat sends its liege's seat a share of its income, and each tributary realm's seat sends its
//! protector's a tenth of its own (#1917); never more than a seat has left this season.

use super::Ctx;
use crate::realm::calc::diplomacy;
use crate::realm::event::Event;
use crate::realm::index::Index;
use crate::realm::model::{Holding, PactKind};
use crate::realm::people::{Culture, TraitTag};

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    for v in ix.s.holdings.values() {
        let Some(l) = ix.liege(v).filter(|l| l.holder != v.holder) else { continue };
        let (Some(from), Some(to)) = (ix.seat_town(v), ix.seat_town(l)) else { continue };
        if from.id == to.id {
            continue;
        }
        let copper = x.purse(from).min(from.income_copper * i64::from(v.tithe_rate_permille) / 1000);
        if copper <= 0 {
            continue;
        }
        let head = x.head(0, from.land, &[], &[v.id.l(), l.id.l()]);
        x.emit(head, Event::TitheMoved { from: v.id, to: l.id, from_town: from.id, to_town: to.id, copper });
    }
    for p in ix.s.pacts.values().filter(|p| p.kind == PactKind::Tribute) {
        let (Some(v), Some(l)) = (p.payer.and_then(|h| ix.realm(h)), p.protector().and_then(|h| ix.realm(h))) else {
            continue;
        };
        let (Some(from), Some(to)) = (ix.seat_town(v), ix.seat_town(l)) else { continue };
        if from.id == to.id {
            continue;
        }
        let copper = x.purse(from).min(from.income_copper * diplomacy::TRIBUTE_RATE / 1000);
        if copper <= 0 {
            continue;
        }
        let head = x.head(0, from.land, &[], &[v.id.l(), l.id.l()]);
        x.emit(head, Event::TitheMoved { from: v.id, to: l.id, from_town: from.id, to_town: to.id, copper });
    }
}

/// The rate a liege's holder sets for a vassal of this people: fair, +50‰ if greedy, −50‰ if generous.
pub fn rate_for(ix: &Index, liege: &Holding, vassal_people: &Culture) -> i32 {
    let mut rate = vassal_people.fair_tithe;
    if let Some(p) = ix.holder(liege) {
        rate += if p.has(TraitTag::Greedy) { 50 } else { 0 };
        rate -= if p.has(TraitTag::Generous) { 50 } else { 0 };
    }
    rate.max(0)
}
