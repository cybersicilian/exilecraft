//! A seeded fixture: the same seed writes the same files, byte for byte, on every build. U0's check runs it
//! natively and as WebAssembly inside the JVM and compares the digests.

use crate::dir::{Dir, MemDir, Res};
use crate::log::Log;
use annal_det::merge::merge_sorted;
use annal_det::{Fix, Hash, Hasher, Map, Stream, Value};
use std::collections::BTreeSet;

const PRECISIONS: [u8; 6] = [0, 0, 0, 3, 7, crate::row::UNCLOCKED];
const LETTERS: [char; 8] = ['a', 'e', 'k', 'r', 't', 'ó', 'ş', '石'];

fn payload(s: &Stream) -> Vec<u8> {
    let name: String = (0..1 + s.below(40, 11)).map(|i| LETTERS[s.below(41 + i, 8) as usize]).collect();
    let mut pairs = vec![
        (Value::Text("n".into()), Value::Text(name)),
        (Value::Text("q".into()), Value::Int((s.at(60) >> 40) as i64 - (1 << 23))),
        (Value::Text("f".into()), Value::Fix(Fix::from_raw((s.at(61) >> 20) as i64))),
    ];
    if s.below(62, 3) == 0 {
        let items = (0..s.below(63, 5)).map(|i| Value::Int(s.below(64 + i, 1000) as i64)).collect();
        pairs.push((Value::Text("l".into()), Value::List(items)));
    }
    if s.below(70, 4) == 0 {
        pairs.push((Value::Int(s.below(71, 9) as i64), Value::Bool(s.below(72, 2) == 1)));
    }
    Value::Map(Map::new(pairs).expect("distinct keys")).encode()
}

/// Writes `n` seeded events into a log in memory, sealing every `seal_every` (0 never seals).
pub fn build(seed: u64, n: u64, seal_every: u64) -> Res<Log<MemDir>> {
    let mut log = Log::open(MemDir::default())?;
    let mut time = 0u32;
    for i in 0..n {
        let s = Stream::new(seed, i);
        time += s.below(1, 5) as u32;
        let roles: BTreeSet<(u32, u64)> = (0..s.below(3, 4)).map(|j| (s.below(10 + 2 * j, 8) as u32, s.below(11 + 2 * j, 5000))).collect();
        let causes: BTreeSet<u64> = (0..s.below(4, 3).min(i)).map(|j| i - 1 - s.below(20 + j, i.min(100))).collect();
        let precision = PRECISIONS[s.below(2, 6) as usize];
        log.append(s.below(0, 64) as u32, time, precision, roles.into_iter().collect(), causes.into_iter().collect(), payload(&s))?;
        if seal_every != 0 && (i + 1) % seal_every == 0 {
            log.seal()?;
        }
    }
    Ok(log)
}

/// One hash over every file of a folder: name and bytes, in name order. Derived marks files are left out: they
/// are not the record, and a folder without them holds the same history.
pub fn digest<D: Dir>(dir: &D) -> Res<Hash> {
    let mut h = Hasher::new();
    for name in dir.list()?.into_iter().filter(|name| !crate::marks::is_marks(name)) {
        let bytes = dir.read(&name)?.unwrap_or_default();
        h.update(&(name.len() as u64).to_le_bytes()).update(name.as_bytes());
        h.update(&(bytes.len() as u64).to_le_bytes()).update(&bytes);
    }
    Ok(h.finish())
}

/// The digest of the fixture's files.
pub fn run(seed: u64, n: u64, seal_every: u64) -> Res<Hash> {
    digest(build(seed, n, seal_every)?.dir())
}

/// The merge half of the benchmark: `lanes` sorted lanes of `per_lane` proposals merged into one order, folded to
/// a checksum.
pub fn merge_checksum(seed: u64, lanes: u32, per_lane: u32) -> u64 {
    let lanes = u64::from(lanes.max(1));
    let feeds: Vec<Vec<(u64, u64)>> = (0..lanes)
        .map(|lane| {
            let s = Stream::new(seed, lane);
            let mut step = 0u64;
            (0..u64::from(per_lane))
                .map(|j| {
                    step += 1 + s.below(j, 16);
                    (step * lanes + lane, s.at(j))
                })
                .collect()
        })
        .collect();
    merge_sorted(feeds).iter().fold(0u64, |acc, &(key, item)| acc.rotate_left(5) ^ key.wrapping_mul(0x9E37_79B9_7F4A_7C15) ^ item)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::dir::StoreError;
    use crate::log::MANIFEST;
    use crate::tail::TAIL;
    use crate::{segment, Row};

    #[test]
    fn same_seed_same_bytes() {
        let a = build(2026, 10_000, 512).unwrap();
        let b = build(2026, 10_000, 512).unwrap();
        assert_eq!(a.dir(), b.dir());
        assert_ne!(digest(a.dir()).unwrap(), run(2027, 10_000, 512).unwrap());
        assert_eq!(a.next_seq(), 10_000);
        assert_eq!(a.segments().len(), 19);
        // The digest U0 compared natively and as WebAssembly inside the JVM. It moves only when the byte format or
        // the fixture changes: allowed before the waist freezes at the end of U1, never after.
        assert_eq!(digest(a.dir()).unwrap().hex(), "bc36b20763403019f4d56e466178a134e975772d9894731c3c46371a2914ee34");
        let sealed: usize = a.segments().iter().map(|s| a.dir().files[&s.file()].len()).sum();
        println!("sealed bytes per row: {:.2}", sealed as f64 / (19.0 * 512.0));
        assert_eq!(merge_checksum(1, 8, 1000), merge_checksum(1, 8, 1000));
    }

    #[test]
    fn reopening_gives_the_same_rows_and_state() {
        let log = build(7, 3000, 700).unwrap();
        let rows = log.rows().unwrap();
        assert_eq!(rows.len(), 3000);
        assert!(rows.iter().enumerate().all(|(i, r)| r.seq == i as u64 && r.check().is_ok()));
        let sum = |l: &Log<MemDir>| l.fold(0u64, |s, r| s.wrapping_mul(31).wrapping_add(u64::from(r.kind) + r.payload.len() as u64)).unwrap();
        let again = Log::open(log.dir().clone()).unwrap();
        assert_eq!(again.rows().unwrap(), rows);
        assert_eq!(again.head(), log.head());
        assert_eq!(sum(&again), sum(&log));
        // Sealing where the tail ends does not change what the log holds.
        let mut sealed = Log::open(log.dir().clone()).unwrap();
        sealed.seal().unwrap();
        assert_eq!(sealed.rows().unwrap(), rows);
        assert_eq!(sealed.dir().files[TAIL], Vec::<u8>::new());
    }

    #[test]
    fn segments_have_one_byte_form() {
        let log = build(3, 2000, 250).unwrap();
        for seg in log.segments() {
            let bytes = &log.dir().files[&seg.file()];
            let parsed = segment::open(bytes).unwrap();
            assert_eq!(&segment::seal(parsed.prev, &parsed.rows).unwrap(), bytes);
        }
        let mut row_bytes = Vec::new();
        let rows = log.rows().unwrap();
        rows[1999].write(&mut row_bytes);
        let mut r = annal_det::Reader::new(&row_bytes);
        assert_eq!(Row::read(&mut r).unwrap(), rows[1999]);
        assert!(r.finish().is_ok());
    }

    #[test]
    fn a_torn_tail_keeps_every_whole_row() {
        let log = build(11, 1000, 300).unwrap();
        let whole = log.rows().unwrap();
        let tail_len = log.dir().files[TAIL].len();
        for cut in [1usize, 2, 7, tail_len / 2, tail_len - 1] {
            let mut dir = log.dir().clone();
            dir.files.get_mut(TAIL).unwrap().truncate(tail_len - cut);
            let recovered = Log::open(dir).unwrap();
            let rows = recovered.rows().unwrap();
            assert!(rows.len() >= 900 && rows.len() < 1000, "{}", rows.len());
            assert_eq!(rows[..], whole[..rows.len()]);
            // The torn frame is gone from the file, so the next append lands on a clean tail.
            let mut recovered = recovered;
            let seq = recovered.append(1, 0, 0, vec![], vec![], vec![]).unwrap();
            assert_eq!(seq, rows.len() as u64);
            assert_eq!(Log::open(recovered.into_dir()).unwrap().next_seq(), seq + 1);
        }
        // A flipped bit in a tail frame stops recovery there.
        let mut dir = log.dir().clone();
        dir.files.get_mut(TAIL).unwrap()[tail_len / 2] ^= 1;
        assert!(Log::open(dir).unwrap().next_seq() < 1000);
    }

    #[test]
    fn a_crash_between_manifest_and_tail_loses_nothing() {
        let before = build(5, 900, 0).unwrap();
        let stale_tail = before.dir().files[TAIL].clone();
        let mut log = Log::open(before.into_dir()).unwrap();
        log.seal().unwrap();
        let mut dir = log.into_dir();
        dir.files.insert(TAIL.into(), stale_tail);
        let reopened = Log::open(dir).unwrap();
        assert_eq!(reopened.next_seq(), 900);
        assert_eq!(reopened.rows().unwrap().len(), 900);
        assert!(reopened.dir().files[TAIL].is_empty());
    }

    #[test]
    fn an_altered_history_does_not_open() {
        let log = build(13, 2000, 400).unwrap();
        let victim = log.segments()[2].file();
        let mut dir = log.dir().clone();
        let n = dir.files[&victim].len();
        dir.files.get_mut(&victim).unwrap()[n - 3] ^= 0x40;
        assert!(Log::open(dir).is_err());
        let mut dir = log.dir().clone();
        dir.files.remove(&victim);
        assert_eq!(Log::open(dir).err(), Some(StoreError::Chain { at: 2 }));
        let mut dir = log.dir().clone();
        dir.files.insert(MANIFEST.into(), vec![9, 9]);
        assert!(Log::open(dir).is_err());
        // Rows that break the row's rules never enter.
        let mut log = Log::open(MemDir::default()).unwrap();
        assert!(log.append(0, 0, 0, vec![], vec![0], vec![]).is_err());
        assert!(log.append(0, 0, 0, vec![(2, 1), (1, 1)], vec![], vec![]).is_err());
        assert_eq!(log.append(0, 0, 0, vec![(1, 1), (2, 1)], vec![], vec![]), Ok(0));
        assert_eq!(log.append(0, 0, 0, vec![], vec![0], vec![]), Ok(1));
        assert!(log.append(0, 0, 0, vec![], vec![1, 1], vec![]).is_err());
    }

    #[cfg(not(target_arch = "wasm32"))]
    #[test]
    fn a_folder_on_disk_holds_the_same_bytes() {
        let root = std::env::temp_dir().join(format!("annal-store-test-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let mem = build(21, 1200, 500).unwrap();
        let mut disk = Log::open(crate::dir::FsDir::open(&root).unwrap()).unwrap();
        for row in mem.rows().unwrap() {
            disk.append(row.kind, row.time, row.precision, row.roles, row.causes, row.payload).unwrap();
            if disk.next_seq() % 500 == 0 {
                disk.seal().unwrap();
            }
        }
        assert_eq!(digest(disk.dir()).unwrap(), digest(mem.dir()).unwrap());
        let reopened = Log::open(crate::dir::FsDir::open(&root).unwrap()).unwrap();
        assert_eq!(reopened.rows().unwrap(), mem.rows().unwrap());
        std::fs::remove_dir_all(&root).unwrap();
    }
}
