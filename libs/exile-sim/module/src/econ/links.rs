//! The links between the economy's towns at each dawn (#2326; the rules crate's `econ::links`): each link's best kind
//! is planned from its towns' tiers and buildings, and town a's builders lay it from its stores. The game opens links
//! (which towns, how long along the ground, realm roads) and pushes them; a push keeps what the database grew
//! (`kept`); the game reads `kind`, `building` and `laid` back and paves what is laid (Commons `RoadWorks`).

use crate::econ::rows::*;
use crate::econ::seed::road_kind;
use crate::econ::snap;
use exile_sim_rules::econ::links::{self, Ends, Kind, Link};
use spacetimedb::ReducerContext;
use std::collections::{BTreeMap, BTreeSet};

/// The act links are planned at (Commons `TownLinks.ACT`: Commons has no act source yet, so no trains).
const ACT: i32 = 0;
/// The trade whose people lay roads (Commons `TownLinks.BUILDER`).
const BUILDER: &str = "builder";

/// A pushed link's kind, kind under way and blocks laid: the database's own once it has grown the link, except that a
/// better kind the game has (a road a player charted) stands, and stops a lesser kind under way (`Transport.charted`).
pub fn kept(was: Option<&EconRoad>, l: &snap::Link) -> (String, i32, f64) {
    let under_way = l.building.as_deref().and_then(Kind::of).map_or(NOT_BUILDING, Kind::rank);
    let pushed = (l.kind.clone(), under_way, l.laid);
    let Some(was) = was else { return pushed };
    let (Some(mine), Some(theirs)) = (Kind::of(&was.kind), Kind::of(&l.kind)) else { return pushed };
    if theirs > mine {
        return match Kind::at(was.building).filter(|b| *b > theirs) {
            Some(k) => (l.kind.clone(), k.rank(), was.laid),
            None => (l.kind.clone(), NOT_BUILDING, 0.0),
        };
    }
    (was.kind.clone(), was.building, was.laid)
}

/// Whether a link of this kind carries trade.
pub fn carries(kind: &str, l: &snap::Link) -> bool {
    Kind::of(kind).is_some_and(|built| {
        Link { length: l.length, built, building: None, laid: 0.0, trunk: l.trunk, sea: l.sea }.in_range()
    })
}

/// What a link of this kind carries a day.
pub fn cargo(kind: &str, otherwise: f64) -> f64 {
    Kind::of(kind).map_or(otherwise, |k| k.spec().cargo_per_day)
}

fn features(t: &EconTown) -> BTreeSet<String> {
    t.features.as_deref().and_then(|f| serde_json::from_str(f).ok()).unwrap_or_default()
}

/// `dawns` days on every link of a world: planned, and laid by town a's builders from its stores.
pub fn grow(ctx: &ReducerContext, w: u64, dawns: usize) {
    if dawns == 0 {
        return;
    }
    let towns: BTreeMap<String, EconTown> = ctx.db.econ_town().world().filter(w).map(|t| (t.town.clone(), t)).collect();
    let mut hands: BTreeMap<String, i32> = BTreeMap::new();
    for p in ctx.db.econ_person().world().filter(w).filter(|p| p.trade == BUILDER) {
        *hands.entry(p.town).or_default() += 1;
    }
    let materials: BTreeSet<&str> = Kind::ALL.iter().flat_map(|k| k.spec().materials.iter().map(|m| m.0)).collect();
    for r in ctx.db.econ_road().world().filter(w).collect::<Vec<_>>() {
        let (Some(a), Some(b), Some(built)) = (towns.get(&r.a), towns.get(&r.b), Kind::of(&r.kind)) else { continue };
        let mut link =
            Link { length: r.length, built, building: Kind::at(r.building), laid: r.laid, trunk: r.trunk, sea: r.sea };
        let ends = Ends {
            tier_a: a.tier.clone(), features_a: features(a), tier_b: b.tier.clone(), features_b: features(b), act: ACT,
            river_connects: false,
        };
        let sponsor = if link.built_from_b(&ends) { b } else { a };
        let builders = links::builders(hands.get(&sponsor.town).copied().unwrap_or(0), sponsor.population);
        let markets: Vec<EconMarket> = ctx.db.econ_market().world().filter(w)
            .filter(|m| m.town == sponsor.town && materials.contains(m.good.as_str())).collect();
        let mut stock: BTreeMap<String, f64> = markets.iter().map(|m| (m.good.clone(), m.stock)).collect();
        for _ in 0..dawns {
            link.day(&ends, builders, &mut stock);
        }
        for m in markets {
            let left = stock.get(&m.good).copied().unwrap_or(m.stock);
            if left != m.stock {
                ctx.db.econ_market().id().update(EconMarket { stock: left, ..m });
            }
        }
        let kind = link.built.name().to_string();
        let row = EconRoad {
            pace: if kind == r.kind { r.pace } else { road_kind(&kind).0 }, carries: link.in_range(),
            cargo_per_day: link.built.spec().cargo_per_day, building: link.building.map_or(NOT_BUILDING, Kind::rank),
            laid: link.laid, kind, ..r.clone()
        };
        if row != r {
            ctx.db.econ_road().id().update(row);
        }
    }
}
