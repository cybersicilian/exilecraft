//! The schema: which kinds of event a world records, the roles an entity may have in each, and how each kind's
//! payload has changed over time.
//!
//! A payload is the canonical value `[version, body]`: the kind's schema version when the row was written, from 1,
//! and the body in that version's shape. The kernel's row has no version field and needs none: this is the
//! model's convention, inside the payload the kernel carries untouched.
//!
//! When a kind's shape changes it gains an **upcaster**, a function from the old version's body to the next
//! one's. Upcasters are total (a function from value to value, with no way to fail) and run when a row is read,
//! oldest step first, so the reader always sees the current shape. Old segments are never rewritten: the stored
//! bytes stay as they were sealed, and their hashes with them.

use annal_det::Value;
use annal_store::{Row, CULLED};
use std::collections::BTreeMap;

/// A step from one version of a kind's body to the next. It must give a body for anything it is handed.
pub type Upcast = fn(Value) -> Value;

/// The keys an event is found by, beyond the kernel's own (entity, kind, time, cause): each a tag the pack chooses
/// (name, child of, site, cell) and the key's bytes, which sort as the pack wants them ranged over. It is handed
/// the row and its body in the kind's current shape.
pub type Keys = fn(&Row, &Value) -> Vec<(u32, Vec<u8>)>;

/// The span of time an event covers, first tick to last, when it covers one (a reign, a war, a residence).
pub type Span = fn(&Row, &Value) -> Option<(u32, u32)>;

#[derive(Clone, Debug)]
pub struct Kind {
    pub id: u32,
    pub name: String,
    /// The roles an entity may have in an event of this kind: (role id, name).
    pub roles: Vec<(u32, String)>,
    /// `upcasts[i]` turns version `i + 1` into version `i + 2`.
    pub upcasts: Vec<Upcast>,
    /// The keys the kind's events are indexed by, if it declares any.
    pub keys: Option<Keys>,
    /// The span the kind's events cover, if it declares one.
    pub span: Option<Span>,
}

impl Kind {
    pub fn new(id: u32, name: &str, roles: &[(u32, &str)]) -> Kind {
        Kind { id, name: name.into(), roles: roles.iter().map(|(id, name)| (*id, (*name).to_owned())).collect(), upcasts: Vec::new(), keys: None, span: None }
    }

    /// The same kind, its events found by the span of time `span` gives.
    pub fn spanned(mut self, span: Span) -> Kind {
        self.span = Some(span);
        self
    }

    /// The same kind, its events found by the keys `keys` gives.
    pub fn indexed(mut self, keys: Keys) -> Kind {
        self.keys = Some(keys);
        self
    }

    /// The same kind one version on: `step` turns the version before into the new one.
    pub fn then(mut self, step: Upcast) -> Kind {
        self.upcasts.push(step);
        self
    }

    /// The version rows of this kind are written at now.
    pub fn version(&self) -> u32 {
        self.upcasts.len() as u32 + 1
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum SchemaError {
    /// Two kinds with one id or one name, a reserved id, or a kind naming a role twice.
    BadKind(u32),
    UnknownKind(u32),
    /// A role the kind does not have.
    UnknownRole { kind: u32, role: u32 },
    /// A payload that is not `[version, body]`.
    Malformed,
    /// Written by a schema newer than this one: this reader must not guess at it.
    Newer { kind: u32, version: u64, known: u32 },
}

/// What a row says, in the kind's current shape.
#[derive(Debug, Clone, PartialEq)]
pub enum Read {
    /// The body, and the version it was stored at.
    Event { body: Value, stored: u32 },
    /// The row's detail was culled: only its place and time remain.
    Culled,
}

#[derive(Clone, Debug, Default)]
pub struct Schema {
    kinds: BTreeMap<u32, Kind>,
    names: BTreeMap<String, u32>,
}

impl Schema {
    pub fn new(kinds: Vec<Kind>) -> Result<Schema, SchemaError> {
        let mut schema = Schema::default();
        for kind in kinds {
            let twice = kind.roles.iter().enumerate().any(|(i, r)| kind.roles[..i].iter().any(|q| q.0 == r.0 || q.1 == r.1));
            if kind.id == CULLED || twice || schema.kinds.contains_key(&kind.id) || schema.names.insert(kind.name.clone(), kind.id).is_some() {
                return Err(SchemaError::BadKind(kind.id));
            }
            schema.kinds.insert(kind.id, kind);
        }
        Ok(schema)
    }

    pub fn kind(&self, id: u32) -> Result<&Kind, SchemaError> {
        self.kinds.get(&id).ok_or(SchemaError::UnknownKind(id))
    }

    /// Every kind, by id.
    pub fn kinds(&self) -> impl Iterator<Item = &Kind> {
        self.kinds.values()
    }

    pub fn named(&self, name: &str) -> Option<&Kind> {
        self.names.get(name).and_then(|id| self.kinds.get(id))
    }

    /// The payload for an event of `kind` with `body` in the current shape.
    pub fn write(&self, kind: u32, body: Value) -> Result<Vec<u8>, SchemaError> {
        Ok(Value::List(vec![Value::Int(i64::from(self.kind(kind)?.version())), body]).encode())
    }

    /// Whether an event of `kind` may be appended with these roles: the kind is known and has each role.
    pub fn admit(&self, kind: u32, roles: &[(u32, u64)]) -> Result<(), SchemaError> {
        let known = self.kind(kind)?;
        match roles.iter().find(|(role, _)| known.roles.iter().all(|r| r.0 != *role)) {
            Some((role, _)) => Err(SchemaError::UnknownRole { kind, role: *role }),
            None => Ok(()),
        }
    }

    /// What `row` says, brought up to the kind's current shape. The row is not changed.
    pub fn read(&self, row: &Row) -> Result<Read, SchemaError> {
        if row.kind == CULLED {
            return Ok(Read::Culled);
        }
        let kind = self.kind(row.kind)?;
        let Ok(Value::List(mut parts)) = Value::decode(&row.payload) else { return Err(SchemaError::Malformed) };
        let (Some(mut body), Some(Value::Int(version)), true) = (parts.pop(), parts.pop(), parts.is_empty()) else { return Err(SchemaError::Malformed) };
        if version < 1 {
            return Err(SchemaError::Malformed);
        }
        if version > i64::from(kind.version()) {
            return Err(SchemaError::Newer { kind: kind.id, version: version as u64, known: kind.version() });
        }
        for step in &kind.upcasts[version as usize - 1..] {
            body = step(body);
        }
        Ok(Read::Event { body, stored: version as u32 })
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_det::{Fix, Map, Stream};
    use annal_store::dir::{Dir, MemDir};
    use annal_store::Log;

    const BIRTH: u32 = 1;
    const TRADE: u32 = 2;

    fn text(s: &str) -> Value {
        Value::Text(s.into())
    }

    /// Births, version 2: the name became `[given, family]`. Anything that was not a name is kept, unnamed.
    fn split_name(body: Value) -> Value {
        match body {
            Value::Text(name) => {
                let (given, family) = name.split_once(' ').unwrap_or((name.as_str(), ""));
                Value::List(vec![text(given), text(family)])
            }
            other => Value::List(vec![text(""), text(""), other]),
        }
    }

    /// Births, version 3: a third field, the season of birth, unknown for the old rows.
    fn add_season(body: Value) -> Value {
        match body {
            Value::List(mut fields) if fields.len() == 2 => {
                fields.push(Value::Nil);
                Value::List(fields)
            }
            other => Value::List(vec![text(""), text(""), Value::Nil, other]),
        }
    }

    fn schema() -> Schema {
        let birth = Kind::new(BIRTH, "birth", &[(1, "child"), (2, "mother"), (3, "father")]).then(split_name).then(add_season);
        Schema::new(vec![birth, Kind::new(TRADE, "trade", &[(1, "seller"), (2, "buyer")])]).unwrap()
    }

    fn payload(version: i64, body: Value) -> Vec<u8> {
        Value::List(vec![Value::Int(version), body]).encode()
    }

    fn row(kind: u32, payload: Vec<u8>) -> Row {
        Row { seq: 0, kind, time: 0, precision: 0, roles: vec![], causes: vec![], payload }
    }

    #[test]
    fn old_rows_read_in_the_current_shape_and_are_never_rewritten() {
        let schema = schema();
        assert_eq!((schema.kind(BIRTH).unwrap().version(), schema.named("trade").map(|k| k.version())), (3, Some(1)));
        // A log written across three versions of the birth kind, the oldest rows sealed long ago.
        let mut log = Log::open(MemDir::default()).unwrap();
        log.append(BIRTH, 10, 0, vec![(1, 100)], vec![], payload(1, text("Ana Voss"))).unwrap();
        log.append(BIRTH, 11, 0, vec![(1, 101)], vec![], payload(1, text("Cher"))).unwrap();
        log.seal().unwrap();
        log.append(BIRTH, 20, 0, vec![(1, 102)], vec![], payload(2, Value::List(vec![text("Bo"), text("Lind")]))).unwrap();
        log.seal().unwrap();
        let now = Value::List(vec![text("Dee"), text("Okoro"), Value::Int(3)]);
        log.append(BIRTH, 30, 0, vec![(1, 103)], vec![], schema.write(BIRTH, now.clone()).unwrap()).unwrap();
        log.append(TRADE, 31, 0, vec![(1, 100), (2, 102)], vec![], schema.write(TRADE, Value::Int(40)).unwrap()).unwrap();
        log.seal().unwrap();

        let files = |log: &Log<MemDir>| -> Vec<(String, Vec<u8>)> { log.dir().list().unwrap().into_iter().map(|n| (n.clone(), log.dir().read(&n).unwrap().unwrap())).collect() };
        let before = files(&log);
        let read: Vec<Read> = log.rows().unwrap().iter().map(|r| schema.read(r).unwrap()).collect();
        let event = |fields: Vec<Value>, stored| Read::Event { body: Value::List(fields), stored };
        assert_eq!(
            read,
            vec![
                event(vec![text("Ana"), text("Voss"), Value::Nil], 1),
                event(vec![text("Cher"), text(""), Value::Nil], 1),
                event(vec![text("Bo"), text("Lind"), Value::Nil], 2),
                Read::Event { body: now, stored: 3 },
                Read::Event { body: Value::Int(40), stored: 1 },
            ]
        );
        assert_eq!(files(&log), before, "reading changed no stored byte");
        // Culled detail reads as culled, whatever its kind was.
        log.compact(0, 1, |r| r.seq == 1).unwrap();
        assert_eq!(schema.read(&log.rows().unwrap()[1]).unwrap(), Read::Culled);
    }

    fn any_value(s: &Stream, depth: u32) -> Value {
        match s.below(0, if depth == 0 { 6 } else { 8 }) {
            0 => Value::Nil,
            1 => Value::Bool(s.below(1, 2) == 0),
            2 => Value::Int(s.below(2, u64::MAX) as i64),
            3 => Value::Fix(Fix::from_raw(s.below(3, u64::MAX) as i64)),
            4 => Value::Bytes((0..s.below(4, 9)).map(|i| s.below(10 + i, 256) as u8).collect()),
            5 => Value::Text(["", "Ana Voss", "né", "a b c", "x"][s.below(5, 5) as usize].into()),
            6 => Value::List((0..s.below(6, 4)).map(|i| any_value(&s.child(i), depth - 1)).collect()),
            _ => Value::Map(Map::new((0..s.below(7, 3)).map(|i| (Value::Int(i as i64), any_value(&s.child(20 + i), depth - 1))).collect()).unwrap()),
        }
    }

    /// 3,000 seeded bodies of every shape, stored at every version: each reads, without a panic, at the current
    /// version, and the result is the steps applied one after another.
    #[test]
    fn upcasting_is_total() {
        let schema = schema();
        for case in 0..3_000u64 {
            let s = Stream::new(0x5C4E, case);
            let body = any_value(&s, 3);
            for version in 1..=3i64 {
                let Read::Event { body: read, stored } = schema.read(&row(BIRTH, payload(version, body.clone()))).unwrap() else { panic!("an event") };
                let by_hand = match version {
                    1 => add_season(split_name(body.clone())),
                    2 => add_season(body.clone()),
                    _ => body.clone(),
                };
                assert_eq!((read, stored), (by_hand, version as u32), "case {case}, version {version}");
            }
        }
    }

    #[test]
    fn what_the_schema_does_not_know_it_refuses() {
        let schema = schema();
        assert_eq!(schema.read(&row(BIRTH, payload(4, Value::Nil))), Err(SchemaError::Newer { kind: BIRTH, version: 4, known: 3 }));
        assert_eq!(schema.read(&row(9, payload(1, Value::Nil))), Err(SchemaError::UnknownKind(9)));
        for bad in [vec![], vec![1, 2, 3], Value::Int(1).encode(), Value::List(vec![Value::Int(1)]).encode(), payload(0, Value::Nil), Value::List(vec![text("1"), Value::Nil]).encode(), Value::List(vec![Value::Int(1), Value::Nil, Value::Nil]).encode()] {
            assert_eq!(schema.read(&row(BIRTH, bad)), Err(SchemaError::Malformed));
        }
        assert_eq!(schema.admit(TRADE, &[(1, 5), (2, 6)]), Ok(()));
        assert_eq!(schema.admit(TRADE, &[(1, 5), (3, 6)]), Err(SchemaError::UnknownRole { kind: TRADE, role: 3 }));
        assert_eq!(schema.admit(7, &[]), Err(SchemaError::UnknownKind(7)));
        assert!(schema.write(7, Value::Nil).is_err());
        let twice = |kinds| Schema::new(kinds).unwrap_err();
        assert_eq!(twice(vec![Kind::new(1, "a", &[]), Kind::new(1, "b", &[])]), SchemaError::BadKind(1));
        assert_eq!(twice(vec![Kind::new(1, "a", &[]), Kind::new(2, "a", &[])]), SchemaError::BadKind(2));
        assert_eq!(twice(vec![Kind::new(CULLED, "gone", &[])]), SchemaError::BadKind(CULLED));
        assert_eq!(twice(vec![Kind::new(3, "c", &[(1, "x"), (1, "y")])]), SchemaError::BadKind(3));
    }
}
