//! A town's day beyond its economy (#2324): its tier, its people's five needs and the mood they add up to, who
//! arrives, who comes of age, and who leaves for a happier town. The twin of Commons' `town/Settlement.step` (the part
//! after the market), `town/Needs`, `town/Mood`, `economy/Tier` and `world/DailyTick.migrate`, so the dawn can run it
//! for towns no player is near; the game keeps the bodies. Tier, mood and the needs' scores are checked against the
//! fixture the Java reads too (`libs/exile-rules/src/test/resources/economy/town.txt`).
//!
//! Nothing here reads the market: the caller hands in how the town ate ([`Meal`]) and what stands in it ([`Town`]),
//! as `Settlement.step` hands them to `updateNeeds`. What other mods add to a mood (Legends' traits and memories,
//! `MoodModifiers`) arrives as each person's `modifier`, already clamped by [`modifier`].

use super::migrate::{self, Place};
use serde::{Deserialize, Serialize};

/// Below this mood the town will not grow by a common settler; below [`LEAVE_BELOW`] its unhappiest may leave.
pub const GROW_AT_LEAST: f64 = 40.0;
pub const LEAVE_BELOW: f64 = 30.0;
/// The unhappy are asked whether they leave every this many days.
pub const MIGRATION_EVERY_DAYS: i64 = 3;
/// A town is fed when its market holds this many days of food for everyone.
pub const GROW_FOOD_DAYS: f64 = 2.0;
/// Safety settles this much a day back toward its base.
pub const SAFETY_BASE: f64 = 50.0;
pub const SAFETY_SETTLE: f64 = 1.0;
/// What each guard golem and each manned post adds to safety, and the most they add together.
pub const SAFETY_PER_GUARD: f64 = 5.0;
pub const SAFETY_PER_POST: f64 = 3.0;
pub const GUARD_SAFETY_CAP: f64 = 25.0;
/// The most other mods' offsets move a mood, either way.
pub const MODIFIER_MAX: f64 = 25.0;
/// The base weight of each need in a mood.
pub const W_FOOD: f64 = 0.30;
pub const W_HOME: f64 = 0.20;
pub const W_WORK: f64 = 0.20;
pub const W_SAFETY: f64 = 0.15;
pub const W_COMMUNITY: f64 = 0.15;

/// Settlement size: each needs a population and buildings.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
pub enum Tier {
    Hamlet,
    Village,
    Town,
    City,
}

impl Tier {
    pub const ALL: [Tier; 4] = [Tier::Hamlet, Tier::Village, Tier::Town, Tier::City];

    /// The smallest population for the tier.
    pub fn population(self) -> usize {
        match self {
            Tier::Hamlet => 0,
            Tier::Village => 6,
            Tier::Town => 15,
            Tier::City => 30,
        }
    }

    /// The buildings the town must have.
    pub fn features(self) -> &'static [&'static str] {
        match self {
            Tier::Hamlet | Tier::Village => &[],
            Tier::Town => &["mill", "smithy"],
            Tier::City => &["mill", "smithy", "train_station", "powered_workshop"],
        }
    }

    /// The highest tier a settlement qualifies for (Commons `Tier.of`).
    pub fn of(population: usize, features: &[&str]) -> Tier {
        let mut best = Tier::Hamlet;
        for t in Tier::ALL {
            if population >= t.population() && t.features().iter().all(|f| features.contains(f)) {
                best = t;
            }
        }
        best
    }
}

pub fn clamp(v: f64) -> f64 {
    v.clamp(0.0, 100.0)
}

/// How much each need counts toward a mood, as a multiplier on the base weights (1: as everyone).
#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize)]
pub struct Weights {
    pub food: f64,
    pub home: f64,
    pub work: f64,
    pub safety: f64,
    pub community: f64,
}

impl Weights {
    pub const EVEN: Weights = Weights { food: 1.0, home: 1.0, work: 1.0, safety: 1.0, community: 1.0 };
}

impl Default for Weights {
    fn default() -> Self {
        Weights::EVEN
    }
}

/// A townsperson's five needs, each 0 to 100, and the offset other rules add (Commons `Needs`).
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(default)]
pub struct Needs {
    pub food: f64,
    pub home: f64,
    pub work: f64,
    pub safety: f64,
    pub community: f64,
    pub modifier: f64,
    pub weights: Weights,
}

impl Default for Needs {
    fn default() -> Self {
        Needs { food: 50.0, home: 50.0, work: 50.0, safety: 50.0, community: 50.0, modifier: 0.0, weights: Weights::EVEN }
    }
}

impl Needs {
    /// The mood the needs add up to: their weighted mean plus the modifier, 0 to 100.
    pub fn mood(&self) -> f64 {
        let m = &self.weights;
        let (wf, wh, ww, ws, wc) =
            (W_FOOD * m.food, W_HOME * m.home, W_WORK * m.work, W_SAFETY * m.safety, W_COMMUNITY * m.community);
        let sum = wf + wh + ww + ws + wc;
        if sum <= 0.0 {
            return clamp(self.modifier + 50.0);
        }
        clamp((self.food * wf + self.home * wh + self.work * ww + self.safety * ws + self.community * wc) / sum + self.modifier)
    }

    /// The lowest need's name; of equals, the first of food, home, work, safety, community.
    pub fn worst(&self) -> &'static str {
        let mut name = "food";
        let mut v = self.food;
        for (n, x) in [("home", self.home), ("work", self.work), ("safety", self.safety), ("community", self.community)] {
            if x < v {
                name = n;
                v = x;
            }
        }
        name
    }
}

/// What a mood is called (Commons `Mood.band`).
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum Band {
    Miserable,
    Unhappy,
    Content,
    Happy,
    Joyful,
}

pub fn band(mood: f64) -> Band {
    if mood < 20.0 {
        Band::Miserable
    } else if mood < 40.0 {
        Band::Unhappy
    } else if mood < 60.0 {
        Band::Content
    } else if mood < 80.0 {
        Band::Happy
    } else {
        Band::Joyful
    }
}

/// Price factor for players: 0.8 at mood 100, 1.0 at 50, 1.2 at 0 (Commons `Mood.priceFactor`).
pub fn price_factor(mood: f64) -> f64 {
    1.0 + (50.0 - clamp(mood)) / 250.0
}

/// A day's need settles halfway from yesterday's toward today's score.
pub fn smooth(old: f64, now: f64) -> f64 {
    clamp(old * 0.5 + now * 0.5)
}

/// The food need's score for a day: how fed, how varied (up to four foods), how much of it was cooked meals.
pub fn food_score(fed: f64, variety: i32, meal_share: f64) -> f64 {
    fed * 60.0 + f64::from(variety.min(4)) / 4.0 * 25.0 + meal_share * 15.0
}

/// The work need's score: children play; a worker with tools to hand is content, without them less so; the idle are not.
pub fn work_score(child: bool, working: bool, tools: bool) -> f64 {
    if child {
        80.0
    } else if working {
        if tools { 80.0 } else { 50.0 }
    } else {
        20.0
    }
}

/// Other rules' offsets on a mood, summed and kept within [`MODIFIER_MAX`] (Commons `MoodModifiers.total`).
pub fn modifier(offsets: impl IntoIterator<Item = f64>) -> f64 {
    offsets.into_iter().sum::<f64>().clamp(-MODIFIER_MAX, MODIFIER_MAX)
}

/// Safety with the guards' share and the rooms' (an armoury, an ossuary).
pub fn safety_with_guards(safety: f64, guards: i32, posts_manned: i32, rooms: f64) -> f64 {
    let watch = f64::from(guards.max(0)) * SAFETY_PER_GUARD + f64::from(posts_manned.max(0)) * SAFETY_PER_POST;
    clamp(safety + watch.min(GUARD_SAFETY_CAP) + rooms)
}

/// A day's settling of safety toward its base: a raid's fear and a won fight's confidence both wear off.
pub fn settle_safety(safety: f64) -> f64 {
    if safety > SAFETY_BASE { (safety - SAFETY_SETTLE).max(SAFETY_BASE) } else { (safety + SAFETY_SETTLE).min(SAFETY_BASE) }
}

/// One of a town's people, as its day sees them.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Resident {
    pub id: String,
    pub needs: Needs,
    /// Whether they have a home, and what it is worth to them (0 to 100).
    pub housed: bool,
    pub home_value: f64,
    /// The day they are grown; a child before it.
    pub grown_on: i64,
    /// Whether the bedroom they sleep in is their own (a child, and a grown child still at home, has none).
    pub owns_bedroom: bool,
    /// Whether they have work: a trade, or a specialist's calling.
    pub working: bool,
    /// The trade they work, if any (a founder's, or one chosen since).
    pub trade: Option<String>,
    /// A specialist or a founder: they came for a reason and stay.
    pub keeps_role: bool,
}

impl Resident {
    pub fn child(&self, day: i64) -> bool {
        day < self.grown_on
    }

    /// Grown, but still in someone else's room: the next to move out when no bedroom comes free.
    pub fn lives_at_home(&self, day: i64) -> bool {
        !self.owns_bedroom && !self.child(day)
    }
}

/// How the town ate today: the share of portions met, how many foods, and the share that was cooked meals.
#[derive(Clone, Copy, Debug, PartialEq, Serialize, Deserialize)]
pub struct Meal {
    pub fed: f64,
    pub variety: i32,
    pub meal_share: f64,
}

/// A town as its day sees it.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Town {
    pub id: String,
    pub x: f64,
    pub z: f64,
    /// Days stepped.
    pub day: i64,
    pub tier: Tier,
    pub features: Vec<String>,
    pub people: Vec<Resident>,
    pub free_bedrooms: i32,
    pub safety: f64,
    pub guards: i32,
    pub posts_manned: i32,
    pub community: f64,
    /// What the rooms add to safety and to community (Commons `RoomVerbs`).
    pub room_safety: f64,
    pub room_community: f64,
    /// Whether a worker has tools to hand: a day's tools in the market, or a tool shed that lends them.
    pub tools: bool,
    /// Whether the market holds [`GROW_FOOD_DAYS`] of food for everyone ([`fed`]).
    pub fed: bool,
    /// The core trades whose work site stands in town, in id order.
    pub work_sites: Vec<String>,
}

/// Whether a town's food stock feeds it: enough for everyone for [`GROW_FOOD_DAYS`] (Commons `Settlement.fed`).
pub fn fed(food_stock: f64, population: usize) -> bool {
    food_stock >= GROW_FOOD_DAYS * population.max(1) as f64
}

impl Town {
    pub fn average_mood(&self) -> f64 {
        if self.people.is_empty() {
            return 50.0;
        }
        self.people.iter().map(|p| p.needs.mood()).sum::<f64>() / self.people.len() as f64
    }

    /// The town as a migrant sees it.
    pub fn place(&self) -> Place {
        Place { id: self.id.clone(), x: self.x, z: self.z, mood: self.average_mood(), free_bedrooms: self.free_bedrooms }
    }

    /// The first core trade whose work site stands in town and that nobody here works yet.
    pub fn open_trade(&self) -> Option<&str> {
        self.work_sites.iter().map(String::as_str).find(|t| !self.people.iter().any(|p| p.trade.as_deref() == Some(*t)))
    }
}

/// Who comes to a town with a free bedroom.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum Arrival {
    /// A specialist whose condition holds (the game decides which; it knows the definitions).
    Specialist(String),
    /// A founder for a core trade whose work site stands empty.
    Founder(String),
    /// Anyone else: only to a fed, content town.
    Settler,
}

/// The day's one arrival check (Commons `Settlement.grow`): a specialist first, then a founder, both needing only a
/// free bedroom; a common settler only when the town is content and fed.
pub fn arrival(town: &Town, specialist: Option<String>) -> Option<Arrival> {
    if town.free_bedrooms <= 0 {
        return None;
    }
    if let Some(s) = specialist {
        return Some(Arrival::Specialist(s));
    }
    if let Some(t) = town.open_trade() {
        return Some(Arrival::Founder(t.to_string()));
    }
    (town.average_mood() >= GROW_AT_LEAST && town.fed).then_some(Arrival::Settler)
}

/// What a town's day did.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Day {
    pub arrival: Option<Arrival>,
    /// Who would leave, if somewhere better will have them ([`migrate`]).
    pub migrant: Option<String>,
    pub tier: Tier,
    pub tier_changed: bool,
}

/// One day of a town past its market, in `Settlement.step`'s order: the needs settle toward today's scores, safety
/// settles, grown children take a free bedroom, someone may arrive, someone may be picked to leave, and the tier is
/// read again. `answers` says a person answers for themselves and stays for now (Legends has them walk out in their own
/// time); a newcomer's id comes from `new_id`. The newcomer is in the town when this returns; the migrant has not left.
pub fn day(
    town: &mut Town,
    meal: Meal,
    specialist: Option<String>,
    answers: impl Fn(&Resident) -> bool,
    new_id: impl FnOnce() -> String,
) -> Day {
    town.day += 1;
    update_needs(town, meal);
    town.safety = settle_safety(town.safety);
    come_of_age(town);
    let arrival = arrival(town, specialist);
    if let Some(a) = &arrival {
        let trade = match a {
            Arrival::Founder(t) => Some(t.clone()),
            _ => None,
        };
        town.people.push(Resident {
            id: new_id(),
            needs: Needs::default(),
            housed: false,
            home_value: 0.0,
            grown_on: 0,
            owns_bedroom: true,
            working: !matches!(a, Arrival::Settler),
            trade,
            keeps_role: !matches!(a, Arrival::Settler),
        });
        town.free_bedrooms -= 1;
    }
    let migrant = pick_migrant(town, answers).map(str::to_string);
    let before = town.tier;
    let features: Vec<&str> = town.features.iter().map(String::as_str).collect();
    town.tier = Tier::of(town.people.len(), &features);
    Day { arrival, migrant, tier: town.tier, tier_changed: town.tier != before }
}

/// Each need settles halfway toward today's score (Commons `Settlement.updateNeeds`).
pub fn update_needs(town: &mut Town, meal: Meal) {
    let food = food_score(meal.fed, meal.variety, meal.meal_share);
    let safety = safety_with_guards(town.safety, town.guards, town.posts_manned, town.room_safety);
    let community = clamp(town.community + town.room_community);
    let (day, tools) = (town.day, town.tools);
    for p in &mut town.people {
        let home = if p.housed { clamp(p.home_value) } else { 0.0 };
        let work = work_score(p.child(day), p.working, tools);
        p.needs.food = smooth(p.needs.food, food);
        p.needs.home = smooth(p.needs.home, home);
        p.needs.work = smooth(p.needs.work, work);
        p.needs.safety = smooth(p.needs.safety, safety);
        p.needs.community = smooth(p.needs.community, community);
    }
}

/// Grown children take a free bedroom when there is one, in the order they are listed.
pub fn come_of_age(town: &mut Town) {
    let day = town.day;
    for p in &mut town.people {
        if p.lives_at_home(day) && town.free_bedrooms > 0 {
            p.owns_bedroom = true;
            town.free_bedrooms -= 1;
        }
    }
}

/// Who would leave today (Commons `Settlement.pickMigrant`): a grown child with no room of their own, any day; else,
/// every [`MIGRATION_EVERY_DAYS`], the unhappiest adult below [`LEAVE_BELOW`] who keeps no role, unless they answer for
/// themselves. Of equally unhappy people, the first listed.
pub fn pick_migrant(town: &Town, answers: impl Fn(&Resident) -> bool) -> Option<&str> {
    let day = town.day;
    if let Some(p) = town.people.iter().find(|p| p.lives_at_home(day)) {
        return Some(&p.id);
    }
    if day % MIGRATION_EVERY_DAYS != 0 {
        return None;
    }
    let mut worst: Option<(&Resident, f64)> = None;
    for p in town.people.iter().filter(|p| !p.keeps_role && !p.child(day)) {
        let mood = p.needs.mood();
        if mood < LEAVE_BELOW && worst.is_none_or(|(_, m)| mood < m) {
            worst = Some((p, mood));
        }
    }
    worst.filter(|(p, _)| !answers(p)).map(|(p, _)| p.id.as_str())
}

/// Someone moved from one town to another.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Move {
    pub person: String,
    pub from: String,
    pub to: String,
}

/// Moves the day's migrants (Commons `DailyTick.migrate`, without the walk): each town's migrant, in the towns' order,
/// goes to the happiest town in reach with a free bedroom and a better life ([`migrate::destination`]) and lives there
/// at once, in a bedroom of their own; the one they owned at home is free again. `migrants` pairs a town's index with
/// the person its day picked; `rail` lists pairs of town ids joined by a working rail line between two stations;
/// `standing` is how two towns stand toward each other. A migrant nowhere will have stays where they are.
pub fn migrate_all(
    towns: &mut [Town],
    migrants: &[(usize, String)],
    rail: &[(String, String)],
    standing: impl Fn(&str, &str) -> i32,
) -> Vec<Move> {
    let mut moves = Vec::new();
    for (from, person) in migrants {
        let Some(home) = towns.get(*from) else { continue };
        let Some(at) = home.people.iter().position(|p| &p.id == person) else { continue };
        let here = home.place();
        let places: Vec<Place> = towns.iter().map(Town::place).collect();
        let linked: Vec<&str> = rail
            .iter()
            .filter_map(|(a, b)| if *a == here.id { Some(b.as_str()) } else if *b == here.id { Some(a.as_str()) } else { None })
            .collect();
        let Some(to_id) = migrate::destination(&here, &places, &linked, |other| standing(&here.id, other)).map(|p| p.id.clone())
        else {
            continue;
        };
        let Some(to) = towns.iter().position(|t| t.id == to_id) else { continue };
        let mut mover = towns[*from].people.remove(at);
        if mover.owns_bedroom {
            towns[*from].free_bedrooms += 1;
        }
        mover.owns_bedroom = true;
        mover.housed = false; // the next room survey values the new home
        mover.home_value = 0.0;
        towns[to].free_bedrooms -= 1;
        towns[to].people.push(mover);
        moves.push(Move { person: person.clone(), from: here.id, to: to_id });
    }
    moves
}

#[cfg(test)]
#[path = "town_tests.rs"]
mod tests;
