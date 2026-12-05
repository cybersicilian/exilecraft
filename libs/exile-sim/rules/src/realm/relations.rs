//! How two houses' realms stand: R = mean(border town ties) + 20·alliance + 15·marriage − 30·always hostile −
//! Σ grudge heat/5, clamped to -100..100. Computed fresh from the frozen state and the world's ties.

use super::ids::HouseId;
use super::index::Index;
use super::model::{Pact, PactKind, War};
use std::cell::RefCell;
use std::collections::BTreeMap;

type Pair = (HouseId, HouseId);

fn pair(a: HouseId, b: HouseId) -> Pair {
    (a.min(b), a.max(b))
}

pub(super) struct Relations {
    /// Sum and count of the border towns' ties.
    border: BTreeMap<Pair, (i64, i64)>,
    ties: RefCell<BTreeMap<Pair, i32>>,
}

impl Relations {
    pub(super) fn new(ix: &Index) -> Self {
        let towns: BTreeMap<_, _> = ix.w.towns.iter().map(|t| (t.id, t)).collect();
        let mut border: BTreeMap<Pair, (i64, i64)> = BTreeMap::new();
        for tie in &ix.w.ties {
            let (Some(a), Some(b)) = (towns.get(&tie.a), towns.get(&tie.b)) else { continue };
            if ix.geo.hops(a.land, b.land) > 1 {
                continue;
            }
            let (Some(ha), Some(hb)) = (ix.realm_house(a.land), ix.realm_house(b.land)) else { continue };
            if ha == hb {
                continue;
            }
            let acc = border.entry(pair(ha, hb)).or_default();
            acc.0 += i64::from(tie.standing);
            acc.1 += 1;
        }
        Relations { border, ties: RefCell::default() }
    }
}

impl Index<'_> {
    /// Whether the two realms share a border with towns on both sides.
    pub fn borders(&self, a: HouseId, b: HouseId) -> bool {
        self.relations().border.contains_key(&pair(a, b))
    }

    /// R between two houses' realms. A landless side brings its people's baseline instead of borders.
    pub fn tie(&self, a: HouseId, b: HouseId) -> i32 {
        if a == b {
            return 100;
        }
        let rel = self.relations();
        if let Some(t) = rel.ties.borrow().get(&pair(a, b)) {
            return *t;
        }
        let t = self.compute_tie(a, b);
        rel.ties.borrow_mut().insert(pair(a, b), t);
        t
    }

    fn compute_tie(&self, a: HouseId, b: HouseId) -> i32 {
        let baseline = |h| i64::from(self.culture_of(h).baseline);
        let mut r = match (self.realm(a), self.realm(b)) {
            (Some(_), Some(_)) => self.relations().border.get(&pair(a, b)).map_or(0, |(sum, n)| sum / n),
            (None, None) => (baseline(a) + baseline(b)) / 2,
            (None, Some(_)) => baseline(a),
            (Some(_), None) => baseline(b),
        };
        if let Some(p) = self.pact(a, b, PactKind::Alliance) {
            r += if p.marriage { 35 } else { 20 };
        }
        if self.culture_of(a).hostile_to(self.culture_of(b)) {
            r -= 30;
        }
        r -= i64::from((self.heat(a, b) + self.heat(b, a)) / 5);
        r.clamp(-100, 100) as i32
    }

    pub fn pact(&self, a: HouseId, b: HouseId, kind: PactKind) -> Option<&Pact> {
        self.s.pacts.get(&Pact::key_of(a, b, kind))
    }

    pub fn allied(&self, a: HouseId, b: HouseId) -> bool {
        self.pact(a, b, PactKind::Alliance).is_some()
    }

    /// Heat of the grudges `holder` bears `against`.
    pub fn heat(&self, holder: HouseId, against: HouseId) -> i32 {
        let sworn = self.s.grudges.values().filter(|g| g.holder == holder && g.against == against);
        sworn.map(|g| g.heat).sum()
    }

    pub fn war_of(&self, h: HouseId) -> Option<&War> {
        self.s.wars.values().find(|w| w.involves(h))
    }

    pub fn at_war(&self, a: HouseId, b: HouseId) -> bool {
        self.s.wars.values().any(|w| (w.attacks(a) && w.defends(b)) || (w.defends(a) && w.attacks(b)))
    }

    /// Whether some third house is at war with both.
    pub fn shared_enemy(&self, a: HouseId, b: HouseId) -> bool {
        let sides = self.s.wars.values().flat_map(|w| [w.attacker, w.defender]);
        sides.into_iter().any(|x| x != a && x != b && self.at_war(a, x) && self.at_war(b, x))
    }
}
