//! A planet plan's pre-history (#3197). The standard packs run, as the slice composes them, over the plan's own
//! region graph for the world's seed; each region's history then reads back as its **seat** (the block where its
//! settlement stands) and its **fate**: never settled, fallen to ruin, or living. Roads run along the graph's edges
//! between living seats. The game reads [`render`]'s text: a settlement placer marks a living seat and a ruin of
//! history, and a road builder joins neighbouring living seats.
//!
//! A seat is the region's cell nearest the middle of its cells, on cells at or above the plan's zero elevation when
//! the region has any. The plan knows no sea: the game still checks the block it lands on is dry and nudges it.
#![forbid(unsafe_code)]

pub mod tier;

use annal_model::ModelError;
use annal_sim::spread::Graph;
use annal_slice::{Config, World};
use annal_std_geo::plan::{Plan, VOID};
use std::collections::BTreeMap;

/// The text format's first line.
pub const HEADER: &str = "annal-seats 1";

#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Hash)]
pub enum Fate {
    /// Nobody ever settled the region.
    None,
    /// Settled, and in ruin when the history ends.
    Ruin,
    Living,
}

impl Fate {
    pub fn word(self) -> &'static str {
        match self {
            Fate::None => "none",
            Fate::Ruin => "ruin",
            Fate::Living => "living",
        }
    }

    pub fn from_word(w: &str) -> Option<Fate> {
        [Fate::None, Fate::Ruin, Fate::Living].into_iter().find(|f| f.word() == w)
    }
}

/// One region's seat: its block position (x, z) and how its history ends.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Seat {
    pub region: u16,
    pub x: i64,
    pub z: i64,
    pub fate: Fate,
    /// People living there at the end (zero unless living).
    pub people: u64,
}

/// The plan's region graph, as the spread kernel takes it.
pub fn graph(plan: &Plan) -> Graph {
    Graph { next: plan.graph.iter().map(|l| l.iter().map(|&r| u32::from(r)).collect()).collect() }
}

/// Each region's seat cell, in cells: the region's cell nearest the mean of its cells, preferring cells at or above
/// zero elevation. Regions with no cell on the raster have none.
pub fn seat_cells(plan: &Plan) -> BTreeMap<u16, (i64, i64)> {
    // (sum x, sum z, count) of every cell and of the high cells, by region.
    let mut sums: BTreeMap<u16, [(i128, i128, i128); 2]> = BTreeMap::new();
    let cells: Vec<((i64, i64), u16, bool)> = plan
        .pages
        .iter()
        .flat_map(|(&(px, pz), page)| page.iter().enumerate().map(move |(i, c)| ((px * annal_std_geo::plan::PAGE + i as i64 % annal_std_geo::plan::PAGE, pz * annal_std_geo::plan::PAGE + i as i64 / annal_std_geo::plan::PAGE), c.region, c.elevation >= 0)))
        .filter(|(_, r, _)| *r != VOID)
        .collect();
    for &((x, z), r, high) in &cells {
        let e = sums.entry(r).or_default();
        for (i, keep) in [true, high].into_iter().enumerate() {
            if keep {
                e[i].0 += i128::from(x);
                e[i].1 += i128::from(z);
                e[i].2 += 1;
            }
        }
    }
    let mut best: BTreeMap<u16, (bool, i128, (i64, i64))> = BTreeMap::new();
    for &((x, z), r, high) in &cells {
        let [all, highs] = sums[&r];
        let use_high = highs.2 > 0;
        if use_high && !high {
            continue;
        }
        let (sx, sz, n) = if use_high { highs } else { all };
        // Distance to the mean, times n, squared: exact in integers.
        let (dx, dz) = (i128::from(x) * n - sx, i128::from(z) * n - sz);
        let d = dx * dx + dz * dz;
        let e = best.entry(r).or_insert((high, d, (x, z)));
        if (d, (z, x)) < (e.1, (e.2 .1, e.2 .0)) {
            *e = (high, d, (x, z));
        }
    }
    best.into_iter().map(|(r, (_, _, c))| (r, c)).collect()
}

/// The seats of a history run over `plan`'s graph.
pub fn seats(plan: &Plan, world: &World) -> Vec<Seat> {
    let size = plan.cfg.cell;
    seat_cells(plan)
        .into_iter()
        .map(|(region, (cx, cz))| {
            let r = &world.regions[usize::from(region)];
            let fate = if r.living() { Fate::Living } else if r.people.is_some() { Fate::Ruin } else { Fate::None };
            let people = if fate == Fate::Living { r.people.as_ref().map_or(0, |p| p.pool.total()) } else { 0 };
            Seat { region, x: cx * size + size / 2, z: cz * size + size / 2, fate, people }
        })
        .collect()
}

/// Runs `years` of history over `plan`'s graph for its seed and reads back the seats.
pub fn prehistory(plan: &Plan, years: u32, threads: usize) -> Result<(World, Vec<Seat>), ModelError> {
    let mut cfg = Config::new(plan.cfg.seed, 0, years, threads);
    // Seal often enough that a year's tail stays within the store's limit: thirty regions seal every fifty years.
    cfg.seal_every = (1_500 / (plan.graph.len() as u32).max(1)).clamp(1, 50);
    let world = World::run_on(cfg, graph(plan))?;
    let seats = seats(plan, &world);
    Ok((world, seats))
}

/// The roads: each edge of the plan's graph whose two ends are living seats, lower region first.
pub fn roads(plan: &Plan, seats: &[Seat]) -> Vec<(u16, u16)> {
    let living: BTreeMap<u16, ()> = seats.iter().filter(|s| s.fate == Fate::Living).map(|s| (s.region, ())).collect();
    let mut out = Vec::new();
    for (a, next) in plan.graph.iter().enumerate() {
        let a = a as u16;
        for &b in next {
            if a < b && living.contains_key(&a) && living.contains_key(&b) {
                out.push((a, b));
            }
        }
    }
    out
}

/// The text the game reads: the header, then one line a seat (`seat region x z fate people`), then one a road
/// (`road a b`). Plain integers and words, so a reader in any language is a few lines.
pub fn render(seats: &[Seat], roads: &[(u16, u16)]) -> String {
    let mut out = format!("{HEADER}\n");
    for s in seats {
        out.push_str(&format!("seat {} {} {} {} {}\n", s.region, s.x, s.z, s.fate.word(), s.people));
    }
    for (a, b) in roads {
        out.push_str(&format!("road {a} {b}\n"));
    }
    out
}

/// Reads [`render`]'s text back.
pub fn parse(text: &str) -> Result<(Vec<Seat>, Vec<(u16, u16)>), String> {
    let mut lines = text.lines();
    if lines.next() != Some(HEADER) {
        return Err(format!("not {HEADER}"));
    }
    let (mut seats, mut roads) = (Vec::new(), Vec::new());
    for (n, line) in lines.enumerate() {
        let f: Vec<&str> = line.split(' ').collect();
        let bad = || format!("line {}: {line}", n + 2);
        let int = |i: usize| f.get(i).and_then(|v| v.parse::<i64>().ok()).ok_or_else(bad);
        match f.first().copied() {
            Some("seat") if f.len() == 6 => seats.push(Seat {
                region: u16::try_from(int(1)?).map_err(|_| bad())?,
                x: int(2)?,
                z: int(3)?,
                fate: Fate::from_word(f[4]).ok_or_else(bad)?,
                people: u64::try_from(int(5)?).map_err(|_| bad())?,
            }),
            Some("road") if f.len() == 3 => roads.push((u16::try_from(int(1)?).map_err(|_| bad())?, u16::try_from(int(2)?).map_err(|_| bad())?)),
            _ => return Err(bad()),
        }
    }
    Ok((seats, roads))
}
