//! The town day on the economy's dawn (#2324, the rules crate's `econ::dawn`): for every town whose game sends a
//! census, its people's needs settle toward the day's scores, its safety settles, grown children take a free bedroom,
//! its unhappiest may leave for a happier town in reach with one, and its tier is read again; then it pays for its
//! own ground (`econ::keeping::ground`). All of it with no body loaded: the game reads the needs (`econ_person`) and
//! the moves (`econ_move`) back and moves the bodies. Who arrives stays the game's.

use crate::econ::rows::*;
use exile_sim_rules::econ::dawn::{self, Census, Home, Moved};
use exile_sim_rules::econ::keeping;
use exile_sim_rules::econ::town::{Meal, Town};
use spacetimedb::{ReducerContext, Table};
use std::collections::{BTreeMap, BTreeSet};

/// A feature both ends of a rail line need for a migrant to ride it.
const STATION: &str = "train_station";

pub fn dawn(ctx: &ReducerContext, w: &EconWorld, dawns: usize) {
    if dawns == 0 {
        return;
    }
    let rows: Vec<(EconTown, Census)> = ctx.db.econ_town().world().filter(w.id)
        .filter_map(|t| {
            let c = serde_json::from_str::<Census>(t.census.as_deref()?).ok()?;
            Some((t, c))
        }).collect();
    if rows.is_empty() {
        return;
    }
    let features = |t: &EconTown| -> Vec<String> {
        t.features.as_deref().and_then(|f| serde_json::from_str(f).ok()).unwrap_or_default()
    };
    let mut people: BTreeMap<String, EconPerson> = BTreeMap::new();
    let mut homes: BTreeMap<String, Home> = BTreeMap::new();
    let mut by_town: BTreeMap<String, Vec<String>> = BTreeMap::new();
    for p in ctx.db.econ_person().world().filter(w.id) {
        let mut h: Home = p.home.as_deref().and_then(|h| serde_json::from_str(h).ok()).unwrap_or_default();
        if p.need_food >= 0.0 {
            (h.needs.food, h.needs.home, h.needs.work, h.needs.safety, h.needs.community) =
                (p.need_food, p.need_home, p.need_work, p.need_safety, p.need_community);
        }
        h.owns_bedroom = p.own_room;
        by_town.entry(p.town.clone()).or_default().push(p.person.clone());
        homes.insert(p.person.clone(), h);
        people.insert(p.person.clone(), p);
    }
    let stays: BTreeSet<String> = homes.iter().filter(|(_, h)| h.stays).map(|(id, _)| id.clone()).collect();
    let stations: BTreeSet<&str> =
        rows.iter().filter(|(t, _)| features(t).iter().any(|f| f == STATION)).map(|(t, _)| t.town.as_str()).collect();
    let rail: Vec<(String, String)> = ctx.db.econ_road().world().filter(w.id)
        .filter(|r| matches!(r.kind.to_ascii_lowercase().as_str(), "train" | "rail") && r.carries)
        .filter(|r| stations.contains(r.a.as_str()) && stations.contains(r.b.as_str()))
        .map(|r| (r.a, r.b)).collect();

    // The towns of each dimension have their day together: nobody walks between worlds.
    let mut lands: BTreeMap<String, Vec<usize>> = BTreeMap::new();
    for (i, (t, _)) in rows.iter().enumerate() {
        lands.entry(t.dimension.clone()).or_default().push(i);
    }
    let mut after: Vec<Option<Town>> = vec![None; rows.len()];
    let mut treasury: Vec<i64> = rows.iter().map(|(t, _)| t.treasury).collect();
    let mut pending: Vec<Moved> = ctx.db.econ_move().world().filter(w.id)
        .map(|m| Moved { person: m.person, from: m.from_town, to: m.to_town, freed: m.freed }).collect();
    let unread = pending.clone();
    for at in lands.values() {
        let mut towns: Vec<Town> = at.iter().map(|&i| {
            let (t, c) = &rows[i];
            let folk = by_town.get(&t.town).map(Vec::as_slice).unwrap_or_default();
            let residents = folk.iter().map(|id| homes[id].resident(id)).collect();
            dawn::town(&t.town, f64::from(t.x), f64::from(t.z), dawn::tier(&t.tier), features(t), c, residents)
        }).collect();
        // How fed the database's own day left each town; the meal's variety and cooked share are the game's last.
        let meals: Vec<Meal> = at.iter().map(|&i| {
            let (t, c) = &rows[i];
            let fed: Vec<f64> = by_town.get(&t.town).into_iter().flatten()
                .map(|id| people[id].fed).filter(|f| *f >= 0.0).collect();
            let share = if fed.is_empty() { 1.0 } else { fed.iter().sum::<f64>() / fed.len() as f64 };
            Meal { fed: share, variety: c.variety, meal_share: c.meal_share }
        }).collect();
        for _ in 0..dawns {
            for m in dawn::run(&mut towns, &meals, &stays, &rail) {
                dawn::note(&mut pending, m);
            }
            for (k, &i) in at.iter().enumerate() {
                treasury[i] = keeping::ground(towns[k].tier, treasury[i], w.price_level).0;
            }
        }
        for (k, &i) in at.iter().enumerate() {
            after[i] = Some(towns[k].clone());
        }
    }

    for (i, (row, c)) in rows.iter().enumerate() {
        let Some(t) = &after[i] else { continue };
        for r in &t.people {
            let (Some(old), Some(h)) = (people.get(&r.id), homes.get(&r.id)) else { continue };
            let h = h.after(r);
            let now = EconPerson {
                town: t.id.clone(), mood: (r.needs.mood() * 10.0).round() / 10.0, home: serde_json::to_string(&h).ok(),
                need_food: r.needs.food, need_home: r.needs.home, need_work: r.needs.work, need_safety: r.needs.safety,
                need_community: r.needs.community, own_room: r.owns_bedroom, ..old.clone()
            };
            if now != *old {
                ctx.db.econ_person().id().update(now);
            }
        }
        let now = EconTown {
            tier: dawn::tier_name(t.tier).to_string(), population: t.people.len() as i32,
            mood: (t.average_mood() * 10.0).round() / 10.0, treasury: treasury[i],
            census: serde_json::to_string(&dawn::census(c, t)).ok(), ..row.clone()
        };
        if now != *row {
            ctx.db.econ_town().id().update(now);
        }
    }
    if pending != unread {
        ctx.db.econ_move().world().delete(w.id);
        for m in pending {
            ctx.db.econ_move().insert(EconMove {
                id: 0, world: w.id, person: m.person, from_town: m.from, to_town: m.to, freed: m.freed, day: w.day,
            });
        }
    }
}
