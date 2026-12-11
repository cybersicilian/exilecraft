//! A season of trade between towns nobody is near (docs/economy.md § Off-screen, #1920). Each town is one row: its
//! people, purse, stores and what it makes a day. Day by day each town makes its goods, uses them along the demand
//! curve, and trades along its roads the way Commons' `TownTrade` does near players: a unit goes from a town with
//! some to spare above its target to one short of it, when what it is worth at the far end, after the road's loss,
//! beats the asking price by more than the toll; the price is halfway between; the widest gap goes first, up to the
//! road's cargo a day. Coins only move between purses and the toll; goods are only made, used or lost on the road.
//! Pure and deterministic: same rows in, same rows out.

use super::season;
use super::{Kind, demand_share, price_multiplier, target};
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// A good: its id, base price in copper, the units a head goes through a day, and whether it is a need.
#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Good {
    pub id: String,
    pub base: i64,
    pub per_head: f64,
    pub kind: Kind,
    /// Share of the stock that spoils each day (food), none for goods that keep.
    #[serde(default)]
    pub spoil: f64,
    /// Whether people eat it (Commons' food goods): eaten from the stores at the market hour, not bought.
    #[serde(default)]
    pub food: bool,
    /// Twelve monthly yields, Thaw to Hunger, averaging 1, for a good from the land; empty for the same all year.
    #[serde(default)]
    pub season_yield: Vec<f64>,
}

impl Good {
    /// Its yield from the land at a town this month.
    pub fn yield_at(&self, town: &Town) -> f64 {
        season::factor(&self.season_yield, town.month, town.swing)
    }

    /// Today's spoil share at a town: the good's rate scaled by the town's season and keeping rooms.
    pub fn spoil_at(&self, town: &Town) -> f64 {
        (self.spoil * season::spoil_scale(season::season_of(town.month), town.swing) * town.spoil_factor(&self.id))
            .clamp(0.0, 1.0)
    }
}

/// One town as a row.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Town {
    pub id: i32,
    pub people: i32,
    pub treasury: i64,
    pub stock: BTreeMap<String, f64>,
    /// Units the town makes a day of each good: its land's staples and its trades.
    pub makes: BTreeMap<String, f64>,
    /// Units the town goes through a day of each good when that differs from `per_head` × people (its trades,
    /// climate and kinds, as the game reports them); goods not named use `per_head`.
    #[serde(default)]
    pub uses: BTreeMap<String, f64>,
    /// The town's local month (0 Thaw .. 11 Hunger, `LocalSeason.month`), none when not known: the even year.
    #[serde(default)]
    pub month: Option<i32>,
    /// How much of the seasonal swing reaches it (`LocalSeason.swing`).
    #[serde(default = "full_swing")]
    pub swing: f64,
    /// Keep levels by good (#1926): the least stock the town keeps back from trade, set from a Command Post. It sends
    /// only what it holds above both this and its target; goods not named keep their target alone.
    #[serde(default, skip_serializing_if = "BTreeMap::is_empty")]
    pub keeps: BTreeMap<String, f64>,
    /// Spoil multipliers from open keeping rooms (#3305, Commons `RoomVerbs.spoilFactor`): good id or `"*"`.
    #[serde(default, skip_serializing_if = "BTreeMap::is_empty")]
    pub spoil_factors: BTreeMap<String, f64>,
}

fn full_swing() -> f64 {
    1.0
}

/// A road between two towns: the units it carries a day, the share lost on the way, whether goods may go at all,
/// and the toll (thousandths of the price) the realm takes on each unit.
#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Road {
    pub a: i32,
    pub b: i32,
    pub cargo_per_day: f64,
    pub loss: f64,
    pub open: bool,
    pub toll_permille: i64,
}

/// What went one way along a road in the season, for one good.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Shipment {
    pub from: i32,
    pub to: i32,
    pub good: String,
    pub units: i32,
    pub paid: i64,
    pub toll: i64,
}

/// The season's trade: every shipment, and the tolls taken (the realms' to spend).
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct Season {
    pub shipments: Vec<Shipment>,
    pub tolls: i64,
}

impl Town {
    pub fn stock(&self, good: &str) -> f64 {
        self.stock.get(good).copied().unwrap_or(0.0)
    }

    pub fn add(&mut self, good: &str, units: f64) {
        let s = self.stock.entry(good.to_string()).or_insert(0.0);
        *s = (*s + units).max(0.0);
    }

    /// Units of a good the town goes through a day at base price.
    pub fn per_day(&self, g: &Good) -> f64 {
        self.uses.get(&g.id).copied().unwrap_or(g.per_head * f64::from(self.people.max(0)))
    }

    /// The town's target stock of a good.
    pub fn target(&self, g: &Good) -> f64 {
        target(self.uses.get(&g.id).copied().unwrap_or(g.per_head * f64::from(self.people.max(1))))
    }

    /// The stock of a good the town keeps back from trade: its target, or its keep level when that is more.
    pub fn kept(&self, g: &Good) -> f64 {
        self.target(g).max(self.keeps.get(&g.id).copied().unwrap_or(0.0))
    }

    /// Share of its spoil rate a good spoils at here, after any keeping rooms (Commons `RoomVerbs.spoilFactor`).
    pub fn spoil_factor(&self, good: &str) -> f64 {
        let mut f = 1.0_f64;
        if let Some(&v) = self.spoil_factors.get(good) {
            f = f.min(v);
        }
        if let Some(&v) = self.spoil_factors.get("*") {
            f = f.min(v);
        }
        f.max(0.1)
    }

    /// Today's unit price of a good in copper, never below one.
    pub fn price(&self, g: &Good) -> i64 {
        ((g.base as f64) * price_multiplier(self.stock(&g.id), self.target(g))).round().max(1.0) as i64
    }

    /// The day's spoilage and the land's staples, each at this month's rate: the dawn of the off-screen day and the
    /// clock's (`life`).
    pub fn harvest(&mut self, goods: &[Good]) {
        for g in goods {
            let share = g.spoil_at(self);
            if share > 0.0 {
                self.add(&g.id, -self.stock(&g.id) * share);
            }
        }
        for (good, units) in self.makes.clone() {
            let y = goods.iter().find(|g| g.id == good).map_or(1.0, |g| g.yield_at(self));
            self.add(&good, units * y);
        }
    }

    /// One day of spoiling, making and using.
    fn live(&mut self, goods: &[Good]) {
        self.harvest(goods);
        for g in goods {
            let ratio = price_multiplier(self.stock(&g.id), self.target(g));
            let wanted = self.per_day(g) * demand_share(g.kind, ratio);
            let used = wanted.min(self.stock(&g.id));
            self.add(&g.id, -used);
        }
    }
}

/// Runs `days` days of making, using and trade over `towns`, along `roads`, in place.
pub fn season(towns: &mut [Town], roads: &[Road], goods: &[Good], days: u32) -> Season {
    let at: BTreeMap<i32, usize> = towns.iter().enumerate().map(|(i, t)| (t.id, i)).collect();
    let mut tally: BTreeMap<(i32, i32, String), Shipment> = BTreeMap::new();
    let mut tolls = 0;
    // Tolls owed each way along each road, in thousandths of a copper, so a cheap good's toll is not rounded away.
    let mut owed = vec![[0_i64; 2]; roads.len()];
    let start: Vec<Option<i32>> = towns.iter().map(|t| t.month).collect();
    for day in 0..days {
        for (t, m) in towns.iter_mut().zip(&start) {
            t.month = season::later(*m, day);
            t.live(goods);
        }
        for (ri, road) in roads.iter().enumerate().filter(|(_, r)| r.open) {
            let (Some(&a), Some(&b)) = (at.get(&road.a), at.get(&road.b)) else { continue };
            tolls += haul(towns, a, b, road, goods, &mut tally, &mut owed[ri]);
        }
    }
    for (t, m) in towns.iter_mut().zip(&start) {
        t.month = season::later(*m, days);
    }
    Season { shipments: tally.into_values().collect(), tolls }
}

/// A day's orders along one road, sent off rather than delivered: each unit leaves the seller's stores and is paid for
/// now, as in a season's trade, and what survives the road (`units` after its loss) is the cargo of a caravan that
/// arrives later. The buyer's stores don't have it until then.
pub fn dispatch(towns: &mut [Town], a: usize, b: usize, road: &Road, goods: &[Good], owed: &mut [i64; 2]) -> Vec<(Shipment, f64)> {
    let mut tally = BTreeMap::new();
    haul(towns, a, b, road, goods, &mut tally, owed);
    let keep = 1.0 - road.loss.clamp(0.0, 1.0);
    let ida = towns[a].id;
    let at = |id: i32| if ida == id { a } else { b };
    let out: Vec<(Shipment, f64)> = tally.into_values().map(|s| { let cargo = f64::from(s.units) * keep; (s, cargo) }).collect();
    for (s, cargo) in &out {
        let to = at(s.to);
        towns[to].add(&s.good, -cargo); // still on the road
    }
    out
}

/// One unit on offer from one end to the other.
struct Offer {
    good: usize,
    seller: usize,
    buyer: usize,
    price: i64,
    toll_milli: i64,
    gap: i64,
}

/// A day's trade along one road; returns the tolls taken.
fn haul(towns: &mut [Town], a: usize, b: usize, road: &Road, goods: &[Good],
        tally: &mut BTreeMap<(i32, i32, String), Shipment>, owed: &mut [i64; 2]) -> i64 {
    let keep = 1.0 - road.loss.clamp(0.0, 1.0);
    let mut tolls = 0;
    for _ in 0..road.cargo_per_day.max(0.0).floor() as i64 {
        let mut best: Option<Offer> = None;
        for (gi, g) in goods.iter().enumerate() {
            for (s, buyer) in [(a, b), (b, a)] {
                if let Some(o) = offer(towns, gi, g, s, buyer, keep, road.toll_permille) {
                    if best.as_ref().is_none_or(|x| o.gap > x.gap) {
                        best = Some(o);
                    }
                }
            }
        }
        let Some(o) = best else { break };
        let way = usize::from(o.seller != a);
        let before = owed[way] / 1000;
        owed[way] += o.toll_milli;
        let toll = owed[way] / 1000 - before; // whole coppers now due
        let id = goods[o.good].id.clone();
        towns[o.seller].add(&id, -1.0);
        towns[o.buyer].add(&id, keep);
        towns[o.buyer].treasury -= o.price;
        towns[o.seller].treasury += o.price - toll;
        tolls += toll;
        let (from, to) = (towns[o.seller].id, towns[o.buyer].id);
        let row = tally.entry((from, to, id.clone())).or_insert(Shipment { from, to, good: id, units: 0, paid: 0, toll: 0 });
        row.units += 1;
        row.paid += o.price;
        row.toll += toll;
    }
    tolls
}

fn offer(towns: &[Town], gi: usize, g: &Good, s: usize, b: usize, keep: f64, toll_permille: i64) -> Option<Offer> {
    let (seller, buyer) = (&towns[s], &towns[b]);
    let spare = seller.stock(&g.id) - 1.0;
    if spare < 0.0 || spare < seller.kept(g) || buyer.stock(&g.id) >= buyer.target(g) {
        return None; // nothing to spare above its target and keep level, or not short
    }
    let ask = seller.price(g);
    let worth = (buyer.price(g) as f64 * keep).floor() as i64;
    let price = (ask + worth) / 2;
    let toll_milli = price * toll_permille.clamp(0, 1000);
    if worth <= ask || price * 1000 - toll_milli <= ask * 1000 || price > buyer.treasury {
        return None; // no gap worth the road, or the buyer can't pay
    }
    Some(Offer { good: gi, seller: s, buyer: b, price, toll_milli, gap: worth - ask })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn grain() -> Vec<Good> {
        vec![Good { id: "grain".into(), base: 4, per_head: 0.5, kind: Kind::Need, spoil: 0.0, food: false, season_yield: vec![] }]
    }

    fn town(id: i32, makes: f64) -> Town {
        Town {
            id,
            people: 10,
            treasury: 5_000,
            stock: BTreeMap::from([("grain".to_string(), 20.0)]),
            makes: BTreeMap::from([("grain".to_string(), makes)]),
            uses: BTreeMap::new(),
            month: None,
            swing: 1.0,
            keeps: BTreeMap::new(),
            spoil_factors: BTreeMap::new(),
        }
    }

    fn road(open: bool, toll_permille: i64) -> Road {
        Road { a: 1, b: 2, cargo_per_day: 16.0, loss: 0.05, open, toll_permille }
    }

    fn run(open: bool, toll: i64) -> (Vec<Town>, Season) {
        let mut towns = vec![town(1, 15.0), town(2, 0.0)];
        let s = season(&mut towns, &[road(open, toll)], &grain(), 30);
        (towns, s)
    }

    #[test]
    fn an_open_road_feeds_the_hungry_town_and_brings_prices_together() {
        let g = &grain()[0];
        let (open, s) = run(true, 0);
        let (shut, none) = run(false, 0);
        assert!(none.shipments.is_empty());
        assert_eq!(shut[1].price(g), 16, "no road: famine at four times the price");
        assert!(s.shipments.iter().all(|x| x.from == 1 && x.to == 2));
        let gap_open = open[1].price(g) - open[0].price(g);
        let gap_shut = shut[1].price(g) - shut[0].price(g);
        assert!(gap_open < gap_shut, "trade narrows the gap: {gap_open} vs {gap_shut}");
        assert!(open[1].stock("grain") > 0.0);
    }

    #[test]
    fn coins_only_change_hands() {
        let before = 2 * 5_000;
        let (towns, s) = run(true, 120);
        assert!(s.tolls > 0, "a tolled road takes its share");
        assert_eq!(before, towns.iter().map(|t| t.treasury).sum::<i64>() + s.tolls);
    }

    #[test]
    fn a_toll_above_the_gap_stops_the_trade() {
        let (_, s) = run(true, 1000);
        assert!(s.shipments.is_empty());
    }

    #[test]
    fn a_keep_level_holds_back_what_the_road_would_take() {
        let (_, free) = run(true, 0);
        let mut towns = vec![town(1, 15.0), town(2, 0.0)];
        towns[0].keeps.insert("grain".into(), 1_000_000.0);
        let kept = season(&mut towns, &[road(true, 0)], &grain(), 30);
        let sent = |s: &Season| s.shipments.iter().filter(|x| x.from == 1).map(|x| x.units).sum::<i32>();
        assert!(sent(&free) > 0, "with no keep level the surplus goes");
        assert_eq!(sent(&kept), 0, "a town keeping every unit sends none");
    }

    #[test]
    fn the_same_rows_give_the_same_season() {
        assert_eq!(run(true, 50), run(true, 50));
    }

    #[test]
    fn a_dear_want_is_used_sparingly() {
        let wine = Good { id: "drink".into(), base: 8, per_head: 0.1, kind: Kind::Want, spoil: 0.0, food: false, season_yield: vec![] };
        let mut short = Town { id: 1, people: 10, treasury: 0, stock: BTreeMap::from([("drink".into(), 1.0)]), makes: BTreeMap::new(), uses: BTreeMap::new(), month: None, swing: 1.0, keeps: BTreeMap::new(), spoil_factors: BTreeMap::new() };
        short.live(std::slice::from_ref(&wine));
        assert!(short.stock("drink") > 0.5, "four times the price: they drink a quarter of a day's worth");
    }
}
