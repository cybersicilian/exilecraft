use super::*;

fn good(id: &str, base: i64, kind: Kind, food: bool) -> Good {
    Good { id: id.into(), base, per_head: 0.0, kind, spoil: 0.0, food, season_yield: vec![] }
}

fn person(id: &str, trade: &str, purse: i64) -> Person {
    Person {
        id: id.into(), trade: trade.into(), level: 1, child: false, offset: 0, purse, mood: 60.0,
        appetite: BTreeMap::new(), task: Task::default(), phase: None, made: 0.0, wage: 0,
        needs_met: -1.0, wants_met: -1.0, fed: -1.0,
    }
}

fn town(id: i32, treasury: i64, stock: &[(&str, f64)]) -> Town {
    Town {
        id, people: 1, treasury, stock: stock.iter().map(|(g, u)| (g.to_string(), *u)).collect(),
        makes: BTreeMap::new(), uses: BTreeMap::new(), month: None, swing: 1.0, keeps: BTreeMap::new(),
        spoil_factors: BTreeMap::new(),
    }
}

fn world(places: Vec<Place>) -> World {
    let mut recipes = BTreeMap::new();
    recipes.insert("farmer".into(), Recipe { product: "grain".into(), output: 3.0, inputs: BTreeMap::new(), stroke_ticks: 20, acts: vec![], ..Default::default() });
    recipes.insert("cook".into(), Recipe {
        product: "meals".into(), output: 3.0, inputs: [("grain".to_string(), 0.5)].into_iter().collect(), stroke_ticks: 20,
        acts: vec![], ..Default::default()
    });
    World {
        time: 0, price_level: 1.0, recipes, places, routes: vec![], caravans: vec![],
        goods: vec![good("grain", 2, Kind::Need, true), good("meals", 4, Kind::Need, true), good("ale", 3, Kind::Want, false)],
    }
}

fn place(town: Town, people: Vec<Person>) -> Place {
    Place { town, people, spent: 0, alms: 0, wages: 0, tally: Default::default(), room_verbs: Default::default() }
}

#[test]
fn phases_follow_the_day_plan() {
    assert_eq!(phase(0, 0), Phase::Wake);
    assert_eq!(phase(1_000, 0), Phase::Work);
    assert_eq!(phase(8_999, 0), Phase::Work);
    assert_eq!(phase(9_000, 0), Phase::Market);
    assert_eq!(phase(11_000, 0), Phase::Evening);
    assert_eq!(phase(12_500, 0), Phase::Sleep);
    assert_eq!(phase(23_500, 0), Phase::Wake);
    assert_eq!(phase(1_000, 300), Phase::Wake, "a late riser is still waking");
    assert_eq!(next_edge(23_600, 0), 25_000, "dawn itself is no edge: wake runs on");
    assert_eq!(next_edge(500, -200), 800);
}

#[test]
fn a_farmer_makes_a_days_output_in_real_steps() {
    let mut w = world(vec![place(town(0, 0, &[]), vec![person("a", "farmer", 0)])]);
    advance(&mut w, DAY_TICKS);
    let grain = w.places[0].town.stock("grain");
    assert!((grain - 3.0).abs() <= 1.0, "level 1, mood 60: about three a day, got {grain}");
    let mut fast = world(vec![place(town(0, 0, &[]), vec![Person { level: 99, ..person("a", "farmer", 0) }])]);
    advance(&mut fast, DAY_TICKS);
    assert!(fast.places[0].town.stock("grain") > grain * 2.0, "level 99 works about three times as fast");
}

#[test]
fn a_cook_waits_for_grain_and_finishes_the_piece_tomorrow() {
    let mut w = world(vec![place(town(0, 0, &[]), vec![Person { phase: Some(Phase::Wake), ..person("c", "cook", 0) }])]);
    advance(&mut w, 2_000);
    assert_eq!(w.places[0].people[0].task.step, Step::Wait, "no grain: the cook waits at the station");
    w.places[0].town.add("grain", 0.5);
    advance(&mut w, 8_000);
    assert_eq!(w.places[0].town.stock("grain"), 0.0, "loaded the grain once it came");
    let mid = w.places[0].people[0].task;
    assert!(matches!(mid.step, Step::Wait), "one piece's worth of grain: waiting again, got {mid:?}");
    assert_eq!(w.places[0].town.stock("meals"), 1.0, "the piece was made and put in the stores");
}

#[test]
fn an_unfinished_piece_carries_over_the_night() {
    let slow = Recipe { product: "furniture".into(), output: 0.5, inputs: BTreeMap::new(), stroke_ticks: 20, acts: vec![], ..Default::default() };
    let mut w = world(vec![place(town(0, 0, &[]), vec![Person { phase: Some(Phase::Wake), ..person("b", "builder", 0) }])]);
    w.recipes.insert("builder".into(), slow);
    w.goods.push(good("furniture", 40, Kind::Want, false));
    advance(&mut w, DAY_TICKS);
    assert_eq!(w.places[0].town.stock("furniture"), 0.0);
    let halfway = w.places[0].people[0].task;
    assert_eq!(halfway.step, Step::Stroke);
    advance(&mut w, 2 * DAY_TICKS);
    assert_eq!(w.places[0].town.stock("furniture"), 1.0, "two shifts make the piece");
}

#[test]
fn wages_come_from_the_treasury_as_far_as_it_reaches() {
    let mut w = world(vec![place(town(0, 1, &[]), vec![person("a", "farmer", 0), person("b", "farmer", 0)])]);
    advance(&mut w, 9_000 + SLICE);
    let paid: i64 = w.places[0].people.iter().map(|p| p.wage).sum();
    assert_eq!(paid, 1, "one copper in the treasury pays one copper");
    assert_eq!(w.places[0].town.treasury + w.places[0].people.iter().map(|p| p.purse).sum::<i64>(), 1);
}

#[test]
fn needs_come_first_and_the_town_covers_an_empty_purse() {
    let mut poor = person("p", "", 0);
    poor.appetite.insert("grain".into(), Portion { per_day: 1.0, kind: Kind::Need });
    poor.appetite.insert("ale".into(), Portion { per_day: 1.0, kind: Kind::Want });
    let mut rich = person("r", "", 100);
    rich.appetite = poor.appetite.clone();
    let mut w = world(vec![place(town(0, 0, &[("grain", 50.0), ("ale", 50.0)]), vec![poor, rich])]);
    advance(&mut w, 9_000 + SLICE);
    let (p, r) = (&w.places[0].people[0], &w.places[0].people[1]);
    assert_eq!(p.needs_met, 1.0);
    assert_eq!(p.wants_met, 0.0, "no coin, no ale");
    assert!(r.wants_met > 0.5);
    assert!(w.places[0].alms > 0, "the town covered the poor one's grain");
    assert_eq!(100 - r.purse, w.places[0].spent, "only the rich one paid");
    assert_eq!(w.places[0].town.treasury, w.places[0].spent);
}

#[test]
fn dawn_keeps_each_goods_share_met_for_the_game() {
    let mut buyer = person("b", "", 100);
    buyer.appetite.insert("fuel".into(), Portion { per_day: 1.0, kind: Kind::Need });
    buyer.appetite.insert("ale".into(), Portion { per_day: 1.0, kind: Kind::Want });
    let mut w = world(vec![place(town(0, 0, &[("ale", 50.0)]), vec![buyer])]);
    w.goods.push(good("fuel", 2, Kind::Need, false));
    advance(&mut w, 9_000 + SLICE);
    assert!(w.places[0].tally.met.is_empty(), "no full day yet");
    assert_eq!(w.places[0].tally.today["fuel"], [1.0, 0.0], "asked a unit of fuel and got none");
    advance(&mut w, DAY_TICKS + SLICE); // the slice that starts at the second dawn closes the first day's tally
    let t = &w.places[0].tally;
    assert_eq!(t.met.get("fuel"), Some(&0.0), "no fuel in town: none of it met (#2862)");
    assert!(t.met["ale"] > 0.5, "plenty of ale and coin for it");
}

#[test]
fn caravans_take_the_road_and_arrive_later() {
    let a = place(town(0, 1_000, &[("grain", 400.0)]), vec![]);
    let mut buyer = town(1, 1_000, &[]);
    buyer.uses.insert("grain".into(), 10.0);
    let mut w = world(vec![a, place(buyer, vec![])]);
    w.places[0].town.uses.insert("grain".into(), 10.0);
    let road = Road { a: 0, b: 1, cargo_per_day: 8.0, loss: 0.0, open: true, toll_permille: 0 };
    w.routes.push(Route { road, length: 1_500.0, pace: 0.15, owed: [0, 0], terrain: 1.0, way: Default::default(), pass: false });
    let r = advance(&mut w, SLICE);
    assert!(!r.sent.is_empty(), "a caravan set out at dawn");
    assert_eq!(r.sent[0].arrives, 10_000);
    assert_eq!(w.places[1].town.stock("grain"), 0.0, "still on the road");
    let r = advance(&mut w, 10_000);
    assert_eq!(r.arrived.len(), 1);
    assert!(w.places[1].town.stock("grain") > 0.0, "arrived");
}

#[test]
fn fractional_cargo_settles_once_in_whole_beads() {
    let mut seller = town(0, 1_000, &[("grain", 400.0)]);
    let mut buyer = town(1, 1_000, &[]);
    for t in [&mut seller, &mut buyer] {
        t.uses.insert("grain".into(), 10.0);
    }
    let mut w = world(vec![place(seller, vec![]), place(buyer, vec![])]);
    let road = Road { a: 0, b: 1, cargo_per_day: 10.0, loss: 0.15, open: true, toll_permille: 0 };
    w.routes.push(Route { road, length: 1_500.0, pace: 0.15, owed: [0, 0], terrain: 1.0, way: Default::default(), pass: false });

    let sent = advance(&mut w, SLICE).sent;
    assert_eq!(sent.len(), 1);
    assert_eq!(sent[0].cargo, 8.5);
    assert_eq!(w.places[0].town.stock("grain"), 390.0);
    assert_eq!(w.places[1].town.stock("grain"), 0.0);
    let paid = sent[0].paid;
    assert!(paid > 0);
    let balances = |w: &World| (w.places[0].town.treasury, w.places[1].town.treasury);
    assert_eq!(balances(&w), (1_000 + paid, 1_000 - paid));

    let mut resumed: World = serde_json::from_slice(&serde_json::to_vec(&w).unwrap()).unwrap();
    let arrived = advance(&mut resumed, sent[0].arrives).arrived;
    assert_eq!(arrived, sent);
    assert_eq!(resumed.places[1].town.stock("grain"), 8.5);
    assert_eq!(balances(&resumed), balances(&w), "delivery must not charge the buyer twice");
}

#[test]
fn a_caravan_robbed_on_the_road_delivers_what_is_left() {
    let a = place(town(0, 1_000, &[("grain", 400.0)]), vec![]);
    let mut buyer = town(1, 1_000, &[]);
    buyer.uses.insert("grain".into(), 10.0);
    let mut w = world(vec![a, place(buyer, vec![])]);
    w.places[0].town.uses.insert("grain".into(), 10.0);
    let road = Road { a: 0, b: 1, cargo_per_day: 8.0, loss: 0.0, open: true, toll_permille: 0 };
    w.routes.push(Route { road, length: 1_500.0, pace: 0.15, owed: [0, 0], terrain: 1.0, way: Default::default(), pass: false });
    let r = advance(&mut w, SLICE);
    let sent = r.sent[0].cargo;
    assert!(sent > 3.0);
    w.caravans[0].cargo = lose(w.caravans[0].cargo, 3.0);
    let r = advance(&mut w, 10_000);
    assert_eq!(r.arrived[0].cargo, sent - 3.0);
    assert_eq!(w.places[1].town.stock("grain"), sent - 3.0, "the buyer's stores get what is left");
}

#[test]
fn a_loss_never_goes_below_nothing_or_adds() {
    assert_eq!(lose(5.0, 2.5), 2.5);
    assert_eq!(lose(5.0, 8.0), 0.0, "all of it, no more");
    assert_eq!(lose(5.0, -2.0), 5.0, "a negative loss adds nothing");
    assert_eq!(lose(5.0, f64::NAN), 5.0);
    assert_eq!(lose(0.0, 1.0), 0.0);
}

#[test]
fn one_call_or_many_ends_the_same() {
    let mut cook = person("c", "cook", 10);
    cook.appetite.insert("ale".into(), Portion { per_day: 1.0, kind: Kind::Want });
    let make = || world(vec![place(town(0, 50, &[("grain", 20.0), ("ale", 9.0)]), vec![cook.clone(), person("f", "farmer", 3)])]);
    let (mut one, mut many) = (make(), make());
    advance(&mut one, 3 * DAY_TICKS);
    let mut t = 0;
    while t < 3 * DAY_TICKS {
        t = (t + 700).min(3 * DAY_TICKS);
        advance(&mut many, t);
    }
    advance(&mut many, 3 * DAY_TICKS);
    assert_eq!(one.places, many.places);
    assert_eq!(one.time, many.time);
}

#[test]
fn coin_only_moves_between_purses_and_treasuries() {
    let mut cook = person("c", "cook", 10);
    cook.appetite.insert("ale".into(), Portion { per_day: 2.0, kind: Kind::Want });
    let mut w = world(vec![place(town(0, 500, &[("grain", 20.0), ("ale", 30.0)]), vec![cook, person("f", "farmer", 3)])]);
    let total = |w: &World| w.places.iter().map(|p| p.town.treasury + p.people.iter().map(|q| q.purse).sum::<i64>()).sum::<i64>();
    let before = total(&w);
    advance(&mut w, 5 * DAY_TICKS);
    assert_eq!(total(&w), before);
}

#[test]
fn a_smith_works_a_step_file() {
    use super::super::steps::{Action, Act};
    let act = |action, ticks| Act { action, ticks, inputs: BTreeMap::new(), outputs: BTreeMap::new() };
    let mut acts = vec![Act { inputs: [("iron".to_string(), 1.0)].into(), ..act(Action::Fire, 300) }];
    acts.extend((0..8).map(|_| act(Action::Strike, 12)));
    acts.push(Act { outputs: [("horseshoes".to_string(), 4.0)].into(), ..act(Action::Take, 20) });
    let mut w = world(vec![place(town(0, 0, &[("iron", 3.0)]), vec![Person { phase: Some(Phase::Wake), ..person("s", "smith", 0) }])]);
    w.recipes.insert("smith".into(), Recipe { product: "horseshoes".into(), output: 1.0, inputs: BTreeMap::new(), stroke_ticks: 12, acts, ..Default::default() });
    advance(&mut w, 1_200);
    assert_eq!(w.places[0].people[0].task.step, Step::Tend, "the forge heats on its own");
    assert_eq!(w.places[0].town.stock("iron"), 2.0, "the ingot went in as the heat began");
    advance(&mut w, DAY_TICKS);
    assert_eq!(w.places[0].town.stock("horseshoes"), 12.0, "three ingots, three takes of four");
    assert_eq!(w.places[0].people[0].task.step, Step::Wait, "out of iron: waiting at the forge");
}

/// Two towns a 1,500-block road apart, the first with grain the second wants (#2206).
fn grain_road(route: impl FnOnce(&mut Route)) -> World {
    let a = place(town(0, 1_000, &[("grain", 400.0)]), vec![]);
    let mut buyer = town(1, 1_000, &[]);
    buyer.uses.insert("grain".into(), 10.0);
    let mut w = world(vec![a, place(buyer, vec![])]);
    w.places[0].town.uses.insert("grain".into(), 10.0);
    let road = Road { a: 0, b: 1, cargo_per_day: 8.0, loss: 0.0, open: true, toll_permille: 0 };
    let mut r = Route { road, length: 1_500.0, pace: 0.15, owed: [0, 0], terrain: 1.0, way: Default::default(), pass: false };
    route(&mut r);
    w.routes.push(r);
    w
}

#[test]
fn a_hilly_road_takes_longer_than_a_flat_one() {
    let flat = advance(&mut grain_road(|_| {}), SLICE);
    let hilly = advance(&mut grain_road(|r| r.terrain = 1.6), SLICE);
    assert_eq!(flat.sent[0].arrives, 10_000);
    assert_eq!(hilly.sent[0].arrives, 16_000, "the climbs cost the caravan the time");
    let river = advance(&mut grain_road(|r| { r.terrain = 1.6; r.way = season::Way::River; }), SLICE);
    assert_eq!(river.sent[0].arrives, 10_000, "a boat doesn't climb the hills beside its river");
}

#[test]
fn winter_slows_a_road_and_a_frozen_river_sends_nothing() {
    let winter = |w: &mut World| w.places.iter_mut().for_each(|p| p.town.month = Some(10));
    let mut road = grain_road(|_| {});
    winter(&mut road);
    assert_eq!(advance(&mut road, SLICE).sent[0].arrives, 13_334, "a road at three-quarters pace");
    let mut river = grain_road(|r| r.way = season::Way::River);
    winter(&mut river);
    assert!(advance(&mut river, SLICE).sent.is_empty(), "the river is frozen");
    let mut pass = grain_road(|r| r.pass = true);
    winter(&mut pass);
    assert!(advance(&mut pass, SLICE).sent.is_empty(), "the pass is snowed in");
}

#[test]
fn a_granary_keeps_grain_longer_in_the_database() {
    let mut bare = world(vec![place(town(0, 0, &[("grain", 100.0)]), vec![person("f", "farmer", 0)])]);
    bare.goods[0].spoil = 0.2;
    let mut granary = bare.clone();
    granary.places[0].room_verbs.keep.insert("grain".into(), 0.25);
    advance(&mut bare, 5 * DAY_TICKS);
    advance(&mut granary, 5 * DAY_TICKS);
    assert!(
        granary.places[0].town.stock("grain") > bare.places[0].town.stock("grain") + 30.0,
        "granary keeps grain longer: {} vs {}",
        granary.places[0].town.stock("grain"),
        bare.places[0].town.stock("grain"),
    );
}

#[test]
fn removing_keeping_rooms_restores_normal_spoilage() {
    let mut w = world(vec![place(town(0, 0, &[("grain", 100.0)]), vec![])]);
    w.goods[0].spoil = 0.2;
    w.places[0].room_verbs.keep.insert("grain".into(), 0.25);
    advance(&mut w, DAY_TICKS);
    let kept = w.places[0].town.stock("grain");
    w.places[0].room_verbs.keep.clear();
    advance(&mut w, 2 * DAY_TICKS);
    assert!((w.places[0].town.stock("grain") - kept * 0.8).abs() < 1e-9);
}

#[test]
fn room_verbs_apply_yield_make_and_coin_from_snapshot_json() {
    let json = r#"{
        "keep": { "grain": 0.25, "*": 0.01 },
        "yield": { "farmer": 1.5 },
        "make": [
            { "trade": "miner", "good": "gems", "rooms": 1, "workers": 1, "amount": 0.05, "from": { "ore": 1.0 } }
        ],
        "coin": 12
    }"#;
    let verbs: RoomVerbs = serde_json::from_str(json).expect("roomVerbs json");
    assert_eq!(verbs.spoil_factor("grain"), KEEP_FLOOR, "wildcard floored at KEEP_FLOOR");
    assert_eq!(verbs.yield_factor("farmer"), 1.5);
    assert_eq!(verbs.coin, 12);

    let mut plain = world(vec![place(town(0, 0, &[("ore", 10.0)]), vec![person("f", "farmer", 0)])]);
    let mut boosted = world(vec![place(
        town(0, 0, &[("ore", 10.0)]),
        vec![person("f", "farmer", 0), person("m1", "miner", 0), person("m2", "miner", 0), person("m3", "miner", 0)],
    )]);
    boosted.goods.push(good("ore", 5, Kind::Need, false));
    boosted.goods.push(good("gems", 40, Kind::Want, false));
    boosted.places[0].room_verbs = verbs;

    advance(&mut plain, DAY_TICKS);
    advance(&mut boosted, DAY_TICKS);

    let base_made = plain.places[0].people[0].made;
    let boosted_made = boosted.places[0].people[0].made;
    assert!(
        (boosted_made - base_made * 1.5).abs() < 1e-6,
        "yield 1.5 scales farmer output: {boosted_made} vs {base_made}",
    );
    assert!(
        (boosted.places[0].town.stock("gems") - 0.05).abs() < 1e-9,
        "only one miner is available for room work",
    );
    assert!(
        (boosted.places[0].town.stock("ore") - 9.95).abs() < 1e-9,
        "crushed from the town's ore",
    );
    assert!(
        boosted.places[0].town.treasury + boosted.places[0].people.iter().map(|p| p.purse).sum::<i64>() == 12,
        "coin pays 12 copper into the treasury at dawn (some may pay wages later)",
    );
}


#[test]
fn dividend_arrears_survive_a_policy_change_and_conserve_coin() {
    let mut p = place(town(0, 3, &[]), vec![person("a","",0), person("b","",0)]);
    p.tally.policy.dividend = 5;
    policy::settle(&mut p);
    assert_eq!((p.town.treasury, p.tally.transfers, p.tally.arrears), (1,2,8));
    p.tally.policy.dividend = 0;
    p.town.treasury += 7;
    policy::settle(&mut p);
    assert_eq!((p.town.treasury, p.tally.arrears), (0,0));
    assert!(p.people.iter().all(|q| q.purse == 5));
}

#[test]
fn utility_changes_the_basket_and_a_ceiling_changes_it_back() {
    let mut q = person("buyer","",1);
    for id in ["ale","silk"] { q.appetite.insert(id.into(), Portion { per_day:1.,kind:Kind::Want }); }
    let mut w = world(vec![place(town(0,0,&[("ale",4.),("silk",4.)]),vec![q])]);
    w.goods.push(good("silk",1,Kind::Want,false));
    w.places[0].town.uses = BTreeMap::from([("ale".into(),1.),("silk".into(),1.)]);
    let mut capped = w.clone();
    capped.places[0].tally.policy = Policy { ceiling:1,good:"ale".into(),..Default::default() };
    advance(&mut w, DAY_TICKS);
    advance(&mut capped, DAY_TICKS);
    assert_eq!(w.places[0].town.stock("silk"),3.);
    assert_eq!(capped.places[0].town.stock("silk"),4.);
    assert_eq!(capped.places[0].town.stock("ale"),3.);
    assert_eq!(w.places[0].spent,1);
    assert!(policy::utility(Kind::Want,2.) < 2.*policy::utility(Kind::Want,1.));
}

#[test]
fn withholding_does_not_issue_coin_or_change_gross_output() {
    let mut w = world(vec![place(town(0,100,&[]),vec![person("a","farmer",0)])]);
    w.goods[0].base=80;
    w.places[0].tally.policy.wage_tax=50;
    advance(&mut w,DAY_TICKS);
    let p=&w.places[0];
    assert!(p.tally.taxes>0 && p.tally.output["grain"]>0.);
    assert_eq!(p.town.treasury+p.people[0].purse,100);
    assert!(p.wages>=p.tally.taxes);
}

#[test]
fn regional_prices_round_twice_like_commons() {
    // At 5 units against a target of 10, 3 * 1.5157 rounds to 5 before the 1.5 ring step.
    assert_eq!(unit_price(3, 5., 10., 1.5), 8);
    assert_eq!(unit_price(1, 100., 1., 3.), 3);
    let mut p = place(town(12, 0, &[]), vec![]);
    p.town.uses.insert("grain".into(), 1.);
    p.tally.ring_factor = Some(1.5);
    let mut w = world(vec![p]);
    w.price_level = 0.8;
    assert_eq!(w.price(&w.places[0], &w.goods[0]), 10);
}

#[test]
fn legacy_boards_require_a_unique_consistent_ring() {
    use crate::econ::snapshot::Snapshot;
    let mut frame: Snapshot = serde_json::from_str(r#"{
      "priceLevel":0.8, "goods":[{"id":"a","base":3},{"id":"b","base":5}],
      "towns":[{"market":[{"good":"a","stock":0,"target":1,"price":14},
                          {"good":"b","stock":0,"target":1,"price":24}]}]
    }"#).unwrap();
    assert_eq!(frame.ring_factor(&frame.towns[0]), Some(1.5));
    frame.towns[0].market[1].price = 16;
    assert_eq!(frame.ring_factor(&frame.towns[0]), None);
    frame.towns[0].ring_factor = Some(3.);
    assert_eq!(frame.ring_factor(&frame.towns[0]), Some(3.));
    frame.towns[0].ring_factor = None;
    frame.towns[0].market.clear();
    assert_eq!(frame.ring_factor(&frame.towns[0]), None);
}

#[test]
fn weighing_production_does_not_change_the_economy_or_count_ingredients() {
    let mut p = place(town(0, 150, &[("grain", 25.)]), vec![
        person("a", "farmer", 10), person("b", "cook", 3), person("c", "cook", 2),
    ]);
    p.town.makes.insert("grain".into(), 1.25);
    p.room_verbs = serde_json::from_str(r#"{
        "make": [{"trade":"cook","good":"meals","rooms":1,"amount":0.75,"from":{"grain":1.0}}]
    }"#).unwrap();
    let mut control = world(vec![p]);
    let mut w = control.clone();
    w.places[0].tally.production = Some(Production::default());
    advance(&mut w, 4_500);
    assert!(w.places[0].tally.production.as_ref().unwrap().latest(w.time).is_none());
    let mut resumed: World = serde_json::from_slice(&serde_json::to_vec(&w).unwrap()).unwrap();
    advance(&mut resumed, DAY_TICKS);
    advance(&mut w, DAY_TICKS);
    advance(&mut control, DAY_TICKS);
    assert_eq!(serde_json::to_value(&resumed).unwrap(), serde_json::to_value(&w).unwrap());
    let gross = w.places[0].tally.production.take().unwrap();
    let (day, made) = gross.latest(DAY_TICKS).unwrap();
    let place = &w.places[0];
    assert_eq!(day, 0);
    assert_eq!(made["grain"], 1.25 + place.people[0].made);
    assert_eq!(made["meals"], 1.5 + place.people[1].made + place.people[2].made);
    assert!(place.tally.output["grain"] < made["grain"]);
    assert_eq!(serde_json::to_value(&w).unwrap(), serde_json::to_value(&control).unwrap());
    assert!(gross.latest(2 * DAY_TICKS).is_none());
}

#[test]
fn only_actual_staffed_work_can_report_zero() {
    let mut w = world(vec![
        place(town(0, 0, &[]), vec![Person { child: true, ..person("a", "farmer", 0) }]),
        place(town(1, 0, &[]), vec![Person { mood: 0., ..person("b", "farmer", 0) }]),
        place(town(2, 0, &[]), vec![person("c", "cook", 2)]),
        place(town(3, 0, &[("grain", 15.)]), vec![]),
    ]);
    for p in &mut w.places {
        p.tally.production = Some(Production::default());
    }
    advance(&mut w, DAY_TICKS * 3 + SLICE);
    let read = |i: usize| w.places[i].tally.production.as_ref().unwrap().latest(w.time);
    assert!(read(0).is_none() && read(3).is_none());
    assert_eq!(read(1), Some((2, &BTreeMap::from([("grain".into(), 0.)]))));
    assert_eq!(read(2), Some((2, &BTreeMap::from([("meals".into(), 0.)]))));
}
