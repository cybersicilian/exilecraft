//! The economy's curves, the same as Commons' (docs/economy.md): price follows stock against target, and demand bends
//! with price, a need barely and a want a lot. `libs/exile-rules` `economy` holds the Java twins; both test suites read
//! `libs/exile-rules/src/test/resources/economy/curves.txt`, so the towns players stand in and the towns nobody visits
//! price alike. [`trade`] runs a season of trade between towns nobody is near; [`season`] times the land's yield and
//! the stores' spoilage by the town's month; [`price_level`] steps the world's price level at each dawn (#2323);
//! [`links`] grows the links between towns, their builders laying them a day at a time (#2326); [`far`] runs a
//! season of [`trade`] between the realm's far towns under the realms' law on the roads (#1920); [`town`] is a town's
//! day past its market: tier, needs and mood, arrivals, and who leaves for a happier town by [`migrate`] (#2324).

pub mod dawn;
pub mod far;
pub mod famine;
pub mod feeder;
/// Pure settlement rules; no authoritative persistence or player access is wired yet.
pub mod finance;
pub mod keeping;
pub mod life;
pub mod links;
pub mod migrate;
pub mod price_level;
pub mod policy;
pub mod snapshot;
pub mod season;
pub mod steps;
pub mod surface;
pub mod town;
pub mod trade;

/// Exponent, floor and ceiling of the price curve, and the days of use a town wants in store.
pub const EXPONENT: f64 = 0.6;
pub const FLOOR: f64 = 0.25;
pub const CEILING: f64 = 4.0;
pub const TARGET_DAYS: f64 = 4.0;

/// Elasticity and cap of a need and of a want.
pub const NEED_ELASTICITY: f64 = 0.15;
pub const WANT_ELASTICITY: f64 = 1.0;
pub const NEED_CAP: f64 = 1.0;
pub const WANT_CAP: f64 = 1.5;

/// How badly a good is wanted: a need is bought at nearly any price, a want halves when its price doubles.
#[derive(Clone, Copy, Debug, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
pub enum Kind {
    Need,
    Want,
}

/// Multiplier on a good's base value at a stock level: `clamp((target / stock)^0.6, 0.25, 4)`.
pub fn price_multiplier(stock: f64, target: f64) -> f64 {
    if target <= 0.0 {
        return FLOOR; // nobody wants it here
    }
    if stock <= 0.0 {
        return CEILING;
    }
    libm::pow(target / stock, EXPONENT).clamp(FLOOR, CEILING)
}

/// Target stock for a day's use.
pub fn target(per_day: f64) -> f64 {
    per_day.max(0.0) * TARGET_DAYS
}

/// Share of a day's portion taken at a price `ratio` times base.
pub fn demand_share(kind: Kind, ratio: f64) -> f64 {
    let (e, cap) = match kind {
        Kind::Need => (NEED_ELASTICITY, NEED_CAP),
        Kind::Want => (WANT_ELASTICITY, WANT_CAP),
    };
    if !(ratio > 0.0) || !ratio.is_finite() {
        return cap;
    }
    libm::pow(ratio, -e).min(cap)
}

#[cfg(test)]
mod tests {
    use super::*;

    /// The fixture the Java reads too.
    #[test]
    fn curves_match_the_shared_fixture() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/../../exile-rules/src/test/resources/economy/curves.txt");
        let text = std::fs::read_to_string(path).expect("shared fixture");
        let mut checked = 0;
        for line in text.lines().map(str::trim).filter(|l| !l.is_empty() && !l.starts_with('#')) {
            let f: Vec<&str> = line.split_whitespace().collect();
            let num = |i: usize| f[i].parse::<f64>().unwrap();
            let got = match f[0] {
                "price" => price_multiplier(num(1), num(2)),
                _ => demand_share(if f[1] == "need" { Kind::Need } else { Kind::Want }, num(2)),
            };
            assert!((got - num(3)).abs() < 1e-12, "{line}: got {got}");
            checked += 1;
        }
        assert!(checked >= 20);
    }
}
