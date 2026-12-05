//! Who inherits under each law. Eldest child (and partition's primary): eldest child, then eldest sibling, then the
//! spouse. Eldest kin: sibling, then child, then spouse. Elective: the direct vassals vote, weighted by power and
//! opinion; the unhappy vote for themselves. Appointed: the liege's strongest vassal, else the holding's own, else the
//! eldest adult of the house.

use crate::realm::ids::{HouseId, PersonId};
use crate::realm::index::Index;
use crate::realm::model::{Holding, Person};
use crate::realm::people::SuccessionLaw;
use std::cmp::Reverse;
use std::collections::BTreeMap;

/// `law` is false only for the spouse fallback.
pub struct Pick<'a> {
    pub heir: &'a Person,
    pub law: bool,
    pub via_marriage: bool,
}

impl<'a> Pick<'a> {
    pub fn by_law(heir: &'a Person) -> Self {
        Pick { heir, law: true, via_marriage: false }
    }
}

fn may_inherit(ix: &Index, p: &Person) -> bool {
    p.alive() && ix.culture_of(p.house).landed
}

/// Living people whose people may hold land, eldest first.
pub fn eligible<'a>(ix: &Index<'a>, ps: &[&'a Person]) -> Vec<&'a Person> {
    let mut out: Vec<&Person> = ps.iter().copied().filter(|p| may_inherit(ix, p)).collect();
    out.sort_by_key(|p| p.eldest());
    out
}

pub fn pick<'a>(ix: &Index<'a>, h: &Holding, d: &Person) -> Option<Pick<'a>> {
    let law = ix.culture_of(d.house).law;
    let kids = eligible(ix, ix.children(d.id));
    let sibs = siblings(ix, d);
    let eldest = |first: &[&'a Person], then: &[&'a Person]| first.first().or(then.first()).copied();
    let chosen = match law {
        SuccessionLaw::EldestChild | SuccessionLaw::Partition => eldest(&kids, &sibs),
        SuccessionLaw::EldestKin => eldest(&sibs, &kids),
        SuccessionLaw::Elective => elect(ix, h, &kids, &sibs),
        SuccessionLaw::Appointed => appoint(ix, h, d),
        SuccessionLaw::Landless => return None,
    };
    chosen.map(Pick::by_law).or_else(|| {
        let spouse = d.spouse.and_then(|s| ix.person(s)).filter(|s| may_inherit(ix, s))?;
        Some(Pick { heir: spouse, law: false, via_marriage: true })
    })
}

fn siblings<'a>(ix: &Index<'a>, d: &Person) -> Vec<&'a Person> {
    let mut out: Vec<&Person> = vec![];
    for parent in [d.father, d.mother].into_iter().flatten() {
        for k in ix.children(parent) {
            if k.id != d.id && !out.iter().any(|o| o.id == k.id) {
                out.push(k);
            }
        }
    }
    eligible(ix, &out)
}

fn elect<'a>(ix: &Index<'a>, h: &Holding, kids: &[&'a Person], sibs: &[&'a Person]) -> Option<&'a Person> {
    let eldest_kin = kids.iter().chain(sibs).copied().filter(|p| ix.adult(p)).min_by_key(|p| p.eldest());
    let mut votes: BTreeMap<PersonId, (i64, &Person)> = BTreeMap::new();
    for v in ix.vassals(h) {
        if v.holder == h.holder {
            continue;
        }
        let Some(vh) = ix.holder(v).filter(|p| may_inherit(ix, p)) else { continue };
        let choice = eldest_kin.filter(|_| v.opinion >= 0).unwrap_or(vh);
        votes.entry(choice.id).or_insert((0, choice)).0 += ix.power(v) * i64::from(v.opinion + 100) + 1;
    }
    let winner = votes.into_values().max_by_key(|(n, p)| (*n, Reverse(p.id))).map(|(_, p)| p);
    winner.or_else(|| kids.first().or(sibs.first()).copied())
}

fn appoint<'a>(ix: &Index<'a>, h: &Holding, d: &Person) -> Option<&'a Person> {
    let peers = ix.liege(h).and_then(|l| strongest(ix, ix.vassals(l), h));
    let own = || strongest(ix, ix.vassals(h), h);
    let house = || eligible(ix, ix.members(d.house)).into_iter().find(|p| ix.adult(p));
    peers.or_else(own).or_else(house)
}

fn strongest<'a>(ix: &Index<'a>, among: &[&'a Holding], not: &Holding) -> Option<&'a Person> {
    let mut best: Option<(i64, &Person)> = None;
    for v in among {
        if v.id == not.id || v.holder == not.holder {
            continue;
        }
        let Some(p) = ix.holder(v).filter(|p| may_inherit(ix, p) && ix.adult(p)) else { continue };
        if best.is_none_or(|(power, _)| ix.power(v) > power) {
            best = Some((ix.power(v), p));
        }
    }
    best.map(|(_, p)| p)
}

/// A landless cadet to hold new land for the realm: the ruler's youngest adult child who holds nothing and is not the
/// eldest, else any adult of the house who holds nothing (never the ruler or the eldest child).
pub fn cadet<'a>(ix: &Index<'a>, house: HouseId, realm: &Holding) -> Option<&'a Person> {
    let ruler = realm.holder?;
    let mut kids = ix.children(ruler).iter().copied().filter(|k| k.alive() && k.house == house);
    let eldest = kids.next().map(|k| k.id);
    let younger = kids.filter(|k| ix.adult(k) && !ix.titled(k.id)).max_by_key(|k| k.eldest());
    younger.or_else(|| ix.untitled(house).find(|p| Some(p.id) != eldest && p.id != ruler))
}
