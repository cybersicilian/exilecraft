//! The realm's season on the economy's towns (#1845; the rules crate's `simcore::realm_towns`). The game's turn report
//! names its economy and the land each of its towns stands in; everything else about those towns is read here, from
//! the rows the economy's clock keeps: people, treasury, mood, who has been fed, and the food in the stores. What the
//! season then did to a seat falls back on those rows (`bear`, #2321).

use crate::econ::rows::{EconGone, EconMarket, EconTown, econ_gone, econ_good, econ_market, econ_person, econ_town, econ_world};
use exile_sim_rules::econ::life::FOOD_PER_DAY;
use exile_sim_rules::realm::ids::LandId;
use exile_sim_rules::realm::world::CompanyView;
use exile_sim_rules::simcore::realm_towns::{self, Held, Loss, Standing};
use serde::Deserialize;
use spacetimedb::{Identity, ReducerContext, Table};
use std::collections::{BTreeMap, BTreeSet};

/// A turn report that names an economy instead of listing towns:
/// `{"economy": world name, "lands": {town id: land id}, "near": [town ids a player is near]}`.
#[derive(Deserialize)]
pub struct EconomyReport {
    pub economy: String,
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

/// The economy's towns that stand in a land, as the realm reads them. The economy is the realm world's `owner`'s own
/// world of that name: a world has one identity for its history and its economy (#2320), so no other identity's
/// economy is read, whether the game turned the season or the world's clock did (#2322).
pub fn held(ctx: &ReducerContext, owner: Identity, r: &EconomyReport) -> Result<Vec<Held>, String> {
    let w = ctx.db.econ_world().key().find(crate::econ::owned(owner, &r.economy))
        .ok_or_else(|| format!("no economy named {} for this world: push it first", r.economy))?;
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

/// The season's losses on the economy's own towns (#2321; `realm_towns::share` and `pick`), so realm losses reach
/// played towns like any other: each land's dead come off its towns' people, by the dice, each kept as an `econ_gone`
/// row the game reads to bury them; treasuries move by the coin the season took or gave; a flood or a sack takes its
/// share of the stores. The next season's overlay reads these rows, so the loss carries.
pub fn bear(ctx: &ReducerContext, owner: Identity, r: &EconomyReport, losses: &[Loss], seed: i64, turn: i32) {
    if losses.is_empty() {
        return;
    }
    let Some(w) = ctx.db.econ_world().key().find(crate::econ::owned(owner, &r.economy)) else { return };
    for loss in losses {
        let mut here: Vec<EconTown> = ctx.db.econ_town().world().filter(w.id)
            .filter(|t| t.population > 0 && r.lands.get(&t.town).is_some_and(|&l| LandId::new(l) == loss.land))
            .collect();
        here.sort_by(|a, b| a.town.cmp(&b.town)); // a fixed order: the same rows share a loss the same way
        let standing: Vec<Standing> =
            here.iter().map(|t| Standing { town: t.town.clone(), people: t.population, treasury: t.treasury }).collect();
        let hits = realm_towns::share(loss, &standing);
        for (i, (t, hit)) in here.into_iter().zip(hits).enumerate() {
            let people: Vec<_> = ctx.db.econ_person().world().filter(w.id).filter(|p| p.town == t.town).collect();
            let ids: Vec<String> = people.iter().map(|p| p.person.clone()).collect();
            let salt = loss.land.v.wrapping_mul(64).wrapping_add(i as i32);
            let dead = realm_towns::pick(&ids, usize::try_from(hit.dead).unwrap_or(0), seed, turn, salt);
            for p in people.iter().filter(|p| dead.contains(&p.person)) {
                ctx.db.econ_person().id().delete(p.id);
                let how = loss.how.to_string();
                ctx.db.econ_gone().insert(EconGone { id: 0, world: w.id, town: t.town.clone(), person: p.person.clone(), how });
            }
            if hit.stores_kept < 1.0 {
                let markets: Vec<EconMarket> = ctx.db.econ_market().world().filter(w.id).filter(|m| m.town == t.town).collect();
                for m in markets {
                    ctx.db.econ_market().id().update(EconMarket { stock: m.stock * hit.stores_kept, ..m });
                }
            }
            let population = (t.population - dead.len() as i32).max(0);
            ctx.db.econ_town().id().update(EconTown { population, treasury: t.treasury + hit.copper, ..t });
        }
    }
}
