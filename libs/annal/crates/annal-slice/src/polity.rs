//! The polity phase of a year (U9): every living place belongs to a polity, which taxes its people and pays for the
//! hungry's grain. A polity in debt borrows from the richest other; a loan falls due ten years on and is repaid or
//! defaulted on, and a lender defaulted on goes to war for it, the war's first cause the default. In war the
//! attacker campaigns along the crossings (U10, the conflict pack), taking places by battle, until its army tires or
//! breaks, peace comes, or one side has nothing left.
//!
//! Each polity has a court (#3208): a ruler, crowned when the polity forms. A ruler who loses a place in war or
//! defaults on a loan gives the court a grievance, and a plot may be hatched over it; a plot that strikes crowns its
//! plotter, one found out crowns nobody. Rulers die and heirs follow them.
//!
//! Every event of the phase goes in one lane, the first region's: the realm's state crosses regions, so the phase is
//! one piece of work, after the local and spread phases have been written.

use crate::{ent, World, ARMIES, POLITIES, RULERS, YEAR_DAYS};
use annal_det::{Fix, Stream};
use annal_model::ModelError;
use annal_sim::proposal::Lane;
use annal_std_economy as econ;
use annal_std_conflict::{Campaign, Season};
use annal_std_kin_polity::court::{Court, OVER_DEBT, OVER_DEFEAT};
use annal_std_kin_polity::{war_year, Polity, FOR_BORDER, FOR_DEFAULT};

/// Years until a loan falls due.
pub const LOAN_YEARS: u32 = 10;
/// What rebuilding a burned site costs its polity.
pub const REBUILD: i64 = 80;
/// The fewest years a war lasts.
pub const WAR_YEARS: u32 = 3;
/// A polity holding more places than this may lose one to secession: a chance of one in `SECEDE_ODDS` a place a year.
pub const SECEDE_ABOVE: usize = 4;
pub const SECEDE_ODDS: i64 = 120;
/// A polity at peace looks for a border war with a chance of one in this a year.
pub const BORDER_ODDS: i64 = 40;

impl World {
    /// People in a polity's living places.
    fn strength(&self, id: u64) -> u64 {
        self.realm.polities.get(&id).map_or(0, |p| p.places.iter().filter_map(|&pl| self.regions[pl as usize].people.as_ref().filter(|_| self.regions[pl as usize].living())).map(|pe| pe.pool.total()).sum())
    }

    pub(crate) fn polities(&mut self, year: u32) -> Result<(), ModelError> {
        let (time, y) = (year * YEAR_DAYS, u64::from(year));
        let s = Stream::new(self.cfg.seed, 5 << 32);
        let mut lane = Lane::new(0);
        let schema = &self.schema;

        // A living place nobody holds founds a polity of its own.
        let unheld: Vec<(u32, u64, annal_sim::proposal::Cause)> = self.regions.iter().filter(|r| r.living() && !self.realm.holder.contains_key(&r.index)).map(|r| (r.index, r.place, r.people.as_ref().expect("living").last)).collect();
        for (index, place, last) in unheld {
            self.realm.add(Polity::form(schema, &mut lane, time, ent(POLITIES, u64::from(index)), index, place, vec![last])?);
        }

        // Taxes in; grain for the hungry, rebuilding what burned and the court's spending out.
        for p in self.realm.polities.values_mut() {
            for &pl in &p.places {
                let r = &self.regions[pl as usize];
                if let (true, Some(people)) = (r.living(), r.people.as_ref()) {
                    p.treasury += (people.pool.count / 20) as i64 - 3 * r.hungry as i64 - if r.rebuild.is_some() { REBUILD } else { 0 };
                }
            }
            p.treasury -= (p.treasury - 100).max(0) / 5;
        }

        // Loans fall due: repaid, or defaulted on and fought over.
        let (due, later): (Vec<econ::Loan>, Vec<econ::Loan>) = self.loans.drain(..).partition(|l| l.due <= year);
        self.loans = later;
        for loan in due {
            let Some(treasury) = self.realm.polities.get(&loan.borrower).map(|p| p.treasury) else { continue };
            let can_pay = treasury >= loan.owed as i64;
            let closed = econ::settle(schema, &mut lane, time, &loan, can_pay, vec![])?;
            if can_pay {
                self.realm.polities.get_mut(&loan.borrower).expect("present").treasury -= loan.owed as i64;
                if let Some(l) = self.realm.polities.get_mut(&loan.lender) {
                    l.treasury += loan.owed as i64;
                }
            } else {
                if let Some(court) = self.courts.get_mut(&loan.borrower) {
                    court.aggrieve(OVER_DEBT, closed);
                }
                if self.realm.polities.contains_key(&loan.lender) {
                    self.realm.declare(schema, &mut lane, time, year, loan.lender, loan.borrower, FOR_DEFAULT, closed)?;
                }
            }
        }

        // A polity in debt borrows from the richest other that can spare twice the need.
        let ids: Vec<u64> = self.realm.polities.keys().copied().collect();
        for &id in &ids {
            let treasury = self.realm.polities[&id].treasury;
            if treasury >= 0 || self.loans.iter().any(|l| l.borrower == id) {
                continue;
            }
            let need = (-treasury + 20) as u64;
            let lender = self.realm.polities.values().filter(|p| p.id != id && p.treasury >= 2 * need as i64).max_by_key(|p| (p.treasury, std::cmp::Reverse(p.id))).map(|p| p.id);
            if let Some(lender) = lender {
                let cause = self.realm.polities[&id].formed;
                self.loans.push(econ::lend(schema, &mut lane, time, lender, id, need, year + LOAN_YEARS, vec![cause])?);
                self.realm.polities.get_mut(&lender).expect("present").treasury -= need as i64;
                self.realm.polities.get_mut(&id).expect("present").treasury += need as i64;
            }
        }

        // A great polity at peace loses an outlying place now and then: it secedes and founds its own.
        let held: Vec<(u32, u64)> = self.realm.holder.iter().map(|(&pl, &h)| (pl, h)).collect();
        for (place, holder) in held {
            let r = &self.regions[place as usize];
            let big = self.realm.polities.get(&holder).is_some_and(|p| p.places.len() > SECEDE_ABOVE && p.war.is_none());
            if big && r.living() && s.child(3).child(u64::from(place)).chance(y, Fix::ratio(1, SECEDE_ODDS).expect("odds")) {
                let (entity, last) = (r.place, r.people.as_ref().expect("living").last);
                self.realm.secede(schema, &mut lane, time, place, entity, ent(POLITIES, (y << 20) | u64::from(place)), vec![last])?;
            }
        }

        // A polity at peace much stronger than a neighbour at peace may go to war for the border.
        for &id in &ids {
            let free = |p: u64| self.realm.polities.get(&p).is_some_and(|q| q.war.is_none());
            if !free(id) || !s.child(4).child(id).chance(y, Fix::ratio(1, BORDER_ODDS).expect("odds")) {
                continue;
            }
            let mine = self.strength(id);
            let neighbours: std::collections::BTreeSet<u64> = self.realm.polities[&id].places.iter().flat_map(|&pl| self.graph.next[pl as usize].iter()).filter_map(|n| self.realm.holder.get(n).copied()).filter(|&h| h != id && free(h)).collect();
            if let Some(&weak) = neighbours.iter().filter(|&&h| 2 * mine > 3 * self.strength(h)).min_by_key(|&&h| (self.strength(h), h)) {
                let cause = self.realm.polities[&id].formed;
                self.realm.declare(schema, &mut lane, time, year, id, weak, FOR_BORDER, cause)?;
            }
        }

        // Wars: the attacker musters an army (a quarter of its people) and campaigns along the crossings, a season a
        // year: it marches toward the enemy's nearest place, fights its garrison (half that place's people) and takes it
        // when it wins. A campaign that tires or breaks brings peace; otherwise peace may come after a few years.
        for &id in &ids {
            let Some(war) = self.realm.polities.get(&id).and_then(|p| p.war).filter(|w| w.attacking) else {
                self.campaigns.retain(|c| c.polity != id);
                continue;
            };
            if !self.campaigns.iter().any(|c| c.polity == id && c.enemy == war.enemy) {
                self.campaigns.retain(|c| c.polity != id);
                let home = *self.realm.polities[&id].places.iter().next().expect("a polity holds a place");
                self.armies += 1;
                let army = ent(ARMIES, self.armies);
                self.campaigns.push(Campaign::muster(schema, &mut lane, time, army, id, war.enemy, home, self.strength(id) / 4, war.declared)?);
            }
            let at = self.campaigns.iter().position(|c| c.polity == id).expect("mustered");
            let mut c = self.campaigns[at];
            let (holder, regions) = (&self.realm.holder, &self.regions);
            let got = c.season(
                schema,
                &mut lane,
                time,
                &self.graph.next,
                |pl| holder.get(&pl).copied(),
                |pl| regions[pl as usize].people.as_ref().filter(|_| regions[pl as usize].living()).map_or(0, |pe| pe.pool.total() / 2),
                |pl| regions[pl as usize].place,
                s.child(id).child(7),
                y,
            )?;
            let mut peace = false;
            match got {
                Season::Fought { place, won: true } => {
                    let entity = self.regions[place as usize].place;
                    let loser = self.realm.holder.get(&place).copied();
                    let taken = self.realm.conquer(schema, &mut lane, time, id, place, entity, vec![c.last])?;
                    if let (Some(taken), Some(court)) = (taken, loser.and_then(|l| self.courts.get_mut(&l))) {
                        court.aggrieve(OVER_DEFEAT, taken);
                    }
                }
                Season::Ended(_) => peace = true,
                _ => {}
            }
            self.campaigns[at] = c;
            let (_, later) = war_year(&self.realm, id, |p| self.strength(p), year, WAR_YEARS, s.child(id), y);
            if (peace || later) && self.realm.polities.get(&id).is_some_and(|p| p.war.is_some()) {
                if !peace {
                    self.campaigns[at].recall(schema, &mut lane, time)?;
                }
                self.realm.peace(schema, &mut lane, time, id)?;
            }
            if peace || later || !self.realm.polities.get(&id).is_some_and(|p| p.war.is_some()) {
                self.campaigns.retain(|c| c.polity != id);
            }
        }

        // Courts: a fallen polity's court goes with it; each standing court has its year (a death, a plot hatched,
        // found out or struck); a polity with no court yet crowns its first ruler, its forming the cause.
        self.courts.retain(|id, _| self.realm.polities.contains_key(id));
        let rulers = &mut self.rulers;
        let mut fresh = || {
            *rulers += 1;
            ent(RULERS, *rulers)
        };
        for court in self.courts.values_mut() {
            court.year(schema, &mut lane, time, year, &mut fresh, s.child(8).child(court.polity))?;
        }
        for p in self.realm.polities.values() {
            if !self.courts.contains_key(&p.id) {
                self.courts.insert(p.id, Court::seat(schema, &mut lane, time, year, p.id, fresh(), vec![p.formed])?);
            }
        }

        let mut lanes: Vec<Lane> = (0..self.cfg.regions).map(|r| Lane::new(u64::from(r))).collect();
        if let Some(first) = lanes.first_mut() {
            first.proposals = lane.proposals;
        }
        let written = self.write(lanes)?;
        if let Some((_, given)) = written.iter().find(|(t, _)| *t == 0) {
            for p in self.realm.polities.values_mut() {
                p.formed.settle(given);
                if let Some(w) = p.war.as_mut() {
                    w.declared.settle(given);
                }
            }
            self.loans.iter_mut().for_each(|l| l.made.settle(given));
            self.campaigns.iter_mut().for_each(|c| c.last.settle(given));
            self.courts.values_mut().for_each(|c| c.settle_causes(given));
        }
        Ok(())
    }
}
