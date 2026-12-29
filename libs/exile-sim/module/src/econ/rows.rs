//! The tables. Public to read, so the economy page (libs/exile-sim/view/economy.html) can subscribe with no login;
//! written only by the reducers: a world's shape by the identity that pushed it, its life by the clock.

use crate::econ::econ_tick;
use spacetimedb::{Identity, ScheduleAt, Timestamp, table};

/// A world's economy: whose it is, its price level, and its clock: the simulation's time and the game's.
#[table(accessor = econ_world, public)]
#[derive(Clone)]
pub struct EconWorld {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    /// Its owner's identity (hex) and name.
    #[unique]
    pub key: String,
    #[index(btree)]
    pub owner: Identity,
    pub name: String,
    /// Made-up towns to show the page working, never a played world's; they run on their own clock.
    pub sample: bool,
    /// The price level every town price is multiplied by: stepped here at each dawn once the game sends `inflation`
    /// (#2323), the game's own before.
    pub price_level: f64,
    /// The simulation's time, in game ticks (the overworld's day time), and its day.
    pub time: i64,
    pub day: i64,
    /// The game's day time at its last heartbeat, and when that was. The clock runs on from it at 20 ticks a
    /// second for up to a minute; a world not heard from for longer is a game that is off, and stands still.
    pub game_time: i64,
    pub heard_at: Timestamp,
    pub pushed_at: Timestamp,
    /// What the price level is set from that the rows don't hold (`econ::price_level::Inflation` JSON), as last pushed;
    /// none from a game that steps the level itself.
    #[default(None::<String>)]
    pub inflation: Option<String>,
}

/// A good as the world prices it.
#[table(accessor = econ_good, public)]
pub struct EconGood {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub good: String,
    pub base: i64,
    pub kind: String,
    pub food: bool,
    pub min_tier: String,
    /// Share of the stock that spoils each dawn, in summer (the season scales it, docs/seasons.md § N2).
    pub spoil: f64,
    /// Twelve monthly yields from the land, Thaw to Hunger, as JSON; none for the same all year (§ N1).
    #[default(None::<String>)]
    pub season_yield: Option<String>,
}

/// A trade's work: what it makes, a level-1 worker's pieces a day, inputs per piece (JSON good to units) and a
/// level-1 stroke in ticks.
#[table(accessor = econ_recipe, public)]
pub struct EconRecipe {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub trade: String,
    pub product: String,
    pub output: f64,
    pub inputs: String,
    pub stroke_ticks: i64,
    /// A trade from the land: what it makes when its own product is out of season.
    #[default(None::<String>)]
    pub off_season: Option<String>,
    /// It works only the town's surplus (the preserver).
    #[default(false)]
    pub surplus: bool,
}

/// A trade's station steps for one piece (`econ::steps::Act`s as JSON), from the step file that makes its product.
#[table(accessor = econ_process, public)]
pub struct EconProcess {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub trade: String,
    pub acts: String,
}

/// A town: who lives there, its treasury and their coin.
#[table(accessor = econ_town, public)]
#[derive(Clone, PartialEq)]
pub struct EconTown {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    /// The game's id for it.
    pub town: String,
    pub name: String,
    pub tier: String,
    pub population: i32,
    pub treasury: i64,
    pub mood: f64,
    pub dimension: String,
    pub x: i32,
    pub z: i32,
    pub purses: i64,
    pub wages: i64,
    pub spent: i64,
    pub alms: i64,
    /// Its local month (0 Thaw .. 11 Hunger), -1 when the game didn't say, and how much of the year's swing reaches it.
    #[default(UNKNOWN_MONTH)]
    pub month: i32,
    #[default(1.0)]
    pub swing: f64,
    /// Its buildings a link's kind may need ("dock", "train_station"), as a JSON list (#2326); none before.
    #[default(None::<String>)]
    pub features: Option<String>,
    /// Its open room verbs (`econ::life::RoomVerbs` JSON: `keep`, `yield`, `make`, `coin`, #3305); none when empty.
    #[default(None::<String>)]
    pub room_verbs: Option<String>,
    /// What the game says of it for its day (`econ::dawn::Census` JSON: free bedrooms, safety, guards, community, #2324);
    /// none from a game that runs the town day itself. The dawn settles its day count, bedrooms and safety in it.
    #[default(None::<String>)]
    pub census: Option<String>,
    /// Daily value added and town obligations. Old worlds start with no arrears.
    #[default(None::<String>)]
    pub accounts: Option<String>,
}

/// A road nobody is laying (`EconRoad::building`).
pub const NOT_BUILDING: i32 = -1;

/// A town's month when the game didn't send one.
pub const UNKNOWN_MONTH: i32 = -1;

/// One good in one town's market.
#[table(accessor = econ_market, public)]
#[derive(Clone, PartialEq)]
pub struct EconMarket {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub town: String,
    pub good: String,
    pub stock: f64,
    pub target: f64,
    pub per_day: f64,
    /// Pieces its people have made today.
    pub makes: f64,
    pub need: bool,
    pub ratio: f64,
    pub price: i64,
    pub reserve: f64,
    /// Share of the last day's use met, as the database's market hours met it (#2862); -1 when not known.
    pub met: f64,
    /// The least stock the town keeps back from trade (#1926, a Command Post's keep level); 0 for none.
    #[default(0.0)]
    pub keep: f64,
    /// Units its people asked of it at their market hours today, and got (#2862): dawn turns them into `met`.
    #[default(0.0)]
    pub asked: f64,
    #[default(0.0)]
    pub got: f64,
}

/// A townsperson: their trade and level, where they are in their day and at their work, their purse and content.
#[table(accessor = econ_person, public)]
#[derive(Clone, PartialEq)]
pub struct EconPerson {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub town: String,
    pub person: String,
    pub trade: String,
    pub specialist: String,
    pub child: bool,
    pub level: i32,
    /// Ticks they keep off the bell (Commons `DayPlan.offset`).
    pub offset: i32,
    pub purse: i64,
    /// What they were paid at their last clocking out.
    pub wage: i64,
    pub mood: f64,
    /// Share of needs and wants met at their last market hour, and of the day's food; -1 when not known.
    pub needs_met: f64,
    pub wants_met: f64,
    pub fed: f64,
    /// What they go through a day: JSON good to `{perDay, kind}`.
    pub appetite: String,
    /// Their phase of the day (`Work`, `Market`, ...; empty before the clock reaches them).
    pub phase: String,
    /// The step at their work (`Idle`, `Load`, `Wait`, `Stroke`, `Take`), its ticks left, and which input or stroke.
    pub step: String,
    pub step_left: i64,
    pub step_index: i64,
    /// Pieces made this shift.
    pub made: f64,
    /// What the game says of them for the town's day (`econ::dawn::Home` JSON, #2324); none from a game that runs the
    /// town day itself.
    #[default(None::<String>)]
    pub home: Option<String>,
    /// Their five needs, 0 to 100, as the dawn settled them (#2324): the database's once it has seen the person, and
    /// read back by the game. [`NEED_UNKNOWN`] before, and for a game that sends no `home`.
    #[default(NEED_UNKNOWN)]
    pub need_food: f64,
    #[default(NEED_UNKNOWN)]
    pub need_home: f64,
    #[default(NEED_UNKNOWN)]
    pub need_work: f64,
    #[default(NEED_UNKNOWN)]
    pub need_safety: f64,
    #[default(NEED_UNKNOWN)]
    pub need_community: f64,
    /// Whether the bedroom they sleep in is their own (a grown child takes one at a dawn, a migrant on arriving).
    #[default(true)]
    pub own_room: bool,
}

/// A need the dawn has not settled yet.
pub const NEED_UNKNOWN: f64 = -1.0;

/// Someone the dawn moved to a happier town (#2324, `econ::dawn::run`): already living there in `econ_person`, and kept
/// here until the game, which reads these and moves the body, pushes its world with them in the new town. A push
/// that still has them in the old one does not bring them back.
#[table(accessor = econ_move, public)]
#[derive(Clone, PartialEq)]
pub struct EconMove {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub person: String,
    /// Where the game last had them, and where they live now.
    pub from_town: String,
    pub to_town: String,
    /// Whether a bedroom of their own came free behind them.
    pub freed: bool,
    /// The economy's day they moved.
    pub day: i64,
}

/// A townsperson the realm's season killed (#2321, `towns::bear`): off `econ_person`, and kept here until the game,
/// which reads these, has buried them and pushes its world without them. A push never brings one of them back.
#[table(accessor = econ_gone, public)]
#[derive(Clone, PartialEq)]
pub struct EconGone {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub town: String,
    pub person: String,
    /// How they died, as the game's census says it ("in a siege").
    pub how: String,
}

/// Who drives a town's demand: a trait, how many carry it, and what its basket adds (JSON good to units a day).
#[table(accessor = econ_driver, public)]
pub struct EconDriver {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub town: String,
    pub trait_name: String,
    pub people: i32,
    pub adds: String,
    pub scale: f64,
}

/// A road or other link between two towns.
#[table(accessor = econ_road, public)]
#[derive(Clone, PartialEq)]
pub struct EconRoad {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub a: String,
    pub b: String,
    pub kind: String,
    pub length: f64,
    pub carries: bool,
    pub cargo_per_day: f64,
    pub owed: i64,
    /// A caravan's pace in blocks a tick, and the tolls owed each way in thousandths of a copper.
    pub pace: f64,
    pub owed_ab: i64,
    pub owed_ba: i64,
    /// The ground's toll on the way (1 on the flat), and whether it is a sea lane or a pass over the snow line (#2206).
    #[default(1.0)]
    pub terrain: f64,
    #[default(false)]
    pub sea: bool,
    #[default(false)]
    pub pass: bool,
    /// The kind its builders are laying (its rank, trail 0 to train 3, as Commons `Transport.Kind`'s order;
    /// [`NOT_BUILDING`] for none) and the blocks of it laid from town a (#2326): the database's, grown at each dawn
    /// (`econ::links`); `kind` is the best finished end to end. A realm road (`trunk`) is built whatever its length.
    #[default(NOT_BUILDING)]
    pub building: i32,
    #[default(0.0)]
    pub laid: f64,
    #[default(false)]
    pub trunk: bool,
}

/// Goods bought in one town on their way to another: paid for when they left, in the buyer's stores when they arrive.
/// Arrived caravans stay until the next dawn, so the page shows the day's trade.
#[table(accessor = econ_caravan, public)]
#[derive(Clone)]
pub struct EconCaravan {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub from_town: String,
    pub to_town: String,
    pub good: String,
    pub cargo: f64,
    pub paid: i64,
    pub toll: i64,
    pub left_at: i64,
    pub arrives: i64,
    pub arrived: bool,
}

/// A town's price of a good on a day, for the price-over-time lines; the oldest go after `KEEP_DAYS`.
#[table(accessor = econ_price, public)]
pub struct EconPrice {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    pub day: i64,
    pub town: String,
    pub good: String,
    pub price: i64,
}

/// The clock: every five seconds, a hundred ticks of every world that is running.
#[table(accessor = econ_clock, scheduled(econ_tick))]
pub struct EconClock {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    pub scheduled_at: ScheduleAt,
}
