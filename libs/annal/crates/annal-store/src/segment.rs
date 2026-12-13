//! The sealed segment: a run of consecutive rows, written once and never changed. Columns are stored apart (kinds
//! together, times together, and so on) so like values sit side by side. Each segment names the hash of the one
//! before it; a segment's own id is the hash of its bytes, so the last id vouches for the whole history.

use crate::dir::{Res, StoreError};
use crate::row::{back, Row};
use annal_det::enc::{put_varint, unzigzag, zigzag, Reader};
use annal_det::Hash;

pub const MAGIC: &[u8; 8] = b"ANNALSG1";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Segment {
    pub prev: Hash,
    pub rows: Vec<Row>,
}

/// The bytes of a segment holding `rows`, which must be consecutive and non-empty.
pub fn seal(prev: Hash, rows: &[Row]) -> Res<Vec<u8>> {
    let first = rows.first().ok_or(StoreError::Row("an empty segment"))?.seq;
    let mut cols: [Vec<u8>; 9] = Default::default();
    let [kinds, times, precisions, role_counts, roles, cause_counts, causes, payload_lens, payloads] = &mut cols;
    let mut last_time = 0i64;
    for (i, row) in rows.iter().enumerate() {
        row.check()?;
        if row.seq != first + i as u64 {
            return Err(StoreError::Row("rows not consecutive"));
        }
        put_varint(kinds, u64::from(row.kind));
        put_varint(times, zigzag(i64::from(row.time) - last_time));
        last_time = i64::from(row.time);
        precisions.push(row.precision);
        put_varint(role_counts, row.roles.len() as u64);
        for &(role, entity) in &row.roles {
            put_varint(roles, u64::from(role));
            put_varint(roles, entity);
        }
        put_varint(cause_counts, row.causes.len() as u64);
        for &cause in &row.causes {
            put_varint(causes, row.seq - cause);
        }
        put_varint(payload_lens, row.payload.len() as u64);
        payloads.extend_from_slice(&row.payload);
    }
    let mut out = Vec::with_capacity(64 + cols.iter().map(Vec::len).sum::<usize>());
    out.extend_from_slice(MAGIC);
    out.extend_from_slice(&prev.0);
    put_varint(&mut out, first);
    put_varint(&mut out, rows.len() as u64);
    for col in &cols {
        put_varint(&mut out, col.len() as u64);
        out.extend_from_slice(col);
    }
    Ok(out)
}

const BAD: StoreError = StoreError::Corrupt("segment");

/// A place in a segment's columns: the next row to read from each. `marks` starts one beside any row.
pub(crate) struct Walk<'a> {
    kinds: Reader<'a>,
    times: Reader<'a>,
    precisions: Reader<'a>,
    role_counts: Reader<'a>,
    roles: Reader<'a>,
    cause_counts: Reader<'a>,
    causes: Reader<'a>,
    payload_lens: Reader<'a>,
    payloads: Reader<'a>,
    pub(crate) last_time: i64,
}

impl<'a> Walk<'a> {
    /// A walk over the nine columns (or stretches of them, each starting at a row's first byte), with the time of
    /// the row before.
    pub(crate) fn new(cols: [&'a [u8]; 9], last_time: i64) -> Walk<'a> {
        let [kinds, times, precisions, role_counts, roles, cause_counts, causes, payload_lens, payloads] = cols.map(Reader::new);
        Walk { kinds, times, precisions, role_counts, roles, cause_counts, causes, payload_lens, payloads, last_time }
    }

    /// Where the walk stands in each column.
    pub(crate) fn places(&self) -> [u64; 9] {
        [&self.kinds, &self.times, &self.precisions, &self.role_counts, &self.roles, &self.cause_counts, &self.causes, &self.payload_lens, &self.payloads]
            .map(|r| r.pos() as u64)
    }

    /// Reads the next row, which has number `seq`. With `keep` it is built and checked; without, it is stepped
    /// over and nothing is allocated for it.
    pub(crate) fn row(&mut self, seq: u64, keep: bool) -> Res<Option<Row>> {
        self.last_time += unzigzag(self.times.varint()?);
        let time = u32::try_from(self.last_time).map_err(|_| BAD)?;
        let (kind, precision) = (self.kinds.varint_u32()?, self.precisions.u8()?);
        let (n_roles, n_causes, len) = (self.role_counts.count(0)?, self.cause_counts.count(0)?, self.payload_lens.count(0)?);
        if !keep {
            for _ in 0..n_roles {
                self.roles.varint()?;
                self.roles.varint()?;
            }
            for _ in 0..n_causes {
                self.causes.varint()?;
            }
            self.payloads.bytes(len)?;
            return Ok(None);
        }
        let mut roles = Vec::with_capacity(n_roles.min(256));
        for _ in 0..n_roles {
            roles.push((self.roles.varint_u32()?, self.roles.varint()?));
        }
        let mut causes = Vec::with_capacity(n_causes.min(256));
        for _ in 0..n_causes {
            causes.push(back(seq, self.causes.varint()?)?);
        }
        let row = Row { seq, kind, time, precision, roles, causes, payload: self.payloads.bytes(len)?.to_vec() };
        row.check()?;
        Ok(Some(row))
    }
}

/// A segment's header and where its columns lie: everything a reader needs before its first row.
pub(crate) struct Head<'a> {
    pub(crate) prev: Hash,
    pub(crate) first: u64,
    pub(crate) count: usize,
    /// A walk at the first row.
    pub(crate) walk: Walk<'a>,
    /// Each column's (start in the file, length).
    pub(crate) cols: [(u64, u64); 9],
    /// Whatever follows the columns.
    pub(crate) rest: Reader<'a>,
}

pub(crate) fn begin(bytes: &[u8]) -> Res<Head<'_>> {
    let mut r = Reader::new(bytes);
    if r.bytes(8)? != MAGIC {
        return Err(BAD);
    }
    let prev = Hash(r.bytes(32)?.try_into().map_err(|_| BAD)?);
    let first = r.varint()?;
    let count = r.count(4)?;
    if count == 0 || count > crate::limits::MAX_SEGMENT_ROWS {
        return Err(BAD);
    }
    let mut cols = [(0u64, 0u64); 9];
    let mut slices: [&[u8]; 9] = [&[]; 9];
    for (c, slice) in slices.iter_mut().enumerate() {
        *slice = r.blob()?;
        cols[c] = ((r.pos() - slice.len()) as u64, slice.len() as u64);
    }
    Ok(Head { prev, first, count, walk: Walk::new(slices, 0), cols, rest: r })
}

/// Reads a segment back, refusing bytes `seal` would not have written.
pub fn open(bytes: &[u8]) -> Res<Segment> {
    let Head { prev, first, count, mut walk, rest: r, .. } = begin(bytes)?;
    let mut rows = Vec::with_capacity(count);
    for i in 0..count {
        rows.extend(walk.row(first.checked_add(i as u64).ok_or(BAD)?, true)?);
    }
    let Walk { kinds, times, precisions, role_counts, roles, cause_counts, causes, payload_lens, payloads, .. } = walk;
    for column in [kinds, times, precisions, role_counts, roles, cause_counts, causes, payload_lens, payloads] {
        column.finish()?;
    }
    r.finish()?;
    Ok(Segment { prev, rows })
}

/// The rows at these places in a segment (0 is its first row), which must ascend. Rows not asked for are stepped
/// over without being built, and nothing after the last one asked for is read. It is the reader for a segment
/// already on the log's chain, whose bytes the audit vouches for; `open` is the one that refuses anything `seal`
/// would not have written.
pub fn pick(bytes: &[u8], places: &[u64]) -> Res<Vec<Row>> {
    let Head { first, count, mut walk, .. } = begin(bytes)?;
    let mut rows = Vec::with_capacity(places.len());
    let mut at = 0u64;
    for &place in places {
        if place < at || place >= count as u64 {
            return Err(StoreError::Row("no such row in the segment, or places not ascending"));
        }
        while at < place {
            walk.row(first.checked_add(at).ok_or(BAD)?, false)?;
            at += 1;
        }
        rows.extend(walk.row(first.checked_add(at).ok_or(BAD)?, true)?);
        at += 1;
    }
    Ok(rows)
}

/// A sealed segment as text, a line a row, for a reader with no code of ours:
///
/// ```text
/// segment prev=<64 hex> first=<seq> rows=<count>
/// <seq> kind=<kind> time=<time>/<precision> roles=<role>:<entity>,... causes=<seq>,... payload=<hex>
/// ```
///
/// Nothing is left out, so the rows can be rebuilt from the text. A culled row has kind 4294967295 and nothing
/// after its time.
pub fn text(bytes: &[u8]) -> Res<String> {
    use std::fmt::Write;
    let seg = open(bytes)?;
    let mut out = String::with_capacity(64 + bytes.len() * 3);
    let first = seg.rows.first().map_or(0, |r| r.seq);
    writeln!(out, "segment prev={} first={first} rows={}", seg.prev.hex(), seg.rows.len()).expect("a string takes any write");
    for row in &seg.rows {
        write!(out, "{} kind={} time={}/{} roles=", row.seq, row.kind, row.time, row.precision).expect("a string");
        for (i, (role, entity)) in row.roles.iter().enumerate() {
            write!(out, "{}{role}:{entity}", if i == 0 { "" } else { "," }).expect("a string");
        }
        out.push_str(" causes=");
        for (i, cause) in row.causes.iter().enumerate() {
            write!(out, "{}{cause}", if i == 0 { "" } else { "," }).expect("a string");
        }
        out.push_str(" payload=");
        for byte in &row.payload {
            write!(out, "{byte:02x}").expect("a string");
        }
        out.push('\n');
    }
    Ok(out)
}

