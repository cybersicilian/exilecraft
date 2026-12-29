//! Links between towns, grown by their own builders (#2326), ported from Exile Commons `town/Transport`: trails wear
//! in, builders lay roads from their town's stone, river and sea lanes open with no building, and cities with stations
//! lay train lines from ingots and parts. Each kind reaches further, carries more and loses less. The economy's
//! database plans and builds every link of the towns it runs at each dawn; the game opens links (which pairs, their
//! length along the ground, realm roads) and paves the road the database has laid so far (`RoadWorks`).

use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};

/// Settlement tiers, smallest first (Commons `economy/Tier`), as the towns' rows name them.
pub const TIERS: [&str; 4] = ["hamlet", "village", "town", "city"];

fn tier(name: &str) -> usize {
    TIERS.iter().position(|t| t.eq_ignore_ascii_case(name)).unwrap_or(0)
}

/// A kind of link, from worst to best.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Kind {
    Trail,
    Road,
    River,
    Train,
}

/// What a kind needs and does (Commons `Transport.Kind`'s table).
pub struct Spec {
    pub min_tier: usize,
    pub min_act: i32,
    /// A building both towns must have.
    pub feature: Option<&'static str>,
    pub range: f64,
    pub cargo_per_day: f64,
    pub loss: f64,
    /// Blocks one builder lays a day; 0: nothing to build.
    pub blocks_per_builder_day: f64,
    /// Units of each good one block takes.
    pub materials: &'static [(&'static str, f64)],
}

impl Kind {
    pub const ALL: [Kind; 4] = [Kind::Trail, Kind::Road, Kind::River, Kind::Train];

    pub fn spec(self) -> Spec {
        match self {
            Kind::Trail => Spec {
                min_tier: 0, min_act: 0, feature: None, range: 384.0, cargo_per_day: 8.0, loss: 0.15,
                blocks_per_builder_day: 0.0, materials: &[],
            },
            Kind::Road => Spec {
                min_tier: 1, min_act: 0, feature: None, range: 768.0, cargo_per_day: 32.0, loss: 0.05,
                blocks_per_builder_day: 24.0, materials: &[("stone", 0.5)],
            },
            Kind::River => Spec {
                min_tier: 1, min_act: 0, feature: Some("dock"), range: 1024.0, cargo_per_day: 48.0, loss: 0.05,
                blocks_per_builder_day: 0.0, materials: &[],
            },
            Kind::Train => Spec {
                min_tier: 3, min_act: 5, feature: Some("train_station"), range: 4096.0, cargo_per_day: 256.0,
                loss: 0.0, blocks_per_builder_day: 12.0, materials: &[("ingots", 0.25), ("create_parts", 0.02)],
            },
        }
    }

    /// The kind a row names; a rail link is a road (towns lay no rails since 2026-12-01).
    pub fn of(name: &str) -> Option<Kind> {
        Some(match name.to_ascii_lowercase().as_str() {
            "trail" => Kind::Trail,
            "road" | "rail" => Kind::Road,
            "river" => Kind::River,
            "train" => Kind::Train,
            _ => return None,
        })
    }

    /// Its rank, trail 0 to train 3 (Commons `Transport.Kind.ordinal`), and the kind of a rank.
    pub fn rank(self) -> i32 {
        self as i32
    }

    pub fn at(rank: i32) -> Option<Kind> {
        usize::try_from(rank).ok().and_then(|i| Kind::ALL.get(i).copied())
    }

    pub fn name(self) -> &'static str {
        match self {
            Kind::Trail => "trail",
            Kind::Road => "road",
            Kind::River => "river",
            Kind::Train => "train",
        }
    }
}

/// What the towns at each end can do (Commons `Transport.Ends`).
#[derive(Clone, Debug, Default)]
pub struct Ends {
    pub tier_a: String,
    pub features_a: BTreeSet<String>,
    pub tier_b: String,
    pub features_b: BTreeSet<String>,
    pub act: i32,
    pub river_connects: bool,
}

impl Ends {
    fn allows(&self, k: Kind) -> bool {
        if k == Kind::River && !self.river_connects {
            return false;
        }
        self.grown(k) && k.spec().feature.is_none_or(|f| self.features_a.contains(f) && self.features_b.contains(f))
    }

    /// Both towns big enough, and the act far enough on, for this kind (buildings aside).
    fn grown(&self, k: Kind) -> bool {
        let s = k.spec();
        tier(&self.tier_a).min(tier(&self.tier_b)) >= s.min_tier && self.act >= s.min_act
    }
}

/// One link's growth (Commons `Transport.Link`, the fields the plan and the builders change).
#[derive(Clone, Debug, PartialEq)]
pub struct Link {
    /// Length along the way, in blocks.
    pub length: f64,
    /// The best kind finished end to end, and the kind under construction with the blocks of it laid from town a.
    pub built: Kind,
    pub building: Option<Kind>,
    pub laid: f64,
    /// A realm road: built whatever its length, and in range the whole way once a road.
    pub trunk: bool,
    /// A sea lane: boats only, never paved.
    pub sea: bool,
}

/// Ground distance to link length: roads wind (Commons `Transport.DETOUR`).
pub const DETOUR: f64 = 1.2;

impl Link {
    /// A fresh trail between two towns `straight` blocks apart, or none when no kind the towns could have reaches
    /// that far (`Transport.open`).
    pub fn open(straight: f64, ends: &Ends) -> Option<Link> {
        let link = Link {
            length: (straight * DETOUR).round(), built: Kind::Trail, building: None, laid: 0.0, trunk: false, sea: false,
        };
        (link.length <= link.best(ends).spec().range).then_some(link)
    }

    /// A realm road `straight` blocks long: opened whatever the distance (`Transport.trunk`).
    pub fn realm_road(straight: f64) -> Link {
        Link { length: (straight * DETOUR).round(), trunk: true, ..Link::open_unchecked() }
    }

    fn open_unchecked() -> Link {
        Link { length: 0.0, built: Kind::Trail, building: None, laid: 0.0, trunk: false, sea: false }
    }

    /// A realm road the realm no longer wants that nothing was done on: still a trail, none begun, and out of reach
    /// of any kind the towns could have (`Transport.idle`; `kept` is the game's charted or owed flag). It can be dropped.
    pub fn idle(&self, ends: &Ends, kept: bool) -> bool {
        if self.trunk || kept || self.built != Kind::Trail || self.building.is_some() {
            return false;
        }
        self.length > self.best(ends).spec().range
    }

    /// Carries trade at all.
    pub fn in_range(&self) -> bool {
        self.length <= self.built.spec().range || (self.trunk && self.built >= Kind::Road)
    }

    fn spans(&self, k: Kind) -> bool {
        self.trunk || self.length <= k.spec().range
    }

    /// Commons TownLinks: the inward town supplies a feeder. An old link can have its hamlet first.
    pub fn built_from_b(&self, ends: &Ends) -> bool {
        self.trunk && tier(&ends.tier_a) == 0 && tier(&ends.tier_b) > 0
    }

    fn allows(&self, ends: &Ends, k: Kind) -> bool {
        // A village can pave or run a ferry all the way to a hamlet. Stations still need both actual towns.
        if self.trunk && k == (if self.sea { Kind::River } else { Kind::Road }) {
            let builder = if self.built_from_b(ends) { &ends.tier_b } else { &ends.tier_a };
            return tier(builder) >= k.spec().min_tier && ends.act >= k.spec().min_act;
        }
        if !self.sea {
            return ends.allows(k);
        }
        k == Kind::River && ends.grown(k)
    }

    /// The best kind the towns could have, or the one built if that is better.
    pub fn best(&self, ends: &Ends) -> Kind {
        let mut best = self.built;
        for k in Kind::ALL {
            if k > best && self.allows(ends, k) && self.spans(k) {
                best = k;
            }
        }
        best
    }

    /// The day's plan: start building the best kind the towns can now have; a kind that needs no building opens now.
    pub fn plan(&mut self, ends: &Ends) {
        if self.sea && self.building.is_some() {
            self.building = None;
            self.laid = 0.0;
        }
        let target = self.best(ends);
        if target == self.built || Some(target) == self.building {
            return;
        }
        if target.spec().blocks_per_builder_day <= 0.0 {
            self.built = target;
            self.building = None;
        } else {
            self.building = Some(target);
        }
        self.laid = 0.0;
    }

    /// A day of building by `builders` from `stock` (town a's stores, taken from); the blocks laid.
    pub fn build(&mut self, builders: i32, stock: &mut BTreeMap<String, f64>) -> f64 {
        let Some(k) = self.building.filter(|_| builders > 0) else { return 0.0 };
        let s = k.spec();
        let mut blocks = (f64::from(builders) * s.blocks_per_builder_day * 1.0).min(self.length - self.laid);
        for &(good, per) in s.materials {
            if per > 0.0 {
                blocks = blocks.min(stock.get(good).copied().unwrap_or(0.0) / per);
            }
        }
        if blocks <= 0.0 {
            return 0.0;
        }
        for &(good, per) in s.materials {
            let left = stock.get(good).copied().unwrap_or(0.0) + -blocks * per;
            stock.insert(good.to_string(), left.max(0.0));
        }
        self.laid += blocks;
        if self.laid >= self.length {
            self.built = k;
            self.building = None;
            self.laid = 0.0;
        }
        blocks
    }

    /// One day on a link (`Transport.day`): plan, then town a's builders lay it.
    pub fn day(&mut self, ends: &Ends, builders: i32, stock: &mut BTreeMap<String, f64>) -> f64 {
        self.plan(ends);
        self.build(builders, stock)
    }
}

/// Hands on a town's roads (Commons `TownLinks.builders`): its builders, or one for every eight townsfolk when that
/// is more.
pub fn builders(builders: i32, people: i32) -> i32 {
    const GANG_PER: i32 = 8;
    builders.max(if people <= 0 { 0 } else { (people + GANG_PER - 1) / GANG_PER })
}

#[cfg(test)]
mod tests {
    use super::*;

    fn ends(a: &str, fa: &[&str], b: &str, fb: &[&str], act: i32) -> Ends {
        let set = |f: &[&str]| f.iter().map(|x| x.to_string()).collect();
        Ends { tier_a: a.into(), features_a: set(fa), tier_b: b.into(), features_b: set(fb), act, river_connects: false }
    }

    fn link(length: f64, built: Kind) -> Link {
        Link { length, built, building: None, laid: 0.0, trunk: false, sea: false }
    }

    fn kind(name: &str) -> Option<Kind> {
        if name.is_empty() { None } else { Kind::of(name) }
    }

    /// From the Java (`Transport.day` on a 700-block link between a village and a town, 160 stone, 400 more on day
    /// 12): builders, blocks laid, built, building, laid so far, stone left, in range.
    const ROAD: &[(i32, f64, &str, &str, f64, f64, bool)] = &[
        (2, 48.0, "trail", "road", 48.0, 136.0, false), (2, 48.0, "trail", "road", 96.0, 112.0, false),
        (2, 48.0, "trail", "road", 144.0, 88.0, false), (2, 48.0, "trail", "road", 192.0, 64.0, false),
        (2, 48.0, "trail", "road", 240.0, 40.0, false), (2, 48.0, "trail", "road", 288.0, 16.0, false),
        (2, 32.0, "trail", "road", 320.0, 0.0, false), (2, 0.0, "trail", "road", 320.0, 0.0, false),
        (2, 0.0, "trail", "road", 320.0, 0.0, false), (3, 0.0, "trail", "road", 320.0, 0.0, false),
        (3, 0.0, "trail", "road", 320.0, 0.0, false), (3, 72.0, "trail", "road", 392.0, 364.0, false),
        (3, 72.0, "trail", "road", 464.0, 328.0, false), (3, 72.0, "trail", "road", 536.0, 292.0, false),
        (3, 72.0, "trail", "road", 608.0, 256.0, false), (3, 72.0, "trail", "road", 680.0, 220.0, false),
        (3, 20.0, "road", "", 0.0, 210.0, true), (3, 0.0, "road", "", 0.0, 210.0, true),
    ];

    /// From the Java: two cities with stations at act 5, a road between them 300 blocks long, four builders, 20
    /// ingots and 1 part, 60 and 2 more on day 6: blocks, built, building, laid, ingots and parts left.
    const TRAIN: &[(f64, &str, &str, f64, f64, f64)] = &[
        (48.0, "road", "train", 48.0, 8.0, 0.040000000000000036),
        (2.0000000000000018, "road", "train", 50.0, 7.5, 0.0),
        (0.0, "road", "train", 50.0, 7.5, 0.0), (0.0, "road", "train", 50.0, 7.5, 0.0),
        (0.0, "road", "train", 50.0, 7.5, 0.0), (48.0, "road", "train", 98.0, 55.5, 1.04),
        (48.0, "road", "train", 146.0, 43.5, 0.08000000000000007),
        (4.0000000000000036, "road", "train", 150.0, 42.5, 0.0), (0.0, "road", "train", 150.0, 42.5, 0.0),
    ];

    #[test]
    fn a_trail_between_trading_towns_grows_to_a_road_as_the_javas_does() {
        let mut l = link(700.0, Kind::Trail);
        let e = ends("village", &[], "town", &["mill"], 0);
        let mut stock = BTreeMap::from([("stone".to_string(), 160.0)]);
        for (day, &(builders, laid, built, building, so_far, stone, in_range)) in ROAD.iter().enumerate() {
            if day + 1 == 12 {
                *stock.get_mut("stone").unwrap() += 400.0;
            }
            assert_eq!(l.day(&e, builders, &mut stock), laid, "day {}", day + 1);
            assert_eq!((l.built, l.building, l.laid), (kind(built).unwrap(), kind(building), so_far), "day {}", day + 1);
            assert_eq!(stock["stone"], stone, "day {}", day + 1);
            assert_eq!(l.in_range(), in_range, "day {}", day + 1);
        }
    }

    #[test]
    fn cities_lay_a_train_line_on_ingots_and_parts_as_the_javas_do() {
        let mut l = link(300.0, Kind::Road);
        let e = ends("city", &["train_station"], "city", &["train_station", "dock"], 5);
        let mut stock = BTreeMap::from([("ingots".to_string(), 20.0), ("create_parts".to_string(), 1.0)]);
        for (day, &(laid, built, building, so_far, ingots, parts)) in TRAIN.iter().enumerate() {
            if day + 1 == 6 {
                *stock.get_mut("ingots").unwrap() += 60.0;
                *stock.get_mut("create_parts").unwrap() += 2.0;
            }
            assert_eq!(l.day(&e, 4, &mut stock), laid, "day {}", day + 1);
            assert_eq!((l.built, l.building, l.laid), (kind(built).unwrap(), kind(building), so_far), "day {}", day + 1);
            assert_eq!((stock["ingots"], stock["create_parts"]), (ingots, parts), "day {}", day + 1);
        }
    }

    #[test]
    fn realm_roads_span_any_length_and_sea_lanes_take_boats_only() {
        let e = ends("village", &[], "town", &["mill"], 0);
        let mut far = Link { trunk: true, ..link(6000.0, Kind::Trail) };
        assert_eq!(far.best(&e), Kind::Road);
        assert!(!far.in_range(), "a realm road carries once it is a road");
        far.built = Kind::Road;
        assert!(far.in_range());
        let mut sea = Link { sea: true, building: Some(Kind::Road), laid: 40.0, ..link(900.0, Kind::Trail) };
        sea.plan(&e);
        assert_eq!((sea.built, sea.building, sea.laid), (Kind::River, None, 0.0));
        assert!(sea.in_range());
        assert_eq!(builders(0, 17), 3, "one hand per eight townsfolk");
        assert_eq!(builders(5, 17), 5);
        assert_eq!(builders(0, 0), 0);
        assert!(Kind::ALL.iter().all(|&k| Kind::at(k.rank()) == Some(k) && Kind::of(k.name()) == Some(k)));
        assert_eq!((Kind::at(-1), Kind::of("rail")), (None, Some(Kind::Road)), "no kind under way; rails are roads");
    }

    #[test]
    fn a_village_builds_to_a_hamlet_in_either_saved_order() {
        let mut road = Link::realm_road(1500.0);
        let outward = ends("village", &[], "hamlet", &[], 0);
        let inward = ends("hamlet", &[], "village", &[], 0);
        assert!(!road.built_from_b(&outward));
        assert!(road.built_from_b(&inward));
        assert_eq!(road.best(&outward), Kind::Road);
        assert_eq!(road.best(&inward), Kind::Road);
        assert_eq!(road.best(&ends("hamlet", &[], "hamlet", &[], 0)), Kind::Trail);
        assert_eq!(link(200.0, Kind::Trail).best(&outward), Kind::Trail);
        road.sea = true;
        assert_eq!(road.best(&inward), Kind::River);
    }

    #[test]
    fn opens_only_within_reach_and_realm_roads_whatever_the_distance() {
        let e = ends("village", &[], "town", &[], 0);
        let near = Link::open(100.0, &e).expect("within reach");
        assert_eq!((near.length, near.built, near.trunk), (120.0, Kind::Trail, false));
        assert!(Link::open(1.0e6, &e).is_none());
        let road = Link::realm_road(1.0e6);
        assert!(road.trunk && road.length == 1.2e6);
        assert!(!road.idle(&e, false), "a realm road is never idle");
        let mut far = near.clone();
        far.length = 1.0e6;
        assert!(far.idle(&e, false) && !far.idle(&e, true));
    }
}
