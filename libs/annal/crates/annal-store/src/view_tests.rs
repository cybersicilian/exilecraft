//! The read-only view: a second reader on a folder one writer is writing, which follows it and writes nothing.

use crate::dir::{Dir, FsDir};
use crate::log::{Followed, Log};
use crate::Row;
use std::collections::BTreeMap;
use std::path::Path;

fn folder(name: &str) -> std::path::PathBuf {
    let at = std::env::temp_dir().join(format!("annal-view-{name}-{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&at);
    at
}

fn put(log: &mut Log<FsDir>, n: u64) {
    for _ in 0..n {
        let seq = log.next_seq();
        log.append(1 + (seq % 3) as u32, seq as u32, 0, vec![(1, seq % 5)], vec![], seq.to_be_bytes().to_vec()).unwrap();
    }
}

fn files(at: &Path) -> BTreeMap<String, Vec<u8>> {
    let dir = FsDir::open(at).unwrap();
    dir.list().unwrap().into_iter().map(|name| (name.clone(), dir.read(&name).unwrap().unwrap())).collect()
}

fn span(log: &Log<FsDir>, from: u64, to: u64) -> Vec<Row> {
    log.rows().unwrap()[from as usize..to as usize].to_vec()
}

#[test]
fn a_view_follows_the_writer_and_writes_nothing() {
    let at = folder("follow");
    let mut log = Log::open(FsDir::open(&at).unwrap()).unwrap();
    put(&mut log, 5);
    let mut view = Log::view(FsDir::open(&at).unwrap()).unwrap();
    assert_eq!(view.rows().unwrap(), log.rows().unwrap());
    assert!(view.append(1, 0, 0, vec![], vec![], vec![]).is_err() && view.seal().is_err(), "a view writes nothing");
    assert!(log.follow().is_err(), "the writer does not follow itself");
    assert_eq!(view.follow().unwrap(), Followed::More(vec![]));
    // More in the tail; then a seal between looks; then several seals and a tail.
    put(&mut log, 3);
    assert_eq!(view.follow().unwrap(), Followed::More(span(&log, 5, 8)));
    log.seal().unwrap();
    put(&mut log, 2);
    assert_eq!(view.follow().unwrap(), Followed::More(span(&log, 8, 10)));
    for _ in 0..3 {
        put(&mut log, 4);
        log.seal().unwrap();
    }
    put(&mut log, 1);
    let before = files(&at);
    assert_eq!(view.follow().unwrap(), Followed::More(span(&log, 10, 23)));
    assert_eq!(view.follow().unwrap(), Followed::More(vec![]));
    assert_eq!((view.rows().unwrap(), view.head(), view.next_seq()), (log.rows().unwrap(), log.head(), log.next_seq()));
    assert_eq!(files(&at), before, "looking changes no file");

    // The writer goes back to row 12 on another line of history: the view says so and then shows that line.
    log.branch("other", 12).unwrap();
    let mut log = log.checkout("other").unwrap();
    put(&mut log, 2);
    assert_eq!(view.follow().unwrap(), Followed::Changed);
    assert_eq!(view.rows().unwrap(), log.rows().unwrap());
    put(&mut log, 1);
    assert_eq!(view.follow().unwrap(), Followed::More(span(&log, 14, 15)));
    std::fs::remove_dir_all(&at).unwrap();
}

#[test]
fn a_view_leaves_a_torn_tail_for_the_writer_to_mend() {
    let at = folder("torn");
    let mut log = Log::open(FsDir::open(&at).unwrap()).unwrap();
    put(&mut log, 6);
    log.seal().unwrap();
    put(&mut log, 3);
    let whole = log.rows().unwrap();
    drop(log);
    // Half a row at the end of the tail, as a crash in the middle of a write leaves it.
    let before = files(&at);
    let (name, tail) = before.iter().find(|(name, bytes)| !name.starts_with("seg-") && name.as_str() != crate::log::MANIFEST && !bytes.is_empty()).unwrap();
    let torn = [tail.as_slice(), &tail[..tail.len() / 5]].concat();
    std::fs::write(at.join(name), &torn).unwrap();
    let torn_files = files(&at);
    let mut view = Log::view(FsDir::open(&at).unwrap()).unwrap();
    assert_eq!(view.rows().unwrap(), whole);
    assert_eq!(view.follow().unwrap(), Followed::More(vec![]));
    assert_eq!(files(&at), torn_files, "the view did not mend it");
    // The writer, opening, does.
    let log = Log::open(FsDir::open(&at).unwrap()).unwrap();
    assert_eq!((log.rows().unwrap(), files(&at)), (whole, before));
    std::fs::remove_dir_all(&at).unwrap();
}
