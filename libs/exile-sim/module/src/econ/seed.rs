//! A push from the game, reconciled with what the clock has made of the world (docs/economy.md § What runs where).
//! The game owns the world's shape: its goods and trades, its towns and who lives there, their levels, moods and
//! appetites, and its roads. The clock owns what those people have done with it: stores, treasuries, purses, the
//! step each one is at, and the caravans on the road. A town, market or person the database has never seen comes in
//! with the game's figures; one it knows keeps its own. The game's local changes (a player's trade) come as deltas
//! through `econ_sync`, never as a push. The dead are the database's too: a person the realm's season killed
//! (`econ_gone`, #2321) is not brought back by a push that still has them, before the game has buried them. So are
//! the town day's doings (#2324): a person's five needs and whether their bedroom is their own, once the database has
//! seen them, and where a migrant lives: one the dawn moved (`econ_move`) stays in the new town however the push has
//! them, until the game has read the move and pushes them there.

use crate::econ::links;
use crate::econ::rows::*;
use crate::econ::snap;
use exile_sim_rules::econ::dawn::{self, Home, Moved};
use spacetimedb::{ReducerContext, Table};
use std::collections::{BTreeMap, BTreeSet};

/// A caravan's pace in blocks a tick and the share of its cargo lost on the way, by the link's kind (Commons
/// `Transport.Kind`: a trail is slow and lossy, a train fast and safe).
pub fn road_kind(kind: &str) -> (f64, f64) {
    match kind.to_ascii_lowercase().as_str() {
        "trail" => (0.10, 0.15),
        "river" => (0.20, 0.05),
        "train" | "rail" => (0.60, 0.0),
        _ => (0.15, 0.05),
    }
}

pub fn reconcile(ctx: &ReducerContext, w: u64, s: &snap::Snapshot) {
    shape(ctx, w, s);
    let gone = unburied(ctx, w, s);
    let moved = unread(ctx, w, s, &gone);
    let away = |town: &str, people: &[snap::Person]| {
        let left = people.iter().filter(|p| moved.iter().any(|m| m.person == p.id && m.to != town)).count() as i32;
        let came = moved.iter().filter(|m| m.to == town && !people.iter().any(|p| p.id == m.person)).count() as i32;
        came - left
    };
    let old_towns: BTreeMap<String, EconTown> = ctx.db.econ_town().world().filter(w).map(|t| (t.town.clone(), t)).collect();
    for t in &s.towns {
        let dead = t.people.iter().filter(|p| gone.contains(&p.id)).count() as i32;
        let row = EconTown {
            id: 0, world: w, town: t.id.clone(), name: t.name.clone(), tier: t.tier.clone(),
            population: (t.population - dead + away(&t.id, &t.people)).max(0),
            treasury: t.treasury, mood: t.mood, dimension: t.dimension.clone(), x: t.x, z: t.z, purses: t.purses,
            wages: t.wages, spent: t.spent, alms: t.alms, month: t.month.unwrap_or(UNKNOWN_MONTH), swing: t.swing.unwrap_or(1.0),
            features: serde_json::to_string(&t.features).ok(),
            room_verbs: t.room_verbs.as_ref().filter(|v| !v.is_empty()).and_then(|v| serde_json::to_string(v).ok()),
            // The game counts the rooms; a migrant it has not read yet has theirs already (#2324).
            census: t.census.as_ref().and_then(|c| {
                let c = dawn::Census { free_bedrooms: dawn::bedrooms(c.free_bedrooms, &t.id, &moved), ..c.clone() };
                serde_json::to_string(&c).ok()
            }),
        };
        match old_towns.get(&t.id) {
            Some(o) => {
                ctx.db.econ_town().id().update(EconTown {
                    id: o.id, treasury: o.treasury, wages: o.wages, spent: o.spent, alms: o.alms, purses: o.purses, ..row
                });
            }
            None => {
                ctx.db.econ_town().insert(row);
            }
        }
    }
    let here: std::collections::BTreeSet<&str> = s.towns.iter().map(|t| t.id.as_str()).collect();
    for o in old_towns.values().filter(|o| !here.contains(o.town.as_str())) {
        ctx.db.econ_town().id().delete(o.id);
    }
    markets(ctx, w, s);
    people(ctx, w, s, &gone, &moved);
}

/// The dawn's moves the game has not caught up with (#2324): a mover its push still has somewhere else. One it has
/// where they live now, or no longer has at all (or who has died since), is read, and forgotten here.
fn unread(ctx: &ReducerContext, w: u64, s: &snap::Snapshot, gone: &BTreeSet<String>) -> Vec<Moved> {
    let pushed: BTreeMap<&str, &str> =
        s.towns.iter().flat_map(|t| t.people.iter().map(|p| (p.id.as_str(), t.id.as_str()))).collect();
    let mut moved = Vec::new();
    for m in ctx.db.econ_move().world().filter(w).collect::<Vec<_>>() {
        match pushed.get(m.person.as_str()) {
            Some(town) if *town != m.to_town && !gone.contains(&m.person) => {
                moved.push(Moved { person: m.person, from: m.from_town, to: m.to_town, freed: m.freed });
            }
            _ => {
                ctx.db.econ_move().id().delete(m.id);
            }
        }
    }
    moved
}

/// The dead the game has not yet buried (still in its push); the ones it has are forgotten here.
fn unburied(ctx: &ReducerContext, w: u64, s: &snap::Snapshot) -> BTreeSet<String> {
    let pushed: BTreeSet<&str> = s.towns.iter().flat_map(|t| t.people.iter().map(|p| p.id.as_str())).collect();
    let mut gone = BTreeSet::new();
    for g in ctx.db.econ_gone().world().filter(w).collect::<Vec<_>>() {
        if pushed.contains(g.person.as_str()) {
            gone.insert(g.person);
        } else {
            ctx.db.econ_gone().id().delete(g.id);
        }
    }
    gone
}

/// Goods, trades, demand drivers and roads: the game's, replaced whole (roads keep the tolls they owe).
fn shape(ctx: &ReducerContext, w: u64, s: &snap::Snapshot) {
    ctx.db.econ_good().world().delete(w);
    for g in &s.goods {
        ctx.db.econ_good().insert(EconGood {
            id: 0, world: w, good: g.id.clone(), base: g.base, kind: g.kind.clone(), food: g.food,
            min_tier: g.min_tier.clone(), spoil: g.spoil,
            season_yield: (!g.season_yield.is_empty()).then(|| serde_json::to_string(&g.season_yield).unwrap_or_default()),
        });
    }
    ctx.db.econ_recipe().world().delete(w);
    for r in &s.recipes {
        ctx.db.econ_recipe().insert(EconRecipe {
            id: 0, world: w, trade: r.trade.clone(), product: r.product.clone(), output: r.output,
            inputs: serde_json::to_string(&r.inputs).unwrap_or_default(), stroke_ticks: r.stroke_ticks,
            off_season: r.off_season.clone().filter(|o| !o.is_empty()), surplus: r.surplus,
        });
    }
    ctx.db.econ_process().world().delete(w);
    for r in &s.recipes {
        let made = |p: &&exile_sim_rules::econ::steps::Process| {
            let key = p.product.item.clone().or_else(|| p.product.tag.as_ref().map(|t| format!("#{}", t.trim_start_matches('#'))));
            key.and_then(|k| s.items.get(&k)).is_some_and(|g| *g == r.product)
        };
        let tier = r.tier.max(1);
        let Some(p) = s.processes.iter().filter(made).filter(|p| p.tier <= tier).max_by_key(|p| p.tier) else { continue };
        let acts = p.acts(tier, &s.items);
        ctx.db.econ_process().insert(EconProcess {
            id: 0, world: w, trade: r.trade.clone(), acts: serde_json::to_string(&acts).unwrap_or_default(),
        });
    }
    ctx.db.econ_driver().world().delete(w);
    for t in &s.towns {
        for d in &t.demand {
            ctx.db.econ_driver().insert(EconDriver {
                id: 0, world: w, town: t.id.clone(), trait_name: d.trait_name.clone(), people: d.people,
                adds: serde_json::to_string(&d.adds).unwrap_or_default(), scale: d.scale,
            });
        }
    }
    let old: BTreeMap<(String, String), EconRoad> =
        ctx.db.econ_road().world().filter(w).map(|r| ((r.a.clone(), r.b.clone()), r)).collect();
    ctx.db.econ_road().world().delete(w);
    for l in &s.links {
        let was = old.get(&(l.a.clone(), l.b.clone()));
        let (ab, ba) = was.map_or((0, 0), |r| (r.owed_ab, r.owed_ba));
        let (kind, building, laid) = links::kept(was, l);
        let carries = if kind == l.kind { l.carries } else { links::carries(&kind, l) };
        let cargo_per_day = if kind == l.kind { l.cargo_per_day } else { links::cargo(&kind, l.cargo_per_day) };
        ctx.db.econ_road().insert(EconRoad {
            id: 0, world: w, a: l.a.clone(), b: l.b.clone(), pace: road_kind(&kind).0, kind, length: l.length, carries,
            cargo_per_day, owed: l.owed, owed_ab: ab, owed_ba: ba,
            terrain: if l.terrain >= 1.0 { l.terrain } else { 1.0 }, sea: l.sea, pass: l.pass, building, laid,
            trunk: l.trunk,
        });
    }
}

fn markets(ctx: &ReducerContext, w: u64, s: &snap::Snapshot) {
    let mut old: BTreeMap<(String, String), EconMarket> =
        ctx.db.econ_market().world().filter(w).map(|m| ((m.town.clone(), m.good.clone()), m)).collect();
    for t in &s.towns {
        for m in &t.market {
            let row = EconMarket {
                id: 0, world: w, town: t.id.clone(), good: m.good.clone(), stock: m.stock, target: m.target,
                per_day: m.per_day, makes: 0.0, need: m.need, ratio: m.ratio, price: m.price, reserve: m.reserve,
                met: m.met.unwrap_or(-1.0), keep: m.keep, asked: 0.0, got: 0.0,
            };
            match old.remove(&(t.id.clone(), m.good.clone())) {
                Some(o) => {
                    ctx.db.econ_market().id().update(EconMarket {
                        id: o.id, stock: o.stock, makes: o.makes, ratio: o.ratio, price: o.price, met: o.met, asked: o.asked, got: o.got, ..row
                    });
                }
                None => {
                    ctx.db.econ_market().insert(row);
                }
            }
        }
    }
    for o in old.into_values() {
        ctx.db.econ_market().id().delete(o.id);
    }
}

/// A person's needs and bedroom as columns: the database's once it has them (`dawn::keep`), the game's before.
fn settled(old: Option<&EconPerson>, pushed: Option<&Home>) -> (Option<String>, [f64; 5], bool, Option<f64>) {
    let Some(pushed) = pushed else { return (None, [NEED_UNKNOWN; 5], true, None) };
    let known = old.filter(|o| o.need_food >= 0.0).map(|o| {
        let mut h = pushed.clone();
        (h.needs.food, h.needs.home, h.needs.work, h.needs.safety, h.needs.community) =
            (o.need_food, o.need_home, o.need_work, o.need_safety, o.need_community);
        h.owns_bedroom = o.own_room;
        h
    });
    let h = known.map_or_else(|| pushed.clone(), |k| dawn::keep(&k, pushed));
    let n = &h.needs;
    (serde_json::to_string(&h).ok(), [n.food, n.home, n.work, n.safety, n.community], h.owns_bedroom, Some(n.mood()))
}

fn people(ctx: &ReducerContext, w: u64, s: &snap::Snapshot, gone: &BTreeSet<String>, moved: &[Moved]) {
    let mut old: BTreeMap<String, EconPerson> =
        ctx.db.econ_person().world().filter(w).map(|p| (p.person.clone(), p)).collect();
    for t in &s.towns {
        for p in t.people.iter().filter(|p| !gone.contains(&p.id)) {
            // A trade the game works in the world makes no figure here (#2467): an empty trade makes nothing.
            let trade = p.trade.clone().filter(|tr| !t.real_work.contains(tr)).unwrap_or_default();
            // Someone the dawn moved lives where it put them, until the game has read the move (#2324).
            let town = moved.iter().find(|m| m.person == p.id).map_or_else(|| t.id.clone(), |m| m.to.clone());
            let (home, [need_food, need_home, need_work, need_safety, need_community], own_room, mood) =
                settled(old.get(&p.id), p.home.as_ref());
            let row = EconPerson {
                id: 0, world: w, town, person: p.id.clone(), trade,
                specialist: p.specialist.clone().unwrap_or_default(), child: p.child, level: p.level.max(1),
                offset: p.offset, purse: p.purse, wage: p.wage, mood: mood.unwrap_or(p.mood), needs_met: p.needs_met.unwrap_or(-1.0),
                wants_met: p.wants_met.unwrap_or(-1.0), fed: -1.0,
                appetite: serde_json::to_string(&p.appetite).unwrap_or_default(), phase: String::new(),
                step: "Idle".into(), step_left: 0, step_index: 0, made: 0.0,
                home, need_food, need_home, need_work, need_safety, need_community, own_room,
            };
            match old.remove(&p.id) {
                Some(o) => {
                    let same_trade = o.trade == row.trade;
                    ctx.db.econ_person().id().update(EconPerson {
                        id: o.id, purse: o.purse, wage: o.wage, needs_met: o.needs_met, wants_met: o.wants_met,
                        fed: o.fed, phase: o.phase,
                        step: if same_trade { o.step } else { row.step.clone() },
                        step_left: if same_trade { o.step_left } else { 0 },
                        step_index: if same_trade { o.step_index } else { 0 },
                        made: if same_trade { o.made } else { 0.0 },
                        ..row
                    });
                }
                None => {
                    ctx.db.econ_person().insert(row);
                }
            }
        }
    }
    for o in old.into_values() {
        ctx.db.econ_person().id().delete(o.id);
    }
}
