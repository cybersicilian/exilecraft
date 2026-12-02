//! The places a season of trade and exile leaves. Two settlements on neighbouring lands whose towns trade are joined by a
//! road over the crossing between them, a bridge where that crossing is one; a sea lane makes none. A house driven from
//! every land, which built a town, camps beside the last town it built; the camp is struck when it holds land again or
//! dies out.

use super::Ctx;
use crate::realm::event::Event;
use crate::realm::ids::TownId;
use crate::realm::model::{How, Plan, SiteKind};
use crate::realm::world::{Crossing, TieView, TownView};
use std::collections::BTreeMap;

/// The tie at which two towns' trade wears a road: kin realms settle at 50, allies at 45.
const ROAD_TIE: i32 = 45;

pub fn run(x: &mut Ctx) {
    roads(x);
    camps(x);
}

fn roads(x: &mut Ctx) {
    let ix = x.ix;
    let towns: BTreeMap<TownId, &TownView> = ix.w.towns.iter().map(|t| (t.id, t)).collect();
    let mut ties: Vec<&TieView> = ix.w.ties.iter().filter(|t| t.standing >= ROAD_TIE).collect();
    ties.sort_by_key(|t| (t.a, t.b));
    for t in ties {
        let (Some(a), Some(b)) = (towns.get(&t.a), towns.get(&t.b)) else { continue };
        let (lo, hi) = (a.land.min(b.land), a.land.max(b.land));
        let Some(link) = ix.geo.land(lo).link(hi).filter(|l| lo != hi && l.crossing != Crossing::Sea) else { continue };
        let (Some(from), Some(_)) = (x.town(lo), x.town(hi)) else { continue };
        let kind = if link.crossing == Crossing::Bridge { SiteKind::Bridge } else { SiteKind::Road };
        let builder = ix.barony(lo).map_or(&from.builder, |b| &b.culture).clone();
        let road = Plan { to: Some(hi), ..Plan::new(kind, lo, None, link.feature, builder, None) };
        if x.find(&road).is_none() {
            x.deed(road, 10, &[a.id.l(), b.id.l()]);
        }
    }
}

fn camps(x: &mut Ctx) {
    let ix = x.ix;
    for h in ix.s.houses.values() {
        let exiled = h.living()
            && ix.culture_of(h.id).landed
            && ix.realm(h.id).is_none()
            && !ix.members(h.id).is_empty();
        match ix.sites().of(h.id, SiteKind::Camp) {
            Some(camp) if !exiled => {
                let head = x.head(5, camp.land, &[], &[h.id.l()]).at_site(camp);
                x.emit(head, Event::SiteFell { site: camp.id, how: How::Abandoned });
            }
            None if exiled => {
                if let Some(town) = ix.sites().built_by(h.id).iter().rev().find(|s| s.settlement()) {
                    let camp = Plan::new(SiteKind::Camp, town.land, None, None, h.culture.clone(), Some(h.id));
                    x.deed(camp, 15, &[h.id.l()]);
                }
            }
            _ => {}
        }
    }
}
