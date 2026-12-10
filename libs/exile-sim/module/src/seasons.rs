//! The realm's seasons on the economy's clock (#2322; the rules crate's `simcore::calendar`). A world whose game sets
//! a clock (`realm_clock`: its calendar and its latest economy report) turns its seasons here, when the economy's
//! time crosses a season of its reckoning, whether or not the game is running (Ian, 2026-12-05: "time should progress
//! (as should seasons) even when players aren't around"). The game then only reads its seasons back (`look`,
//! `my_seasons`). Each season runs in a reducer of its own, one per economy tick at most, so a season that fails rolls
//! back only itself, never the economy's clock, and a world far behind catches up a season every five seconds.

use crate::econ::rows::{EconWorld, econ_world};
use crate::rows::world;
use crate::towns;
use exile_sim_rules::simcore::calendar::SeasonClock;
use spacetimedb::{ReducerContext, ScheduleAt, Table, TimeDuration, Timestamp, reducer, table};

/// A world's clock: which economy it turns on, its calendar (`SeasonClock` JSON) and the game's last economy report
/// (`towns::EconomyReport` JSON: the land each town stands in, the towns a player is near, the companies). Private.
#[table(accessor = realm_clocks)]
pub struct RealmClock {
    #[primary_key]
    pub world: u64,
    #[index(btree)]
    pub economy: u64,
    pub calendar: String,
    pub report: String,
}

/// A season due (scheduled once, now).
#[table(accessor = realm_turn, scheduled(realm_season))]
pub struct RealmTurn {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    pub scheduled_at: ScheduleAt,
    #[index(btree)]
    pub world: u64,
    /// When it was asked for: one still here a minute on failed, and is asked for again.
    pub asked: Timestamp,
}

const STALE_MS: u128 = 60_000;

/// Sets the caller's world to turn on its economy's clock: `calendar` (`SeasonClock`) and `report` (an economy turn
/// report, as `turn` takes) replace the last ones. Sent again whenever the game's report changes. An empty report takes
/// the clock off, and the game turns the world again.
#[reducer]
pub fn realm_clock(ctx: &ReducerContext, world: u64, calendar: String, report: String) -> Result<(), String> {
    let mut w = crate::made(ctx, world)?;
    if report.is_empty() {
        ctx.db.realm_clocks().world().delete(world);
        if w.clocked {
            w.clocked = false;
            ctx.db.world().id().update(w);
        }
        return Ok(());
    }
    let clock: SeasonClock = crate::parse("calendar", &calendar)?;
    clock.check()?;
    if !towns::on_economy(&report) {
        return Err("a clock turns on an economy: the report names none".into());
    }
    let r: towns::EconomyReport = crate::parse("economy report", &report)?;
    let econ = ctx.db.econ_world().key().find(crate::econ::owned(w.owner, &r.economy))
        .ok_or_else(|| format!("no economy named {} for this world: push it first", r.economy))?;
    let row = RealmClock { world, economy: econ.id, calendar, report };
    if ctx.db.realm_clocks().world().find(world).is_some() {
        ctx.db.realm_clocks().world().update(row);
    } else {
        ctx.db.realm_clocks().insert(row);
    }
    if !w.clocked {
        w.clocked = true;
        ctx.db.world().id().update(w);
    }
    poke(ctx, &econ);
    Ok(())
}

/// After the economy's clock ran a world (`econ_tick`): a season is asked for each realm on it that is behind its
/// calendar, unless one is already asked for.
pub fn poke(ctx: &ReducerContext, econ: &EconWorld) {
    for c in ctx.db.realm_clocks().economy().filter(econ.id) {
        let Ok(clock) = serde_json::from_str::<SeasonClock>(&c.calendar) else { continue };
        let Some(w) = ctx.db.world().id().find(c.world) else { continue };
        if w.making() || i64::from(w.turn) >= clock.due(econ.time) {
            continue;
        }
        let mut waiting = false;
        for t in ctx.db.realm_turn().world().filter(c.world).collect::<Vec<_>>() {
            if ctx.timestamp.duration_since(t.asked).is_some_and(|d| d.as_millis() > STALE_MS) {
                ctx.db.realm_turn().id().delete(t.id);
            } else {
                waiting = true;
            }
        }
        if !waiting {
            let at = ctx.timestamp + TimeDuration::from_micros(1);
            ctx.db.realm_turn().insert(RealmTurn { id: 0, scheduled_at: at.into(), world: c.world, asked: ctx.timestamp });
        }
    }
}

/// One season of a clocked world, if its calendar still has it behind.
#[reducer]
pub fn realm_season(ctx: &ReducerContext, t: RealmTurn) -> Result<(), String> {
    if ctx.sender() != ctx.database_identity() {
        return Err("only the clock turns a world's seasons".into());
    }
    let Some(c) = ctx.db.realm_clocks().world().find(t.world) else { return Ok(()) };
    let Some(econ) = ctx.db.econ_world().id().find(c.economy) else { return Ok(()) };
    let clock: SeasonClock = crate::parse("calendar", &c.calendar)?;
    let Some(mut w) = ctx.db.world().id().find(t.world) else { return Ok(()) };
    if w.making() || !w.clocked || i64::from(w.turn) >= clock.due(econ.time) {
        return Ok(());
    }
    let shown = (w.from_turn, w.to_turn);
    crate::season(ctx, &mut w, &c.report)?;
    w.show(shown.0, shown.1); // what the game is reading stays put: it listens for this season with `look`
    ctx.db.world().id().update(w);
    Ok(())
}
