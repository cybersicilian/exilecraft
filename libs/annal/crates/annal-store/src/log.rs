//! The log: sealed segments on a hash chain, then the tail. Opening it checks every segment against its id and the
//! chain, and recovers the tail. Appending never rewrites anything already written.

use crate::dir::{Dir, Res, StoreError};
use crate::row::Row;
use crate::segment;
use crate::tail::{self, TAIL};
use annal_det::{Hash, Value};

pub const MANIFEST: &str = "MANIFEST";
/// The provisional manifest form of U0; U1 replaces it with the full manifest (branches, snapshots, retention).
const MANIFEST_TAG: &str = "annal-manifest-0";

/// One sealed segment, as the manifest lists it.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct SegRef {
    pub id: Hash,
    pub first_seq: u64,
    pub count: u64,
}

impl SegRef {
    pub fn file(&self) -> String {
        format!("seg-{:016x}-{}", self.first_seq, &self.id.hex()[..16])
    }
}

pub struct Log<D: Dir> {
    dir: D,
    segments: Vec<SegRef>,
    hot: Vec<Row>,
    next_seq: u64,
    /// Set when a write failed: what is on disk is no longer known, so the log refuses writes until reopened.
    poisoned: bool,
}

fn manifest_bytes(segments: &[SegRef]) -> Vec<u8> {
    let list = segments
        .iter()
        .map(|s| Value::List(vec![Value::Bytes(s.id.0.to_vec()), Value::Int(s.first_seq as i64), Value::Int(s.count as i64)]))
        .collect();
    Value::List(vec![Value::Text(MANIFEST_TAG.into()), Value::List(list)]).encode()
}

fn manifest_read(bytes: &[u8]) -> Res<Vec<SegRef>> {
    let bad = || StoreError::Corrupt("manifest");
    let Value::List(top) = Value::decode(bytes)? else { return Err(bad()) };
    let [Value::Text(tag), Value::List(list)] = top.as_slice() else { return Err(bad()) };
    if tag != MANIFEST_TAG {
        return Err(bad());
    }
    let mut out = Vec::with_capacity(list.len());
    for entry in list {
        let Value::List(fields) = entry else { return Err(bad()) };
        let [Value::Bytes(id), Value::Int(first), Value::Int(count)] = fields.as_slice() else { return Err(bad()) };
        out.push(SegRef {
            id: Hash(id.as_slice().try_into().map_err(|_| bad())?),
            first_seq: u64::try_from(*first).map_err(|_| bad())?,
            count: u64::try_from(*count).map_err(|_| bad())?,
        });
    }
    Ok(out)
}

impl<D: Dir> Log<D> {
    /// Opens the log in `dir`, or starts an empty one. Fails if a segment is missing, altered or out of chain.
    pub fn open(mut dir: D) -> Res<Log<D>> {
        let segments = match dir.read(MANIFEST)? {
            Some(bytes) => manifest_read(&bytes)?,
            None => Vec::new(),
        };
        let mut next_seq = 0u64;
        let mut head = Hash::ZERO;
        for (at, seg) in segments.iter().enumerate() {
            let bytes = dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
            let parsed = segment::open(&bytes)?;
            let fits = Hash::of(&bytes) == seg.id
                && parsed.prev == head
                && seg.first_seq == next_seq
                && parsed.rows[0].seq == next_seq
                && parsed.rows.len() as u64 == seg.count;
            if !fits {
                return Err(StoreError::Chain { at });
            }
            next_seq += seg.count;
            head = seg.id;
        }
        let stored = dir.read(TAIL)?.unwrap_or_default();
        let (rows, good) = tail::recover(&stored);
        // Rows already sealed can linger if a crash fell between writing the manifest and clearing the tail.
        let mut hot: Vec<Row> = Vec::new();
        for row in rows.into_iter().filter(|r| r.seq >= next_seq) {
            if row.seq != next_seq + hot.len() as u64 {
                break;
            }
            hot.push(row);
        }
        let kept: Vec<u8> = hot.iter().flat_map(tail::frame).collect();
        if kept != stored || good != stored.len() {
            dir.write_atomic(TAIL, &kept)?;
        }
        let next_seq = next_seq + hot.len() as u64;
        Ok(Log { dir, segments, hot, next_seq, poisoned: false })
    }

    /// Appends one event and returns its sequence number. The row is in the tail before this returns.
    pub fn append(&mut self, kind: u32, time: u32, precision: u8, roles: Vec<(u32, u64)>, causes: Vec<u64>, payload: Vec<u8>) -> Res<u64> {
        self.usable()?;
        let row = Row { seq: self.next_seq, kind, time, precision, roles, causes, payload };
        row.check()?;
        let wrote = self.dir.append(TAIL, &tail::frame(&row));
        self.guard(wrote)?;
        self.hot.push(row);
        self.next_seq += 1;
        Ok(self.next_seq - 1)
    }

    /// Seals the tail's rows into a segment. The segment is written first, then the manifest, then the tail is
    /// cleared: a crash between any two leaves a log that opens to the same rows.
    pub fn seal(&mut self) -> Res<Option<Hash>> {
        self.usable()?;
        if self.hot.is_empty() {
            return Ok(None);
        }
        let bytes = segment::seal(self.head(), &self.hot)?;
        let seg = SegRef { id: Hash::of(&bytes), first_seq: self.hot[0].seq, count: self.hot.len() as u64 };
        let wrote = self.dir.write_atomic(&seg.file(), &bytes);
        self.guard(wrote)?;
        self.segments.push(seg);
        let wrote = self.dir.write_atomic(MANIFEST, &manifest_bytes(&self.segments));
        self.guard(wrote)?;
        let wrote = self.dir.write_atomic(TAIL, &[]);
        self.guard(wrote)?;
        self.hot.clear();
        Ok(Some(seg.id))
    }

    fn usable(&self) -> Res<()> {
        if self.poisoned { Err(StoreError::Io("a write failed; reopen the log".into())) } else { Ok(()) }
    }

    fn guard(&mut self, wrote: Res<()>) -> Res<()> {
        self.poisoned |= wrote.is_err();
        wrote
    }

    /// The id of the last sealed segment: it vouches for every sealed row.
    pub fn head(&self) -> Hash {
        self.segments.last().map_or(Hash::ZERO, |s| s.id)
    }

    pub fn next_seq(&self) -> u64 {
        self.next_seq
    }

    pub fn segments(&self) -> &[SegRef] {
        &self.segments
    }

    pub fn dir(&self) -> &D {
        &self.dir
    }

    pub fn into_dir(self) -> D {
        self.dir
    }

    /// Every row, oldest first.
    pub fn rows(&self) -> Res<Vec<Row>> {
        let mut out = Vec::with_capacity(self.next_seq as usize);
        for (at, seg) in self.segments.iter().enumerate() {
            let bytes = self.dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
            out.extend(segment::open(&bytes)?.rows);
        }
        out.extend(self.hot.iter().cloned());
        Ok(out)
    }

    /// State is a fold of the log: the same rows through the same step give the same state.
    pub fn fold<S>(&self, init: S, mut step: impl FnMut(S, &Row) -> S) -> Res<S> {
        Ok(self.rows()?.iter().fold(init, |s, row| step(s, row)))
    }
}
