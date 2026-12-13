//! The game's economy document (Exile Commons `economy/EconomyView`, version 1), as the push reducer reads it.

use serde::Deserialize;
use std::collections::BTreeMap;

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Snapshot {
    pub version: i32,
    pub world: String,
    pub sample: bool,
    pub day: i64,
    /// The overworld's day time in ticks (0 when an old game didn't send it: the day's dawn is used).
    pub time: i64,
    pub price_level: f64,
    pub goods: Vec<Good>,
    pub recipes: Vec<Recipe>,
    pub towns: Vec<Town>,
    pub links: Vec<Link>,
    pub shipments: Vec<Shipment>,
    /// The game's station-step files (docs/crafting-stations.md § The step file), as the game read them.
    pub processes: Vec<exile_sim_rules::econ::steps::Process>,
    /// Item or `#tag` to the good it is in the economy (Commons `CommodityRegistry`), for the step files' stacks.
    pub items: BTreeMap<String, String>,
    /// The price level's tuning and the census the rows don't hold (#2323); none from a game that steps it itself.
    pub inflation: Option<exile_sim_rules::econ::price_level::Inflation>,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Good {
    pub id: String,
    pub base: i64,
    pub kind: String,
    pub food: bool,
    pub min_tier: String,
    pub spoil: f64,
    pub season_yield: Vec<f64>,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Recipe {
    pub trade: String,
    pub product: String,
    pub output: f64,
    pub inputs: BTreeMap<String, f64>,
    pub stroke_ticks: i64,
    /// The tier of station the trade works at (1 when not sent).
    pub tier: i32,
    pub off_season: Option<String>,
    pub surplus: bool,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Town {
    pub id: String,
    pub name: String,
    pub tier: String,
    pub population: i32,
    pub treasury: i64,
    pub mood: f64,
    pub dimension: String,
    pub x: i32,
    pub z: i32,
    pub market: Vec<Market>,
    pub demand: Vec<Driver>,
    pub spent: i64,
    pub alms: i64,
    pub people: Vec<Person>,
    pub purses: i64,
    pub wages: i64,
    /// The town's local month and swing (`LocalSeason`); none from a game that doesn't send them.
    pub month: Option<i32>,
    pub swing: Option<f64>,
    /// Trades the game works in the world (#2467: a worked district, a worked station): their people make no
    /// abstract figure here, their goods reaching the market as items. Empty from a game that doesn't send it.
    pub real_work: Vec<String>,
    /// Its buildings (Commons `Settlement.features`), for the kinds of link it may have (#2326).
    pub features: Vec<String>,
    /// What its open rooms do in the database (`keep`, `yield`, `make`, `coin`, #3305); none from an older game.
    pub room_verbs: Option<exile_sim_rules::econ::life::RoomVerbs>,
    /// What the town day needs that the rows don't hold (#2324); none from a game that runs the town day itself.
    pub census: Option<exile_sim_rules::econ::dawn::Census>,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Market {
    pub good: String,
    pub stock: f64,
    pub target: f64,
    pub per_day: f64,
    pub makes: f64,
    pub need: bool,
    pub ratio: f64,
    pub price: i64,
    pub reserve: f64,
    pub met: Option<f64>,
    /// Its keep level from a Command Post (#1926); 0 (none) from a game that doesn't send it.
    pub keep: f64,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Driver {
    #[serde(rename = "trait")]
    pub trait_name: String,
    pub people: i32,
    pub adds: BTreeMap<String, f64>,
    pub scale: f64,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Person {
    pub id: String,
    pub trade: Option<String>,
    pub specialist: Option<String>,
    pub child: bool,
    pub level: i32,
    pub offset: i32,
    pub appetite: BTreeMap<String, Portion>,
    pub purse: i64,
    pub wage: i64,
    pub mood: f64,
    pub needs_met: Option<f64>,
    pub wants_met: Option<f64>,
    /// Their needs, home and standing in town for the town day (#2324); none from a game that runs it itself.
    pub home: Option<exile_sim_rules::econ::dawn::Home>,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Link {
    pub a: String,
    pub b: String,
    pub kind: String,
    pub length: f64,
    pub carries: bool,
    pub cargo_per_day: f64,
    pub owed: i64,
    /// How much longer the route's ground makes the way than the flat, 1 or more (`Transport.Link.terrain`, #2206);
    /// 0 when the game didn't send one.
    pub terrain: f64,
    /// The route crosses open sea (a sea lane, which never freezes), or climbs over the snow line (a pass).
    pub sea: bool,
    pub pass: bool,
    /// The kind under construction ("" or none for none), the blocks of it laid, and whether it is a realm road
    /// (#2326): the game's, taken when the database first sees the link; it grows them after.
    pub building: Option<String>,
    pub laid: f64,
    pub trunk: bool,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase", default)]
pub struct Shipment {
    pub from: String,
    pub to: String,
    pub good: String,
    pub units: f64,
    pub paid: i64,
    pub toll: i64,
}

#[derive(Deserialize, Default, serde::Serialize, Clone)]
#[serde(rename_all = "camelCase", default)]
pub struct Portion {
    pub per_day: f64,
    /// `need` or `want`.
    pub kind: String,
}
