//! The indexes, as one snapshot (a sorted map in the kernel's chunk store) whose keys are a letter and big-endian
//! numbers, so each question is a range of keys:
//!
//! ```text
//! e <entity> <seq> <role>    the events an entity took part in, and as what
//! k <kind> <seq>             the events of a kind
//! t <time> <seq>             the events at a time (rows with a time; a row's own precision is in the row)
//! c <cause> <seq>            the events that name an event as a cause
//! x <tag> <key> 00 00 <seq>  the events a pack's schema says are found by this key (`Kind::indexed`): a name, a
//!                            parent, a site, a cell; a zero byte inside the key is written 00 FF, so keys of any
//!                            bytes sort as they are and none is another's prefix
//! i <level> <bucket> <seq>   the events that cover a span of time (`Kind::spanned`), the span as the value
//! ```
//!
//! A span goes in at the lowest level where it touches at most two buckets of 2^level ticks, under each of them.
//! Whatever overlaps a stretch of time then has an entry in one of the stretch's own buckets at its level, so the
//! question "what was going on between these two times?" is one range of keys a level.
//!
//! Every key ends in the event's sequence number, so "as of" any point is the same range with later numbers left
//! out: nothing is rewritten when the log grows, and an index built a batch at a time is the very same snapshot as
//! one built at once.

use crate::claims::ModelError;
use crate::schema::{Read, Schema, SchemaError};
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

/// The lowest level at which the span touches at most two buckets.
fn span_level(start: u32, end: u32) -> u8 {
    (0..=32u8).find(|level| (u64::from(end) >> level) - (u64::from(start) >> level) <= 1).expect("at level 32 there is one bucket")
}

fn span_key(level: u8, bucket: u64, seq: u64) -> Vec<u8> {
    let mut k = vec![b'i', level];
    k.extend_from_slice(&bucket.to_be_bytes());
    k.extend_from_slice(&seq.to_be_bytes());
    k
}

/// `x`, the tag, and the key with each zero byte written 00 FF; with `whole`, the 00 00 that ends a key, so no key
/// is the start of another and a shorter key sorts before any longer one it begins.
fn keyed_prefix(tag: u32, key: &[u8], whole: bool) -> Vec<u8> {
    let mut k = Vec::with_capacity(7 + key.len());
    k.push(b'x');
    k.extend_from_slice(&tag.to_be_bytes());
    for &byte in key {
        k.push(byte);
        if byte == 0 {
            k.push(0xFF);
        }
    }
    if whole {
        k.extend_from_slice(&[0, 0]);
    }
    k
}

/// The key bytes back out of their escaped form, ending 00 00.
fn unescape(escaped: &[u8]) -> Res<Vec<u8>> {
    const BAD: StoreError = StoreError::Corrupt("a keyed index entry");
    let (body, end) = escaped.split_at(escaped.len().checked_sub(2).ok_or(BAD)?);
    let mut key = Vec::with_capacity(body.len());
    let mut bytes = body.iter();
    while let Some(&byte) = bytes.next() {
        key.push(byte);
        if byte == 0 && bytes.next() != Some(&0xFF) {
            return Err(BAD);
        }
    }
    if end == [0, 0] { Ok(key) } else { Err(BAD) }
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
        self.grow(dir, rows, BTreeMap::new())
    }

    /// As [`Index::extend`], and each row of a kind that declares keys is also found by them. A kind the schema
    /// does not know, and a culled row, get the kernel's keys alone; a row the schema knows and cannot read is an
    /// error, since an index that passed over it would answer wrongly without saying so.
    pub fn extend_with<D: Dir>(&self, dir: &mut D, schema: &Schema, rows: &[Row]) -> Result<Index, ModelError> {
        let mut edits = BTreeMap::new();
        for row in rows {
            let body = match schema.read(row) {
                Ok(Read::Event { body, .. }) => body,
                Ok(Read::Culled) | Err(SchemaError::UnknownKind(_)) => continue,
                Err(e) => return Err(e.into()),
            };
            let kind = schema.kind(row.kind)?;
            for (tag, found_by) in kind.keys.map(|keys| keys(row, &body)).unwrap_or_default() {
                let mut k = keyed_prefix(tag, &found_by, true);
                k.extend_from_slice(&row.seq.to_be_bytes());
                edits.insert(k, Some(Vec::new()));
            }
            if let Some((start, end)) = kind.span.and_then(|span| span(row, &body)).filter(|(start, end)| start <= end) {
                let level = span_level(start, end);
                for bucket in [u64::from(start) >> level, u64::from(end) >> level] {
                    edits.insert(span_key(level, bucket, row.seq), Some([start.to_be_bytes(), end.to_be_bytes()].concat()));
                }
            }
        }
        Ok(self.grow(dir, rows, edits)?)
    }

    fn grow<D: Dir>(&self, dir: &mut D, rows: &[Row], mut edits: BTreeMap<Vec<u8>, Option<Vec<u8>>>) -> Res<Index> {
        if rows.iter().enumerate().any(|(i, row)| row.seq != self.upto + i as u64) {
            return Err(StoreError::Row("not the next rows of the log"));
        }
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

    /// The events before `as_of` found by exactly `key` under `tag`, oldest first.
    pub fn keyed<D: Dir>(&self, dir: &D, tag: u32, key: &[u8], as_of: u64) -> Res<Vec<u64>> {
        let lo = keyed_prefix(tag, key, true);
        let hi = [lo.as_slice(), &[0xFF; 9]].concat();
        Ok(self.keyed_scan(dir, &lo, &hi, as_of)?.into_iter().map(|(_, seq)| seq).collect())
    }

    /// The events before `as_of` found under `tag` by a key from `from` up to but not including `to`, in the
    /// order of their keys and then of writing, each with its key. A prefix search is the range from the prefix to
    /// the prefix with its last byte one higher.
    pub fn keyed_range<D: Dir>(&self, dir: &D, tag: u32, from: &[u8], to: &[u8], as_of: u64) -> Res<Vec<(Vec<u8>, u64)>> {
        self.keyed_scan(dir, &keyed_prefix(tag, from, false), &keyed_prefix(tag, to, false), as_of)
    }

    /// The events before `as_of` whose span overlaps the time from `from` to `to` inclusive, oldest first, each
    /// with its span.
    pub fn spanning<D: Dir>(&self, dir: &D, from: u32, to: u32, as_of: u64) -> Res<Vec<(u64, u32, u32)>> {
        let mut found: BTreeMap<u64, (u32, u32)> = BTreeMap::new();
        if from > to {
            return Ok(Vec::new());
        }
        for level in 0..=32u8 {
            let (lo, hi) = (span_key(level, u64::from(from) >> level, 0), span_key(level, (u64::from(to) >> level) + 1, 0));
            for (k, v) in prolly::range(dir, self.root, &lo, &hi)? {
                let (seq, Some(span)) = (seq_at(&k, 10)?, v.first_chunk::<8>()) else { return Err(StoreError::Corrupt("a span index entry")) };
                let (start, end) = (u32::from_be_bytes(span[..4].try_into().expect("four")), u32::from_be_bytes(span[4..].try_into().expect("four")));
                if seq < as_of && start <= to && end >= from {
                    found.insert(seq, (start, end));
                }
            }
        }
        Ok(found.into_iter().map(|(seq, (start, end))| (seq, start, end)).collect())
    }

    fn keyed_scan<D: Dir>(&self, dir: &D, lo: &[u8], hi: &[u8], as_of: u64) -> Res<Vec<(Vec<u8>, u64)>> {
        let mut found = Vec::new();
        for (k, _) in prolly::range(dir, self.root, lo, hi)? {
            let seq = seq_at(&k, k.len().saturating_sub(8))?;
            if seq < as_of {
                found.push((unescape(&k[5..k.len() - 8])?, seq));
            }
        }
        Ok(found)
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

    mod keyed {
        use super::super::*;
        use crate::schema::Kind;
        use annal_det::{Stream, Value};
        use annal_store::dir::MemDir;

        const NAME: u32 = 1;
        const CHILD_OF: u32 = 2;
        const CELL: u32 = 3;
        const NAMED: u32 = 10;
        const BORN: u32 = 11;
        const MOVED: u32 = 12;

        /// A naming is found by the name; version 1 stored it in capitals, version 2 as it is said.
        fn name_keys(_: &Row, body: &Value) -> Vec<(u32, Vec<u8>)> {
            match body {
                Value::Bytes(name) => vec![(NAME, name.clone())],
                _ => vec![],
            }
        }

        fn lower(body: Value) -> Value {
            match body {
                Value::Bytes(name) => Value::Bytes(name.to_ascii_lowercase()),
                other => other,
            }
        }

        /// A birth is found by each parent (roles 2 and 3).
        fn parent_keys(row: &Row, _: &Value) -> Vec<(u32, Vec<u8>)> {
            row.roles.iter().filter(|(role, _)| *role != 1).map(|(_, parent)| (CHILD_OF, parent.to_be_bytes().to_vec())).collect()
        }

        /// A move is found by the cell moved to: `[x, y]`.
        fn cell_keys(_: &Row, body: &Value) -> Vec<(u32, Vec<u8>)> {
            match body {
                Value::List(at) => match at.as_slice() {
                    [Value::Int(x), Value::Int(y)] => vec![(CELL, [(*x as u32).to_be_bytes(), (*y as u32).to_be_bytes()].concat())],
                    _ => vec![],
                },
                _ => vec![],
            }
        }

        fn schema() -> Schema {
            Schema::new(vec![
                Kind::new(NAMED, "named", &[(1, "bearer")]).then(lower).indexed(name_keys),
                Kind::new(BORN, "born", &[(1, "child"), (2, "mother"), (3, "father")]).indexed(parent_keys),
                Kind::new(MOVED, "moved", &[(1, "mover")]).indexed(cell_keys),
                Kind::new(13, "plain", &[]),
            ])
            .unwrap()
        }

        #[test]
        fn declared_keys_find_what_a_scan_of_the_log_finds() {
            let schema = schema();
            let s = Stream::new(0x4E75, 1);
            let names: [&[u8]; 8] = [b"an", b"ana", b"anab", b"ana\0b", b"ana\0", b"bo", b"", b"\0\0"];
            let mut log = Log::open(MemDir::default()).unwrap();
            // What each row should be found by, worked out as the rows are made.
            let mut want: Vec<(u32, Vec<u8>, u64)> = Vec::new();
            for i in 0..3_000u64 {
                let seq = match s.below(i, 5) {
                    0 => {
                        let name = names[s.below(10_000 + i, 8) as usize];
                        // Half are old rows, stored at version 1 in capitals.
                        let old = s.below(20_000 + i, 2) == 0;
                        let payload = if old { Value::List(vec![Value::Int(1), Value::Bytes(name.to_ascii_uppercase())]).encode() } else { schema.write(NAMED, Value::Bytes(name.to_vec())).unwrap() };
                        let seq = log.append(NAMED, 0, 0, vec![(1, i)], vec![], payload).unwrap();
                        want.push((NAME, name.to_vec(), seq));
                        seq
                    }
                    1 => {
                        let (mother, father) = (s.below(30_000 + i, 40), 100 + s.below(40_000 + i, 40));
                        let seq = log.append(BORN, 0, 0, vec![(1, 1_000 + i), (2, mother), (3, father)], vec![], schema.write(BORN, Value::Nil).unwrap()).unwrap();
                        want.push((CHILD_OF, mother.to_be_bytes().to_vec(), seq));
                        want.push((CHILD_OF, father.to_be_bytes().to_vec(), seq));
                        seq
                    }
                    2 => {
                        let (x, y) = (s.below(50_000 + i, 6) as u32, s.below(60_000 + i, 300) as u32);
                        let seq = log.append(MOVED, 0, 0, vec![(1, i)], vec![], schema.write(MOVED, Value::List(vec![Value::Int(i64::from(x)), Value::Int(i64::from(y))])).unwrap()).unwrap();
                        want.push((CELL, [x.to_be_bytes(), y.to_be_bytes()].concat(), seq));
                        seq
                    }
                    // A kind with no keys, and a kind the schema has never heard of.
                    3 => log.append(13, 0, 0, vec![], vec![], schema.write(13, Value::Nil).unwrap()).unwrap(),
                    _ => log.append(999, 0, 0, vec![], vec![], vec![1, 2, 3]).unwrap(),
                };
                if seq % 700 == 699 {
                    log.seal().unwrap();
                }
            }
            let rows = log.rows().unwrap();
            let mut index = Index::EMPTY;
            for batch in rows.chunks(431) {
                index = index.extend_with(log.dir_mut(), &schema, batch).unwrap();
            }
            assert_eq!(index, Index::EMPTY.extend_with(log.dir_mut(), &schema, &rows).unwrap(), "in batches or at once: one snapshot");
            // The kernel's own keys are all still there.
            assert_eq!(index.of_kind(log.dir(), BORN, u64::MAX).unwrap().len(), rows.iter().filter(|r| r.kind == BORN).count());

            let dir = log.dir();
            for as_of in [0u64, 900, 3_000] {
                let scan = |tag: u32, pick: &dyn Fn(&[u8]) -> bool| -> Vec<(Vec<u8>, u64)> {
                    let mut found: Vec<(Vec<u8>, u64)> = want.iter().filter(|(t, k, seq)| *t == tag && *seq < as_of && pick(k)).map(|(_, k, seq)| (k.clone(), *seq)).collect();
                    found.sort();
                    found
                };
                for name in names {
                    let exact: Vec<u64> = scan(NAME, &|k| k == name).into_iter().map(|(_, seq)| seq).collect();
                    assert_eq!(index.keyed(dir, NAME, name, as_of).unwrap(), exact, "name {name:?} as of {as_of}");
                }
                // Every name beginning "an": the range from "an" to "ao".
                assert_eq!(index.keyed_range(dir, NAME, b"an", b"ao", as_of).unwrap(), scan(NAME, &|k| k.starts_with(b"an")));
                assert_eq!(index.keyed_range(dir, NAME, b"", b"\xFF", as_of).unwrap(), scan(NAME, &|_| true));
                for parent in [0u64, 7, 39, 100, 139, 500] {
                    let children: Vec<u64> = scan(CHILD_OF, &|k| k == parent.to_be_bytes()).into_iter().map(|(_, seq)| seq).collect();
                    assert_eq!(index.keyed(dir, CHILD_OF, &parent.to_be_bytes(), as_of).unwrap(), children, "children of {parent} as of {as_of}");
                }
                // Column 3, rows 100 to 199: a box of cells is a range of keys.
                let (lo, hi) = ([3u32.to_be_bytes(), 100u32.to_be_bytes()].concat(), [3u32.to_be_bytes(), 200u32.to_be_bytes()].concat());
                assert_eq!(index.keyed_range(dir, CELL, &lo, &hi, as_of).unwrap(), scan(CELL, &|k| k >= lo.as_slice() && k < hi.as_slice()));
            }

            // A row the schema knows and cannot read stops the index, and says which way it is wrong.
            let seq = log.append(NAMED, 0, 0, vec![], vec![], Value::List(vec![Value::Int(9), Value::Nil]).encode()).unwrap();
            let newer = log.rows().unwrap()[seq as usize..].to_vec();
            assert!(matches!(index.extend_with(log.dir_mut(), &schema, &newer), Err(ModelError::Schema(SchemaError::Newer { .. }))));
        }
    }

    mod spans {
        use super::super::*;
        use crate::schema::Kind;
        use annal_det::{Stream, Value};
        use annal_store::dir::MemDir;

        /// A reign runs from the row's time for the body's count of ticks; a body that is not a count has no span.
        fn reign(row: &Row, body: &Value) -> Option<(u32, u32)> {
            match body {
                Value::Int(length) => Some((row.time, row.time.saturating_add(u32::try_from(*length).ok()?))),
                _ => None,
            }
        }

        #[test]
        fn what_was_going_on_between_two_times() {
            let schema = Schema::new(vec![Kind::new(1, "reign", &[]).spanned(reign), Kind::new(2, "note", &[])]).unwrap();
            let s = Stream::new(0x5BA2, 7);
            let mut log = Log::open(MemDir::default()).unwrap();
            let mut spans: Vec<(u64, u32, u32)> = Vec::new();
            let mut time = 0u32;
            for i in 0..4_000u64 {
                time += s.below(i, 50) as u32;
                // Lengths from nothing to most of the clock, so every level is used.
                let length = [0u64, 1, 7, 300, 40_000, 3_000_000, u64::from(u32::MAX)][s.below(10_000 + i, 7) as usize];
                let length = s.below(20_000 + i, length + 1);
                match s.below(30_000 + i, 4) {
                    0 => drop(log.append(2, time, 0, vec![], vec![], schema.write(2, Value::Nil).unwrap()).unwrap()),
                    1 => drop(log.append(1, time, 0, vec![], vec![], schema.write(1, Value::Text("unknown".into())).unwrap()).unwrap()),
                    _ => {
                        let seq = log.append(1, time, 0, vec![], vec![], schema.write(1, Value::Int(length as i64)).unwrap()).unwrap();
                        spans.push((seq, time, time.saturating_add(length as u32)));
                    }
                }
            }
            let rows = log.rows().unwrap();
            let mut index = Index::EMPTY;
            for batch in rows.chunks(613) {
                index = index.extend_with(log.dir_mut(), &schema, batch).unwrap();
            }
            assert_eq!(index, Index::EMPTY.extend_with(log.dir_mut(), &schema, &rows).unwrap());
            let dir = log.dir();
            for q in 0..300u64 {
                let from = s.below(40_000 + q, u64::from(time) + 1_000) as u32;
                let to = from.saturating_add([0u64, 3, 500, 90_000, u64::from(u32::MAX)][s.below(50_000 + q, 5) as usize] as u32);
                let as_of = [u64::MAX, 2_000, 1][s.below(60_000 + q, 3) as usize];
                let want: Vec<(u64, u32, u32)> = spans.iter().copied().filter(|(seq, start, end)| *seq < as_of && *start <= to && *end >= from).collect();
                assert_eq!(index.spanning(dir, from, to, as_of).unwrap(), want, "{from}..={to} as of {as_of}");
            }
            assert_eq!(index.spanning(dir, 0, u32::MAX, u64::MAX).unwrap().len(), spans.len(), "all of time finds every span once");
            assert_eq!(index.spanning(dir, 9, 3, u64::MAX).unwrap(), vec![]);
        }
    }
}
