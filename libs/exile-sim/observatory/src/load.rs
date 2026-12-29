//! Rehydrate a game export or an atomic frame of live rows. Never query a server in a replay.
use exile_sim_rules::econ::{
    Kind,
    life::*,
    season::Way,
    snapshot::{Snapshot, road_kind},
    trade::{Good, Road, Town},
};
use std::collections::{BTreeMap, BTreeSet};

pub fn world(s: &Snapshot) -> Result<World, &'static str> {
    if s.version != 1
        || s.towns.is_empty()
        || s.goods.is_empty()
        || s.price_level <= 0.
        || !s.policy.valid()
    {
        return Err("Expected an Exilecraft version 1 economy with towns, goods and prices.");
    }
    let kind = |need| if need { Kind::Need } else { Kind::Want };
    let mut ids = BTreeMap::new();
    let mut needs = BTreeSet::new();
    let mut places = Vec::new();
    for (i, t) in s.towns.iter().enumerate() {
        if t.id.is_empty() || ids.insert(&t.id, i as i32).is_some() {
            return Err("Duplicate or missing town.");
        }
        let room_verbs = t.room_verbs.clone().unwrap_or_default();
        let mut town = Town {
            id: i as i32,
            people: t.population,
            treasury: t.treasury,
            stock: BTreeMap::new(),
            makes: BTreeMap::new(),
            uses: BTreeMap::new(),
            month: t.month.filter(|m| (0..12).contains(m)),
            swing: t.swing.unwrap_or(1.),
            keeps: BTreeMap::new(),
            spoil_factors: room_verbs.keep.clone(),
        };
        let mut tally = t.accounts.clone().unwrap_or_else(|| Tally {
            policy: s.policy.clone(),
            ..Default::default()
        });
        tally.ring_factor = s.ring_factor(t);
        if !tally.policy.valid() {
            return Err("Invalid policy.");
        }
        for m in &t.market {
            if m.need {
                needs.insert(&m.good);
            }
            town.stock.insert(m.good.clone(), m.stock);
            town.uses.insert(m.good.clone(), m.per_day);
            if m.keep > 0. {
                town.keeps.insert(m.good.clone(), m.keep);
            }
            if let Some(met) = m.met {
                tally.met.insert(m.good.clone(), met);
            }
            if m.asked > 0. {
                tally.today.insert(m.good.clone(), [m.asked, m.got]);
            }
        }
        let people = t
            .people
            .iter()
            .map(|p| Person {
                id: p.id.clone(),
                trade: p
                    .trade
                    .clone()
                    .filter(|tr| !t.real_work.contains(tr))
                    .unwrap_or_default(),
                level: p.level.max(1),
                child: p.child,
                offset: p.offset,
                purse: p.purse,
                mood: p.mood,
                appetite: p
                    .appetite
                    .iter()
                    .map(|(k, a)| {
                        (
                            k.clone(),
                            Portion {
                                per_day: a.per_day,
                                kind: kind(a.kind == "need"),
                            },
                        )
                    })
                    .collect(),
                task: p.task,
                phase: p.phase,
                made: p.made,
                wage: p.wage,
                needs_met: p.needs_met.unwrap_or(-1.),
                wants_met: p.wants_met.unwrap_or(-1.),
                fed: p.fed.unwrap_or(-1.),
            })
            .collect();
        places.push(Place {
            town,
            people,
            spent: t.spent,
            wages: t.wages,
            alms: t.alms,
            tally,
            room_verbs,
        });
    }
    let goods = s
        .goods
        .iter()
        .map(|g| Good {
            id: g.id.clone(),
            base: g.base,
            food: g.food,
            kind: kind(needs.contains(&g.id)),
            per_head: 0.,
            spoil: g.spoil,
            season_yield: g.season_yield.clone(),
        })
        .collect();
    let mut recipes = BTreeMap::new();
    for r in &s.recipes {
        let recipe = Recipe {
            product: r.product.clone(),
            output: r.output,
            inputs: r.inputs.clone(),
            stroke_ticks: r.stroke_ticks,
            acts: s.station(r).unwrap_or_else(|| r.acts.clone()),
            off_season: r.off_season.clone().filter(|v| !v.is_empty()),
            surplus: r.surplus,
        };
        if recipe.acts.is_empty() && recipe.strokes() > 10000 {
            return Err("Station recipe exceeds replay limit.");
        }
        recipes.insert(r.trade.clone(), recipe);
    }
    let routes = s
        .links
        .iter()
        .filter_map(|l| {
            let (pace, loss) = road_kind(&l.kind);
            Some(Route {
                road: Road {
                    a: *ids.get(&l.a)?,
                    b: *ids.get(&l.b)?,
                    cargo_per_day: l.cargo_per_day,
                    loss,
                    open: l.carries,
                    toll_permille: 0,
                },
                length: l.length,
                pace: if l.pace > 0. { l.pace } else { pace },
                owed: l.balances,
                terrain: l.terrain.max(1.),
                way: Way::of(&l.kind, l.sea),
                pass: l.pass,
            })
        })
        .collect();
    let time = if s.time > 0 {
        s.time / SLICE * SLICE
    } else {
        s.day * DAY_TICKS
    };
    let caravans = s
        .shipments
        .iter()
        .filter(|c| c.on_road)
        .filter_map(|c| {
            Some(Caravan {
                from: *ids.get(&c.from)?,
                to: *ids.get(&c.to)?,
                good: c.good.clone(),
                cargo: c.units,
                paid: c.paid,
                toll: c.toll,
                left: time,
                arrives: time + c.arrives_in,
            })
        })
        .collect();
    Ok(World {
        time,
        price_level: s.price_level,
        goods,
        recipes,
        places,
        routes,
        caravans,
    })
}
