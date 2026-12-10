//! Every buffer the kernel fills has a declared limit, so the most memory and disk one call can ask for is known
//! before it runs. A write past a limit is refused with [`StoreError::Limit`] and changes nothing; stored bytes
//! that claim more than a limit are corrupt.
//!
//! | What                                   | Limit                         | When reached                         |
//! |----------------------------------------|-------------------------------|--------------------------------------|
//! | roles, causes of a row                 | 255 each                      | the row is refused                   |
//! | payload of a row                       | 1 MiB                         | the row is refused                   |
//! | rows in a tail, and in a segment       | 65,536                        | seal the tail; compact a shorter run |
//! | payload bytes in a tail or a segment   | 64 MiB                        | seal the tail; compact a shorter run |
//! | segments of a branch                   | 1,048,576                     | compact                              |
//! | snapshots of a branch                  | 65,536                        | the snapshot is refused              |
//! | branches of a log                      | 1,024                         | the branch is refused                |
//! | a branch's name                        | 32 bytes of `a-z`, `0-9`, `-` | the name is refused                  |
//! | a snapshot key, a snapshot value       | 1,024 bytes, 64 KiB           | the edit is refused                  |
//! | entries in a snapshot chunk            | 128                           | (the tree cuts there)                |
//! | nesting of a canonical value           | 64                            | (`annal-det`)                        |
//!
//! So a segment file is under 64 MiB of payloads plus under 4 KiB a row of columns, a chunk is under 8.5 MiB, and
//! a manifest is under 1,024 branches of at most 81 bytes a segment and 41 a snapshot.

pub use crate::prolly::MAX_NODE;
pub use crate::row::{MAX_CAUSES, MAX_PAYLOAD, MAX_ROLES};
use crate::dir::{Res, StoreError};
use crate::row::Row;

pub const MAX_SEGMENT_ROWS: usize = 1 << 16;
pub const MAX_SEGMENT_PAYLOAD: usize = 64 << 20;
pub const MAX_SEGMENTS: usize = 1 << 20;
pub const MAX_SNAPSHOTS: usize = 1 << 16;
pub const MAX_BRANCHES: usize = 1 << 10;
pub const MAX_BRANCH_NAME: usize = 32;
pub const MAX_KEY: usize = 1 << 10;
pub const MAX_VALUE: usize = 1 << 16;

/// The payload bytes of `rows`.
pub fn payload_bytes(rows: &[Row]) -> usize {
    rows.iter().map(|r| r.payload.len()).sum()
}

/// Whether `rows` rows holding `payload` bytes fit one segment (or one tail).
pub fn fits_segment(rows: usize, payload: usize, full: &'static str) -> Res<()> {
    if rows > MAX_SEGMENT_ROWS || payload > MAX_SEGMENT_PAYLOAD { Err(StoreError::Limit(full)) } else { Ok(()) }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::dir::MemDir;
    use crate::log::{Draft, Log};
    use crate::prolly;
    use std::collections::BTreeMap;

    fn draft(payload: usize) -> Draft {
        Draft { kind: 1, time: 0, precision: 0, roles: vec![], causes: vec![], payload: vec![0; payload] }
    }

    fn limit<T: std::fmt::Debug>(r: Res<T>) -> bool {
        matches!(r, Err(StoreError::Limit(_)))
    }

    #[test]
    fn a_full_tail_refuses_rows_until_it_is_sealed() {
        let mut log = Log::open(MemDir::default()).unwrap();
        assert!(limit(log.append_batch((0..=MAX_SEGMENT_ROWS).map(|_| draft(0)).collect())), "a batch larger than a segment");
        assert_eq!(log.next_seq(), 0, "refused whole");
        log.append_batch((0..MAX_SEGMENT_ROWS).map(|_| draft(1)).collect()).unwrap();
        assert!(limit(log.append(1, 0, 0, vec![], vec![], vec![])));
        assert!(limit(log.append_batch(vec![draft(0)])));
        log.seal().unwrap();
        assert_eq!(log.append(1, 0, 0, vec![], vec![], vec![]).unwrap(), MAX_SEGMENT_ROWS as u64);

        // By bytes: sixty-four payloads of a mebibyte fill a tail.
        let mut log = Log::open(MemDir::default()).unwrap();
        log.append_batch((0..64).map(|_| draft(MAX_PAYLOAD)).collect()).unwrap();
        assert!(limit(log.append(1, 0, 0, vec![], vec![], vec![7])));
        log.append(1, 0, 0, vec![], vec![], vec![]).unwrap();
        // Reopened, the log still knows how full its tail is.
        let mut log = Log::open(log.into_dir()).unwrap();
        assert!(limit(log.append(1, 0, 0, vec![], vec![], vec![7])));
        log.seal().unwrap();
        log.append(1, 0, 0, vec![], vec![], vec![7]).unwrap();
    }

    #[test]
    fn a_compaction_larger_than_a_segment_is_refused() {
        let mut log = Log::open(MemDir::default()).unwrap();
        for _ in 0..2 {
            log.append_batch((0..40_000).map(|_| draft(0)).collect()).unwrap();
            log.seal().unwrap();
        }
        let before = log.segments().to_vec();
        assert!(limit(log.compact(0, 2, |_| false)));
        assert_eq!(log.segments(), before.as_slice(), "and nothing changed");
        log.compact(0, 1, |_| true).unwrap();
    }

    #[test]
    fn branches_snapshot_keys_and_values_have_their_limits() {
        let mut log = Log::open(MemDir::default()).unwrap();
        for n in 1..MAX_BRANCHES {
            log.branch(&format!("b{n}"), 0).unwrap();
        }
        assert!(limit(log.branch("one-too-many", 0)));
        assert!(log.branch(&"x".repeat(MAX_BRANCH_NAME + 1), 0).is_err());

        let dir = log.dir_mut();
        let big_key = vec![(vec![1; MAX_KEY + 1], vec![])];
        let big_value = vec![(vec![1], vec![0; MAX_VALUE + 1])];
        assert!(limit(prolly::build(dir, big_key.clone())) && limit(prolly::build(dir, big_value.clone())));
        let root = prolly::build(dir, vec![(vec![1; MAX_KEY], vec![0; MAX_VALUE])]).unwrap();
        for (key, value) in big_key.into_iter().chain(big_value) {
            assert!(limit(prolly::apply(dir, root, BTreeMap::from([(key, Some(value))]))));
        }
        // Removing a key that could never be there is no write: it is allowed, and changes nothing.
        assert_eq!(prolly::apply(dir, root, BTreeMap::from([(vec![1; MAX_KEY + 1], None)])).unwrap(), root);
    }
}
