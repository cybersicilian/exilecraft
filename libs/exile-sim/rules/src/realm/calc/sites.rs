//! Lookups over the site ledger of one frozen state.

use crate::realm::ids::{HouseId, LandId, SiteId};
use crate::realm::model::{Plan, Site, SiteKind};
use std::collections::BTreeMap;

pub struct Sites<'a> {
    all: &'a BTreeMap<SiteId, Site>,
    by_land: BTreeMap<LandId, Vec<&'a Site>>,
    by_house: BTreeMap<HouseId, Vec<&'a Site>>,
}

impl<'a> Sites<'a> {
    pub fn new(all: &'a BTreeMap<SiteId, Site>) -> Self {
        let mut by_land: BTreeMap<LandId, Vec<&Site>> = BTreeMap::new();
        let mut by_house: BTreeMap<HouseId, Vec<&Site>> = BTreeMap::new();
        for s in all.values() {
            by_land.entry(s.land).or_default().push(s);
            if let Some(h) = s.house {
                by_house.entry(h).or_default().push(s);
            }
        }
        Sites { all, by_land, by_house }
    }

    pub fn get(&self, id: SiteId) -> &'a Site {
        &self.all[&id]
    }

    /// The sites on a land, oldest first.
    pub fn on(&self, land: LandId) -> &[&'a Site] {
        self.by_land.get(&land).map_or(&[], Vec::as_slice)
    }

    /// Where the land's events happen; of equals, the newest.
    pub fn dwelling(&self, land: LandId) -> Option<&'a Site> {
        let mut best: Option<(i32, &Site)> = None;
        for s in self.on(land) {
            if let Some(d) = s.dwelling()
                && best.is_none_or(|(b, _)| d <= b)
            {
                best = Some((d, s));
            }
        }
        best.map(|(_, s)| s)
    }

    /// The sites a house built, oldest first.
    pub fn built_by(&self, house: HouseId) -> &[&'a Site] {
        self.by_house.get(&house).map_or(&[], Vec::as_slice)
    }

    /// The house's standing site of this kind, the oldest if it has several.
    pub fn of(&self, house: HouseId, kind: SiteKind) -> Option<&'a Site> {
        self.built_by(house).iter().copied().find(|s| s.kind == kind && s.standing())
    }

    /// The site this plan names, if it is made already.
    pub fn find(&self, p: &Plan) -> Option<&'a Site> {
        self.on(p.land).iter().copied().find(|s| p.is(s))
    }
}
