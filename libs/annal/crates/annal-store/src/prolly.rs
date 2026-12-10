//! Snapshots as prolly trees: a sorted map of key bytes to value bytes, cut into content-addressed chunks at
//! boundaries the content itself picks. The same entries always make the same tree and the same root, however they
//! were arrived at, and two snapshots share every chunk their common entries fall in. So a checkpoint or a branch
//! stores only what changed, and a diff reads only where the two differ.
//!
//! `apply` re-chunks the whole map for now: it writes only the chunks that changed, but its time grows with the
//! map. The cursor rewrite that makes time follow the change too is left for later in U1.

use crate::dir::{Dir, Res, StoreError};
use annal_det::enc::{put_varint, Reader};
use annal_det::{Hash, Hasher};
use std::collections::{BTreeMap, BTreeSet};

/// A node ends, on average, every `FANOUT` entries.
pub const FANOUT: u32 = 32;
/// A node never holds more than this.
pub const MAX_NODE: usize = 128;

pub type Entry = (Vec<u8>, Vec<u8>);
/// One difference between two snapshots: the key, its value in the first and in the second.
pub type Change = (Vec<u8>, Option<Vec<u8>>, Option<Vec<u8>>);

const BAD: StoreError = StoreError::Corrupt("snapshot chunk");

struct Node {
    level: u8,
    /// A leaf holds (key, value); a node above holds (the last key under a child, the child's id).
    entries: Vec<Entry>,
}

pub fn chunk_file(id: &Hash) -> String {
    format!("c-{}", id.hex())
}

fn child(value: &[u8]) -> Res<Hash> {
    Ok(Hash(value.try_into().map_err(|_| BAD)?))
}

fn encode(level: u8, entries: &[Entry]) -> Vec<u8> {
    let mut out = vec![b'P', level];
    put_varint(&mut out, entries.len() as u64);
    for (key, value) in entries {
        put_varint(&mut out, key.len() as u64);
        out.extend_from_slice(key);
        put_varint(&mut out, value.len() as u64);
        out.extend_from_slice(value);
    }
    out
}

fn load<D: Dir>(dir: &D, id: &Hash) -> Res<Node> {
    let bytes = dir.read(&chunk_file(id))?.ok_or(StoreError::Corrupt("snapshot chunk missing"))?;
    if Hash::of(&bytes) != *id {
        return Err(BAD);
    }
    let mut r = Reader::new(&bytes);
    if r.u8()? != b'P' {
        return Err(BAD);
    }
    let level = r.u8()?;
    let n = r.count(2)?;
    let mut entries: Vec<Entry> = Vec::with_capacity(n);
    for _ in 0..n {
        let (key, value) = (r.blob()?.to_vec(), r.blob()?.to_vec());
        if entries.last().is_some_and(|last| last.0 >= key) || (level > 0 && value.len() != 32) {
            return Err(BAD);
        }
        entries.push((key, value));
    }
    r.finish()?;
    if entries.is_empty() { Err(BAD) } else { Ok(Node { level, entries }) }
}

/// Whether the entry with this key ends its node. Each level draws its own boundaries.
fn boundary(level: u8, key: &[u8]) -> bool {
    let mut h = Hasher::new();
    h.update(&[level]).update(key);
    u32::from_le_bytes(h.finish().tag4()) % FANOUT == 0
}

/// Cuts one level's entries into nodes, stores them, and returns the level above's entries.
fn chunk_level<D: Dir>(dir: &mut D, level: u8, entries: Vec<Entry>) -> Res<Vec<Entry>> {
    let mut above = Vec::new();
    let mut node: Vec<Entry> = Vec::new();
    let mut flush = |node: &mut Vec<Entry>, dir: &mut D| -> Res<()> {
        let bytes = encode(level, node);
        let id = Hash::of(&bytes);
        if !dir.exists(&chunk_file(&id))? {
            dir.write_atomic(&chunk_file(&id), &bytes)?;
        }
        above.push((node[node.len() - 1].0.clone(), id.0.to_vec()));
        node.clear();
        Ok(())
    };
    for entry in entries {
        let ends = boundary(level, &entry.0);
        node.push(entry);
        // At least two to a node, so every level is at most half the one below and the tree always closes.
        if (ends && node.len() >= 2) || node.len() == MAX_NODE {
            flush(&mut node, dir)?;
        }
    }
    if !node.is_empty() {
        flush(&mut node, dir)?;
    }
    Ok(above)
}

/// Stores the snapshot of `entries` (keys strictly ascending) and returns its root. The empty map's root is
/// [`Hash::ZERO`].
pub fn build<D: Dir>(dir: &mut D, entries: Vec<Entry>) -> Res<Hash> {
    if entries.windows(2).any(|w| w[0].0 >= w[1].0) {
        return Err(StoreError::Row("snapshot keys not strictly ascending"));
    }
    if entries.is_empty() {
        return Ok(Hash::ZERO);
    }
    let mut level = 0u8;
    let mut current = entries;
    loop {
        let above = chunk_level(dir, level, current)?;
        if above.len() == 1 {
            return child(&above[0].1);
        }
        current = above;
        level += 1;
    }
}

pub fn get<D: Dir>(dir: &D, root: Hash, key: &[u8]) -> Res<Option<Vec<u8>>> {
    if root == Hash::ZERO {
        return Ok(None);
    }
    let mut id = root;
    loop {
        let node = load(dir, &id)?;
        let at = node.entries.partition_point(|e| e.0.as_slice() < key);
        let Some((found, value)) = node.entries.get(at) else { return Ok(None) };
        if node.level == 0 {
            return Ok((found.as_slice() == key).then(|| value.clone()));
        }
        id = child(value)?;
    }
}

/// Every entry of a snapshot, in key order.
pub fn entries<D: Dir>(dir: &D, root: Hash) -> Res<Vec<Entry>> {
    let mut out = Vec::new();
    if root != Hash::ZERO {
        let mut stack = vec![root];
        while let Some(id) = stack.pop() {
            let node = load(dir, &id)?;
            if node.level == 0 {
                out.extend(node.entries);
            } else {
                for (_, value) in node.entries.iter().rev() {
                    stack.push(child(value)?);
                }
            }
        }
    }
    Ok(out)
}

/// The snapshot after `edits` (a value sets a key, `None` removes it).
pub fn apply<D: Dir>(dir: &mut D, root: Hash, edits: BTreeMap<Vec<u8>, Option<Vec<u8>>>) -> Res<Hash> {
    let mut map: BTreeMap<Vec<u8>, Vec<u8>> = entries(dir, root)?.into_iter().collect();
    for (key, value) in edits {
        match value {
            Some(value) => map.insert(key, value),
            None => map.remove(&key),
        };
    }
    build(dir, map.into_iter().collect())
}

/// Where two snapshots differ, in key order. Chunks both hold are never opened.
pub fn diff<D: Dir>(dir: &D, a: Hash, b: Hash) -> Res<Vec<Change>> {
    let start = |root: Hash| -> BTreeSet<Hash> { (root != Hash::ZERO).then_some(root).into_iter().collect() };
    let (mut open_a, mut open_b) = (start(a), start(b));
    let (mut leaves_a, mut leaves_b) = (BTreeMap::new(), BTreeMap::new());
    while !(open_a.is_empty() && open_b.is_empty()) {
        let shared: Vec<Hash> = open_a.intersection(&open_b).copied().collect();
        for id in shared {
            open_a.remove(&id);
            open_b.remove(&id);
        }
        open_a = descend(dir, open_a, &mut leaves_a)?;
        open_b = descend(dir, open_b, &mut leaves_b)?;
    }
    let only = |mine: &BTreeMap<Hash, Vec<Entry>>, theirs: &BTreeMap<Hash, Vec<Entry>>| -> BTreeMap<Vec<u8>, Vec<u8>> {
        mine.iter().filter(|(id, _)| !theirs.contains_key(*id)).flat_map(|(_, entries)| entries.iter().cloned()).collect()
    };
    let (in_a, in_b) = (only(&leaves_a, &leaves_b), only(&leaves_b, &leaves_a));
    let keys: BTreeSet<&Vec<u8>> = in_a.keys().chain(in_b.keys()).collect();
    Ok(keys
        .into_iter()
        .filter(|key| in_a.get(*key) != in_b.get(*key))
        .map(|key| (key.clone(), in_a.get(key).cloned(), in_b.get(key).cloned()))
        .collect())
}

/// Opens each node in `open`: leaves go to `leaves`, and the children of the rest are returned to open next.
/// Every chunk the snapshots at `roots` are made of. Fails if one is missing or is not what its name says.
pub fn reach<D: Dir>(dir: &D, roots: impl IntoIterator<Item = Hash>) -> Res<BTreeSet<Hash>> {
    let mut seen = BTreeSet::new();
    let mut open: Vec<Hash> = roots.into_iter().filter(|root| *root != Hash::ZERO).collect();
    while let Some(id) = open.pop() {
        if !seen.insert(id) {
            continue;
        }
        let node = load(dir, &id)?;
        if node.level > 0 {
            for (_, value) in &node.entries {
                open.push(child(value)?);
            }
        }
    }
    Ok(seen)
}

fn descend<D: Dir>(dir: &D, open: BTreeSet<Hash>, leaves: &mut BTreeMap<Hash, Vec<Entry>>) -> Res<BTreeSet<Hash>> {
    let mut next = BTreeSet::new();
    for id in open {
        let node = load(dir, &id)?;
        if node.level == 0 {
            leaves.insert(id, node.entries);
        } else {
            for (_, value) in &node.entries {
                next.insert(child(value)?);
            }
        }
    }
    Ok(next)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::dir::MemDir;
    use annal_det::Stream;

    fn sample(seed: u64, n: u64) -> BTreeMap<Vec<u8>, Vec<u8>> {
        let s = Stream::new(seed, 0);
        (0..n).map(|i| (s.below(i * 2, 1 << 40).to_be_bytes().to_vec(), s.at(i * 2 + 1).to_le_bytes()[..1 + (i % 7) as usize].to_vec())).collect()
    }

    #[test]
    fn a_snapshot_holds_what_it_was_given() {
        let map = sample(1, 5000);
        let mut dir = MemDir::default();
        let root = build(&mut dir, map.clone().into_iter().collect()).unwrap();
        assert_eq!(entries(&dir, root).unwrap(), map.clone().into_iter().collect::<Vec<_>>());
        for (key, value) in map.iter().step_by(37) {
            assert_eq!(get(&dir, root, key).unwrap().as_ref(), Some(value));
        }
        assert_eq!(get(&dir, root, b"absent").unwrap(), None);
        assert_eq!(get(&dir, root, &[0xFF; 9]).unwrap(), None);
        assert_eq!(build(&mut dir, vec![]).unwrap(), Hash::ZERO);
        assert_eq!(get(&dir, Hash::ZERO, b"k").unwrap(), None);
        assert!(build(&mut dir, vec![(vec![2], vec![]), (vec![1], vec![])]).is_err());
        assert!(dir.files.len() > 100, "{} chunks", dir.files.len());
    }

    #[test]
    fn the_same_entries_make_the_same_root_however_reached() {
        let map = sample(2, 3000);
        let all: Vec<Entry> = map.clone().into_iter().collect();
        let mut dir = MemDir::default();
        let whole = build(&mut dir, all.clone()).unwrap();
        // In two halves, in the other order, and with a detour through entries that are then removed.
        let (odd, even): (Vec<_>, Vec<_>) = all.iter().cloned().enumerate().partition(|(i, _)| i % 2 == 1);
        let set = |part: Vec<(usize, Entry)>| part.into_iter().map(|(_, (k, v))| (k, Some(v))).collect::<BTreeMap<_, _>>();
        let half = apply(&mut dir, Hash::ZERO, set(odd)).unwrap();
        let mut detour = set(even);
        detour.insert(b"passing through".to_vec(), Some(vec![1, 2, 3]));
        let with_extra = apply(&mut dir, half, detour).unwrap();
        assert_ne!(with_extra, whole);
        let back = apply(&mut dir, with_extra, BTreeMap::from([(b"passing through".to_vec(), None)])).unwrap();
        assert_eq!(back, whole);
        assert_eq!(apply(&mut dir, whole, all.iter().map(|(k, _)| (k.clone(), None)).collect()).unwrap(), Hash::ZERO);
    }

    #[test]
    fn a_small_change_stores_and_reads_little() {
        let map = sample(3, 20_000);
        let mut dir = MemDir::default();
        let before = build(&mut dir, map.clone().into_iter().collect()).unwrap();
        let chunks = dir.files.len();
        let (changed, gone) = (map.keys().nth(7000).unwrap().clone(), map.keys().nth(15_000).unwrap().clone());
        let edits = BTreeMap::from([(changed.clone(), Some(b"new".to_vec())), (gone.clone(), None), (b"added".to_vec(), Some(vec![9]))]);
        let after = apply(&mut dir, before, edits).unwrap();
        let written = dir.files.len() - chunks;
        assert!(written <= 24 && chunks > 400, "{written} new chunks beside {chunks}");
        let found = diff(&dir, before, after).unwrap();
        let mut want = vec![
            (changed.clone(), Some(map[&changed].clone()), Some(b"new".to_vec())),
            (gone.clone(), Some(map[&gone].clone()), None),
            (b"added".to_vec(), None, Some(vec![9])),
        ];
        want.sort();
        assert_eq!(found, want);
        assert!(diff(&dir, after, after).unwrap().is_empty());
        assert_eq!(diff(&dir, Hash::ZERO, before).unwrap().len(), map.len());
        // A chunk that was altered is refused.
        let victim = chunk_file(&after);
        dir.files.get_mut(&victim).unwrap()[3] ^= 1;
        assert!(get(&dir, after, b"added").is_err());
    }
}
