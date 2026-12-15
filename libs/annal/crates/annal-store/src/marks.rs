//! Row marks: a derived file beside each sealed segment saying, every [`EVERY`] rows, where each of the nine columns
//! stands and the running time. With it a reader starts beside the row it wants and reads only that stretch of the
//! file. The segment's own bytes are not changed (the waist, #3165): the marks are derived, like the index chunks.
//!
//! A marks file names the segment it was made from (the segment's id) and ends with the hash of its own bytes. One
//! that is missing, made for other bytes or damaged is ignored and the segment is read whole, so a reader is never
//! wrong for want of marks, only slower. [`Log::mark`] makes any that are missing again from the segments.
//!
//! ```text
//! "ANNALMK1"  segment id (32)  every  count  9 x (column start, column length)
//! per mark: 9 x (position - previous mark's position)  zigzag(time - previous mark's time)
//! hash of everything above (32)
//! ```

use crate::dir::{Dir, Res, StoreError};
use crate::log::{Log, SegRef};
use crate::row::Row;
use crate::segment::{self, Walk};
use annal_det::enc::{put_varint, unzigzag, zigzag, Reader};
use annal_det::Hash;

pub const MAGIC: &[u8; 8] = b"ANNALMK1";
/// Rows from one mark to the next: a reader steps over fewer than this many rows to reach any row.
pub const EVERY: u64 = 64;
/// Wanted rows this many windows apart or closer are read as one stretch of the file rather than two.
const JOIN: u64 = 2;
/// Runs of wanted rows fewer than this many bytes apart (summed over the columns) are read as one stretch: reading
/// the gap costs less than another read.
const GAP_BYTES: u64 = 32 << 10;

/// The marks file of a segment.
pub fn file(seg: &SegRef) -> String {
    format!("{}.marks", seg.file())
}

/// Whether a file name is a marks file: derived, so left out of anything that speaks for the record itself.
pub fn is_marks(name: &str) -> bool {
    name.starts_with("seg-") && name.ends_with(".marks")
}

/// Where a segment's columns lie, and where they stand at each mark.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Marks {
    pub every: u64,
    pub count: u64,
    /// Each column's (start in the segment's file, length).
    pub cols: [(u64, u64); 9],
    /// At mark `k` (row `k * every`): each column's position inside the column, and the time of the row before.
    pub at: Vec<([u64; 9], i64)>,
}

/// The marks file for a segment's bytes, every [`EVERY`] rows.
pub fn build(bytes: &[u8]) -> Res<Vec<u8>> {
    build_every(bytes, EVERY)
}

pub(crate) fn build_every(bytes: &[u8], every: u64) -> Res<Vec<u8>> {
    let every = every.max(1);
    let segment::Head { first, count, mut walk, cols, .. } = segment::begin(bytes)?;
    let mut out = Vec::with_capacity(64 + count / every as usize * 12);
    out.extend_from_slice(MAGIC);
    out.extend_from_slice(&Hash::of(bytes).0);
    put_varint(&mut out, every);
    put_varint(&mut out, count as u64);
    for (start, len) in cols {
        put_varint(&mut out, start);
        put_varint(&mut out, len);
    }
    let (mut last, mut last_time) = ([0u64; 9], 0i64);
    for i in 0..count as u64 {
        if i % every == 0 {
            let places = walk.places();
            for c in 0..9 {
                put_varint(&mut out, places[c] - last[c]);
            }
            put_varint(&mut out, zigzag(walk.last_time - last_time));
            (last, last_time) = (places, walk.last_time);
        }
        walk.row(first + i, false)?;
    }
    let tag = Hash::of(&out);
    out.extend_from_slice(&tag.0);
    Ok(out)
}

/// The marks in `bytes` if they are whole and were made for `seg`; `None` for anything else.
pub fn decode(bytes: &[u8], seg: &SegRef) -> Option<Marks> {
    let body = bytes.get(..bytes.len().checked_sub(32)?)?;
    if Hash::of(body).0[..] != bytes[body.len()..] {
        return None;
    }
    let mut r = Reader::new(body);
    if r.bytes(8).ok()? != MAGIC || r.bytes(32).ok()? != seg.id.0 {
        return None;
    }
    let (every, count) = (r.varint().ok()?, r.varint().ok()?);
    if every == 0 || count != seg.count || count == 0 || count > crate::limits::MAX_SEGMENT_ROWS as u64 {
        return None;
    }
    let mut cols = [(0u64, 0u64); 9];
    let mut end = 0u64;
    for col in &mut cols {
        *col = (r.varint().ok()?, r.varint().ok()?);
        if col.0 < end {
            return None;
        }
        end = col.0.checked_add(col.1)?;
    }
    let n = count.div_ceil(every) as usize;
    let mut at = Vec::with_capacity(n);
    let (mut places, mut time) = ([0u64; 9], 0i64);
    for _ in 0..n {
        for c in 0..9 {
            places[c] = places[c].checked_add(r.varint().ok()?)?;
            if places[c] > cols[c].1 {
                return None;
            }
        }
        time = time.checked_add(unzigzag(r.varint().ok()?))?;
        at.push((places, time));
    }
    r.finish().ok()?;
    Some(Marks { every, count, cols, at })
}

/// The rows at these places in `seg` (0 is its first row), which must ascend: through its marks, reading only the
/// stretches of the file the rows lie in, or the whole file when the marks will not do. `at` is the segment's place
/// on the branch, for the error when its file is gone.
pub fn pick<D: Dir>(dir: &D, at: usize, seg: &SegRef, places: &[u64]) -> Res<Vec<Row>> {
    let marks = dir.read(&file(seg))?.and_then(|bytes| decode(&bytes, seg));
    let Some(m) = marks else {
        let bytes = dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
        return segment::pick(&bytes, places);
    };
    if places.windows(2).any(|w| w[0] >= w[1]) || places.last().is_some_and(|&p| p >= m.count) {
        return Err(StoreError::Row("no such row in the segment, or places not ascending"));
    }
    let seq = |place: u64| seg.first_seq.checked_add(place).ok_or(StoreError::Corrupt("segment"));
    // Where column `c` stands at mark `k`, or its end past the last mark.
    let pos = |k: u64, c: usize| m.at.get(k as usize).map_or(m.cols[c].1, |mark| mark.0[c]);
    // Runs of wanted rows: (first and past-last place index, first and last window).
    let mut runs: Vec<(usize, usize, u64, u64)> = Vec::new();
    let mut i = 0;
    while i < places.len() {
        let lo = places[i] / m.every;
        let (mut hi, mut j) = (lo, i);
        while j < places.len() && places[j] / m.every <= hi + JOIN {
            hi = places[j] / m.every;
            j += 1;
        }
        runs.push((i, j, lo, hi));
        i = j;
    }
    // Runs whose gap is small are read as one stretch a column: (first run, past-last run).
    let mut reads: Vec<(usize, usize)> = Vec::new();
    for r in 0..runs.len() {
        let joined = r > 0 && (0..9).map(|c| pos(runs[r].2, c) - pos(runs[r - 1].3 + 1, c)).sum::<u64>() <= GAP_BYTES;
        match reads.last_mut() {
            Some(last) if joined => last.1 = r + 1,
            _ => reads.push((r, r + 1)),
        }
    }
    let ranges: Vec<(u64, usize)> = reads
        .iter()
        .flat_map(|&(a, b)| {
            let (lo, hi) = (runs[a].2, runs[b - 1].3);
            (0..9).map(move |c| (m.cols[c].0 + pos(lo, c), (pos(hi + 1, c) - pos(lo, c)) as usize))
        })
        .collect();
    let parts = dir.read_ranges(&seg.file(), &ranges)?.ok_or(StoreError::Chain { at })?;
    let mut rows = Vec::with_capacity(places.len());
    for (n, &(a, b)) in reads.iter().enumerate() {
        let base = runs[a].2;
        for &(i, j, lo, hi) in &runs[a..b] {
            let cols = std::array::from_fn(|c| {
                let from = (pos(lo, c) - pos(base, c)) as usize;
                &parts[n * 9 + c][from..(pos(hi + 1, c) - pos(base, c)) as usize]
            });
            let mut walk = Walk::new(cols, m.at[lo as usize].1);
            let mut row = lo * m.every;
            for &place in &places[i..j] {
                while row < place {
                    walk.row(seq(row)?, false)?;
                    row += 1;
                }
                rows.extend(walk.row(seq(row)?, true)?);
                row += 1;
            }
        }
    }
    Ok(rows)
}

impl<D: Dir> Log<D> {
    /// Writes the marks of every sealed segment, on every branch, whose marks are missing or will not do (a folder
    /// written before marks, or one whose marks were lost). Returns how many it wrote.
    pub fn mark(&mut self) -> Res<usize> {
        self.usable()?;
        let segs: Vec<SegRef> = self.manifest.branches.values().flat_map(|b| b.segments.iter().copied()).collect();
        let mut wrote = 0;
        for (at, seg) in segs.iter().enumerate() {
            let fine = self.dir.read(&file(seg))?.and_then(|bytes| decode(&bytes, seg)).is_some();
            if fine {
                continue;
            }
            let bytes = self.dir.read(&seg.file())?.ok_or(StoreError::Chain { at })?;
            if Hash::of(&bytes) != seg.id {
                return Err(StoreError::Chain { at });
            }
            let marks = build(&bytes)?;
            let done = self.dir.write_atomic(&file(seg), &marks);
            self.guard(done)?;
            wrote += 1;
        }
        Ok(wrote)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::{fixture, MemDir};

    fn log(seed: u64, n: u64, seal_every: u64) -> Log<MemDir> {
        fixture::build(seed, n, seal_every).unwrap()
    }

    /// Seeded picks through marks (at several spacings, and segments shorter than one window) equal the whole-file
    /// reader's.
    #[test]
    fn rows_through_marks_are_the_rows_read_whole() {
        for seed in 0..12u64 {
            let log = log(seed, 1_500 + seed * 97, 300 + seed * 41);
            for seg in log.segments() {
                let bytes = log.dir().files[&seg.file()].clone();
                let all = segment::open(&bytes).unwrap().rows;
                for every in [1, 3, 64, 1_000] {
                    let mut dir = MemDir::default();
                    dir.files.insert(seg.file(), bytes.clone());
                    dir.files.insert(file(seg), build_every(&bytes, every).unwrap());
                    assert!(decode(&dir.files[&file(seg)], seg).is_some());
                    for stride in [1u64, 2, 5, 63, 64, 65, 130, 999] {
                        let places: Vec<u64> = (seed % stride..seg.count).step_by(stride as usize).collect();
                        let want: Vec<Row> = places.iter().map(|&p| all[p as usize].clone()).collect();
                        assert_eq!(pick(&dir, 0, seg, &places).unwrap(), want, "seed {seed} every {every} stride {stride}");
                    }
                    assert!(pick(&dir, 0, seg, &[seg.count]).is_err());
                    assert!(pick(&dir, 0, seg, &[2, 1]).is_err());
                }
            }
        }
    }

    /// A marks file that is damaged, cut short, made for another segment or missing is ignored: the rows still come
    /// back right, read whole.
    #[test]
    fn marks_that_will_not_do_are_ignored() {
        let log = log(7, 2_000, 600);
        let (a, b) = (log.segments()[0], log.segments()[1]);
        let good = log.dir().files[&file(&a)].clone();
        let mut bad: Vec<Vec<u8>> = vec![vec![], good[..good.len() - 1].to_vec(), log.dir().files[&file(&b)].clone()];
        for i in [0, 9, 45, good.len() / 2, good.len() - 1] {
            let mut flipped = good.clone();
            flipped[i] ^= 0x10;
            bad.push(flipped);
        }
        let all = segment::open(&log.dir().files[&a.file()]).unwrap().rows;
        let places: Vec<u64> = (0..a.count).step_by(7).collect();
        let want: Vec<Row> = places.iter().map(|&p| all[p as usize].clone()).collect();
        for marks in bad.into_iter().map(Some).chain([None]) {
            assert!(marks.as_ref().is_none_or(|m| decode(m, &a).is_none()));
            let mut dir = MemDir::default();
            dir.files.insert(a.file(), log.dir().files[&a.file()].clone());
            if let Some(m) = marks {
                dir.files.insert(file(&a), m);
            }
            assert_eq!(pick(&dir, 0, &a, &places).unwrap(), want);
        }
    }

    /// Sealing writes the marks; `mark` remakes lost ones and leaves good ones; the audit counts them as used, so a
    /// sweep keeps them; the fixture's digest does not see them.
    #[test]
    fn marks_are_written_kept_and_remade() {
        let mut log = log(3, 3_000, 500);
        assert!(log.segments().iter().all(|s| decode(&log.dir().files[&file(s)], s).is_some()));
        let digest = fixture::digest(log.dir()).unwrap();
        let lost = file(&log.segments()[2]);
        log.dir_mut().files.remove(&lost);
        assert_eq!(fixture::digest(log.dir()).unwrap(), digest);
        assert_eq!(log.mark().unwrap(), 1);
        assert_eq!(log.mark().unwrap(), 0);
        assert!(log.audit().unwrap().loose_files.is_empty());
        assert_eq!(log.sweep().unwrap(), 0);
        assert!(log.dir().files.contains_key(&lost));
    }
}
