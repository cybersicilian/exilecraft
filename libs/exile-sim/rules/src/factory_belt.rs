//! Create's mechanical belt in a line nobody is near (#2369, docs/plans/strategy.md § 3), graded up the power ladder
//! (Ian, 2026-12-05, docs/plans/belt-power.md, docs/plans/strategy.md § 3). Create's belt is the one belt at every
//! act. A belt is never rebuilt: it has two axes, each fitted in place so a re-fit keeps its cargo. Its [`Body`] is
//! what it carries and how fast it may run (kelp, brass-laced, steel mesh, sealed; #2392). Its grade is the part that
//! drives it, its [`Drive`]:
//!
//! - plain (Act 0): a shaft, at the RPM the stress network gave it;
//! - Mk1, the drive pulley (Act 3): a wire, with a speed setpoint 0-15 (the electric grid's verb, control);
//! - Mk2, the beam pulley (Act 7): a laser beam, with the same setpoint (the laser grid's verb, distance);
//! - Mk3, the Lumen (Act 9): a lens projecting a channel of hard light, with no belt body, bent by mirrors.
//!
//! The drive runs the belt up to its body's cap. A belt loads whole stacks from the store at its head (a funnel, a depot, a port, a pipe) and gives them to the
//! store at its tail; between the two they travel at the drive's speed, each a gap behind the one ahead, and back up
//! when the tail is full. A drive draws only from the grid it names, never converting (the motor and the receiver
//! stay the only converters); with no power or a setpoint of 0 the belt stops and holds what it carries. A Lumen whose
//! beam has been out for its flicker loses what it carries, unloaded as loaded. Stacks in transit are part of the
//! line's state, so loading the line hands them back where they stand. Pure and deterministic: a run cut at whole
//! steps (every slice of [`crate::simcore::clock::Pace`]) ends the same as one long run.

use super::Store;
use serde::{Deserialize, Serialize};

/// Create's belt speed: blocks a tick for each RPM of the shaft (`BeltBlockEntity`: speed / 480).
pub const BLOCKS_PER_TICK_PER_RPM: f64 = 1.0 / 480.0;
/// The gap a stack keeps from the one ahead of it on a belt, in blocks.
pub const SPACING: f64 = 1.0;
/// Create's longest belt, in blocks; a pulley grade keeps the belt's length.
pub const BELT_REACH: u32 = 20;
/// The RPM a drive or beam pulley runs its belt at with its setpoint full.
pub const FULL_RPM: f64 = 256.0;
/// The highest setpoint a wiring or redstone signal gives.
pub const SETPOINT_FULL: u8 = 15;
/// The Lumen's sprint, about 5.6 blocks a second, for everything it carries.
pub const LENS_SPEED: f64 = 5.6 / 20.0;
/// A lumen's reach from its lens before any mirror, in blocks.
pub const LENS_REACH: u32 = 32;
/// Ticks a lumen flickers with its beam out before it goes out and drops what it carries (two seconds).
pub const FLICKER_TICKS: i64 = 40;

/// A belt's body, the axis of what it carries (Ian by card, #2392). The Lumen has none: its light is the body.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum Body {
    /// Act 0: carries in a line, one item at a time, up to 64 RPM.
    Kelp,
    /// Act 2: up to 128 RPM; splits along tunnels stay even (the game's, not the engine's).
    BrassLaced,
    /// Act 4: up to 256 RPM, and full stacks (and packages).
    SteelMesh,
    /// Act 7: the steel mesh's, and its cargo stays clean for a clean room.
    Sealed,
}

impl Body {
    pub const ALL: [Body; 4] = [Body::Kelp, Body::BrassLaced, Body::SteelMesh, Body::Sealed];

    pub const fn act(self) -> u8 {
        match self {
            Body::Kelp => 0,
            Body::BrassLaced => 2,
            Body::SteelMesh => 4,
            Body::Sealed => 7,
        }
    }

    /// The fastest the body lets its drive run it, in RPM.
    pub const fn cap_rpm(self) -> f64 {
        match self {
            Body::Kelp => 64.0,
            Body::BrassLaced => 128.0,
            Body::SteelMesh | Body::Sealed => 256.0,
        }
    }

    /// Whether a slot carries a funnel's whole stack, or one item.
    pub const fn full_stacks(self) -> bool {
        matches!(self, Body::SteelMesh | Body::Sealed)
    }
}

/// A belt's grade, as the power ladder brings it.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum Grade {
    Plain,
    Mk1,
    Mk2,
    Mk3,
}

impl Grade {
    pub const ALL: [Grade; 4] = [Grade::Plain, Grade::Mk1, Grade::Mk2, Grade::Mk3];

    /// The act the grade arrives at, with its grid: rotation, electricity, laser, hard light.
    pub const fn act(self) -> u8 {
        match self {
            Grade::Plain => 0,
            Grade::Mk1 => 3,
            Grade::Mk2 => 7,
            Grade::Mk3 => 9,
        }
    }
}

/// What drives a belt. `power` names the line's store for the drive's grid (energy, not whole), and `draw` is what the
/// drive was measured to take from it a tick at full speed.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case", tag = "kind")]
pub enum Drive {
    /// A plain belt on its shaft: its speed is the shaft's.
    Shaft { rpm: f64 },
    /// The drive pulley, from a wire; speed and draw scale with the setpoint.
    Wire { power: usize, draw: f64, setpoint: u8 },
    /// The beam pulley, from a laser beam; speed and draw scale with the setpoint.
    Beam { power: usize, draw: f64, setpoint: u8 },
    /// The Lumen Lens: a fixed sprint and draw, turned by `hops` mirrors, flowing back toward the lens if `reversed`.
    Lens { power: usize, draw: f64, hops: u8, reversed: bool },
}

impl Drive {
    pub fn grade(&self) -> Grade {
        match self {
            Drive::Shaft { .. } => Grade::Plain,
            Drive::Wire { .. } => Grade::Mk1,
            Drive::Beam { .. } => Grade::Mk2,
            Drive::Lens { .. } => Grade::Mk3,
        }
    }

    /// The share of full speed a pulley runs at: its setpoint, no faster than its body allows.
    fn share(&self, body: Option<Body>) -> f64 {
        let cap = body.map_or(1.0, |b| b.cap_rpm() / FULL_RPM);
        match self {
            Drive::Wire { setpoint, .. } | Drive::Beam { setpoint, .. } => share(*setpoint).min(cap),
            _ => cap,
        }
    }

    /// Blocks a stack travels in a tick while powered, on a belt of `body`.
    pub fn speed(&self, body: Option<Body>) -> f64 {
        match self {
            Drive::Shaft { rpm } => rpm.abs().min(body.map_or(FULL_RPM, Body::cap_rpm)) * BLOCKS_PER_TICK_PER_RPM,
            Drive::Wire { .. } | Drive::Beam { .. } => FULL_RPM * BLOCKS_PER_TICK_PER_RPM * self.share(body),
            Drive::Lens { .. } => LENS_SPEED,
        }
    }

    /// The grid store it draws from and how much a tick at the speed it runs (its setpoint, capped by its body); a
    /// shaft's power is the stress network's.
    pub fn demand(&self, body: Option<Body>) -> Option<(usize, f64)> {
        match self {
            Drive::Shaft { .. } => None,
            Drive::Wire { power, draw, .. } | Drive::Beam { power, draw, .. } => Some((*power, draw * self.share(body))),
            Drive::Lens { power, draw, .. } => Some((*power, *draw)),
        }
    }

    /// The gap a stack keeps from the one ahead: a block on a belt; on a lumen, closer, so its items move as fast as a
    /// full-speed belt's (the Lumen sprints slower than a belt runs).
    pub fn spacing(&self) -> f64 {
        match self {
            Drive::Lens { .. } => SPACING * LENS_SPEED / (FULL_RPM * BLOCKS_PER_TICK_PER_RPM),
            _ => SPACING,
        }
    }

    /// The longest it may run: Create's belt length, or the lens's reach less a quarter of what remains at each mirror.
    pub fn reach(&self) -> u32 {
        match self {
            Drive::Lens { hops, .. } => (0..*hops).fold(LENS_REACH, |r, _| r - r / 4),
            _ => BELT_REACH,
        }
    }
}

fn share(setpoint: u8) -> f64 {
    f64::from(setpoint.min(SETPOINT_FULL)) / f64::from(SETPOINT_FULL)
}

/// One stack in transit: how many (items, or mB of a fluid or gas), and how far along it is from the head, in blocks.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Parcel {
    pub count: u32,
    pub at: f64,
}

/// One good a belt carries from the store at its head to the store at its tail, the stack its head takes at once,
/// and what is in transit (nearest the tail first). A Create belt has one lane of items; a lumen carries items,
/// fluids and gases at once, a lane each (creatures ride it only while loaded, so never here).
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Lane {
    pub from: usize,
    pub to: usize,
    pub stack: u32,
    #[serde(default)]
    pub carried: Vec<Parcel>,
}

/// A belt as the game measured it: its length in blocks, its body (none for a lumen), its drive, its lanes, and how
/// long a lumen's beam has been out.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Belt {
    pub id: String,
    pub length: u32,
    #[serde(default)]
    pub body: Option<Body>,
    pub drive: Drive,
    pub lanes: Vec<Lane>,
    #[serde(default)]
    pub dark: i64,
}

impl Belt {
    pub fn grade(&self) -> Grade {
        self.drive.grade()
    }

    /// Items (or mB) in transit on every lane.
    pub fn load(&self) -> u64 {
        self.lanes.iter().flat_map(|l| &l.carried).map(|p| u64::from(p.count)).sum()
    }

    /// Whether the belt fits its line and its grade.
    pub fn check(&self, stores: &[Store]) -> Result<(), String> {
        let id = &self.id;
        let lens = matches!(self.drive, Drive::Lens { .. });
        if self.lanes.is_empty() || (!lens && self.lanes.len() > 1) {
            return Err(format!("belt {id}: a belt carries one lane of items, a lumen one lane per good"));
        }
        if lens == self.body.is_some() {
            return Err(format!("belt {id}: a belt has a body and a lumen has none"));
        }
        if self.length == 0 || self.length > self.drive.reach() {
            return Err(format!("belt {id} is {} blocks; a {:?} reaches 1 to {}", self.length, self.grade(), self.drive.reach()));
        }
        match &self.drive {
            Drive::Shaft { rpm } if !rpm.is_finite() => return Err(format!("belt {id} has no sound RPM")),
            Drive::Wire { power, draw, .. } | Drive::Beam { power, draw, .. } | Drive::Lens { power, draw, .. }
                if !stores.get(*power).is_some_and(|s| !s.whole) || !draw.is_finite() || *draw < 0.0 =>
            {
                return Err(format!("belt {id}'s drive must draw from an energy store"));
            }
            _ => {}
        }
        let mut goods = vec![];
        for lane in &self.lanes {
            let (Some(a), Some(b)) = (stores.get(lane.from), stores.get(lane.to)) else {
                return Err(format!("belt {id} names a store the line doesn't have"));
            };
            if lane.from == lane.to || !a.whole || !b.whole || a.good != b.good || lane.stack == 0 || goods.contains(&&a.good) {
                return Err(format!("belt {id}: each lane carries one whole good of its own between two stores"));
            }
            goods.push(&a.good);
            let gap = self.drive.spacing();
            let ordered = lane.carried.windows(2).all(|w| w[1].at <= w[0].at - gap + 1e-9);
            if !ordered || lane.carried.iter().any(|p| p.count == 0 || !(0.0..=f64::from(self.length)).contains(&p.at)) {
                return Err(format!("belt {id} carries stacks out of order or off the belt"));
            }
        }
        Ok(())
    }

    /// One step of `dt` ticks: the drive takes its power and runs as many of the ticks as it got power for, then every
    /// lane moves, hands on at its tail and loads at its head. A lumen dark through its flicker drops its cargo.
    pub fn step(&mut self, stores: &mut [Store], dt: i64) {
        let dt = dt.max(0);
        let mut ticks = dt as f64;
        if let Some((power, per_tick)) = self.drive.demand(self.body) {
            let need = per_tick * ticks;
            if need > 0.0 {
                let grid = &mut stores[power];
                let got = need.min(grid.amount.max(0.0));
                grid.amount -= got;
                ticks *= got / need;
            }
        }
        if let Drive::Lens { .. } = self.drive {
            self.dark = if ticks >= dt as f64 { 0 } else { self.dark + dt };
            if self.dark >= FLICKER_TICKS {
                self.lanes.iter_mut().for_each(|l| l.carried.clear());
            }
        }
        let run = self.drive.speed(self.body) * ticks;
        if run <= 0.0 {
            return;
        }
        let reversed = matches!(self.drive, Drive::Lens { reversed: true, .. });
        let (end, gap) = (f64::from(self.length), self.drive.spacing());
        let one_at_a_time = self.body.is_some_and(|b| !b.full_stacks());
        for lane in &mut self.lanes {
            let (head, tail) = if reversed { (lane.to, lane.from) } else { (lane.from, lane.to) };
            let stack = if one_at_a_time { 1 } else { lane.stack };
            lane.step(stores, head, tail, run, end, gap, stack);
        }
    }
}

impl Lane {
    #[allow(clippy::too_many_arguments)]
    fn step(&mut self, stores: &mut [Store], head: usize, tail: usize, run: f64, end: f64, gap: f64, stack: u32) {
        // Front to back: each stack moves up to the tail or a gap behind the one still ahead of it; one reaching the
        // tail goes into its store as far as there is room, and once wholly in, frees the way for the next.
        let out = &mut stores[tail];
        let mut limit = end;
        let mut kept = Vec::with_capacity(self.carried.len());
        for mut p in self.carried.drain(..) {
            p.at = (p.at + run).min(limit);
            if p.at >= end {
                let room = (out.capacity - out.amount).max(0.0).floor() as u32;
                let n = p.count.min(room);
                out.amount += f64::from(n);
                p.count -= n;
                if p.count == 0 {
                    continue;
                }
            }
            limit = p.at - gap;
            kept.push(p);
        }
        self.carried = kept;
        let src = &mut stores[head];
        // The first stack loaded this step has travelled at most this step's run; each next one a gap behind it.
        let mut at = self.carried.last().map_or(end, |p| p.at - gap).min(run);
        while at >= 0.0 && src.amount >= 1.0 {
            let n = stack.min(src.amount.floor() as u32);
            src.amount -= f64::from(n);
            self.carried.push(Parcel { count: n, at });
            at -= gap;
        }
    }
}

#[cfg(test)]
#[path = "factory_belt_tests.rs"]
mod tests;
