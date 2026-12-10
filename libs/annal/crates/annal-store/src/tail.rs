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

/// The whole rows at the front of `bytes`, and how many bytes they take.
pub fn recover(bytes: &[u8]) -> (Vec<Row>, usize) {
    let mut rows = Vec::new();
    let mut r = Reader::new(bytes);
    let mut good = 0;
    while r.remaining() > 0 {
        let Ok(body) = r.blob() else { break };
        let Ok(tag) = r.bytes(4) else { break };
        if tag != Hash::of(body).tag4() {
            break;
        }
        let mut inner = Reader::new(body);
        let Ok(row) = Row::read(&mut inner) else { break };
        if inner.finish().is_err() {
            break;
        }
        rows.push(row);
        good = r.pos();
    }
    (rows, good)
}
