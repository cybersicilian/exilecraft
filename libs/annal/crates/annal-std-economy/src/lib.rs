//! Economy, a tier-4 standard pack with no setting: the curves of `libs/exile-sim/rules` `econ` (Commons' economy) in
//! integers. A market holds a stock of each good; a season's price is the good's base times a multiplier that rises
//! as stock falls short of what the people want, `clamp((target / stock)^(3/5), 1/4, 4)`, found exactly by a binary
//! search on integers; what they buy bends with the price, a need barely (`price^(-1/7)`, Commons' 0.15 as a
//! seventh) and a want a lot (`1 / price`, up to half again). Goods come in from outside as `economy.supplied` (a
//! factory line's boundary flow, written by `manifold-annal`); every price is an `economy.priced` event whose causes
//! include the supplies that moved it. Loans between holders are lent, then repaid or defaulted on.
//!
//! Laws (draft, T4): a multiplier stays within 250 and 4,000 thousandths; never more is sold than was in stock; a
//! loan is closed once, by repayment or by default.
#![forbid(unsafe_code)]

use annal_det::{Hash, Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use std::collections::BTreeMap;

pub const PRICED: u32 = 2000;
pub const SUPPLIED: u32 = 2001;
pub const LENT: u32 = 2002;
pub const REPAID: u32 = 2003;
pub const DEFAULTED: u32 = 2004;

pub const MARKET: u32 = 1;
pub const GOOD: u32 = 2;
pub const SOURCE: u32 = 3;
pub const LENDER: u32 = 4;
pub const BORROWER: u32 = 5;

/// Thousandths: the multiplier's unit and a share's.
pub const MILLI: u64 = 1_000;
pub const FLOOR: u64 = 250;
pub const CEILING: u64 = 4_000;
/// The most of a day's portion a want is bought at when cheap.
pub const WANT_CAP: u64 = 1_500;

pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(PRICED, "economy.priced", &[(MARKET, "market"), (GOOD, "good")]),
        Kind::new(SUPPLIED, "economy.supplied", &[(MARKET, "market"), (GOOD, "good"), (SOURCE, "source")]),
        Kind::new(LENT, "economy.lent", &[(LENDER, "lender"), (BORROWER, "borrower")]),
        Kind::new(REPAID, "economy.repaid", &[(LENDER, "lender"), (BORROWER, "borrower")]),
        Kind::new(DEFAULTED, "economy.defaulted", &[(LENDER, "lender"), (BORROWER, "borrower")]),
    ]
}

/// Scales two counts down together until both fit in a million, keeping their ratio to within a millionth.
fn fit(a: u64, b: u64) -> (u128, u128) {
    let k = (a.max(b) / 1_000_000).max(1);
    (u128::from(a / k), u128::from(b / k))
}

/// The price multiplier, in thousandths, of a good with `stock` against a `target`.
pub fn multiplier(stock: u64, target: u64) -> u64 {
    if target == 0 {
        return FLOOR; // nobody wants it here
    }
    if stock == 0 {
        return CEILING;
    }
    let (s, t) = fit(stock, target);
    if s == 0 {
        return CEILING;
    }
    if t == 0 {
        return FLOOR;
    }
    // The largest m with (m / 1000)^5 <= (t / s)^3, that is m^5 s^3 <= 1000^5 t^3.
    let ok = |m: u64| u128::from(m).pow(5) * s.pow(3) <= 1_000_000_000_000_000u128 * t.pow(3);
    let (mut lo, mut hi) = (FLOOR, CEILING);
    if !ok(lo) {
        return FLOOR;
    }
    while lo < hi {
        let mid = (lo + hi).div_ceil(2);
        if ok(mid) { lo = mid } else { hi = mid - 1 }
    }
    lo
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Want {
    /// Bought at nearly any price.
    Need,
    /// Bought less as it costs more.
    Want,
}

/// The share of a portion bought at a multiplier `m`, in thousandths.
pub fn share(want: Want, m: u64) -> u64 {
    let m = m.max(1);
    match want {
        // The largest s with (s / 1000)^7 (m / 1000) <= 1, that is s^7 m <= 1000^8.
        Want::Need => {
            let ok = |s: u64| u128::from(s).pow(7) * u128::from(m) <= 1_000_000_000_000_000_000_000_000u128;
            let (mut lo, mut hi) = (0, MILLI);
            while lo < hi {
                let mid = (lo + hi).div_ceil(2);
                if ok(mid) { lo = mid } else { hi = mid - 1 }
            }
            lo
        }
        Want::Want => (MILLI * MILLI / m).min(WANT_CAP),
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Good {
    pub id: u32,
    /// Copper at a multiplier of one.
    pub base: u64,
    pub want: Want,
    /// Thousandths of a unit a person takes a season at base price.
    pub per_head: u64,
}

/// A season's trade in one good.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Sale {
    pub good: u32,
    /// Copper a unit this season.
    pub price: u64,
    pub sold: u64,
    pub stock: u64,
}

/// A market: what it holds of each good.
#[derive(Clone, Debug, PartialEq, Eq, Default)]
pub struct Market {
    pub stock: BTreeMap<u32, u64>,
}

impl Market {
    pub fn supply(&mut self, good: u32, amount: u64) {
        *self.stock.entry(good).or_default() += amount;
    }

    /// One season for `people`: each good is priced from its stock, bought, and a tenth of what is left spoils.
    pub fn season(&mut self, goods: &[Good], people: u64) -> Vec<Sale> {
        goods
            .iter()
            .map(|g| {
                let stock = self.stock.entry(g.id).or_default();
                let portion = people * g.per_head / MILLI;
                let m = multiplier(*stock, portion);
                let sold = (portion * share(g.want, m) / MILLI).min(*stock);
                *stock -= sold;
                *stock -= *stock / 10;
                Sale { good: g.id, price: g.base * m / MILLI, sold, stock: *stock }
            })
            .collect()
    }
}

fn int(n: u64) -> Value {
    Value::Int(n as i64)
}

/// A season's price of one good at a market, caused by what moved it (the supplies, the census).
pub fn priced(schema: &Schema, lane: &mut Lane, time: u32, market: u64, sale: &Sale, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    let body = Value::List(vec![int(sale.price), int(sale.sold), int(sale.stock)]);
    Ok(lane.propose(Proposal::new(PRICED, time, vec![(MARKET, market), (GOOD, u64::from(sale.good))], causes, schema.write(PRICED, body)?)))
}

/// Goods reaching a market from a source outside it (a factory line, a caravan).
pub fn supplied(schema: &Schema, lane: &mut Lane, time: u32, market: u64, good: u32, source: u64, amount: u64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    Ok(lane.propose(Proposal::new(SUPPLIED, time, vec![(MARKET, market), (GOOD, u64::from(good)), (SOURCE, source)], causes, schema.write(SUPPLIED, Value::List(vec![int(amount)]))?)))
}

/// A loan: what is owed at `due`, and the event that made it.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Loan {
    pub lender: u64,
    pub borrower: u64,
    pub owed: u64,
    pub due: u32,
    pub made: Cause,
}

/// Lends `amount`, to be paid back with a fifth more by `due`.
pub fn lend(schema: &Schema, lane: &mut Lane, time: u32, lender: u64, borrower: u64, amount: u64, due: u32, causes: Vec<Cause>) -> Result<Loan, SchemaError> {
    let owed = amount + amount / 5;
    let made = lane.propose(Proposal::new(LENT, time, vec![(LENDER, lender), (BORROWER, borrower)], causes, schema.write(LENT, Value::List(vec![int(amount), int(owed), int(u64::from(due))]))?));
    Ok(Loan { lender, borrower, owed, due, made })
}

/// Closes a loan: repaid if `can_pay`, else defaulted. The event's first cause is the loan.
pub fn settle(schema: &Schema, lane: &mut Lane, time: u32, loan: &Loan, can_pay: bool, also: Vec<Cause>) -> Result<Cause, SchemaError> {
    let kind = if can_pay { REPAID } else { DEFAULTED };
    let mut causes = vec![loan.made];
    causes.extend(also);
    Ok(lane.propose(Proposal::new(kind, time, vec![(LENDER, loan.lender), (BORROWER, loan.borrower)], causes, schema.write(kind, Value::List(vec![int(loan.owed)]))?)))
}

/// Two goods the vectors and the slice trade: grain, a need, and tools, a want.
pub fn sample_goods() -> [Good; 2] {
    [Good { id: 1, base: 4, want: Want::Need, per_head: 1_000 }, Good { id: 2, base: 30, want: Want::Want, per_head: 50 }]
}

/// The pack's vectors: the curves at seeded points, then forty seeded markets over forty seasons.
pub fn vectors() -> String {
    let mut out = String::new();
    let s = Stream::new(0xEC09, 0);
    for i in 0..200u64 {
        let (stock, target) = (s.below(2 * i, 100_000), s.below(2 * i + 1, 100_000));
        let m = multiplier(stock, target);
        out.push_str(&format!("curve {stock} {target} {m} {} {}\n", share(Want::Need, m), share(Want::Want, m)));
    }
    let goods = sample_goods();
    for case in 0..40u64 {
        let c = s.child(case);
        let mut market = Market::default();
        let people = 20 + c.below(0, 800);
        for season in 0..40u64 {
            for g in &goods {
                market.supply(g.id, c.below(100 + season * 2 + u64::from(g.id), 1 + people * g.per_head / 700));
            }
            for sale in market.season(&goods, people) {
                if season % 8 == 7 {
                    out.push_str(&format!("{case} {season} {} {} {} {}\n", sale.good, sale.price, sale.sold, sale.stock));
                }
            }
        }
    }
    out
}

pub fn vectors_digest() -> Hash {
    Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_curves_follow_commons() {
        assert_eq!(multiplier(100, 100), 1_000);
        assert_eq!(multiplier(0, 5), CEILING);
        assert_eq!(multiplier(5, 0), FLOOR);
        // (1/2)^0.6 = 0.6598 and 2^0.6 = 1.5157: within a thousandth, rounded down.
        assert_eq!(multiplier(200, 100), 659);
        assert_eq!(multiplier(100, 200), 1_515);
        assert_eq!(multiplier(1, 1_000_000), CEILING);
        assert_eq!(multiplier(10_000_000_000, 10_000_000_000), 1_000, "large counts scale");
        // Need: 2^(-1/7) = 0.9057; want: half at twice the price, capped when cheap.
        assert_eq!(share(Want::Need, 2_000), 905);
        assert_eq!(share(Want::Want, 2_000), 500);
        assert_eq!(share(Want::Want, 250), WANT_CAP);
        for stock in (0..5_000).step_by(37) {
            let m = multiplier(stock, 1_000);
            assert!((FLOOR..=CEILING).contains(&m));
            assert!(m >= multiplier(stock + 37, 1_000), "a fuller market is never dearer");
        }
    }

    #[test]
    fn a_market_never_sells_what_it_lacks_and_scarcity_raises_the_price() {
        let goods = sample_goods();
        let mut market = Market::default();
        market.supply(1, 30);
        let sale = market.season(&goods, 100)[0];
        assert_eq!(sale.sold, 30, "a need is bought out");
        assert!(sale.price > goods[0].base);
        let mut full = Market::default();
        full.supply(1, 1_000);
        let cheap = full.season(&goods, 100)[0];
        assert!(cheap.price < sale.price && cheap.sold <= 100);
    }

    #[test]
    fn the_vectors_hold() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/vectors.txt");
        let now = vectors();
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(path, &now).unwrap();
        }
        assert_eq!(std::fs::read_to_string(path).expect("vectors.txt (bless with ANNAL_BLESS=1)"), now);
    }
}
