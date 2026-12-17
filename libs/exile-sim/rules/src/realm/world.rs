//! What the realm layer reads but never owns: the land, the towns' ledgers, the ties between towns, sieges fought
//! on-screen since the last turn, shocks and player orders.

use super::ids::{HouseId, LandId, TownId, WarId};
use super::model::Sex;
use serde::{Deserialize, Serialize};
use std::sync::Arc;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum FeatureKind {
    /// A named river through the land.
    River,
    /// A shallow crossing of a river.
    Ford,
    /// Where two rivers meet.
    Confluence,
    /// The low way through a range.
    Pass,
    /// The land's named high point.
    Peak,
    /// Open shore.
    Coast,
    /// A sheltered landing.
    Harbour,
    /// An ore body; the feature's tag is its material.
    Ore,
    /// A cave mouth or hollow.
    Cave,
    /// Standing wet ground.
    Marsh,
    /// Low ground a river floods.
    Floodplain,
    /// A Starfall crater.
    Crater,
    /// Volcanic ground.
    Volcanic,
    /// Another generator's structure start; the tag is its structure id.
    Structure,
    /// Where a river too wide to ford is crossed into a neighbouring land; the tag is the river's name.
    Bridge,
    /// A named lake.
    Lake,
}

/// Something on a land that the history reads: what it is, its name, a tag for what it holds, and where it lies.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Feature {
    pub kind: FeatureKind,
    pub name: String,
    pub tag: String,
    pub x: i32,
    pub z: i32,
}

/// How two lands meet.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Crossing {
    Open,
    Ford,
    Bridge,
    Pass,
    Sea,
}

impl Crossing {
    /// Defence of a town reached only across this, permille.
    pub fn defence(self) -> i32 {
        match self {
            Self::Open => 1000,
            Self::Ford | Self::Bridge | Self::Sea => 1250,
            Self::Pass => 1500,
        }
    }
}

/// A neighbour and the way to it; `feature` is where the crossing is, in this land's features.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Link {
    pub to: LandId,
    pub crossing: Crossing,
    pub feature: Option<i32>,
}

/// A free site for founding; `feature` is what it sits on, in this land's features.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SiteSlot {
    pub index: i32,
    pub kind_tag: String,
    pub feature: Option<i32>,
}

/// A region as the realm layer sees it.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Land {
    pub id: LandId,
    pub region_key: String,
    pub name: String,
    pub ring: i32,
    pub kind_tag: String,
    /// How many people its land feeds.
    pub capacity: i32,
    pub links: Vec<Link>,
    pub free_sites: Vec<SiteSlot>,
    pub features: Vec<Feature>,
}

impl Land {
    pub fn neighbours(&self) -> impl Iterator<Item = LandId> + '_ {
        self.links.iter().map(|l| l.to)
    }

    pub fn link(&self, other: LandId) -> Option<&Link> {
        self.links.iter().find(|l| l.to == other)
    }

    pub fn has(&self, kind: FeatureKind) -> bool {
        self.features.iter().any(|f| f.kind == kind)
    }

    pub fn feature(&self, index: i32) -> &Feature {
        &self.features[index as usize]
    }

    fn check(&self) -> Result<(), String> {
        let n = self.features.len() as i32;
        let slots = self.free_sites.iter().filter_map(|s| s.feature);
        let links = self.links.iter().filter_map(|l| l.feature);
        match slots.chain(links).find(|i| *i < 0 || *i >= n) {
            Some(i) => Err(format!("land {}: feature index {i} outside {n}", self.id.v)),
            None => Ok(()),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum TownRank {
    Hamlet,
    Village,
    Town,
    City,
}

/// A settlement's ledger in aggregate. Fed and mood are permille; walls 0..3; `near_players` means a siege here is
/// fought on-screen.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TownView {
    pub id: TownId,
    pub land: LandId,
    pub rank: TownRank,
    pub population: i32,
    pub treasury_copper: i64,
    pub income_copper: i64,
    pub fed_permille: i32,
    pub mood_permille: i32,
    pub guards: i32,
    pub walls: i32,
    pub stock_days: i32,
    pub player: bool,
    pub near_players: bool,
}

/// Standing between two towns, -100..100, `a` before `b`.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TieView {
    pub a: TownId,
    pub b: TownId,
    pub standing: i32,
}

/// How an on-screen siege ended; it overrides the off-screen roll.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct SiegeOutcome {
    pub war: WarId,
    pub town: TownId,
    pub attacker_won: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ShockKind {
    Plague,
    Famine,
    Starfall,
    Flood,
}

/// Something that falls on the realms from outside this season. `severity` is permille: an extra death chance per
/// person, or the share of seats struck. No lands means everywhere.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Shock {
    pub kind: ShockKind,
    pub lands: Vec<LandId>,
    pub severity: i32,
}

impl Shock {
    pub fn covers(&self, land: LandId) -> bool {
        self.lands.is_empty() || self.lands.contains(&land)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum OrderKind {
    Grant,
    Refuse,
    /// The target is a person.
    Marry,
    /// The target is a holding.
    Declare,
    HoldPeace,
    /// Works a forged claim on a holding in reach; the target is a holding.
    Fabricate,
    /// A murder plot; the target is a person.
    Scheme,
    /// A theft; the target is an heirloom.
    Steal,
    /// An oath to a realm; the target is its top holding. A landless house's liege grants it the barony under its seat
    /// town (#2311).
    Swear,
    /// Takes the best match NPC houses offer this season; the target is one of the house's own people (#2313).
    Accept,
    /// An heir taken to be raised in the house; the target is a person: a child of a titled person of an NPC house who
    /// holds nothing (#2315).
    Abduct,
    /// Follows up a sign: the target is a plot on the house that has signed, brought to light (#2315).
    Expose,
    /// Asks a bordering realm for a trade pact; the target is its top holding (#1916).
    Treat,
}

/// A company as the game has it this season (docs/companies.md, docs/plans/ck3-layer.md): its key, the land its seat
/// town stands on, its members, the law its titles pass by and the heir it named (a member's character id). Someone in
/// no house is a company of one (`c:` and the character id). A company left out of a report that names any has
/// disbanded, and a seated character left out of every company has left the game: their seat retires (#2317).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct CompanyView {
    pub company: String,
    pub seat: Option<LandId>,
    pub members: Vec<Member>,
    #[serde(default)]
    pub law: CompanyLaw,
    #[serde(default)]
    pub heir: Option<String>,
}

/// How a players' house passes its titles (#2317). Leader: they follow the house's leader, passing whenever the lead
/// changes. Heir: they stay with whoever holds them until that character is gone (retired, dead or left the house),
/// then go to the named heir if a member, else the leader. Eldest: as Heir, but to the member longest in the records,
/// else the leader.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum CompanyLaw {
    #[default]
    Leader,
    Heir,
    Eldest,
}

/// One character. The leader holds the company's titles; with none reported, its first member does.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Member {
    pub character: String,
    pub sex: Sex,
    pub leader: bool,
}

/// A player house's choice, in place of the AI's. A player house with no order does nothing in those steps.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct PlayerOrder {
    pub house: HouseId,
    pub kind: OrderKind,
    pub target: i32,
}

/// What players did in an undertaking, as the realm reads it the next season (#1662, #3135); the twin of the Java
/// `PlayerDeed`. `Slain`: `subject` a person, who dies by the sword. `Returned`: `subject` an artifact, home to the
/// house `other`. `Kept`: `subject` an artifact, to the player house `other` or out of every hand (`NO_OTHER`).
/// `Laid`: `subject` an artifact, laid to rest in the land `other`. `Backed`: `subject` a house whose claim on the
/// holding `other` gains a degree. A deed whose subject is gone by the season it is read does nothing.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
pub struct PlayerDeed {
    pub kind: DeedKind,
    pub subject: i32,
    pub other: i32,
}

/// No other party to a deed.
pub const NO_OTHER: i32 = -1;

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum DeedKind {
    Slain,
    Returned,
    Kept,
    Laid,
    Backed,
}

/// A gift given since the last turn (#1918): coin, or goods at their worth in copper, from the house `from` to the
/// seat of the house `to`. The game has moved the coin already; the realm reads it the next season as goodwill.
#[derive(Debug, Clone, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
pub struct Gift {
    pub from: HouseId,
    pub to: HouseId,
    pub copper: i64,
}

/// Lists are sorted by id. The lands never change, so worlds share them.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct WorldView {
    pub lands: Arc<Vec<Land>>,
    pub towns: Vec<TownView>,
    pub ties: Vec<TieView>,
    pub fought: Vec<SiegeOutcome>,
    pub shocks: Vec<Shock>,
    pub orders: Vec<PlayerOrder>,
    /// Players' companies; left off the wire while empty, as the Java does.
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub companies: Vec<CompanyView>,
    /// Players' deeds since the last turn, by kind, subject and other; left off the wire while empty.
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub deeds: Vec<PlayerDeed>,
    /// Gifts between houses since the last turn, in order; left off the wire while empty.
    #[serde(default, skip_serializing_if = "Vec::is_empty")]
    pub gifts: Vec<Gift>,
}

impl WorldView {
    /// Next season's world: new towns and ties, the same companies, and nothing fought, fallen, ordered, done or given yet.
    pub fn with_towns(&self, towns: Vec<TownView>, ties: Vec<TieView>) -> WorldView {
        let companies = self.companies.clone();
        let (fought, shocks, orders, gifts) = (vec![], vec![], vec![], vec![]);
        WorldView { lands: self.lands.clone(), towns, ties, fought, shocks, orders, companies, deeds: vec![], gifts }
    }

    /// Refuses a world the rules cannot run on.
    pub fn check(&self) -> Result<(), String> {
        self.lands.iter().try_for_each(Land::check)
    }
}
