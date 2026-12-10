//! The event row: the one record the log holds. Change happens only through events.

use crate::dir::{Res, StoreError};
use annal_det::enc::{put_varint, Reader};

/// The precision tag of a time that was never placed on the clock.
pub const UNCLOCKED: u8 = 255;
pub const MAX_ROLES: usize = 255;
pub const MAX_CAUSES: usize = 255;
pub const MAX_PAYLOAD: usize = 1 << 20;

/// One event. `kind` and each role's number are names a higher tier's schema gives meaning to; `time` is a count of
/// beats and `precision` says how finely it is known (0 exact, [`UNCLOCKED`] not on the clock; the steps between
/// belong to the schema). `causes` are sequence numbers of earlier events. `payload` is bytes in the canonical
/// encoding.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Row {
    pub seq: u64,
    pub kind: u32,
    pub time: u32,
    pub precision: u8,
    /// (role, entity), strictly ascending.
    pub roles: Vec<(u32, u64)>,
    /// Strictly ascending, each below `seq`: references point backward.
    pub causes: Vec<u64>,
    pub payload: Vec<u8>,
}

impl Row {
    pub fn check(&self) -> Res<()> {
        if self.roles.len() > MAX_ROLES || self.causes.len() > MAX_CAUSES || self.payload.len() > MAX_PAYLOAD {
            return Err(StoreError::Row("over a declared limit"));
        }
        if self.roles.windows(2).any(|w| w[0] >= w[1]) {
            return Err(StoreError::Row("roles not strictly ascending"));
        }
        if self.causes.windows(2).any(|w| w[0] >= w[1]) {
            return Err(StoreError::Row("causes not strictly ascending"));
        }
        if self.causes.last().is_some_and(|&c| c >= self.seq) {
            return Err(StoreError::Row("a cause does not point backward"));
        }
        Ok(())
    }

    /// The row's canonical bytes. A cause is written as its distance back from `seq`.
    pub fn write(&self, o: &mut Vec<u8>) {
        put_varint(o, self.seq);
        put_varint(o, u64::from(self.kind));
        put_varint(o, u64::from(self.time));
        o.push(self.precision);
        put_varint(o, self.roles.len() as u64);
        for &(role, entity) in &self.roles {
            put_varint(o, u64::from(role));
            put_varint(o, entity);
        }
        put_varint(o, self.causes.len() as u64);
        for &cause in &self.causes {
            put_varint(o, self.seq - cause);
        }
        put_varint(o, self.payload.len() as u64);
        o.extend_from_slice(&self.payload);
    }

    pub fn read(r: &mut Reader<'_>) -> Res<Row> {
        let seq = r.varint()?;
        let kind = r.varint_u32()?;
        let time = r.varint_u32()?;
        let precision = r.u8()?;
        let n = r.count(2)?;
        let mut roles = Vec::with_capacity(n);
        for _ in 0..n {
            roles.push((r.varint_u32()?, r.varint()?));
        }
        let n = r.count(1)?;
        let mut causes = Vec::with_capacity(n);
        for _ in 0..n {
            causes.push(back(seq, r.varint()?)?);
        }
        let payload = r.blob()?.to_vec();
        let row = Row { seq, kind, time, precision, roles, causes, payload };
        row.check()?;
        Ok(row)
    }
}

/// The cause `distance` back from `seq`.
pub(crate) fn back(seq: u64, distance: u64) -> Res<u64> {
    if distance == 0 {
        return Err(StoreError::Row("a cause does not point backward"));
    }
    seq.checked_sub(distance).ok_or(StoreError::Row("a cause before the first event"))
}
