//! The story in the database (docs/spacetime.md § Phases 4, #2437): the rules crate's director (`story::plan_for`),
//! a player's ties and renown (`story::ties`) and the pace (`story::pace`) over a world whose realm runs here. The
//! game asks for a plan when it wants one, says which questline it told a character and how one ended, and reports
//! what happened at a place; it reads the rows back through the views. The AI's calls stay in the game server, where
//! the keys are (#1656): what they propose comes up as these same calls (an event's reply as `story_reply`), and the
//! plan made here is the seeded one. A world without the link plans on the Java's templates, as before.
//!
//! Rows are keyed by world and player (a character's id, as the game keys claims and standing) or place. The world's
//! own plan and memory are under the empty player. Tables are private; the views show a caller its own worlds' rows.

use crate::rows::{Season, World, season, world__view};
use exile_sim_rules::realm::event::RealmEvent;
use exile_sim_rules::story::pace::{Blow, Pacing, Tension};
use exile_sim_rules::story::ties::{self, Renown, Rule, Tied};
use exile_sim_rules::story::variety::Told;
use exile_sim_rules::story::{self, Bond, Config, Deed, DeedKind, Memory, Plan, Questline, Reward, Seeded, StoryWorld};
use serde::Deserialize;
use spacetimedb::{ReducerContext, Table, ViewContext, reducer, table, view};
use std::collections::BTreeMap;

/// The player the world's own plan and memory are kept under: no character's id is empty.
const WORLD: &str = "";
/// The longest player id or place name a row is keyed by.
const NAME: usize = 64;
/// Most pace calls one report may make, so one caller cannot hold the database up.
const STEPS: usize = 512;

/// The latest plan for a world (`player` empty) or one character: a `story::Plan` as JSON, and the turn it was made at.
#[table(accessor = story_plans)]
pub struct StoryPlan {
    #[primary_key]
    pub key: String,
    #[index(btree)]
    pub world: u64,
    pub player: String,
    pub turn: i32,
    pub plan: String,
}

/// A character's ties (`Vec<Bond>` JSON), renown (the deed tally as `{"KIND": n}` JSON, and the epithet's lang key, or
/// empty) and the questlines told to them (`Vec<Told>` JSON). The world's row holds only the world's told.
#[table(accessor = story_ties)]
pub struct StoryTie {
    #[primary_key]
    pub key: String,
    #[index(btree)]
    pub world: u64,
    pub player: String,
    pub ties: String,
    pub tally: String,
    pub epithet: String,
    pub told: String,
}

/// One place's tension (`story::pace::Tension` JSON), and what the game asks of it most: whether its rest is over
/// (people's blows and trouble may come) and how hurt it is (a kindness first while above 0).
#[table(accessor = story_tensions)]
pub struct StoryTension {
    #[primary_key]
    pub key: String,
    #[index(btree)]
    pub world: u64,
    pub place: String,
    pub tension: String,
    pub rested: bool,
    pub hurt: f64,
}

/// Plans for the caller's world as it stands: the world's plan when `player` is empty (varied against what the world
/// has been told), else the character's, with their ties and memory. It replaces that plan's row.
#[reducer]
pub fn story_plan(ctx: &ReducerContext, world: u64, player: String) -> Result<(), String> {
    named("player", &player)?;
    let ties = bonds(&tie(ctx, world, &player))?;
    let memory = memory(ctx, world, &player)?;
    let cfg = Config::default();
    let plan = on_world(ctx, world, |w, seed| Ok(story::plan_for(w, &cfg, &Seeded(seed), &ties, &memory)))?;
    let row = StoryPlan { key: key(world, &player), world, player, turn: turn(ctx, world)?, plan: to(&plan) };
    match ctx.db.story_plans().key().find(&row.key) {
        Some(_) => ctx.db.story_plans().key().update(row),
        None => ctx.db.story_plans().insert(row),
    };
    Ok(())
}

/// A questline of the character's plan (or the world's) was told to them: it joins their memory and the world's, so
/// the next plans tell something else.
#[reducer]
pub fn story_told(ctx: &ReducerContext, world: u64, player: String, questline: String) -> Result<(), String> {
    player_named(&player)?;
    let q = planned(ctx, world, &player, &questline)?;
    let memory = memory(ctx, world, &player)?;
    let memory = on_world(ctx, world, |w, _| Ok(memory.told(&q, w)))?;
    let mut mine = tie(ctx, world, &player);
    mine.told = to(&memory.character);
    let mut all = tie(ctx, world, WORLD);
    all.told = to(&memory.world);
    put_tie(ctx, mine);
    put_tie(ctx, all);
    Ok(())
}

/// The character ended a questline of their plan (or the world's) by `ending` (its key): the figures it touches warm,
/// cool or swear them, and its deeds, with any oath it broke, go to their renown.
#[reducer]
pub fn story_end(
    ctx: &ReducerContext,
    world: u64,
    player: String,
    questline: String,
    ending: String,
) -> Result<(), String> {
    player_named(&player)?;
    let q = planned(ctx, world, &player, &questline)?;
    let e = q.endings.iter().find(|e| e.key == ending).ok_or_else(|| format!("{questline} has no ending {ending}"))?;
    let row = tie(ctx, world, &player);
    let held = bonds(&row)?;
    let tied = on_world(ctx, world, |w, _| Ok(ties::after(&player, &held, &q.id, e, w)))?;
    put_tie(ctx, known(row, tied)?);
    Ok(())
}

/// An event's reply (#1698), which lands as an ending does: `story` and `chosen` name it, `deeds` (`Vec<Deed>` JSON)
/// and `rewards` (`Vec<Reward>` JSON) are its terms. Events are still the Java's (#2434); their ties are kept here.
#[reducer]
pub fn story_reply(
    ctx: &ReducerContext,
    world: u64,
    player: String,
    story: String,
    chosen: String,
    deeds: String,
    rewards: String,
) -> Result<(), String> {
    player_named(&player)?;
    let done: Vec<Deed> = crate::parse("list of deeds", &deeds)?;
    let terms: Vec<Reward> = crate::parse("list of rewards", &rewards)?;
    let row = tie(ctx, world, &player);
    let held = bonds(&row)?;
    let tied = on_world(ctx, world, |w, _| Ok(ties::after_reply(&player, &held, &story, &chosen, &done, &terms, w)))?;
    put_tie(ctx, known(row, tied)?);
    Ok(())
}

/// One thing the pace hears of a place, in the Java's `Pacing` terms.
#[derive(Deserialize)]
#[serde(tag = "@type")]
enum Heard {
    /// A player is near on this world day.
    Seen { day: i64 },
    /// A blow fell, or its herald sounded, or its sign was given; the same id again is the same trouble going on.
    Blow { blow: Blow, id: String },
    /// A hurt (a sack is 1).
    Hurt { amount: f64 },
    /// Relief was met.
    Relieved,
}

#[derive(Deserialize)]
struct PaceStep {
    place: String,
    heard: Heard,
}

/// What the game heard at its places this tick (`steps`, a list of `{"place", "heard"}` JSON), in order. A place not
/// met before starts with a rest. The game reads each place's tension back to ask whether a blow may start.
#[reducer]
pub fn story_pace(ctx: &ReducerContext, world: u64, steps: String) -> Result<(), String> {
    crate::made(ctx, world)?;
    let steps: Vec<PaceStep> = crate::parse("list of pace steps", &steps)?;
    if steps.len() > STEPS {
        return Err(format!("at most {STEPS} pace steps at once"));
    }
    let pace = Pacing::default();
    let mut now: BTreeMap<String, Tension> = BTreeMap::new();
    for s in steps {
        named("place", &s.place)?;
        let t = match now.remove(&s.place) {
            Some(t) => t,
            None => match ctx.db.story_tensions().key().find(&key(world, &s.place)) {
                Some(row) => crate::parse("tension", &row.tension)?,
                None => pace.fresh(),
            },
        };
        let t = match s.heard {
            Heard::Seen { day } => pace.seen(&t, day),
            Heard::Blow { blow, id } => pace.blow(&t, blow, &id),
            Heard::Hurt { amount } => pace.hurt(&t, amount),
            Heard::Relieved => pace.relieved(&t),
        };
        now.insert(s.place, t);
    }
    for (place, t) in now {
        let row = StoryTension {
            key: key(world, &place),
            world,
            place,
            tension: to(&t),
            rested: pace.rested(&t),
            hurt: t.hurt,
        };
        match ctx.db.story_tensions().key().find(&row.key) {
            Some(_) => ctx.db.story_tensions().key().update(row),
            None => ctx.db.story_tensions().insert(row),
        };
    }
    Ok(())
}

/// The plans of the caller's worlds.
#[view(accessor = my_story_plans, public)]
pub fn my_story_plans(ctx: &ViewContext) -> Vec<StoryPlan> {
    let worlds = ctx.db.world().owner().filter(ctx.sender());
    worlds.flat_map(|w| ctx.db.story_plans().world().filter(w.id)).collect()
}

/// The ties, renown and memory of the caller's worlds' characters.
#[view(accessor = my_story_ties, public)]
pub fn my_story_ties(ctx: &ViewContext) -> Vec<StoryTie> {
    let worlds = ctx.db.world().owner().filter(ctx.sender());
    worlds.flat_map(|w| ctx.db.story_ties().world().filter(w.id)).collect()
}

/// The tension at the caller's worlds' places.
#[view(accessor = my_story_tensions, public)]
pub fn my_story_tensions(ctx: &ViewContext) -> Vec<StoryTension> {
    let worlds = ctx.db.world().owner().filter(ctx.sender());
    worlds.flat_map(|w| ctx.db.story_tensions().world().filter(w.id)).collect()
}

/// A save went back to `turn` (`open`): plans made after it were made on seasons that are gone. Ties, renown, memory
/// and tensions are the characters' and places' own and stay.
pub(crate) fn rewound(ctx: &ReducerContext, world: u64, turn: i32) {
    for p in ctx.db.story_plans().world().filter(world).filter(|p| p.turn > turn).collect::<Vec<_>>() {
        ctx.db.story_plans().key().delete(&p.key);
    }
}

/// Runs `f` on the caller's world's story world as it stands, with the world's seed.
fn on_world<R>(
    ctx: &ReducerContext,
    world: u64,
    f: impl FnOnce(&StoryWorld, i64) -> Result<R, String>,
) -> Result<R, String> {
    let w = crate::made(ctx, world)?;
    let sim = crate::read(ctx, &w)?;
    let history = history(ctx, &w)?;
    let seed = sim.seed();
    sim.story(&history, |sw| f(sw, seed))
}

/// Every season's events so far, in order: the ledger the story reads.
fn history(ctx: &ReducerContext, w: &World) -> Result<Vec<RealmEvent>, String> {
    let mut seasons: Vec<Season> = ctx.db.season().by_turn().filter((w.id, i32::MIN..=w.turn)).collect();
    seasons.sort_by_key(|s| (s.turn, s.id));
    let mut all = vec![];
    for s in seasons {
        all.extend(crate::parse::<Vec<RealmEvent>>("season's events", &s.events)?);
    }
    Ok(all)
}

fn turn(ctx: &ReducerContext, world: u64) -> Result<i32, String> {
    Ok(crate::made(ctx, world)?.turn)
}

/// A questline of the player's plan, else of the world's.
fn planned(ctx: &ReducerContext, world: u64, player: &str, questline: &str) -> Result<Questline, String> {
    for who in [player, WORLD] {
        if let Some(row) = ctx.db.story_plans().key().find(&key(world, who)) {
            let plan: Plan = crate::parse("plan", &row.plan)?;
            if let Some(q) = plan.questlines.into_iter().find(|q| q.id == questline) {
                return Ok(q);
            }
        }
    }
    Err(format!("no plan holds {questline}: ask for one with story_plan"))
}

/// The player's row, or an empty one.
fn tie(ctx: &ReducerContext, world: u64, player: &str) -> StoryTie {
    ctx.db.story_ties().key().find(&key(world, player)).unwrap_or_else(|| StoryTie {
        key: key(world, player),
        world,
        player: player.to_string(),
        ties: "[]".into(),
        tally: "{}".into(),
        epithet: String::new(),
        told: "[]".into(),
    })
}

fn put_tie(ctx: &ReducerContext, row: StoryTie) {
    match ctx.db.story_ties().key().find(&row.key) {
        Some(_) => ctx.db.story_ties().key().update(row),
        None => ctx.db.story_ties().insert(row),
    };
}

fn bonds(row: &StoryTie) -> Result<Vec<Bond>, String> {
    crate::parse("list of ties", &row.ties)
}

/// The character's memory: their own told and the world's.
fn memory(ctx: &ReducerContext, world: u64, player: &str) -> Result<Memory, String> {
    let world_told: Vec<Told> = crate::parse("memory", &tie(ctx, world, WORLD).told)?;
    let mine: Vec<Told> =
        if player.is_empty() { vec![] } else { crate::parse("memory", &tie(ctx, world, player).told)? };
    Ok(Memory::new(mine, world_told))
}

/// The row after an ending: its ties, and its renown after the ending's deeds.
fn known(mut row: StoryTie, tied: Tied) -> Result<StoryTie, String> {
    let table = Rule::defaults();
    let tally: BTreeMap<DeedKind, i32> = crate::parse("tally", &row.tally)?;
    let epithet = table.iter().map(|r| &r.epithet).find(|e| e.key == row.epithet).cloned();
    let renown = Renown { player: row.player.clone(), tally, epithet }.after(&tied.deeds, &table);
    row.ties = to(&tied.ties);
    row.tally = to(&renown.tally);
    row.epithet = renown.epithet.map(|e| e.key).unwrap_or_default();
    Ok(row)
}

fn key(world: u64, name: &str) -> String {
    format!("{world}:{name}")
}

fn named(what: &str, name: &str) -> Result<(), String> {
    if name.len() > NAME { Err(format!("a {what} of {} bytes is over {NAME}", name.len())) } else { Ok(()) }
}

/// A character's id: never empty, which is the world's own row.
fn player_named(player: &str) -> Result<(), String> {
    if player.is_empty() {
        return Err("ties and memory are a character's: name the player".into());
    }
    named("player", player)
}

fn to<T: serde::Serialize>(x: &T) -> String {
    serde_json::to_string(x).expect("story rows are JSON")
}
