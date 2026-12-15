//! Beasts. The land leads: a beast of the config's roster wakes only at a den its kind takes, a feature no standing site
//! but a crypt holds and no lair ever did, or a ruin on a land no settlement stands on, on a roll a season, and a Starfall that
//! strikes a crater wakes a beast that dens there at once. Its waking makes its lair, and the people of that land name
//! it. A beast falls on the nearest town in its reach on a roll: some of its people die, a hamlet left too few to stand
//! is ravaged to a ruin, a member of the house that held it may fall, and that house is wronged. Each season a wronged
//! house may send a hero, its boldest untitled adult, to the lair: the hero wins at p = valour / (valour + might) and is
//! named for the kill, or dies there. A beast never slain lives on at its lair. Towns near players and players' own are
//! never raided (their raids are fought on-screen, not here).

use super::Ctx;
use crate::dice;
use crate::realm::event::{Death, Event, Outcome};
use crate::realm::ids::{BeastId, HouseId, LandId, PersonId, TownId};
use crate::realm::index::Index;
use crate::realm::model::{Beast, How, Person, Plan, SiteKind};
use crate::realm::people::{BeastKind, TraitTag};
use crate::realm::world::{FeatureKind, ShockKind, TownRank, TownView};
use std::cmp::Reverse;
use std::collections::BTreeSet;

/// Chance a season that a wronged house sends a hero, permille.
const HUNT_PERMILLE: i32 = 120;
/// Share of a raided town's people killed, percent.
const RAID_DEAD: i32 = 10;
/// Chance a raid kills a named member of the house that held the town, permille.
const KIN_PERMILLE: i32 = 250;
/// Lands per beast awake at once.
const LANDS_PER_BEAST: usize = 12;
const SALT: i32 = 0xBEA57;

/// A place a beast may den: a land's feature, or a ruin (its slot, and its feature if it stood on one).
struct Den {
    land: LandId,
    slot: Option<i32>,
    feature: Option<i32>,
}

/// Where on a land a den is; a place holds one.
type Place = (LandId, Option<i32>);

/// Who has died and what has been slain this step.
#[derive(Default)]
struct Toll {
    fallen: BTreeSet<PersonId>,
    slain: BTreeSet<BeastId>,
}

pub fn run(x: &mut Ctx) {
    if x.c.beasts.is_empty() {
        return;
    }
    let mut toll = Toll::default();
    hunt(x, &mut toll);
    raid(x, &mut toll);
    wake(x, toll.slain.len());
}

// The hunt.

fn hunt(x: &mut Ctx, toll: &mut Toll) {
    let ix = x.ix;
    for b in ix.s.beasts.values().filter(|b| b.alive()) {
        for h in &b.wronged {
            if !ix.house(*h).living() || !x.chance(b.id.l() * 31 + h.l(), 5, HUNT_PERMILLE) {
                continue;
            }
            let Some(hero) = hero(ix, *h, toll) else { continue };
            fight(x, b, hero, toll);
            break;
        }
    }
}

/// The house's boldest untitled adult (titles change hands only by succession).
fn hero<'a>(ix: &Index<'a>, h: HouseId, toll: &Toll) -> Option<&'a Person> {
    let free = ix.untitled(h).filter(|p| !toll.fallen.contains(&p.id));
    free.max_by_key(|p| (valour(p), Reverse(p.eldest())))
}

/// 60, +20 each for pride and ambition, +15 a siege taken, +40 a beast slain before.
fn valour(p: &Person) -> i32 {
    let bold = [TraitTag::Proud, TraitTag::Ambitious].into_iter().filter(|t| p.has(*t)).count() as i32;
    60 + 20 * bold + 15 * p.deed_count("siege") + 40 * p.deed_count("beast")
}

fn fight(x: &mut Ctx, b: &Beast, hero: &Person, toll: &mut Toll) {
    let k = x.c.beast(&b.kind);
    let lair = x.ix.sites().get(b.lair);
    let v = valour(hero);
    let figures = [hero.id.l(), b.id.l()];
    if x.roll(hero.id.l(), 6) * f64::from(v + k.might) >= f64::from(v) {
        toll.fallen.insert(hero.id);
        let head = x.head(35, b.land, &[lair.made], &figures).at_site(lair);
        x.emit(head, Event::PersonDied { person: hero.id, death: Death::Beast });
        return;
    }
    let head = x.head(60, b.land, &[lair.made], &figures).at_site(lair);
    let won = x.emit(head, Event::BeastSlain { beast: b.id, hero: hero.id });
    toll.slain.insert(b.id);
    let head = x.head(0, b.land, &[won], &[b.id.l()]).at_site(lair);
    x.emit(head, Event::SiteFell { site: lair.id, how: How::Cleared });
    if hero.epithet_key.is_none() {
        let head = x.head(40, b.land, &[won], &[hero.id.l()]).at_site(lair);
        x.emit(head, Event::EpithetEarned { person: hero.id, epithet: k.epithet.clone() });
    }
}

// Raids.

fn raid(x: &mut Ctx, toll: &mut Toll) {
    let razed = x.prior.iter().filter_map(|e| match e.what {
        Event::SiegeSettled { town, outcome: Outcome::Razed, .. } => Some(town),
        _ => None,
    });
    let mut struck: BTreeSet<TownId> = razed.collect();
    for b in x.ix.s.beasts.values() {
        let k = x.c.beast(&b.kind);
        if !b.alive() || toll.slain.contains(&b.id) || !x.chance(b.id.l(), 4, k.raid_permille) {
            continue;
        }
        if let Some(t) = prey(x, b, k, &struck) {
            struck.insert(t.id);
            fall(x, b, t, toll);
        }
    }
}

/// The nearest town in reach that is not a player's nor near one; of equals, one by the dice.
fn prey<'a>(x: &Ctx<'_, 'a>, b: &Beast, k: &BeastKind, struck: &BTreeSet<TownId>) -> Option<&'a TownView> {
    let geo = x.ix.geo;
    let open = |t: &&TownView| !t.player && !t.near_players && !struck.contains(&t.id);
    let towns = || x.ix.w.towns.iter().filter(open).map(|t| (geo.hops(b.land, t.land), t));
    let best = towns().map(|(hops, _)| hops).filter(|hops| *hops <= k.reach).min()?;
    let mut near: Vec<&TownView> = towns().filter(|(hops, _)| *hops == best).map(|(_, t)| t).collect();
    near.sort_by_key(|t| t.id);
    Some(near[x.pick(b.id.l(), 7, near.len())])
}

fn fall(x: &mut Ctx, b: &Beast, t: &TownView, toll: &mut Toll) {
    let ix = x.ix;
    let barony = ix.barony(t.land);
    let wronged = barony.and_then(|h| ix.house_of(h));
    let dead = (t.population * RAID_DEAD / 100).max(1);
    let spared = barony.is_some_and(|h| h.chartered);
    let razed = t.rank == TownRank::Hamlet && t.population - dead < 3 && !spared;
    let named = barony.filter(|_| b.namer.is_none()).map(|h| h.culture.clone());
    let mut figures = vec![b.id.l(), t.id.l()];
    figures.extend(wronged.map(HouseId::l));
    let made = ix.sites().get(b.lair).made;
    let head = x.head(if razed { 45 } else { 35 }, t.land, &[made], &figures);
    let place = head.clone();
    let cause = x.emit(head, Event::BeastRaided { beast: b.id, town: t.id, wronged, dead, razed, named });
    if razed && let Some(s) = x.town(t.land).cloned() {
        let head = x.head(0, t.land, &[cause], &[t.id.l()]).at_site(&s);
        x.emit(head, Event::SiteFell { site: s.id, how: How::Ravaged });
    }
    let Some(house) = wronged.filter(|_| x.chance(cause.event_id, 8, KIN_PERMILLE)) else { return };
    let kin = ix.untitled(house).find(|p| !toll.fallen.contains(&p.id));
    if let Some(p) = kin {
        toll.fallen.insert(p.id);
        let head = x.head(30, t.land, &[cause], &[p.id.l()]).like(&place);
        x.emit(head, Event::PersonDied { person: p.id, death: Death::Beast });
    }
}

// Waking.

fn wake(x: &mut Ctx, slain_now: usize) {
    let ix = x.ix;
    let mut awake = ix.s.beasts.values().filter(|b| b.alive()).count() - slain_now;
    let cap = (ix.geo.lands().len() / LANDS_PER_BEAST).max(1);
    // A crypt does not keep a beast out of its cave (Ian, 2026-12-14, #1562): every house digs one, and with the demesne
    // limit raising more houses the crypts had taken every den.
    let holds = ix.s.sites.values().filter(|s| {
        s.kind == SiteKind::Lair || (s.standing() && s.feature.is_some() && s.kind != SiteKind::Tomb)
    });
    let mut taken: BTreeSet<Place> = holds.map(|s| (s.land, s.feature)).collect();
    for k in x.c.beasts.values() {
        if awake >= cap {
            return;
        }
        let mut dens = dens(ix, k, &taken);
        let subject = dice::hash(0, dice::java_hash(&k.id), 0, SALT);
        if dens.iter().any(|d| starfall(ix, d)) {
            dens.retain(|d| starfall(ix, d));
        } else if !x.chance(subject, 1, k.wake_permille) {
            continue;
        }
        if dens.is_empty() {
            continue;
        }
        let d = &dens[x.pick(subject, 2, dens.len())];
        taken.insert((d.land, d.feature));
        awake += 1;
        let id = BeastId::new(x.new_id());
        let head = x.head(45, d.land, &[], &[id.l()]);
        let head = x.place(Plan::new(SiteKind::Lair, d.land, d.slot, d.feature, Beast::wild(), None), head);
        let Some(lair) = head.site else { continue };
        let beast = Beast {
            id,
            kind: k.id.clone(),
            land: d.land,
            lair,
            woke: x.turn,
            namer: ix.barony(d.land).map(|h| h.culture.clone()),
            wronged: BTreeSet::new(),
            slain: None,
        };
        x.emit(head, Event::BeastWoke { beast });
    }
}

/// Where this kind may den: its features on every land, then the ruins on lands no settlement stands on.
fn dens(ix: &Index, k: &BeastKind, taken: &BTreeSet<Place>) -> Vec<Den> {
    let mut out = vec![];
    let mut lands: Vec<_> = ix.geo.lands().iter().collect();
    lands.sort_by_key(|l| l.id);
    for l in lands {
        let mut seen: BTreeSet<Option<i32>> = BTreeSet::new();
        let mut free = |feature| !taken.contains(&(l.id, feature)) && seen.insert(feature);
        for (i, f) in l.features.iter().enumerate() {
            let feature = Some(i as i32);
            if k.dens.contains(&f.kind) && free(feature) {
                out.push(Den { land: l.id, slot: None, feature });
            }
        }
        let on = ix.sites().on(l.id);
        if !k.ruins || on.iter().any(|s| s.lived_in()) {
            continue;
        }
        for s in on.iter().filter(|s| s.settlement()) {
            if free(s.feature) {
                out.push(Den { land: l.id, slot: s.slot, feature: s.feature });
            }
        }
    }
    out
}

/// A Starfall struck this den's crater this season.
fn starfall(ix: &Index, d: &Den) -> bool {
    let crater = d.feature.is_some_and(|i| ix.geo.land(d.land).feature(i).kind == FeatureKind::Crater);
    crater && ix.w.shocks.iter().any(|s| s.kind == ShockKind::Starfall && s.lands.contains(&d.land))
}
