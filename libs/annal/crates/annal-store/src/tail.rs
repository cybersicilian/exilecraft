//! The write-ahead tail: rows not yet sealed, one frame each, appended as they arrive. A frame is the row's length,
//! its bytes and a four-byte hash tag. After a crash, reading stops at the first frame that is cut short or does
//! not match its tag; everything before it is kept.

use crate::row::Row;
use annal_det::enc::{put_varint, Reader};
use annal_det::Hash;

/// The tail of the first branch, canon.
pub const TAIL: &str = "tail-canon.wal";

/// Each branch keeps its own tail.
pub fn tail_file(branch: &str) -> String {
    format!("tail-{branch}.wal")
}

pub fn frame(row: &Row) -> Vec<u8> {
    let mut body = Vec::new();
    row.write(&mut body);
    let mut out = Vec::with_capacity(body.len() + 8);
    put_varint(&mut out, body.len() as u64);
    out.extend_from_slice(&body);
    out.extend_from_slice(&Hash::of(&body).tag4());
    out
}

/// A zero-length frame marks a batch; the following length, body and tag cover all its row frames.
/// Zero cannot be a valid row frame, so existing tails remain readable.
pub fn batch_frame(rows: &[Row]) -> Vec<u8> {
    let body: Vec<u8> = rows.iter().flat_map(frame).collect();
    let mut out = vec![0];
    put_varint(&mut out, body.len() as u64);
    out.extend_from_slice(&body);
    out.extend_from_slice(&Hash::of(&body).tag4());
    out
}

/// The whole rows at the front of `bytes`, and how many bytes they take.
pub fn recover(bytes: &[u8]) -> (Vec<Row>, usize) {
    recover_frames(bytes, true)
}

fn recover_frames(bytes: &[u8], allow_batch: bool) -> (Vec<Row>, usize) {
    let mut rows = Vec::new();
    let mut r = Reader::new(bytes);
    let mut good = 0;
    while r.remaining() > 0 {
        let Ok(mut body) = r.blob() else { break };
        let batch = body.is_empty();
        if batch {
            if !allow_batch { break; }
            let Ok(bytes) = r.blob() else { break };
            body = bytes;
        }
        let Ok(tag) = r.bytes(4) else { break };
        if tag != Hash::of(body).tag4() {
            break;
        }
        if batch {
            let (batch_rows, used) = recover_frames(body, false);
            if batch_rows.is_empty() || used != body.len() { break; }
            rows.extend(batch_rows);
        } else {
            let mut inner = Reader::new(body);
            let Ok(row) = Row::read(&mut inner) else { break };
            if inner.finish().is_err() { break; }
            rows.push(row);
        }
        good = r.pos();
    }
    (rows, good)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn every_torn_batch_keeps_only_the_preceding_frames() {
        let first = Row { seq: 0, kind: 1, time: 0, precision: 0, roles: vec![], causes: vec![], payload: vec![] };
        let batch: Vec<Row> = (1..4).map(|seq| Row { seq, kind: 2, ..first.clone() }).collect();
        let prefix = frame(&first);
        let encoded = batch_frame(&batch);
        for end in 0..encoded.len() {
            let bytes = [prefix.as_slice(), &encoded[..end]].concat();
            assert_eq!(recover(&bytes), (vec![first.clone()], prefix.len()), "cut at {end}");
        }
        let bytes = [prefix.as_slice(), encoded.as_slice()].concat();
        assert_eq!(recover(&bytes), ([vec![first], batch].concat(), bytes.len()));
    }
}
