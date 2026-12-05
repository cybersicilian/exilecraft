//! Draws the fixed de jure map at genesis: lands clump into duchies of 3 to 6 adjoining lands, duchies into kingdoms of 2
//! to 5 adjoining duchies, by seeded breadth-first growth from the lowest free id. A leftover clump too small to stand
//! joins its neighbour.

use crate::dice;
use crate::realm::ids::{HoldingId, LandId};
use crate::realm::model::DeJure;
use crate::realm::world::Land;
use std::collections::{BTreeMap, BTreeSet, VecDeque};
use std::ops::RangeInclusive;

const STEP: i32 = 98;

type Graph = BTreeMap<i32, BTreeSet<i32>>;

pub(super) fn build(lands: &[Land], seed: i64, mut id: impl FnMut() -> i32) -> DeJure {
    let adj: Graph = lands.iter().map(|l| (l.id.v, l.neighbours().map(|n| n.v).collect())).collect();
    let duchies = clump(&adj, 3..=6, seed, 1);
    let of = |land: &i32| duchies.iter().position(|d| d.contains(land)).map_or(-1, |i| i as i32);
    let beside = |i: i32, d: &[i32]| d.iter().flat_map(|l| &adj[l]).map(of).filter(|n| *n != i).collect();
    let dadj: Graph = (0..).zip(&duchies).map(|(i, d)| (i, beside(i, d))).collect();
    let kingdoms = clump(&dadj, 2..=5, seed, 2);
    let ids: Vec<HoldingId> = duchies.iter().map(|_| HoldingId::new(id())).collect();
    DeJure {
        duchies: ids.iter().copied().zip(duchies.into_iter().map(|d| sorted(d, LandId::new))).collect(),
        kingdoms: kingdoms
            .into_iter()
            .map(|k| (HoldingId::new(id()), sorted(k, |i| ids[i as usize])))
            .collect(),
    }
}

fn sorted<T>(mut v: Vec<i32>, make: impl Fn(i32) -> T) -> Vec<T> {
    v.sort();
    v.into_iter().map(make).collect()
}

/// Seeded breadth-first clumps of a size in range over a graph; undersized leftovers merge into a neighbouring clump.
fn clump(adj: &Graph, size: RangeInclusive<i32>, seed: i64, salt: i32) -> Vec<Vec<i32>> {
    let least = *size.start() as usize;
    let mut owner: BTreeMap<i32, usize> = BTreeMap::new();
    let mut out: Vec<Vec<i32>> = vec![];
    for start in adj.keys() {
        if owner.contains_key(start) {
            continue;
        }
        let spread = size.end() - size.start() + 1;
        let target = least + dice::pick(seed, *start, STEP, salt.into(), 0, spread) as usize;
        let mut group = vec![];
        let mut q = VecDeque::from([*start]);
        while group.len() < target
            && let Some(u) = q.pop_front()
        {
            if owner.contains_key(&u) {
                continue;
            }
            owner.insert(u, out.len());
            group.push(u);
            q.extend(adj[&u].iter().filter(|n| !owner.contains_key(n)));
        }
        out.push(group);
    }
    for i in (0..out.len()).rev() {
        if out[i].len() >= least || out.len() == 1 {
            continue;
        }
        let into = out[i].iter().flat_map(|u| &adj[u]).map(|n| owner[n]).find(|o| *o != i);
        if let Some(into) = into {
            let g = std::mem::take(&mut out[i]);
            owner.extend(g.iter().map(|u| (*u, into)));
            out[into].extend(g);
        }
    }
    out.retain(|g| !g.is_empty());
    out
}
