//! The realm's far towns trading between seasons (#1920; the rules crate's `econ::far`). After each season a world
//! turns (by the game or by its clock), the towns of its records trade a season's surplus along their ties under the
//! realms' law on the roads, from the stores and purses they kept last season. A far famine or an embargo then shows
//! in their prices and purses. It reads the records and changes nothing in them, so the history goes on as before.

use crate::rows::world__view;
use crate::sim::Sim;
use exile_sim_rules::econ::far;
use exile_sim_rules::econ::trade::Town;
use spacetimedb::{ReducerContext, Table, ViewContext, table, view};

/// One far town of a world: its purse, today's prices (JSON good to copper, what a rumour of the town reports), and
/// its whole row for the next season (`econ::trade::Town` JSON: people, stores, what its land grows). Private: the
/// world's owner reads it by `my_far_towns`.
#[table(accessor = realm_far)]
pub struct RealmFar {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[index(btree)]
    pub world: u64,
    /// The records' town id.
    pub town: i32,
    pub purse: i64,
    pub prices: String,
    pub row: String,
}

/// A season of the far towns' trade on a world's records as they now stand; its rows replace last season's.
pub(crate) fn trade(ctx: &ReducerContext, world: u64, sim: &Sim) {
    let old: Vec<RealmFar> = ctx.db.realm_far().world().filter(world).collect();
    let kept: Vec<Town> = old.iter().filter_map(|r| serde_json::from_str(&r.row).ok()).collect();
    let (towns, _) = sim.far(&kept);
    let prices = far::prices(&towns);
    for r in old {
        ctx.db.realm_far().id().delete(r.id);
    }
    for t in &towns {
        ctx.db.realm_far().insert(RealmFar {
            id: 0,
            world,
            town: t.id,
            purse: t.treasury,
            prices: prices.get(&t.id).map(to).unwrap_or_default(),
            row: to(t),
        });
    }
}

/// A save went back (`open`): the far towns' stores were of seasons that are gone, so they start again from the
/// records at the next season.
pub(crate) fn rewound(ctx: &ReducerContext, world: u64) {
    for r in ctx.db.realm_far().world().filter(world).collect::<Vec<_>>() {
        ctx.db.realm_far().id().delete(r.id);
    }
}

/// The far towns of the caller's worlds.
#[view(accessor = my_far_towns, public)]
pub fn my_far_towns(ctx: &ViewContext) -> Vec<RealmFar> {
    let worlds = ctx.db.world().owner().filter(ctx.sender());
    worlds.flat_map(|w| ctx.db.realm_far().world().filter(w.id)).collect()
}

fn to<T: serde::Serialize>(x: &T) -> String {
    serde_json::to_string(x).expect("far towns are JSON")
}
