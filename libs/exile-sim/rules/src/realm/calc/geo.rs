//! Hops between lands over the region graph, all pairs, by breadth-first search.

use crate::realm::ids::LandId;
use crate::realm::world::Land;
use std::collections::{BTreeMap, VecDeque};
use std::sync::Arc;

/// Hops reported between lands that do not connect.
pub const FAR: i32 = 99;

pub struct Geo {
    index: BTreeMap<LandId, usize>,
    lands: Arc<Vec<Land>>,
    hops: Vec<i32>,
}

impl Geo {
    pub fn of(lands: &Arc<Vec<Land>>) -> Geo {
        let n = lands.len();
        let index: BTreeMap<LandId, usize> = lands.iter().enumerate().map(|(i, l)| (l.id, i)).collect();
        let next: Vec<Vec<usize>> =
            lands.iter().map(|l| l.neighbours().filter_map(|nb| index.get(&nb).copied()).collect()).collect();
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
        Geo { index, lands: lands.clone(), hops }
    }

    pub fn hops(&self, a: LandId, b: LandId) -> i32 {
        match (self.index.get(&a), self.index.get(&b)) {
            (Some(i), Some(j)) => self.hops[i * self.lands.len() + j],
            _ => FAR,
        }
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
