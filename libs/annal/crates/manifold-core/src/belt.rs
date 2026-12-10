//! A conveyor in a line nobody is near: whole stacks loaded from the store at its head, carried a gap apart at the
//! drive's speed, given to the store at its tail, backing up when the tail is full. Stacks in transit are part of
//! the line's state, so a line handed back has them where they stand.
//!
//! The record is general: a length, a speed, a gap, lanes, and optionally a draw on an energy store and a rule for
//! dropping the cargo when the power has been out too long. What a game calls its belts (bodies, pulleys, beams of
//! light, their speed caps and reach) is the adapter's to turn into these numbers; a part re-fitted in place changes
//! the numbers and keeps the cargo.
//!
//! Positions are Q32.32 blocks from the head. Power is taken in whole ticks: a belt with power for 7 of a step's 20
//! ticks moves 7 ticks' worth. Nothing is made: every item a lane takes from its head is on the lane, in its tail
//! store, or counted in [`Belt::dropped`].

use crate::line::{take_have, Store};
use annal_det::Fix;

const ONE: i128 = 1 << 32;

/// One stack in transit: how many (items, or millibuckets), and how far along it is from the head, in blocks.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Parcel {
    pub count: u32,
    pub at: Fix,
}

/// One good a belt carries from one store to another, the stack its head takes at once, and what is in transit,
/// nearest the tail first.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Lane {
    pub from: u32,
    pub to: u32,
    pub stack: u32,
    pub carried: Vec<Parcel>,
}

/// What a drive takes from an energy store for each tick it runs, with the energy taken and not yet used (always
/// below one unit).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Draw {
    pub store: u32,
    pub per_tick: Fix,
    pub charge: Fix,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Belt {
    pub kind: u32,
    /// Blocks from head to tail.
    pub length: u32,
    /// Blocks a stack travels in a tick while the belt runs. Zero is a stopped belt, which draws nothing.
    pub speed: Fix,
    /// Blocks a stack keeps from the one ahead.
    pub gap: Fix,
    /// Running tail to head: every lane's `to` is loaded from and its `from` given to.
    pub reversed: bool,
    /// `None` for a belt whose power is not the line's to count (a shaft).
    pub draw: Option<Draw>,
    /// Ticks without full power after which the cargo is dropped; zero for a belt that holds it.
    pub drops_after: u32,
    /// Ticks since the belt last had full power, counted only when `drops_after` is set.
    pub dark: u32,
    /// Everything dropped so far, in items.
    pub dropped: u64,
    pub lanes: Vec<Lane>,
}

impl Belt {
    /// A belt that holds its cargo and draws nothing, with one lane.
    pub fn new(kind: u32, length: u32, speed: Fix, lane: Lane) -> Belt {
        Belt { kind, length, speed, gap: Fix::ONE, reversed: false, draw: None, drops_after: 0, dark: 0, dropped: 0, lanes: vec![lane] }
    }

    /// Items in transit on every lane.
    pub fn load(&self) -> u64 {
        self.lanes.iter().flat_map(|l| &l.carried).map(|p| u64::from(p.count)).sum()
    }

    /// Whether the belt fits its line: each lane carries one matter good of its own between two stores of it, in
    /// order and on the belt, and the drive draws from an energy store.
    pub fn sound(&self, stores: &[Store]) -> bool {
        let end = i64::from(self.length) << 32;
        let store = |i: u32| stores.get(i as usize);
        let draw_ok = self.draw.is_none_or(|d| {
            store(d.store).is_some_and(|s| !s.matter) && d.per_tick >= Fix::ZERO && d.charge >= Fix::ZERO && d.charge < Fix::ONE
        });
        let lane_ok = |(i, lane): (usize, &Lane)| {
            let (Some(a), Some(b)) = (store(lane.from), store(lane.to)) else { return false };
            let own = self.lanes[..i].iter().all(|l| store(l.from).is_some_and(|s| s.good != a.good));
            let ordered = lane.carried.windows(2).all(|w| w[1].at.raw() <= w[0].at.raw() - self.gap.raw());
            let on = lane.carried.iter().all(|p| p.count > 0 && (0..=end).contains(&p.at.raw()));
            lane.from != lane.to && a.matter && b.matter && a.good == b.good && lane.stack > 0 && own && ordered && on
        };
        self.length > 0 && self.length <= 1 << 20 && self.speed >= Fix::ZERO && self.gap > Fix::ZERO && draw_ok && !self.lanes.is_empty() && self.lanes.iter().enumerate().all(lane_ok)
    }

    /// One step of `dt` ticks: the drive takes its power and runs the whole ticks it got power for, then every lane
    /// moves, gives at its tail and loads at its head. A belt dark through `drops_after` drops what it carries.
    pub fn step(&mut self, stores: &mut [Store], dt: u32) {
        let mut ticks = i128::from(dt);
        if let Some(d) = self.draw.as_mut().filter(|d| d.per_tick > Fix::ZERO) {
            if self.speed > Fix::ZERO {
                let grid = &mut stores[d.store as usize];
                let rate = i128::from(d.per_tick.raw());
                ticks = ticks.min(take_have(d.charge, grid) / rate);
                let short = rate * ticks - i128::from(d.charge.raw());
                let pull = if short <= 0 { 0 } else { (short + ONE - 1) >> 32 };
                grid.amount -= pull as i64;
                d.charge = Fix::from_raw(((pull << 32) - short) as i64);
            }
        }
        if self.drops_after > 0 {
            self.dark = if ticks == i128::from(dt) { 0 } else { self.dark.saturating_add(dt) };
            if self.dark >= self.drops_after {
                self.dropped += self.load();
                self.lanes.iter_mut().for_each(|l| l.carried.clear());
            }
        }
        let run = i128::from(self.speed.raw()) * ticks;
        if run <= 0 {
            return;
        }
        let (end, gap) = (i128::from(self.length) << 32, i128::from(self.gap.raw()));
        for lane in &mut self.lanes {
            let (head, tail) = if self.reversed { (lane.to, lane.from) } else { (lane.from, lane.to) };
            lane.step(stores, head as usize, tail as usize, run, end, gap);
        }
    }
}

impl Lane {
    pub fn new(from: u32, to: u32, stack: u32) -> Lane {
        Lane { from, to, stack, carried: Vec::new() }
    }

    fn step(&mut self, stores: &mut [Store], head: usize, tail: usize, run: i128, end: i128, gap: i128) {
        // Front to back: each stack moves up to the tail or a gap behind the one still ahead of it; one reaching the
        // tail goes into its store as far as there is room, and once wholly in, frees the way for the next.
        let out = &mut stores[tail];
        let mut limit = end;
        let mut kept = Vec::with_capacity(self.carried.len());
        for mut p in self.carried.drain(..) {
            let at = (i128::from(p.at.raw()) + run).min(limit);
            if at >= end {
                let n = i64::from(p.count).min((out.capacity - out.amount).max(0));
                out.amount += n;
                p.count -= n as u32;
                if p.count == 0 {
                    continue;
                }
            }
            p.at = Fix::from_raw(at as i64);
            limit = at - gap;
            kept.push(p);
        }
        self.carried = kept;
        let src = &mut stores[head];
        // The first stack loaded this step has travelled at most this step's run; each next one a gap behind it.
        let mut at = self.carried.last().map_or(end, |p| i128::from(p.at.raw()) - gap).min(run);
        while at >= 0 && src.amount >= 1 {
            let n = i64::from(self.stack).min(src.amount);
            src.amount -= n;
            self.carried.push(Parcel { count: n as u32, at: Fix::from_raw(at as i64) });
            at -= gap;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::line::{Flow, Line, Stage};
    use crate::sample;

    const BIG: i64 = 1_000_000_000;

    fn rpm(n: i64) -> Fix {
        // The old rule's belt: a block a tick for every 480 RPM.
        Fix::ratio(n, 480).unwrap()
    }

    fn store(good: u32, amount: i64, capacity: i64, matter: bool) -> Store {
        Store { good, amount, capacity, matter }
    }

    /// Stores 0 and 1: a chest at the head, a depot at the tail; store 2: the drive's grid.
    fn haul(speed: Fix, length: u32, stack: u32, ore: i64, room: i64, energy: i64) -> Line {
        let stores = vec![store(1, ore, BIG, true), store(1, 0, room, true), store(9, energy, 1_000 * BIG, false)];
        let line = Line { stores, belts: vec![Belt::new(0, length, speed, Lane::new(0, 1, stack))], ..Line::default() };
        line.check().unwrap();
        line
    }

    fn powered(mut line: Line, per_tick: i64) -> Line {
        line.belts[0].draw = Some(Draw { store: 2, per_tick: Fix::from_int(per_tick as i32), charge: Fix::ZERO });
        line.check().unwrap();
        line
    }

    /// Every item of `good`: in stores, on belts, dropped.
    fn all(line: &Line, good: u32) -> i128 {
        (line.held(good) >> 32) + line.belts.iter().map(|b| i128::from(b.dropped)).sum::<i128>()
    }

    #[test]
    fn the_first_stack_arrives_after_the_haul_and_then_one_a_block() {
        // 48 RPM is a tenth of a block a tick: a 20-block belt takes 200 ticks end to end.
        let mut l = haul(rpm(48), 20, 1, 1_000, BIG, 0);
        l.advance(180);
        assert_eq!(l.stores[1].amount, 0, "nothing has reached the tail yet");
        l.advance(240);
        assert!(l.stores[1].amount >= 1, "the first stack is in");
        let before = l.stores[1].amount;
        l.advance(240 + 2_000);
        let got = l.stores[1].amount - before;
        assert!((got - 200).abs() <= 2, "a block apart at a tenth of a block a tick: one every ten ticks, got {got}");
        assert_eq!(all(&l, 1), 1_000, "no item made or lost");
    }

    #[test]
    fn one_at_a_time_then_stacks_and_a_refit_keeps_the_cargo() {
        let mut l = haul(rpm(64), 20, 1, 10_000, BIG, 0);
        l.advance(400);
        assert!(l.belts[0].lanes[0].carried.iter().all(|p| p.count == 1));
        let (load, slow) = (l.belts[0].load(), l.stores[1].amount);
        // Re-fitted in place: four times the speed, stacks of sixteen.
        l.belts[0].speed = rpm(256);
        l.belts[0].lanes[0].stack = 16;
        l.check().unwrap();
        assert_eq!(l.belts[0].load(), load, "the cargo stays");
        l.advance(800);
        assert!(l.stores[1].amount - slow > 40 * slow, "{} then {}", slow, l.stores[1].amount);
        assert_eq!(all(&l, 1), 10_000);
    }

    #[test]
    fn stacks_ride_whole_and_the_speed_sets_the_pace() {
        let (mut slow, mut fast) = (haul(rpm(24), 20, 16, 1_000_000, BIG, 0), haul(rpm(96), 20, 16, 1_000_000, BIG, 0));
        slow.advance(24_000);
        fast.advance(24_000);
        assert_eq!(slow.stores[1].amount % 16, 0, "whole stacks of sixteen");
        let ratio = fast.stores[1].amount * 100 / slow.stores[1].amount;
        assert!((390..=410).contains(&ratio), "four times the speed, four times the items: {ratio}%");
    }

    #[test]
    fn a_full_tail_backs_the_belt_up_and_the_head_stops_loading() {
        let mut l = haul(rpm(96), 8, 4, 1_000, 10, 0);
        l.advance(24_000);
        assert_eq!(l.stores[1].amount, 10, "the depot is full");
        let lane = &l.belts[0].lanes[0];
        assert_eq!(lane.carried.len(), 9, "eight blocks hold nine stacks a block apart, end to end");
        assert_eq!(lane.carried[0].count, 2, "the front stack gave what fitted and waits with the rest");
        assert_eq!(all(&l, 1), 1_000);
        l.check().unwrap();
        l.stores[1].amount = 0;
        l.advance(24_400);
        assert_eq!(l.stores[1].amount, 10, "emptied, the depot fills again from the belt");
    }

    #[test]
    fn the_draw_follows_the_ticks_run_and_a_stopped_belt_draws_nothing() {
        let mut full = powered(haul(rpm(256), 20, 1, 1_000_000, BIG, BIG), 3);
        full.advance(24_000);
        assert_eq!(BIG - full.stores[2].amount, 3 * 24_000, "full speed draws its full measure");
        let mut stopped = full.clone();
        let (load, energy) = (stopped.belts[0].load(), stopped.stores[2].amount);
        stopped.belts[0].speed = Fix::ZERO;
        stopped.advance(48_000);
        assert_eq!((stopped.belts[0].load(), stopped.stores[2].amount), (load, energy), "stopped: items held, nothing drawn");
    }

    #[test]
    fn a_belt_without_power_stops_and_holds_until_the_grid_is_fed() {
        let mut l = powered(haul(rpm(256), 20, 1, 1_000, BIG, 100 * 607), 100);
        l.advance(4_000);
        let (held, got) = (l.belts[0].load(), l.stores[1].amount);
        assert!(held > 0 && got > 0, "it ran on what the grid held, then stopped with items on it");
        assert_eq!(l.stores[2].amount, 0, "607 ticks' worth: the last step ran 7 of its 20 ticks");
        l.advance(8_000);
        assert_eq!((l.belts[0].load(), l.stores[1].amount), (held, got), "no power: nothing moves, nothing is lost");
        l.stores[2].amount = BIG;
        l.advance(30_000);
        assert_eq!(l.stores[1].amount, 1_000, "fed again, it delivers everything");
    }

    /// A belt of light carrying ore and water together: stores 0-1 ore, 2-3 water, 4 the beam's grid.
    fn light(beam: i64, reversed: bool) -> Line {
        let stores = vec![store(1, 500, BIG, true), store(1, 0, BIG, true), store(2, 50_000, BIG, true), store(2, 0, BIG, true), store(9, beam, 1_000 * BIG, false)];
        let belt = Belt {
            gap: Fix::ratio(21, 40).unwrap(),
            reversed,
            draw: Some(Draw { store: 4, per_tick: Fix::from_int(100), charge: Fix::ZERO }),
            drops_after: 40,
            lanes: vec![Lane::new(0, 1, 8), Lane::new(2, 3, 250)],
            ..Belt::new(3, 24, Fix::ratio(7, 25).unwrap(), Lane::new(0, 1, 8))
        };
        let line = Line { stores, belts: vec![belt], ..Line::default() };
        line.check().unwrap();
        line
    }

    #[test]
    fn two_lanes_carry_two_goods_at_once_either_way() {
        let mut l = light(BIG, false);
        l.advance(24_000);
        assert_eq!((l.stores[1].amount, l.stores[3].amount, l.belts[0].dark), (500, 50_000, 0));
        let mut back = light(BIG, true);
        back.stores.swap(0, 1);
        back.stores.swap(2, 3);
        back.advance(24_000);
        assert_eq!((back.stores[0].amount, back.stores[2].amount), (500, 50_000), "reversed, it flows tail to head");
    }

    #[test]
    fn a_belt_dark_past_its_limit_drops_its_cargo_and_the_count_is_kept() {
        // Enough beam for 300 ticks: cargo is in transit when it goes out.
        let mut l = light(100 * 300, false);
        l.advance(300);
        assert!(l.belts[0].load() > 0, "cargo in transit");
        l.advance(320);
        assert!(l.belts[0].load() > 0, "one dark step: still held");
        l.advance(400);
        assert_eq!(l.belts[0].load(), 0, "out: what it carried is dropped");
        assert!(l.belts[0].dropped > 0);
        assert_eq!(all(&l, 1) + all(&l, 2) - i128::from(l.belts[0].dropped), 50_500, "and counted");
        l.advance(4_000);
        assert_eq!(l.belts[0].load(), 0, "dark, it takes nothing on");
    }

    #[test]
    fn a_belt_feeds_a_stage_in_the_same_line() {
        let mut l = haul(rpm(64), 12, 1, 500, 8, 0);
        l.stores.push(store(5, 0, BIG, true));
        let per_tick = Fix::ratio(1, 16).unwrap();
        l.stages.push(Stage::new(0, vec![Flow { store: 1, per_tick }], vec![Flow { store: 3, per_tick }]));
        l.check().unwrap();
        l.advance(24_000);
        assert_eq!(l.stores[3].amount, 500, "every ore hauled and smelted");
    }

    #[test]
    fn a_belt_that_does_not_fit_its_line_is_refused() {
        let ok = haul(rpm(32), 10, 1, 0, 9, 0);
        let refused = |change: fn(&mut Line)| {
            let mut l = ok.clone();
            change(&mut l);
            l.check().is_err()
        };
        assert!(refused(|l| l.stores[1].good = 4), "two goods on one lane");
        assert!(refused(|l| l.belts[0].lanes.push(Lane::new(0, 1, 1))), "two lanes of one good");
        assert!(refused(|l| l.belts[0].length = 0));
        assert!(refused(|l| l.belts[0].gap = Fix::ZERO));
        assert!(refused(|l| l.belts[0].lanes[0].to = 0));
        assert!(refused(|l| l.belts[0].lanes[0].to = 2), "a lane into the grid");
        assert!(refused(|l| l.belts[0].draw = Some(Draw { store: 0, per_tick: Fix::ONE, charge: Fix::ZERO })), "power from a chest");
        assert!(refused(|l| l.belts[0].lanes[0].carried = vec![Parcel { count: 1, at: Fix::from_int(3) }, Parcel { count: 1, at: Fix::from_int(3) }]));
        assert!(refused(|l| l.belts[0].lanes[0].carried = vec![Parcel { count: 1, at: Fix::from_int(11) }]), "off the belt");
    }

    /// 300 seeded belt lines, stepped at every step length. As sampled (some feed a machine) the line stays sound;
    /// with the machines taken out, every good is still all there: in a store, on a belt or counted as dropped.
    #[test]
    fn no_step_breaks_a_belt_line_or_loses_count_of_an_item() {
        for seed in 0..300u64 {
            let sampled = sample::belt_line(seed);
            sampled.check().unwrap_or_else(|e| panic!("seed {seed}: {e:?}"));
            let mut hauling = sampled.clone();
            hauling.stages.retain(|st| !st.takes.iter().any(|f| hauling.stores[f.store as usize].matter));
            let goods: Vec<u32> = sampled.belts.iter().flat_map(|b| &b.lanes).map(|l| sampled.stores[l.from as usize].good).collect();
            let count = |line: &Line| goods.iter().map(|g| line.held(*g) >> 32).sum::<i128>() + line.belts.iter().map(|b| i128::from(b.dropped)).sum::<i128>();
            let before = count(&hauling);
            for mut line in [sampled, hauling] {
                for _ in 0..250 {
                    line.step(1 + (seed % 20) as u32);
                    line.check().unwrap_or_else(|e| panic!("seed {seed} at {}: {e:?}", line.time));
                }
                if line.stages.iter().all(|st| st.takes.is_empty()) {
                    assert_eq!(count(&line), before, "seed {seed}");
                }
            }
        }
    }
}
