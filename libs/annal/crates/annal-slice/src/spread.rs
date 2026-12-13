//! The spread phase of a year: what moves between regions, read from the state the local phase left and written
//! in the lane of the region it reaches. The faith and the tales spread by the kernel; a sickness breaks out now and
//! then and spreads for a few years; settlers leave crowded places for empty or ruined neighbours, carrying their
//! culture; neighbouring cultures pull toward each other.

use crate::{ent, own, ratio, Heard, Region, World, COHORTS, FAITHS, FIGURES, SITES, STRATA, TALE_HOPS, TALE_LIFE, YEAR_DAYS};
use annal_det::{Stream, Value};
use annal_model::ModelError;
use annal_sim::proposal::{Cause, Lane};
use annal_sim::spread;
use annal_std_artifacts::Site;
use annal_std_demography::{migrate, sicken, People};
use annal_std_ecology::Land;
use annal_std_faith_tales::{self as tales, Distortion};

/// A sickness abroad: when it broke out, and the event that brought it to each region it reached.
#[derive(Clone, Debug)]
pub struct Outbreak {
    pub since: u32,
    pub at: Vec<Option<Cause>>,
}

/// Years a sickness keeps spreading.
const SICK_YEARS: u32 = 6;
/// Years a ruin stays empty before settlers may come.
const EMPTY_YEARS: u32 = 15;

/// Two regions at once, mutably.
fn pair(regions: &mut [Region], a: usize, b: usize) -> (&mut Region, &mut Region) {
    assert_ne!(a, b);
    if a < b {
        let (lo, hi) = regions.split_at_mut(b);
        (&mut lo[a], &mut hi[0])
    } else {
        let (lo, hi) = regions.split_at_mut(a);
        (&mut hi[0], &mut lo[b])
    }
}

impl World {
    pub(crate) fn spread(&mut self, year: u32) -> Result<Vec<Lane>, ModelError> {
        let (time, y) = (year * YEAR_DAYS, u64::from(year));
        let seed = self.cfg.seed;
        let mut lanes: Vec<Lane> = (0..self.cfg.regions).map(|r| Lane::new(u64::from(r))).collect();
        let schema = &self.schema;

        let aware: Vec<bool> = self.regions.iter().map(|r| r.converted.is_some()).collect();
        for (place, from) in spread::step(&self.graph, &aware, Stream::new(seed, 2 << 32), y, ratio(1, 6)) {
            let (to, src) = (place as usize, from as usize);
            let (Some(source), true) = (self.regions[src].converted, self.regions[to].living()) else { continue };
            let r = &mut self.regions[to];
            r.converted = Some(tales::convert(schema, &mut lanes[to], time, ent(FAITHS, 1), r.place, source)?);
            r.shrine_due = true;
        }

        let mut aware = vec![false; self.regions.len()];
        for tale in self.tales.iter_mut().filter(|t| year < t.year + TALE_LIFE) {
            aware.iter_mut().for_each(|a| *a = false);
            tale.places.iter().for_each(|&p| aware[p as usize] = true);
            let s = Stream::new(seed, 3 << 32).child(tale.named);
            for (place, from) in spread::step(&self.graph, &aware, s, y, ratio(1, 3)) {
                let (to, src) = (place as usize, from as usize);
                let heard = self.regions[src].tales[&tale.named];
                if heard.hops >= TALE_HOPS {
                    continue;
                }
                let r = &mut self.regions[to];
                let (true, Some(cohort)) = (r.living(), r.people.as_ref().map(|p| p.cohort)) else { continue };
                let value = tales::retell(&Value::Int(heard.value), &[Distortion::Shift(8)], ratio(1, 4), s.child(u64::from(place)), y);
                let Value::Int(n) = value else { unreachable!("a year stays a number") };
                let claim = tales::tell(schema, &mut lanes[to], time, tale.named, cohort, heard.property, value, heard.claim)?;
                r.tales.insert(tale.named, Heard { claim, value: n, hops: heard.hops + 1, property: heard.property });
                tale.places.push(place);
            }
        }

        // Sickness: an outbreak now and then in a living region, spreading for a few years.
        let sick = Stream::new(seed, 4 << 32);
        if self.outbreak.as_ref().is_some_and(|o| year >= o.since + SICK_YEARS) {
            self.outbreak = None;
        }
        if self.outbreak.is_none() && sick.chance(y, ratio(1, 150)) {
            let living: Vec<usize> = (0..self.regions.len()).filter(|&i| self.regions[i].living()).collect();
            if !living.is_empty() {
                let at = living[sick.child(1).below(y, living.len() as u64) as usize];
                let people = self.regions[at].people.as_mut().expect("living");
                let deaths = people.pool.count / 5;
                let (_, outbreak) = sicken(schema, &mut lanes[at], time, people, deaths, None)?;
                let mut reached = vec![None; self.regions.len()];
                reached[at] = Some(outbreak);
                self.outbreak = Some(Outbreak { since: year, at: reached });
            }
        } else if let Some(o) = &mut self.outbreak {
            let aware: Vec<bool> = o.at.iter().map(Option::is_some).collect();
            for (place, from) in spread::step(&self.graph, &aware, sick.child(2), y, ratio(1, 4)) {
                let r = &mut self.regions[place as usize];
                let (true, Some(source)) = (r.living(), o.at[from as usize]) else { continue };
                let people = r.people.as_mut().expect("living");
                let deaths = people.pool.count / 6;
                let (_, caught) = sicken(schema, &mut lanes[place as usize], time, people, deaths, Some(source))?;
                o.at[place as usize] = Some(caught);
            }
        }

        // Settlers: an empty or long-ruined region next to a crowded one is settled from it.
        let move_s = Stream::new(seed, 5 << 32);
        for to in 0..self.regions.len() {
            let empty = self.regions[to].people.is_none() || self.regions[to].ruined_at.is_some_and(|at| year >= at + EMPTY_YEARS);
            if !empty || !move_s.child(to as u64).chance(y, ratio(1, 8)) {
                continue;
            }
            let Some(&from) = self.graph.next[to].iter().find(|&&n| self.regions[n as usize].living() && self.regions[n as usize].people.as_ref().is_some_and(|p| p.pool.count >= 60)) else { continue };
            let (dest, src) = pair(&mut self.regions, to, from as usize);
            let lane = &mut lanes[to];
            let source = src.people.as_mut().expect("living");
            let fresh = dest.people.is_none();
            if fresh {
                dest.settled_at.get_or_insert(year);
                dest.people = Some(People::settle(schema, lane, time, dest.place, own(COHORTS, dest.index), own(FIGURES, dest.index), 0, vec![Cause::Seq(source.last.seq().expect("settled before the spread"))])?);
            }
            let settlers = source.pool.count / 4;
            let (_, came) = migrate(schema, lane, time, source, dest.people.as_mut().expect("settled"), settlers, vec![])?;
            if fresh {
                let site = Site::found(schema, lane, time, own(SITES, dest.index), dest.place, own(STRATA, dest.index), vec![came])?;
                dest.facts.push(site.founded);
                dest.site = Some(site);
                dest.land = Some(Land::wild(move_s.child(1_000 + to as u64), y));
            } else if let Some(site) = dest.site.as_mut() {
                site.reoccupy(schema, lane, time, came)?;
                if let (Some(land), Some(at)) = (dest.land.as_mut(), dest.ruined_at) {
                    land.left(year - at);
                }
            }
            dest.facts.extend(dest.site.as_ref().and_then(|s| s.open).map(|(_, laid)| laid));
            dest.ruined_at = None;
            dest.rebuild = None;
            if let Some(c) = &src.culture {
                dest.culture = Some(c.clone());
                annal_std_culture::name(schema, lane, time, c.id, own(SITES, dest.index), dest.next + 1, vec![came])?;
                dest.next += 1;
            }
        }

        // Contact: each living region's culture pulls toward its first living neighbour's.
        for i in 0..self.regions.len() {
            let Some(n) = self.graph.next[i].iter().copied().find(|&n| self.regions[n as usize].living()) else { continue };
            let Some(other) = self.regions[n as usize].culture.as_ref().map(|c| c.traits) else { continue };
            if let (true, Some(c)) = (self.regions[i].living(), self.regions[i].culture.as_mut()) {
                c.meet(&other);
            }
        }
        Ok(lanes)
    }
}
