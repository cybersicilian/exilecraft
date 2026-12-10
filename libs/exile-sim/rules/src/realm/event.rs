//! Every change the world turn makes to the state is an event, so folding a season's events rebuilds its outcome.
//!
//! Money: [`Event::TitheMoved`], [`Event::SiegeSettled`] loot and [`Event::PeaceMade`] tribute name a copper amount that
//! is a ceiling. The core prices each from what the paying town has left this season, so a season's draws never sum
//! past the treasury it was given. The game moves `min(amount, balance)` and credits only what it debited.

use super::ids::*;
use super::model::*;
use serde::{Deserialize, Serialize};

/// A pointer at the event that caused something.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Cause {
    pub event_id: i64,
    pub turn: i32,
}

impl Cause {
    /// For facts laid down at genesis, before any event.
    pub const GENESIS: Cause = Cause { event_id: -1, turn: 0 };
}

/// What every event carries: its id, its turn, the events that caused it, where it happened, the figures in it (ids of
/// people, houses, holdings) and its salience (how loudly it is told). `feature` is the feature of the land it happened
/// at, `site` the site.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Head {
    pub id: i64,
    pub turn: i32,
    pub causes: Vec<Cause>,
    #[serde(rename = "where")]
    pub at: LandId,
    pub figures: Vec<i64>,
    pub salience: i32,
    pub feature: Option<i32>,
    pub site: Option<SiteId>,
}

impl Head {
    /// This event as a cause of later ones.
    pub fn cause(&self) -> Cause {
        Cause { event_id: self.id, turn: self.turn }
    }

    /// This head, placed at a site and the feature it lies at.
    pub fn at_site(mut self, s: &Site) -> Head {
        self.feature = s.feature;
        self.site = Some(s.id);
        self
    }

    /// This head, placed at a site not yet in the ledger (one this event makes).
    pub fn at_new(mut self, feature: Option<i32>, site: SiteId) -> Head {
        self.feature = feature;
        self.site = Some(site);
        self
    }

    /// This head, placed where another event happened.
    pub fn like(mut self, o: &Head) -> Head {
        self.feature = o.feature;
        self.site = o.site;
        self
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Death {
    Age,
    Plague,
    Starfall,
    War,
    Flood,
    Beast,
    Murder,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Outcome {
    Held,
    Sacked,
    Taken,
    Razed,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Side {
    Attacker,
    Defender,
    None,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Term {
    Cede,
    Tribute,
    Marriage,
    Artifact,
    White,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Why {
    Ceded,
    LiegeTook,
    Escheat,
    Elected,
    /// A liege granted it to a sworn players' house (#2311).
    Granted,
}

/// What an heirloom was commissioned to mark.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Occasion {
    Coronation,
    Victory,
    Wedding,
    Founding,
}

/// How an heirloom left its house.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Loss {
    Surrendered,
    Plundered,
    Extinction,
    Mishap,
    Stolen,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct HoldingDrift {
    pub id: HoldingId,
    pub opinion: i32,
    pub low_seasons: i32,
    pub outgrow_seasons: i32,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct HeatDrift {
    pub id: GrudgeId,
    pub heat: i32,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "@type", rename_all_fields = "camelCase")]
pub enum Event {
    /// Up to `copper` moves from `from_town` to `to_town`.
    TitheMoved { from: HoldingId, to: HoldingId, from_town: TownId, to_town: TownId, copper: i64 },
    PersonBorn { person: Person },
    PersonDied { person: PersonId, death: Death },
    Married { a: PersonId, b: PersonId },
    HeirSucceeded {
        holding: HoldingId,
        from: Option<PersonId>,
        from_house: HouseId,
        heir: PersonId,
        heir_house: HouseId,
        legitimacy: i32,
        via_marriage: bool,
        house_head: bool,
    },
    TitleSplit { holding: HoldingId, heir: PersonId, liege: HoldingId, opinion: i32, rate: i32 },
    Contested { holding: HoldingId, claimant: HouseId, heir: PersonId },
    ClaimGained { claim: Claim },
    ClaimLapsed { house: HouseId, on: HoldingId, kind: ClaimKind },
    GrudgeSworn { grudge: Grudge },
    GrudgeSettled { grudge: GrudgeId },
    GrudgeFaded { grudge: GrudgeId },
    FactionFormed { liege: HoldingId, members: Vec<HoldingId>, tag: GrudgeTag, power: i32 },
    DemandGranted { liege: HoldingId, members: Vec<HoldingId> },
    DemandRefused { liege: HoldingId, members: Vec<HoldingId> },
    Revolted { rebel: HoldingId, old_liege: HoldingId, new_liege: Option<HoldingId>, rate: i32 },
    SworeFealty { vassal: HoldingId, liege: HoldingId, opinion: i32, rate: i32 },
    PactMade { pact: Pact },
    PactBroken { breaker: HouseId, other: HouseId, kind: PactKind },
    WarDeclared { war: War },
    SiegeRaised { siege: PendingSiege },
    /// `score` is the war's score after this siege; up to `loot_copper` moves from the town to `loot_to`.
    SiegeSettled {
        war: WarId,
        town: TownId,
        outcome: Outcome,
        loot_copper: i64,
        loot_to: Option<TownId>,
        dead: i32,
        score: i32,
        victor: Option<PersonId>,
    },
    /// Up to `tribute_copper` moves from `tribute_from` to `tribute_to`.
    PeaceMade {
        war: WarId,
        casus: Casus,
        winner: Side,
        terms: Vec<Term>,
        tribute_copper: i64,
        tribute_from: Option<TownId>,
        tribute_to: Option<TownId>,
        truce_until: i32,
    },
    Witnessed { war: WarId, witness: HouseId },
    HoldingChangedHands {
        holding: HoldingId,
        holder: Option<PersonId>,
        liege: Option<HoldingId>,
        opinion: i32,
        rate: i32,
        legitimacy: i32,
        why: Why,
    },
    /// Creates a title (no `from`) or takes it from its holder; `rehomed` holdings swear to it.
    Usurped { title: Holding, from: Option<PersonId>, rehomed: Vec<HoldingId> },
    Elevated { holding: HoldingId, created: Option<Holding> },
    Dissolved { holding: HoldingId },
    HamletFounded { land: LandId, site: i32, barony: Holding },
    /// An heirloom commissioned for an occasion.
    ArtifactMade { artifact: Artifact, occasion: Occasion },
    ArtifactMoved { artifact: ArtifactId, to: Option<HouseId>, lost_at: Option<LandId>, how: Loss },
    EpithetEarned { person: PersonId, epithet: String },
    HouseEnded { house: HouseId },
    /// A reeve's family takes a masterless seat.
    HouseRaised { house: House, founder: Person },
    /// Quiet when the event that caused it is told, told when the site is the deed itself.
    SiteMade { site: Site },
    SiteFell { site: SiteId, how: How },
    /// A people gives a site its own name.
    SiteRenamed { site: SiteId, name: SiteName },
    /// A beast wakes at its lair (the head names it; the lair is made by this event).
    BeastWoke { beast: Beast },
    /// `dead` of the town's people, the town razed when it was a hamlet left too few to stand, the house that held it
    /// wronged, and its people name the beast when it had no name.
    BeastRaided {
        beast: BeastId,
        town: TownId,
        wronged: Option<HouseId>,
        dead: i32,
        razed: bool,
        named: Option<CultureId>,
    },
    BeastSlain { beast: BeastId, hero: PersonId },
    /// Secret: never told; the director and the play side read it.
    PlotHatched { plot: Plot },
    /// The sign that comes before a strike on a player's house, a season ahead at least.
    PlotSigned { plot: PlotId, sign: Sign },
    /// A plot strikes. On a figure the murder or theft follows, citing it; on a player's house the play side stages it.
    PlotStruck { plot: PlotId },
    /// A plot comes to light: it is over and the wronged house swears a grudge.
    PlotFound { plot: PlotId, how: Exposure },
    /// A plot no one will carry on.
    PlotAbandoned { plot: PlotId },
    /// Opinion, heat and lineage drift: state, not news.
    Drifted { holdings: Vec<HoldingDrift>, heats: Vec<HeatDrift>, folded: Vec<PersonId> },
    /// A players' company (or a character alone) gets its house in the records.
    CompanyRaised { house: House, company: String },
    /// A player's character takes their place in the records, as a person of their company's house.
    PlayerSeated { seat: Seat, person: Person },
    /// A seated character moves to another company's house.
    HouseJoined { person: PersonId, from: HouseId, to: HouseId },
    /// A players' house makes a free barony of the wild land its seat town stands on.
    Chartered { barony: Holding },
    /// A character left the game: the seat retires and the person leaves the records as the dead do, with no death
    /// to tell (#2317). Their titles pass by their house's law in the same season, else by their people's law the next.
    SeatRetired { seat: Seat },
}

/// An event and its head.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct RealmEvent {
    #[serde(flatten)]
    pub what: Event,
    pub head: Head,
}

impl RealmEvent {
    pub fn cause(&self) -> Cause {
        self.head.cause()
    }

    /// The id of a figure in the event.
    pub fn figure(&self, i: usize) -> i32 {
        self.head.figures[i] as i32
    }
}
