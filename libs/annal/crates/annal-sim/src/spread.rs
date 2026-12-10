//! The spread kernel, shared by tales, faith and plague: something known in some places reaches neighbouring
//! places, one step at a time. A step is a pure function of the graph, who knows it now, a stream and the step's
//! counter, so the same inputs reach the same places on any thread. Awareness stays in bounds: it only reaches a
//! neighbour of a place that already had it, and a place is reached once.

use annal_det::{Fix, Stream};

/// Places and who neighbours whom; each list sorted and without repeats.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Graph {
    pub next: Vec<Vec<u32>>,
}

impl Graph {
    /// A ring of `n` places, each also joined to a seeded few others: a small world for tests and slices.
    pub fn ring_with_chords(n: u32, chords: u32, s: Stream) -> Graph {
        let mut next: Vec<Vec<u32>> = vec![Vec::new(); n as usize];
        let mut join = |a: u32, b: u32| {
            if a != b {
                next[a as usize].push(b);
                next[b as usize].push(a);
            }
        };
        for a in 0..n {
            join(a, (a + 1) % n);
        }
        for c in 0..u64::from(chords) {
            join(s.below(2 * c, u64::from(n)) as u32, s.below(2 * c + 1, u64::from(n)) as u32);
        }
        for list in &mut next {
            list.sort_unstable();
            list.dedup();
        }
        Graph { next }
    }

    pub fn len(&self) -> usize {
        self.next.len()
    }

    pub fn is_empty(&self) -> bool {
        self.next.is_empty()
    }
}

/// One step: each place without it that neighbours places with it hears from each such neighbour in turn, lowest
/// first, with chance `p`; the first that reaches it is its source. Returns `(place, source)` for each place reached,
/// in order of place. `aware[i]` says whether place `i` has it before the step.
pub fn step(graph: &Graph, aware: &[bool], s: Stream, counter: u64, p: Fix) -> Vec<(u32, u32)> {
    let mut reached = Vec::new();
    for (place, next) in graph.next.iter().enumerate() {
        if aware[place] {
            continue;
        }
        let place_stream = s.child(place as u64);
        if let Some(&from) = next.iter().find(|&&n| aware[n as usize] && place_stream.chance(counter.wrapping_mul(1 << 20) ^ u64::from(n), p)) {
            reached.push((place as u32, from));
        }
    }
    reached
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn awareness_reaches_only_neighbours_and_stays_in_bounds() {
        let g = Graph::ring_with_chords(30, 6, Stream::new(4, 0));
        let mut aware = vec![false; 30];
        aware[0] = true;
        let half = Fix::ratio(1, 2).unwrap();
        for counter in 0..200 {
            let before = aware.clone();
            let reached = step(&g, &aware, Stream::new(4, 1), counter, half);
            assert_eq!(reached, step(&g, &aware, Stream::new(4, 1), counter, half), "pure");
            for (place, from) in reached {
                assert!(!before[place as usize] && before[from as usize] && g.next[place as usize].contains(&from));
                aware[place as usize] = true;
            }
        }
        assert!(aware.iter().all(|a| *a), "a connected world hears it everywhere in time");
        assert!(step(&g, &vec![false; 30], Stream::new(4, 1), 0, Fix::ONE).is_empty(), "nothing known spreads nowhere");
    }
}
