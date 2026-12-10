//! A k-way merge of lanes already sorted by key. With keys that are unique across lanes, the result is the one
//! sorted order, whichever lane (thread) produced which item.

use std::cmp::Ordering;
use std::collections::BinaryHeap;

struct Head<K, T> {
    key: K,
    lane: usize,
    item: T,
}

impl<K: Ord, T> PartialEq for Head<K, T> {
    fn eq(&self, o: &Self) -> bool {
        self.cmp(o) == Ordering::Equal
    }
}
impl<K: Ord, T> Eq for Head<K, T> {}
impl<K: Ord, T> PartialOrd for Head<K, T> {
    fn partial_cmp(&self, o: &Self) -> Option<Ordering> {
        Some(self.cmp(o))
    }
}
impl<K: Ord, T> Ord for Head<K, T> {
    // Reversed: the heap is a max-heap and the merge wants the smallest key, then the lowest lane.
    fn cmp(&self, o: &Self) -> Ordering {
        o.key.cmp(&self.key).then(o.lane.cmp(&self.lane))
    }
}

/// Merges sorted lanes into one sorted list. Equal keys come out in lane order.
pub fn merge_sorted<K: Ord, T>(lanes: Vec<Vec<(K, T)>>) -> Vec<(K, T)> {
    let total = lanes.iter().map(Vec::len).sum();
    let mut feeds: Vec<_> = lanes.into_iter().map(Vec::into_iter).collect();
    let mut heap = BinaryHeap::with_capacity(feeds.len());
    for (lane, feed) in feeds.iter_mut().enumerate() {
        if let Some((key, item)) = feed.next() {
            heap.push(Head { key, lane, item });
        }
    }
    let mut out = Vec::with_capacity(total);
    while let Some(Head { key, lane, item }) = heap.pop() {
        out.push((key, item));
        if let Some((key, item)) = feeds[lane].next() {
            heap.push(Head { key, lane, item });
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::merge_sorted;
    use crate::rng::Stream;

    #[test]
    fn merge_does_not_depend_on_the_lanes() {
        let s = Stream::new(9, 9);
        let mut all: Vec<(u64, u64)> = (0..5000u64).map(|i| (i * 7 + s.below(i, 7), i)).collect();
        all.sort();
        for lanes in [1usize, 2, 3, 8, 64] {
            let mut split: Vec<Vec<(u64, u64)>> = vec![Vec::new(); lanes];
            for (j, &x) in all.iter().enumerate() {
                split[s.below(10_000 + j as u64, lanes as u64) as usize].push(x);
            }
            assert_eq!(merge_sorted(split), all, "{lanes} lanes");
        }
        assert_eq!(merge_sorted(vec![vec![(1, 'a'), (2, 'c')], vec![(1, 'b')]]), vec![(1, 'a'), (1, 'b'), (2, 'c')]);
        assert!(merge_sorted::<u8, u8>(vec![]).is_empty());
    }
}
