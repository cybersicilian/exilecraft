//! The world's price level (#2323), ported from Exile Commons `economy/PriceLevel` and `WorldEconomy.day`: one number
//! every town price is multiplied by, following the quantity of money, `P = clamp((M / D)^elasticity, min, max)`,
//! where M is the coin in circulation and D what the economy holds without prices rising. The level closes `drift` of
//! the gap to that target each dawn, in log terms, so inflation is felt over days. The economy's database steps it at
//! its own dawn from its own towns (treasuries, purses, people by tier); the game sends only what its rows don't hold
//! ([`Inflation`]: the tuning, each tier's spend a head, and the coin and reserve outside the towns).

use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// The tuning and the game's part of the census (Commons `EconomyExport.inflation`).
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Inflation {
    pub elasticity: f64,
    pub min: f64,
    pub max: f64,
    pub drift: f64,
    /// Days of spending a town holds in coin without prices rising.
    pub hold_days: f64,
    /// Copper a townsperson of each tier (lower case, as the towns' rows have it) spends a day at base prices.
    pub spend: BTreeMap<String, f64>,
    /// Coin outside the towns' rows (players' Ledger accounts, players' purses seen within the active window), and
    /// the reserve those players are expected to hold.
    pub money: f64,
    pub demand: f64,
}

impl Default for Inflation {
    /// Commons `PriceLevel.Params.DEFAULTS`, with no spend and no players.
    fn default() -> Self {
        Inflation {
            elasticity: 0.5, min: 0.8, max: 4.0, drift: 0.1, hold_days: 30.0, spend: BTreeMap::new(), money: 0.0,
            demand: 0.0,
        }
    }
}

/// What a dawn's step found (Commons `WorldEconomy.Report`).
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Report {
    pub money: f64,
    pub demand: f64,
    pub target: f64,
    pub level: f64,
    pub inflation: f64,
}

impl Inflation {
    /// The coin and demand of the towns, each as (tier, people, coin in its treasury and purses), with the game's part.
    pub fn census<'a>(&self, towns: impl IntoIterator<Item = (&'a str, i32, i64)>) -> (f64, f64) {
        let (mut money, mut demand) = (self.money, self.demand);
        for (tier, people, coin) in towns {
            money += coin as f64;
            demand += f64::from(people.max(0)) * self.spend.get(tier).copied().unwrap_or(0.0) * self.hold_days;
        }
        (money, demand)
    }

    /// The level prices settle at for this much money against this much demand.
    pub fn target(&self, money: f64, demand: f64) -> f64 {
        if demand <= 0.0 {
            return 1.0;
        }
        let ratio = money.max(0.0) / demand;
        let t = if ratio <= 0.0 { self.min } else { libm::pow(ratio, self.elasticity) };
        self.clamp(t)
    }

    /// One dawn's move: the level closes `drift` of the gap to the target, in log terms.
    pub fn step(&self, current: f64, target: f64) -> f64 {
        let now = if current > 0.0 { current } else { 1.0 };
        self.clamp(libm::exp(libm::log(now) + self.drift * (libm::log(target) - libm::log(now))))
    }

    /// One dawn on this census.
    pub fn day(&self, level: f64, money: f64, demand: f64) -> Report {
        let target = self.target(money, demand);
        let next = self.step(level, target);
        let before = if level > 0.0 { level } else { 1.0 };
        Report { money: money.round(), demand, target, level: next, inflation: next / before - 1.0 }
    }

    fn clamp(&self, v: f64) -> f64 {
        v.min(self.max).max(self.min)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Thirty days of a fixture economy from the Java (`WorldEconomy.day` on `PriceLevel.Params.DEFAULTS`, two players,
    /// one of them gone after day 3): the towns' money and demand, the players' money and demand, the target and the
    /// level after the day's step.
    const JAVA: &[(f64, f64, f64, f64, f64, f64)] = &[
        (107919.0, 253000.5, 941000.0, 5072144.216288361, 0.8, 0.9779327685429285),
        (131676.0, 256001.0, 942000.0, 5072144.216288361, 0.8, 0.9584889214782727),
        (171271.0, 259001.5, 943000.0, 5072144.216288361, 0.8, 0.9413202174799876),
        (226704.0, 262002.0, 944000.0, 5072144.216288361, 0.8, 0.9261314800714696),
        (297975.0, 265002.5, 945000.0, 5072144.216288361, 0.8, 0.9126712720884467),
        (385084.0, 268003.0, 946000.0, 5072144.216288361, 0.8, 0.9007244281548928),
        (488031.0, 271003.5, 947000.0, 5072144.216288361, 0.8, 0.8901060353894577),
        (606816.0, 274004.0, 948000.0, 5072144.216288361, 0.8, 0.8806565506982995),
        (741439.0, 277004.5, 949000.0, 5072144.216288361, 0.8, 0.872237815946177),
        (891900.0, 280005.0, 950000.0, 5072144.216288361, 0.8, 0.8647297869136203),
        (1058199.0, 283005.5, 951000.0, 5072144.216288361, 0.8, 0.8580278331404789),
        (1240336.0, 286006.0, 952000.0, 5072144.216288361, 0.8, 0.8520404970378836),
        (1438311.0, 289006.5, 953000.0, 5072144.216288361, 0.8, 0.8466876245619047),
        (1652124.0, 292007.0, 954000.0, 5072144.216288361, 0.8, 0.8418987981339603),
        (1881775.0, 295007.5, 955000.0, 5072144.216288361, 0.8, 0.8376120167240664),
        (2127264.0, 298008.0, 956000.0, 5072144.216288361, 0.8, 0.8337725790876686),
        (2388591.0, 301008.5, 957000.0, 5072144.216288361, 0.8, 0.8303321348124788),
        (2665756.0, 304009.0, 958000.0, 5072144.216288361, 0.8210009413537074, 0.8293942627671144),
        (2958759.0, 307009.5, 959000.0, 5072144.216288361, 0.8534181618751219, 0.831765901337088),
        (3267600.0, 310010.0, 960000.0, 5072144.216288361, 0.8862757691767903, 0.8370625047206213),
        (3592279.0, 313010.5, 961000.0, 5072144.216288361, 0.9195239355679452, 0.8449643843626359),
        (3932796.0, 316011.0, 962000.0, 5072144.216288361, 0.9531192681143222, 0.8552031427766835),
        (4289151.0, 319011.5, 963000.0, 5072144.216288361, 0.9870238884199536, 0.8675512217874407),
        (4661344.0, 322012.0, 964000.0, 5072144.216288361, 1.0212046483017159, 0.8818138008261499),
        (5049375.0, 325012.5, 965000.0, 5072144.216288361, 1.0556324628131486, 0.897822481690532),
        (5453244.0, 328013.0, 966000.0, 5072144.216288361, 1.0902817436377608, 0.9154303407165141),
        (5872951.0, 331013.5, 967000.0, 5072144.216288361, 1.1251299177840954, 0.9345080342481559),
        (6308496.0, 334014.0, 968000.0, 5072144.216288361, 1.1601570184819492, 0.9549407201201513),
        (6759879.0, 337014.5, 969000.0, 5072144.216288361, 1.195345337044122, 0.976625614576245),
        (7227100.0, 340015.0, 970000.0, 5072144.216288361, 1.2306791261460588, 0.9994700462426548),
    ];

    fn close(a: f64, b: f64) -> bool {
        (a - b).abs() <= 1e-12 * b.abs().max(1.0)
    }

    #[test]
    fn thirty_days_match_the_javas_price_level() {
        let mut level = 1.0;
        for (day, &(town_money, town_demand, money, demand, target, after)) in JAVA.iter().enumerate() {
            let inflation = Inflation { money, demand, ..Inflation::default() };
            let (m, d) = (town_money + inflation.money, town_demand + inflation.demand);
            let r = inflation.day(level, m, d);
            assert!(close(r.target, target), "day {}: target {} against the Java's {target}", day + 1, r.target);
            assert!(close(r.level, after), "day {}: level {} against the Java's {after}", day + 1, r.level);
            level = r.level;
        }
    }

    #[test]
    fn the_census_counts_the_towns_rows_and_the_games_part() {
        let inflation = Inflation {
            spend: BTreeMap::from([("village".into(), 12.5), ("town".into(), 20.0)]), money: 1_000.0, demand: 50.0,
            ..Inflation::default()
        };
        let (money, demand) = inflation.census([("village", 10, 300), ("town", 4, 700), ("hamlet", 3, 5)]);
        assert_eq!(money, 2_005.0);
        assert_eq!(demand, 50.0 + (10.0 * 12.5 + 4.0 * 20.0) * 30.0, "a tier with no spend wants nothing");
        assert_eq!(inflation.target(5.0, 0.0), 1.0, "no demand: base prices");
        assert_eq!(inflation.target(0.0, 10.0), inflation.min);
        assert_eq!(inflation.step(-1.0, 4.0), inflation.step(1.0, 4.0), "a broken level starts from base");
    }
}
