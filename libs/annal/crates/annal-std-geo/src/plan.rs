//! The planet plan: regions on the ball, the raster of plan cells that says which region, how high, what ore and
//! whether a cave each cell holds, in pages of 64 by 64 cells, the region graph and the mines.
//!
//! Regions are the nearest centres of a jittered 3D lattice whose points near the unit sphere are projected onto it
//! (`docs/globe.md` § Generated on the sphere, #1615), so they are the same size everywhere on the ball. Ore bodies
//! and caves are laid on the ball too. Pages are drawn on any number of threads; each looks only at the centres,
//! bodies and cave points that can reach it (a bound from the triangle inequality on chords, so the answer is the
//! one a search of all of them would give), and the plan is the same for any number of threads.
//!
//! A mine sits on its body's cell nearest the body's centre that the raster gives to that body: "mines sit on real
//! ore" holds by construction, and `tests` checks it from the raster.

use crate::ball::{chord2_for, isqrt, to_ball, V3, BITS, ONE, PI};
use crate::noise::field;
use annal_det::{Hash, Stream, Value};
use annal_store::dir::{Dir, Res, StoreError};
use std::collections::{BTreeMap, BTreeSet};

/// Cells on a page's side.
pub const PAGE: i64 = 64;
/// The region of a cell beyond the disc.
pub const VOID: u16 = u16::MAX;

const LATTICE: u64 = 1;
const ORES: u64 = 2;
const CAVES: u64 = 3;
const ELEVATION: u64 = 4;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct PlanConfig {
    pub seed: u64,
    /// The ball's radius in blocks (3,189 for the overworld).
    pub radius: i64,
    /// Blocks on a plan cell's side.
    pub cell: i64,
    /// About how many regions.
    pub regions: u32,
    pub ores_per_region: u32,
    pub ore_kinds: u32,
    pub caves_per_region: u32,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Default)]
pub struct Cell {
    pub region: u16,
    pub elevation: i16,
    /// The ore body (its id, from 1) under the cell, or 0.
    pub ore: u16,
    pub cave: bool,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct OreBody {
    pub id: u16,
    pub kind: u32,
    pub centre: V3,
    /// Its reach as a squared chord, Q4.60.
    pub reach2: u128,
    /// The band of heights it fills, top and bottom.
    pub top: i32,
    pub bottom: i32,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Cave {
    pub points: Vec<V3>,
    pub reach2: u128,
    pub top: i32,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Mine {
    pub body: u16,
    pub cell: (i64, i64),
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Plan {
    pub cfg: PlanConfig,
    /// Cells from the centre to the raster's edge.
    pub half: i64,
    pub centres: Vec<V3>,
    pub bodies: Vec<OreBody>,
    pub caves: Vec<Cave>,
    /// Pages by (page x, page z), each `PAGE * PAGE` cells, row by row.
    pub pages: BTreeMap<(i64, i64), Vec<Cell>>,
    /// Which regions touch, each list sorted.
    pub graph: Vec<Vec<u16>>,
    pub mines: Vec<Mine>,
}

fn jitter(s: &Stream, counter: u64, span: i64) -> i64 {
    s.below(counter, (2 * span).max(1) as u64) as i64 - span
}

/// The region centres: lattice points within half a lattice step of the unit sphere, projected onto it.
pub fn centres(cfg: &PlanConfig) -> Vec<V3> {
    let g = isqrt(((4 * PI as u128) << BITS) / u128::from(cfg.regions.max(1))) as i64;
    let n = (ONE + g) / g + 1;
    let base = Stream::new(cfg.seed, LATTICE);
    let mut out = Vec::new();
    for i in -n..=n {
        for j in -n..=n {
            for k in -n..=n {
                let s = base.child(((i + 64) * 16_384 + (j + 64) * 128 + (k + 64)) as u64);
                let p = [i * g + s.below(0, g as u64) as i64, j * g + s.below(1, g as u64) as i64, k * g + s.below(2, g as u64) as i64];
                let len = isqrt(p.iter().map(|&v| (i128::from(v) * i128::from(v)) as u128).sum()) as i64;
                if (len - ONE).abs() < g / 2 && out.len() < usize::from(VOID) {
                    out.extend(V3::unit(p));
                }
            }
        }
    }
    out
}

fn nudge(c: &V3, s: &Stream, counter: u64, span: i64) -> V3 {
    V3::unit([c.0[0] + jitter(s, counter, span), c.0[1] + jitter(s, counter + 1, span), c.0[2] + jitter(s, counter + 2, span)]).unwrap_or(*c)
}

/// The ore bodies: a few round each region's centre, each of one kind, in a band of heights.
pub fn bodies(cfg: &PlanConfig, centres: &[V3]) -> Vec<OreBody> {
    let spread = isqrt(((4 * PI as u128) << BITS) / u128::from(cfg.regions.max(1))) as i64 / 3;
    let mut out = Vec::new();
    for (r, c) in centres.iter().enumerate() {
        for b in 0..u64::from(cfg.ores_per_region) {
            let s = Stream::new(cfg.seed, ORES).child(r as u64).child(b);
            let top = -16 - s.below(10, 40) as i32;
            let id = out.len() + 1;
            if id >= usize::from(VOID) {
                return out;
            }
            out.push(OreBody { id: id as u16, kind: s.below(11, u64::from(cfg.ore_kinds.max(1))) as u32, centre: nudge(c, &s, 0, spread), reach2: chord2_for(24 + s.below(12, 48) as i64, cfg.radius), top, bottom: top - 8 - s.below(13, 24) as i32 });
        }
    }
    out
}

/// The caves: worm paths of twelve steps from near each region's centre.
pub fn caves(cfg: &PlanConfig, centres: &[V3]) -> Vec<Cave> {
    let spread = isqrt(((4 * PI as u128) << BITS) / u128::from(cfg.regions.max(1))) as i64 / 3;
    let step = ((i128::from(3 * cfg.cell) << BITS) / i128::from(cfg.radius)) as i64;
    let mut out = Vec::new();
    for (r, c) in centres.iter().enumerate() {
        for w in 0..u64::from(cfg.caves_per_region) {
            let s = Stream::new(cfg.seed, CAVES).child(r as u64).child(w);
            let mut at = nudge(c, &s, 0, spread);
            let mut points = vec![at];
            for i in 0..12u64 {
                at = nudge(&at, &s, 10 + 3 * i, step);
                points.push(at);
            }
            out.push(Cave { points, reach2: chord2_for(12 + s.below(5, 20) as i64, cfg.radius), top: -10 - s.below(6, 30) as i32 });
        }
    }
    out
}

/// The indexes of `items` that can be within `reach` (a chord, Q2.30) of a point within `rho` of `p0`.
fn near(p0: &V3, rho: i64, items: impl Iterator<Item = (usize, V3, i64)>) -> Vec<usize> {
    items.filter(|(_, c, reach)| c.chord(p0) <= rho + reach + 2).map(|(i, _, _)| i).collect()
}

fn block(cfg: &PlanConfig, cell: i64) -> i64 {
    cell * cfg.cell + cfg.cell / 2
}

fn draw_page(cfg: &PlanConfig, centres: &[V3], bodies: &[OreBody], caves: &[(usize, V3)], cave_reach: &[u128], key: (i64, i64)) -> Vec<Cell> {
    let points: Vec<Option<V3>> = (0..PAGE * PAGE).map(|i| to_ball(block(cfg, key.0 * PAGE + i % PAGE), block(cfg, key.1 * PAGE + i / PAGE), cfg.radius)).collect();
    let Some(p0) = points.iter().flatten().next().copied() else { return vec![Cell { region: VOID, ..Cell::default() }; (PAGE * PAGE) as usize] };
    let rho = points.iter().flatten().map(|p| p.chord(&p0)).max().unwrap_or(0);
    let d0 = centres.iter().map(|c| c.chord(&p0)).min().unwrap_or(0);
    let regions = near(&p0, 2 * rho + d0, centres.iter().enumerate().map(|(i, c)| (i, *c, 0)));
    let ores = near(&p0, rho, bodies.iter().enumerate().map(|(i, b)| (i, b.centre, isqrt(b.reach2) as i64)));
    let holes = near(&p0, rho, caves.iter().enumerate().map(|(i, (cave, p))| (i, *p, isqrt(cave_reach[*cave]) as i64)));
    let seed = cfg.seed ^ ELEVATION;
    points
        .iter()
        .map(|p| {
            let Some(p) = p else { return Cell { region: VOID, ..Cell::default() } };
            let region = regions.iter().copied().min_by_key(|&i| (centres[i].chord2(p), i)).map_or(VOID, |i| i as u16);
            let ore = ores.iter().copied().filter(|&i| bodies[i].centre.chord2(p) <= bodies[i].reach2).min_by_key(|&i| (bodies[i].centre.chord2(p), i)).map_or(0, |i| bodies[i].id);
            let cave = holes.iter().any(|&i| caves[i].1.chord2(p) <= cave_reach[caves[i].0]);
            Cell { region, elevation: (field(seed, p, 4, 5) >> 20).clamp(-32_768, 32_767) as i16, ore, cave }
        })
        .collect()
}

impl Plan {
    /// Builds the plan on `threads` threads.
    pub fn build(cfg: PlanConfig, threads: usize) -> Plan {
        let centres = centres(&cfg);
        let bodies = bodies(&cfg, &centres);
        let caves = caves(&cfg, &centres);
        let cave_points: Vec<(usize, V3)> = caves.iter().enumerate().flat_map(|(i, c)| c.points.iter().map(move |p| (i, *p))).collect();
        let cave_reach: Vec<u128> = caves.iter().map(|c| c.reach2).collect();
        let disc = (i128::from(PI) * i128::from(cfg.radius) >> BITS) as i64;
        let half = disc / cfg.cell + 1;
        let pages: Vec<(i64, i64)> = {
            let (lo, hi) = ((-half).div_euclid(PAGE), (half - 1).div_euclid(PAGE));
            let mut keys = Vec::new();
            for pz in lo..=hi {
                for px in lo..=hi {
                    // The page's nearest block to the centre, kept when inside the disc.
                    let nearest = |p: i64| {
                        let (a, b) = (p * PAGE * cfg.cell, (p + 1) * PAGE * cfg.cell);
                        if a > 0 { a } else if b < 0 { -b } else { 0 }
                    };
                    let (nx, nz) = (nearest(px), nearest(pz));
                    if i128::from(nx) * i128::from(nx) + i128::from(nz) * i128::from(nz) <= i128::from(disc) * i128::from(disc) {
                        keys.push((px, pz));
                    }
                }
            }
            keys
        };
        let chunk = pages.len().div_ceil(threads.max(1)).max(1);
        let draw = |k: &(i64, i64)| draw_page(&cfg, &centres, &bodies, &cave_points, &cave_reach, *k);
        // One thread draws in place: WebAssembly has no threads to spawn.
        let drawn: Vec<Vec<Cell>> = if threads <= 1 { pages.iter().map(draw).collect() } else { std::thread::scope(|scope| {
            let handles: Vec<_> = pages.chunks(chunk).map(|part| scope.spawn(|| part.iter().map(draw).collect::<Vec<_>>())).collect();
            handles.into_iter().flat_map(|h| h.join().expect("a page panicked")).collect()
        }) };
        let mut plan = Plan { cfg, half, centres, bodies, caves, pages: pages.into_iter().zip(drawn).collect(), graph: Vec::new(), mines: Vec::new() };
        plan.derive();
        plan
    }

    /// The cell at (x, z) in cells, if the raster holds it.
    pub fn cell(&self, x: i64, z: i64) -> Option<&Cell> {
        self.pages.get(&(x.div_euclid(PAGE), z.div_euclid(PAGE))).map(|page| &page[(z.rem_euclid(PAGE) * PAGE + x.rem_euclid(PAGE)) as usize])
    }

    fn cells(&self) -> impl Iterator<Item = ((i64, i64), &Cell)> {
        self.pages.iter().flat_map(|(&(px, pz), page)| page.iter().enumerate().map(move |(i, c)| ((px * PAGE + i as i64 % PAGE, pz * PAGE + i as i64 / PAGE), c)))
    }

    /// The region graph and the mines, from the raster.
    fn derive(&mut self) {
        let mut edges: BTreeSet<(u16, u16)> = BTreeSet::new();
        let mut best: BTreeMap<u16, (u128, (i64, i64))> = BTreeMap::new();
        for ((x, z), c) in self.cells() {
            if c.region == VOID {
                continue;
            }
            for (nx, nz) in [(x + 1, z), (x, z + 1)] {
                if let Some(n) = self.cell(nx, nz).filter(|n| n.region != VOID && n.region != c.region) {
                    edges.insert((c.region.min(n.region), c.region.max(n.region)));
                }
            }
            if c.ore != 0 {
                let p = to_ball(block(&self.cfg, x), block(&self.cfg, z), self.cfg.radius).expect("a cell with a region is on the ball");
                let d = self.bodies[usize::from(c.ore) - 1].centre.chord2(&p);
                let entry = best.entry(c.ore).or_insert((d, (x, z)));
                if (d, (z, x)) < (entry.0, (entry.1 .1, entry.1 .0)) {
                    *entry = (d, (x, z));
                }
            }
        }
        self.graph = vec![Vec::new(); self.centres.len()];
        for (a, b) in edges {
            self.graph[usize::from(a)].push(b);
            self.graph[usize::from(b)].push(a);
        }
        self.graph.iter_mut().for_each(|l| l.sort_unstable());
        self.mines = best.into_iter().map(|(body, (_, cell))| Mine { body, cell }).collect();
    }

    fn manifest(&self, hashes: &BTreeMap<(i64, i64), Hash>) -> Vec<u8> {
        let c = &self.cfg;
        let ints = [c.seed as i64, c.radius, c.cell, i64::from(c.regions), i64::from(c.ores_per_region), i64::from(c.ore_kinds), i64::from(c.caves_per_region)];
        let pages = hashes.iter().map(|(&(x, z), h)| Value::List(vec![Value::Int(x), Value::Int(z), Value::Bytes(h.0.to_vec())])).collect();
        Value::List(vec![Value::List(ints.iter().map(|&i| Value::Int(i)).collect()), Value::List(pages)]).encode()
    }

    fn encode_page(cells: &[Cell]) -> Vec<u8> {
        cells.iter().flat_map(|c| [c.region.to_le_bytes(), c.elevation.to_le_bytes(), c.ore.to_le_bytes()].concat().into_iter().chain([u8::from(c.cave)])).collect()
    }

    /// Writes the pages (each named by its hash) and the manifest; returns the plan's root, the manifest's hash.
    pub fn write<D: Dir>(&self, dir: &mut D) -> Res<Hash> {
        let mut hashes = BTreeMap::new();
        for (key, cells) in &self.pages {
            let bytes = Self::encode_page(cells);
            let h = Hash::of(&bytes);
            dir.write_atomic(&format!("plan-page-{}", h.hex()), &bytes)?;
            hashes.insert(*key, h);
        }
        let manifest = self.manifest(&hashes);
        let root = Hash::of(&manifest);
        dir.write_atomic(&format!("plan-{}", root.hex()), &manifest)?;
        Ok(root)
    }

    /// Reads the plan with root `root`: the manifest and every page must hash to what names them. Centres, bodies
    /// and caves are pure functions of the configuration and are drawn again.
    pub fn read<D: Dir>(dir: &D, root: Hash) -> Res<Plan> {
        const BAD: StoreError = StoreError::Corrupt("a plan file");
        let manifest = dir.read(&format!("plan-{}", root.hex()))?.ok_or(BAD)?;
        if Hash::of(&manifest) != root {
            return Err(BAD);
        }
        let Value::List(parts) = Value::decode(&manifest)? else { return Err(BAD) };
        let [Value::List(ints), Value::List(pages)] = parts.as_slice() else { return Err(BAD) };
        let int = |i: usize| match ints.get(i) {
            Some(Value::Int(n)) => Ok(*n),
            _ => Err(BAD),
        };
        let cfg = PlanConfig { seed: int(0)? as u64, radius: int(1)?, cell: int(2)?, regions: int(3)? as u32, ores_per_region: int(4)? as u32, ore_kinds: int(5)? as u32, caves_per_region: int(6)? as u32 };
        let mut read = BTreeMap::new();
        for page in pages {
            let Value::List(f) = page else { return Err(BAD) };
            let [Value::Int(x), Value::Int(z), Value::Bytes(h)] = f.as_slice() else { return Err(BAD) };
            let hash = Hash(h.as_slice().try_into().map_err(|_| BAD)?);
            let bytes = dir.read(&format!("plan-page-{}", hash.hex()))?.ok_or(BAD)?;
            if Hash::of(&bytes) != hash || bytes.len() != (PAGE * PAGE * 7) as usize {
                return Err(BAD);
            }
            let cells = bytes.chunks(7).map(|b| Cell { region: u16::from_le_bytes([b[0], b[1]]), elevation: i16::from_le_bytes([b[2], b[3]]), ore: u16::from_le_bytes([b[4], b[5]]), cave: b[6] == 1 }).collect();
            read.insert((*x, *z), cells);
        }
        let centres = centres(&cfg);
        let disc = (i128::from(PI) * i128::from(cfg.radius) >> BITS) as i64;
        let mut plan = Plan { cfg, half: disc / cfg.cell + 1, bodies: bodies(&cfg, &centres), caves: caves(&cfg, &centres), centres, pages: read, graph: Vec::new(), mines: Vec::new() };
        plan.derive();
        Ok(plan)
    }
}
