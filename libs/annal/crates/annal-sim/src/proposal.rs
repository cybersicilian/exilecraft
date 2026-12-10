//! Proposals and the sorted merge. Work local to one target (a region, a line) runs on any thread and proposes
//! events; nothing is written until every lane is in. The lanes are then put in order of their targets, each keeping
//! its own order, and written as one batch, so the log is the same for any number of threads (the tier-3 laws
//! "proposals on different targets commute" and "merge is independent of threads").
//!
//! A proposal may name as a cause an event already in the log ([`Cause::Seq`]) or one proposed earlier in its own
//! lane ([`Cause::Local`]); the merge turns the second into the number the event is given.

use annal_det::merge::merge_sorted;
use annal_store::dir::{Dir, Res, StoreError};
use annal_store::{Draft, Log};

#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub enum Cause {
    Seq(u64),
    /// The `n`th proposal of the same lane, counted from 0.
    Local(usize),
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Proposal {
    pub kind: u32,
    pub time: u32,
    pub precision: u8,
    pub roles: Vec<(u32, u64)>,
    pub causes: Vec<Cause>,
    pub payload: Vec<u8>,
}

impl Proposal {
    /// An exactly timed proposal; the roles are put in the order a row wants them.
    pub fn new(kind: u32, time: u32, mut roles: Vec<(u32, u64)>, causes: Vec<Cause>, payload: Vec<u8>) -> Proposal {
        roles.sort_unstable();
        Proposal { kind, time, precision: 0, roles, causes, payload }
    }
}

impl Cause {
    /// Once the lane is written, a local cause becomes the number its event was given (`given`, the lane's numbers).
    pub fn settle(&mut self, given: &[u64]) {
        if let Cause::Local(n) = *self {
            *self = Cause::Seq(given[n]);
        }
    }

    /// The sequence number of a settled cause.
    pub fn seq(&self) -> Option<u64> {
        match self {
            Cause::Seq(seq) => Some(*seq),
            Cause::Local(_) => None,
        }
    }
}

/// One target's proposals, in the order they were made.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Lane {
    pub target: u64,
    pub proposals: Vec<Proposal>,
}

impl Lane {
    pub fn new(target: u64) -> Lane {
        Lane { target, proposals: Vec::new() }
    }

    /// Adds a proposal and returns how a later one of this lane names it.
    pub fn propose(&mut self, p: Proposal) -> Cause {
        self.proposals.push(p);
        Cause::Local(self.proposals.len() - 1)
    }
}

/// Writes the lanes as one batch in order of target and returns, lane by lane in that order, the sequence numbers
/// given. Two lanes with one target, or a local cause that is not earlier in its lane, are refused and nothing is
/// written. A caller with more proposals than one batch holds commits them in several calls.
pub fn commit<D: Dir>(log: &mut Log<D>, lanes: Vec<Lane>) -> Res<Vec<(u64, Vec<u64>)>> {
    let keyed: Vec<Vec<((u64, usize), Proposal)>> = lanes.into_iter().map(|lane| lane.proposals.into_iter().enumerate().map(|(i, p)| ((lane.target, i), p)).collect()).collect();
    let merged = merge_sorted(keyed);
    let first = log.next_seq();
    let mut given: Vec<(u64, Vec<u64>)> = Vec::new();
    let mut drafts = Vec::with_capacity(merged.len());
    for (at, ((target, i), p)) in merged.into_iter().enumerate() {
        let seq = first + at as u64;
        if i == 0 {
            if given.last().is_some_and(|(t, _)| *t == target) {
                return Err(StoreError::Row("two lanes with one target"));
            }
            given.push((target, Vec::new()));
        }
        let mine = &mut given.last_mut().expect("a lane was opened").1;
        let mut causes = Vec::with_capacity(p.causes.len());
        for cause in p.causes {
            causes.push(match cause {
                Cause::Seq(seq) => seq,
                Cause::Local(n) => *mine.get(n).ok_or(StoreError::Row("a local cause that is not earlier in its lane"))?,
            });
        }
        causes.sort_unstable();
        causes.dedup();
        mine.push(seq);
        drafts.push(Draft { kind: p.kind, time: p.time, precision: p.precision, roles: p.roles, causes, payload: p.payload });
    }
    log.append_batch(drafts)?;
    Ok(given)
}

/// Runs `work` on each state on up to `threads` threads and returns the lanes in the states' order. `work` sees only
/// its own state and what `shared` holds, so the lanes are the same for any number of threads.
pub fn run_lanes<S: Send, C: Sync>(states: &mut [S], shared: &C, threads: usize, work: impl Fn(&mut S, &C) -> Lane + Sync) -> Vec<Lane> {
    if threads <= 1 {
        // In place: WebAssembly has no threads to spawn.
        return states.iter_mut().map(|s| work(s, shared)).collect();
    }
    let chunk = states.len().div_ceil(threads).max(1);
    std::thread::scope(|scope| {
        let handles: Vec<_> = states.chunks_mut(chunk).map(|part| scope.spawn(|| part.iter_mut().map(|s| work(s, shared)).collect::<Vec<Lane>>())).collect();
        handles.into_iter().flat_map(|h| h.join().expect("a lane's work panicked")).collect()
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_det::Stream;
    use annal_store::dir::MemDir;

    fn p(kind: u32, causes: Vec<Cause>) -> Proposal {
        Proposal { kind, time: 0, precision: 0, roles: vec![], causes, payload: vec![] }
    }

    #[test]
    fn lanes_are_written_in_target_order_with_local_causes_resolved() {
        let mut log = Log::open(MemDir::default()).unwrap();
        log.append(1, 0, 0, vec![], vec![], vec![]).unwrap();
        let mut b = Lane::new(20);
        let first = b.propose(p(2, vec![Cause::Seq(0)]));
        b.propose(p(3, vec![first]));
        let mut a = Lane::new(10);
        a.propose(p(4, vec![]));
        let given = commit(&mut log, vec![b, a]).unwrap();
        assert_eq!(given, vec![(10, vec![1]), (20, vec![2, 3])]);
        let rows = log.rows().unwrap();
        assert_eq!(rows.iter().map(|r| (r.kind, r.causes.clone())).collect::<Vec<_>>(), vec![(1, vec![]), (4, vec![]), (2, vec![0]), (3, vec![2])]);
    }

    #[test]
    fn a_bad_batch_writes_nothing() {
        let mut log = Log::open(MemDir::default()).unwrap();
        let mut a = Lane::new(1);
        a.propose(p(1, vec![Cause::Local(0)]));
        assert!(commit(&mut log, vec![a]).is_err());
        assert!(commit(&mut log, vec![Lane { target: 2, proposals: vec![p(1, vec![])] }, Lane { target: 2, proposals: vec![p(1, vec![])] }]).is_err());
        assert_eq!(log.next_seq(), 0);
    }

    /// Fifty regions proposing seeded events: one thread and seven write the same log.
    #[test]
    fn the_log_is_the_same_for_any_number_of_threads() {
        let run = |threads: usize| {
            let mut log = Log::open(MemDir::default()).unwrap();
            let mut states: Vec<u64> = (0..50).collect();
            for season in 0..5u64 {
                let lanes = run_lanes(&mut states, &season, threads, |region, season| {
                    let s = Stream::new(9, *region);
                    let mut lane = Lane::new(*region);
                    let mut last = None;
                    for i in 0..s.below(*season, 4) {
                        let causes = last.into_iter().collect();
                        last = Some(lane.propose(Proposal { kind: 1, time: *season as u32, precision: 0, roles: vec![(1, *region)], causes, payload: vec![i as u8] }));
                    }
                    lane
                });
                commit(&mut log, lanes).unwrap();
            }
            log.rows().unwrap()
        };
        assert_eq!(run(1), run(7));
        assert_eq!(run(1), run(50));
    }
}
