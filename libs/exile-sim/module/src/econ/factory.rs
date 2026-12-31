//! Factory lines nobody is near (docs/simulation-engine.md, docs/spacetime.md § Automation's edge, #1757): a game hands
//! a connected Manifold line (Satiscraftory's miners, belts, machines, containers, burners) over when no piece of it
//! is loaded, the clock runs it with the world by the rules crate's `factory` (Manifold's `LineReplay` over the whole
//! line), and the game takes it back when any piece loads. Each hand-over carries a number: a line is the database's
//! only while its number is the newest, and a stale hand or take is refused, so a cut link never runs a line twice.

use crate::econ::rows::{EconWorld, econ_world};
use exile_sim_rules::factory::{Belt, Drive, Flow, Line, Stage, Store};
use serde::Deserialize;
use spacetimedb::{ReducerContext, Table, reducer, table};

/// A line: whose world, the game's id for it, where it stands, its hand-over number, whether the database runs it now,
/// and the game time it has been run to.
#[table(accessor = factory_line, public)]
#[derive(Clone, PartialEq)]
pub struct FactoryLine {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub line: String,
    pub name: String,
    pub dimension: String,
    pub x: i32,
    pub z: i32,
    pub seq: i64,
    pub held: bool,
    pub time: i64,
}

/// The row is independent of the legacy measured stages. Slots use the
/// existing stable stage indices, including nulls for adjacent rate stages.
#[table(accessor = factory_schedule, public)]
#[derive(Clone, PartialEq)]
pub struct FactorySchedule {
    #[primary_key]
    pub line: u64,
    pub crafts: String,
}

/// What one place in a line holds of one good (a container slot, a belt lane, a grid's energy).
#[table(accessor = factory_store, public)]
#[derive(Clone, PartialEq)]
pub struct FactoryStore {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub line: u64,
    pub index: i32,
    pub store: String,
    pub good: String,
    pub amount: f64,
    pub capacity: f64,
    pub whole: bool,
}

/// One component as measured: what it takes and gives a tick (JSON `[{store, perTick}]`), its carried fractions, and
/// the share of the last step it ran.
#[table(accessor = factory_stage, public)]
#[derive(Clone, PartialEq)]
pub struct FactoryStage {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub line: u64,
    pub index: i32,
    pub stage: String,
    pub kind: String,
    pub takes: String,
    pub gives: String,
    pub stock: String,
    pub credit: String,
    pub running: f64,
}

/// A Create belt in a line (#2369, docs/plans/belt-power.md): its length in blocks, its body (JSON `"kelp"`,
/// `"brass_laced"`, `"steel_mesh"`, `"sealed"`, or `null` for a lumen), its drive (JSON
/// `{kind: shaft|wire|beam|lens, ...}`, the kind being its grade), its lanes (JSON `[{from, to, stack, carried:
/// [{count, at}]}]`, store indexes), and the ticks a lumen's beam has been out.
#[table(accessor = factory_belt, public)]
#[derive(Clone, PartialEq)]
pub struct FactoryBelt {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub line: u64,
    pub index: i32,
    pub belt: String,
    pub length: u32,
    pub body: String,
    pub drive: String,
    pub lanes: String,
    pub dark: i64,
}

/// A hand-over as the game sends it: the rules' line, and where it stands.
#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct Hand {
    line: Line,
    #[serde(default)]
    name: String,
    #[serde(default)]
    dimension: String,
    #[serde(default)]
    x: i32,
    #[serde(default)]
    z: i32,
}

fn world(ctx: &ReducerContext, name: &str) -> Result<EconWorld, String> {
    ctx.db.econ_world().key().find(crate::econ::key(ctx, name)).ok_or_else(|| "no such world: push it first".into())
}

/// The game hands a line over (no piece of it loaded), with a number newer than any it handed or took before.
#[reducer]
pub fn factory_hand(ctx: &ReducerContext, name: String, seq: i64, hand: String) -> Result<(), String> {
    let w = world(ctx, &name)?;
    let mut h: Hand = serde_json::from_str(&hand).map_err(|e| format!("not a line: {e}"))?;
    h.line.check()?;
    let old = ctx.db.factory_line().world().filter(w.id).find(|l| l.line == h.line.id);
    if let Some(o) = &old {
        if seq <= o.seq {
            return Err(format!("stale hand-over {seq}: the line is at {}", o.seq));
        }
        forget(ctx, o.id);
    }
    let row = ctx.db.factory_line().insert(FactoryLine {
        id: 0, world: w.id, line: h.line.id.clone(), name: h.name, dimension: h.dimension, x: h.x, z: h.z, seq,
        held: true, time: w.time,
    });
    write(ctx, row.id, &h.line, None);
    Ok(())
}

/// Only software supporting scheduled batches exposes this entry point. An older
/// keeper cannot reinterpret a paid workpiece as an ordinary measured flow.
#[reducer]
pub fn factory_hand_discrete(ctx: &ReducerContext, name: String, seq: i64, hand: String) -> Result<(), String> {
    factory_hand(ctx, name, seq, hand)
}

/// The game takes a line back (a piece of it loaded): the clock stops running it, and its rows stand as the game reads
/// them. The number must be the line's own hand-over's; the next hand-over needs a newer one.
#[reducer]
pub fn factory_take(ctx: &ReducerContext, name: String, line: String, seq: i64) -> Result<(), String> {
    let w = world(ctx, &name)?;
    let l = ctx.db.factory_line().world().filter(w.id).find(|l| l.line == line).ok_or("no such line")?;
    if seq != l.seq || !l.held {
        return Err(format!("stale take-back {seq}: the line is at {}{}", l.seq, if l.held { "" } else { ", already taken" }));
    }
    ctx.db.factory_line().id().update(FactoryLine { held: false, ..l });
    Ok(())
}

/// Also tells the requesting game it can read the optional schedule table.
/// An original module has only factory_take and no new table.
#[reducer]
pub fn factory_take_discrete(ctx: &ReducerContext, name: String, line: String, seq: i64) -> Result<(), String> {
    factory_take(ctx, name, line, seq)
}

/// Every line the database holds in a world, run to the world's time.
pub fn run(ctx: &ReducerContext, w: &EconWorld) {
    let lines: Vec<FactoryLine> = ctx.db.factory_line().world().filter(w.id).filter(|l| l.held && l.time < w.time).collect();
    for l in lines {
        let Some((mut line, was)) = load(ctx, &l) else { continue; };
        line.advance(w.time);
        write(ctx, l.id, &line, Some(was));
        ctx.db.factory_line().id().update(FactoryLine { time: line.time, ..l });
    }
}

pub fn forget(ctx: &ReducerContext, line: u64) {
    ctx.db.factory_store().line().delete(line);
    ctx.db.factory_stage().line().delete(line);
    ctx.db.factory_schedule().line().delete(line);
    ctx.db.factory_belt().line().delete(line);
    ctx.db.factory_line().id().delete(line);
}

/// A line's rows as they stood before a run, to write back only what changed.
struct Rows {
    stores: Vec<FactoryStore>,
    stages: Vec<FactoryStage>,
    belts: Vec<FactoryBelt>,
}

fn load(ctx: &ReducerContext, l: &FactoryLine) -> Option<(Line, Rows)> {
    let mut stores: Vec<FactoryStore> = ctx.db.factory_store().line().filter(l.id).collect();
    stores.sort_by_key(|s| s.index);
    let mut stages: Vec<FactoryStage> = ctx.db.factory_stage().line().filter(l.id).collect();
    stages.sort_by_key(|s| s.index);
    let mut belts: Vec<FactoryBelt> = ctx.db.factory_belt().line().filter(l.id).collect();
    belts.sort_by_key(|b| b.index);
    let flows = |s: &str| -> Vec<Flow> { serde_json::from_str(s).unwrap_or_default() };
    let nums = |s: &str| -> Vec<f64> { serde_json::from_str(s).unwrap_or_default() };
    let mut line = Line {
        id: l.line.clone(), time: l.time,
        stores: stores.iter().map(|s| Store { id: s.store.clone(), good: s.good.clone(), amount: s.amount, capacity: s.capacity, whole: s.whole }).collect(),
        stages: stages.iter().map(|s| Stage {
            id: s.stage.clone(), kind: s.kind.clone(), takes: flows(&s.takes), gives: flows(&s.gives),
            stock: nums(&s.stock), credit: nums(&s.credit), running: s.running,
            craft: None,
        }).collect(),
        belts: belts.iter().map(|b| Belt {
            id: b.belt.clone(), length: b.length, body: serde_json::from_str(&b.body).unwrap_or(None), drive: serde_json::from_str(&b.drive).unwrap_or(Drive::Shaft { rpm: 0.0 }),
            lanes: serde_json::from_str(&b.lanes).unwrap_or_default(), dark: b.dark,
        }).collect(),
    };
    if let Some(row) = ctx.db.factory_schedule().line().find(l.id) {
        let parts: Vec<Option<exile_sim_rules::factory::craft::Craft>> = serde_json::from_str(&row.crafts).ok()?;
        if parts.len() != line.stages.len() || parts.iter().all(Option::is_none) { return None; }
        for (st, part) in line.stages.iter_mut().zip(parts) { st.craft = part; }
    }
    line.check().ok()?;
    Some((line, Rows { stores, stages, belts }))
}

/// Writes a line's stores, stages and belts: fresh rows, or only the ones that changed.
fn write(ctx: &ReducerContext, id: u64, line: &Line, old: Option<Rows>) {
    if line.stages.iter().any(|s| s.craft.is_some()) {
        let crafts = json(&line.stages.iter().map(|s| &s.craft).collect::<Vec<_>>());
        let row = FactorySchedule { line: id, crafts };
        let schedules = ctx.db.factory_schedule();
        if old.is_none() { schedules.insert(row); }
        else { schedules.line().update(row); }
    }
    let stores = line.stores.iter().enumerate().map(|(i, s)| FactoryStore {
        id: 0, line: id, index: i as i32, store: s.id.clone(), good: s.good.clone(), amount: s.amount, capacity: s.capacity,
        whole: s.whole,
    });
    let stages = line.stages.iter().enumerate().map(|(i, s)| FactoryStage {
        id: 0, line: id, index: i as i32, stage: s.id.clone(), kind: s.kind.clone(), takes: json(&s.takes),
        gives: json(&s.gives), stock: json(&s.stock), credit: json(&s.credit), running: s.running,
    });
    let belts = line.belts.iter().enumerate().map(|(i, b)| FactoryBelt {
        id: 0, line: id, index: i as i32, belt: b.id.clone(), length: b.length, body: json(&b.body), drive: json(&b.drive),
        lanes: json(&b.lanes), dark: b.dark,
    });
    match old {
        None => {
            stores.for_each(|s| { ctx.db.factory_store().insert(s); });
            stages.for_each(|s| { ctx.db.factory_stage().insert(s); });
            belts.for_each(|b| { ctx.db.factory_belt().insert(b); });
        }
        Some(Rows { stores: was_stores, stages: was_stages, belts: was_belts }) => {
            for (o, n) in was_belts.into_iter().zip(belts) {
                let n = FactoryBelt { id: o.id, ..n };
                if n != o { ctx.db.factory_belt().id().update(n); }
            }
            for (o, n) in was_stores.into_iter().zip(stores) {
                let n = FactoryStore { id: o.id, ..n };
                if n != o { ctx.db.factory_store().id().update(n); }
            }
            for (o, n) in was_stages.into_iter().zip(stages) {
                let n = FactoryStage { id: o.id, ..n };
                if n != o { ctx.db.factory_stage().id().update(n); }
            }
        }
    }
}

/// Plain JSON for the row's text columns.
fn json<T: serde::Serialize>(v: &T) -> String {
    serde_json::to_string(v).unwrap_or_default()
}
