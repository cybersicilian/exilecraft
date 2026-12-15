//! Town growth away (#3353): one level's settlements as places of the building pack (`annal-std-building`).
//!
//! The game reports each town every round. A town in sight is the game's: its stores and works replace the book's,
//! goods that came in are recorded as stocked, and works it began are adopted. A town out of sight is the book's: its
//! crew lays the steps the time since the last round pays for, server-off time included (the wall clock, on a fresh
//! process), and with candidates given it plans its next work. The answer says, for each town out of sight, how many
//! steps each work has been laid since the town was last seen; the game sets those in the world when the hall loads.
//!
//! Goods and plans are the game's names; the pack sees them as numbers interned here, in the saved document.
use super::Res;
use annal_model::Schema;
use annal_sim::proposal::{Cause, Lane};
use annal_std_building::{self as pack, Candidate, NONE, Town, Work};
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use std::collections::BTreeMap;

/// Ticks in a game day: a crew's rate is steps a day.
const DAY: u64 = 24_000;
/// Milliseconds in a tick, for time the server was off.
const TICK_MS: u64 = 50;

/// The saved book of one level's towns.
#[derive(Serialize, Deserialize, Default, Clone)]
pub struct Works {
    /// Game tick and wall-clock millisecond of the last round.
    time: u64,
    wall: u64,
    /// Good `n` is `goods[n - 1]`; plan `n` is `plans[n - 1]`, a work's key and stage (`key\tstage`).
    goods: Vec<String>,
    plans: Vec<String>,
    places: BTreeMap<String, Place>,
}

#[derive(Serialize, Deserialize, Clone)]
struct Place {
    id: u64,
    rate: u64,
    most: usize,
    next: u64,
    /// Ticks worked but not yet worth a step.
    carry: u64,
    stores: BTreeMap<u32, u64>,
    works: Vec<Job>,
    /// Steps laid per plan since the town was last seen, and works raised.
    due: BTreeMap<u32, u64>,
    raised: u64,
}

#[derive(Serialize, Deserialize, Clone)]
struct Job {
    id: u64,
    plan: u32,
    steps: Vec<u32>,
    laid: usize,
    waiting: Option<u32>,
    last: u64,
}

/// One round's report from the game.
#[derive(Deserialize)]
pub struct Ask {
    time: u64,
    wall: u64,
    towns: Vec<TownAsk>,
}

#[derive(Deserialize)]
struct TownAsk {
    id: String,
    seen: bool,
    #[serde(default)]
    rate: Option<u64>,
    #[serde(default)]
    most: Option<usize>,
    /// In sight: what its stores hold, and its works in order with how far each has gone.
    #[serde(default)]
    stores: Option<BTreeMap<String, u64>>,
    #[serde(default)]
    works: Option<Vec<WorkAsk>>,
    /// Out of sight, when the town may choose: what it may build next.
    #[serde(default)]
    candidates: Vec<CandidateAsk>,
}

#[derive(Deserialize)]
struct WorkAsk {
    key: String,
    plan: String,
    cursor: usize,
    /// Its steps' goods ("" for none); sent once a session per work, kept by the book after.
    #[serde(default)]
    steps: Option<Vec<String>>,
}

#[derive(Deserialize)]
struct CandidateAsk {
    key: String,
    plan: String,
    want: u64,
    steps: Vec<String>,
}

impl Ask {
    pub fn time(&self) -> u64 {
        self.time
    }
}

/// A round in progress: the towns as the pack's, and their events, until the events are written.
pub struct Round {
    meta: Works,
    live: Vec<(String, Place, Town)>,
    pub lanes: Vec<Lane>,
}

pub fn schema() -> Res<Schema> {
    Schema::new(pack::kinds()).map_err(super::err)
}

/// A settlement's UUID as a place id: its two halves folded together.
fn place_id(uuid: &str) -> Res<u64> {
    let hex: String = uuid.chars().filter(|c| *c != '-').collect();
    let n = u128::from_str_radix(&hex, 16).map_err(|_| format!("not a settlement id: {uuid}"))?;
    Ok((n >> 64) as u64 ^ n as u64)
}

fn intern(table: &mut Vec<String>, name: &str) -> u32 {
    match table.iter().position(|n| n == name) {
        Some(i) => i as u32 + 1,
        None => {
            table.push(name.to_owned());
            table.len() as u32
        }
    }
}

fn good(table: &mut Vec<String>, name: &str) -> u32 {
    if name.is_empty() { NONE } else { intern(table, name) }
}

fn town_of(p: &Place) -> Town {
    let mut t = Town::new(p.id, p.rate, p.most, p.next);
    t.stores = p.stores.clone();
    t.works = p
        .works
        .iter()
        .map(|j| Work { id: j.id, plan: j.plan, steps: j.steps.clone(), laid: j.laid, waiting: j.waiting, last: Cause::Seq(j.last) })
        .collect();
    t
}

impl Round {
    /// Applies one report to the book saved at the last checkpoint. `fresh`: the first round of this process for the
    /// level, so the time since the last round counts the wall clock too (the server was off).
    pub fn run(prior: Option<Works>, ask: Ask, fresh: bool, schema: &Schema) -> Res<Round> {
        let first = prior.is_none();
        let mut meta = prior.unwrap_or_default();
        let mut ticks = ask.time.saturating_sub(meta.time);
        if fresh && meta.wall > 0 {
            ticks = ticks.max(ask.wall.saturating_sub(meta.wall) / TICK_MS);
        }
        if first {
            ticks = 0;
        }
        let at = u32::try_from(ask.time / 20).unwrap_or(u32::MAX);
        let mut places = std::mem::take(&mut meta.places);
        let (mut live, mut lanes) = (Vec::new(), Vec::new());
        for t in ask.towns {
            let key = t.id.clone();
            let mut place = match places.remove(&t.id) {
                Some(p) => p,
                None if t.seen => Place { id: place_id(&t.id)?, rate: 0, most: 1, next: 1, carry: 0, stores: BTreeMap::new(), works: vec![], due: BTreeMap::new(), raised: 0 },
                None => continue, // never seen: it is founded when its ground loads
            };
            place.rate = t.rate.unwrap_or(place.rate);
            place.most = t.most.unwrap_or(place.most).max(1);
            let mut town = town_of(&place);
            let mut lane = Lane::new(place.id);
            if t.seen {
                watched(&mut meta, &mut place, &mut town, &mut lane, at, t, schema)?;
            } else {
                away(&mut meta, &mut place, &mut town, &mut lane, at, ticks, t.candidates, schema)?;
            }
            if live.iter().any(|(_, p, _): &(String, Place, Town)| p.id == place.id) {
                return Err(format!("two settlements share place {}", place.id));
            }
            if !lane.proposals.is_empty() {
                lanes.push(lane);
            }
            live.push((key, place, town));
        }
        // Towns not reported this round (their level dropped them) keep their books as they were.
        for (id, p) in places {
            let town = town_of(&p);
            live.push((id, p, town));
        }
        meta.time = ask.time;
        meta.wall = ask.wall;
        Ok(Round { meta, live, lanes })
    }

    /// After the lanes are written: the numbers they were given settle the works' causes, and the book is whole again.
    /// Returns it with the answer for the game.
    pub fn settle(self, given: &[(u64, Vec<u64>)]) -> Res<(Works, Value)> {
        let Round { mut meta, live, .. } = self;
        let mut answer = Vec::new();
        for (key, mut place, mut town) in live {
            if let Some((_, seqs)) = given.iter().find(|(target, _)| *target == place.id) {
                town.settle_causes(seqs);
            }
            place.next = town.next_work();
            place.stores = town.stores.clone();
            place.works = town
                .works
                .iter()
                .map(|w| Ok(Job { id: w.id, plan: w.plan, steps: w.steps.clone(), laid: w.laid, waiting: w.waiting, last: w.last.seq().ok_or("an unwritten cause")? }))
                .collect::<Res<_>>()?;
            if !place.due.is_empty() || !place.works.is_empty() {
                answer.push(reply(&meta, &key, &place));
            }
            meta.places.insert(key, place);
        }
        Ok((meta, Value::Array(answer)))
    }
}

/// What the game applies for a town: each work the book holds or laid since the town was seen, by key and stage.
fn reply(meta: &Works, key: &str, place: &Place) -> Value {
    let mut plans: Vec<u32> = place.due.keys().copied().collect();
    plans.extend(place.works.iter().map(|w| w.plan).filter(|p| !place.due.contains_key(p)));
    let works: Vec<Value> = plans
        .iter()
        .map(|&p| {
            let (k, stage) = meta.plans[p as usize - 1].split_once('\t').unwrap_or(("", ""));
            let open = place.works.iter().any(|w| w.plan == p);
            json!({"key": k, "plan": stage, "due": place.due.get(&p).copied().unwrap_or(0), "open": open})
        })
        .collect();
    json!({"id": key, "works": works, "raised": place.raised})
}

/// A town in sight: the game's stores and works become the book's.
fn watched(meta: &mut Works, place: &mut Place, town: &mut Town, lane: &mut Lane, at: u32, t: TownAsk, schema: &Schema) -> Res<()> {
    if let Some(stores) = t.stores {
        let mut now: BTreeMap<u32, u64> = BTreeMap::new();
        for (name, n) in &stores {
            let g = good(&mut meta.goods, name);
            if g != NONE && *n > 0 {
                now.insert(g, *n);
            }
        }
        let goods: Vec<u32> = now.keys().chain(town.stores.keys()).copied().collect();
        for g in goods {
            let (was, is) = (town.stores.get(&g).copied().unwrap_or(0), now.get(&g).copied().unwrap_or(0));
            if is > was {
                town.stock(schema, lane, at, g, is - was, vec![]).map_err(super::err)?;
            } else if is < was {
                town.stores.insert(g, is); // spent in sight: the watched builders' own record
            }
        }
        town.stores.retain(|_, n| *n > 0);
    }
    if let Some(works) = t.works {
        let mut old = std::mem::take(&mut town.works);
        for w in works {
            let plan = intern(&mut meta.plans, &format!("{}\t{}", w.key, w.plan));
            let steps = w.steps.map(|s| s.iter().map(|g| good(&mut meta.goods, g)).collect::<Vec<_>>());
            if let Some(i) = old.iter().position(|o| o.plan == plan) {
                let mut kept = old.remove(i);
                if let Some(s) = steps {
                    kept.steps = s;
                }
                kept.laid = w.cursor.min(kept.steps.len());
                kept.waiting = None;
                town.works.push(kept);
            } else if let Some(s) = steps {
                town.adopt(schema, lane, at, plan, s, w.cursor, vec![]).map_err(super::err)?;
            } // else: its steps come next round
        }
    }
    for w in &mut town.works {
        w.waiting = None; // the stores were just counted
    }
    place.due.clear();
    place.raised = 0;
    place.carry = 0;
    Ok(())
}

/// A town out of sight: its crew lays what the time pays for, and with candidates it plans. Over a long stretch (the
/// server was off) it plans again each time a work is raised, while the time lasts: each key (a site, or a new
/// building) is taken at most once while the town is out of sight, as the game holds one work per key.
#[allow(clippy::too_many_arguments)]
fn away(meta: &mut Works, place: &mut Place, town: &mut Town, lane: &mut Lane, at: u32, ticks: u64, candidates: Vec<CandidateAsk>, schema: &Schema) -> Res<()> {
    let worked = u128::from(ticks) * u128::from(place.rate) + u128::from(place.carry);
    let mut left = u64::try_from(worked / u128::from(DAY)).unwrap_or(u64::MAX);
    place.carry = (worked % u128::from(DAY)) as u64;
    let cands: Vec<(String, Candidate)> = candidates
        .iter()
        .map(|c| {
            let plan = intern(&mut meta.plans, &format!("{}\t{}", c.key, c.plan));
            (c.key.clone(), Candidate { plan, want: c.want, steps: c.steps.iter().map(|g| good(&mut meta.goods, g)).collect() })
        })
        .collect();
    let key = |meta: &Works, plan: u32| meta.plans[plan as usize - 1].split('\t').next().unwrap_or("").to_owned();
    loop {
        let before: Vec<(u64, u32, usize, usize)> = town.works.iter().map(|w| (w.id, w.plan, w.laid, w.steps.len())).collect();
        let done = town.advance(schema, lane, at, left).map_err(super::err)?;
        left -= done.laid;
        for (id, plan, was, len) in before {
            let now = town.works.iter().find(|w| w.id == id).map_or(len, |w| w.laid);
            if now > was {
                *place.due.entry(plan).or_insert(0) += (now - was) as u64;
            }
        }
        place.raised += done.raised.len() as u64;
        let taken: Vec<String> = place.due.keys().chain(town.works.iter().map(|w| &w.plan)).map(|&p| key(meta, p)).collect();
        let open: Vec<Candidate> = cands.iter().filter(|(k, _)| !taken.contains(k)).map(|(_, c)| c.clone()).collect();
        let planned = match town.plan(schema, lane, at, &open, vec![]).map_err(super::err)? {
            Some((id, _)) => {
                let plan = town.works.iter().find(|w| w.id == id).map(|w| w.plan).expect("just planned");
                place.due.entry(plan).or_insert(0);
                true
            }
            None => false,
        };
        if left == 0 || (done.raised.is_empty() && !planned) {
            break;
        }
    }
    if town.works.is_empty() {
        place.carry = 0; // a crew with nothing under way banks no time
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    const ID: &str = "00000000-0000-0001-0000-000000000002";

    fn ask(v: Value) -> Ask {
        serde_json::from_value(v).unwrap()
    }

    /// Runs a round with its events numbered from `from`, as the log would.
    fn round(prior: Option<Works>, a: Value, fresh: bool) -> (Works, Value) {
        let schema = schema().unwrap();
        let r = Round::run(prior, ask(a), fresh, &schema).unwrap();
        let mut next = 1_000;
        let given: Vec<(u64, Vec<u64>)> = r
            .lanes
            .iter()
            .map(|l| {
                let seqs = (next..next + l.proposals.len() as u64).collect();
                next += l.proposals.len() as u64;
                (l.target, seqs)
            })
            .collect();
        r.settle(&given).unwrap()
    }

    fn seen(time: u64, wall: u64) -> Value {
        json!({"time": time, "wall": wall, "towns": [{"id": ID, "seen": true, "rate": 960, "most": 2,
            "stores": {"minecraft:oak_planks": 5, "minecraft:dirt": 1},
            "works": [{"key": "s0", "plan": "hut|a|1", "cursor": 1, "steps": ["minecraft:oak_planks", "", "minecraft:oak_planks", "minecraft:dirt"]}]}]})
    }

    fn due(answer: &Value, key: &str) -> u64 {
        answer[0]["works"].as_array().unwrap().iter().find(|w| w["key"] == key).map_or(0, |w| w["due"].as_u64().unwrap())
    }

    #[test]
    fn an_unseen_town_lays_what_its_time_pays_for_and_a_seen_one_resets_the_count() {
        let (book, _) = round(None, seen(1_000, 0), false);
        // 75 ticks at 960 a day pay three steps: the cut, a plank, and the dirt.
        let (book, answer) = round(Some(book), json!({"time": 1_075, "wall": 0, "towns": [{"id": ID, "seen": false}]}), false);
        assert_eq!(due(&answer, "s0"), 3);
        assert_eq!(answer[0]["raised"], 1);
        let p = &book.places[ID];
        assert!(p.works.is_empty());
        assert_eq!(p.stores.values().sum::<u64>(), 4, "a plank and the dirt were spent");
        let (book, _) = round(Some(book), seen(2_000, 0), false);
        assert!(book.places[ID].due.is_empty());
    }

    #[test]
    fn time_with_the_server_off_counts_on_a_fresh_process() {
        let (book, _) = round(None, seen(1_000, 1_000_000), false);
        let off = json!({"time": 1_001, "wall": 1_000_000 + 25 * TICK_MS, "towns": [{"id": ID, "seen": false}]});
        let (_, live) = round(Some(book.clone()), off.clone(), false);
        let (_, fresh) = round(Some(book), off, true);
        assert_eq!((due(&live, "s0"), due(&fresh, "s0")), (0, 1), "25 ticks off pay one step");
    }

    #[test]
    fn an_unseen_town_plans_the_most_wanted_candidate_its_free_stores_cover() {
        let (book, _) = round(None, seen(0, 0), false);
        let towns = json!([{"id": ID, "seen": false, "candidates": [
            {"key": "+", "plan": "hall|a|0", "want": 9, "steps": ["minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_planks"]},
            {"key": "+", "plan": "shed|a|0", "want": 3, "steps": ["minecraft:oak_planks", "minecraft:oak_planks"]},
            {"key": "s0", "plan": "hut|a|2", "want": 5, "steps": ["minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_planks", "minecraft:oak_planks"]}]}]);
        let (book, answer) = round(Some(book), json!({"time": 0, "wall": 0, "towns": towns}), false);
        let works = answer[0]["works"].as_array().unwrap();
        assert!(works.iter().any(|w| w["key"] == "+" && w["plan"] == "shed|a|0" && w["open"] == true), "{answer}");
        assert_eq!(book.places[ID].works.len(), 2, "the hut's upgrade would need planks the open work owes");
    }

    #[test]
    fn a_seen_town_adopts_new_works_once_and_records_only_goods_that_came_in() {
        let schema = schema().unwrap();
        let (book, _) = round(None, seen(0, 0), false);
        let again = Round::run(Some(book), ask(seen(1_200, 0)), false, &schema).unwrap();
        assert!(again.lanes.is_empty(), "nothing new: no events");
        let (book, _) = again.settle(&[]).unwrap();
        let mut more = seen(2_400, 0);
        more["towns"][0]["stores"]["minecraft:oak_planks"] = json!(7);
        let r = Round::run(Some(book), ask(more), false, &schema).unwrap();
        let kinds: Vec<u32> = r.lanes.iter().flat_map(|l| l.proposals.iter().map(|p| p.kind)).collect();
        assert_eq!(kinds, vec![pack::STOCKED]);
    }

    #[test]
    fn a_town_never_seen_is_left_alone() {
        let (book, answer) = round(None, json!({"time": 5, "wall": 0, "towns": [{"id": ID, "seen": false}]}), false);
        assert!(book.places.is_empty() && answer.as_array().unwrap().is_empty());
    }
}
