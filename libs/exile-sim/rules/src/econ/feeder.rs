//! Roads that feed a capital (#2326), ported from `FeederTree`. Places sit in nested groups, each under a capital; in
//! each group every member but the capital feeds one other member nearer the capital: the one cheapest to reach,
//! counting [`LEAN`] of how far that one still is from the capital. Pure and deterministic, in member order.

use std::collections::{BTreeMap, BTreeSet};

/// How much of the next place's own distance to the capital counts against it: 0 chains sideways, 1 makes spokes.
pub const LEAN: f64 = 0.5;

/// A group under a capital: its own places and its parts. A place belongs to one group only.
#[derive(Clone, Debug)]
pub struct Group<K> {
    pub capital: K,
    pub places: Vec<K>,
    pub parts: Vec<Group<K>>,
}

impl<K: Ord + Clone> Group<K> {
    /// A group of places with no parts.
    pub fn of(capital: K, places: Vec<K>) -> Self {
        Group { capital, places, parts: Vec::new() }
    }

    /// Its own places, then its parts' capitals, each once.
    pub fn members(&self) -> Vec<K> {
        let mut seen = BTreeSet::new();
        let mut out = Vec::new();
        for m in self.places.iter().chain(self.parts.iter().map(|p| &p.capital)) {
            if seen.insert(m.clone()) {
                out.push(m.clone());
            }
        }
        out
    }
}

/// The feeds `(from, to)` of one group and every group under it. Errors when a capital is no member or a place is in
/// two groups.
pub fn feeds<K: Ord + Clone + std::fmt::Debug>(
    root: &Group<K>,
    distance: &dyn Fn(&K, &K) -> f64,
) -> Result<Vec<(K, K)>, String> {
    let mut out = Vec::new();
    let mut fed = BTreeSet::new();
    collect(root, distance, &mut out, &mut fed)?;
    Ok(out)
}

fn collect<K: Ord + Clone + std::fmt::Debug>(
    g: &Group<K>,
    distance: &dyn Fn(&K, &K) -> f64,
    out: &mut Vec<(K, K)>,
    fed: &mut BTreeSet<K>,
) -> Result<(), String> {
    let members = g.members();
    if !members.contains(&g.capital) {
        return Err(format!("capital {:?} is neither a place nor a part's capital", g.capital));
    }
    let to_capital: BTreeMap<&K, f64> =
        members.iter().map(|m| (m, if *m == g.capital { 0.0 } else { distance(m, &g.capital) })).collect();
    for n in &members {
        if *n == g.capital {
            continue;
        }
        if !fed.insert(n.clone()) {
            return Err(format!("{n:?} feeds in two groups"));
        }
        out.push((n.clone(), next(n, &members, &g.capital, &to_capital, distance)));
    }
    for p in &g.parts {
        collect(p, distance, out, fed)?;
    }
    Ok(())
}

/// Nearer the capital, ties broken by id, so feeds never run in a circle.
fn nearer<K: Ord>(m: &K, n: &K, to_capital: &BTreeMap<&K, f64>) -> bool {
    match to_capital[m].total_cmp(&to_capital[n]) {
        std::cmp::Ordering::Less => true,
        std::cmp::Ordering::Equal => m < n,
        std::cmp::Ordering::Greater => false,
    }
}

fn next<K: Ord + Clone>(
    n: &K,
    members: &[K],
    capital: &K,
    to_capital: &BTreeMap<&K, f64>,
    distance: &dyn Fn(&K, &K) -> f64,
) -> K {
    let mut best = capital.clone();
    let mut best_cost = to_capital[n];
    for m in members {
        if m == n || m == capital || !nearer(m, n, to_capital) {
            continue;
        }
        let cost = distance(n, m) + LEAN * to_capital[m];
        if cost < best_cost || (cost == best_cost && *m < best) {
            best = m.clone();
            best_cost = cost;
        }
    }
    best
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::BTreeMap;

    fn dist<'a>(at: &'a BTreeMap<&'static str, (f64, f64)>) -> impl Fn(&&'static str, &&'static str) -> f64 + 'a {
        move |a, b| libm::hypot(at[a].0 - at[b].0, at[a].1 - at[b].1)
    }

    fn parents(f: Vec<(&'static str, &'static str)>) -> BTreeMap<&'static str, &'static str> {
        let n = f.len();
        let m: BTreeMap<_, _> = f.into_iter().collect();
        assert_eq!(m.len(), n, "each place feeds once");
        m
    }

    #[test]
    fn towns_along_a_road_chain_to_the_capital() {
        let at = BTreeMap::from([("seat", (0.0, 0.0)), ("near", (300.0, 0.0)), ("mid", (600.0, 20.0)), ("far", (900.0, -20.0))]);
        let g = Group::of("seat", vec!["seat", "near", "mid", "far"]);
        let p = parents(feeds(&g, &dist(&at)).unwrap());
        assert_eq!(p, BTreeMap::from([("near", "seat"), ("mid", "near"), ("far", "mid")]));
    }

    #[test]
    fn a_lone_place_goes_straight_and_ties_go_by_id() {
        let at = BTreeMap::from([("seat", (0.0, 0.0)), ("east", (1000.0, 0.0)), ("north", (0.0, 900.0))]);
        let p = parents(feeds(&Group::of("seat", vec!["seat", "east", "north"]), &dist(&at)).unwrap());
        assert_eq!((p["east"], p["north"]), ("seat", "seat"));
        let at = BTreeMap::from([("seat", (0.0, 0.0)), ("a", (500.0, 100.0)), ("b", (500.0, -100.0))]);
        let p = parents(feeds(&Group::of("seat", vec!["seat", "a", "b"]), &dist(&at)).unwrap());
        assert_eq!(p, BTreeMap::from([("a", "seat"), ("b", "a")]));
    }

    #[test]
    fn baronies_feed_their_seats_and_seats_the_capital() {
        let at = BTreeMap::from([
            ("crown", (0.0, 0.0)), ("west-seat", (-1000.0, 0.0)), ("west-farm", (-1300.0, 50.0)),
            ("far-seat", (-2000.0, 0.0)), ("far-croft", (-2200.0, 0.0)), ("east-seat", (1000.0, 0.0)),
        ]);
        let west = Group::of("west-seat", vec!["west-seat", "west-farm"]);
        let far = Group::of("far-seat", vec!["far-seat", "far-croft"]);
        let duchy = Group { capital: "crown", places: vec!["crown"], parts: vec![west, far] };
        let top = Group { capital: "crown", places: vec![], parts: vec![duchy, Group::of("east-seat", vec!["east-seat"])] };
        let p = parents(feeds(&top, &dist(&at)).unwrap());
        assert_eq!(p["west-farm"], "west-seat");
        assert_eq!(p["far-croft"], "far-seat");
        assert_eq!(p["far-seat"], "west-seat");
        assert_eq!(p["west-seat"], "crown");
        assert_eq!(p["east-seat"], "crown");
        assert_eq!(p.len(), at.len() - 1);
    }

    #[test]
    fn bad_groups_are_refused() {
        let d = |_: &&str, _: &&str| 1.0;
        assert!(feeds(&Group::of("x", vec!["a", "b"]), &d).is_err());
        let top = Group { capital: "a", places: vec![], parts: vec![Group::of("a", vec!["a", "s"]), Group::of("b", vec!["b", "s"])] };
        assert!(feeds(&top, &d).is_err());
    }
}
