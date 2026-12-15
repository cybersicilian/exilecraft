//! Exile AI's director (docs/exile-ai.md): pure, seeded code that turns a history into questlines. It finds every
//! lead the ledger offers, weighs them (the history's weight plus a [`Choices`] nudge), and takes the strongest while
//! spreading them over houses and capping each archetype. Each is told the way least like what came before
//! ([`super::variety`]); a lead that could only repeat something waits until nothing else is left. Then the most
//! powerful houses' crises become their order lines, none leading with the tenor the world's saga leads with. A lead with no telling that passes is rejected with its reasons.

use super::build::key_name;
use super::checks;
use super::hooks;
use super::model::*;
use super::refs::Ref;
use super::saga::Saga;
use super::tellings;
use super::variety::{Memory, Variety, moved};
use super::world::StoryWorld;
use crate::dice;
use crate::realm::ids::{CultureId, HouseId, PersonId};
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};

/// The director's tuning.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Config {
    /// Questlines a world plans at once.
    pub max_questlines: usize,
    /// Questlines one house is patron of before any house has more (a spread, not a limit).
    pub per_house: i32,
    /// Questlines of one archetype, so a world's are varied.
    pub per_archetype: i32,
    /// Houses whose crisis becomes an order line, most powerful first.
    pub order_lines: i32,
    /// Years a sack stays a board job; older ones are history, not need.
    pub memory_years: i32,
    /// Peoples who deal with players and offer bargains.
    pub bargainers: BTreeSet<CultureId>,
    /// The first act of each ring, Wake out.
    pub ring_acts: Vec<i32>,
    /// What a player's tie in the cast adds to a lead's weight: in full for a friend who asks or a fallen friend, a
    /// rival to act against; a third of it anywhere else.
    pub tie_weight: i32,
    /// V5 (#1732): the world's saga is a storyline too, so no order line leads with its tenor. On in play
    /// ([`Config::in_play`]); off in the defaults, which the golden plans were printed with.
    #[serde(default)]
    pub saga_leads: bool,
}

impl Default for Config {
    fn default() -> Self {
        Config {
            max_questlines: 24,
            per_house: 2,
            per_archetype: 4,
            order_lines: 3,
            memory_years: 30,
            bargainers: [CultureId::new("hollowed"), CultureId::new("gleaning")].into(),
            ring_acts: vec![0, 1, 3, 5, 7],
            tie_weight: 30,
            saga_leads: false,
        }
    }
}

impl Config {
    /// The tuning the game plans with: the defaults, with the saga's tenor kept from the order lines.
    pub fn in_play() -> Config {
        Config { saga_leads: true, ..Config::default() }
    }

    /// The acts a ring spans: from its first act to the act before the next ring's.
    pub fn band(&self, ring: i32) -> ActBand {
        let n = self.ring_acts.len() as i32;
        let r = ring.clamp(0, n - 1) as usize;
        let low = self.ring_acts[r];
        let high = if r + 1 < self.ring_acts.len() { self.ring_acts[r + 1] - 1 } else { low + 1 };
        ActBand { low, high: high.max(low) }
    }
}

/// A plan: its questlines, the leads turned down with their reasons, and the questlines that tell something again
/// because nothing else was left.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct Plan {
    pub questlines: Vec<Questline>,
    pub rejected: Vec<String>,
    pub repeats: Vec<String>,
}

/// The director's judgment calls: how well a lead would play, which arc shape its facts fit best, and how well a
/// telling suits it. [`Seeded`] is the pure default; an AI's scores slot in behind the same contract (#1656).
pub trait Choices {
    /// 0..1: how well the lead would play, beyond what its facts weigh.
    fn score(&self, lead: &Lead) -> f64;
    /// One of the lead's shapes.
    fn shape(&self, lead: &Lead) -> ArcShape;
    /// 0..1: how well a telling of this shape suits the lead.
    fn suits(&self, lead: &Lead, shape: ArcShape, telling: &Telling) -> f64;
}

/// The seeded choices: pure and repeatable, the Java's `Choices.seeded`.
pub struct Seeded(pub i64);

impl Choices for Seeded {
    fn score(&self, l: &Lead) -> f64 {
        dice::roll(self.0, 0, 9001, i64::from(dice::java_hash(&l.subject)), l.archetype.ordinal())
    }

    fn shape(&self, l: &Lead) -> ArcShape {
        let n = l.shapes.len() as i32;
        l.shapes[dice::pick(self.0, 0, 9002, i64::from(dice::java_hash(&l.subject)), l.archetype.ordinal(), n) as usize]
    }

    fn suits(&self, l: &Lead, shape: ArcShape, t: &Telling) -> f64 {
        let told = shape.ordinal() * 1000 + t.tenor.ordinal() * 20 + t.mood.ordinal();
        dice::roll(self.0, told, 9003, i64::from(dice::java_hash(&l.subject)), l.archetype.ordinal())
    }
}

pub fn plan(w: &StoryWorld, cfg: &Config, choices: &dyn Choices) -> Plan {
    plan_for(w, cfg, choices, &[], &Memory::default())
}

/// The patron's house: who the questline is for.
fn patron_house(cast: &[Cast], w: &StoryWorld) -> HouseId {
    let p = role(cast, Role::Patron).and_then(Ref::as_person).expect("a patron");
    w.house_of(p).expect("a patron of a house")
}

/// Plans for one player: stories happen to people they know. A lead whose cast holds one of their ties weighs more,
/// and where the ledger leaves the witness open, a figure they know is cast. What they and the world have been told
/// already (`memory`) is not told again while anything else is left.
pub fn plan_for(w: &StoryWorld, cfg: &Config, choices: &dyn Choices, ties: &[Bond], memory: &Memory) -> Plan {
    let found = hooks::find(w, cfg);
    // V5 (#1732): the world's saga is a storyline too, and no order line leads with its tenor.
    let saga = if cfg.saga_leads { Saga::among(&found, w, cfg).and_then(|s| s.tenor(w)) } else { None };
    let mut ranked: Vec<(Lead, f64)> = found
        .into_iter()
        .map(|found| {
            let l = known_witness(found, ties, w);
            let weight = f64::from(l.weight) + 20.0 * choices.score(&l) + f64::from(tied(&l, ties, cfg.tie_weight));
            (l, weight)
        })
        .collect();
    ranked.sort_by(|a, b| {
        b.1.total_cmp(&a.1).then_with(|| a.0.subject.cmp(&b.0.subject)).then(a.0.archetype.cmp(&b.0.archetype))
    });
    let mut subjects: BTreeSet<&str> = BTreeSet::new();
    let mut per_house: BTreeMap<HouseId, i32> = BTreeMap::new();
    let mut per_archetype: BTreeMap<Archetype, i32> = BTreeMap::new();
    let (mut out, mut rejected, mut repeats) = (vec![], vec![], vec![]);
    // The tellings of each ranked lead, once asked; and which ranked lead each planned questline came from.
    let mut told: Vec<Option<Vec<Questline>>> = vec![None; ranked.len()];
    let mut leads: Vec<usize> = vec![];
    let mut variety = Variety::new(memory, w);
    if let Some(t) = saga {
        variety.leads(t);
    }
    let mut again = false;
    let mut cap = cfg.per_house;
    // Spread over houses first; a world with few houses then fills its quota a house's share at a time. Only when
    // nothing new is left are leads that would repeat something taken.
    while out.len() < cfg.max_questlines {
        let before = out.len();
        for (i, (l, _)) in ranked.iter().enumerate() {
            if out.len() >= cfg.max_questlines {
                break;
            }
            let h = patron_house(&l.cast, w);
            if subjects.contains(l.subject.as_str())
                || per_house.get(&h).copied().unwrap_or(0) >= cap
                || per_archetype.get(&l.archetype).copied().unwrap_or(0) >= cfg.per_archetype
            {
                continue;
            }
            let options = told[i].get_or_insert_with(|| tellings::of(l, w, cfg, &mut rejected));
            if options.is_empty() {
                subjects.insert(&l.subject);
                continue;
            }
            let pick = variety.pick(l, options, choices);
            if pick.repeat && !again {
                continue;
            }
            subjects.insert(&l.subject);
            let mut q = pick.questline;
            if pick.repeat {
                repeats.push(q.id.clone());
            }
            if q.storyline() {
                q = moved(&q);
            }
            variety.take(&q);
            out.push(q);
            leads.push(i);
            *per_house.entry(h).or_default() += 1;
            *per_archetype.entry(l.archetype).or_default() += 1;
        }
        if out.len() > before {
            cap += cfg.per_house;
        } else if !again {
            again = true;
        } else {
            break;
        }
    }
    let options: Vec<&[Questline]> = leads.iter().map(|i| told[*i].as_deref().unwrap_or(&[])).collect();
    order_lines(&mut out, &options, &mut variety, w, cfg, &mut rejected);
    Plan { questlines: out, rejected, repeats }
}

/// The player's ties in the cast: a friend asking or fallen, a rival to act against, anyone else known.
fn tied(l: &Lead, ties: &[Bond], full: i32) -> i32 {
    const FOR: &[Role] = &[Role::Patron, Role::Claimant, Role::Heir, Role::Figure, Role::Fallen];
    const AGAINST: &[Role] = &[Role::Target, Role::Rival, Role::Holder];
    let mut add = 0;
    for c in &l.cast {
        let Some(p) = c.reference.as_person() else { continue };
        let Some(b) = ties.iter().find(|b| b.other == p) else { continue };
        let warm = b.kind.warm();
        add += if warm && FOR.contains(&c.role) || !warm && AGAINST.contains(&c.role) { full } else { full / 3 };
    }
    add
}

/// The lead with a figure the player knows as its witness, where one rules a third house: a friend first.
fn known_witness(l: Lead, ties: &[Bond], w: &StoryWorld) -> Lead {
    if ties.is_empty() || !l.has(Role::Witness) {
        return l;
    }
    let mut away = BTreeSet::new();
    let mut cast: BTreeSet<PersonId> = BTreeSet::new();
    for c in &l.cast {
        if let Some(p) = c.reference.as_person()
            && c.role != Role::Witness
        {
            cast.insert(p);
            away.extend(w.house_of(p));
        }
    }
    let mut order: Vec<&Bond> = ties.iter().collect();
    order.sort_by_key(|b| (!b.kind.warm(), b.other.v));
    let known = order.into_iter().map(|b| b.other).find(|p| {
        !cast.contains(p)
            && w.alive(*p)
            && w.house_of(*p).is_some_and(|h| {
                !away.contains(&h) && w.house(h).is_some_and(|x| !x.player) && w.ruler(h).is_some_and(|r| r.id == *p)
            })
    });
    let Some(known) = known else { return l };
    let cast = l
        .cast
        .iter()
        .map(|c| if c.role == Role::Witness { Cast { role: Role::Witness, reference: Ref::person(known) } } else { c.clone() })
        .collect();
    Lead { cast, ..l }
}

/// The most powerful patron houses' crises become their order lines. A bargain is a people's offer, not a house's
/// crisis, so it never does. A line leads with a tenor no other storyline does: the house's first crisis that can be
/// told so is taken, and a house with none waits until every other house has been asked.
fn order_lines(
    out: &mut [Questline],
    options: &[&[Questline]],
    variety: &mut Variety,
    w: &StoryWorld,
    cfg: &Config,
    rejected: &mut Vec<String>,
) {
    // Each patron house with a realm, in plan order: its power and its questlines by place in the plan.
    let mut lines: Vec<(HouseId, i64, Vec<usize>)> = vec![];
    for (i, q) in out.iter().enumerate() {
        if q.archetype == Archetype::Bargain {
            continue;
        }
        let h = patron_house(&q.cast, w);
        let Some(realm) = w.realm(h) else { continue };
        match lines.iter_mut().find(|l| l.0 == h) {
            Some(l) => l.2.push(i),
            None => lines.push((h, w.ix.power(realm), vec![i])),
        }
    }
    lines.sort_by(|a, b| b.1.cmp(&a.1).then(a.0.cmp(&b.0)));
    let mut left = cfg.order_lines;
    let mut waiting = vec![];
    for (_, _, crises) in &lines {
        if left == 0 {
            return;
        }
        let free = crises.iter().copied().find(|i| variety.leading(&out[*i], options[*i]).is_some());
        match free {
            None => waiting.push(crises[0]),
            Some(i) => {
                if wrap(out, i, options[i], variety, w, rejected) {
                    left -= 1;
                }
            }
        }
    }
    for i in waiting {
        if left == 0 {
            return;
        }
        if wrap(out, i, options[i], variety, w, rejected) {
            left -= 1;
        }
    }
}

fn wrap(out: &mut [Questline], i: usize, options: &[Questline], variety: &mut Variety, w: &StoryWorld, rejected: &mut Vec<String>) -> bool {
    let crisis = out[i].clone();
    let told = variety.leading(&crisis, options).unwrap_or_else(|| crisis.clone());
    let o = moved(&orders(&told, w));
    let bad = checks::check(&o, w);
    if !bad.is_empty() {
        rejected.push(format!("{}: {}", o.id, bad.join("; ")));
        return false;
    }
    variety.drop(&crisis);
    variety.take(&o);
    out[i] = o;
    true
}

/// Order lines: a house's line is service that climbs its titles (Friend of the realm, Warden of its roads) and then
/// the house's own crisis. Its endings are the crisis's, so the line ends in the house's real history.
pub fn orders(crisis: &Questline, w: &StoryWorld) -> Questline {
    let patron = *crisis.role(Role::Patron).expect("a patron");
    let h = patron_house(&crisis.cast, w);
    let house = Ref::house(h);
    let base = "story.order_line";
    let mut friend = vec![];
    if let Some(l) = w.at_house(h) {
        friend.push(Objective::of(Verb::Reach, l, Some(l)));
    }
    friend.push(Objective::of(Verb::Talk, patron, w.at(&patron)));
    let title = |rank| vec![Reward::Title { rank, of: house }];
    let mut u = vec![Undertaking::of(Beat::Service, format!("{base}.friend"), friend, title(Rank::Friend))];
    if let Some(t) = w.seat_town(h) {
        let defend = vec![Objective::of(Verb::Defend, Ref::town(t.id), w.at_land(t.land))];
        u.push(Undertaking::of(Beat::Service, format!("{base}.warden"), defend, title(Rank::Warden)));
    }
    u.extend(crisis.undertakings.iter().cloned());
    Questline {
        id: format!("order:{}", crisis.id),
        archetype: Archetype::OrderLine,
        wraps: Some(crisis.archetype),
        undertakings: u,
        key: format!("{base}.{}", key_name(crisis.archetype)),
        ..crisis.clone()
    }
}
