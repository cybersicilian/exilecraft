use super::*;

/// The fixture the Java reads too.
#[test]
fn tier_mood_and_needs_match_the_shared_fixture() {
    let path = concat!(env!("CARGO_MANIFEST_DIR"), "/../../exile-rules/src/test/resources/economy/town.txt");
    let text = std::fs::read_to_string(path).expect("shared fixture");
    let mut checked = 0;
    for line in text.lines().map(str::trim).filter(|l| !l.is_empty() && !l.starts_with('#')) {
        let f: Vec<&str> = line.split_whitespace().collect();
        let num = |i: usize| f[i].parse::<f64>().unwrap();
        let int = |i: usize| f[i].parse::<i32>().unwrap();
        let close = |got: f64, want: f64| assert!((got - want).abs() < 1e-9, "{line}: got {got}");
        match f[0] {
            "tier" => {
                let features: Vec<&str> = if f[2] == "-" { vec![] } else { f[2].split(',').collect() };
                let got = format!("{:?}", Tier::of(f[1].parse().unwrap(), &features)).to_uppercase();
                assert_eq!(got, f[3], "{line}");
            }
            "mood" => {
                let needs = Needs {
                    food: num(1),
                    home: num(2),
                    work: num(3),
                    safety: num(4),
                    community: num(5),
                    modifier: num(6),
                    weights: Weights { food: num(7), home: num(8), work: num(9), safety: num(10), community: num(11) },
                };
                close(needs.mood(), num(12));
            }
            "band" => assert_eq!(format!("{:?}", band(num(1))).to_uppercase(), f[2], "{line}"),
            "price" => close(price_factor(num(1)), num(2)),
            "output" => close(crate::econ::life::output_factor(num(1)), num(2)),
            "food" => close(food_score(num(1), int(2), num(3)), num(4)),
            "smooth" => close(smooth(num(1), num(2)), num(3)),
            "settle" => close(settle_safety(num(1)), num(2)),
            "safety" => close(safety_with_guards(num(1), int(2), int(3), num(4)), num(5)),
            other => panic!("unknown case {other}"),
        }
        checked += 1;
    }
    assert!(checked >= 60, "only {checked} cases");
}

fn person(id: &str, mood: f64) -> Resident {
    Resident {
        id: id.into(),
        needs: Needs { food: mood, home: mood, work: mood, safety: mood, community: mood, ..Needs::default() },
        housed: true,
        home_value: mood,
        grown_on: 0,
        owns_bedroom: true,
        working: true,
        trade: None,
        keeps_role: false,
    }
}

fn town(id: &str, x: f64, people: Vec<Resident>, free_bedrooms: i32) -> Town {
    Town {
        id: id.into(),
        x,
        z: 0.0,
        day: 0,
        tier: Tier::Hamlet,
        features: vec![],
        people,
        free_bedrooms,
        safety: 50.0,
        guards: 0,
        posts_manned: 0,
        community: 50.0,
        room_safety: 0.0,
        room_community: 0.0,
        tools: true,
        fed: true,
        work_sites: vec![],
    }
}

const WELL_FED: Meal = Meal { fed: 1.0, variety: 4, meal_share: 1.0 };
const STARVED: Meal = Meal { fed: 0.0, variety: 0, meal_share: 0.0 };

#[test]
fn the_lowest_need_is_named_and_ties_go_to_the_first() {
    let mut n = Needs::default();
    assert_eq!(n.worst(), "food");
    n.safety = 10.0;
    n.community = 10.0;
    assert_eq!(n.worst(), "safety");
    assert!((modifier([20.0, 20.0]) - MODIFIER_MAX).abs() < 1e-12 && (modifier([-40.0]) + MODIFIER_MAX).abs() < 1e-12);
}

#[test]
fn needs_settle_halfway_toward_the_days_scores() {
    let mut t = town("a", 0.0, vec![person("p", 50.0)], 0);
    t.people[0].housed = false;
    t.tools = false;
    t.guards = 2;
    update_needs(&mut t, STARVED);
    let n = &t.people[0].needs;
    assert_eq!((n.food, n.home, n.work, n.safety, n.community), (25.0, 25.0, 50.0, 55.0, 50.0));
    let mut idle = person("q", 50.0);
    idle.working = false;
    let mut child = person("c", 50.0);
    child.grown_on = 100;
    let mut t = town("a", 0.0, vec![idle, child], 0);
    update_needs(&mut t, WELL_FED);
    assert_eq!((t.people[0].needs.work, t.people[1].needs.work), (35.0, 65.0));
    assert_eq!(t.people[0].needs.food, 75.0);
}

#[test]
fn a_specialist_comes_first_then_a_founder_then_a_settler_to_a_fed_content_town() {
    let mut t = town("a", 0.0, vec![person("p", 60.0)], 1);
    t.work_sites = vec!["farmer".into(), "smith".into()];
    t.people[0].trade = Some("farmer".into());
    assert_eq!(arrival(&t, Some("peddler".into())), Some(Arrival::Specialist("peddler".into())));
    assert_eq!(arrival(&t, None), Some(Arrival::Founder("smith".into())));
    t.work_sites.clear();
    assert_eq!(arrival(&t, None), Some(Arrival::Settler));
    t.fed = false;
    assert_eq!(arrival(&t, None), None, "an unfed town draws no settler");
    t.fed = true;
    t.people[0] = person("p", 30.0);
    assert_eq!(arrival(&t, None), None, "nor an unhappy one");
    t.free_bedrooms = 0;
    assert_eq!(arrival(&t, Some("peddler".into())), None, "nobody comes without a bedroom");
    assert!(fed(4.0, 2) && !fed(3.9, 2) && fed(2.0, 0));
}

#[test]
fn a_day_grows_the_town_and_reads_its_tier_again() {
    let people = (0..5).map(|i| person(&format!("p{i}"), 70.0)).collect();
    let mut t = town("a", 0.0, people, 2);
    let d = day(&mut t, WELL_FED, None, |_| false, || "new".into());
    assert_eq!(d.arrival, Some(Arrival::Settler));
    assert_eq!((t.people.len(), t.free_bedrooms, t.day), (6, 1, 1));
    assert_eq!((d.tier, d.tier_changed), (Tier::Village, true));
    assert_eq!(d.migrant, None);
    let d = day(&mut t, WELL_FED, None, |_| false, || "newer".into());
    assert_eq!((d.tier, d.tier_changed, t.people.len(), t.free_bedrooms), (Tier::Village, false, 7, 0));
}

#[test]
fn a_grown_child_takes_a_free_bedroom_or_leaves_to_find_one() {
    let mut grown = person("kid", 70.0);
    grown.owns_bedroom = false;
    let mut t = town("a", 0.0, vec![person("p", 70.0), grown], 0);
    t.day = 1;
    assert_eq!(pick_migrant(&t, |_| false), Some("kid"), "no room of their own: they go, on any day");
    t.free_bedrooms = 1;
    come_of_age(&mut t);
    assert!(t.people[1].owns_bedroom && t.free_bedrooms == 0);
    assert_eq!(pick_migrant(&t, |_| false), None);
}

#[test]
fn the_unhappiest_adult_without_a_role_leaves_every_third_day() {
    let mut founder = person("founder", 5.0);
    founder.keeps_role = true;
    let mut child = person("child", 5.0);
    child.grown_on = 1000;
    let mut t = town("a", 0.0, vec![person("glad", 70.0), person("sad", 25.0), person("sadder", 12.0), founder, child], 0);
    t.day = 3;
    assert_eq!(pick_migrant(&t, |_| false), Some("sadder"));
    assert_eq!(pick_migrant(&t, |p| p.id == "sadder"), None, "one who answers for themselves stays for now");
    t.day = 4;
    assert_eq!(pick_migrant(&t, |_| false), None);
    t.day = 6;
    t.people[1] = person("sad", 30.0);
    t.people[2] = person("sadder", 30.0);
    assert_eq!(pick_migrant(&t, |_| false), None, "thirty is not below thirty");
}

/// #2324's done-when, in the rules: nobody is near either town, and the person still moves.
#[test]
fn an_unhappy_person_moves_to_a_happier_town_with_a_free_bedroom() {
    let mut towns = vec![
        town("grim", 0.0, vec![person("stays", 28.0), person("goes", 20.0)], 0),
        town("glad", 300.0, vec![person("host", 80.0)], 1),
        town("full", 100.0, vec![person("other", 95.0)], 0),
    ];
    towns[0].day = 2;
    let picked = day(&mut towns[0], STARVED, None, |_| false, || unreachable!("no bedroom, no newcomer")).migrant;
    assert_eq!(picked.as_deref(), Some("goes"));
    let moves = migrate_all(&mut towns, &[(0, "goes".into())], &[], |_, _| 0);
    assert_eq!(moves, vec![Move { person: "goes".into(), from: "grim".into(), to: "glad".into() }]);
    assert_eq!(towns[0].people.iter().map(|p| p.id.as_str()).collect::<Vec<_>>(), ["stays"]);
    assert_eq!(towns[1].people.iter().map(|p| p.id.as_str()).collect::<Vec<_>>(), ["host", "goes"]);
    assert_eq!((towns[0].free_bedrooms, towns[1].free_bedrooms), (1, 0));
    assert!(towns[1].people[1].owns_bedroom && !towns[1].people[1].housed);
}

#[test]
fn migrants_take_the_bedrooms_in_the_towns_order_and_the_rest_stay() {
    let mut towns = vec![
        town("a", 0.0, vec![person("a1", 10.0), person("a2", 15.0)], 0),
        town("b", 100.0, vec![person("b1", 12.0)], 0),
        town("glad", 200.0, vec![person("host", 90.0)], 1),
        town("far", 900.0, vec![person("far1", 90.0)], 3),
    ];
    let moves = migrate_all(&mut towns, &[(0, "a1".into()), (1, "b1".into()), (9, "nobody".into())], &[], |_, _| 0);
    assert_eq!(moves.len(), 1, "one bed in reach: the first town's migrant has it");
    assert_eq!((moves[0].person.as_str(), moves[0].to.as_str()), ("a1", "glad"));
    assert_eq!(towns[1].people.len(), 1);
    // a rail line doubles the reach, so the far town will have the second
    let rail = [("far".to_string(), "b".to_string())];
    let moves = migrate_all(&mut towns, &[(1, "b1".into())], &rail, |_, _| 0);
    assert_eq!((moves[0].person.as_str(), moves[0].to.as_str()), ("b1", "far"));
    assert_eq!(towns[3].free_bedrooms, 2);
}

#[test]
fn a_migrant_prefers_a_town_that_stood_by_theirs() {
    let mut towns = vec![
        town("home", 0.0, vec![person("goes", 20.0)], 0),
        town("glad", 100.0, vec![person("g", 70.0)], 1),
        town("friend", 200.0, vec![person("f", 60.0)], 1),
    ];
    let moves = migrate_all(&mut towns, &[(0, "goes".into())], &[], |a, b| if a == "home" && b == "friend" { 30 } else { 0 });
    assert_eq!(moves[0].to, "friend");
}
