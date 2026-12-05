//! What the history reads of the land: where a people settles, where it keeps its dead and its holy things, and how a
//! war comes in. Ties go to the lower land id, slot and feature.

use super::geo::{FAR, Geo};
use crate::realm::ids::LandId;
use crate::realm::people::Culture;
use crate::realm::world::{FeatureKind, Land, Link, SiteSlot};

/// The land's first cave, where the dead and the hoards are kept.
pub fn cave(land: &Land) -> Option<i32> {
    land.features.iter().position(|f| f.kind == FeatureKind::Cave).map(|i| i as i32)
}

/// The feature of this land the people wants most; None when it wants none of them.
pub fn holiest(cu: &Culture, land: &Land) -> Option<i32> {
    let mut best = None;
    let mut want = 0;
    for (i, f) in land.features.iter().enumerate() {
        let w = cu.wants(f.kind);
        if w > want {
            best = Some(i as i32);
            want = w;
        }
    }
    best
}

/// One appeal point of a wanted feature outweighs a preferred land kind.
const FEATURE: i32 = 10;

/// What the people wants of the feature a site sits on, then whether the land is of a kind it prefers.
pub fn appeal(cu: &Culture, land: &Land, slot: &SiteSlot) -> i32 {
    let want = slot.feature.map_or(0, |i| cu.wants(land.feature(i).kind));
    want * FEATURE + i32::from(cu.prefers.contains(&land.kind_tag))
}

/// The land's most appealing free site for this people among those `open` allows.
pub fn best_slot<'a>(cu: &Culture, land: &'a Land, open: impl Fn(&Land, &SiteSlot) -> bool) -> Option<&'a SiteSlot> {
    let mut best: Option<&SiteSlot> = None;
    for s in &land.free_sites {
        if open(land, s) && best.is_none_or(|b| appeal(cu, land, s) > appeal(cu, land, b)) {
            best = Some(s);
        }
    }
    best
}

/// The best site on any of these lands among those `open` allows, by appeal, then land id.
pub fn best_site<'a>(
    cu: &Culture,
    lands: impl IntoIterator<Item = &'a Land>,
    open: impl Fn(&Land, &SiteSlot) -> bool,
) -> Option<(&'a Land, &'a SiteSlot)> {
    lands
        .into_iter()
        .filter_map(|l| best_slot(cu, l, &open).map(|s| (l, s)))
        .min_by_key(|(l, s)| (-appeal(cu, l, s), l.id))
}

/// The link into `target` from the attacker's lands: from the neighbour nearest them, by the easiest crossing among
/// those. None when the target is one of them or has no links.
pub fn way_in<'a>(geo: &'a Geo, target: LandId, from: &[LandId]) -> Option<&'a Link> {
    if from.contains(&target) {
        return None;
    }
    geo.land(target).links.iter().min_by_key(|l| {
        let near = from.iter().map(|f| geo.hops(l.to, *f)).min().unwrap_or(FAR);
        (near, l.crossing.defence(), l.to)
    })
}

/// The defence a crossing lends, permille (1000 with no crossing).
pub fn crossing_defence(link: Option<&Link>) -> i64 {
    link.map_or(1000, |l| l.crossing.defence().into())
}
