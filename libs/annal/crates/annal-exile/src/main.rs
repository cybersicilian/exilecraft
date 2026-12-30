//! Private child of one server. Only the inherited pipes can ask for its records.
//! Legacy contract documents stay at this boundary, outside the Annal kernel.
mod building;
mod economy;
#[allow(dead_code)]
#[path = "../../../../exile-sim/module/src/sim.rs"]
mod sim;
#[allow(dead_code)]
#[path = "../../../../exile-sim/module/src/econ/snap.rs"]
mod snap;
mod store;

use exile_sim_rules::simcore::contract::CONTRACT;
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use std::io::{Read, Write};
use store::{BUILDING, Book, ECONOMY, LEDGER, SEASON};

type Res<T> = Result<T, String>;
fn err(e: impl std::fmt::Debug) -> String {
    format!("{e:?}")
}
fn string(v: &Value) -> Res<&str> {
    v.as_str().ok_or_else(|| "expected string".into())
}
fn number(v: &Value) -> Res<i32> {
    v.as_i64()
        .and_then(|n| n.try_into().ok())
        .ok_or_else(|| "expected turn".into())
}

#[derive(Serialize, Deserialize)]
struct Ledger {
    config: String,
    lands: String,
    state: String,
    view: String,
    until: i32,
    turn: i32,
    // First turn and commit sequence for each page.
    pages: Vec<(i32, u64)>,
}

impl Ledger {
    fn make(book: &mut Book, spec: sim::Spec) -> Res<Self> {
        let mut world = sim::Sim::genesis(&spec)?;
        let mut pages = Vec::new();
        while world.turn() < spec.turns {
            let first = world.turn() + 1;
            let mut events = Vec::new();
            for _ in 0..32 {
                if world.turn() >= spec.turns {
                    break;
                }
                let shock = spec
                    .starfall
                    .as_ref()
                    .filter(|s| s.turn == world.turn())
                    .map(|s| s.severity);
                events.push(world.past(shock));
            }
            pages.push((first, book.put(SEASON, 0, &events)?));
        }
        let (state, view) = world.json();
        let record = Self {
            config: world.config_json(),
            lands: world.lands_json(),
            state,
            view,
            until: spec.turns,
            turn: world.turn(),
            pages,
        };
        book.put(LEDGER, 0, &record)?;
        book.seal()?;
        Ok(record)
    }

    fn read(&self, book: &Book, from: i32, to: i32) -> Res<Value> {
        let mut rows = Vec::new();
        for &(start, seq) in &self.pages {
            if start > to || start + 31 < from {
                continue;
            }
            let events: Vec<String> = book.get(seq, SEASON)?;
            for (i, events) in events.into_iter().enumerate() {
                let turn = start + i as i32;
                if (from..=to).contains(&turn) {
                    rows.push(json!({"turn":turn,"events":events}));
                }
            }
        }
        Ok(Value::Array(rows))
    }
}

struct Server {
    book: Book,
    ledger: Option<Ledger>,
    range: (i32, i32),
    deeds: Vec<(String, String)>,
    towns: Option<economy::Towns>,
    /// Levels whose towns have had a building round from this process: their next round is not fresh.
    building: std::collections::BTreeSet<String>,
    schema: annal_model::Schema,
}

impl Server {
    fn request(&mut self, method: &str, a: &Value) -> Res<Value> {
        match method {
            "speak" => {
                if a[0] != CONTRACT {
                    return Err(format!("expected simulation contract {CONTRACT}"));
                }
            }
            "my_worlds" => {
                return Ok(match &self.ledger {
                    None => json!([]),
                    Some(l) => json!([{"id":1,"name":"world","turn":l.turn,"until":l.until,
                        "standalone_companies":true}]),
                });
            }
            "create_world" if self.ledger.is_none() => {
                let spec = serde_json::from_str(string(&a[1])?).map_err(err)?;
                self.ledger = Some(Ledger::make(&mut self.book, spec)?);
            }
            "towns" => {
                let previous = a[0].as_u64().ok_or("missing economy checkpoint")?;
                let prior = if previous == 0 {
                    None
                } else {
                    Some(self.book.get(previous, ECONOMY)?)
                };
                let snapshot = serde_json::from_str(string(&a[1])?).map_err(err)?;
                let towns = economy::step(prior, snapshot)?;
                let seq = self.book.put(ECONOMY, towns.world.time as u64, &towns)?;
                let rows = towns.rows(seq);
                self.towns = Some(towns);
                return Ok(rows);
            }
            "building" => {
                // [previous checkpoint, level, report]: one level's towns, growing out of sight (#3353).
                let previous = a[0].as_u64().ok_or("missing building checkpoint")?;
                let level = string(&a[1])?.to_owned();
                let prior = if previous == 0 { None } else { Some(self.book.get(previous, BUILDING)?) };
                let ask: building::Ask = serde_json::from_str(string(&a[2])?).map_err(err)?;
                let time = ask.time();
                // Fresh until a round of this process has been written for the level, so a failed first round
                // does not lose the time the server was off.
                let fresh = !self.building.contains(&level);
                let round = building::Round::run(prior, ask, fresh, &self.schema)?;
                let given = self.book.commit(round.lanes.clone())?;
                let (works, towns) = round.settle(&given)?;
                let seq = self.book.put(BUILDING, time, &works)?;
                self.building.insert(level);
                return Ok(json!([{"checkpoint": seq, "towns": towns}]));
            }
            _ => {
                let l = self.ledger.as_mut().ok_or("no realm")?;
                match method {
                    "open" => {
                        if number(&a[1])? != l.turn {
                            return Err("realm checkpoint and save differ".into());
                        }
                        self.deeds.clear();
                    }
                    "my_ledgers" => return Ok(json!([{"state":l.state,"view":l.view,"turn":l.turn}])),
                    "look" => self.range = (number(&a[1])?, number(&a[2])?),
                    "my_seasons" => return l.read(&self.book, self.range.0, self.range.1),
                    "do_deed" => {
                        let id = string(&a[1])?;
                        let act = string(&a[2])?;
                        serde_json::from_str::<sim::Act>(act).map_err(err)?;
                        if !self.deeds.iter().any(|(key, _)| key == id) {
                            self.deeds.push((id.into(), act.into()));
                        }
                    }
                    "turn" => {
                        let n = number(&a[1])?;
                        if n == l.turn {
                            self.range = (n, n);
                            return Ok(Value::Null);
                        }
                        if n != l.turn + 1 {
                            return Err("turn out of order".into());
                        }
                        let mut world = sim::Sim::read(&l.config, &l.lands, &l.state, &l.view)?;
                        let acts = self
                            .deeds
                            .iter()
                            .map(|(_, act)| serde_json::from_str(act))
                            .collect::<Result<Vec<_>, _>>()
                            .map_err(err)?;
                        let report = string(&a[2])?;
                        let events = if report.contains("\"economy\"") {
                            let r: Value = serde_json::from_str(report).map_err(err)?;
                            // A roster alone overlays no economic towns. Keep the simulated settlements
                            // and advance their history even before this process sees its first town snapshot.
                            let held = if r["lands"].as_object().is_some_and(|lands| lands.is_empty()) {
                                Vec::new()
                            } else {
                                self.towns.as_ref().ok_or("missing towns")?.held(&r)
                            };
                            world
                                .on_economy(
                                    &held,
                                    serde_json::from_value(r["companies"].clone()).map_err(err)?,
                                    acts,
                                )?
                                .0
                        } else {
                            world.live(
                                if report.is_empty() {
                                    None
                                } else {
                                    Some(serde_json::from_str(report).map_err(err)?)
                                },
                                acts,
                            )?
                        };
                        let seq = self.book.put(SEASON, 0, &[events])?;
                        let (state, view) = world.json();
                        let mut pages = l.pages.clone();
                        pages.push((n, seq));
                        let next = Ledger {
                            config: l.config.clone(),
                            lands: l.lands.clone(),
                            state,
                            view,
                            until: l.until,
                            turn: n,
                            pages,
                        };
                        self.book.put(LEDGER, 0, &next)?;
                        *l = next;
                        self.range = (n, n);
                        self.deeds.clear();
                    }
                    _ => return Err(format!("unsupported local operation {method}")),
                }
            }
        }
        Ok(Value::Null)
    }
}

fn main() -> Res<()> {
    let folder = std::env::args_os().nth(1).ok_or("expected save log folder")?;
    let book = Book::open(std::path::Path::new(&folder))?;
    let ledger = book.latest(LEDGER)?.map(|seq| book.get(seq, LEDGER)).transpose()?;
    let mut server = Server {
        book,
        ledger,
        range: (1, 0),
        deeds: vec![],
        towns: None,
        building: Default::default(),
        schema: building::schema()?,
    };
    let mut input = std::io::stdin().lock();
    let mut output = std::io::stdout().lock();
    let mut head = [0; 4];
    while input.read_exact(&mut head).is_ok() {
        let len = u32::from_be_bytes(head) as usize;
        if len > 64 << 20 {
            return Err("oversized request".into());
        }
        let mut bytes = vec![0; len];
        input.read_exact(&mut bytes).map_err(err)?;
        let (method, args): (String, Value) = serde_json::from_slice(&bytes).map_err(err)?;
        let response = match server.request(&method, &args) {
            Ok(value) => json!({"rows":value}),
            Err(reason) => json!({"error":reason}),
        };
        let reply = serde_json::to_vec(&response).map_err(err)?;
        output.write_all(&(reply.len() as u32).to_be_bytes()).map_err(err)?;
        output.write_all(&reply).map_err(err)?;
        output.flush().map_err(err)?;
    }
    server.book.seal()
}
