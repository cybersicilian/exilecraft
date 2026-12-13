//! A world taken out of its rows and put back, and the two ways a season turns.

use exile_sim_rules::econ::far;
use exile_sim_rules::econ::trade::{Season as Trade, Town};
use exile_sim_rules::realm::calc::geo::Geo;
use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::RealmEvent;
use exile_sim_rules::realm::history::genesis::{self, Quota};
use exile_sim_rules::realm::history::{self, shocks};
use exile_sim_rules::realm::model::RealmState;
use exile_sim_rules::realm::turn;
use exile_sim_rules::realm::world::{CompanyView, Gift, Land, PlayerDeed, PlayerOrder, Shock, SiegeOutcome, TieView, TownView, WorldView};
use exile_sim_rules::simcore::realm_towns::{self, Held, Loss};
use exile_sim_rules::story::StoryWorld;
use serde::{Deserialize, Serialize};
use std::collections::BTreeSet;
use std::sync::Arc;

/// What a world is made from.
#[derive(Deserialize)]
pub struct Spec {
    config: TurnConfig,
    lands: Arc<Vec<Land>>,
    quotas: Vec<Quota>,
    /// Hops between founding seats.
    gap: i32,
    /// Seasons of history.
    pub turns: i32,
    pub starfall: Option<Starfall>,
}

#[derive(Deserialize)]
pub struct Starfall {
    pub turn: i32,
    pub severity: i32,
}

/// The towns as the game has them, for one season.
#[derive(Deserialize)]
pub struct Report {
    towns: Vec<TownView>,
    ties: Vec<TieView>,
    shocks: Vec<Shock>,
    /// Players' companies (#2309); absent from older games' reports.
    #[serde(default)]
    companies: Vec<CompanyView>,
}

/// Something players did.
#[derive(Deserialize)]
#[serde(tag = "@type")]
pub enum Act {
    SiegeOutcome(SiegeOutcome),
    PlayerOrder(PlayerOrder),
    /// A gift a player's house gave a realm (#1918).
    Gift(Gift),
    /// What players did in an undertaking (#3135).
    PlayerDeed(PlayerDeed),
}

pub struct Sim {
    config: TurnConfig,
    geo: Geo,
    state: RealmState,
    view: WorldView,
}

impl Sim {
    pub fn genesis(spec: &Spec) -> Result<Sim, String> {
        let c = &spec.config;
        c.check()?;
        let founders = genesis::seats(&spec.lands, &spec.quotas, c, spec.gap);
        let state = genesis::build(&spec.lands, &founders, c);
        let view = genesis::world(&spec.lands, &state, c);
        view.check()?;
        Ok(Sim { config: c.clone(), geo: Geo::of(&spec.lands), state, view })
    }

    pub fn read(config: &str, lands: &str, state: &str, view: &str) -> Result<Sim, String> {
        let lands: Arc<Vec<Land>> = from(lands)?;
        let mut view: WorldView = from(view)?;
        view.lands = lands;
        Ok(Sim { config: from(config)?, geo: Geo::of(&view.lands), state: from(state)?, view })
    }

    pub fn turn(&self) -> i32 {
        self.state.turn
    }

    /// A season of the deep past, its events as JSON.
    pub fn past(&mut self, starfall: Option<i32>) -> String {
        if let Some(severity) = starfall {
            self.view.shocks.push(shocks::starfall(&self.view.lands, severity));
        }
        to(&history::season(&mut self.state, &mut self.view, &self.config, &self.geo))
    }

    /// A season of play, its events as JSON.
    pub fn live(&mut self, report: Option<Report>, acts: Vec<Act>) -> Result<String, String> {
        let reported = report.is_some();
        if let Some(r) = report {
            (self.view.towns, self.view.ties, self.view.shocks, self.view.companies) = (r.towns, r.ties, r.shocks, r.companies);
        }
        self.acts(acts)?;
        if !reported {
            return Ok(to(&history::season(&mut self.state, &mut self.view, &self.config, &self.geo)));
        }
        let events: Vec<RealmEvent> = turn::advance(&mut self.state, &self.view, &self.config, &self.geo);
        let (towns, ties) = (std::mem::take(&mut self.view.towns), std::mem::take(&mut self.view.ties));
        self.view = self.view.with_towns(towns, ties);
        Ok(to(&events))
    }

    /// A season on the economy's towns (`towns::held`), laid over the history's in their lands; the rest go on by
    /// the history's rules, as in the deep past. Its events as JSON, and what it took from the economy's towns
    /// through their seats (`realm_towns::losses`, #2321) for `towns::bear` to put on their rows.
    pub fn on_economy(
        &mut self,
        held: &[Held],
        companies: Option<Vec<CompanyView>>,
        acts: Vec<Act>,
    ) -> Result<(String, Vec<Loss>), String> {
        let seats = realm_towns::overlay(&mut self.view, held);
        if let Some(c) = companies {
            self.view.companies = c; // the game's companies this season (#2309); none named keeps last season's
        }
        self.acts(acts)?;
        let shocks = self.view.shocks.clone();
        let fought: BTreeSet<_> = self.view.fought.iter().map(|f| f.town).collect();
        let events = history::season(&mut self.state, &mut self.view, &self.config, &self.geo);
        let losses = realm_towns::losses(&seats, &events, &shocks, &fought);
        Ok((to(&events), losses))
    }

    /// The story's view of this world (#2437): its records as they stand, and `history`, every season's events so far.
    pub fn story<R>(&self, history: &[RealmEvent], f: impl FnOnce(&StoryWorld) -> R) -> R {
        f(&StoryWorld::new(&self.state, &self.view, &self.geo, &self.config, history))
    }

    /// A season of the far towns' trade (#1920) on the records as they now stand, from `kept`, last season's rows.
    pub fn far(&self, kept: &[Town]) -> (Vec<Town>, Trade) {
        far::season(&self.state, &self.view, &self.geo, &self.config, kept)
    }

    /// The world's seed, for the season's dice in the economy's rows.
    pub fn seed(&self) -> i64 {
        self.config.seed
    }

    fn acts(&mut self, acts: Vec<Act>) -> Result<(), String> {
        for a in acts {
            match a {
                Act::SiegeOutcome(s) => self.view.fought.push(s),
                Act::PlayerOrder(o) => self.view.orders.push(o),
                Act::Gift(g) => self.view.gifts.push(g),
                Act::PlayerDeed(d) => self.view.deeds.push(d),
            }
        }
        self.view.fought.sort_by_key(|s| (s.war, s.town));
        self.view.orders.sort_by_key(|o| (o.house, o.target));
        self.view.gifts.sort();
        self.view.deeds.sort();
        self.view.check()
    }

    /// The records and the towns, as JSON, without the lands.
    pub fn json(&self) -> (String, String) {
        let bare = WorldView { lands: Arc::default(), ..self.view.clone() };
        (to(&self.state), to(&bare))
    }

    pub fn config_json(&self) -> String {
        to(&self.config)
    }

    pub fn lands_json(&self) -> String {
        to(&self.view.lands)
    }
}

fn from<T: serde::de::DeserializeOwned>(text: &str) -> Result<T, String> {
    serde_json::from_str(text).map_err(|e| e.to_string())
}

fn to<T: Serialize>(x: &T) -> String {
    serde_json::to_string(x).expect("records are JSON")
}
