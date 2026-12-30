//! The save owns visible balances. Resume hidden work, market tallies and
//! shipments from the exact Annal generation saved alongside those balances.
use super::{Res, snap};
use annal_sim::clock::Cadence;
use exile_sim_rules::{
    econ::{
        Kind, life,
        life::*,
        season::Way,
        trade::{Good, Road, Town},
    },
    realm::ids::LandId,
    simcore::realm_towns::Held,
};
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use std::collections::BTreeMap;

#[derive(Serialize, Deserialize)]
pub struct Towns {
    pub world: World,
    ids: Vec<String>,
    moods: Vec<f64>,
    #[serde(default)]
    physical: BTreeMap<String, Vec<String>>,
}

fn kind(need: bool) -> Kind {
    if need { Kind::Need } else { Kind::Want }
}

fn place(i: usize, t: &snap::Town, old: Option<&Place>) -> Place {
    let room_verbs = t.room_verbs.clone().unwrap_or_default();
    let town = Town {
        id: i as i32,
        people: t.population,
        treasury: t.treasury,
        stock: t.market.iter().map(|m| (m.good.clone(), m.stock)).collect(),
        uses: t.market.iter().map(|m| (m.good.clone(), m.per_day)).collect(),
        keeps: t
            .market
            .iter()
            .filter(|m| m.keep > 0.)
            .map(|m| (m.good.clone(), m.keep))
            .collect(),
        makes: BTreeMap::new(),
        month: t.month,
        swing: t.swing.unwrap_or(1.),
        spoil_factors: room_verbs.keep.clone(),
    };
    let mut people: Vec<_> = t
        .people
        .iter()
        .map(|p| {
            let was = old.and_then(|o| o.people.iter().find(|q| q.id == p.id));
            let trade = p.trade.clone().filter(|x| !t.real_work.contains(x)).unwrap_or_default();
            let same = was.filter(|q| q.trade == trade);
            Person {
                id: p.id.clone(),
                trade,
                level: p.level.max(1),
                child: p.child,
                offset: p.offset,
                purse: p.purse,
                mood: p.mood,
                appetite: p
                    .appetite
                    .iter()
                    .map(|(g, a)| {
                        (
                            g.clone(),
                            Portion {
                                per_day: a.per_day,
                                kind: kind(a.kind == "need"),
                            },
                        )
                    })
                    .collect(),
                task: same.map(|q| q.task).unwrap_or_default(),
                phase: was.and_then(|q| q.phase),
                made: same.map_or(0., |q| q.made),
                wage: was.map_or(p.wage, |q| q.wage),
                needs_met: was.map_or(-1., |q| q.needs_met),
                wants_met: was.map_or(-1., |q| q.wants_met),
                fed: was.map_or(-1., |q| q.fed),
            }
        })
        .collect();
    people.sort_by(|a, b| a.id.cmp(&b.id));
    // Start measuring only at an actual dawn. A mid-day upgrade or a
    // newly acquired town cannot stand in for a whole day of production.
    let mut tally = old.map(|p| p.tally.clone()).unwrap_or_default();
    tally.production.get_or_insert_default();
    Place {
        town,
        people,
        room_verbs,
        spent: old.map_or(t.spent, |p| p.spent),
        wages: old.map_or(t.wages, |p| p.wages),
        alms: old.map_or(t.alms, |p| p.alms),
        tally,
    }
}

pub fn step(prior: Option<Towns>, mut s: snap::Snapshot) -> Res<Towns> {
    if s.version != 1 || s.sample || s.time < 0 {
        return Err("expected live economy v1".into());
    }
    s.towns.sort_by(|a, b| a.id.cmp(&b.id));
    let ids: Vec<_> = s.towns.iter().map(|t| t.id.clone()).collect();
    let moods = s.towns.iter().map(|t| t.mood).collect();
    let old = prior.as_ref();
    let mut physical = BTreeMap::new();
    for town in &mut s.towns {
        if !town.real_work.is_empty() {
            town.real_work.sort();
            town.real_work.dedup();
            physical.insert(town.id.clone(), town.real_work.clone());
        }
    }
    let places = s
        .towns
        .iter()
        .enumerate()
        .map(|(i, t)| {
            let mut p = place(
                i,
                t,
                old.and_then(|o| o.ids.binary_search(&t.id).ok().map(|j| &o.world.places[j])),
            );
            if let Some(o) = old
                && o.physical.get(&t.id) != physical.get(&t.id)
                && let Some(receipts) = &mut p.tally.production
            {
                receipts.interrupt();
            }
            p
        })
        .collect();
    let goods = s
        .goods
        .iter()
        .map(|g| Good {
            id: g.id.clone(),
            base: g.base,
            per_head: 0.,
            food: g.food,
            spoil: g.spoil,
            season_yield: g.season_yield.clone(),
            kind: kind(
                s.towns
                    .iter()
                    .any(|t| t.market.iter().any(|m| m.good == g.id && m.need)),
            ),
        })
        .collect();
    let recipes = s
        .recipes
        .into_iter()
        .map(|r| {
            let tier = r.tier.max(1);
            let acts = s
                .processes
                .iter()
                .filter(|p| {
                    let k = p.product.item.clone().or_else(|| {
                        p.product
                            .tag
                            .as_ref()
                            .map(|t| format!("#{}", t.trim_start_matches('#')))
                    });
                    p.tier <= tier && k.and_then(|k| s.items.get(&k)) == Some(&r.product)
                })
                .max_by_key(|p| p.tier)
                .map(|p| p.acts(tier, &s.items))
                .unwrap_or_default();
            (
                r.trade,
                Recipe {
                    product: r.product,
                    output: r.output,
                    inputs: r.inputs,
                    stroke_ticks: r.stroke_ticks,
                    acts,
                    off_season: r.off_season.filter(|x| !x.is_empty()),
                    surplus: r.surplus,
                },
            )
        })
        .collect();
    let index = |id: &String| ids.binary_search(id).ok().map(|i| i as i32);
    let routes = s
        .links
        .iter()
        .filter_map(|l| {
            let (pace, loss) = match l.kind.to_ascii_lowercase().as_str() {
                "trail" => (0.10, 0.15),
                "river" => (0.20, 0.05),
                "train" | "rail" => (0.60, 0.),
                _ => (0.15, 0.05),
            };
            let owed = old
                .and_then(|o| {
                    o.world
                        .routes
                        .iter()
                        .find(|r| o.ids[r.road.a as usize] == l.a && o.ids[r.road.b as usize] == l.b)
                })
                .map_or([0, 0], |r| r.owed);
            Some(Route {
                road: Road {
                    a: index(&l.a)?,
                    b: index(&l.b)?,
                    cargo_per_day: l.cargo_per_day,
                    open: l.carries,
                    loss,
                    toll_permille: 0,
                },
                length: l.length,
                pace,
                owed,
                terrain: l.terrain.max(1.),
                way: Way::of(&l.kind, l.sea),
                pass: l.pass,
            })
        })
        .collect();
    let caravans = old
        .into_iter()
        .flat_map(|o| {
            o.world.caravans.iter().filter_map(|c| {
                Some(Caravan {
                    from: index(&o.ids[c.from as usize])?,
                    to: index(&o.ids[c.to as usize])?,
                    ..c.clone()
                })
            })
        })
        .collect();
    let time = old.map_or(s.time / SLICE * SLICE, |o| o.world.time);
    let mut world = World {
        time,
        price_level: old.map_or(s.price_level, |o| o.world.price_level),
        goods,
        recipes,
        places,
        routes,
        caravans,
    };
    // One census per dawn, even if the game skipped multiple days in one tick.
    let target = s.time.max(time);
    let dawns = Cadence::new(DAY_TICKS as u64, SLICE as u64);
    for to in dawns
        .crossed(time as u64, target as u64)
        .map(|t| t as i64)
        .chain([target])
    {
        let report = life::advance(&mut world, to);
        if let Some(inflation) = &s.inflation {
            for _ in report.dawns {
                let (money, demand) = inflation.census(s.towns.iter().zip(&world.places).map(|(t, p)| {
                    (
                        t.tier.as_str(),
                        p.town.people,
                        p.town.treasury + p.people.iter().map(|q| q.purse).sum::<i64>(),
                    )
                }));
                world.price_level = inflation.day(world.price_level, money, demand).level;
            }
        }
    }
    Ok(Towns { world, ids, moods, physical })
}

impl Towns {
    pub fn rows(&self, seq: u64) -> Value {
        let mut towns = vec![];
        let mut markets = vec![];
        let mut people = vec![];
        let mut production = vec![];
        for (id, p) in self.ids.iter().zip(&self.world.places) {
            towns.push(json!({"town":id,"treasury":p.town.treasury}));
            if let Some((day, made)) = p.tally.production.as_ref().and_then(|p| p.latest(self.world.time)) {
                production.push(json!({"town":id, "day":day, "made":made}));
            }
            for (g, stock) in &p.town.stock {
                markets.push(json!({"town":id,"good":g,"stock":stock,"met":p.tally.met.get(g)}));
            }
            for q in &p.people {
                people.push(json!({"town":id,"person":q.id,"purse":q.purse,"needs_met":q.needs_met,"wants_met":q.wants_met,"fed":q.fed}));
            }
        }
        // Observation only. Several cargo lots on the same trip make one moving mark.
        let trips: std::collections::BTreeSet<_> = self.world.caravans.iter()
            .filter(|c| c.cargo.is_finite() && c.cargo > 0. && c.left <= self.world.time && self.world.time < c.arrives)
            .filter_map(|c| Some((self.ids.get(c.from as usize)?, self.ids.get(c.to as usize)?, c.left, c.arrives)))
            .collect();
        let crossings: Vec<_> = trips.into_iter().map(|(from, to, left, arrives)| {
            json!({"from":from,"to":to,"left":left,"arrives":arrives})
        }).collect();
        json!([{"checkpoint":seq,"time":self.world.time,"level":self.world.price_level,"towns":towns,"markets":markets,"people":people,"production":production,"crossings":crossings}])
    }

    pub fn held(&self, r: &Value) -> Vec<Held> {
        self.world
            .places
            .iter()
            .enumerate()
            .filter_map(|(i, p)| {
                let id = &self.ids[i];
                let land = LandId::new(r["lands"][id].as_i64()? as i32);
                let food: f64 = self
                    .world
                    .goods
                    .iter()
                    .filter(|g| g.food)
                    .map(|g| p.town.stock(&g.id))
                    .sum();
                let fed: Vec<_> = p.people.iter().map(|q| q.fed).filter(|f| *f >= 0.).collect();
                Some(Held {
                    land,
                    population: p.town.people,
                    treasury: p.town.treasury,
                    mood: self.moods[i],
                    fed: if fed.is_empty() {
                        -1.
                    } else {
                        fed.iter().sum::<f64>() / fed.len() as f64
                    },
                    stock_days: food / f64::from(p.town.people.max(1)),
                    near_players: r["near"].as_array().is_some_and(|v| v.iter().any(|x| x == id)),
                })
            })
            .collect()
    }
}

#[cfg(test)]
#[path = "production_tests.rs"]
mod production_tests;

#[cfg(test)]
#[path = "crossing_tests.rs"]
mod crossing_tests;
