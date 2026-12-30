//! Towns living on the game clock, person by person (docs/economy.md § What runs where; Ian, 2026-12-03: "the
//! simulation should be high fidelity to reality"). This is the economy's source of truth, whether or not anyone is
//! near: a loaded town is only a view of it.
//!
//! Each person keeps Commons' `DayPlan` day: wake, work, market, evening, sleep, a little off the bell by their own
//! offset. At work they make their trade's goods in real steps, the same ones a station shows: load each input, strokes
//! paced by their level and mood, then take the piece. They wait at the station when an input runs out, and a piece
//! left unfinished at the end of the shift is resumed the next day. When they clock out they are paid their share of
//! the day's value from the treasury, as far as it reaches. At the market hour they eat from the town's stores (meals
//! first) and buy their own needs and wants from their purse, first come first served: needs along the demand curve
//! and covered by the town when the purse is short (alms), wants only as far as the purse goes. At dawn food spoils,
//! the land's staples come in, and each open road sends caravans, which arrive after the road's length at its pace,
//! slowed by hard ground and winter (a frozen river or a snowed-in pass sends none).
//! Pure and deterministic: [`advance`] runs whole slices, so the same world advanced in one call or many ends the same.

use super::season;
use super::policy::{self, Policy};
use super::steps::{Act, Action};
use super::trade::{Good, Road, Town, dispatch};
use super::{Kind, demand_share, price_multiplier};
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[path = "production.rs"]
mod production;
pub use production::Production;

/// Ticks in a day, and the slice the clock runs in.
pub const DAY_TICKS: i64 = 24_000;
pub const SLICE: i64 = 100;
/// Phase edges in a person's own day (ticks after their dawn), as Commons' `DayPlan`.
const EDGES: [i64; 5] = [1_000, 9_000, 11_000, 12_500, 23_500];
/// The work phase's length, which a level-1 worker at an even mood fills making their trade's daily output.
pub const SHIFT_TICKS: i64 = EDGES[1] - EDGES[0];
/// Ticks to load one input, to take the finished piece, and between looks at the stores while waiting for an input.
pub const LOAD_TICKS: i64 = 20;
pub const TAKE_TICKS: i64 = 20;
pub const RECHECK_TICKS: i64 = 200;
/// Share of the day's value a worker is paid (Commons `TownWants.WAGE_SHARE`).
pub const WAGE_SHARE: f64 = 0.5;
/// Below this mood a person downs tools (Commons `Mood.STRIKE_BELOW`).
pub const STRIKE_BELOW: f64 = 20.0;
/// Food a person eats a day.
pub const FOOD_PER_DAY: f64 = 1.0;
/// The cooked food eaten first, and the preserved food eaten last (Commons' `meals` and `stores`).
pub const MEALS: &str = "meals";
pub const STORES: &str = "stores";
/// The least share of its rate a kept good still spoils at (Commons `RoomVerbs.KEEP_FLOOR`).
pub const KEEP_FLOOR: f64 = 0.1;
/// Workers each room of a kind seats for its `make` verb (Commons `Settlement.WORKERS_PER_ROOM`).
pub const WORKERS_PER_ROOM: i64 = 2;
const MAX_LEVEL: i32 = 99;

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum Phase {
    Wake,
    Work,
    Market,
    Evening,
    Sleep,
}

/// The phase at an absolute game time, for a person `offset` ticks off the bell.
pub fn phase(time: i64, offset: i32) -> Phase {
    let t = (time - i64::from(offset)).rem_euclid(DAY_TICKS);
    match EDGES.iter().position(|&e| t < e) {
        Some(0) | None => Phase::Wake,
        Some(1) => Phase::Work,
        Some(2) => Phase::Market,
        Some(3) => Phase::Evening,
        _ => Phase::Sleep,
    }
}

/// The next absolute time after `time` at which the person's phase changes.
pub fn next_edge(time: i64, offset: i32) -> i64 {
    let t = (time - i64::from(offset)).rem_euclid(DAY_TICKS);
    let e = EDGES.iter().copied().find(|&e| e > t).unwrap_or(DAY_TICKS + EDGES[0]);
    time + (e - t)
}

/// Work multiplier for a level: +2% a level (Exile Rules `StationPace.levelFactor`).
pub fn level_factor(level: i32) -> f64 {
    1.0 + 0.02 * f64::from(level.clamp(1, MAX_LEVEL) - 1)
}

/// Work multiplier for a mood: none below the strike line, 1 at 60 (Commons `Mood.outputFactor`).
pub fn output_factor(mood: f64) -> f64 {
    if mood < STRIKE_BELOW { 0.0 } else { 0.5 + (mood.clamp(0.0, 100.0) - 20.0) / 80.0 }
}

/// A trade's work: the good it makes, a level-1 worker's daily output, inputs per piece, and a level-1 stroke.
#[derive(Clone, Debug, Default, Serialize, Deserialize)]
pub struct Recipe {
    pub product: String,
    pub output: f64,
    pub inputs: BTreeMap<String, f64>,
    pub stroke_ticks: i64,
    /// The trade's station steps (`econ::steps`), when it has a step file; else `acts()` lays out loads, strokes, take.
    #[serde(default)]
    pub acts: Vec<Act>,
    /// For a trade from the land: what it makes in the months its own product yields too little (docs/seasons.md
    /// § N1; a farmer fells timber in winter), at the same pace.
    #[serde(default)]
    pub off_season: Option<String>,
    /// It works only the town's surplus: an input is taken only above the town's target stock of it (the
    /// preserver salts what the town can spare, docs/seasons.md § N2).
    #[serde(default)]
    pub surplus: bool,
}

impl Recipe {
    /// Whether it makes from the land: no inputs, in its recipe or its station steps.
    pub fn from_land(&self) -> bool {
        self.inputs.is_empty() && self.acts.iter().all(|a| a.inputs.is_empty())
    }

    /// The acts of one piece: the step file's, or a load per input, `strokes()` strokes and a take of the product.
    pub fn acts(&self) -> Vec<Act> {
        if !self.acts.is_empty() {
            return self.acts.clone();
        }
        let act = |action, ticks| Act { action, ticks, inputs: BTreeMap::new(), outputs: BTreeMap::new() };
        let mut acts: Vec<Act> = self.inputs.iter()
            .map(|(g, &u)| Act { inputs: BTreeMap::from([(g.clone(), u)]), ..act(Action::Load, LOAD_TICKS) }).collect();
        acts.extend((0..self.strokes()).map(|_| act(Action::Strike, self.stroke_ticks)));
        acts.push(Act { outputs: BTreeMap::from([(self.product.clone(), 1.0)]), ..act(Action::Take, TAKE_TICKS) });
        acts
    }

    /// Strokes to a piece, so a level-1 worker at an even mood makes `output` pieces in a shift.
    pub fn strokes(&self) -> i64 {
        let per_piece = SHIFT_TICKS as f64 / self.output.max(1e-6);
        let fixed = (self.inputs.len() as i64 * LOAD_TICKS + TAKE_TICKS) as f64;
        ((per_piece - fixed) / self.stroke_ticks.max(1) as f64).round().max(1.0) as i64
    }

    /// Ticks one stroke takes for a worker of this level and mood.
    pub fn stroke(&self, level: i32, mood: f64) -> i64 {
        let pace = level_factor(level) * output_factor(mood);
        ((self.stroke_ticks.max(1) as f64 / pace.max(1e-6)).round() as i64).max(1)
    }
}

/// What a person is doing at their work: the step, ticks left in it, and which input or stroke it is.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
pub enum Step {
    #[default]
    Idle,
    Load,
    Wait,
    Stroke,
    Take,
    /// The station working on its own (a firing): the act's ticks as written.
    Tend,
}

impl Step {
    fn of(action: Action) -> Step {
        match action {
            Action::Load => Step::Load,
            Action::Take => Step::Take,
            Action::Fire | Action::Wait => Step::Tend,
            _ => Step::Stroke,
        }
    }
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Task {
    pub step: Step,
    pub left: i64,
    pub index: i64,
}

/// What a person goes through a day of one good, and whether it is a need.
#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize)]
pub struct Portion {
    pub per_day: f64,
    pub kind: Kind,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Person {
    pub id: String,
    /// Their trade, or empty when they make nothing (no trade, hired at a station, away, or no seat at work).
    pub trade: String,
    pub level: i32,
    pub child: bool,
    pub offset: i32,
    pub purse: i64,
    pub mood: f64,
    #[serde(default)]
    pub appetite: BTreeMap<String, Portion>,
    #[serde(default)]
    pub task: Task,
    /// The phase they were last in; none until the clock first reaches them.
    #[serde(default)]
    pub phase: Option<Phase>,
    /// Pieces made this shift, and what they were last paid.
    #[serde(default)]
    pub made: f64,
    #[serde(default)]
    pub wage: i64,
    /// Share of their needs and wants met at their last market hour (-1 before the first).
    #[serde(default = "unknown")]
    pub needs_met: f64,
    #[serde(default = "unknown")]
    pub wants_met: f64,
    #[serde(default = "unknown")]
    pub fed: f64,
}

fn unknown() -> f64 {
    -1.0
}

/// One `make` room verb open in a town: each worker of `trade` (up to `rooms * WORKERS_PER_ROOM`) turns `from` into
/// `amount` of `good` a day (Commons `RoomVerbs.work`).
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct RoomMake {
    pub trade: String,
    pub good: String,
    pub rooms: i32,
    /// Available workers in the game; absent in older snapshots.
    pub workers: Option<i64>,
    pub amount: f64,
    pub from: BTreeMap<String, f64>,
}

/// What a town's open rooms do in the economy's database (#3305, Commons `town/RoomVerbs`):
/// `keep` (good or `"*"` -> best spoil share), `yield` (trade -> best output factor),
/// `make` (inputs to good per worker, two a room, at dawn), and `coin` (daily copper into the treasury).
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct RoomVerbs {
    #[serde(default, skip_serializing_if = "BTreeMap::is_empty")]
    pub keep: BTreeMap<String, f64>,
    #[serde(rename = "yield", default, skip_serializing_if = "BTreeMap::is_empty")]
    pub yields: BTreeMap<String, f64>,
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub make: Vec<RoomMake>,
    #[serde(default)]
    pub coin: i64,
}

impl RoomVerbs {
    pub fn is_empty(&self) -> bool {
        self.keep.is_empty() && self.yields.is_empty() && self.make.is_empty() && self.coin == 0
    }

    /// Share of its rate a good spoils at here (`KEEP_FLOOR` floor, matching `RoomVerbs.spoilFactor`).
    pub fn spoil_factor(&self, good: &str) -> f64 {
        let mut f = 1.0_f64;
        if let Some(&v) = self.keep.get(good) {
            f = f.min(v);
        }
        if let Some(&v) = self.keep.get("*") {
            f = f.min(v);
        }
        f.max(KEEP_FLOOR)
    }

    /// How many times its day's work a trade makes here (`RoomVerbs.yieldFactor`).
    pub fn yield_factor(&self, trade: &str) -> f64 {
        self.yields.get(trade).copied().unwrap_or(1.0).max(1.0)
    }
}

/// A town: its stores and treasury (`town`), its people, and today's coin: spent at market, alms, wages.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Place {
    pub town: Town,
    pub people: Vec<Person>,
    #[serde(default)]
    pub spent: i64,
    #[serde(default)]
    pub alms: i64,
    #[serde(default)]
    pub wages: i64,
    /// Each good's market hours (#2862): what its people asked and got today, and the share met on the last full day.
    #[serde(default)]
    pub tally: Tally,
    /// What the town's open rooms do here (`keep`, `yield`, `make`, `coin`, #3305).
    #[serde(default)]
    pub room_verbs: RoomVerbs,
}

/// A town's market hours good by good: today's units asked and got (`[asked, got]`), and the share of each good the
/// last full day met (0 to 1), which dawn works out from today's before clearing it. The game reads `met` back for
/// the town's boards, talk and shortage streaks (Commons `TownWants.fromSim`).
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct Tally {
    #[serde(default)]
    pub ring_factor: Option<f64>,
    #[serde(default)]
    pub policy: Policy,
    #[serde(default)]
    pub arrears: i64,
    #[serde(default)]
    pub taxes: i64,
    #[serde(default)]
    pub transfers: i64,
    /// Signed production by good, net of intermediate inputs since dawn.
    #[serde(default)]
    pub output: BTreeMap<String, f64>,
    /// Opt in to measurements of whole days. Omitted by legacy and hosted accounts.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub production: Option<Production>,
    #[serde(default)]
    pub utility: f64,
    #[serde(default)]
    pub today: BTreeMap<String, [f64; 2]>,
    #[serde(default)]
    pub met: BTreeMap<String, f64>,
}

impl Tally {
    /// Production increases both measures. Inputs only reduce net output.
    fn produced(&mut self, good: &str, units: f64) {
        *self.output.entry(good.to_owned()).or_default() += units;
        if let Some(gross) = &mut self.production {
            gross.record(good, units);
        }
    }

    /// One person's portion of a good at their market hour: the units asked and got.
    pub fn add(&mut self, good: &str, asked: f64, got: f64) {
        let t = self.today.entry(good.to_string()).or_insert([0.0, 0.0]);
        t[0] += asked;
        t[1] += got.min(asked);
    }

    /// Dawn: today's shares become the last day's, and a new day's tally starts. A day nobody asked anything keeps
    /// the last day's shares (a town between market hours, or emptied).
    pub fn close(&mut self) {
        if self.today.is_empty() {
            return;
        }
        self.met = self.today.iter().filter(|(_, t)| t[0] > 1e-9).map(|(g, t)| (g.clone(), (t[1] / t[0]).min(1.0))).collect();
        self.today.clear();
    }
}

/// A road as the clock sees it: the trade rules' road, its length in blocks and a caravan's pace in blocks a tick.
/// `terrain` is how much longer its ground makes the way than the flat (1 on the flat, more over hills; the game
/// reads it from the route's heights, #2206); `way` is how it carries, and `pass` marks a route over the snow line.
#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Route {
    pub road: Road,
    pub length: f64,
    pub pace: f64,
    #[serde(default)]
    pub owed: [i64; 2],
    #[serde(default = "flat")]
    pub terrain: f64,
    #[serde(default)]
    pub way: season::Way,
    #[serde(default)]
    pub pass: bool,
}

fn flat() -> f64 {
    1.0
}

impl Route {
    /// Ticks from leaving to arriving out of winter: the length at the pace, longer over hard ground.
    pub fn travel(&self) -> i64 {
        self.travel_at(1.0)
    }

    /// Ticks from leaving to arriving between two towns in their seasons, or none while the way is shut (N4): the
    /// slower of the two ends' winters sets the pace.
    pub fn travel_between(&self, a: &Town, b: &Town) -> Option<i64> {
        let at = |t: &Town| season::road_pace(self.way, self.pass, season::season_of(t.month), t.swing);
        Some(self.travel_at(at(a)?.min(at(b)?)))
    }

    fn travel_at(&self, slow: f64) -> i64 {
        let ground = if self.way.over_ground() { self.terrain.max(1.0) } else { 1.0 };
        (self.length.max(0.0) * ground / (self.pace * slow).max(1e-6)).ceil() as i64
    }
}

/// Goods bought at one town and on their way to another; paid for when they left.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Caravan {
    pub from: i32,
    pub to: i32,
    pub good: String,
    pub cargo: f64,
    pub paid: i64,
    pub toll: i64,
    pub left: i64,
    pub arrives: i64,
}

/// What a caravan carries after `units` of it are lost on the road (#2212): robbed, killed, or sold off the cart to a
/// player the game saw. Never below nothing; a loss that is not a positive number takes nothing. The buyer paid when
/// it left, so the loss is theirs: their stores get what is left when it arrives.
pub fn lose(cargo: f64, units: f64) -> f64 {
    if !(units > 0.0) {
        return cargo;
    }
    (cargo - units).max(0.0)
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct World {
    /// The game's time in ticks since its first dawn.
    pub time: i64,
    pub price_level: f64,
    pub goods: Vec<Good>,
    /// Each trade's work, by trade id.
    pub recipes: BTreeMap<String, Recipe>,
    pub places: Vec<Place>,
    pub routes: Vec<Route>,
    pub caravans: Vec<Caravan>,
}

/// What happened in an [`advance`]: the dawns passed, caravans sent and arrived, and tolls taken.
#[derive(Clone, Debug, Default, PartialEq)]
pub struct Report {
    pub dawns: Vec<i64>,
    pub sent: Vec<Caravan>,
    pub arrived: Vec<Caravan>,
    pub tolls: i64,
}

/// Match Commons PriceRule.unitPrice followed by PriceLevel.apply. Both round to copper.
pub fn unit_price(base: i64, stock: f64, target: f64, level: f64) -> i64 {
    let local = (base as f64 * price_multiplier(stock, target)).round().max(1.);
    (local * level).round().max(1.) as i64
}

impl World {
    pub fn good(&self, id: &str) -> Option<&Good> {
        self.goods.iter().find(|g| g.id == id)
    }

    pub fn local_level(&self, place: &Place) -> f64 {
        self.price_level * place.tally.ring_factor.unwrap_or(1.)
    }

    /// Today's price of a good at a town, in copper, never below one.
    pub fn price(&self, place: &Place, g: &Good) -> i64 {
        unit_price(g.base, place.town.stock(&g.id), place.town.target(g), self.local_level(place))
    }

    /// The work a trade does at a town this month and the yield on its product: a trade from the land makes its
    /// good at the month's yield, or its off-season product when that yield is too low; a craft follows its inputs.
    pub fn today(&self, town: &Town, trade: &str) -> Option<(Recipe, f64)> {
        let r = self.recipes.get(trade)?;
        if !r.from_land() {
            return Some((r.clone(), 1.0));
        }
        let at = |good: &str| self.good(good).map_or(1.0, |g| g.yield_at(town));
        let own = at(&r.product);
        match &r.off_season {
            Some(off) if season::off_season(own) && self.good(off).is_some() => {
                Some((Recipe { product: off.clone(), acts: vec![], off_season: None, ..r.clone() }, at(off)))
            }
            _ => Some((r.clone(), own)),
        }
    }
}

/// Runs the world forward to `to` (rounded down to a whole slice).
pub fn advance(w: &mut World, to: i64) -> Report {
    let mut r = Report::default();
    let end = to.div_euclid(SLICE) * SLICE;
    w.time = w.time.div_euclid(SLICE) * SLICE;
    while w.time < end {
        let (t0, t1) = (w.time, w.time + SLICE);
        if t0.rem_euclid(DAY_TICKS) == 0 {
            dawn(w, t0, &mut r);
        }
        for pi in 0..w.places.len() {
            for i in 0..w.places[pi].people.len() {
                live(w, pi, i, t0, t1);
            }
        }
        arrive(w, t1, &mut r);
        w.time = t1;
        if t1.rem_euclid(DAY_TICKS) == 0 {
            for p in &mut w.places {
                if let Some(gross) = &mut p.tally.production {
                    gross.close(t1);
                }
            }
        }
    }
    r
}

/// Dawn: spoilage, the land's staples, open rooms' `make` and `coin` verbs, the day's coin reset, and caravans sent
/// along every open road.
fn dawn(w: &mut World, t: i64, r: &mut Report) {
    r.dawns.push(t.div_euclid(DAY_TICKS));
    for p in &mut w.places {
        p.town.spoil_factors = p.room_verbs.keep.clone();
        p.tally.output.clear();
        if let Some(gross) = &mut p.tally.production {
            gross.start(t);
        }
        p.tally.taxes = 0;
        p.tally.transfers = 0;
        p.tally.utility = 0.0;
        p.town.harvest(&w.goods);
        for (id, amount) in &p.town.makes {
            let factor = w.goods.iter().find(|g| g.id == *id).map_or(1.0, |g| g.yield_at(&p.town));
            p.tally.produced(id, amount * factor);
        }
        room_work(p, &w.goods);
        policy::settle(p);
        (p.spent, p.alms, p.wages) = (0, 0, 0);
        p.tally.close();
    }
    let at: BTreeMap<i32, usize> = w.places.iter().enumerate().map(|(i, p)| (p.town.id, i)).collect();
    let goods = priced(w);
    for ri in 0..w.routes.len() {
        let road = w.routes[ri].road.clone();
        let (Some(&a), Some(&b)) = (at.get(&road.a), at.get(&road.b)) else { continue };
        if !road.open || a == b {
            continue;
        }
        let Some(travel) = w.routes[ri].travel_between(&w.places[a].town, &w.places[b].town) else {
            continue; // snowed in or frozen: the towns live on their stores
        };
        let mut towns = [w.places[a].town.clone(), w.places[b].town.clone()];
        let sent = dispatch(&mut towns, 0, 1, &road, &goods, &mut w.routes[ri].owed);
        let [ta, tb] = towns;
        (w.places[a].town, w.places[b].town) = (ta, tb);
        let arrives = t + travel;
        for (s, cargo) in sent {
            r.tolls += s.toll;
            let c = Caravan { from: s.from, to: s.to, good: s.good, cargo, paid: s.paid, toll: s.toll, left: t, arrives };
            r.sent.push(c.clone());
            w.caravans.push(c);
        }
    }
}

/// The rooms' day of work at dawn (#3305, Commons `RoomVerbs.work`): each open `make` turns spare inputs into its good
/// per worker of its trade (at most `WORKERS_PER_ROOM` a room), and `coin` pays the treasury.
fn room_work(p: &mut Place, goods: &[Good]) {
    for m in &p.room_verbs.make {
        if !goods.iter().any(|g| g.id == m.good) || m.rooms <= 0 || m.amount <= 0.0 {
            continue;
        }
        let residents = p.people.iter().filter(|q| !q.child && q.trade == m.trade).count() as i64;
        let workers = m.workers.unwrap_or(residents).clamp(0, residents);
        let seats = i64::from(m.rooms) * WORKERS_PER_ROOM;
        let mut amount = (workers.min(seats) as f64) * m.amount;
        for (in_good, &in_per) in &m.from {
            if in_per > 0.0 {
                amount = amount.min(p.town.stock(in_good).max(0.0) / in_per);
            }
        }
        if amount <= 0.0 {
            if workers > 0 && let Some(gross) = &mut p.tally.production {
                gross.record(&m.good, 0.);
            }
            continue;
        }
        for (in_good, &in_per) in &m.from {
            p.town.add(in_good, -amount * in_per);
            *p.tally.output.entry(in_good.clone()).or_default() -= amount * in_per;
        }
        p.town.add(&m.good, amount);
        p.tally.produced(&m.good, amount);
    }
    if p.room_verbs.coin != 0 {
        p.town.treasury += p.room_verbs.coin;
    }
}

/// The goods at their price level, for the trade rules, which price at base.
fn priced(w: &World) -> Vec<Good> {
    w.goods.iter().map(|g| Good { base: ((g.base as f64) * w.price_level).round().max(1.0) as i64, ..g.clone() }).collect()
}

fn arrive(w: &mut World, t: i64, r: &mut Report) {
    let (here, still): (Vec<Caravan>, Vec<Caravan>) = std::mem::take(&mut w.caravans).into_iter().partition(|c| c.arrives <= t);
    w.caravans = still;
    for c in here {
        if let Some(p) = w.places.iter_mut().find(|p| p.town.id == c.to) {
            p.town.add(&c.good, c.cargo);
        }
        r.arrived.push(c);
    }
}

/// One person's slice of the day, cut at their phase edges.
fn live(w: &mut World, pi: usize, i: usize, t0: i64, t1: i64) {
    let mut t = t0;
    while t < t1 {
        let p = &w.places[pi].people[i];
        let ph = phase(t, p.offset);
        let edge = next_edge(t, p.offset).min(t1);
        match p.phase {
            None => w.places[pi].people[i].phase = Some(ph),
            Some(was) if was != ph => enter(w, pi, i, was, ph),
            _ => {}
        }
        if ph == Phase::Work {
            work(w, pi, i, edge - t);
        }
        t = edge;
    }
}

fn enter(w: &mut World, pi: usize, i: usize, was: Phase, now: Phase) {
    w.places[pi].people[i].phase = Some(now);
    if now == Phase::Work {
        w.places[pi].people[i].made = 0.0;
    }
    if was == Phase::Work {
        pay(w, pi, i);
    }
    if now == Phase::Market {
        eat(w, pi, i);
        shop(w, pi, i);
    }
}

/// `budget` ticks at their trade's work: through the acts of a piece in order, each using its inputs from the town's
/// stores as it begins (waiting at the station while they are short) and putting its outputs in as it ends.
fn work(w: &mut World, pi: usize, i: usize, mut budget: i64) {
    let p = &w.places[pi].people[i];
    let Some((recipe, yields)) = w.today(&w.places[pi].town, &p.trade) else { return };
    if p.child {
        return;
    }
    let yields = yields * w.places[pi].room_verbs.yield_factor(&p.trade);
    let mood = p.mood;
    let level = p.level;
    // A staffed shift can genuinely yield zero. An absent trade, a child,
    // or a district making the good in the game supplies no observation.
    if let Some(gross) = &mut w.places[pi].tally.production {
        gross.record(&recipe.product, 0.);
    }
    if output_factor(mood) <= 0.0 {
        return;
    }
    let acts = recipe.acts();
    let product = recipe.product.clone();
    // What the town keeps back from a surplus trade: its target stock of each input.
    let keep: BTreeMap<String, f64> = if recipe.surplus {
        acts.iter().flat_map(|a| a.inputs.keys()).filter_map(|g| Some((g.clone(), w.places[pi].town.target(w.good(g)?))))
            .collect()
    } else {
        BTreeMap::new()
    };
    let pace = level_factor(level) * output_factor(mood);
    let place = &mut w.places[pi];
    let mut task = place.people[i].task;
    let mut guard = 0;
    while budget > 0 && guard < 10_000 && !acts.is_empty() {
        guard += 1;
        if task.step == Step::Idle {
            task = begin(place, &acts, 0, pace, &keep);
            continue;
        }
        let used = budget.min(task.left);
        task.left -= used;
        budget -= used;
        if task.left > 0 {
            break;
        }
        if task.step == Step::Wait {
            task = begin(place, &acts, task.index, pace, &keep);
            continue;
        }
        let Some(done) = acts.get(task.index as usize) else {
            task = Task::default();
            continue;
        };
        for (g, &u) in &done.outputs {
            let u = if *g == product { u * yields } else { u };
            place.town.add(g, u);
            place.tally.produced(g, u);
            if *g == product {
                place.people[i].made += u;
            }
        }
        task = if (task.index + 1) as usize >= acts.len() { Task::default() } else { begin(place, &acts, task.index + 1, pace, &keep) };
    }
    place.people[i].task = task;
}

/// Begins act `index` when the stores hold its inputs over what the town `keep`s back (using them), else waits at the
/// station to look again.
fn begin(place: &mut Place, acts: &[Act], index: i64, pace: f64, keep: &BTreeMap<String, f64>) -> Task {
    let town = &mut place.town;
    let Some(act) = acts.get(index as usize) else { return Task::default() };
    if act.inputs.iter().any(|(g, &u)| town.stock(g) - keep.get(g).copied().unwrap_or(0.0) + 1e-9 < u) {
        return Task { step: Step::Wait, left: RECHECK_TICKS, index };
    }
    for (g, &u) in &act.inputs {
        town.add(g, -u);
        *place.tally.output.entry(g.clone()).or_default() -= u;
    }
    let ticks = if act.action.by_hand() { ((act.ticks as f64 / pace.max(1e-6)).round() as i64).max(1) } else { act.ticks.max(1) };
    Task { step: Step::of(act.action), left: ticks, index }
}

/// Clocking out: their share of the shift's value, from the treasury as far as it reaches.
fn pay(w: &mut World, pi: usize, i: usize) {
    let p = &w.places[pi].people[i];
    let Some((recipe, _)) = w.today(&w.places[pi].town, &p.trade) else { return };
    let town = &w.places[pi].town;
    let value = |id: &str| w.good(id).map_or(0, |g| w.price(&w.places[pi], g)) as f64;
    let inputs: f64 = recipe.inputs.iter().map(|(g, u)| value(g) * u).sum();
    let owed = ((p.made * (value(&recipe.product) - inputs)).max(0.0) * WAGE_SHARE).round() as i64;
    let gross = owed.min(town.treasury.max(0));
    let place = &mut w.places[pi];
    let tax = (i128::from(gross) * i128::from(place.tally.policy.wage_tax) / 100) as i64;
    let paid = gross - tax;
    place.tally.taxes += tax;
    place.town.treasury -= paid;
    place.wages += paid;
    place.people[i].purse += paid;
    place.people[i].wage = paid;
}

/// The day's food from the town's stores, meals first and the preserved stores last, kept for when the fresh runs out:
/// the town's larder, not their purse (as Commons).
fn eat(w: &mut World, pi: usize, i: usize) {
    let foods: Vec<String> = w.goods.iter().filter(|g| g.food).map(|g| g.id.clone()).collect();
    let town = &mut w.places[pi].town;
    let mut left = FOOD_PER_DAY;
    let rank = |f: &String| match f.as_str() { MEALS => 0, STORES => 2, _ => 1 };
    let mut order: Vec<&String> = foods.iter().collect();
    order.sort_by_key(|f| rank(*f));
    for f in order {
        let take = left.min(town.stock(f));
        town.add(f, -take);
        left -= take;
    }
    w.places[pi].people[i].fed = 1.0 - left / FOOD_PER_DAY;
}

pub fn household_price(w: &World, place: &Place, g: &Good) -> (i64, f64) {
    let price = w.price(place, g);
    let charged = place.tally.policy.price(&g.id, price);
    let ratio = price_multiplier(place.town.stock(&g.id), place.town.target(g));
    (charged, if charged == price { ratio } else { charged as f64 / (w.local_level(place) * g.base.max(1) as f64) })
}

/// Their own buying at the market hour: needs first, then wants, each along the demand curve at today's price.
fn shop(w: &mut World, pi: usize, i: usize) {
    let appetite = w.places[pi].people[i].appetite.clone();
    let (mut needs, mut wants) = (Vec::new(), Vec::new());
    for kind in [Kind::Need, Kind::Want] {
        let mut basket: Vec<_> = appetite.iter().filter(|(_, p)| p.kind == kind && p.per_day > 0.0).collect();
        if kind == Kind::Want {
            let place = &w.places[pi];
            basket.sort_by_cached_key(|(id, portion)| {
                let Some(g) = w.good(id) else { return std::cmp::Reverse(0) };
                let (price, ratio) = household_price(w, place, g);
                let score = policy::preference(portion.per_day, ratio, price, place.town.stock(id), place.people[i].purse);
                std::cmp::Reverse(score.to_bits())
            });
        }
        for (good, portion) in basket {
            let Some(g) = w.good(good).cloned() else { continue };
            let town = &w.places[pi].town;
            let (price, ratio) = household_price(w, &w.places[pi], &g);
            let purse = w.places[pi].people[i].purse;
            let mut units = portion.per_day * demand_share(kind, ratio);
            if kind == Kind::Want {
                units = units.min(purse as f64 / price as f64);
            }
            units = units.min(town.stock(good)).max(0.0);
            let cost = if units > 1e-9 { (units * price as f64 - 1e-9).ceil() as i64 } else { 0 };
            let paid = cost.min(purse);
            let place = &mut w.places[pi];
            place.town.add(good, -units);
            place.town.treasury += paid;
            place.spent += paid;
            if kind == Kind::Need {
                place.alms += cost - paid;
            }
            place.people[i].purse -= paid;
            place.tally.add(good, portion.per_day, units);
            place.tally.utility += policy::utility(kind, units / portion.per_day);
            let met = (units / portion.per_day).min(1.0);
            if kind == Kind::Need { needs.push(met) } else { wants.push(met) }
        }
    }
    let mean = |v: &[f64], none: f64| if v.is_empty() { none } else { v.iter().sum::<f64>() / v.len() as f64 };
    let p = &mut w.places[pi].people[i];
    p.needs_met = mean(&needs, 1.0);
    p.wants_met = mean(&wants, 0.0);
}

#[cfg(test)]
#[path = "life_tests.rs"]
mod tests;

#[cfg(test)]
#[path = "season_tests.rs"]
mod season_tests;
