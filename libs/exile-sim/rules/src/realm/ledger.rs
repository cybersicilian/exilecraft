//! Folding events into the state: the only place the state changes.

use super::event::{Event, HeatDrift, HoldingDrift, Outcome, RealmEvent};
use super::ids::{HoldingId, PersonId};
use super::model::*;
use crate::codec::Keyed;

/// The turn a death is written under. `died_turn` 0 means living, so a death in the founding season (turn 0) is
/// written under turn 1: the dead stay dead (as Java's `Person.died`).
pub fn died_in(turn: i32) -> i32 {
    turn.max(1)
}

impl RealmState {
    /// The state a season's events leave.
    pub fn fold(mut self, events: &[RealmEvent]) -> RealmState {
        for e in events {
            self.apply(e);
        }
        self.finish();
        self
    }

    /// Ends the season: the turn advances and pacts past their term lapse.
    pub fn finish(&mut self) {
        self.turn += 1;
        let turn = self.turn;
        self.pacts.retain(|_, p| p.until_turn > turn);
    }

    fn bump(&mut self, id: i64) {
        self.next_id = i64::from(self.next_id).max(id + 1) as i32;
    }

    fn holding(&mut self, id: HoldingId, f: impl FnOnce(Holding) -> Holding) {
        if let Some(h) = self.holdings.remove(&id) {
            // Back in place before the check, which looks for lieges among the rest.
            self.holdings.insert(id, f(h));
            self.make_lawful(id);
        }
    }

    /// A liege dissolved earlier in the same season is no liege: the holding stands alone.
    fn make_lawful(&mut self, id: HoldingId) {
        let dangling = self.holdings[&id].liege.is_some_and(|l| l == id || !self.holdings.contains_key(&l));
        if dangling && let Some(h) = self.holdings.remove(&id) {
            self.holdings.insert(id, h.with_liege(None, 0, 0));
        }
    }

    fn put(&mut self, h: &Holding) {
        self.holdings.insert(h.id, h.clone());
        self.make_lawful(h.id);
        self.bump(h.id.l());
    }

    fn deed(&mut self, p: PersonId, deed: &str) {
        if let Some(p) = self.people.get_mut(&p) {
            p.deeds.push(deed.into());
        }
    }

    pub fn apply(&mut self, e: &RealmEvent) {
        self.bump(e.head.id);
        let turn = self.turn;
        match &e.what {
            Event::TitheMoved { .. }
            | Event::FactionFormed { .. }
            | Event::DemandRefused { .. }
            | Event::Witnessed { .. } => {}
            Event::PersonBorn { person } => {
                self.people.insert(person.id, person.clone());
                self.bump(person.id.l());
            }
            Event::PersonDied { person, .. } => {
                if let Some(p) = self.people.get_mut(person) {
                    p.died_turn = died_in(turn);
                }
            }
            Event::Married { a, b } => {
                for (who, to) in [(a, b), (b, a)] {
                    if let Some(p) = self.people.get_mut(who) {
                        p.spouse = Some(*to);
                    }
                }
            }
            Event::HeirSucceeded { holding, from_house, heir, heir_house, legitimacy, house_head, .. } => {
                self.holding(*holding, |h| h.with_holder(Some(*heir), *legitimacy));
                if *house_head {
                    for g in self.grudges.values_mut().filter(|g| g.holder == *from_house) {
                        g.holder = *heir_house;
                        g.heat = (g.heat / 2).max(1);
                    }
                }
            }
            Event::TitleSplit { holding, heir, liege, opinion, rate } => {
                self.holding(*holding, |h| h.with_holder(Some(*heir), 100).with_liege(Some(*liege), *opinion, *rate));
            }
            Event::Contested { heir, .. } => self.deed(*heir, "contested"),
            Event::ClaimGained { claim } => {
                self.claims.insert(claim.key(), claim.clone());
            }
            Event::ClaimLapsed { house, on, kind } => {
                self.claims.remove(&(*house, *on, *kind));
            }
            Event::GrudgeSworn { grudge } => {
                self.grudges.insert(grudge.id, grudge.clone());
                self.bump(grudge.id.l());
            }
            Event::GrudgeSettled { grudge } | Event::GrudgeFaded { grudge } => {
                self.grudges.remove(grudge);
            }
            Event::DemandGranted { members, .. } => {
                for m in members {
                    self.holding(*m, |mut h| {
                        h.tithe_rate_permille = h.tithe_rate_permille * 7 / 10;
                        h
                    });
                }
            }
            Event::Revolted { rebel, new_liege, rate, .. } => {
                self.holding(*rebel, |h| h.with_liege(*new_liege, 0, *rate));
            }
            Event::SworeFealty { vassal, liege, opinion, rate } => {
                self.holding(*vassal, |h| h.with_liege(Some(*liege), *opinion, *rate));
            }
            Event::PactMade { pact } => {
                self.pacts.insert(pact.key(), pact.clone());
            }
            Event::PactBroken { breaker, other, kind } => {
                self.pacts.remove(&Pact::key_of(*breaker, *other, *kind));
            }
            Event::WarDeclared { war } => {
                self.wars.insert(war.id, war.clone());
                self.bump(war.id.l());
            }
            Event::SiegeRaised { siege } => {
                self.pending.insert(siege.key(), siege.clone());
            }
            Event::SiegeSettled { war, town, outcome, score, victor, .. } => {
                self.pending.remove(&(*war, *town));
                if let Some(w) = self.wars.get_mut(war) {
                    w.score = (*score).clamp(-100, 100);
                }
                if *outcome != Outcome::Held && let Some(v) = victor {
                    self.deed(*v, "siege");
                }
            }
            Event::PeaceMade { war, truce_until, .. } => {
                let ended = self.wars.remove(war);
                self.pending.retain(|_, s| s.war != *war);
                if let Some(w) = ended.filter(|_| *truce_until > turn) {
                    let truce = Pact::new(w.attacker, w.defender, PactKind::Truce, *truce_until, false);
                    self.pacts.insert(truce.key(), truce);
                }
            }
            Event::HoldingChangedHands { holding, holder, liege, opinion, rate, legitimacy, .. } => {
                self.holding(*holding, |h| h.with_holder(*holder, *legitimacy).with_liege(*liege, *opinion, *rate));
            }
            Event::Usurped { title, rehomed, .. } => {
                self.put(title);
                for r in rehomed {
                    self.holding(*r, |h| {
                        let (opinion, rate) = (h.opinion.max(0), h.tithe_rate_permille);
                        h.with_liege(Some(title.id), opinion, rate)
                    });
                }
            }
            Event::Elevated { holding, created } => {
                if let Some(c) = created {
                    self.put(c);
                }
                self.holding(*holding, |h| {
                    let rate = h.tithe_rate_permille;
                    h.with_liege(created.as_ref().map(|c| c.id), 50, rate)
                });
            }
            Event::Dissolved { holding } => {
                self.holdings.remove(holding);
                let orphans = self.holdings.values().filter(|h| h.liege == Some(*holding)).cloned();
                for h in orphans.collect::<Vec<_>>() {
                    self.put(&h.with_liege(None, 0, 0));
                }
            }
            Event::HamletFounded { barony, .. } => self.put(barony),
            Event::ArtifactMade { artifact, .. } => {
                self.artifacts.insert(artifact.id, artifact.clone());
                self.bump(artifact.id.l());
            }
            Event::ArtifactMoved { artifact, to, lost_at, .. } => {
                if let Some(a) = self.artifacts.get_mut(artifact) {
                    a.holder = *to;
                    a.lost_at = *lost_at;
                    a.lost_in = lost_at.and(e.head.site);
                    a.life.push(e.cause());
                }
            }
            Event::EpithetEarned { person, epithet } => {
                if let Some(p) = self.people.get_mut(person) {
                    p.epithet_key = Some(epithet.clone());
                }
            }
            Event::HouseEnded { house } => {
                if let Some(h) = self.houses.get_mut(house) {
                    h.ended_turn = turn;
                }
                self.companies.retain(|_, c| c.house != *house);
            }
            Event::CompanyRaised { house, company } => {
                self.houses.insert(house.id, house.clone());
                let link = CompanyHouse { company: company.clone(), house: house.id };
                self.companies.insert(company.clone(), link);
                self.bump(house.id.l());
            }
            Event::PlayerSeated { seat, person } => {
                self.people.insert(person.id, person.clone());
                self.seats.insert(seat.character.clone(), seat.clone());
                self.bump(person.id.l());
            }
            Event::HouseJoined { person, to, .. } => {
                if let Some(p) = self.people.get_mut(person) {
                    *p = p.in_house(*to);
                }
            }
            Event::Chartered { barony } => self.put(barony),
            Event::SeatRetired { seat } => {
                self.seats.remove(&seat.character);
                if let Some(p) = self.people.get_mut(&seat.person).filter(|p| p.alive()) {
                    p.died_turn = died_in(turn);
                }
            }
            Event::HouseRaised { house, founder } => {
                self.houses.insert(house.id, house.clone());
                self.people.insert(founder.id, founder.clone());
                self.bump(house.id.l());
                self.bump(founder.id.l());
            }
            Event::SiteMade { site } => {
                self.sites.insert(site.id, site.clone());
                self.bump(site.id.l());
            }
            Event::SiteFell { site, how } => {
                if let Some(s) = self.sites.get_mut(site) {
                    s.fell = Some(Fall { by: e.cause(), how: *how });
                }
            }
            Event::SiteRenamed { site, name } => {
                if let Some(s) = self.sites.get_mut(site) {
                    s.names.push(name.clone());
                }
            }
            Event::BeastWoke { beast } => {
                self.beasts.insert(beast.id, beast.clone());
                self.bump(beast.id.l());
            }
            Event::BeastRaided { beast, wronged, named, .. } => {
                if let Some(b) = self.beasts.get_mut(beast) {
                    b.wronged.extend(wronged);
                    b.namer = b.namer.take().or_else(|| named.clone());
                }
            }
            Event::BeastSlain { beast, hero } => {
                if let Some(b) = self.beasts.get_mut(beast) {
                    b.slain = Some(Slain { by: *hero, cause: e.cause() });
                }
                self.deed(*hero, "beast");
            }
            Event::PlotHatched { plot } => {
                self.plots.insert(plot.id, plot.clone());
                self.bump(plot.id.l());
            }
            Event::PlotSigned { plot, sign } => {
                if let Some(p) = self.plots.get_mut(plot) {
                    p.sign = Some(*sign);
                    p.sign_turn = turn;
                }
            }
            Event::PlotStruck { plot } => {
                let Some(p) = self.plots.get_mut(plot) else { return };
                p.struck_turn = turn;
                let (plotter, against) = (p.plotter, p.against);
                if self.houses.get(&against).is_some_and(|h| h.player) {
                    self.plots.remove(plot);
                }
                self.deed(plotter, "plot");
            }
            Event::PlotFound { plot, .. } | Event::PlotAbandoned { plot } => {
                self.plots.remove(plot);
            }
            Event::Drifted { holdings, heats, folded } => self.drift(holdings, heats, folded),
        }
    }

    fn drift(&mut self, holdings: &[HoldingDrift], heats: &[HeatDrift], folded: &[PersonId]) {
        for d in holdings {
            self.holding(d.id, |mut h| {
                h.opinion = d.opinion;
                h.low_seasons = d.low_seasons;
                h.outgrow_seasons = d.outgrow_seasons;
                h
            });
        }
        for d in heats {
            if let Some(g) = self.grudges.get_mut(&d.id) {
                g.heat = d.heat;
            }
        }
        for id in folded {
            let Some(p) = self.people.remove(id) else { continue };
            self.lineages.insert(
                *id,
                Lineage {
                    id: p.id,
                    house: p.house,
                    given: p.given,
                    ordinal: p.ordinal,
                    born_turn: p.born_turn,
                    died_turn: p.died_turn,
                    parent: p.father.or(p.mother),
                },
            );
        }
    }
}

#[cfg(test)]
mod tests {
    use super::died_in;

    #[test]
    fn a_death_in_the_founding_season_is_still_a_death() {
        assert_eq!(died_in(0), 1, "died_turn 0 means living, so turn 0's dead are written under turn 1");
        assert_eq!(died_in(1), 1);
        assert_eq!(died_in(37), 37);
    }
}
