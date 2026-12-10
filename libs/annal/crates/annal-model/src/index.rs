//! The indexes, as one snapshot (a sorted map in the kernel's chunk store) whose keys are a letter and big-endian
//! numbers, so each question is a range of keys:
//!
//! ```text
//! e <entity> <seq> <role>    the events an entity took part in, and as what
//! k <kind> <seq>             the events of a kind
//! t <time> <seq>             the events at a time (rows with a time; a row's own precision is in the row)
//! c <cause> <seq>            the events that name an event as a cause
//! ```
//!
//! Every key ends in the event's sequence number, so "as of" any point is the same range with later numbers left
//! out: nothing is rewritten when the log grows, and an index built a batch at a time is the very same snapshot as
//! one built at once.

use annal_det::Hash;
use annal_store::dir::{Dir, Res, StoreError};
use annal_store::{prolly, Log, Row};
use std::collections::{BTreeMap, BTreeSet};

/// The indexes over the rows below `upto`.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Index {
    pub root: Hash,
    pub upto: u64,
}

fn key(letter: u8, first: &[u8], seq: u64, last: &[u8]) -> Vec<u8> {
    let mut k = Vec::with_capacity(1 + first.len() + 8 + last.len());
    k.push(letter);
    k.extend_from_slice(first);
    k.extend_from_slice(&seq.to_be_bytes());
    k.extend_from_slice(last);
    k
}

/// The sequence number a key holds, `at` bytes in.
fn seq_at(key: &[u8], at: usize) -> Res<u64> {
    let bytes = key.get(at..at + 8).ok_or(StoreError::Corrupt("an index key cut short"))?;
    Ok(u64::from_be_bytes(bytes.try_into().expect("eight bytes")))
}

impl Index {
    pub const EMPTY: Index = Index { root: Hash::ZERO, upto: 0 };

    /// The indexes with `rows` added. They must be the next rows of the log, in order.
    pub fn extend<D: Dir>(&self, dir: &mut D, rows: &[Row]) -> Res<Index> {
        if rows.iter().enumerate().any(|(i, row)| row.seq != self.upto + i as u64) {
            return Err(StoreError::Row("not the next rows of the log"));
        }
        let mut edits: BTreeMap<Vec<u8>, Option<Vec<u8>>> = BTreeMap::new();
        for row in rows {
            let mut put = |k: Vec<u8>| drop(edits.insert(k, Some(Vec::new())));
            for (role, entity) in &row.roles {
                put(key(b'e', &entity.to_be_bytes(), row.seq, &role.to_be_bytes()));
            }
            put(key(b'k', &row.kind.to_be_bytes(), row.seq, &[]));
            put(key(b't', &row.time.to_be_bytes(), row.seq, &[]));
            for cause in &row.causes {
                put(key(b'c', &cause.to_be_bytes(), row.seq, &[]));
            }
        }
        Ok(Index { root: prolly::apply(dir, self.root, edits)?, upto: self.upto + rows.len() as u64 })
    }

    /// The keys under `letter` whose first number runs from `from` to `to` inclusive, for events below `as_of`.
    fn scan<D: Dir>(&self, dir: &D, letter: u8, from: &[u8], to: &[u8], as_of: u64) -> Res<Vec<Vec<u8>>> {
        let (lo, mut hi) = (key(letter, from, 0, &[]), key(letter, to, u64::MAX, &[]));
        hi.extend_from_slice(&[0xFF; 5]);
        let at = 1 + from.len();
        let mut keys = Vec::new();
        for (k, _) in prolly::range(dir, self.root, &lo, &hi)? {
            if seq_at(&k, at)? < as_of {
                keys.push(k);
            }
        }
        Ok(keys)
    }

    /// The events `entity` took part in before `as_of`, oldest first, each with the role it had.
    pub fn of_entity<D: Dir>(&self, dir: &D, entity: u64, as_of: u64) -> Res<Vec<(u64, u32)>> {
        let e = entity.to_be_bytes();
        self.scan(dir, b'e', &e, &e, as_of)?
            .iter()
            .map(|k| {
                let role = k.get(17..21).ok_or(StoreError::Corrupt("an index key cut short"))?;
                Ok((seq_at(k, 9)?, u32::from_be_bytes(role.try_into().expect("four bytes"))))
            })
            .collect()
    }

    /// The events of `kind` before `as_of`, oldest first.
    pub fn of_kind<D: Dir>(&self, dir: &D, kind: u32, as_of: u64) -> Res<Vec<u64>> {
        let k = kind.to_be_bytes();
        self.scan(dir, b'k', &k, &k, as_of)?.iter().map(|key| seq_at(key, 5)).collect()
    }

    /// The events timed from `from` to `to` inclusive, before `as_of`, in order of time and then of writing.
    pub fn in_time<D: Dir>(&self, dir: &D, from: u32, to: u32, as_of: u64) -> Res<Vec<u64>> {
        self.scan(dir, b't', &from.to_be_bytes(), &to.to_be_bytes(), as_of)?.iter().map(|key| seq_at(key, 5)).collect()
    }

    /// The events before `as_of` that name event `seq` as a cause, oldest first.
    pub fn effects<D: Dir>(&self, dir: &D, seq: u64, as_of: u64) -> Res<Vec<u64>> {
        let c = seq.to_be_bytes();
        self.scan(dir, b'c', &c, &c, as_of)?.iter().map(|key| seq_at(key, 9)).collect()
    }
}

/// Why an event happened: the events it names as causes, and theirs, back to events with none; oldest first, each
/// once, the event itself last. Read from the log itself, which holds the causes.
pub fn why<D: Dir>(log: &Log<D>, seq: u64) -> Res<Vec<Row>> {
    let mut found: BTreeMap<u64, Row> = BTreeMap::new();
    let mut open: BTreeSet<u64> = BTreeSet::from([seq]);
    // Latest first, so a stretch of nearby causes is read with one pass over its rows.
    while let Some(next) = open.pop_last() {
        let mut row = None;
        log.rows_in(next, next + 1, |rows| row = rows.first().cloned())?;
        let row = row.ok_or(StoreError::Row("no such event"))?;
        open.extend(row.causes.iter().copied().filter(|cause| !found.contains_key(cause)));
        found.insert(next, row);
    }
    Ok(found.into_values().collect())
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_store::fixture;

    #[test]
    fn the_indexes_answer_what_a_scan_of_the_log_answers() {
        let mut log = fixture::build(41, 20_000, 1500).unwrap();
        let rows = log.rows().unwrap();
        // Built a batch at a time, as the log grows, and built at once: the same snapshot.
        let mut index = Index::EMPTY;
        for batch in rows.chunks(777) {
            index = index.extend(log.dir_mut(), batch).unwrap();
        }
        let at_once = Index::EMPTY.extend(log.dir_mut(), &rows).unwrap();
        assert_eq!(index, at_once);
        assert!(index.extend(log.dir_mut(), &rows[5..9]).is_err(), "rows out of place are refused");

        let dir = log.dir();
        let entities: BTreeSet<u64> = rows.iter().flat_map(|r| r.roles.iter().map(|(_, e)| *e)).collect();
        assert!(entities.len() > 10);
        for as_of in [0u64, 1, 5_000, 19_999, 20_000, u64::MAX] {
            let before = |r: &&Row| r.seq < as_of;
            for &entity in entities.iter().step_by(entities.len() / 9) {
                let want: Vec<(u64, u32)> = rows.iter().filter(before).flat_map(|r| r.roles.iter().filter(|(_, e)| *e == entity).map(|(role, _)| (r.seq, *role))).collect();
                assert_eq!(index.of_entity(dir, entity, as_of).unwrap(), want, "entity {entity} as of {as_of}");
            }
            for kind in [rows[0].kind, rows[7].kind, 999_999] {
                let want: Vec<u64> = rows.iter().filter(before).filter(|r| r.kind == kind).map(|r| r.seq).collect();
                assert_eq!(index.of_kind(dir, kind, as_of).unwrap(), want, "kind {kind} as of {as_of}");
            }
            let (t0, t1) = (rows[100].time.min(rows[9_000].time), rows[100].time.max(rows[9_000].time));
            let mut want: Vec<(u32, u64)> = rows.iter().filter(before).filter(|r| (t0..=t1).contains(&r.time)).map(|r| (r.time, r.seq)).collect();
            want.sort();
            assert_eq!(index.in_time(dir, t0, t1, as_of).unwrap(), want.iter().map(|(_, seq)| *seq).collect::<Vec<_>>(), "times {t0}..={t1} as of {as_of}");
            for cause in [0u64, 3, 4_999, 12_345] {
                let want: Vec<u64> = rows.iter().filter(before).filter(|r| r.causes.contains(&cause)).map(|r| r.seq).collect();
                assert_eq!(index.effects(dir, cause, as_of).unwrap(), want, "effects of {cause} as of {as_of}");
            }
        }

        // One entity's whole story, timed.
        let busiest = *entities.iter().max_by_key(|e| rows.iter().filter(|r| r.roles.iter().any(|(_, x)| x == *e)).count()).unwrap();
        let started = std::time::Instant::now();
        let story = index.of_entity(dir, busiest, u64::MAX).unwrap();
        println!("an entity's {} events out of 20,000 rows: {:?}", story.len(), started.elapsed());
    }

    #[test]
    fn why_follows_causes_back_to_the_start() {
        let log = fixture::build(41, 3_000, 400).unwrap();
        let rows = log.rows().unwrap();
        let last = rows.iter().rev().find(|r| !r.causes.is_empty()).unwrap();
        let chain = why(&log, last.seq).unwrap();
        // Brute force: everything reachable through causes.
        let mut want: BTreeSet<u64> = BTreeSet::from([last.seq]);
        for row in rows.iter().rev() {
            if want.contains(&row.seq) {
                want.extend(row.causes.iter().copied());
            }
        }
        assert_eq!(chain.iter().map(|r| r.seq).collect::<BTreeSet<_>>(), want);
        assert_eq!(chain.last(), Some(last));
        assert!(chain.windows(2).all(|w| w[0].seq < w[1].seq));
        assert!(why(&log, 3_000).is_err());
    }
}
