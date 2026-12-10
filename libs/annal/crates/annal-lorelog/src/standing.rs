//! Standing aggregates kept by deltas: counts the record keeps up to date as rows arrive, never by reading the whole
//! record again. The law (draft, T2): a standing aggregate equals its recomputation from all the rows.

use annal_store::Row;
use std::collections::BTreeMap;

/// Counts by kind, by era and kind, and by entity and kind; the rows and causes seen.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Standing {
    /// The length of an era, in the record's time units (a century of days, say).
    pub era: u32,
    pub rows: u64,
    pub causes: u64,
    pub by_kind: BTreeMap<u32, u64>,
    pub by_era: BTreeMap<(u32, u32), u64>,
    pub by_entity: BTreeMap<(u64, u32), u64>,
    /// The next sequence number expected: rows below it were counted.
    pub next: u64,
}

impl Standing {
    pub fn new(era: u32) -> Standing {
        Standing { era: era.max(1), ..Standing::default() }
    }

    /// Takes the rows not yet counted (those at or past `next`), in order: the delta.
    pub fn apply(&mut self, rows: &[Row]) {
        let from = self.next;
        for r in rows.iter().filter(|r| r.seq >= from) {
            self.rows += 1;
            self.causes += r.causes.len() as u64;
            *self.by_kind.entry(r.kind).or_default() += 1;
            *self.by_era.entry((r.time / self.era, r.kind)).or_default() += 1;
            for (_, e) in &r.roles {
                *self.by_entity.entry((*e, r.kind)).or_default() += 1;
            }
            self.next = r.seq + 1;
        }
    }

    /// The same counts from all the rows at once.
    pub fn recompute(era: u32, rows: &[Row]) -> Standing {
        let mut s = Standing::new(era);
        s.apply(rows);
        s
    }

    /// Rows of `kind` in era `n`.
    pub fn in_era(&self, n: u32, kind: u32) -> u64 {
        self.by_era.get(&(n, kind)).copied().unwrap_or(0)
    }
}
