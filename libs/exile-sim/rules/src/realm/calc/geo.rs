//! Hops between lands over the region graph, all pairs, by breadth-first search: over every link, and over land alone
//! (no sea lane), which is where roads run ([`Geo::way`]).

use crate::realm::ids::LandId;
use crate::realm::world::{Crossing, Land};
use std::collections::{BTreeMap, VecDeque};
use std::sync::Arc;

/// Hops reported between lands that do not connect.
pub const FAR: i32 = 99;

pub struct Geo {
    index: BTreeMap<LandId, usize>,
    lands: Arc<Vec<Land>>,
    hops: Vec<i32>,
    /// Hops over land alone: links that are not sea lanes.
    roads: Vec<i32>,
}

impl Geo {
    pub fn of(lands: &Arc<Vec<Land>>) -> Geo {
        let index: BTreeMap<LandId, usize> = lands.iter().enumerate().map(|(i, l)| (l.id, i)).collect();
        let hops = search(lands, &index, false);
        let roads = search(lands, &index, true);
        Geo { index, lands: lands.clone(), hops, roads }
    }

    pub fn hops(&self, a: LandId, b: LandId) -> i32 {
        match (self.index.get(&a), self.index.get(&b)) {
            (Some(i), Some(j)) => self.hops[i * self.lands.len() + j],
            _ => FAR,
        }
    }

    /// Hops between lands over land alone, [`FAR`] when only the sea joins them.
    pub fn road_hops(&self, a: LandId, b: LandId) -> i32 {
        match (self.index.get(&a), self.index.get(&b)) {
            (Some(i), Some(j)) => self.roads[i * self.lands.len() + j],
            _ => FAR,
        }
    }

    /// The lands a road walks from `a` to `b` over land, both ends included: each step to the neighbour one hop nearer
    /// `b` with the lowest id. Empty when only the sea joins them.
    pub fn way(&self, a: LandId, b: LandId) -> Vec<LandId> {
        let n = self.lands.len();
        let (Some(&i), Some(&j)) = (self.index.get(&a), self.index.get(&b)) else { return vec![] };
        if self.roads[i * n + j] == FAR {
            return vec![];
        }
        let mut out = vec![a];
        let mut u = i;
        while u != j {
            let mut next: Option<usize> = None;
            for l in &self.lands[u].links {
                let Some(&v) = self.index.get(&l.to) else { continue };
                if l.crossing == Crossing::Sea || self.roads[v * n + j] != self.roads[u * n + j] - 1 {
                    continue;
                }
                if next.is_none_or(|x| self.lands[v].id < self.lands[x].id) {
                    next = Some(v);
                }
            }
            let Some(v) = next else { return vec![] }; // links one way only: no road found
            u = v;
            out.push(self.lands[u].id);
        }
        out
    }

    pub fn adjacent(&self, a: LandId, b: LandId) -> bool {
        self.hops(a, b) == 1
    }

    /// A land of this world. An id that is not one is a fault.
    pub fn land(&self, id: LandId) -> &Land {
        match self.index.get(&id) {
            Some(i) => &self.lands[*i],
            None => panic!("unknown land {}", id.v),
        }
    }

    pub fn lands(&self) -> &[Land] {
        &self.lands
    }
}

/// All-pairs hops by breadth-first search, over every link or over land alone.
fn search(lands: &[Land], index: &BTreeMap<LandId, usize>, land_only: bool) -> Vec<i32> {
    let n = lands.len();
    let next: Vec<Vec<usize>> = lands
        .iter()
        .map(|l| {
            l.links
                .iter()
                .filter(|k| !land_only || k.crossing != Crossing::Sea)
                .filter_map(|k| index.get(&k.to).copied())
                .collect()
        })
        .collect();
    let mut hops = vec![FAR; n * n];
    for (s, d) in hops.chunks_mut(n.max(1)).enumerate() {
        d[s] = 0;
        let mut q = VecDeque::from([s]);
        while let Some(u) = q.pop_front() {
            for &v in &next[u] {
                if d[v] == FAR {
                    d[v] = d[u] + 1;
                    q.push_back(v);
                }
            }
        }
    }
    hops
}
