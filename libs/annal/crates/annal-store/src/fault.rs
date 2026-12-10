//! A disk that crashes on cue, for seeded crash tests. At write number `crash_at` the power goes: an append lands
//! only a seeded prefix of its bytes, an atomic replace either lands whole or not at all, and every call after
//! that fails. What is left on `disk` is what a restart would find.

use crate::dir::{Dir, MemDir, Res, StoreError};
use annal_det::Stream;
use std::cell::RefCell;
use std::rc::Rc;

pub struct FaultDir {
    disk: Rc<RefCell<MemDir>>,
    writes: u64,
    crash_at: u64,
    dice: Stream,
    crashed: bool,
}

impl FaultDir {
    /// `crash_at` counts writes from 1; 0 never crashes.
    pub fn new(disk: MemDir, crash_at: u64, seed: u64) -> FaultDir {
        FaultDir { disk: Rc::new(RefCell::new(disk)), writes: 0, crash_at, dice: Stream::new(seed, 0xFA17), crashed: false }
    }

    pub fn crashed(&self) -> bool {
        self.crashed
    }

    /// What survived.
    pub fn into_disk(self) -> MemDir {
        self.disk.borrow().clone()
    }

    /// The disk itself, for a test to look at after whatever held this `FaultDir` is gone.
    pub fn disk(&self) -> Rc<RefCell<MemDir>> {
        Rc::clone(&self.disk)
    }

    fn down() -> StoreError {
        StoreError::Io("crashed".into())
    }

    /// Counts a write; true when this is the one the crash falls on.
    fn strikes(&mut self) -> Res<bool> {
        if self.crashed {
            return Err(Self::down());
        }
        self.writes += 1;
        self.crashed = self.writes == self.crash_at;
        Ok(self.crashed)
    }
}

impl Dir for FaultDir {
    fn read(&self, name: &str) -> Res<Option<Vec<u8>>> {
        if self.crashed { Err(Self::down()) } else { self.disk.borrow().read(name) }
    }

    fn write_atomic(&mut self, name: &str, bytes: &[u8]) -> Res<()> {
        if self.strikes()? {
            if self.dice.below(self.writes, 2) == 0 {
                self.disk.borrow_mut().write_atomic(name, bytes)?;
            }
            return Err(Self::down());
        }
        self.disk.borrow_mut().write_atomic(name, bytes)
    }

    fn append(&mut self, name: &str, bytes: &[u8]) -> Res<()> {
        if self.strikes()? {
            let landed = self.dice.below(self.writes, bytes.len() as u64 + 1) as usize;
            self.disk.borrow_mut().append(name, &bytes[..landed])?;
            return Err(Self::down());
        }
        self.disk.borrow_mut().append(name, bytes)
    }

    fn list(&self) -> Res<Vec<String>> {
        if self.crashed { Err(Self::down()) } else { self.disk.borrow().list() }
    }

    fn remove(&mut self, name: &str) -> Res<()> {
        if self.strikes()? {
            return Err(Self::down());
        }
        self.disk.borrow_mut().remove(name)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::log::Log;

    fn payload(i: u64, s: &Stream) -> Vec<u8> {
        vec![i as u8; s.below(100 + i, 20) as usize]
    }

    /// U1's check: 10,000 seeded crashes, each at a different write of a different workload. After every one the
    /// log opens, holds every row it acknowledged and nothing it was not given, and goes on working.
    #[test]
    fn ten_thousand_crashes_lose_no_acknowledged_row() {
        for case in 0..10_000u64 {
            let s = Stream::new(0xC4A5, case);
            let n = 5 + s.below(0, 40);
            let seal_every = 1 + s.below(1, 9);
            let crash_at = 1 + s.below(2, n + 3 * (n / seal_every) + 2);
            let mut log = Log::open(FaultDir::new(MemDir::default(), crash_at, case)).unwrap();
            let mut acked = 0u64;
            for i in 0..n {
                let causes = if i > 0 { vec![i - 1] } else { vec![] };
                if log.append(i as u32, i as u32, 0, vec![(1, i)], causes, payload(i, &s)).is_err() {
                    break;
                }
                acked += 1;
                if (i + 1) % seal_every == 0 && log.seal().is_err() {
                    break;
                }
            }
            let mut reopened = Log::open(log.into_dir().into_disk()).unwrap_or_else(|e| panic!("case {case}: {e:?}"));
            let rows = reopened.rows().unwrap();
            let kept = rows.len() as u64;
            assert!(kept >= acked && kept <= acked + 1, "case {case}: kept {kept}, acknowledged {acked}");
            for (i, row) in rows.iter().enumerate() {
                let i = i as u64;
                assert!(row.seq == i && row.kind == i as u32 && row.payload == payload(i, &s), "case {case}: row {i}");
            }
            assert_eq!(reopened.append(9, 9, 0, vec![], vec![], vec![]), Ok(kept), "case {case}");
            reopened.seal().unwrap();
            let again = Log::open(reopened.into_dir()).unwrap();
            assert_eq!((again.next_seq(), again.rows().unwrap().len() as u64), (kept + 1, kept + 1), "case {case}");
        }
    }

    /// The same across branches: appends, seals, snapshots, and branch-and-checkout, crashed at a seeded write.
    /// Whichever branch the restart finds in use holds exactly what it acknowledged (and at most the one row the
    /// crash tore), and every other branch still opens to its own rows.
    #[test]
    fn crashes_across_branches_keep_every_line_whole() {
        use annal_det::Hash;
        use std::collections::BTreeMap;
        for case in 0..3000u64 {
            let s = Stream::new(0xB4A2_C4, case);
            let fault = FaultDir::new(MemDir::default(), 1 + s.below(0, 120), case);
            let disk = fault.disk();
            let mut log = Some(Log::open(fault).unwrap());
            let mut lines: BTreeMap<String, Vec<u32>> = BTreeMap::from([("canon".to_owned(), vec![])]);
            let mut current = String::from("canon");
            let mut torn: Option<u32> = None;
            let mut kind = 0u32;
            for op in 0..80u64 {
                let l = log.as_mut().unwrap();
                match s.below(10 + op, 20) {
                    0..=13 => {
                        kind += 1;
                        if l.append(kind, 0, 0, vec![], vec![], vec![]).is_err() {
                            torn = Some(kind);
                            break;
                        }
                        lines.get_mut(&current).unwrap().push(kind);
                    }
                    14..=16 => {
                        if l.seal().is_err() {
                            break;
                        }
                    }
                    17 => {
                        if l.snapshot(Hash::of(&op.to_le_bytes())).is_err() {
                            break;
                        }
                    }
                    _ => {
                        let name = format!("b{op}");
                        let at = s.below(1000 + op, l.next_seq() + 1);
                        if l.branch(&name, at).is_err() {
                            break;
                        }
                        let rows = lines[&current][..at as usize].to_vec();
                        lines.insert(name.clone(), rows);
                        match log.take().unwrap().checkout(&name) {
                            Ok(on) => log = Some(on),
                            Err(_) => break,
                        }
                        current = name;
                    }
                }
            }
            drop(log);
            let kinds = |l: &Log<MemDir>| -> Vec<u32> { l.rows().unwrap().iter().map(|r| r.kind).collect() };
            let mut reopened = Log::open(disk.borrow().clone()).unwrap_or_else(|e| panic!("case {case}: {e:?}"));
            let (got, want) = (kinds(&reopened), &lines[reopened.current()]);
            let with_torn = torn.is_some_and(|k| got.len() == want.len() + 1 && got[..want.len()] == want[..] && got[want.len()] == k);
            assert!(got == *want || with_torn, "case {case}: {} holds {got:?}, acknowledged {want:?}", reopened.current());
            let found = reopened.current().to_owned();
            for (name, want) in lines.iter().filter(|(name, _)| **name != found) {
                reopened = reopened.checkout(name).unwrap_or_else(|e| panic!("case {case}: branch {name}: {e:?}"));
                assert_eq!(&kinds(&reopened), want, "case {case}: branch {name}");
            }
        }
    }

    /// Batches under crashes: what is acknowledged survives whole, and of the batch the crash caught, only its
    /// first rows can remain, in order.
    #[test]
    fn a_crashed_batch_leaves_at_most_its_first_rows() {
        use crate::log::Draft;
        for case in 0..3000u64 {
            let s = Stream::new(0xBA7C4, case);
            let mut log = Log::open(FaultDir::new(MemDir::default(), 1 + s.below(0, 40), case)).unwrap();
            let disk = log.dir().disk();
            let (mut acked, mut caught): (Vec<u32>, Vec<u32>) = (vec![], vec![]);
            for op in 0..60u64 {
                if s.below(100 + op, 5) == 0 {
                    if log.seal().is_err() {
                        break;
                    }
                    continue;
                }
                let batch: Vec<u32> = (0..1 + s.below(200 + op, 20)).map(|i| (op * 100 + i) as u32).collect();
                let drafts = batch.iter().map(|&kind| Draft { kind, ..Draft::default() }).collect();
                if log.append_batch(drafts).is_err() {
                    caught = batch;
                    break;
                }
                acked.extend(batch);
            }
            drop(log);
            let got: Vec<u32> = Log::open(disk.borrow().clone()).unwrap().rows().unwrap().iter().map(|r| r.kind).collect();
            let all: Vec<u32> = acked.iter().chain(&caught).copied().collect();
            assert!(got.len() >= acked.len() && got[..] == all[..got.len()], "case {case}: holds {} rows, acknowledged {}", got.len(), acked.len());
        }
    }

    #[test]
    fn a_failed_write_poisons_the_log() {
        let mut log = Log::open(FaultDir::new(MemDir::default(), 2, 1)).unwrap();
        assert_eq!(log.append(0, 0, 0, vec![], vec![], vec![]), Ok(0));
        assert!(log.append(0, 0, 0, vec![], vec![], vec![]).is_err());
        assert!(log.append(0, 0, 0, vec![], vec![], vec![]).is_err());
        assert!(log.seal().is_err());
        assert!(log.into_dir().crashed());
    }
}
