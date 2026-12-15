//! Retention: what an old stretch of the log is kept as. A row is **hot** in the tail, **warm** in the segment it
//! was sealed into, and **cold** once a run of segments is compacted into one. Compacting may also **cull**: a
//! culled row keeps its place in the order and its time, and loses everything else; what it said is by then in the
//! digest rows a higher tier wrote before asking. A row that any later row names as a cause is never culled.
//!
//! Compaction writes a new segment and a new manifest and touches nothing else, so other branches keep the
//! segments they share. [`Log::audit`] walks every branch and reports what the folder holds; [`Log::sweep`] removes
//! the files nothing refers to any more.

use crate::dir::{Dir, Res, StoreError};
use crate::log::{Log, SegRef, MANIFEST};
use crate::row::Row;
use crate::tail::{self, tail_file};
use crate::{prolly, segment};
use annal_det::Hash;
use std::collections::BTreeSet;

/// The kind of a row whose detail was culled. No event may be appended with it.
pub const CULLED: u32 = u32::MAX;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Compaction {
    pub segment: Hash,
    pub rows: u64,
    pub culled: u64,
    /// Rows the caller would have culled that a later row names as a cause.
    pub kept_for_a_reference: u64,
}

/// What a folder holds, counted over every branch. Segments shared by branches are counted once.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Audit {
    pub branches: u64,
    pub segments: u64,
    /// Segments made by compaction.
    pub cold: u64,
    pub rows: u64,
    pub culled: u64,
    pub snapshots: u64,
    pub chunks: u64,
    /// (row, cause) where a row names a culled row as a cause: appended after the cull.
    pub cites_culled: Vec<(u64, u64)>,
    /// Files no branch, tail or snapshot refers to.
    pub loose_files: Vec<String>,
}

impl<D: Dir> Log<D> {
    fn segment_rows(&self, seg: &SegRef, at: usize) -> Res<Vec<Row>> {
        let bytes = self.dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
        Ok(segment::open(&bytes)?.rows)
    }

    /// Replaces the current branch's sealed segments `from..to` with one cold segment holding the same rows, with
    /// those `cull` picks reduced to their place and time unless a later row on this branch names them as a cause.
    pub fn compact(&mut self, from: usize, to: usize, cull: impl Fn(&Row) -> bool) -> Res<Compaction> {
        self.usable()?;
        let segments = self.segments().to_vec();
        if from >= to || to > segments.len() {
            return Err(StoreError::Row("not a run of sealed segments"));
        }
        let span = segments[from].first_seq..segments[to - 1].end();
        let mut rows = Vec::new();
        let mut cited: BTreeSet<u64> = BTreeSet::new();
        let mut note = |later: &[Row]| cited.extend(later.iter().flat_map(|r| &r.causes).copied().filter(|c| span.contains(c)));
        for (at, seg) in segments.iter().enumerate().skip(from) {
            let seg_rows = self.segment_rows(seg, at)?;
            note(&seg_rows);
            if at < to {
                rows.extend(seg_rows);
            }
        }
        note(&self.hot);
        let (mut culled, mut kept_for_a_reference) = (0, 0);
        for row in rows.iter_mut().filter(|row| row.kind != CULLED) {
            if !cull(row) {
                continue;
            }
            if cited.contains(&row.seq) {
                kept_for_a_reference += 1;
                continue;
            }
            *row = Row { seq: row.seq, kind: CULLED, time: row.time, precision: row.precision, roles: vec![], causes: vec![], payload: vec![] };
            culled += 1;
        }
        let prev = if from == 0 { Hash::ZERO } else { segments[from - 1].chain() };
        crate::limits::fits_segment(rows.len(), crate::limits::payload_bytes(&rows), "the run is larger than one segment: compact a shorter run")?;
        let bytes = segment::seal(prev, &rows)?;
        let cold = SegRef { id: Hash::of(&bytes), first_seq: span.start, count: rows.len() as u64, closes: Some(segments[to - 1].chain()) };
        let wrote = self.dir.write_atomic(&cold.file(), &bytes);
        self.guard(wrote)?;
        let wrote = self.dir.write_atomic(&crate::marks::file(&cold), &crate::marks::build(&bytes)?);
        self.guard(wrote)?;
        let current = self.manifest.current.clone();
        self.manifest.branches.get_mut(&current).expect("the current branch exists").segments.splice(from..to, [cold]);
        self.write_manifest()?;
        Ok(Compaction { segment: cold.id, rows: rows.len() as u64, culled, kept_for_a_reference })
    }

    /// Walks every branch: each segment is what the manifest says and links to the one before, each tail reads,
    /// each snapshot lies within its branch and all its chunks are there. Returns the counts, or the first break.
    pub fn audit(&self) -> Res<Audit> {
        let mut audit = Audit::default();
        let mut used: BTreeSet<String> = BTreeSet::from([MANIFEST.to_owned()]);
        let mut cites: BTreeSet<(u64, u64)> = BTreeSet::new();
        let mut roots: BTreeSet<Hash> = BTreeSet::new();
        for (name, branch) in &self.manifest.branches {
            audit.branches += 1;
            let (mut next, mut head) = (0u64, Hash::ZERO);
            let mut culled: BTreeSet<u64> = BTreeSet::new();
            let mut look = |rows: &[Row], fresh: bool, audit: &mut Audit| {
                for row in rows {
                    if row.kind == CULLED {
                        culled.insert(row.seq);
                    }
                    cites.extend(row.causes.iter().filter(|c| culled.contains(c)).map(|c| (row.seq, *c)));
                }
                if fresh {
                    audit.rows += rows.len() as u64;
                    audit.culled += rows.iter().filter(|row| row.kind == CULLED).count() as u64;
                }
            };
            for (at, seg) in branch.segments.iter().enumerate() {
                let bytes = self.dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
                let parsed = segment::open(&bytes)?;
                let fits = Hash::of(&bytes) == seg.id && parsed.prev == head && seg.first_seq == next && parsed.rows.len() as u64 == seg.count;
                if !fits {
                    return Err(StoreError::Chain { at });
                }
                used.insert(crate::marks::file(seg));
                let fresh = used.insert(seg.file());
                if fresh {
                    audit.segments += 1;
                    audit.cold += u64::from(seg.closes.is_some());
                }
                look(&parsed.rows, fresh, &mut audit);
                (next, head) = (seg.end(), seg.chain());
            }
            let tail_name = tail_file(name);
            let (rows, _) = tail::recover(&self.dir.read(&tail_name)?.unwrap_or_default());
            let rows: Vec<Row> = rows.into_iter().skip_while(|row| row.seq < next).collect();
            if rows.iter().enumerate().any(|(i, row)| row.seq != next + i as u64) {
                return Err(StoreError::Corrupt("a tail out of order"));
            }
            look(&rows, true, &mut audit);
            next += rows.len() as u64;
            used.insert(tail_name);
            if branch.snapshots.iter().any(|snap| snap.seq > next) {
                return Err(StoreError::Corrupt("a snapshot past the end of its branch"));
            }
            audit.snapshots += branch.snapshots.len() as u64;
            roots.extend(branch.snapshots.iter().map(|snap| snap.root));
        }
        let chunks = prolly::reach(&self.dir, roots)?;
        audit.chunks = chunks.len() as u64;
        used.extend(chunks.iter().map(prolly::chunk_file));
        audit.cites_culled = cites.into_iter().collect();
        audit.loose_files = self.dir.list()?.into_iter().filter(|name| !used.contains(name)).collect();
        Ok(audit)
    }

    /// Removes every file the audit finds loose: segments no branch lists, chunks no snapshot reaches. Record a
    /// snapshot with [`Log::snapshot`] before sweeping, or its chunks are loose. Returns how many files went.
    pub fn sweep(&mut self) -> Res<usize> {
        self.usable()?;
        let loose = self.audit()?.loose_files;
        for name in &loose {
            let gone = self.dir.remove(name);
            self.guard(gone)?;
        }
        Ok(loose.len())
    }
}

#[cfg(test)]
mod tests {
    use super::CULLED;
    use crate::log::{Log, CANON};
    use crate::{fixture, prolly, Row};
    use annal_det::Hash;
    use std::collections::BTreeSet;

    fn old(row: &Row) -> bool {
        row.kind % 3 == 0
    }

    #[test]
    fn compaction_culls_only_the_unreferenced_and_changes_nothing_else() {
        let mut log = fixture::build(77, 3000, 250).unwrap();
        let before = log.rows().unwrap();
        assert_eq!(log.segments().len(), 12);
        log.branch("keep", 3000).unwrap();
        let done = log.compact(2, 9, old).unwrap();
        assert_eq!((log.segments().len(), done.rows), (6, 1750));
        let cited: BTreeSet<u64> = before.iter().flat_map(|row| row.causes.iter().copied()).collect();
        let after = log.rows().unwrap();
        assert_eq!(after.len(), before.len());
        let (mut culled, mut kept) = (0, 0);
        for (was, now) in before.iter().zip(&after) {
            let in_span = (500..2250).contains(&was.seq);
            if in_span && old(was) && !cited.contains(&was.seq) {
                assert_eq!((now.seq, now.kind, now.time, now.precision), (was.seq, CULLED, was.time, was.precision));
                assert!(now.roles.is_empty() && now.causes.is_empty() && now.payload.is_empty());
                culled += 1;
            } else {
                assert_eq!(now, was, "row {} is as it was", was.seq);
                kept += u64::from(in_span && old(was));
            }
        }
        assert_eq!((done.culled, done.kept_for_a_reference), (culled, kept));
        assert!(culled > 100 && kept > 0, "culled {culled}, kept for a reference {kept}");

        // The chain still holds: the log reopens, takes more rows, seals, and compacts again over a cold segment.
        let mut log = Log::open(log.into_dir()).unwrap();
        log.append(7, 9, 0, vec![(1, 2)], vec![2999], vec![1]).unwrap();
        log.seal().unwrap();
        log.compact(0, 4, |_| false).unwrap();
        let audit = log.audit().unwrap();
        assert_eq!((audit.branches, audit.cold, audit.culled), (2, 1, culled));
        assert!(audit.cites_culled.is_empty());
        let log = Log::open(log.into_dir()).unwrap();
        assert_eq!(log.rows().unwrap()[..3000], after[..]);
        // The branch made before compacting reads every row as it was written.
        assert_eq!(log.checkout("keep").unwrap().rows().unwrap(), before);
    }

    #[test]
    fn a_sweep_removes_only_what_nothing_needs() {
        let mut log = fixture::build(5, 1000, 100).unwrap();
        let entries = |n: u32| (0..n).map(|i| (i.to_be_bytes().to_vec(), vec![7; 9])).collect::<Vec<_>>();
        let kept = prolly::build(log.dir_mut(), entries(4000)).unwrap();
        prolly::build(log.dir_mut(), entries(3000)).unwrap();
        log.snapshot(kept).unwrap();
        assert!(!log.audit().unwrap().loose_files.is_empty(), "the unrecorded snapshot's chunks are loose");
        log.compact(0, 10, |_| false).unwrap();
        let rows = log.rows().unwrap();
        let audit = log.audit().unwrap();
        assert_eq!((audit.segments, audit.cold, audit.rows, audit.snapshots), (1, 1, 1000, 1));
        let loose_segments = audit.loose_files.iter().filter(|name| name.starts_with("seg-") && !crate::marks::is_marks(name)).count();
        assert_eq!(loose_segments, 10);
        assert_eq!(audit.loose_files.iter().filter(|name| crate::marks::is_marks(name)).count(), 10, "and their marks");
        let gone = log.sweep().unwrap();
        assert_eq!(gone, audit.loose_files.len());
        let mut log = Log::open(log.into_dir()).unwrap();
        assert_eq!(log.rows().unwrap(), rows);
        assert_eq!(prolly::entries(log.dir(), kept).unwrap(), entries(4000));
        assert_eq!((log.audit().unwrap().loose_files.len(), log.sweep().unwrap()), (0, 0));
        assert_eq!(log.current(), CANON);
    }

    #[test]
    fn no_event_may_claim_to_be_culled() {
        let mut log = fixture::build(1, 10, 0).unwrap();
        assert!(log.append(CULLED, 0, 0, vec![], vec![], vec![]).is_err());
        assert!(log.compact(0, 1, |_| true).is_err(), "nothing is sealed yet");
        assert_eq!(log.audit().unwrap().rows, 10);
        assert_ne!(log.head(), Hash::of(b"x"));
    }
}
