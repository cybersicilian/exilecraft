//! Spike for docs/spacetime.md (#1753): worlds owned by the identity that made them, private tables read through a
//! view, deeds that count once, and probes for what the docs do not say.
use spacetimedb::{reducer, table, view, Identity, ReducerContext, ScheduleAt, Table, TimeDuration, ViewContext};

#[table(accessor = world)]
#[derive(Clone)]
pub struct World {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub owner: Identity,
    pub seed: u64,
    pub turn: u32,
    /// The last turn the game has taken in; the view shows only what came after.
    pub acked: u32,
}

#[table(accessor = event, index(accessor = by_turn, btree(columns = [world, turn])))]
#[derive(Clone)]
pub struct Event {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub turn: u32,
    pub told: String,
}

#[table(accessor = deed)]
pub struct Deed {
    #[primary_key]
    pub key: String,
    pub world: u64,
}

#[table(accessor = probe, public)]
pub struct Probe {
    #[primary_key]
    pub id: u32,
    pub x: f64,
    pub bits: u64,
}

#[table(accessor = slice, scheduled(run_slice))]
pub struct Slice {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    pub scheduled_at: ScheduleAt,
    pub world: u64,
    pub left: u32,
    pub rounds: u64,
}

#[view(accessor = my_worlds, public)]
pub fn my_worlds(ctx: &ViewContext) -> Vec<World> {
    ctx.db.world().owner().filter(ctx.sender()).collect()
}

#[view(accessor = my_events, public)]
pub fn my_events(ctx: &ViewContext) -> Vec<Event> {
    ctx.db.world().owner().filter(ctx.sender()).flat_map(|w| ctx.db.event().world().filter(w.id)).collect()
}

#[view(accessor = fresh_events, public)]
pub fn fresh_events(ctx: &ViewContext) -> Vec<Event> {
    ctx.db.world().owner().filter(ctx.sender())
        .flat_map(|w| ctx.db.event().by_turn().filter((w.id, (w.acked + 1)..))).collect()
}

#[reducer]
pub fn ack(ctx: &ReducerContext, world: u64, turn: u32) -> Result<(), String> {
    let mut w = mine(ctx, world)?;
    w.acked = turn;
    ctx.db.world().id().update(w);
    Ok(())
}

fn mine(ctx: &ReducerContext, world: u64) -> Result<World, String> {
    let w = ctx.db.world().id().find(world).ok_or("no such world")?;
    if w.owner != ctx.sender() {
        return Err("not your world".into());
    }
    Ok(w)
}

#[reducer]
pub fn create_world(ctx: &ReducerContext, seed: u64) {
    ctx.db.world().insert(World { id: 0, owner: ctx.sender(), seed, turn: 0, acked: 0 });
}

#[reducer]
pub fn turn(ctx: &ReducerContext, world: u64) -> Result<(), String> {
    let mut w = mine(ctx, world)?;
    w.turn += 1;
    let t = w.turn;
    ctx.db.world().id().update(w);
    ctx.db.event().insert(Event { id: 0, world, turn: t, told: format!("season {t} turned") });
    Ok(())
}

/// A deed the game reports. The same id twice counts once.
#[reducer]
pub fn do_deed(ctx: &ReducerContext, world: u64, id: String, told: String) -> Result<(), String> {
    let w = mine(ctx, world)?;
    let key = format!("{world}:{id}");
    if ctx.db.deed().key().find(&key).is_some() {
        return Ok(());
    }
    ctx.db.deed().insert(Deed { key, world });
    ctx.db.event().insert(Event { id: 0, world, turn: w.turn, told });
    Ok(())
}

/// Dice.hash's mix, so the burn is the work the rules really do.
fn hash(seed: u64, x: i32, z: i32, salt: i32) -> u64 {
    let w = |v: i32, m: u64| (v as i64 as u64).wrapping_mul(m);
    let mut h = seed ^ w(x, 0x9E3779B97F4A7C15) ^ w(z, 0xC2B2AE3D27D4EB4F) ^ w(salt, 0x165667B19E3779F9);
    h ^= h >> 33;
    h = h.wrapping_mul(0xFF51AFD7ED558CCD);
    h ^= h >> 33;
    h = h.wrapping_mul(0xC4CEB9FE1A85EC53);
    h ^= h >> 33;
    h
}

fn burn_rounds(rounds: u64) -> u64 {
    let mut acc = 0u64;
    for i in 0..rounds {
        acc ^= hash(acc ^ 11, i as i32, (i >> 7) as i32, 3);
    }
    acc
}

#[reducer]
pub fn burn(ctx: &ReducerContext, rounds: u64) {
    let bits = burn_rounds(rounds);
    ctx.db.probe().id().delete(1_000_000);
    ctx.db.probe().insert(Probe { id: 1_000_000, x: rounds as f64, bits });
}

#[reducer]
pub fn start_slices(ctx: &ReducerContext, world: u64, slices: u32, rounds: u64) -> Result<(), String> {
    mine(ctx, world)?;
    next_slice(ctx, world, slices, rounds);
    Ok(())
}

fn next_slice(ctx: &ReducerContext, world: u64, left: u32, rounds: u64) {
    let at = ctx.timestamp + TimeDuration::from_micros(1);
    ctx.db.slice().insert(Slice { id: 0, scheduled_at: at.into(), world, left, rounds });
}

#[reducer]
pub fn run_slice(ctx: &ReducerContext, s: Slice) {
    let bits = burn_rounds(s.rounds);
    ctx.db.event().insert(Event { id: 0, world: s.world, turn: s.left, told: format!("slice {} {bits:x}", s.left) });
    if s.left > 1 {
        next_slice(ctx, s.world, s.left - 1, s.rounds);
    }
}

/// exp at the inputs given, as bits, to set beside Java's.
#[reducer]
pub fn exp_probe(ctx: &ReducerContext, from: u32, xs: Vec<f64>) {
    for (i, x) in xs.into_iter().enumerate() {
        let id = from + i as u32;
        ctx.db.probe().id().delete(id);
        ctx.db.probe().insert(Probe { id, x, bits: x.exp().to_bits() });
    }
}

#[reducer]
pub fn blob(_ctx: &ReducerContext, text: String) -> Result<(), String> {
    if text.len() == 1 { Err("one".into()) } else { Ok(()) }
}

#[reducer]
pub fn dice_probe(ctx: &ReducerContext, seed: u64, x: i32, z: i32, salt: i32) {
    ctx.db.probe().id().delete(2_000_000);
    ctx.db.probe().insert(Probe { id: 2_000_000, x: 0.0, bits: hash(seed, x, z, salt) });
}

/// exp at inputs sent as bits, which JSON carries exactly.
#[reducer]
pub fn exp_bits(ctx: &ReducerContext, from: u32, xs: Vec<u64>) {
    for (i, b) in xs.into_iter().enumerate() {
        let id = from + i as u32;
        ctx.db.probe().id().delete(id);
        ctx.db.probe().insert(Probe { id, x: f64::from_bits(b), bits: f64::from_bits(b).exp().to_bits() });
    }
}

/// Adds n events to a world in one call, to see what a long chronicle costs.
#[reducer]
pub fn fill(ctx: &ReducerContext, world: u64, n: u32) -> Result<(), String> {
    mine(ctx, world)?;
    for i in 0..n {
        ctx.db.event().insert(Event { id: 0, world, turn: 0, told: format!("event {i}") });
    }
    Ok(())
}
