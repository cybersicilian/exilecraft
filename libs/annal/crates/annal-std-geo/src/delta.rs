//! Terrain deltas: what the plan changes in one chunk when the game generates it (ore where the raster has a body,
//! air where it has a cave), as edits of material handles the adapter maps to its own blocks. Applying a delta never
//! touches a block a player placed or broke (the tier-7 law "no delta removes a player's block"): the adapter says
//! which positions are the player's, and those edits are kept back and counted.

use crate::plan::{Plan, VOID};
use annal_det::Stream;

/// The material handle for air: what a cave leaves.
pub const AIR: u32 = 0;
/// Ore of body kind `k` is material `ORE + k`.
pub const ORE: u32 = 1_000;

#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub struct Edit {
    /// Within the chunk, 0 to 15.
    pub x: u8,
    pub z: u8,
    pub y: i32,
    pub material: u32,
}

/// A chunk's edits, sorted, at most one per position.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Delta {
    pub chunk: (i64, i64),
    pub edits: Vec<Edit>,
}

/// What the game's chunk offers an adapter: whose blocks are whose, and a way to write.
pub trait ChunkView {
    /// Whether a player placed or broke the block here.
    fn players(&self, x: u8, y: i32, z: u8) -> bool;
    fn set(&mut self, x: u8, y: i32, z: u8, material: u32);
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Applied {
    pub written: usize,
    /// Edits kept back because the block is a player's.
    pub kept: usize,
}

/// The plan's delta for chunk (cx, cz) of 16 by 16 blocks. Ore is laid as a seeded fifth of the blocks in the body's
/// band; caves open air six blocks high from their top.
pub fn chunk_delta(plan: &Plan, cx: i64, cz: i64) -> Delta {
    let mut edits = std::collections::BTreeMap::new();
    // A cave cell does not say which cave: every cave opens below the highest cave top.
    let top = plan.caves.iter().map(|c| c.top).max().unwrap_or(-10);
    let s = Stream::new(plan.cfg.seed, 5).child((cx as u64).wrapping_mul(1 << 32) ^ cz as u64);
    for z in 0..16u8 {
        for x in 0..16u8 {
            let (bx, bz) = (cx * 16 + i64::from(x), cz * 16 + i64::from(z));
            let Some(cell) = plan.cell(bx.div_euclid(plan.cfg.cell), bz.div_euclid(plan.cfg.cell)).filter(|c| c.region != VOID) else { continue };
            if cell.ore != 0 {
                let body = &plan.bodies[usize::from(cell.ore) - 1];
                for y in body.bottom..=body.top {
                    let counter = (u64::from(x) << 40) ^ (u64::from(z) << 32) ^ (y as u32 as u64);
                    if s.below(counter, 5) == 0 {
                        edits.insert((x, y, z), ORE + body.kind);
                    }
                }
            }
            if cell.cave {
                for y in top - 6..top {
                    edits.insert((x, y, z), AIR);
                }
            }
        }
    }
    Delta { chunk: (cx, cz), edits: edits.into_iter().map(|((x, y, z), material)| Edit { x, z, y, material }).collect() }
}

/// Applies `delta` to `chunk`, keeping back every edit on a player's block.
pub fn apply(chunk: &mut impl ChunkView, delta: &Delta) -> Applied {
    let mut done = Applied::default();
    for e in &delta.edits {
        if chunk.players(e.x, e.y, e.z) {
            done.kept += 1;
        } else {
            chunk.set(e.x, e.y, e.z, e.material);
            done.written += 1;
        }
    }
    done
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::{BTreeMap, BTreeSet};

    #[derive(Default)]
    struct Chunk {
        blocks: BTreeMap<(u8, i32, u8), u32>,
        players: BTreeSet<(u8, i32, u8)>,
    }

    impl ChunkView for Chunk {
        fn players(&self, x: u8, y: i32, z: u8) -> bool {
            self.players.contains(&(x, y, z))
        }
        fn set(&mut self, x: u8, y: i32, z: u8, material: u32) {
            self.blocks.insert((x, y, z), material);
        }
    }

    /// Seeded chunks with seeded player blocks: no delta changes one of them, and every other edit is written.
    #[test]
    fn no_delta_removes_a_players_block() {
        for case in 0..200u64 {
            let s = Stream::new(77, case);
            let mut chunk = Chunk::default();
            for i in 0..s.below(0, 40) {
                let at = (s.below(10 + 3 * i, 16) as u8, s.below(11 + 3 * i, 20) as i32 - 10, s.below(12 + 3 * i, 16) as u8);
                chunk.players.insert(at);
                chunk.blocks.insert(at, 7_777);
            }
            let edits: BTreeSet<Edit> = (0..s.below(1, 300)).map(|i| Edit { x: s.below(1_000 + i, 16) as u8, z: s.below(2_000 + i, 16) as u8, y: s.below(3_000 + i, 20) as i32 - 10, material: s.below(4_000 + i, 3) as u32 }).collect();
            let mut unique: BTreeMap<(u8, i32, u8), Edit> = BTreeMap::new();
            for e in edits {
                unique.insert((e.x, e.y, e.z), e);
            }
            let delta = Delta { chunk: (0, 0), edits: unique.into_values().collect() };
            let done = apply(&mut chunk, &delta);
            assert_eq!(done.written + done.kept, delta.edits.len());
            for p in &chunk.players {
                assert_eq!(chunk.blocks[p], 7_777, "case {case}: a player's block at {p:?} was changed");
            }
        }
    }
}
