//! The daemon: one process per world. It holds the world's log and answers calls from the game and from tools over
//! a local socket ([`net`]). This file is the part with no socket in it: a [`World`] and the calls it answers, so
//! the same calls can be answered in-process where no daemon runs.
//!
//! Calls (arguments and results are canonical values):
//!
//! ```text
//! log.append   [kind, time, precision, [[role, entity]..], [cause..], payload]   -> seq
//! log.append_batch [[kind, time, ..]..]  -> the first row's seq; one write and one wait for the disk
//! log.seal     []                       -> segment id, or nil when nothing was unsealed
//! log.head     []                       -> [next seq, head id, branch name]
//! log.rows     [from, to]               -> parts of up to 256 rows (each a row's bytes) as they are read, a
//!                                          segment at a time, then the count
//! log.snapshot [root]                   -> nil
//! log.branch   [name, at seq]           -> nil
//! log.checkout [name]                   -> next seq on that branch
//! log.audit    []                       -> [branches, segments, cold, rows, culled, snapshots, chunks, loose files, rows citing culled rows]
//! hello        [owner's token]          -> nil; over a socket every other call is refused until this one succeeds
//! daemon.stop  []                       -> nil; the daemon then stops (answered by the socket layer)
//! ```
//!
//! Not here yet: the rules that turn deeds into events (they run above the log), signed deed batches, and any view
//! for a caller without the owner's token ([`identity`]).
#![forbid(unsafe_code)]

pub mod guard;
pub mod identity;
#[cfg(unix)]
pub mod net;

use annal_det::{Hash, Value};
use annal_proto::Fault;
use annal_store::dir::{Dir, Res, StoreError};
use annal_store::{Draft, Log};

pub const BAD_ARGS: u32 = 1;
pub const STORE: u32 = 2;
pub const NO_METHOD: u32 = 3;
pub const CLOSED: u32 = 4;
/// The caller has not shown the owner's token.
pub const DENIED: u32 = 5;
const ROWS_PER_PART: usize = 256;

fn bad() -> Fault {
    Fault { code: BAD_ARGS, text: "the arguments do not fit the call".into() }
}

fn store(e: StoreError) -> Fault {
    Fault { code: STORE, text: format!("{e:?}") }
}

fn list(v: &Value, n: usize) -> Result<&[Value], Fault> {
    match v {
        Value::List(items) if items.len() == n => Ok(items),
        _ => Err(bad()),
    }
}

fn num(v: &Value) -> Result<u64, Fault> {
    match v {
        Value::Int(i) => u64::try_from(*i).map_err(|_| bad()),
        _ => Err(bad()),
    }
}

fn small<T: TryFrom<u64>>(v: &Value) -> Result<T, Fault> {
    T::try_from(num(v)?).map_err(|_| bad())
}

fn int(n: u64) -> Value {
    Value::Int(n as i64)
}

fn id(h: Hash) -> Value {
    Value::Bytes(h.0.to_vec())
}

/// `[kind, time, precision, [[role, entity]..], [cause..], payload]` as a draft event.
fn draft(v: &Value) -> Result<Draft, Fault> {
    let a = list(v, 6)?;
    let (Value::List(roles), Value::List(causes), Value::Bytes(payload)) = (&a[3], &a[4], &a[5]) else { return Err(bad()) };
    let roles = roles.iter().map(|r| list(r, 2).and_then(|p| Ok((small(&p[0])?, num(&p[1])?)))).collect::<Result<Vec<(u32, u64)>, Fault>>()?;
    let causes = causes.iter().map(num).collect::<Result<Vec<u64>, Fault>>()?;
    Ok(Draft { kind: small(&a[0])?, time: small(&a[1])?, precision: small(&a[2])?, roles, causes, payload: payload.clone() })
}

pub struct World<D: Dir> {
    log: Option<Log<D>>,
}

impl<D: Dir> World<D> {
    pub fn open(dir: D) -> Res<World<D>> {
        Ok(World { log: Some(Log::open(dir)?) })
    }

    pub fn into_dir(self) -> Option<D> {
        self.log.map(Log::into_dir)
    }

    /// Answers one call. `part` takes each piece of a streamed answer, in order, before the result is returned.
    pub fn handle(&mut self, method: &str, args: &Value, part: &mut dyn FnMut(Value)) -> Result<Value, Fault> {
        let closed = || Fault { code: CLOSED, text: "the log failed and is closed: restart the daemon".into() };
        let log = self.log.as_mut().ok_or_else(closed)?;
        match method {
            "log.append" => {
                let d = draft(args)?;
                log.append(d.kind, d.time, d.precision, d.roles, d.causes, d.payload).map(int).map_err(store)
            }
            "log.append_batch" => {
                let Value::List(items) = args else { return Err(bad()) };
                let drafts = items.iter().map(draft).collect::<Result<Vec<Draft>, Fault>>()?;
                log.append_batch(drafts).map(int).map_err(store)
            }
            "log.seal" => {
                list(args, 0)?;
                Ok(log.seal().map_err(store)?.map_or(Value::Nil, id))
            }
            "log.head" => {
                list(args, 0)?;
                Ok(Value::List(vec![int(log.next_seq()), id(log.head()), Value::Text(log.current().to_owned())]))
            }
            "log.rows" => {
                let a = list(args, 2)?;
                let mut emit = |run: &[annal_store::Row]| {
                    for rows in run.chunks(ROWS_PER_PART) {
                        part(Value::List(rows.iter().map(|row| {
                            let mut bytes = Vec::new();
                            row.write(&mut bytes);
                            Value::Bytes(bytes)
                        }).collect()));
                    }
                };
                log.rows_in(num(&a[0])?, num(&a[1])?, &mut emit).map(int).map_err(store)
            }
            "log.snapshot" => {
                let Value::Bytes(root) = &list(args, 1)?[0] else { return Err(bad()) };
                let root = Hash(root.as_slice().try_into().map_err(|_| bad())?);
                log.snapshot(root).map(|()| Value::Nil).map_err(store)
            }
            "log.branch" => {
                let a = list(args, 2)?;
                let Value::Text(name) = &a[0] else { return Err(bad()) };
                log.branch(name, num(&a[1])?).map(|()| Value::Nil).map_err(store)
            }
            "log.checkout" => {
                let Value::Text(name) = &list(args, 1)?[0] else { return Err(bad()) };
                if !log.branches().any(|b| b == name) {
                    return Err(Fault { code: STORE, text: "no such branch".into() });
                }
                // Checking out reopens the log on the other branch; if that fails the world stays closed.
                let log = self.log.take().ok_or_else(closed)?.checkout(name).map_err(store)?;
                let next = log.next_seq();
                self.log = Some(log);
                Ok(int(next))
            }
            "log.audit" => {
                list(args, 0)?;
                let a = log.audit().map_err(store)?;
                let counts = [a.branches, a.segments, a.cold, a.rows, a.culled, a.snapshots, a.chunks, a.loose_files.len() as u64, a.cites_culled.len() as u64];
                Ok(Value::List(counts.into_iter().map(int).collect()))
            }
            _ => Err(Fault { code: NO_METHOD, text: format!("no call named {method}") }),
        }
    }
}
