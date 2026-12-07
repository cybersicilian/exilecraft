//! The realm's season on the economy's towns (#1845; the rules crate's `simcore::realm_towns`). The game's turn report
//! names its economy and the land each of its towns stands in; everything else about those towns is read here, from
//! the rows the economy's clock keeps: people, treasury, mood, who has been fed, and the food in the stores.

use crate::econ::rows::{econ_good, econ_market, econ_person, econ_town, econ_world};
use exile_sim_rules::econ::life::FOOD_PER_DAY;
use exile_sim_rules::realm::ids::LandId;
use exile_sim_rules::realm::world::CompanyView;
use exile_sim_rules::simcore::realm_towns::Held;
use serde::Deserialize;
use spacetimedb::{ReducerContext, Table};
use std::collections::{BTreeMap, BTreeSet};

/// A turn report that names an economy instead of listing towns:
/// `{"economy": world name, "lands": {town id: land id}, "near": [town ids a player is near]}`.
#[derive(Deserialize)]
pub struct EconomyReport {
    economy: String,
    lands: BTreeMap<String, i32>,
    #[serde(default)]
    near: BTreeSet<String>,
    /// Players' companies (#2309): every house and every character in none; absent while the game keeps none.
    #[serde(default)]
    pub companies: Option<Vec<CompanyView>>,
}

/// Whether a report is the economy's kind.
pub fn on_economy(report: &str) -> bool {
    report.trim_start().starts_with('{') && report.contains("\"economy\"")
}

/// The economy's towns that stand in a land, as the realm reads them. The economy is the caller's world of that name,
/// or the only one of that name (the economy's rows are public); none, or several and none the caller's, is refused.
pub fn held(ctx: &ReducerContext, r: &EconomyReport) -> Result<Vec<Held>, String> {
    let named: Vec<_> = ctx.db.econ_world().iter().filter(|w| w.name == r.economy).collect();
    let w = match named.iter().find(|w| w.owner == ctx.sender()) {
        Some(w) => w,
        None if named.len() == 1 => &named[0],
        None if named.is_empty() => return Err(format!("no economy named {}: push it first", r.economy)),
        None => return Err(format!("{} economies are named {}; push it as this identity", named.len(), r.economy)),
    };
    let food: BTreeSet<String> = ctx.db.econ_good().world().filter(w.id).filter(|g| g.food).map(|g| g.good).collect();
    let mut stores: BTreeMap<String, f64> = BTreeMap::new();
    for m in ctx.db.econ_market().world().filter(w.id).filter(|m| food.contains(&m.good)) {
        *stores.entry(m.town).or_default() += m.stock.max(0.0);
    }
    let mut fed: BTreeMap<String, (f64, i32)> = BTreeMap::new();
    for p in ctx.db.econ_person().world().filter(w.id).filter(|p| p.fed >= 0.0) {
        let e = fed.entry(p.town).or_default();
        *e = (e.0 + p.fed, e.1 + 1);
    }
    let mut towns: Vec<_> = ctx.db.econ_town().world().filter(w.id).collect();
    towns.sort_by(|a, b| a.town.cmp(&b.town)); // a fixed order, so sums over a land come out the same bits
    let mut held = vec![];
    for t in towns {
        let Some(&land) = r.lands.get(&t.town) else { continue };
        let eats = f64::from(t.population.max(1)) * FOOD_PER_DAY;
        held.push(Held {
            land: LandId::new(land),
            population: t.population,
            treasury: t.treasury,
            fed: fed.get(&t.town).map_or(-1.0, |&(sum, n)| sum / f64::from(n)),
            mood: t.mood,
            stock_days: stores.get(&t.town).copied().unwrap_or(0.0) / eats,
            near_players: r.near.contains(&t.town),
        });
    }
    Ok(held)
}
