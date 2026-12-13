//! Players' deeds in the season (#3135): the Rust twin of the Java `PlayerDeeds` step, as `RealmDeedsTest` holds it.
//! Each test takes the start of the plain golden history.

use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::{Cause, Death, Event, Loss};
use exile_sim_rules::realm::ids::{ArtifactId, HoldingId, HouseId, PersonId};
use exile_sim_rules::realm::model::{Artifact, ArtifactForm, Claim, ClaimKind, RealmState};
use exile_sim_rules::realm::turn;
use exile_sim_rules::realm::world::{DeedKind, PlayerDeed, WorldView, NO_OTHER};
use flate2::read::GzDecoder;
use serde::Deserialize;
use std::fs::File;
use std::io::{BufRead, BufReader};
use std::path::PathBuf;

#[derive(Deserialize, Clone)]
struct Start {
    config: TurnConfig,
    state: RealmState,
    world: WorldView,
}

fn start() -> Start {
    let path = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("tests/fixtures/plain_40.jsonl.gz");
    let file = File::open(&path).unwrap_or_else(|e| panic!("{}: {e}", path.display()));
    let line = BufReader::new(GzDecoder::new(file)).lines().next().expect("a start").expect("a readable golden");
    let mut s: Start = serde_json::from_str(&line).expect("the plain history's start");
    s.state.turn = 1; // a death in turn 0 reads as living (`died_turn` 0), so the tests start a season on
    s
}

impl Start {
    fn run(&self, deeds: Vec<PlayerDeed>) -> turn::TurnResult {
        let mut world = self.world.clone();
        world.deeds = deeds;
        turn::run(&self.state, &world, &self.config)
    }

    /// A holding with a living holder, and that holder.
    fn held(&self) -> (HoldingId, PersonId) {
        let held = self.state.holdings.values().find_map(|h| {
            let p = h.holder?;
            self.state.people.get(&p).filter(|p| p.alive()).map(|_| (h.id, p))
        });
        held.expect("a held title")
    }
}

fn slain(person: PersonId) -> PlayerDeed {
    PlayerDeed { kind: DeedKind::Slain, subject: person.v, other: NO_OTHER }
}

fn died(r: &turn::TurnResult, who: PersonId) -> usize {
    let deaths = r.events.iter().filter(|e| matches!(&e.what, Event::PersonDied { person, death: Death::War } if *person == who));
    deaths.count()
}

fn heir(r: &turn::TurnResult, of: HoldingId) -> Option<PersonId> {
    r.events.iter().find_map(|e| match &e.what {
        Event::HeirSucceeded { holding, heir, .. } if *holding == of => Some(*heir),
        _ => None,
    })
}

#[test]
fn a_season_without_deeds_turns_as_before() {
    let s = start();
    assert_eq!(s.run(vec![]).events, turn::run(&s.state, &s.world, &s.config).events);
    let json = serde_json::to_string(&s.world).expect("JSON");
    assert!(!json.contains("\"deeds\""), "no deeds, nothing on the wire");
}

#[test]
fn a_slain_holder_dies_once_by_the_sword_and_the_title_passes() {
    let s = start();
    let (title, holder) = s.held();
    let r = s.run(vec![slain(holder), slain(holder)]);
    assert_eq!(died(&r, holder), 1);
    let after = r.next.holdings.get(&title).expect("the title").holder;
    assert_ne!(after, Some(holder), "a dead hand holds nothing");
}

#[test]
fn a_slain_heir_is_passed_over() {
    let s = start();
    let (title, holder) = s.held();
    let first = s.run(vec![slain(holder)]);
    let Some(next) = heir(&first, title) else { return };
    let second = s.run(vec![slain(holder), slain(next)]);
    assert_eq!(died(&second, next), 1);
    assert_ne!(heir(&second, title), Some(next));
}

#[test]
fn someone_unknown_or_dead_is_not_slain() {
    let mut s = start();
    let (_, holder) = s.held();
    s.state.people.get_mut(&holder).expect("the holder").died_turn = 1;
    let r = s.run(vec![slain(holder), slain(PersonId::new(9_999_999))]);
    assert_eq!(died(&r, holder), 0);
}

#[test]
fn a_backed_claim_gains_a_degree_up_to_three() {
    let mut s = start();
    let (title, holder) = s.held();
    let owner = s.state.people[&holder].house;
    let house = *s.state.houses.keys().find(|h| **h != owner).expect("another house");
    let backed = PlayerDeed { kind: DeedKind::Backed, subject: house.v, other: title.v };
    let gained = |r: &turn::TurnResult| {
        r.events.iter().find_map(|e| match &e.what {
            Event::ClaimGained { claim } if claim.house == house && claim.on == title => Some(claim.strength),
            _ => None,
        })
    };
    assert_eq!(gained(&s.run(vec![backed])), None, "no claim there, nothing to back");
    let claim = |strength| Claim { house, on: title, kind: ClaimKind::Lost, strength, since_turn: 0, cause: Cause::GENESIS };
    s.state.claims.insert((house, title, ClaimKind::Lost), claim(1));
    assert_eq!(gained(&s.run(vec![backed])), Some(2));
    s.state.claims.insert((house, title, ClaimKind::Lost), claim(3));
    assert_eq!(gained(&s.run(vec![backed])), None, "the strongest claim grows no further");
}

#[test]
fn an_heirloom_goes_home_is_kept_or_is_laid_to_rest() {
    let mut s = start();
    let (_, maker) = s.held();
    let owner = s.state.people[&maker].house;
    let id = ArtifactId::new(900_000);
    let made = Artifact {
        id,
        form: ArtifactForm::Blade,
        material_tag: "bronze".into(),
        maker,
        holder: Some(owner),
        lost_at: None,
        lost_in: None,
        life: vec![],
    };
    s.state.artifacts.insert(id, made);
    let a = s.state.artifacts[&id].clone();
    let home: HouseId = *s.state.houses.values().filter(|h| h.living() && Some(h.id) != a.holder).map(|h| &h.id).next().expect("a house");
    let moved = |r: &turn::TurnResult| {
        r.events.iter().find_map(|e| match &e.what {
            Event::ArtifactMoved { artifact, to, lost_at, how } if *artifact == a.id => Some((*to, *lost_at, *how)),
            _ => None,
        })
    };
    let deed = |kind, other| PlayerDeed { kind, subject: a.id.v, other };
    assert_eq!(moved(&s.run(vec![deed(DeedKind::Returned, home.v)])), Some((Some(home), None, Loss::Surrendered)));
    assert_eq!(moved(&s.run(vec![deed(DeedKind::Returned, a.holder.unwrap().v)])), None, "already home");
    assert_eq!(moved(&s.run(vec![deed(DeedKind::Kept, NO_OTHER)])), Some((None, None, Loss::Stolen)));
    let land = s.world.lands[0].id;
    assert_eq!(moved(&s.run(vec![deed(DeedKind::Laid, land.v)])), Some((None, Some(land), Loss::Surrendered)));
    assert_eq!(moved(&s.run(vec![deed(DeedKind::Laid, -7)])), None, "no such land");
}
