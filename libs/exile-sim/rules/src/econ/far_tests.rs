use super::*;
use crate::realm::history::towns::town;
use crate::realm::ids::TownId;

const SEED: i64 = 1920;

/// Two far towns on neighbouring land: a fat one and one in famine, its people as many and its purse as deep.
fn pair() -> (Vec<TownView>, Vec<TieView>) {
    let fat = town(TownId::new(1), LandId::new(1), 20, 5_000, FED);
    let hungry = town(TownId::new(2), LandId::new(2), 20, 5_000, 450);
    (vec![fat, hungry], vec![TieView { a: TownId::new(1), b: TownId::new(2), standing: 0 }])
}

/// `seasons` seasons of trade between the pair under one law; the fat town's land grows half again what it eats.
fn run(law: Passage, seasons: u32) -> Vec<Town> {
    let (views, ties) = pair();
    let mut kept: Vec<Town> = vec![];
    for _ in 0..seasons {
        let mut towns = rows(&views, &kept, SEED);
        towns[0].makes.insert("grain".into(), 15.0);
        let roads = roads(&ties, &views, &towns, |_, _| law, |_, _| 1);
        trade::season(&mut towns, &roads, &goods(), DAYS);
        kept = towns;
    }
    kept
}

fn price(t: &Town) -> i64 {
    t.price(&goods()[0])
}

#[test]
fn the_law_follows_standing_war_and_alliance() {
    assert_eq!(toll(FREE_AT), 0);
    assert_eq!(toll(0), 120);
    assert_eq!(toll(-100), MOST);
    assert_eq!(by_standing(80, false, false), Passage::Open);
    assert_eq!(by_standing(0, false, false), Passage::Tolled(120));
    assert_eq!(by_standing(EMBARGO_AT, false, false), Passage::Closed, "an embargo");
    assert_eq!(by_standing(90, true, false), Passage::Closed, "war shuts the border whatever the standing");
    assert_eq!(by_standing(-80, false, true), Passage::Open, "allies trade freely");
}

#[test]
fn open_law_brings_a_famines_prices_together() {
    let open = run(Passage::Open, 3);
    let shut = run(Passage::Closed, 3);
    let gap = |t: &[Town]| price(&t[1]) - price(&t[0]);
    assert!(gap(&open) < gap(&shut), "open roads narrow the gap: {} vs {}", gap(&open), gap(&shut));
    assert!(price(&shut[1]) > price(&shut[0]), "barred, the famine's grain stays dear");
}

#[test]
fn a_famine_shows_in_purses() {
    let open = run(Passage::Open, 3);
    let shut = run(Passage::Closed, 3);
    assert!(open[1].treasury < shut[1].treasury, "the hungry town pays its neighbour for grain");
    assert!(open[0].treasury > shut[0].treasury, "and the fat town is the richer for it");
    assert_eq!(open.iter().map(|t| t.treasury).sum::<i64>(), 10_000, "coin only changes hands on a toll-free road");
}

#[test]
fn a_toll_takes_its_share() {
    let tolled = run(Passage::Tolled(MOST), 3);
    let open = run(Passage::Open, 3);
    assert!(tolled.iter().map(|t| t.treasury).sum::<i64>() < 10_000, "the realm's toll leaves the towns' purses");
    assert!(price(&tolled[1]) >= price(&open[1]), "and the famine's grain is no cheaper for it");
}

#[test]
fn stores_carry_from_season_to_season_and_razed_towns_drop_out() {
    let (views, _) = pair();
    let first = rows(&views, &[], SEED);
    assert!(first.iter().all(|t| t.stock("grain") > 0.0), "a new town starts with its target in store");
    let mut kept = first.clone();
    kept[1].stock.insert("grain".into(), 1.0);
    kept[1].treasury = 7;
    let next = rows(&views[1..], &kept, SEED);
    assert_eq!(next.len(), 1, "the first town is gone from the records");
    assert_eq!((next[0].stock("grain"), next[0].treasury), (1.0, 7), "last season's stores and purse");
    let good_year = 0.5 * 20.0 * fertility(SEED, LandId::new(2));
    assert!(next[0].makes["grain"] < good_year * 0.5, "a famine halves the land's grain");
}

#[test]
fn the_same_records_give_the_same_trade() {
    assert_eq!(run(Passage::Tolled(40), 2), run(Passage::Tolled(40), 2));
}
