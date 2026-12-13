//! The realms' diplomacy (docs/plans/realm-politics-deepening.md phases 4 to 6): trade pacts and the embargo a war
//! brings (#1916), tributaries (#1917) and gifts (#1918). Each test takes the start of the plain golden history (twelve
//! free baronies, a town each) and sets up two neighbours on it; the Java twin is `RealmDiplomacyTest`.

use exile_sim_rules::econ::far::{self, Passage};
use exile_sim_rules::realm::calc::diplomacy;
use exile_sim_rules::realm::calc::geo::Geo;
use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::{Cause, Event, RealmEvent};
use exile_sim_rules::realm::ids::{HouseId, TownId, WarId};
use exile_sim_rules::realm::index::Index;
use exile_sim_rules::realm::model::{Casus, Claim, ClaimKind, Pact, PactKind, RealmState, War};
use exile_sim_rules::realm::turn;
use exile_sim_rules::realm::world::{Gift, OrderKind, PlayerOrder, WorldView};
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
    serde_json::from_str(&line).expect("the plain history's start")
}

impl Start {
    fn with<T>(&self, f: impl FnOnce(&Index) -> T) -> T {
        let geo = Geo::of(&self.world.lands);
        f(&Index::new(&self.state, &self.world, &geo, &self.config))
    }

    /// Every pair of realms that share a border, lower house first.
    fn neighbours(&self) -> Vec<(HouseId, HouseId)> {
        self.with(|ix| {
            let houses: Vec<HouseId> = ix.tops().iter().filter_map(|t| ix.house_of(t)).collect();
            let mut out = vec![];
            for a in &houses {
                for b in houses.iter().filter(|b| a < *b && ix.borders(*a, **b)) {
                    out.push((*a, *b));
                }
            }
            out.sort();
            out.dedup();
            out
        })
    }

    /// Two neighbours of different peoples, or of one.
    fn pair(&self, same_people: bool) -> (HouseId, HouseId) {
        let fits = |(a, b): &(HouseId, HouseId)| {
            self.with(|ix| (ix.culture_of(*a).id == ix.culture_of(*b).id) == same_people)
        };
        self.neighbours().into_iter().find(fits).expect("such neighbours in the plain history")
    }

    /// Sets how every pair of border towns stands.
    fn standing(&mut self, standing: i32) {
        for t in &mut self.world.ties {
            t.standing = standing;
        }
    }

    /// Sets the guards of every town in a house's realm, which sets its power.
    fn guards(&mut self, house: HouseId, guards: i32) {
        let lands = self.with(|ix| ix.lands(ix.realm(house).expect("a realm")).to_vec());
        for t in self.world.towns.iter_mut().filter(|t| lands.contains(&t.land)) {
            t.guards = guards;
        }
    }

    fn seat(&self, house: HouseId) -> TownId {
        self.with(|ix| ix.seat_town(ix.realm(house).expect("a realm")).expect("a seat town").id)
    }

    fn tie(&self, a: HouseId, b: HouseId) -> i32 {
        self.with(|ix| ix.tie(a, b))
    }

    fn pact(&mut self, p: Pact) {
        self.state.pacts.insert((p.a, p.b, p.kind), p);
    }

    fn run(&self) -> turn::TurnResult {
        turn::run(&self.state, &self.world, &self.config)
    }

    /// Makes `a` a player house with a claim on `d`'s realm and the order to press it.
    fn declares(&mut self, a: HouseId, d: HouseId) {
        let goal = self.with(|ix| ix.realm(d).expect("a realm").id);
        self.state.houses.get_mut(&a).expect("the house").player = true;
        let claim = Claim { house: a, on: goal, kind: ClaimKind::Lost, strength: 1, since_turn: 0, cause: Cause::GENESIS };
        self.state.claims.insert((a, goal, ClaimKind::Lost), claim);
        self.world.orders.push(PlayerOrder { house: a, kind: OrderKind::Declare, target: goal.v });
    }
}

fn made(events: &[RealmEvent], kind: PactKind) -> Vec<&Pact> {
    let pacts = events.iter().filter_map(|e| match &e.what {
        Event::PactMade { pact } if pact.kind == kind => Some(pact),
        _ => None,
    });
    pacts.collect()
}

fn broken(events: &[RealmEvent], kind: PactKind) -> Vec<(HouseId, HouseId)> {
    let pacts = events.iter().filter_map(|e| match &e.what {
        Event::PactBroken { breaker, other, kind: k } if *k == kind => Some((*breaker, *other)),
        _ => None,
    });
    pacts.collect()
}

fn between(p: &Pact, a: HouseId, b: HouseId) -> bool {
    (p.a, p.b) == (a.min(b), a.max(b))
}

// --- trade pacts and embargoes (#1916) ---

#[test]
fn bordering_realms_at_good_standing_open_their_roads() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(diplomacy::TRADE_AT + 5);
    let before = s.tie(a, b);
    assert!((diplomacy::TRADE_AT..60).contains(&before), "good standing short of an alliance: {before}");
    let r = s.run();
    let pacts = made(&r.events, PactKind::Trade);
    let ours: Vec<_> = pacts.iter().filter(|p| between(p, a, b)).collect();
    assert_eq!(ours.len(), 1);
    assert_eq!(ours[0].until_turn, s.state.turn + diplomacy::TRADE_TURNS);
    assert_eq!(ours[0].payer, None);
    for p in &pacts {
        assert!(s.with(|ix| ix.borders(p.a, p.b)), "only neighbours treat");
    }

    s.pact((*ours[0]).clone());
    assert_eq!(s.tie(a, b), before + diplomacy::TRADE_STANDING as i32, "the pact adds to standing");
    assert!(made(&s.run().events, PactKind::Trade).iter().all(|p| !between(p, a, b)), "a standing pact is not remade");
    assert_eq!(far::by_pacts(before, false, false, false, true), Passage::Open);
    assert!(matches!(far::by_pacts(before, false, false, false, false), Passage::Tolled(_)));
}

#[test]
fn cool_realms_do_not_treat_and_a_soured_pact_is_broken_off_without_a_grudge() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(diplomacy::TRADE_AT - 15);
    assert!(made(&s.run().events, PactKind::Trade).is_empty());

    s.standing(-20);
    s.guards(a, 40);
    s.pact(Pact::new(a, b, PactKind::Trade, s.state.turn + 20, false));
    assert!(s.tie(a, b) < diplomacy::TRADE_BREAK);
    let r = s.run();
    assert_eq!(broken(&r.events, PactKind::Trade), vec![(a, b)], "the stronger shuts its roads");
    let grudges = r.events.iter().filter(|e| matches!(e.what, Event::GrudgeSworn { .. })).count();
    assert_eq!(grudges, 0, "shut roads betray nobody");
    assert!(!r.next.pacts.contains_key(&(a, b, PactKind::Trade)));
}

#[test]
fn a_player_house_treats_only_by_its_order() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(diplomacy::TRADE_AT + 5);
    s.state.houses.get_mut(&a).expect("the house").player = true;
    assert!(made(&s.run().events, PactKind::Trade).iter().all(|p| !between(p, a, b)), "never bound without asking");
    let theirs = s.with(|ix| ix.realm(b).expect("a realm").id);
    s.world.orders.push(PlayerOrder { house: a, kind: OrderKind::Treat, target: theirs.v });
    assert_eq!(made(&s.run().events, PactKind::Trade).iter().filter(|p| between(p, a, b)).count(), 1);
}

#[test]
fn a_war_shuts_the_roads_between_its_sides() {
    let mut s = start();
    s.standing(50);
    let pairs = s.neighbours();
    let beside = |h: HouseId| -> Vec<HouseId> {
        pairs.iter().filter_map(|(x, y)| if *x == h { Some(*y) } else if *y == h { Some(*x) } else { None }).collect()
    };
    // A defender with two neighbours: one attacks, the other is the attacker's ally and trades with the defender.
    let able = |h: HouseId| s.with(|ix| ix.culture_of(h).landed && ix.culture_of(h).aggression > 0);
    let found = pairs.iter().flat_map(|(x, y)| [(*x, *y), (*y, *x)]).find_map(|(a, d)| {
        let ally = beside(d).into_iter().find(|o| *o != a)?;
        able(a).then_some((a, d, ally))
    });
    let (a, d, ally) = found.expect("a realm with two neighbours");
    let until = s.state.turn + 40;
    let apart = |(x, y): &&(HouseId, HouseId)| ![a, d, ally].contains(x) && ![a, d, ally].contains(y);
    let bystanders = *pairs.iter().find(apart).expect("two neighbours apart from the war");
    s.pact(Pact::new(a, d, PactKind::Trade, until, false));
    s.pact(Pact::new(bystanders.0, bystanders.1, PactKind::Trade, until, false));
    s.pact(Pact::new(a, ally, PactKind::Alliance, until, false));
    s.pact(Pact::new(ally, d, PactKind::Trade, until, false));
    s.declares(a, d);
    let r = s.run();
    assert!(r.events.iter().any(|e| matches!(e.what, Event::WarDeclared { .. })), "the war is declared");
    let off = broken(&r.events, PactKind::Trade);
    assert!(off.contains(&(a, d)), "the attacker's own pact: {off:?}");
    assert!(off.contains(&(ally, d)), "its ally's pact: {off:?}");
    assert_eq!(off.len(), 2, "each pact is broken off once, and no other: {off:?}");
    assert!(r.next.pacts.contains_key(&(bystanders.0, bystanders.1, PactKind::Trade)));
}

#[test]
fn an_ally_that_stays_out_of_the_war_still_shuts_its_roads() {
    let mut s = start();
    let (ally, enemy) = s.pair(true);
    s.standing(50);
    let third = s.with(|ix| {
        let mut tops = ix.tops().iter().filter_map(|t| ix.house_of(t));
        tops.find(|h| *h != ally && *h != enemy).expect("a third realm")
    });
    assert!(!s.with(|ix| ix.embargoed(ally, enemy)));
    let goal = s.with(|ix| ix.realm(enemy).expect("a realm").id);
    let seats = s.with(|ix| (ix.seat(ix.realm(ally).unwrap()), ix.seat(ix.realm(enemy).unwrap())));
    assert_ne!(s.with(|ix| far::law(ix, seats.0, seats.1)), Passage::Closed);
    s.pact(Pact::new(third, ally, PactKind::Alliance, s.state.turn + 40, false));
    let war = War {
        id: WarId::new(90_000),
        attacker: third,
        defender: enemy,
        allies_a: vec![],
        allies_d: vec![],
        casus: Casus::Hostility,
        goal,
        score: 0,
        start_turn: s.state.turn - 1,
        levy_start_a: 0,
        levy_start_d: 0,
        cause: Cause::GENESIS,
    };
    s.state.wars.insert(war.id, war);
    assert!(s.with(|ix| ix.embargoed(ally, enemy) && ix.embargoed(enemy, ally)));
    assert!(!s.with(|ix| ix.at_war(ally, enemy)));
    assert_eq!(s.with(|ix| far::law(ix, seats.0, seats.1)), Passage::Closed);
    assert!(made(&s.run().events, PactKind::Trade).iter().all(|p| !between(p, ally, enemy)), "no pact across an embargo");
    assert_eq!(far::by_pacts(50, false, false, true, true), Passage::Closed, "an embargo outranks a pact");
    assert_eq!(far::by_pacts(50, false, true, true, false), Passage::Open, "allies stay open");
}

// --- tributaries (#1917) ---

/// A strong realm and a weak neighbour of another people, their border towns standing at `standing`.
fn uneven(standing: i32) -> (Start, HouseId, HouseId) {
    let mut s = start();
    let (strong, weak) = s.pair(false);
    s.standing(standing);
    s.guards(strong, 60);
    s.guards(weak, 0);
    let (ps, pw) = s.with(|ix| (ix.realm_power(strong), ix.realm_power(weak)));
    assert!(pw > 0 && ps >= pw * diplomacy::TRIBUTE_POWER, "{ps} against {pw}");
    (s, strong, weak)
}

/// Over 300 seeds: the seasons the weak realm took to paying, and the claims the strong one gained by its refusal.
fn asked(standing: i32) -> (usize, usize) {
    let (mut s, strong, weak) = uneven(standing);
    let (mut paid, mut claims) = (0, 0);
    for seed in 1..=300 {
        s.config.seed = seed;
        let r = s.run();
        for p in made(&r.events, PactKind::Tribute).into_iter().filter(|p| between(p, strong, weak)) {
            assert_eq!(p.payer, Some(weak), "the weaker pays");
            assert_eq!(p.protector(), Some(strong));
            paid += 1;
        }
        let refused = |e: &&RealmEvent| match &e.what {
            Event::ClaimGained { claim } => claim.kind == ClaimKind::Tribute && claim.house == strong,
            _ => false,
        };
        claims += r.events.iter().filter(refused).count();
    }
    (paid, claims)
}

#[test]
fn a_weak_realm_asked_for_tribute_pays_or_refuses() {
    let (paid, claims) = asked(10);
    assert!(paid > 0 && paid < 60, "asked about one season in twenty: {paid} of 300");
    assert_eq!(claims, 0, "on fair terms it pays");
    let (paid, claims) = asked(diplomacy::TRIBUTE_ACCEPT_AT - 20);
    assert_eq!(paid, 0, "on bad terms it refuses");
    assert!(claims > 0, "and refusing is a reason for war");
}

#[test]
fn realms_of_one_people_or_near_equal_power_ask_no_tribute() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(10);
    s.guards(a, 60);
    s.guards(b, 0);
    let (mut t, c, d) = uneven(10);
    t.guards(d, 40);
    for seed in 1..=300 {
        s.config.seed = seed;
        assert!(made(&s.run().events, PactKind::Tribute).iter().all(|p| !between(p, a, b)), "one people swears fealty");
        t.config.seed = seed;
        assert!(made(&t.run().events, PactKind::Tribute).iter().all(|p| !between(p, c, d)), "near equals pay nothing");
    }
}

#[test]
fn a_tributary_renders_a_tenth_of_its_seats_income_each_season() {
    let (mut s, strong, weak) = uneven(10);
    s.pact(Pact::tribute(weak, strong, s.state.turn + 40));
    let (from, to) = (s.seat(weak), s.seat(strong));
    let income = s.world.towns.iter().find(|t| t.id == from).expect("the seat").income_copper;
    let r = s.run();
    let moved: Vec<i64> = r.events.iter().filter_map(|e| match &e.what {
        Event::TitheMoved { from_town, to_town, copper, .. } if (*from_town, *to_town) == (from, to) => Some(*copper),
        _ => None,
    }).collect();
    assert_eq!(moved, vec![income * diplomacy::TRIBUTE_RATE / 1000]);
    assert!(broken(&r.events, PactKind::Tribute).is_empty());
    assert!(made(&r.events, PactKind::Goodwill).iter().all(|p| !between(p, strong, weak)), "no gift besides");
    assert!(r.next.pacts.contains_key(&(strong.min(weak), strong.max(weak), PactKind::Tribute)));
}

#[test]
fn a_protector_answers_for_its_tributary_and_never_fights_it() {
    let (mut s, strong, weak) = uneven(10);
    s.pact(Pact::tribute(weak, strong, s.state.turn + 40));
    let attacker = s.with(|ix| {
        let mut tops = ix.tops().iter().filter_map(|t| ix.house_of(t));
        let able = |h: &HouseId| *h != strong && *h != weak && ix.culture_of(*h).landed && ix.culture_of(*h).aggression > 0;
        tops.find(able).expect("a third realm that may make war")
    });
    let mut attacked = s.clone();
    attacked.declares(attacker, weak);
    let r = attacked.run();
    let war = r.events.iter().find_map(|e| match &e.what {
        Event::WarDeclared { war } => Some(war),
        _ => None,
    });
    let war = war.expect("the war is declared");
    assert_eq!((war.attacker, war.defender), (attacker, weak));
    assert_eq!(war.allies_d, vec![strong], "the protector joins its tributary's defence");

    s.declares(strong, weak);
    let on_its_own = |e: &RealmEvent| matches!(&e.what, Event::WarDeclared { war } if war.attacker == strong);
    assert!(!s.run().events.iter().any(on_its_own), "no war on one's own tributary");
    assert!(s.with(|ix| ix.protector(weak)) == Some(strong) && s.with(|ix| ix.protector(strong)).is_none());
}

#[test]
fn a_tributary_that_falls_out_or_outgrows_its_protector_stops_paying_and_gives_a_casus() {
    let fallen_out = uneven(diplomacy::TRIBUTE_BREAK - 30);
    let mut outgrown = uneven(10);
    outgrown.0.guards(outgrown.2, 55);
    for (mut s, strong, weak) in [fallen_out, outgrown] {
        s.pact(Pact::tribute(weak, strong, s.state.turn + 40));
        let realm = s.with(|ix| ix.realm(weak).expect("a realm").id);
        let r = s.run();
        assert_eq!(broken(&r.events, PactKind::Tribute), vec![(weak, strong)], "the payer breaks it");
        let claim = r.next.claims.get(&(strong, realm, ClaimKind::Tribute));
        assert_eq!(claim.map(|c| c.strength), Some(1), "the protector holds a claim for it");
        assert!(!r.next.pacts.contains_key(&(strong.min(weak), strong.max(weak), PactKind::Tribute)));
    }
}

// --- gifts (#1918) ---

#[test]
fn a_gift_raises_standing_the_next_season() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(30);
    s.state.houses.get_mut(&a).expect("the house").player = true;   // a player house's gifts are only its own
    let seat = s.seat(b);
    let income = s.world.towns.iter().find(|t| t.id == seat).expect("the seat").income_copper;
    let enough = income * diplomacy::GIFT_NOTICED / 1000;
    assert!(enough >= 2);
    let plain = s.run();
    assert!(made(&plain.events, PactKind::Goodwill).iter().all(|p| !between(p, a, b)));

    s.world.gifts = vec![Gift { from: a, to: b, copper: enough - 1 }];
    assert!(made(&s.run().events, PactKind::Goodwill).is_empty(), "too small for the seat to notice");

    s.world.gifts = vec![Gift { from: a, to: b, copper: enough - 1 }, Gift { from: a, to: b, copper: 1 }];
    let r = s.run();
    let goodwill = made(&r.events, PactKind::Goodwill);
    assert_eq!(goodwill.len(), 1, "two gifts in a season count together, once");
    assert!(between(goodwill[0], a, b));
    assert_eq!(goodwill[0].until_turn, s.state.turn + diplomacy::GOODWILL_TURNS);

    let after = |next: &RealmState| Start { state: next.clone(), ..s.clone() }.tie(a, b);
    assert_eq!(after(&r.next), after(&plain.next) + diplomacy::GOODWILL_STANDING as i32, "standing rises with it");
    assert!(s.world.with_towns(s.world.towns.clone(), s.world.ties.clone()).gifts.is_empty(), "read once");
}

#[test]
fn a_gift_that_never_came_takes_the_goodwill_back() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(30);
    s.state.houses.get_mut(&a).expect("the house").player = true;   // no gift of the realm's own choosing
    let seat = s.seat(b);
    let income = s.world.towns.iter().find(|t| t.id == seat).expect("the seat").income_copper;
    let enough = income * diplomacy::GIFT_NOTICED / 1000;
    let key = (a.min(b), a.max(b), PactKind::Goodwill);

    s.world.gifts = vec![Gift { from: a, to: b, copper: -enough }];
    let r = s.run();
    assert!(broken(&r.events, PactKind::Goodwill).is_empty(), "nothing stood to take back");

    s.world.gifts = vec![];
    s.pact(Pact::new(a, b, PactKind::Goodwill, s.state.turn + diplomacy::GOODWILL_TURNS, false));
    assert!(s.run().next.pacts.contains_key(&key), "goodwill stands while nothing is lost");

    s.world.gifts = vec![Gift { from: a, to: b, copper: -enough }];
    let r = s.run();
    assert_eq!(broken(&r.events, PactKind::Goodwill), vec![(b, a)], "the seat that waited takes it back");
    assert!(!r.next.pacts.contains_key(&key));

    s.world.gifts = vec![Gift { from: a, to: b, copper: -enough }, Gift { from: a, to: b, copper: enough }];
    let r = s.run();
    assert!(broken(&r.events, PactKind::Goodwill).is_empty(), "a gift that did come makes up for the one that did not");
    assert!(r.next.pacts.contains_key(&key));
}

#[test]
fn goodwill_lapses_when_its_seasons_run_out() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(30);
    s.pact(Pact::new(a, b, PactKind::Goodwill, s.state.turn + 1, false));
    assert!(!s.run().next.pacts.contains_key(&(a, b, PactKind::Goodwill)));
}

#[test]
fn a_cool_realm_sends_a_gift_and_the_coin_moves() {
    let mut s = start();
    let (a, b) = s.pair(true);
    s.standing(0);
    s.guards(a, 40);
    let (from, to) = (s.seat(b), s.seat(a));
    let purse = s.world.towns.iter().find(|t| t.id == from).expect("the seat").treasury_copper;
    let mut sent = 0;
    for seed in 1..=300 {
        s.config.seed = seed;
        let r = s.run();
        if !made(&r.events, PactKind::Goodwill).iter().any(|p| between(p, a, b)) {
            continue;
        }
        sent += 1;
        let coin = r.events.iter().find_map(|e| match &e.what {
            Event::TitheMoved { from_town, to_town, copper, .. } if (*from_town, *to_town) == (from, to) => Some(*copper),
            _ => None,
        });
        assert_eq!(coin, Some(purse * diplomacy::GIFT_PURSE / 1000), "the weaker gives a share of its purse");
    }
    assert!(sent > 0 && sent < 90, "about one season in ten: {sent} of 300");

    s.standing(diplomacy::GIFT_BELOW + 15);
    for seed in 1..=100 {
        s.config.seed = seed;
        assert!(made(&s.run().events, PactKind::Goodwill).iter().all(|p| !between(p, a, b)), "friends send none");
    }
}
