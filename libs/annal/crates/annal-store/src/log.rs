//! The log: sealed segments on a hash chain, then the tail. Opening it checks every segment against its id and the
//! chain, and recovers the tail. Appending never rewrites anything already written.

use crate::dir::{Dir, Res, StoreError};
use crate::row::Row;
use crate::segment;
use crate::tail::{self, tail_file};
use annal_det::{Hash, Map, Value};
use std::collections::BTreeMap;

pub const MANIFEST: &str = "MANIFEST";
const MANIFEST_TAG: &str = "annal-manifest-1";
/// The first branch: canon is a named branch like any other.
pub const CANON: &str = "canon";

/// One sealed segment, as the manifest lists it.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct SegRef {
    pub id: Hash,
    pub first_seq: u64,
    pub count: u64,
    /// For a compacted segment: the chain id of the last segment it stands for, so later segments still link.
    pub closes: Option<Hash>,
}

impl SegRef {
    pub fn file(&self) -> String {
        format!("seg-{:016x}-{}", self.first_seq, &self.id.hex()[..16])
    }

    /// What the next segment's `prev` must be.
    pub fn chain(&self) -> Hash {
        self.closes.unwrap_or(self.id)
    }

    pub(crate) fn end(&self) -> u64 {
        self.first_seq + self.count
    }
}

/// A recorded state: `root` is the state after every row below `seq`.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Snapshot {
    pub seq: u64,
    pub root: Hash,
}

/// One line of history: its sealed segments, oldest first, and the snapshots taken along it.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Branch {
    pub segments: Vec<SegRef>,
    pub snapshots: Vec<Snapshot>,
}

/// What the log is: its branches and the one in use. Replaced whole on every change, never edited.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Manifest {
    pub current: String,
    pub branches: BTreeMap<String, Branch>,
}

/// A branch name: 1 to 32 of `a-z`, `0-9` and `-`.
const TAIL_FULL: &str = "the tail is full: seal it";

pub fn valid_name(name: &str) -> bool {
    (1..=crate::limits::MAX_BRANCH_NAME).contains(&name.len()) && name.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit() || b == b'-')
}

impl Manifest {
    fn fresh() -> Manifest {
        Manifest { current: CANON.into(), branches: BTreeMap::from([(CANON.to_owned(), Branch::default())]) }
    }

    pub fn encode(&self) -> Vec<u8> {
        let int = |n: u64| Value::Int(n as i64);
        let branches = self.branches.iter().map(|(name, branch)| {
            let segments = branch.segments.iter().map(|s| {
                let mut fields = vec![Value::Bytes(s.id.0.to_vec()), int(s.first_seq), int(s.count)];
                fields.extend(s.closes.map(|c| Value::Bytes(c.0.to_vec())));
                Value::List(fields)
            });
            let snapshots = branch.snapshots.iter().map(|s| Value::List(vec![int(s.seq), Value::Bytes(s.root.0.to_vec())]));
            (Value::Text(name.clone()), Value::List(vec![Value::List(segments.collect()), Value::List(snapshots.collect())]))
        });
        let map = Map::new(branches.collect()).expect("branch names are distinct");
        Value::List(vec![Value::Text(MANIFEST_TAG.into()), Value::Text(self.current.clone()), Value::Map(map)]).encode()
    }

    pub fn decode(bytes: &[u8]) -> Res<Manifest> {
        let bad = || StoreError::Corrupt("manifest");
        let hash = |v: &Value| -> Res<Hash> {
            let Value::Bytes(b) = v else { return Err(bad()) };
            Ok(Hash(b.as_slice().try_into().map_err(|_| bad())?))
        };
        let num = |v: &Value| -> Res<u64> {
            let Value::Int(i) = v else { return Err(bad()) };
            u64::try_from(*i).map_err(|_| bad())
        };
        let Value::List(top) = Value::decode(bytes)? else { return Err(bad()) };
        let [Value::Text(tag), Value::Text(current), Value::Map(map)] = top.as_slice() else { return Err(bad()) };
        if tag != MANIFEST_TAG {
            return Err(bad());
        }
        let mut branches = BTreeMap::new();
        for (name, body) in map.entries() {
            let (Value::Text(name), Value::List(body)) = (name, body) else { return Err(bad()) };
            let [Value::List(segments), Value::List(snapshots)] = body.as_slice() else { return Err(bad()) };
            let mut branch = Branch::default();
            for entry in segments {
                let Value::List(f) = entry else { return Err(bad()) };
                let [id, first, count, rest @ ..] = f.as_slice() else { return Err(bad()) };
                let closes = match rest {
                    [] => None,
                    [closes] => Some(hash(closes)?),
                    _ => return Err(bad()),
                };
                branch.segments.push(SegRef { id: hash(id)?, first_seq: num(first)?, count: num(count)?, closes });
            }
            for entry in snapshots {
                let Value::List(f) = entry else { return Err(bad()) };
                let [seq, root] = f.as_slice() else { return Err(bad()) };
                branch.snapshots.push(Snapshot { seq: num(seq)?, root: hash(root)? });
            }
            if !valid_name(name) || branch.snapshots.windows(2).any(|w| w[0].seq >= w[1].seq) {
                return Err(bad());
            }
            branches.insert(name.clone(), branch);
        }
        if !branches.contains_key(current) {
            return Err(bad());
        }
        Ok(Manifest { current: current.clone(), branches })
    }
}

/// An event before it has a place in the log.
#[derive(Debug, Clone, PartialEq, Eq, Default)]
pub struct Draft {
    pub kind: u32,
    pub time: u32,
    pub precision: u8,
    pub roles: Vec<(u32, u64)>,
    pub causes: Vec<u64>,
    pub payload: Vec<u8>,
}

pub struct Log<D: Dir> {
    pub(crate) dir: D,
    pub(crate) manifest: Manifest,
    pub(crate) hot: Vec<Row>,
    /// The payload bytes of `hot`, against the tail's limit.
    pub(crate) hot_bytes: usize,
    next_seq: u64,
    /// Set when a write failed: what is on disk is no longer known, so the log refuses writes until reopened.
    poisoned: bool,
    /// Opened by `view`: it writes nothing, ever.
    view: bool,
}

/// What a view finds when it looks at the folder again.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Followed {
    /// The rows written since the last look, oldest first.
    More(Vec<Row>),
    /// The log is not the one that was being followed: it is on another branch, its history is shorter, or rows
    /// read before are no longer as they were (a re-roll, a compaction). The view now shows the log as it is, and
    /// whatever was built from the earlier rows should be built again.
    Changed,
}

impl<D: Dir> Log<D> {
    /// Opens the log in `dir` on the branch it was last using, or starts an empty one. Fails if a segment of that
    /// branch is missing, altered or out of chain.
    pub fn open(dir: D) -> Res<Log<D>> {
        let manifest = match dir.read(MANIFEST)? {
            Some(bytes) => Manifest::decode(&bytes)?,
            None => Manifest::fresh(),
        };
        Log::load(dir, manifest)
    }

    /// Checks the current branch's segments against the chain and reads its tail. Gives the rows not yet sealed,
    /// the number the next row takes, and the tail's bytes as they should be when they are not so already.
    /// Segments at the front that match `trusted`, checked before, are not read again.
    fn scan(dir: &D, manifest: &Manifest, trusted: &[SegRef]) -> Res<(Vec<Row>, u64, Option<Vec<u8>>)> {
        let segments = &manifest.branches[&manifest.current].segments;
        let known = trusted.iter().zip(segments).take_while(|(a, b)| a == b).count();
        let mut next_seq = 0u64;
        let mut head = Hash::ZERO;
        for (at, seg) in segments.iter().enumerate() {
            if at >= known {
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
            }
            next_seq = seg.end();
            head = seg.chain();
        }
        let stored = dir.read(&tail_file(&manifest.current))?.unwrap_or_default();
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
        let mend = (kept != stored || good != stored.len()).then_some(kept);
        let next_seq = next_seq + hot.len() as u64;
        Ok((hot, next_seq, mend))
    }

    fn load(mut dir: D, manifest: Manifest) -> Res<Log<D>> {
        let (hot, next_seq, mend) = Self::scan(&dir, &manifest, &[])?;
        if let Some(kept) = mend {
            dir.write_atomic(&tail_file(&manifest.current), &kept)?;
        }
        let hot_bytes = crate::limits::payload_bytes(&hot);
        Ok(Log { dir, manifest, hot, hot_bytes, next_seq, poisoned: false, view: false })
    }

    /// Opens the log in `dir` to read only, for a viewer beside the one writer. Nothing in the folder is written:
    /// a torn tail is read up to its last whole row and left as it is, since mending it is the writer's to do. The
    /// log refuses every write. `follow` looks again.
    pub fn view(dir: D) -> Res<Log<D>> {
        let manifest = match dir.read(MANIFEST)? {
            Some(bytes) => Manifest::decode(&bytes)?,
            None => Manifest::fresh(),
        };
        let (hot, next_seq, _) = Self::scan(&dir, &manifest, &[])?;
        let hot_bytes = crate::limits::payload_bytes(&hot);
        Ok(Log { dir, manifest, hot, hot_bytes, next_seq, poisoned: false, view: true })
    }

    /// For a view: reads the folder again and gives the rows written since the last look. Segments already checked
    /// are not read again, so a look costs what is new. A writer sealing between the view's reads can show it a
    /// folder that is briefly short or missing a file; the view looks again before believing that. On an error
    /// the view is as it was, and `follow` may be called again.
    pub fn follow(&mut self) -> Res<Followed> {
        const LOOKS: usize = 4;
        if !self.view {
            return Err(StoreError::Row("only a view follows; the writer knows what it wrote"));
        }
        let seen = self.next_seq;
        let mut found = None;
        let mut failed = None;
        for look in 0..LOOKS {
            let manifest = match self.dir.read(MANIFEST)? {
                Some(bytes) => Manifest::decode(&bytes)?,
                None => Manifest::fresh(),
            };
            let same_line = manifest.current == self.manifest.current;
            let trusted: &[SegRef] = if same_line { &self.branch_now().segments } else { &[] };
            match Self::scan(&self.dir, &manifest, trusted) {
                Ok((_, next_seq, _)) if same_line && next_seq < seen && look + 1 < LOOKS => continue,
                Ok((hot, next_seq, _)) => {
                    found = Some((manifest, hot, next_seq, same_line));
                    break;
                }
                Err(e) => failed = Some(e),
            }
        }
        let Some((manifest, hot, next_seq, same_line)) = found else {
            return Err(failed.unwrap_or(StoreError::Row("the folder kept changing under the view")));
        };
        let old_segments = self.branch_now().segments.clone();
        let kept = same_line && next_seq >= seen && manifest.branches[&manifest.current].segments.starts_with(&old_segments);
        let hot_bytes = crate::limits::payload_bytes(&hot);
        let before = (std::mem::replace(&mut self.manifest, manifest), std::mem::replace(&mut self.hot, hot), self.hot_bytes, self.next_seq);
        (self.hot_bytes, self.next_seq) = (hot_bytes, next_seq);
        if !kept {
            return Ok(Followed::Changed);
        }
        // The rows the view held unsealed must still be those rows, wherever they now lie.
        let old_hot = &before.1;
        let (mut again, mut more) = (Vec::new(), Vec::new());
        let read = self
            .rows_in(seen - old_hot.len() as u64, seen, |rows| again.extend_from_slice(rows))
            .and_then(|_| self.rows_in(seen, next_seq, |rows| more.extend_from_slice(rows)));
        match read {
            Ok(_) if &again == old_hot => Ok(Followed::More(more)),
            Ok(_) => Ok(Followed::Changed),
            Err(e) => {
                (self.manifest, self.hot, self.hot_bytes, self.next_seq) = before;
                Err(e)
            }
        }
    }

    fn branch_now(&self) -> &Branch {
        &self.manifest.branches[&self.manifest.current]
    }

    pub(crate) fn write_manifest(&mut self) -> Res<()> {
        let wrote = self.dir.write_atomic(MANIFEST, &self.manifest.encode());
        self.guard(wrote)
    }

    /// Appends one event and returns its sequence number. The row is in the tail before this returns.
    pub fn append(&mut self, kind: u32, time: u32, precision: u8, roles: Vec<(u32, u64)>, causes: Vec<u64>, payload: Vec<u8>) -> Res<u64> {
        self.usable()?;
        if kind == crate::retain::CULLED {
            return Err(StoreError::Row("a reserved kind"));
        }
        let row = Row { seq: self.next_seq, kind, time, precision, roles, causes, payload };
        row.check()?;
        crate::limits::fits_segment(self.hot.len() + 1, self.hot_bytes + row.payload.len(), TAIL_FULL)?;
        let wrote = self.dir.append(&tail_file(&self.manifest.current), &tail::frame(&row));
        self.guard(wrote)?;
        self.hot_bytes += row.payload.len();
        self.hot.push(row);
        self.next_seq += 1;
        Ok(self.next_seq - 1)
    }

    /// Appends several events with one write and one wait for the disk, and returns the first one's sequence
    /// number. A later draft may name an earlier one of the batch as a cause. Nothing is acknowledged unless all of
    /// it is written; after a crash the log may hold the batch's first rows without its last, so a batch that must
    /// stand or fall together ends with a row saying it is whole.
    pub fn append_batch(&mut self, drafts: Vec<Draft>) -> Res<u64> {
        self.usable()?;
        let first = self.next_seq;
        let mut rows = Vec::with_capacity(drafts.len());
        for (i, d) in drafts.into_iter().enumerate() {
            if d.kind == crate::retain::CULLED {
                return Err(StoreError::Row("a reserved kind"));
            }
            let row = Row { seq: first + i as u64, kind: d.kind, time: d.time, precision: d.precision, roles: d.roles, causes: d.causes, payload: d.payload };
            row.check()?;
            rows.push(row);
        }
        if rows.is_empty() {
            return Ok(first);
        }
        let bytes = crate::limits::payload_bytes(&rows);
        crate::limits::fits_segment(self.hot.len() + rows.len(), self.hot_bytes + bytes, TAIL_FULL)?;
        let frames: Vec<u8> = rows.iter().flat_map(tail::frame).collect();
        let wrote = self.dir.append(&tail_file(&self.manifest.current), &frames);
        self.guard(wrote)?;
        self.next_seq += rows.len() as u64;
        self.hot_bytes += bytes;
        self.hot.extend(rows);
        Ok(first)
    }

    /// Seals the tail's rows into a segment. The segment is written first, then the manifest, then the tail is
    /// cleared: a crash between any two leaves a log that opens to the same rows.
    pub fn seal(&mut self) -> Res<Option<Hash>> {
        self.usable()?;
        if self.hot.is_empty() {
            return Ok(None);
        }
        if self.segments().len() >= crate::limits::MAX_SEGMENTS {
            return Err(StoreError::Limit("the branch has its most segments: compact some"));
        }
        let bytes = segment::seal(self.head(), &self.hot)?;
        let seg = SegRef { id: Hash::of(&bytes), first_seq: self.hot[0].seq, count: self.hot.len() as u64, closes: None };
        let wrote = self.dir.write_atomic(&seg.file(), &bytes);
        self.guard(wrote)?;
        let wrote = self.dir.write_atomic(&crate::marks::file(&seg), &crate::marks::build(&bytes)?);
        self.guard(wrote)?;
        let current = self.manifest.current.clone();
        self.manifest.branches.get_mut(&current).expect("the current branch exists").segments.push(seg);
        self.write_manifest()?;
        let wrote = self.dir.write_atomic(&tail_file(&current), &[]);
        self.guard(wrote)?;
        self.hot.clear();
        self.hot_bytes = 0;
        Ok(Some(seg.id))
    }

    pub(crate) fn usable(&self) -> Res<()> {
        if self.view {
            return Err(StoreError::Row("a view writes nothing"));
        }
        if self.poisoned { Err(StoreError::Io("a write failed; reopen the log".into())) } else { Ok(()) }
    }

    pub(crate) fn guard(&mut self, wrote: Res<()>) -> Res<()> {
        self.poisoned |= wrote.is_err();
        wrote
    }

    /// The id of the last sealed segment: it vouches for every sealed row.
    pub fn head(&self) -> Hash {
        self.branch_now().segments.last().map_or(Hash::ZERO, SegRef::chain)
    }

    pub fn next_seq(&self) -> u64 {
        self.next_seq
    }

    /// The current branch's sealed segments.
    pub fn segments(&self) -> &[SegRef] {
        &self.branch_now().segments
    }

    /// The current branch's snapshots, oldest first.
    pub fn snapshots(&self) -> &[Snapshot] {
        &self.branch_now().snapshots
    }

    pub fn current(&self) -> &str {
        &self.manifest.current
    }

    pub fn branches(&self) -> impl Iterator<Item = &str> {
        self.manifest.branches.keys().map(String::as_str)
    }

    /// The folder, for the snapshot store's chunks (`prolly`), which live beside the segments.
    pub fn dir_mut(&mut self) -> &mut D {
        &mut self.dir
    }

    /// Records `root` as the state after every row so far. A second snapshot at the same point replaces the first.
    pub fn snapshot(&mut self, root: Hash) -> Res<()> {
        self.usable()?;
        let snap = Snapshot { seq: self.next_seq, root };
        let current = self.manifest.current.clone();
        let snapshots = &mut self.manifest.branches.get_mut(&current).expect("the current branch exists").snapshots;
        if snapshots.last().is_some_and(|last| last.seq == snap.seq) {
            snapshots.pop();
        }
        if snapshots.len() >= crate::limits::MAX_SNAPSHOTS {
            return Err(StoreError::Limit("the branch has its most snapshots"));
        }
        snapshots.push(snap);
        self.write_manifest()
    }

    /// Starts branch `name` holding this branch's rows below `at_seq`, with the snapshots taken up to there. Whole
    /// segments are shared, not copied; the rows of a segment the cut falls inside go to the new branch's tail.
    /// Nothing on this branch changes.
    pub fn branch(&mut self, name: &str, at_seq: u64) -> Res<()> {
        self.usable()?;
        if !valid_name(name) || self.manifest.branches.contains_key(name) || at_seq > self.next_seq {
            return Err(StoreError::Row("not a new branch name, or a point past the end"));
        }
        if self.manifest.branches.len() >= crate::limits::MAX_BRANCHES {
            return Err(StoreError::Limit("the log has its most branches"));
        }
        let from = self.branch_now();
        let shared: Vec<SegRef> = from.segments.iter().copied().take_while(|s| s.end() <= at_seq).collect();
        let mut carried: Vec<Row> = Vec::new();
        if let Some(seg) = from.segments.get(shared.len()) {
            let bytes = self.dir.read(&seg.file())?.ok_or(StoreError::Chain { at: shared.len() })?;
            carried.extend(segment::open(&bytes)?.rows);
        }
        carried.extend(self.hot.iter().cloned());
        carried.retain(|r| r.seq < at_seq);
        let snapshots = from.snapshots.iter().copied().filter(|s| s.seq <= at_seq).collect();
        let frames: Vec<u8> = carried.iter().flat_map(tail::frame).collect();
        let wrote = self.dir.write_atomic(&tail_file(name), &frames);
        self.guard(wrote)?;
        self.manifest.branches.insert(name.to_owned(), Branch { segments: shared, snapshots });
        self.write_manifest()
    }

    /// Reopens the log on branch `name`. A re-roll is a branch at an earlier point and a checkout of it.
    pub fn checkout(mut self, name: &str) -> Res<Log<D>> {
        self.usable()?;
        if !self.manifest.branches.contains_key(name) {
            return Err(StoreError::Row("no such branch"));
        }
        self.manifest.current = name.to_owned();
        self.write_manifest()?;
        Log::load(self.dir, self.manifest)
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
        for (at, seg) in self.segments().iter().enumerate() {
            let bytes = self.dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
            out.extend(segment::open(&bytes)?.rows);
        }
        out.extend(self.hot.iter().cloned());
        Ok(out)
    }

    /// The rows with these sequence numbers, which must ascend: each segment they fall in is read once, however
    /// many of its rows are wanted.
    pub fn rows_at(&self, seqs: &[u64]) -> Res<Vec<Row>> {
        const ORDER: StoreError = StoreError::Row("sequence numbers not ascending, or past the end");
        if seqs.windows(2).any(|pair| pair[0] >= pair[1]) {
            return Err(ORDER);
        }
        let mut out = Vec::with_capacity(seqs.len());
        let mut next = 0;
        for (at, seg) in self.segments().iter().enumerate() {
            if next == seqs.len() {
                break;
            }
            if seqs[next] >= seg.end() {
                continue;
            }
            let mut places = Vec::new();
            while next < seqs.len() && seqs[next] < seg.end() {
                places.push(seqs[next].checked_sub(seg.first_seq).ok_or(ORDER)?);
                next += 1;
            }
            out.extend(crate::marks::pick(&self.dir, at, seg, &places)?);
        }
        let first_hot = self.hot.first().map_or(self.next_seq, |row| row.seq);
        for &seq in &seqs[next..] {
            out.push(seq.checked_sub(first_hot).and_then(|offset| self.hot.get(offset as usize)).ok_or(ORDER)?.clone());
        }
        Ok(out)
    }

    /// State is a fold of the log: the same rows through the same step give the same state.
    /// Rows `from..to` of the current branch, handed to `each` a run at a time in order: one run per sealed
    /// segment the range touches, then the tail. Segments outside the range are not read. Returns the row count.
    pub fn rows_in(&self, from: u64, to: u64, mut each: impl FnMut(&[Row])) -> Res<u64> {
        let to = to.min(self.next_seq);
        if from >= to {
            return Ok(0);
        }
        for (at, seg) in self.segments().iter().enumerate() {
            if seg.end() <= from || seg.first_seq >= to {
                continue;
            }
            let bytes = self.dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
            let rows = segment::open(&bytes)?.rows;
            each(&rows[from.saturating_sub(seg.first_seq) as usize..(to.min(seg.end()) - seg.first_seq) as usize]);
        }
        if let Some(first) = self.hot.first() {
            let (lo, hi) = (from.saturating_sub(first.seq) as usize, to.saturating_sub(first.seq) as usize);
            if lo < hi {
                each(&self.hot[lo..hi]);
            }
        }
        Ok(to - from)
    }

    pub fn fold<S>(&self, init: S, mut step: impl FnMut(S, &Row) -> S) -> Res<S> {
        Ok(self.rows()?.iter().fold(init, |s, row| step(s, row)))
    }
}
