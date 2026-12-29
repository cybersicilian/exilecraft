//! The economy's database (docs/economy.md § What runs where, #1920, #2127). It is the economy's source of truth, run
//! at full fidelity whether or not anyone is near (Ian, 2026-12-03): every townsperson keeps their day on the game's
//! clock, works their trade in real steps, is paid, eats, and buys from their own purse; caravans carry goods along
//! the roads and take the road's time. The rules are the rules crate's `econ::life`; this module keeps the rows and
//! the clock. A running game pushes its world's shape (`econ_push`), beats the clock (`econ_beat`) and sends what its
//! players changed (`econ_sync`); it reads the rest back. Every table is public to read, so the page subscribes with no
//! login; only a world's owner shapes it, and only the schedule runs it.

mod clock;
mod factory;
mod links;
pub(crate) mod rows;
mod seed;
mod snap;
mod town_day;

use exile_sim_rules::econ::life::{self, DAY_TICKS, SLICE};
use exile_sim_rules::simcore::clock::{Move, Pace, TICKS_PER_SECOND};
use factory::factory_line;
use rows::*;
use serde::Deserialize;
use spacetimedb::{Identity, ReducerContext, ScheduleAt, Table, TimeDuration, reducer};
use std::collections::BTreeMap;

/// How the economy's time follows the game's: the sim core's one clock model (`simcore::clock`), tested there.
const PACE: Pace = Pace::ECONOMY;
const _: () = assert!(PACE.slice == SLICE, "the clock runs in the rules' slices");

#[reducer(init)]
pub fn init(ctx: &ReducerContext) {
    crate::contract::publish(ctx);
    start_clock(ctx);
}

fn start_clock(ctx: &ReducerContext) {
    if ctx.db.econ_clock().iter().next().is_none() {
        let every = TimeDuration::from_micros(SLICE / TICKS_PER_SECOND * 1_000_000);
        ctx.db.econ_clock().insert(EconClock { id: 0, scheduled_at: ScheduleAt::Interval(every) });
    }
}

/// A world's key: its owner's identity (hex) and its name. One identity per world (#2320): the realm's history and
/// its economy are the same caller's, so the realm finds its economy by this key.
pub(crate) fn key(ctx: &ReducerContext, name: &str) -> String {
    owned(ctx.sender(), name)
}

pub(crate) fn owned(owner: Identity, name: &str) -> String {
    format!("{}:{name}", owner.to_hex())
}

/// The game's world as it stands (Exile Commons `EconomyView` JSON, version 1): its shape, and its clock. A world new
/// to the database comes in whole; one it knows keeps what its people have done (see `seed`).
#[reducer]
pub fn econ_push(ctx: &ReducerContext, name: String, snapshot: String) -> Result<(), String> {
    let s: snap::Snapshot = serde_json::from_str(&snapshot).map_err(|e| format!("not an economy: {e}"))?;
    if !s.policy.valid() { return Err("invalid economic policy".into()); }
    if s.version != 1 {
        return Err(format!("economy version {} is not 1", s.version));
    }
    let time = if s.time > 0 { s.time } else { s.day * DAY_TICKS };
    let key = key(ctx, &name);
    let inflation = s.inflation.as_ref().and_then(|i| serde_json::to_string(i).ok());
    let w = match ctx.db.econ_world().key().find(&key) {
        Some(w) => ctx.db.econ_world().id().update(EconWorld {
            sample: s.sample, game_time: beat(ctx, &w, time), heard_at: ctx.timestamp, pushed_at: ctx.timestamp,
            // A game that sends its census reads the level back: the database's own stands (#2323).
            price_level: if inflation.is_some() { w.price_level } else { s.price_level },
            inflation: inflation.or(w.inflation.clone()), ..w
        }),
        None => {
            crate::let_in(ctx)?;   // a new world needs the server's key, as a new history does (#1773)
            let aligned = time.div_euclid(SLICE) * SLICE;
            ctx.db.econ_world().insert(EconWorld {
                id: 0, key, owner: ctx.sender(), name, sample: s.sample, price_level: s.price_level, time: aligned,
                day: aligned.div_euclid(DAY_TICKS), game_time: time, heard_at: ctx.timestamp, pushed_at: ctx.timestamp,
                inflation,
            })
        }
    };
    seed::reconcile(ctx, w.id, &s);
    start_clock(ctx);
    Ok(())
}

/// The game's clock: its overworld day time now. Sent every half minute while the game runs. It only moves the
/// world's time on (a night slept through); a game behind the world was off, and the world kept going without it.
#[reducer]
pub fn econ_beat(ctx: &ReducerContext, name: String, time: i64) -> Result<(), String> {
    let w = ctx.db.econ_world().key().find(key(ctx, &name)).ok_or("no such world")?;
    ctx.db.econ_world().id().update(EconWorld { game_time: beat(ctx, &w, time), heard_at: ctx.timestamp, ..w });
    Ok(())
}

/// The heartbeat to keep when the game says its time is `time` (`Pace::beat`).
fn beat(ctx: &ReducerContext, w: &EconWorld, time: i64) -> i64 {
    PACE.beat(w.game_time, since(ctx, w), time)
}

fn since(ctx: &ReducerContext, w: &EconWorld) -> i64 {
    ctx.timestamp.duration_since(w.heard_at).map_or(0, |d| d.as_millis() as i64)
}

/// What the game's players changed in a town since its last read: units of a good in its stores, coin in its treasury
/// and in its people's purses (a sale at a stall, a lesson paid for, a gift). Added to the database's figures.
#[derive(Deserialize, Default)]
#[serde(default)]
struct Delta {
    stock: BTreeMap<String, f64>,
    treasury: i64,
    purses: BTreeMap<String, i64>,
}

#[reducer]
pub fn econ_sync(ctx: &ReducerContext, name: String, deltas: String) -> Result<(), String> {
    let w = ctx.db.econ_world().key().find(key(ctx, &name)).ok_or("no such world")?;
    let deltas: BTreeMap<String, Delta> = serde_json::from_str(&deltas).map_err(|e| format!("not deltas: {e}"))?;
    for (town, d) in deltas {
        if let Some(t) = ctx.db.econ_town().world().filter(w.id).find(|t| t.town == town) {
            if d.treasury != 0 {
                ctx.db.econ_town().id().update(EconTown { treasury: t.treasury + d.treasury, ..t });
            }
        }
        let markets: Vec<EconMarket> =
            ctx.db.econ_market().world().filter(w.id).filter(|m| m.town == town && d.stock.contains_key(&m.good)).collect();
        for m in markets {
            let stock = (m.stock + d.stock[&m.good]).max(0.0);
            ctx.db.econ_market().id().update(EconMarket { stock, ..m });
        }
        let people: Vec<EconPerson> = ctx.db.econ_person().world().filter(w.id)
            .filter(|p| p.town == town && d.purses.contains_key(&p.person)).collect();
        for p in people {
            let purse = (p.purse + d.purses[&p.person]).max(0);
            ctx.db.econ_person().id().update(EconPerson { purse, ..p });
        }
    }
    Ok(())
}

/// Cargo a caravan lost on the road in the game (#2212): robbed or killed by a player who met it, or sold off its cart.
/// Taken off its load by the rules' `life::lose`; it arrives with what is left. One already in is past losing.
#[reducer]
pub fn econ_lose(ctx: &ReducerContext, name: String, caravan: u64, cargo: f64) -> Result<(), String> {
    let w = ctx.db.econ_world().key().find(key(ctx, &name)).ok_or("no such world")?;
    let c = ctx.db.econ_caravan().id().find(caravan).filter(|c| c.world == w.id).ok_or("no such caravan")?;
    if !c.arrived {
        ctx.db.econ_caravan().id().update(EconCaravan { cargo: life::lose(c.cargo, cargo), ..c });
    }
    Ok(())
}

/// Hands the caller's world of that name, whole, to the identity `to` (hex): its towns, people, caravans and factory
/// lines go with it, keyed by the world's id. One identity per world (#2320): a game whose economy had an identity of
/// its own calls this once, as that old identity, to move the world under the world's one identity. Refused when `to`
/// already has a world of that name.
#[reducer]
pub fn econ_rekey(ctx: &ReducerContext, name: String, to: String) -> Result<(), String> {
    let w = ctx.db.econ_world().key().find(key(ctx, &name)).ok_or("no such world")?;
    let to = Identity::from_hex(to.trim()).map_err(|e| format!("not an identity: {e}"))?;
    let key = owned(to, &name);
    if ctx.db.econ_world().key().find(&key).is_some() {
        return Err(format!("{to} already has a world named {name}"));
    }
    ctx.db.econ_world().id().update(EconWorld { key, owner: to, ..w });
    Ok(())
}

/// Takes the caller's world of that name off the database.
#[reducer]
pub fn econ_forget(ctx: &ReducerContext, name: String) -> Result<(), String> {
    let w = ctx.db.econ_world().key().find(key(ctx, &name)).ok_or("no such world")?;
    ctx.db.econ_good().world().delete(w.id);
    ctx.db.econ_recipe().world().delete(w.id);
    ctx.db.econ_process().world().delete(w.id);
    ctx.db.econ_town().world().delete(w.id);
    ctx.db.econ_market().world().delete(w.id);
    ctx.db.econ_person().world().delete(w.id);
    ctx.db.econ_driver().world().delete(w.id);
    ctx.db.econ_road().world().delete(w.id);
    ctx.db.econ_caravan().world().delete(w.id);
    ctx.db.econ_price().world().delete(w.id);
    ctx.db.econ_gone().world().delete(w.id);
    ctx.db.econ_move().world().delete(w.id);
    let lines: Vec<u64> = ctx.db.factory_line().world().filter(w.id).map(|l| l.id).collect();
    lines.into_iter().for_each(|l| factory::forget(ctx, l));
    ctx.db.econ_world().id().delete(w.id);
    Ok(())
}

/// The clock (scheduled every five seconds): each running world up to the game's time now.
#[reducer]
pub fn econ_tick(ctx: &ReducerContext, _clock: EconClock) -> Result<(), String> {
    if ctx.sender() != ctx.database_identity() {
        return Err("only the schedule runs the economy".into());
    }
    crate::contract::publish(ctx); // a module published over an older one finds its contract here
    let worlds: Vec<EconWorld> = ctx.db.econ_world().iter().collect();
    for w in worlds {
        let to = match PACE.next(w.time, game_now(ctx, &w)) {
            Move::Stand => continue,
            Move::Jump(t) => {
                ctx.db.econ_world().id().update(EconWorld { time: t, ..w });
                continue;
            }
            Move::Run(to) => to,
        };
        let mut loaded = clock::load(ctx, &w);
        let report = life::advance(&mut loaded.world, to);
        let price_level = clock::price_level(&mut loaded, w.inflation.as_deref(), report.dawns.len());
        let time = loaded.world.time;
        let w = EconWorld { time, day: time.div_euclid(DAY_TICKS), price_level, ..w };
        clock::store(ctx, &w, loaded, &report);
        town_day::dawn(ctx, &w, report.dawns.len()); // needs, safety, bedrooms, migrants and upkeep (#2324)
        links::grow(ctx, w.id, report.dawns.len()); // the towns' builders lay their links (#2326)
        factory::run(ctx, &w);
        let w = ctx.db.econ_world().id().update(w);
        crate::seasons::poke(ctx, &w); // a realm on this clock whose season has come (#2322)
    }
    Ok(())
}

/// The world's time now: a sample world's own clock, else the last heartbeat run on at the game's pace, whether or
/// not the game is still there (Ian, 2026-12-05: time and seasons go on while nobody plays).
fn game_now(ctx: &ReducerContext, w: &EconWorld) -> Option<i64> {
    if w.sample {
        return Some(w.time + SLICE);
    }
    PACE.now(w.game_time, since(ctx, w))
}
