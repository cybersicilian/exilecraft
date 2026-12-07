//! A questline being built from a lead (the Java's `story.Plot`): objectives, deeds and rewards made from its cast,
//! so every one names a ledger fact. [`super::arcs`] fills the setup, complication and endings; the shape the reversal.

use super::model::*;
use super::refs::Ref;
use super::world::StoryWorld;

pub(super) struct Build<'l, 'w, 'a> {
    pub lead: &'l Lead,
    pub w: &'w StoryWorld<'a>,
    pub tenor: Tenor,
    pub base: String,
    pub setup: Vec<Objective>,
    pub complication: Vec<Objective>,
    pub reversal: Vec<Objective>,
    pub endings: Vec<Ending>,
}

/// The lower-case form of an enum's Java name, as text keys spell it.
pub(super) fn key_name<T: serde::Serialize>(x: T) -> String {
    serde_json::to_value(x).ok().and_then(|v| v.as_str().map(str::to_lowercase)).expect("an enum name")
}

impl<'l, 'w, 'a> Build<'l, 'w, 'a> {
    pub fn new(lead: &'l Lead, tenor: Tenor, w: &'w StoryWorld<'a>) -> Self {
        let base = format!("story.{}", key_name(lead.archetype));
        Build { lead, w, tenor, base, setup: vec![], complication: vec![], reversal: vec![], endings: vec![] }
    }

    /// True when the tenor is one of these: a road only they open.
    pub fn asks(&self, any: &[Tenor]) -> bool {
        any.contains(&self.tenor)
    }

    pub fn r(&self, role: Role) -> Ref {
        *self.lead.role(role).unwrap_or_else(|| panic!("{} casts no {role:?}", self.lead.subject))
    }

    pub fn has(&self, role: Role) -> bool {
        self.lead.has(role)
    }

    pub fn at(&self, x: &Ref) -> Option<Ref> {
        self.w.at(x)
    }

    /// The house of a person role, or the role itself if it names a house.
    pub fn house(&self, role: Role) -> Ref {
        match self.r(role) {
            Ref::PersonRef { id } => Ref::house(self.w.house_of(id).expect("a person of a house")),
            h @ Ref::HouseRef { .. } => h,
            x => panic!("{role:?} is not a person or house in {}: {x}", self.lead.subject),
        }
    }

    fn on(&self, v: Verb, role: Role) -> Objective {
        let x = self.r(role);
        Objective::of(v, x, self.at(&x))
    }

    pub fn talk(&self, who: Role) -> Objective {
        self.on(Verb::Talk, who)
    }
    pub fn find(&self, who: Role) -> Objective {
        self.on(Verb::Find, who)
    }
    pub fn slay(&self, who: Role) -> Objective {
        self.on(Verb::Slay, who)
    }
    pub fn reach(&self, place: Role) -> Objective {
        self.on(Verb::Reach, place)
    }
    pub fn read(&self, place: Role) -> Objective {
        self.on(Verb::Read, place)
    }
    pub fn recover(&self, prize: Role) -> Objective {
        self.on(Verb::Recover, prize)
    }
    pub fn defend(&self, town: Role) -> Objective {
        self.on(Verb::Defend, town)
    }
    pub fn take(&self, prize: Role) -> Objective {
        self.on(Verb::Take, prize)
    }
    /// Lift a proof from where it is kept.
    pub fn take_proof(&self, place: Role) -> Objective {
        self.on(Verb::Take, place).carrying(Carry::Proof)
    }
    pub fn deliver(&self, to: Role, c: Carry) -> Objective {
        self.on(Verb::Deliver, to).carrying(c)
    }
    pub fn deliver_what(&self, to: Role, c: Carry, what: Role) -> Objective {
        self.on(Verb::Deliver, to).carrying_with(c, self.r(what))
    }
    pub fn escort(&self, town: Role, c: Carry) -> Objective {
        self.on(Verb::Escort, town).carrying(c)
    }
    pub fn escort_who(&self, town: Role, who: Role) -> Objective {
        self.on(Verb::Escort, town).carrying_with(Carry::Person, self.r(who))
    }

    pub fn gain(&self, who: Role) -> Reward {
        Reward::Standing { with: self.house(who), gained: true }
    }
    pub fn loss(&self, who: Role) -> Reward {
        Reward::Standing { with: self.house(who), gained: false }
    }
    /// A title of a house, or Reeve of a town.
    pub fn title(&self, rank: Rank, of: Role) -> Reward {
        let x = self.r(of);
        let of = if matches!(x, Ref::TownRef { .. }) { x } else { self.house(of) };
        Reward::Title { rank, of }
    }
    pub fn heirloom(&self, prize: Role) -> Reward {
        Reward::Heirloom { artifact: self.r(prize) }
    }
    pub fn place(&self, land: Role) -> Reward {
        Reward::Place { land: self.r(land) }
    }
    /// Coin from the treasury of a town role, if the lead cast one.
    pub fn coin(&self, town: Role) -> Option<Reward> {
        self.lead.role(town).filter(|t| matches!(t, Ref::TownRef { .. })).map(|t| Reward::Coin { paid_by: *t })
    }
    /// Coin from the treasury of a person role's seat town.
    pub fn coin_of(&self, who: Role) -> Option<Reward> {
        let Ref::HouseRef { id } = self.house(who) else { unreachable!("a house") };
        self.w.seat_town(id).map(|t| Reward::Coin { paid_by: Ref::town(t.id) })
    }

    pub fn end(&mut self, name: &str, objectives: Vec<Objective>, deeds: Vec<Deed>, rewards: Vec<Reward>) {
        let verb = objectives.last().expect("an ending does something").verb;
        self.endings.push(Ending { key: format!("{}.end.{name}", self.base), verb, objectives, deeds, rewards });
    }
}

pub(super) fn deed(kind: DeedKind, subject: Ref) -> Deed {
    Deed { kind, subject, object: None }
}

pub(super) fn deed2(kind: DeedKind, subject: Ref, object: Ref) -> Deed {
    Deed { kind, subject, object: Some(object) }
}

/// The rewards, then the extra one if there is one.
pub(super) fn pay(extra: Option<Reward>, rs: Vec<Reward>) -> Vec<Reward> {
    let mut l = rs;
    l.extend(extra);
    l
}
