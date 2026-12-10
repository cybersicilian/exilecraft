//! A server's world database (docs/spacetime.md): one per game server, named `exile-<uuid>`, holding its worlds'
//! history and politics (here) and their economy (`econ`). Each world is owned by the identity that made it, and only
//! that identity can read or change its history: those tables are private and the views show a caller its own rows.
//! The rules are `exile-sim-rules`; here are only rows, who may write them, and when. The story director, ties and pace
//! over a world's history are `story` (#2437).

mod contract;
mod econ;
mod far;
mod rows;
mod seasons;
mod sim;
mod story;
mod towns;

use rows::{Admitted, Deed, Gate, Ground, Ledger, Season, Slice, World};
use rows::{admitted, deed, gate, ground, ledger, ledger__view, season, season__view, slice, world, world__view};
use sim::{Act, Report, Sim, Spec};
use spacetimedb::{ReducerContext, Table, TimeDuration, ViewContext, reducer, view};

/// Seasons of history in one slice: a few tens of milliseconds, since a long reducer holds up every other world.
const SLICE: i32 = 8;
/// Seasons an older save may go back.
const KEPT: i32 = 8;
/// Most seasons one look at the chronicle may ask for.
const LOOK: i32 = 400;

/// Most worlds one identity may make, and the largest spec, so nobody spends the database on one caller (#1773).
/// A full globe's lands came to 159 KB on 2026-12-06, so 64 KiB refused every real world its history; 512 KiB leaves
/// room for a larger map and still bounds what one caller stores (8 worlds × 512 KiB).
const WORLDS_EACH: usize = 8;
const SPEC_BYTES: usize = 512 * 1024;

/// Sets the key a server shows to make worlds (#1773). The first caller keeps the gate; only it may change the key
/// after. Whoever publishes the database sets it straight away; until then the gate stands open, as on a local server.
#[reducer]
pub fn set_gate(ctx: &ReducerContext, key: String) -> Result<(), String> {
    if key.len() < 16 {
        return Err("a key needs at least 16 characters".into());
    }
    match ctx.db.gate().id().find(0) {
        Some(g) if g.keeper != ctx.sender() => Err("the gate is someone else's".into()),
        Some(g) => {
            ctx.db.gate().id().update(Gate { key, ..g });
            Ok(())
        }
        None => {
            ctx.db.gate().insert(Gate { id: 0, key, keeper: ctx.sender() });
            Ok(())
        }
    }
}

/// Lets the caller make worlds, when it shows the gate's key (from the server's `EXILE_SIM_KEY`, never the pack).
#[reducer]
pub fn admit(ctx: &ReducerContext, key: String) -> Result<(), String> {
    match ctx.db.gate().id().find(0) {
        Some(g) if g.key != key => Err("wrong key".into()),
        _ => {
            if ctx.db.admitted().who().find(ctx.sender()).is_none() {
                ctx.db.admitted().insert(Admitted { who: ctx.sender() });
            }
            Ok(())
        }
    }
}

/// Whether the caller may make a world here, of either kind: always until the gate is set, then only once admitted.
pub(crate) fn let_in(ctx: &ReducerContext) -> Result<(), String> {
    if ctx.db.gate().id().find(0).is_some() && ctx.db.admitted().who().find(ctx.sender()).is_none() {
        return Err("not admitted: show the server's key with admit".into());
    }
    Ok(())
}

fn may_make(ctx: &ReducerContext, spec: &str) -> Result<(), String> {
    let_in(ctx)?;
    if spec.len() > SPEC_BYTES {
        return Err(format!("a spec of {} bytes is over {SPEC_BYTES}", spec.len()));
    }
    if ctx.db.world().owner().filter(ctx.sender()).count() >= WORLDS_EACH {
        return Err(format!("{WORLDS_EACH} worlds is the most one identity may make"));
    }
    Ok(())
}

/// Makes a world and starts its history. The same name again goes on with the one there is.
#[reducer]
pub fn create_world(ctx: &ReducerContext, name: String, spec: String) -> Result<(), String> {
    let key = format!("{}:{name}", ctx.sender());
    if let Some(w) = ctx.db.world().key().find(&key) {
        if w.making() && ctx.db.slice().world().filter(w.id).next().is_none() {
            next_slice(ctx, w.id);
        }
        return Ok(());
    }
    may_make(ctx, &spec)?;
    let spec: Spec = parse("spec", &spec)?;
    let sim = Sim::genesis(&spec)?;
    let w = ctx.db.world().insert(World {
        id: 0,
        key,
        owner: ctx.sender(),
        name,
        turn: 0,
        until: spec.turns.max(0),
        starfall_turn: spec.starfall.as_ref().map_or(-1, |s| s.turn),
        starfall_severity: spec.starfall.as_ref().map_or(0, |s| s.severity),
        from_turn: 1,
        to_turn: 0,
        clocked: false,
        opened: rows::OWN_TURN,
    });
    ctx.db.ground().insert(Ground { world: w.id, config: sim.config_json(), lands: sim.lands_json() });
    write(ctx, &w, &sim);
    if w.making() {
        next_slice(ctx, w.id);
    }
    Ok(())
}

/// The next few seasons of a history (scheduled).
#[reducer]
pub fn run_slice(ctx: &ReducerContext, s: Slice) -> Result<(), String> {
    if ctx.sender() != ctx.database_identity() {
        return Err("only the schedule runs a slice".into());
    }
    let mut w = ctx.db.world().id().find(s.world).ok_or("no such world")?;
    let mut sim = read(ctx, &w)?;
    let old = ctx.db.ledger().by_turn().filter((w.id, w.turn)).next();
    for _ in 0..SLICE {
        if !w.making() {
            break;
        }
        let starfall = (w.turn == w.starfall_turn).then_some(w.starfall_severity);
        let events = sim.past(starfall);
        w.turn = sim.turn();
        ctx.db.season().insert(Season { id: 0, world: w.id, turn: w.turn, events });
    }
    if let Some(old) = old {
        ctx.db.ledger().id().delete(old.id);
    }
    write(ctx, &w, &sim);
    if w.making() {
        next_slice(ctx, w.id);
    }
    ctx.db.world().id().update(w);
    Ok(())
}

/// A save was opened that had taken in the seasons up to `turn`: the ledger goes back to just after it. A clocked
/// world (#2322) went on without the game, and its seasons stand: the save reads the records at its own turn (or the
/// oldest kept, when it is older still; the ledger row says which) and takes in the seasons since with `look`.
#[reducer]
pub fn open(ctx: &ReducerContext, world: u64, turn: i32) -> Result<(), String> {
    let mut w = made(ctx, world)?;
    if turn > w.turn {
        return Err(format!("the ledger is at turn {}, behind the save's {turn}", w.turn));
    }
    if w.clocked {
        let first = ctx.db.ledger().by_turn().filter(w.id).map(|l| l.turn).min().unwrap_or(w.turn);
        w.opened = turn.max(first);
        w.show(1, 0);
        ctx.db.world().id().update(w);
        return Ok(());
    }
    if turn < w.turn && ctx.db.ledger().by_turn().filter((w.id, turn)).next().is_none() {
        let first = ctx.db.ledger().by_turn().filter(w.id).map(|l| l.turn).min().unwrap_or(w.turn);
        return Err(format!("the ledger goes back to turn {first}, not to the save's {turn}"));
    }
    for l in ctx.db.ledger().by_turn().filter((w.id, (turn + 1)..)).collect::<Vec<_>>() {
        ctx.db.ledger().id().delete(l.id);
    }
    for s in ctx.db.season().by_turn().filter((w.id, (turn + 1)..)).collect::<Vec<_>>() {
        ctx.db.season().id().delete(s.id);
    }
    for d in ctx.db.deed().by_turn().filter((w.id, turn..)).collect::<Vec<_>>() {
        ctx.db.deed().id().delete(d.id);
    }
    story::rewound(ctx, w.id, turn);
    far::rewound(ctx, w.id);
    w.turn = turn;
    w.opened = rows::OWN_TURN;
    w.show(1, 0);
    ctx.db.world().id().update(w);
    Ok(())
}

/// Something players did that the next season's rules read. The same id again counts once.
#[reducer]
pub fn do_deed(ctx: &ReducerContext, world: u64, id: String, act: String) -> Result<(), String> {
    let w = made(ctx, world)?;
    let key = format!("{world}:{id}");
    if ctx.db.deed().key().find(&key).is_some() {
        return Ok(());
    }
    parse::<Act>("deed", &act)?;
    ctx.db.deed().insert(Deed { id: 0, key, world, turn: w.turn, act });
    Ok(())
}

/// One season, to `turn`, on the towns the game reports (the rules' own stand-in towns when `report` is empty), or on
/// the economy's towns when the report names an economy (`towns`). Then the season's events are the ones shown. The
/// same turn again only shows them again, and so does one a clocked world (#2322) has already turned on its own.
#[reducer]
pub fn turn(ctx: &ReducerContext, world: u64, turn: i32, report: String) -> Result<(), String> {
    let mut w = made(ctx, world)?;
    if turn == w.turn || (w.clocked && turn < w.turn) {
        w.show(turn, turn);
        ctx.db.world().id().update(w);
        return Ok(());
    }
    if turn != w.turn + 1 {
        return Err(format!("the ledger is at turn {}, so {turn} is not next", w.turn));
    }
    season(ctx, &mut w, &report)?;
    ctx.db.world().id().update(w);
    Ok(())
}

/// The world's next season on `report` (see `turn`), whoever asked: the game, or the world's clock (`seasons`). The
/// economy a report names is the world owner's.
pub(crate) fn season(ctx: &ReducerContext, w: &mut World, report: &str) -> Result<(), String> {
    let turn = w.turn + 1;
    let mut acts = vec![];
    for d in ctx.db.deed().by_turn().filter((w.id, w.turn)) {
        acts.push(parse::<Act>("deed", &d.act)?);
    }
    let mut sim = read(ctx, w)?;
    let events = if towns::on_economy(report) {
        // The sim core's own towns: the economy's rows, in the lands the game names (#1845).
        // An economy not (yet) in this database turns on the stand-ins alone, as before, rather than stall the realm.
        let mut r: towns::EconomyReport = parse("economy report", report)?;
        let held = towns::held(ctx, w.owner, &r).unwrap_or_default();
        let (events, losses) = sim.on_economy(&held, r.companies.take(), acts)?;
        towns::bear(ctx, w.owner, &r, &losses, sim.seed(), turn); // the realm's losses reach the economy's towns (#2321)
        events
    } else {
        let report: Option<Report> = if report.is_empty() { None } else { Some(parse("report", report)?) };
        sim.live(report, acts)?
    };
    w.turn = sim.turn();
    far::trade(ctx, w.id, &sim); // the far towns trade the season through (#1920)
    ctx.db.season().insert(Season { id: 0, world: w.id, turn: w.turn, events });
    write(ctx, w, &sim);
    for l in ctx.db.ledger().by_turn().filter((w.id, i32::MIN..(w.turn - KEPT))).collect::<Vec<_>>() {
        ctx.db.ledger().id().delete(l.id);
    }
    // Deeds also serve as durable idempotency receipts. Keep them beyond the ledger's rewind window;
    // otherwise a delayed retry can be applied again after the corresponding snapshot is pruned.
    if w.opened >= 0 && w.opened < w.turn - KEPT {
        w.opened = rows::OWN_TURN; // a reopened save's ledger is gone: it reads the world's own
    }
    w.show(turn, turn);
    Ok(())
}

/// Shows these seasons of the chronicle.
#[reducer]
pub fn look(ctx: &ReducerContext, world: u64, from_turn: i32, to_turn: i32) -> Result<(), String> {
    let mut w = made(ctx, world)?;
    if to_turn - from_turn >= LOOK {
        return Err(format!("at most {LOOK} seasons at once"));
    }
    w.show(from_turn, to_turn);
    ctx.db.world().id().update(w);
    Ok(())
}

/// The caller's worlds.
#[view(accessor = my_worlds, public)]
pub fn my_worlds(ctx: &ViewContext) -> Vec<World> {
    ctx.db.world().owner().filter(ctx.sender()).collect()
}

/// The records of the caller's worlds as they stand.
#[view(accessor = my_ledgers, public)]
pub fn my_ledgers(ctx: &ViewContext) -> Vec<Ledger> {
    let worlds = ctx.db.world().owner().filter(ctx.sender());
    worlds.filter(|w| !w.making()).flat_map(|w| ctx.db.ledger().by_turn().filter((w.id, w.ledger_turn()))).collect()
}

/// The seasons the caller's worlds are showing: the last one turned, or the ones last looked at.
#[view(accessor = my_seasons, public)]
pub fn my_seasons(ctx: &ViewContext) -> Vec<Season> {
    let worlds = ctx.db.world().owner().filter(ctx.sender());
    worlds
        .filter(|w| w.from_turn <= w.to_turn)
        .flat_map(|w| ctx.db.season().by_turn().filter((w.id, w.from_turn..=w.to_turn)))
        .collect()
}

/// The caller's world, its history made. Someone else's is no world at all.
pub(crate) fn made(ctx: &ReducerContext, world: u64) -> Result<World, String> {
    let w = ctx.db.world().id().find(world).filter(|w| w.owner == ctx.sender()).ok_or("no such world")?;
    if w.making() { Err("its history is still being made".into()) } else { Ok(w) }
}

pub(crate) fn parse<T: serde::de::DeserializeOwned>(what: &str, text: &str) -> Result<T, String> {
    serde_json::from_str(text).map_err(|e| format!("not a {what}: {e}"))
}

fn read(ctx: &ReducerContext, w: &World) -> Result<Sim, String> {
    let g = ctx.db.ground().world().find(w.id).ok_or("no ground")?;
    let l = ctx.db.ledger().by_turn().filter((w.id, w.turn)).next().ok_or("no ledger")?;
    Sim::read(&g.config, &g.lands, &l.state, &l.view)
}

fn write(ctx: &ReducerContext, w: &World, sim: &Sim) {
    let (state, view) = sim.json();
    ctx.db.ledger().insert(Ledger { id: 0, world: w.id, turn: w.turn, state, view });
}

fn next_slice(ctx: &ReducerContext, world: u64) {
    let at = ctx.timestamp + TimeDuration::from_micros(1);
    ctx.db.slice().insert(Slice { id: 0, scheduled_at: at.into(), world });
}
