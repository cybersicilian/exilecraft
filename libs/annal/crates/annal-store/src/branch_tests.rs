//! Branches, snapshots and the re-roll, tested through the public interface.

use crate::dir::MemDir;
use crate::log::{Log, Snapshot, CANON};
use crate::{fixture, prolly, Row};
use annal_det::Hash;
use std::collections::BTreeMap;

type State = BTreeMap<Vec<u8>, Vec<u8>>;

/// A toy state to fold the log into: how many events each entity has taken a role in.
fn step(state: &mut State, row: &Row) {
    for &(_, entity) in &row.roles {
        let slot = state.entry(entity.to_be_bytes().to_vec()).or_insert_with(|| 0u64.to_le_bytes().to_vec());
        let count = u64::from_le_bytes(slot.as_slice().try_into().unwrap()) + 1;
        *slot = count.to_le_bytes().to_vec();
    }
}

/// A log of the fixture's rows, sealed every `seal_every`, with a snapshot of the state every `every` rows.
fn recorded(n: u64, seal_every: u64, every: u64) -> (Log<MemDir>, Vec<Row>) {
    let rows = fixture::build(77, n, 0).unwrap().rows().unwrap();
    let mut log = Log::open(MemDir::default()).unwrap();
    let mut state = State::new();
    for row in &rows {
        log.append(row.kind, row.time, row.precision, row.roles.clone(), row.causes.clone(), row.payload.clone()).unwrap();
        step(&mut state, row);
        if log.next_seq() % seal_every == 0 {
            log.seal().unwrap();
        }
        if log.next_seq() % every == 0 {
            let root = prolly::build(log.dir_mut(), state.clone().into_iter().collect()).unwrap();
            log.snapshot(root).unwrap();
        }
    }
    (log, rows)
}

#[test]
fn a_reroll_restores_the_exact_state_root() {
    let (mut log, rows) = recorded(3000, 700, 1000);
    assert_eq!(log.snapshots().len(), 3);
    let (at2000, at3000) = (log.snapshots()[1], log.snapshots()[2]);
    assert_eq!((at2000.seq, at3000.seq), (2000, 3000));
    let started = std::time::Instant::now();
    log.branch("reroll-1", 2000).unwrap();
    let mut reroll = log.checkout("reroll-1").unwrap();
    println!("re-roll of 3000 rows back to 2000: {:?}", started.elapsed());
    assert_eq!((reroll.current(), reroll.next_seq()), ("reroll-1", 2000));
    assert_eq!(reroll.snapshots().last(), Some(&at2000));
    let kept = reroll.rows().unwrap();
    assert_eq!(kept[..], rows[..2000]);
    // Restoring the checkpoint equals re-running: the kept rows fold to the very root the snapshot recorded.
    let mut state = State::new();
    kept.iter().for_each(|row| step(&mut state, row));
    assert_eq!(prolly::build(&mut MemDir::default(), state.into_iter().collect()).unwrap(), at2000.root);
    assert!(!prolly::diff(reroll.dir(), at2000.root, at3000.root).unwrap().is_empty());

    // The new line goes its own way, and canon is untouched by it.
    reroll.append(1, 5, 0, vec![(1, 1)], vec![1999], vec![]).unwrap();
    reroll.seal().unwrap();
    assert_eq!(reroll.next_seq(), 2001);
    let canon = reroll.checkout(CANON).unwrap();
    assert_eq!(canon.rows().unwrap(), rows);
    assert_eq!(canon.snapshots().len(), 3);
    let reopened = Log::open(canon.into_dir()).unwrap();
    assert_eq!(reopened.current(), CANON);
    let again = Log::open(reopened.checkout("reroll-1").unwrap().into_dir()).unwrap();
    assert_eq!((again.current(), again.next_seq()), ("reroll-1", 2001));
    assert_eq!(again.rows().unwrap()[..2000], rows[..2000]);
    assert_eq!(again.branches().collect::<Vec<_>>(), vec![CANON, "reroll-1"]);
}

#[test]
fn a_branch_at_any_point_holds_exactly_the_rows_before_it() {
    let (mut log, rows) = recorded(1500, 400, 500);
    for (i, at) in [0u64, 1, 399, 400, 401, 800, 1200, 1499, 1500].into_iter().enumerate() {
        let name = format!("cut-{i}");
        log.branch(&name, at).unwrap();
        let cut = log.checkout(&name).unwrap();
        assert_eq!(cut.rows().unwrap()[..], rows[..at as usize], "cut at {at}");
        assert_eq!((cut.next_seq(), cut.snapshots().len() as u64), (at, at / 500), "cut at {at}");
        log = cut.checkout(CANON).unwrap();
    }
    assert!(log.branch("Bad Name", 0).is_err());
    assert!(log.branch("cut-0", 0).is_err());
    assert!(log.branch("late", 1501).is_err());
    assert_eq!(log.rows().unwrap(), rows);
    // A second snapshot at one point replaces the first.
    log.snapshot(Hash::of(b"a")).unwrap();
    log.snapshot(Hash::of(b"b")).unwrap();
    assert_eq!(log.snapshots().len(), 3);
    assert_eq!(log.snapshots().last(), Some(&Snapshot { seq: 1500, root: Hash::of(b"b") }));
}

#[test]
fn a_range_reads_the_same_rows_as_the_whole() {
    let log = fixture::build(9, 1000, 300).unwrap();
    let all = log.rows().unwrap();
    assert_eq!(log.segments().len(), 3);
    for (from, to) in [(0u64, 1000u64), (0, 0), (5, 5), (299, 301), (300, 600), (250, 950), (899, 900), (900, 1000), (990, 5000), (1000, 1000), (2000, 3000), (7, 3)] {
        let mut got: Vec<Row> = Vec::new();
        let mut runs = 0;
        let count = log.rows_in(from, to, |run| {
            assert!(!run.is_empty());
            got.extend_from_slice(run);
            runs += 1;
        });
        let (lo, hi) = ((from.min(1000)) as usize, (to.min(1000)) as usize);
        let want = if lo < hi { &all[lo..hi] } else { &all[0..0] };
        assert_eq!((count.unwrap(), &got[..]), (want.len() as u64, want), "rows {from}..{to}");
        assert!(runs <= 4);
    }
}
