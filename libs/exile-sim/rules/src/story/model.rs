//! What a questline is made of (docs/exile-ai.md § What a questline is): pure records that name only ledger facts,
//! in the Java's `Tree` wire form. Enum order is the Java's ordinal order: dice and sorts read it.

use super::refs::Ref;
use crate::realm::ids::PersonId;
use crate::realm::people::TraitTag;
use serde::{Deserialize, Serialize};

macro_rules! names {
    ($(#[$doc:meta])* $name:ident { $($(#[$vdoc:meta])* $v:ident),* $(,)? }) => {
        $(#[$doc])*
        #[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
        #[serde(rename_all = "SCREAMING_SNAKE_CASE")]
        pub enum $name { $($(#[$vdoc])* $v),* }

        impl $name {
            pub const ALL: &'static [$name] = &[$($name::$v),*];

            /// The Java ordinal.
            pub fn ordinal(self) -> i32 {
                self as i32
            }
        }
    };
}

names!(
    /// The parts a questline casts from the ledger, Skyrim's quest aliases in our terms.
    Role { Patron, Target, Rival, Claimant, Holder, Heir, Witness, Fallen, Figure, Liege, Attacker, Defender, Prize,
        Goal, War, Place, Home, Town, Site, Beast }
);

names!(
    /// What kind of questline it is. An order line wraps another, a house's crisis.
    Archetype { Recovery, Vengeance, Investigation, Succession, Unrest, WarLine, Inheritance, FigureArc, Board,
        Bargain, OrderLine, Bounty }
);

names!(
    /// The shapes a questline's story can take; a shape decides the reversal.
    ArcShape { Restoration, Betrayal, Succession, Vengeance, Redemption, Curse, ExileAndReturn, Inheritance,
        Investigation }
);

names!(
    /// How a questline feels when told: the template, scene and hand, never what there is to do.
    Mood { Grim, Wry, Tender, Eerie, Grand, Bitter, Hopeful, Farce }
);

names!(
    /// The human question a questline puts. It opens roads ([`super::arcs`]) and picks the moods that tell it.
    Tenor { Duty, Ambition, Greed, Grief, Revenge, Mercy, Debt, Truth, Belonging, Faith }
);

impl Tenor {
    /// The moods that can tell it before the facts have their say, in mood order.
    pub fn moods(self) -> Vec<Mood> {
        use Mood::*;
        let m: [Mood; 4] = match self {
            Tenor::Duty => [Grand, Grim, Hopeful, Wry],
            Tenor::Ambition => [Grand, Wry, Bitter, Farce],
            Tenor::Greed => [Wry, Farce, Bitter, Eerie],
            Tenor::Grief => [Tender, Bitter, Eerie, Grim],
            Tenor::Revenge => [Grim, Bitter, Eerie, Grand],
            Tenor::Mercy => [Tender, Hopeful, Bitter, Wry],
            Tenor::Debt => [Wry, Bitter, Tender, Farce],
            Tenor::Truth => [Eerie, Grim, Wry, Hopeful],
            Tenor::Belonging => [Hopeful, Tender, Wry, Grand],
            Tenor::Faith => [Eerie, Hopeful, Grand, Grim],
        };
        let mut v = m.to_vec();
        v.sort();
        v
    }

    /// The tenor a trait leans to.
    pub fn of(t: TraitTag) -> Tenor {
        match t {
            TraitTag::Greedy => Tenor::Greed,
            TraitTag::Generous => Tenor::Mercy,
            TraitTag::Ambitious | TraitTag::Crafty => Tenor::Ambition,
            TraitTag::Content => Tenor::Belonging,
            TraitTag::Proud => Tenor::Duty,
            TraitTag::Humble => Tenor::Debt,
            TraitTag::Just => Tenor::Truth,
            TraitTag::Cruel => Tenor::Revenge,
            TraitTag::Pious => Tenor::Faith,
        }
    }
}

names!(
    /// The beats every arc runs through.
    Beat { Service, Setup, Complication, Reversal, Choice, Consequence, Order }
);

names!(
    /// How a thing is done: by arms, by word, unseen, or by going and looking.
    Approach { Force, Word, Stealth, Seek }
);

names!(
    /// What an objective's target must be.
    Aim { Land, Living, Artifact, Town, ArtifactOrProof }
);

names!(
    /// What an objective asks a player to do: only verbs the pack has.
    Verb { Reach, Talk, Recover, Deliver, Defend, Escort, Slay, Find, Read, Take }
);

impl Verb {
    pub fn approach(self) -> Approach {
        match self {
            Verb::Reach | Verb::Recover | Verb::Find | Verb::Read => Approach::Seek,
            Verb::Talk | Verb::Deliver => Approach::Word,
            Verb::Defend | Verb::Escort | Verb::Slay => Approach::Force,
            Verb::Take => Approach::Stealth,
        }
    }

    pub fn target(self) -> Aim {
        match self {
            Verb::Reach | Verb::Read => Aim::Land,
            Verb::Talk | Verb::Deliver | Verb::Slay | Verb::Find => Aim::Living,
            Verb::Recover => Aim::Artifact,
            Verb::Defend | Verb::Escort => Aim::Town,
            Verb::Take => Aim::ArtifactOrProof,
        }
    }
}

names!(
    /// What a delivery or escort moves.
    Carry { None, Heirloom, Person, Petition, EnvoyOffer, Weregild, Relief, Levy, Proof, Warning }
);

names!(
    /// What started a questline. The world kinds come from the history; the player kinds from play.
    HookKind { KinSlain, TownSacked, TownInNeed, PactBroken, HeirDisputed, HardLiege, Claim, Usurped, War,
        HeirloomLost, HeirloomTaken, ParentSlain, PlotAfoot, MurderUnsolved, PlotFound, HouseEnded, HouseRaised,
        Epithet, Offer, TownRuined, BeastRaided, CrimeReported, ArtifactPickedUp, SiteEntered, RumourHeard, CourtDay }
);

names!(
    /// What players did, as the next world turn reads it.
    DeedKind { ArtifactReturned, ArtifactKept, ArtifactRansomed, ArtifactLaid, FigureSlain, FigureAtoned,
        GrudgeSettled, WeregildPaid, TownRelieved, TitheRemitted, PetitionCarried, UnrestPutDown, BetrayerExposed,
        ProofBuried, ClaimPressed, ClaimBacked, ClaimRenounced, ClaimProven, SideTaken, PeaceCarried, PactOffered,
        BargainKept, BargainRefused, BeastSlain, OathBroken }
);

names!(
    /// An R8 title: of a house, or Reeve of a town.
    Rank { Friend, Warden, Champion, Envoy, Reeve }
);

names!(
    /// A tie between a player's character and a figure.
    BondKind { Friend, Rival, Couple, Mentor, Apprentice, Sworn, Nemesis }
);

impl BondKind {
    /// Whether the figure wishes the player well.
    pub fn warm(self) -> bool {
        self != BondKind::Rival && self != BondKind::Nemesis
    }
}

/// What started a questline: the ledger event its fact cites (-1 for genesis) and its turn.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Hook {
    pub kind: HookKind,
    pub event: i64,
    pub turn: i32,
}

/// One role filled from the ledger.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Cast {
    pub role: Role,
    #[serde(rename = "ref")]
    pub reference: Ref,
}

/// One thing to do, as a condition the server can test.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Objective {
    pub verb: Verb,
    pub target: Ref,
    pub at: Option<Ref>,
    pub with: Option<Ref>,
    pub carry: Carry,
}

impl Objective {
    pub fn of(verb: Verb, target: Ref, at: Option<Ref>) -> Objective {
        Objective { verb, target, at, with: None, carry: Carry::None }
    }

    pub fn carrying(mut self, c: Carry) -> Objective {
        self.carry = c;
        self
    }

    pub fn carrying_with(mut self, c: Carry, what: Ref) -> Objective {
        self.carry = c;
        self.with = Some(what);
        self
    }
}

/// What players did, about `subject`, with `object` the other party where there is one.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Deed {
    pub kind: DeedKind,
    pub subject: Ref,
    pub object: Option<Ref>,
}

/// What an undertaking or ending gives, only from the pack's list: never XP or emeralds.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(tag = "@type")]
pub enum Reward {
    /// Standing with a house (a house ref), gained or lost.
    Standing { with: Ref, gained: bool },
    /// A title of a house, or Reeve of a town.
    Title { rank: Rank, of: Ref },
    /// The heirloom itself (an artifact ref), to keep.
    Heirloom { artifact: Ref },
    /// Coin paid out of a town's treasury (a town ref).
    Coin {
        #[serde(rename = "paidBy")]
        paid_by: Ref,
    },
    /// A plot granted in a land (a land ref).
    Place { land: Ref },
}

impl Reward {
    /// The ledger ref it names.
    pub fn reference(&self) -> &Ref {
        match self {
            Reward::Standing { with, .. } => with,
            Reward::Title { of, .. } => of,
            Reward::Heirloom { artifact } => artifact,
            Reward::Coin { paid_by } => paid_by,
            Reward::Place { land } => land,
        }
    }
}

/// A set of objectives met together.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Stage {
    pub objectives: Vec<Objective>,
}

/// One step of a questline: its beat, text key and stages in order. `choice` is a choice made inside a storyline,
/// before its last (an order line's authored beat, its crisis's endings when beats follow it, #2111): two or more
/// endings by different verbs, one taken once the stages are done. Empty for a plain step, as every step the director
/// plans is: the authored lines (the Java's `Orders.line`) are not ported.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Undertaking {
    pub beat: Beat,
    pub key: String,
    pub stages: Vec<Stage>,
    pub rewards: Vec<Reward>,
    #[serde(default)]
    pub choice: Vec<Ending>,
}

impl Undertaking {
    /// One stage per objective, in order.
    pub fn of(beat: Beat, key: String, steps: Vec<Objective>, rewards: Vec<Reward>) -> Undertaking {
        let stages = steps.into_iter().map(|o| Stage { objectives: vec![o] }).collect();
        Undertaking { beat, key, stages, rewards, choice: vec![] }
    }
}

/// One way a questline can end; `verb` is its last objective's.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Ending {
    pub key: String,
    pub verb: Verb,
    pub objectives: Vec<Objective>,
    pub deeds: Vec<Deed>,
    pub rewards: Vec<Reward>,
}

/// How a questline is told: its tenor, the mood it opens in and the mood it closes in.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Telling {
    pub tenor: Tenor,
    pub mood: Mood,
    pub close: Mood,
}

impl Telling {
    pub fn of(tenor: Tenor, mood: Mood) -> Telling {
        Telling { tenor, mood, close: mood }
    }
}

/// The acts a questline belongs to, from the rings its places lie in.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct ActBand {
    pub low: i32,
    pub high: i32,
}

/// A questline as the director plans it. `wraps` is the crisis an order line climbs to; `key` the template key.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Questline {
    pub id: String,
    pub archetype: Archetype,
    pub wraps: Option<Archetype>,
    pub shape: ArcShape,
    pub hook: Hook,
    pub band: ActBand,
    pub cast: Vec<Cast>,
    pub undertakings: Vec<Undertaking>,
    pub endings: Vec<Ending>,
    pub telling: Telling,
    pub key: String,
}

impl Questline {
    /// The same questline told another way.
    pub fn told(&self, t: Telling) -> Questline {
        Questline { telling: t, ..self.clone() }
    }

    /// Told over several questlines' length, moving from one mood to another: an order line or a figure's arc.
    pub fn storyline(&self) -> bool {
        matches!(self.archetype, Archetype::OrderLine | Archetype::FigureArc)
    }

    pub fn role(&self, r: Role) -> Option<&Ref> {
        role(&self.cast, r)
    }

    /// Every ending, the steps' choices first in order, then the questline's own.
    pub fn all_endings(&self) -> impl Iterator<Item = &Ending> {
        self.undertakings.iter().flat_map(|u| u.choice.iter()).chain(self.endings.iter())
    }

    /// Every objective, the undertakings' then the endings' (the steps' choices first).
    pub fn objectives(&self) -> impl Iterator<Item = &Objective> {
        let steps = self.undertakings.iter().flat_map(|u| u.stages.iter()).flat_map(|s| s.objectives.iter());
        steps.chain(self.all_endings().flat_map(|e| e.objectives.iter()))
    }

    /// Every ledger reference the questline makes, its steps' choices too, sorted.
    pub fn refs(&self) -> Vec<Ref> {
        let mut all = std::collections::BTreeSet::new();
        all.extend(self.cast.iter().map(|c| c.reference));
        let objective = |all: &mut std::collections::BTreeSet<Ref>, o: &Objective| {
            all.insert(o.target);
            all.extend(o.at);
            all.extend(o.with);
        };
        for u in &self.undertakings {
            u.stages.iter().flat_map(|s| &s.objectives).for_each(|o| objective(&mut all, o));
            all.extend(u.rewards.iter().map(|r| *r.reference()));
        }
        for e in self.all_endings() {
            e.objectives.iter().for_each(|o| objective(&mut all, o));
            for d in &e.deeds {
                all.insert(d.subject);
                all.extend(d.object);
            }
            all.extend(e.rewards.iter().map(|r| *r.reference()));
        }
        all.into_iter().collect()
    }
}

/// The first ref cast in a role.
pub fn role(cast: &[Cast], r: Role) -> Option<&Ref> {
    cast.iter().find(|c| c.role == r).map(|c| &c.reference)
}

/// A questline the ledger offers before the director chooses. `subject` names the fact it is about, so two hooks on
/// one fact become one questline; `weight` is how strongly the history asks for it.
#[derive(Debug, Clone, PartialEq, Eq, Hash)]
pub struct Lead {
    pub hook: Hook,
    pub archetype: Archetype,
    pub subject: String,
    pub cast: Vec<Cast>,
    pub shapes: Vec<ArcShape>,
    pub weight: i32,
}

impl Lead {
    pub fn role(&self, r: Role) -> Option<&Ref> {
        role(&self.cast, r)
    }

    pub fn has(&self, r: Role) -> bool {
        self.role(r).is_some()
    }
}

/// A tie between a player's character and a figure, keyed by the character's id.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Bond {
    pub player: String,
    pub other: PersonId,
    pub kind: BondKind,
    pub questline: String,
    pub ending: String,
    pub turn: i32,
}
