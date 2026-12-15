use super::*;
use crate::econ::town::Weights;

fn home(mood: f64) -> Home {
    Home {
        needs: Needs { food: mood, home: mood, work: mood, safety: mood, community: mood, ..Needs::default() },
        home_value: mood,
        working: true,
        ..Home::default()
    }
}

fn place(id: &str, x: f64, mood: f64, people: &[&str], free: i32) -> Town {
    let c = Census { day: 2, free_bedrooms: free, safety: mood, community: mood, ..Census::default() };
    town(id, x, 0.0, Tier::Hamlet, vec![], &c, people.iter().map(|p| home(mood).resident(p)).collect())
}

fn meal(fed: f64) -> Meal {
    Meal { fed, variety: if fed > 0.5 { 4 } else { 0 }, meal_share: fed }
}

/// The issue's case, with no body anywhere: an unhappy person in one town lives in a happier town with a free
/// bedroom after the dawn, their old room is free and the new one taken.
#[test]
fn an_unhappy_person_moves_to_a_happier_town_at_dawn() {
    let mut towns = vec![place("grim", 0.0, 10.0, &["ana", "bo"], 0), place("fair", 300.0, 90.0, &["cy"], 1)];
    let moved = run(&mut towns, &[meal(0.0), meal(1.0)], &BTreeSet::new(), &[]);
    assert_eq!(moved, vec![Moved { person: "ana".into(), from: "grim".into(), to: "fair".into(), freed: true }]);
    assert_eq!(towns[0].people.len(), 1);
    assert_eq!(towns[0].free_bedrooms, 1);
    assert_eq!(towns[1].people.iter().map(|p| p.id.as_str()).collect::<Vec<_>>(), ["cy", "ana"]);
    assert_eq!(towns[1].free_bedrooms, 0);
    assert_eq!(towns[0].day, 3);
}

#[test]
fn nobody_leaves_off_the_third_day_or_when_answered_for_or_out_of_reach() {
    let mut early = vec![place("grim", 0.0, 10.0, &["ana"], 0), place("fair", 300.0, 90.0, &[], 1)];
    early[0].day = 0;
    assert!(run(&mut early, &[meal(0.0), meal(1.0)], &BTreeSet::new(), &[]).is_empty());

    let mut held = vec![place("grim", 0.0, 10.0, &["ana"], 0), place("fair", 300.0, 90.0, &[], 1)];
    let stays: BTreeSet<String> = ["ana".to_string()].into();
    assert!(run(&mut held, &[meal(0.0), meal(1.0)], &stays, &[]).is_empty());

    let mut far = vec![place("grim", 0.0, 10.0, &["ana"], 0), place("fair", 900.0, 90.0, &[], 1)];
    assert!(run(&mut far.clone(), &[meal(0.0), meal(1.0)], &BTreeSet::new(), &[]).is_empty());
    let rail = [("grim".to_string(), "fair".to_string())];
    assert_eq!(run(&mut far, &[meal(0.0), meal(1.0)], &BTreeSet::new(), &rail).len(), 1);
}

#[test]
fn a_day_settles_needs_and_safety_and_brings_nobody_new() {
    let mut t = place("fair", 0.0, 50.0, &["cy"], 3);
    t.safety = 60.0;
    let migrant = settle(&mut t, meal(1.0), &BTreeSet::new());
    assert_eq!(migrant, None);
    assert_eq!(t.people.len(), 1, "arrivals are the game's");
    assert_eq!(t.free_bedrooms, 3);
    assert_eq!(t.safety, 59.0);
    assert_eq!(t.people[0].needs.food, 75.0); // halfway from 50 to a full, varied, cooked day's 100
}

#[test]
fn a_grown_child_takes_a_free_bedroom_or_leaves_for_one() {
    let mut t = place("fair", 0.0, 60.0, &["kid"], 1);
    t.people[0].owns_bedroom = false;
    assert_eq!(settle(&mut t, meal(1.0), &BTreeSet::new()), None);
    assert!(t.people[0].owns_bedroom);
    assert_eq!(t.free_bedrooms, 0);

    let mut towns = vec![place("full", 0.0, 40.0, &["kid"], 0), place("fair", 100.0, 90.0, &["cy"], 1)];
    towns[0].people[0].owns_bedroom = false;
    let moved = run(&mut towns, &[meal(0.5), meal(1.0)], &BTreeSet::new(), &[]);
    assert_eq!(moved.len(), 1);
    assert!(!moved[0].freed, "they had no room of their own to leave");
    assert_eq!(towns[0].free_bedrooms, 0);
}

#[test]
fn a_push_keeps_the_databases_needs_and_bedroom() {
    let known = Home { owns_bedroom: false, ..home(20.0) };
    let mut pushed = home(70.0);
    pushed.needs.modifier = 5.0;
    pushed.needs.weights = Weights { food: 2.0, ..Weights::EVEN };
    pushed.stays = true;
    let kept = keep(&known, &pushed);
    assert_eq!(kept.needs.food, 20.0);
    assert_eq!(kept.needs.modifier, 5.0);
    assert_eq!(kept.needs.weights.food, 2.0);
    assert!(!kept.owns_bedroom);
    assert!(kept.stays);
    assert_eq!(kept.home_value, 70.0);
}

#[test]
fn unread_moves_fold_and_adjust_the_pushed_bedrooms() {
    let mv = |from: &str, to: &str, freed: bool| Moved { person: "ana".into(), from: from.into(), to: to.into(), freed };
    let mut pending = vec![];
    note(&mut pending, mv("a", "b", true));
    assert_eq!(bedrooms(0, "a", &pending), 1);
    assert_eq!(bedrooms(2, "b", &pending), 1);
    note(&mut pending, mv("b", "c", true));
    assert_eq!(pending, vec![mv("a", "c", true)]);
    assert_eq!(bedrooms(2, "b", &pending), 2);
    note(&mut pending, mv("c", "a", true));
    assert!(pending.is_empty(), "back where the game has them");
}

#[test]
fn the_games_census_and_home_read_as_it_writes_them() {
    let c: Census = serde_json::from_str(r#"{"day":7,"freeBedrooms":2,"safety":41.5,"postsManned":1,"roomCommunity":4,"tools":false}"#).unwrap();
    assert_eq!((c.day, c.free_bedrooms, c.posts_manned, c.tools), (7, 2, 1, false));
    assert_eq!(c.community, 50.0);
    let h: Home = serde_json::from_str(r#"{"needs":{"food":10,"modifier":-3},"homeValue":80,"grownOn":12,"ownsBedroom":false,"keepsRole":true}"#).unwrap();
    assert_eq!((h.needs.food, h.needs.home, h.needs.modifier), (10.0, 50.0, -3.0));
    assert_eq!((h.home_value, h.grown_on, h.owns_bedroom, h.keeps_role, h.housed), (80.0, 12, false, true, true));
    assert_eq!(tier("Village"), Tier::Village);
    assert_eq!(tier_name(tier("CITY")), "city");
}
