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

fn col<'a>(r: &mut Reader<'a>) -> Res<Reader<'a>> {
    Ok(Reader::new(r.blob()?))
}

/// Reads a segment back, refusing bytes `seal` would not have written.
pub fn open(bytes: &[u8]) -> Res<Segment> {
    let bad = StoreError::Corrupt("segment");
    let mut r = Reader::new(bytes);
    if r.bytes(8)? != MAGIC {
        return Err(bad);
    }
    let prev = Hash(r.bytes(32)?.try_into().map_err(|_| bad.clone())?);
    let first = r.varint()?;
    let count = r.count(4)?;
    if count == 0 || count > crate::limits::MAX_SEGMENT_ROWS {
        return Err(bad);
    }
    let (mut kinds, mut times, mut precisions) = (col(&mut r)?, col(&mut r)?, col(&mut r)?);
    let (mut role_counts, mut roles) = (col(&mut r)?, col(&mut r)?);
    let (mut cause_counts, mut causes) = (col(&mut r)?, col(&mut r)?);
    let (mut payload_lens, mut payloads) = (col(&mut r)?, col(&mut r)?);
    let mut rows = Vec::with_capacity(count);
    let mut last_time = 0i64;
    for i in 0..count {
        let seq = first.checked_add(i as u64).ok_or(bad.clone())?;
        last_time += unzigzag(times.varint()?);
        let time = u32::try_from(last_time).map_err(|_| bad.clone())?;
        let n = role_counts.count(0)?;
        let mut row_roles = Vec::with_capacity(n.min(256));
        for _ in 0..n {
            row_roles.push((roles.varint_u32()?, roles.varint()?));
        }
        let n = cause_counts.count(0)?;
        let mut row_causes = Vec::with_capacity(n.min(256));
        for _ in 0..n {
            row_causes.push(back(seq, causes.varint()?)?);
        }
        let len = payload_lens.count(0)?;
        let row = Row {
            seq,
            kind: kinds.varint_u32()?,
            time,
            precision: precisions.u8()?,
            roles: row_roles,
            causes: row_causes,
            payload: payloads.bytes(len)?.to_vec(),
        };
        row.check()?;
        rows.push(row);
    }
    for column in [kinds, times, precisions, role_counts, roles, cause_counts, causes, payload_lens, payloads] {
        column.finish()?;
    }
    r.finish()?;
    Ok(Segment { prev, rows })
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

