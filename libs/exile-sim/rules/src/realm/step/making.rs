//! Heirlooms are commissioned and lost. A wealthy ruler may mark an occasion this season: a CROWN for a coronation, a
//! BLADE or BANNER for a victory (a BLADE for a beast's slayer), a RING for a great wedding, a RELIC for a founding; a
//! few a year, the most salient first, each on a roll. The material is one of the maker's people's tags. Heirlooms leave
//! the world too: a sacked house may have one carried off (or lost in the burning), and once a year each kept heirloom
//! risks a mishap. Surrender in peace and a house's end are told elsewhere.

use super::{Ctx, matchmaking, vitals};
use crate::realm::calc::ground;
use crate::realm::event::{Cause, Event, Head, Loss, Occasion, Outcome, RealmEvent, Side};
use crate::realm::ids::{ArtifactId, HouseId, LandId};
use crate::realm::model::{Artifact, ArtifactForm, Person, Plan, Rank, SiteKind};
use crate::realm::people::Culture;
use std::cmp::Reverse;
use std::collections::BTreeSet;

struct Candidate<'a> {
    form: ArtifactForm,
    occasion: Occasion,
    maker: &'a Person,
    salience: i32,
    cause: Cause,
    at: &'a Head,
}

pub fn run(x: &mut Ctx) {
    let mut moved = BTreeSet::new();
    plunder(x, &mut moved);
    mishaps(x, &moved);
    commission(x);
}

fn commission(x: &mut Ctx) {
    let ix = x.ix;
    let year = |turn: i32| turn.div_euclid(4);
    let firsts = ix.s.artifacts.values().filter_map(|a| a.life.first());
    let made = firsts.filter(|c| year(c.turn) == year(x.turn)).count() as i32;
    let mut budget = x.t.artifacts_per_year - made;
    if budget <= 0 {
        return;
    }
    let mut cs: Vec<Candidate> = x.prior.iter().filter_map(|e| candidate(x, e)).collect();
    cs.sort_by_key(|c| (Reverse(c.salience), c.cause.event_id, c.maker.id));
    let mut marked = BTreeSet::new();
    for c in cs {
        if budget <= 0 {
            break;
        }
        let house = c.maker.house;
        if !c.maker.alive() || !wealthy(x, house) || !marked.insert(house) {
            continue;
        }
        if !x.chance(c.cause.event_id, 12, x.t.commission_permille) {
            continue;
        }
        budget -= 1;
        let cu = ix.culture_of(house);
        let material_tag = match cu.materials.len() {
            0 => "#c:ingots/iron".to_string(),
            n => cu.materials[x.pick(c.maker.id.l(), c.form as i32, n)].clone(),
        };
        let id = ArtifactId::new(x.new_id());
        let mut head = x.head(c.salience + 10, c.at.at, &[c.cause], &[c.maker.id.l(), id.l()]);
        if head.site.is_none() {
            head = head.like(c.at); // a beast slain where nobody lives
        }
        if c.form == ArtifactForm::Relic {
            head = shrine(x, cu, house, head);
        }
        let artifact = Artifact {
            id,
            form: c.form,
            material_tag,
            maker: c.maker.id,
            holder: Some(house),
            lost_at: None,
            lost_in: None,
            life: vec![head.cause()],
        };
        x.emit(head, Event::ArtifactMade { artifact, occasion: c.occasion });
    }
}

/// What an event this season might be marked with, and by whom.
fn candidate<'i>(x: &Ctx<'i, '_>, e: &'i RealmEvent) -> Option<Candidate<'i>> {
    use ArtifactForm::{Banner, Blade, Crown, Relic, Ring};
    let ix = x.ix;
    let (form, occasion, maker, salience) = match &e.what {
        Event::Usurped { title, .. } if title.rank != Rank::Barony => {
            (Crown, Occasion::Coronation, ix.holder(title), 70)
        }
        Event::Elevated { created: Some(title), .. } => (Crown, Occasion::Coronation, ix.holder(title), 65),
        Event::HeirSucceeded { holding, heir, house_head: true, .. }
            if ix.holding(*holding).is_some_and(|h| h.rank == Rank::Kingdom) =>
        {
            (Crown, Occasion::Coronation, ix.person(*heir), 60)
        }
        Event::PeaceMade { winner: Side::Attacker, .. } => {
            (Blade, Occasion::Victory, ix.ruler(HouseId::new(e.figure(0))), 50)
        }
        Event::PeaceMade { winner: Side::Defender, .. } => {
            (Banner, Occasion::Victory, ix.ruler(HouseId::new(e.figure(1))), 50)
        }
        Event::BeastSlain { hero, .. } => (Blade, Occasion::Victory, ix.person(*hero), 55),
        Event::Married { a, .. } => {
            let great = ix.person(*a).filter(|p| matchmaking::rank(ix, p) >= 2);
            (Ring, Occasion::Wedding, great, 30)
        }
        Event::HamletFounded { land, barony, .. } => {
            let house = ix.house_of(ix.top(ix.barony(*land).unwrap_or(barony)));
            (Relic, Occasion::Founding, house.and_then(|h| ix.ruler(h)), 35)
        }
        _ => return None,
    };
    Some(Candidate { form, occasion, maker: maker?, salience, cause: e.cause(), at: &e.head })
}

/// A relic is kept at its people's shrine: at the feature they want most on the land it was made for.
fn shrine(x: &mut Ctx, cu: &Culture, house: HouseId, head: Head) -> Head {
    if head.at == LandId::NONE {
        return head;
    }
    match ground::holiest(cu, x.ix.geo.land(head.at)) {
        Some(f) => x.place(Plan::new(SiteKind::Shrine, head.at, None, Some(f), cu.id.clone(), Some(house)), head),
        None => head,
    }
}

fn wealthy(x: &Ctx, house: HouseId) -> bool {
    x.ix.home_town(house).is_some_and(|t| t.treasury_copper >= x.t.commission_treasury)
}

/// A sacked or razed house may lose its first heirloom: carried off by the sacker, or lost in the burning.
fn plunder(x: &mut Ctx, moved: &mut BTreeSet<ArtifactId>) {
    let ix = x.ix;
    for e in x.prior {
        if !matches!(e.what, Event::SiegeSettled { outcome: Outcome::Sacked | Outcome::Razed, .. }) {
            continue;
        }
        let (sacker, sacked) = (HouseId::new(e.figure(0)), HouseId::new(e.figure(1)));
        let mut hall = ix.s.artifacts.values().filter(|a| a.holder == Some(sacked));
        let Some(a) = hall.find(|a| !moved.contains(&a.id)) else { continue };
        if !x.chance(e.head.id, 13, x.t.plunder_permille) {
            continue;
        }
        moved.insert(a.id);
        let kept = x.roll(e.head.id, 14) < 0.5 && ix.house(sacker).living();
        let (to, lost_at) = if kept { (Some(sacker), None) } else { (None, Some(e.head.at)) };
        let head = x.head(40, e.head.at, &[e.cause()], &[a.id.l(), sacker.l()]).like(&e.head);
        x.emit(head, Event::ArtifactMoved { artifact: a.id, to, lost_at, how: Loss::Plundered });
    }
}

/// Once a year, in winter, each kept heirloom risks fire, flood or a wreck, and is lost near its house's seat.
fn mishaps(x: &mut Ctx, moved: &BTreeSet<ArtifactId>) {
    if x.turn.rem_euclid(4) != 3 {
        return;
    }
    let ix = x.ix;
    for a in ix.s.artifacts.values() {
        let Some(house) = a.holder.filter(|_| !moved.contains(&a.id)) else { continue };
        if !x.chance(a.id.l(), 15, x.t.loss_permille) {
            continue;
        }
        let home = vitals::home(ix, house);
        let head = x.head(35, home, &[], &[a.id.l(), house.l()]);
        let lost_at = Some(home).filter(|l| *l != LandId::NONE);
        x.emit(head, Event::ArtifactMoved { artifact: a.id, to: None, lost_at, how: Loss::Mishap });
    }
}
