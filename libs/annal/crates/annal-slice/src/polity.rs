//! The polity phase of a year (U9): every living place belongs to a polity, which taxes its people and pays for the
//! hungry's grain. A polity in debt borrows from the richest other; a loan falls due ten years on and is repaid or
//! defaulted on, and a lender defaulted on goes to war for it, the war's first cause the default. In war the
//! stronger side takes the weaker's places one by one, until peace or until one side has nothing left.
//!
//! Every event of the phase goes in one lane, the first region's: the realm's state crosses regions, so the phase is
//! one piece of work, after the local and spread phases have been written.

use crate::{ent, World, POLITIES, YEAR_DAYS};
use annal_det::Stream;
use annal_model::ModelError;
use annal_sim::proposal::Lane;
use annal_std_economy as econ;
use annal_std_kin_polity::{war_year, Polity, FOR_DEFAULT};

/// Years until a loan falls due.
pub const LOAN_YEARS: u32 = 10;
/// What rebuilding a burned site costs its polity.
pub const REBUILD: i64 = 80;
/// The fewest years a war lasts.
pub const WAR_YEARS: u32 = 3;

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
            } else if self.realm.polities.contains_key(&loan.lender) {
                self.realm.declare(schema, &mut lane, time, year, loan.lender, loan.borrower, FOR_DEFAULT, closed)?;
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

        // Wars: the stronger side takes a place now and then; after a few years, peace may come.
        for &id in &ids {
            if !self.realm.polities.get(&id).is_some_and(|p| p.war.is_some_and(|w| w.attacking)) {
                continue;
            }
            let (take, peace) = war_year(&self.realm, id, |p| self.strength(p), year, WAR_YEARS, s.child(id), y);
            if let Some((taker, place)) = take {
                let entity = self.regions[place as usize].place;
                self.realm.conquer(schema, &mut lane, time, taker, place, entity)?;
            }
            if peace && self.realm.polities.contains_key(&id) {
                self.realm.peace(schema, &mut lane, time, id)?;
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
        }
        Ok(())
    }
}
