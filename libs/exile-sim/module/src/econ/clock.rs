//! The clock: a world's rows become the rules' `econ::life::World`, run forward, and go back as rows, only those that
//! changed, so the page's subscription sees each person's steps as they happen.

use crate::econ::rows::*;
use crate::econ::seed::road_kind;
use exile_sim_rules::econ::Kind;
use exile_sim_rules::econ::life::{self, Caravan, Person, Phase, Place, Portion, Recipe, Report, Route, Step, Task};
use exile_sim_rules::econ::price_level::Inflation;
use exile_sim_rules::econ::price_multiplier;
use exile_sim_rules::econ::season::Way;
use exile_sim_rules::econ::steps::Act;
use exile_sim_rules::econ::trade::{Good, Road, Town};
use spacetimedb::{ReducerContext, Table};
use std::collections::BTreeMap;

/// Days of prices kept for the lines over time.
pub const KEEP_DAYS: i64 = 60;

/// A world as rows and as the rules see it, with the rows' order so they can be written back.
pub struct Loaded {
    pub world: life::World,
    towns: Vec<EconTown>,
    markets: Vec<EconMarket>,
    people: Vec<Vec<EconPerson>>,
    roads: Vec<EconRoad>,
}

fn kind(need: bool) -> Kind {
    if need { Kind::Need } else { Kind::Want }
}

pub fn load(ctx: &ReducerContext, w: &EconWorld) -> Loaded {
    let towns: Vec<EconTown> = ctx.db.econ_town().world().filter(w.id).collect();
    let index: BTreeMap<String, usize> = towns.iter().enumerate().map(|(i, t)| (t.town.clone(), i)).collect();
    let markets: Vec<EconMarket> = ctx.db.econ_market().world().filter(w.id).collect();
    let mut need: BTreeMap<String, bool> = BTreeMap::new();
    for m in &markets {
        *need.entry(m.good.clone()).or_default() |= m.need;
    }
    let goods: Vec<Good> = ctx.db.econ_good().world().filter(w.id).map(|g| Good {
        kind: kind(need.get(&g.good).copied().unwrap_or(false)), id: g.good, base: g.base, per_head: 0.0,
        spoil: g.spoil, food: g.food, season_yield: g.season_yield.and_then(|y| serde_json::from_str(&y).ok()).unwrap_or_default(),
    }).collect();
    let mut acts: BTreeMap<String, Vec<Act>> = ctx.db.econ_process().world().filter(w.id)
        .map(|p| (p.trade, serde_json::from_str(&p.acts).unwrap_or_default())).collect();
    let recipes: BTreeMap<String, Recipe> = ctx.db.econ_recipe().world().filter(w.id).map(|r| {
        let acts = acts.remove(&r.trade).unwrap_or_default(); // none: the default loads, strokes and take
        (r.trade, Recipe {
            product: r.product, output: r.output, inputs: serde_json::from_str(&r.inputs).unwrap_or_default(),
            stroke_ticks: r.stroke_ticks, acts,
            off_season: r.off_season, surplus: r.surplus,
        })
    }).collect();
    let mut places: Vec<Place> = towns.iter().enumerate().map(|(i, t)| {
        let room_verbs: life::RoomVerbs = t.room_verbs.as_deref()
            .and_then(|s| serde_json::from_str(s).ok()).unwrap_or_default();
        let spoil_factors = room_verbs.keep.clone();
        Place {
            town: Town { id: i as i32, people: t.population, treasury: t.treasury, stock: BTreeMap::new(),
                makes: BTreeMap::new(), uses: BTreeMap::new(), month: Some(t.month).filter(|m| *m >= 0), swing: t.swing,
                keeps: BTreeMap::new(), spoil_factors },
            people: vec![], spent: t.spent, alms: t.alms, wages: t.wages, tally: t.accounts.as_deref().and_then(|a| serde_json::from_str(a).ok()).unwrap_or_default(), room_verbs,
        }
    }).collect();
    for m in &markets {
        let Some(&i) = index.get(&m.town) else { continue };
        places[i].town.stock.insert(m.good.clone(), m.stock);
        places[i].town.uses.insert(m.good.clone(), m.per_day);
        if m.keep > 0.0 {
            places[i].town.keeps.insert(m.good.clone(), m.keep); // the post's keep level (#1926)
        }
        if m.met >= 0.0 {
            places[i].tally.met.insert(m.good.clone(), m.met); // the last day's share met (#2862)
        }
        if m.asked > 0.0 {
            places[i].tally.today.insert(m.good.clone(), [m.asked, m.got]);
        }
    }
    let mut people: Vec<Vec<EconPerson>> = vec![vec![]; towns.len()];
    for p in ctx.db.econ_person().world().filter(w.id) {
        let Some(&i) = index.get(&p.town) else { continue };
        places[i].people.push(person(&p));
        people[i].push(p);
    }
    let roads: Vec<EconRoad> = ctx.db.econ_road().world().filter(w.id).collect();
    let routes = roads.iter().filter_map(|r| {
        let (a, b) = (*index.get(&r.a)? as i32, *index.get(&r.b)? as i32);
        let (pace, loss) = road_kind(&r.kind);
        Some(Route {
            road: Road { a, b, cargo_per_day: r.cargo_per_day, loss, open: r.carries, toll_permille: 0 },
            length: r.length, pace: if r.pace > 0.0 { r.pace } else { pace }, owed: [r.owed_ab, r.owed_ba],
            terrain: r.terrain, way: Way::of(&r.kind, r.sea), pass: r.pass,
        })
    }).collect();
    let caravans = ctx.db.econ_caravan().world().filter(w.id).filter(|c| !c.arrived).filter_map(|c| Some(Caravan {
        from: *index.get(&c.from_town)? as i32, to: *index.get(&c.to_town)? as i32, good: c.good, cargo: c.cargo,
        paid: c.paid, toll: c.toll, left: c.left_at, arrives: c.arrives,
    })).collect();
    let world = life::World { time: w.time, price_level: w.price_level, goods, recipes, places, routes, caravans };
    Loaded { world, towns, markets, people, roads }
}

/// The price level after `dawns` dawns (#2323): each steps it toward the level the towns' coin and people set
/// (`price_level::Inflation`), with the game's part of the census. The world's prices from here on are at it. A world
/// whose game sends no census keeps the game's level.
pub fn price_level(l: &mut Loaded, inflation: Option<&str>, dawns: usize) -> f64 {
    let Some(inflation) = inflation.and_then(|i| serde_json::from_str::<Inflation>(i).ok()) else {
        return l.world.price_level;
    };
    if dawns == 0 {
        return l.world.price_level;
    }
    let towns = l.towns.iter().zip(&l.world.places).map(|(t, p)| {
        (t.tier.as_str(), p.town.people, p.town.treasury + p.people.iter().map(|q| q.purse).sum::<i64>())
    });
    let (money, demand) = inflation.census(towns);
    for _ in 0..dawns {
        l.world.price_level = inflation.day(l.world.price_level, money, demand).level;
    }
    l.world.price_level
}

fn person(p: &EconPerson) -> Person {
    let appetite: BTreeMap<String, crate::econ::snap::Portion> = serde_json::from_str(&p.appetite).unwrap_or_default();
    Person {
        id: p.person.clone(), trade: p.trade.clone(), level: p.level, child: p.child, offset: p.offset,
        purse: p.purse, mood: p.mood,
        appetite: appetite.into_iter().map(|(g, a)| (g, Portion { per_day: a.per_day, kind: kind(a.kind == "need") })).collect(),
        task: Task { step: step(&p.step), left: p.step_left, index: p.step_index },
        phase: phase(&p.phase), made: p.made, wage: p.wage, needs_met: p.needs_met, wants_met: p.wants_met, fed: p.fed,
    }
}

fn step(s: &str) -> Step {
    match s {
        "Load" => Step::Load,
        "Wait" => Step::Wait,
        "Stroke" => Step::Stroke,
        "Take" => Step::Take,
        "Tend" => Step::Tend,
        _ => Step::Idle,
    }
}

fn phase(s: &str) -> Option<Phase> {
    Some(match s {
        "Wake" => Phase::Wake,
        "Work" => Phase::Work,
        "Market" => Phase::Market,
        "Evening" => Phase::Evening,
        "Sleep" => Phase::Sleep,
        _ => return None,
    })
}

/// Writes back what changed, the caravans sent and arrived, and a day of prices at each dawn.
pub fn store(ctx: &ReducerContext, w: &EconWorld, l: Loaded, r: &Report) {
    let world = &l.world;
    let names: Vec<&String> = l.towns.iter().map(|t| &t.town).collect();
    for (i, t) in l.towns.iter().enumerate() {
        let p = &world.places[i];
        let purses = p.people.iter().map(|q| q.purse).sum();
        // Market rows own today's asks and the last day's fulfillment.
        let accounts = life::Tally { today: Default::default(), met: Default::default(), ..p.tally.clone() };
        let row = EconTown { accounts: serde_json::to_string(&accounts).ok(), treasury: p.town.treasury, spent: p.spent, alms: p.alms, wages: p.wages, purses, ..t.clone() };
        if row != *t {
            ctx.db.econ_town().id().update(row);
        }
        for (old, now) in l.people[i].iter().zip(&p.people) {
            let row = EconPerson {
                purse: now.purse, wage: now.wage, needs_met: now.needs_met, wants_met: now.wants_met, fed: now.fed,
                phase: now.phase.map(|x| format!("{x:?}")).unwrap_or_default(), step: format!("{:?}", now.task.step),
                step_left: now.task.left, step_index: now.task.index, made: now.made, ..old.clone()
            };
            if row != *old {
                ctx.db.econ_person().id().update(row);
            }
        }
    }
    let index: BTreeMap<&String, usize> = names.iter().enumerate().map(|(i, n)| (*n, i)).collect();
    for m in &l.markets {
        let Some(&i) = index.get(&m.town) else { continue };
        let p = &world.places[i];
        let Some(g) = world.good(&m.good) else { continue };
        let stock = p.town.stock(&m.good);
        let made: f64 = p.people.iter()
            .filter(|q| world.recipes.get(&q.trade).is_some_and(|rc| rc.product == m.good)).map(|q| q.made).sum();
        let [asked, got] = p.tally.today.get(&m.good).copied().unwrap_or([0.0, 0.0]);
        let row = EconMarket {
            stock: round(stock), target: round(p.town.target(g)), makes: made,
            ratio: (price_multiplier(stock, p.town.target(g)) * 1000.0).round() / 1000.0, price: world.price(&p.town, g),
            met: p.tally.met.get(&m.good).map_or(m.met, |s| (s * 1000.0).round() / 1000.0), asked, got,
            ..m.clone()
        };
        if row != *m {
            ctx.db.econ_market().id().update(row);
        }
    }
    for (road, route) in l.roads.iter().zip(&world.routes) {
        if road.owed_ab != route.owed[0] || road.owed_ba != route.owed[1] {
            ctx.db.econ_road().id().update(EconRoad { owed_ab: route.owed[0], owed_ba: route.owed[1], ..road.clone() });
        }
    }
    if !r.dawns.is_empty() {
        ctx.db.econ_caravan().world().filter(w.id).filter(|c| c.arrived && c.arrives < w.time).for_each(|c| {
            ctx.db.econ_caravan().id().delete(c.id);
        });
    }
    let town = |i: i32| names.get(i as usize).map(|s| (*s).clone()).unwrap_or_default();
    for c in &r.sent {
        ctx.db.econ_caravan().insert(EconCaravan {
            id: 0, world: w.id, from_town: town(c.from), to_town: town(c.to), good: c.good.clone(), cargo: c.cargo,
            paid: c.paid, toll: c.toll, left_at: c.left, arrives: c.arrives, arrived: false,
        });
    }
    for c in &r.arrived {
        let (from, to) = (town(c.from), town(c.to));
        let row = ctx.db.econ_caravan().world().filter(w.id).find(|x| {
            !x.arrived && x.from_town == from && x.to_town == to && x.good == c.good && x.left_at == c.left
        });
        if let Some(x) = row {
            ctx.db.econ_caravan().id().update(EconCaravan { arrived: true, ..x });
        }
    }
    for &day in &r.dawns {
        prices(ctx, w.id, day, &l, &names);
    }
}

fn prices(ctx: &ReducerContext, w: u64, day: i64, l: &Loaded, names: &[&String]) {
    let world = &l.world;
    for (i, p) in world.places.iter().enumerate() {
        for g in &world.goods {
            if !p.town.stock.contains_key(&g.id) {
                continue;
            }
            ctx.db.econ_price().insert(EconPrice {
                id: 0, world: w, day, town: names[i].clone(), good: g.id.clone(), price: world.price(&p.town, g),
            });
        }
    }
    let old: Vec<u64> = ctx.db.econ_price().world().filter(w).filter(|p| p.day <= day - KEEP_DAYS).map(|p| p.id).collect();
    for id in old {
        ctx.db.econ_price().id().delete(id);
    }
}

fn round(v: f64) -> f64 {
    (v * 100.0).round() / 100.0
}
