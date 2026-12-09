//! Roads that feed a capital, the Java's `world.FeederTree` (#1949; Ian, 2026-12-03: "Settlements in the same realm
//! should be generally connected to each other, feeding in to the capital of the parent"). Places sit in nested groups,
//! each under a capital. In each group every member but the capital feeds one other member nearer the capital: the one
//! cheapest to reach, counting [`LEAN`] of how far that one still is from the capital. A group's members are its own
//! places, then its parts' capitals, so every place reaches the top capital along a chain of feeds. Pure: the same
//! groups and distances give the same feeds, in member order.

use std::collections::BTreeSet;
use std::fmt::Debug;

/// How much of the next place's own distance to the capital counts against it.
pub const LEAN: f64 = 0.5;

/// A group under a capital: its own places and its parts. The capital is one of its own places or the capital of one
/// of its parts; a place belongs to one group only.
#[derive(Debug, Clone, PartialEq)]
pub struct Group<K> {
    pub capital: K,
    pub places: Vec<K>,
    pub parts: Vec<Group<K>>,
}

impl<K: Copy + Eq> Group<K> {
    /// Its own places, then its parts' capitals, each once.
    pub fn members(&self) -> Vec<K> {
        let mut m: Vec<K> = Vec::new();
        for p in self.places.iter().copied().chain(self.parts.iter().map(|g| g.capital)) {
            if !m.contains(&p) {
                m.push(p);
            }
        }
        m
    }
}

/// One road: a place and the member it runs to, nearer the group's capital.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Feed<K> {
    pub from: K,
    pub to: K,
}

/// The feeds of every group under each root, roots in order.
pub fn feeds<K: Copy + Ord + Debug>(roots: &[Group<K>], distance: impl Fn(K, K) -> f64) -> Vec<Feed<K>> {
    let mut out = Vec::new();
    let mut fed = BTreeSet::new();
    for r in roots {
        collect(r, &distance, &mut out, &mut fed);
    }
    out
}

fn collect<K: Copy + Ord + Debug>(
    g: &Group<K>,
    distance: &impl Fn(K, K) -> f64,
    out: &mut Vec<Feed<K>>,
    fed: &mut BTreeSet<K>,
) {
    let members = g.members();
    assert!(members.contains(&g.capital), "capital {:?} is neither a place nor a part's capital", g.capital);
    let to_capital: Vec<f64> =
        members.iter().map(|&m| if m == g.capital { 0.0 } else { distance(m, g.capital) }).collect();
    for (i, &n) in members.iter().enumerate() {
        if n == g.capital {
            continue;
        }
        assert!(fed.insert(n), "{n:?} feeds in two groups");
        out.push(Feed { from: n, to: next(i, &members, g.capital, &to_capital, distance) });
    }
    for p in &g.parts {
        collect(p, distance, out, fed);
    }
}

/// The member `members[i]` feeds: the cheapest of those nearer the capital, the capital itself always among them.
fn next<K: Copy + Ord>(i: usize, members: &[K], capital: K, to_capital: &[f64], distance: &impl Fn(K, K) -> f64) -> K {
    let n = members[i];
    let dn = to_capital[i];
    let mut best = capital;
    let mut best_cost = dn;
    for (j, &m) in members.iter().enumerate() {
        // Nearer the capital, ties broken by id, so the feeds of a group never run in a circle.
        let nearer = to_capital[j] < dn || (to_capital[j] == dn && m < n);
        if m == n || m == capital || !nearer {
            continue;
        }
        let cost = distance(n, m) + LEAN * to_capital[j];
        if cost < best_cost || (cost == best_cost && m < best) {
            best = m;
            best_cost = cost;
        }
    }
    best
}

#[cfg(test)]
mod tests {
    use super::*;

    fn flat(at: &[(f64, f64)]) -> impl Fn(usize, usize) -> f64 + '_ {
        move |a, b| ((at[a].0 - at[b].0).powi(2) + (at[a].1 - at[b].1).powi(2)).sqrt()
    }

    #[test]
    fn towns_along_a_road_chain_to_the_capital() {
        let at = [(0.0, 0.0), (300.0, 0.0), (600.0, 20.0), (900.0, -20.0)];
        let g = Group { capital: 0, places: vec![0, 1, 2, 3], parts: vec![] };
        let f = feeds(&[g], flat(&at));
        assert_eq!(f, vec![Feed { from: 1, to: 0 }, Feed { from: 2, to: 1 }, Feed { from: 3, to: 2 }]);
    }

    #[test]
    fn baronies_feed_their_seats_and_the_seats_the_capital_above() {
        // 0 crown, 1 crown mill, 2 west seat, 3 west farm, 4 far seat, 5 far croft.
        let at = [(0.0, 0.0), (200.0, 0.0), (-1000.0, 0.0), (-1300.0, 50.0), (-2000.0, 0.0), (-2200.0, 0.0)];
        let crown = Group { capital: 0, places: vec![0, 1], parts: vec![] };
        let west = Group { capital: 2, places: vec![2, 3], parts: vec![] };
        let far = Group { capital: 4, places: vec![4, 5], parts: vec![] };
        let duchy = Group { capital: 0, places: vec![], parts: vec![crown, west, far] };
        let f = feeds(&[duchy], flat(&at));
        let to = |from| f.iter().find(|x| x.from == from).map(|x| x.to);
        assert_eq!(to(2), Some(0));
        assert_eq!(to(4), Some(2), "the far barony's road joins the west's");
        assert_eq!(to(1), Some(0));
        assert_eq!(to(3), Some(2));
        assert_eq!(to(5), Some(4));
        assert_eq!(f.len(), 5);
    }

    #[test]
    #[should_panic(expected = "feeds in two groups")]
    fn a_place_in_two_groups_is_refused() {
        let one = Group { capital: 0, places: vec![0, 9], parts: vec![] };
        let two = Group { capital: 1, places: vec![1, 9], parts: vec![] };
        let top = Group { capital: 0, places: vec![], parts: vec![one, two] };
        feeds(&[top], |_, _| 1.0);
    }
}
