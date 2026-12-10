//! Lorelog over a small hand-made record: recursion, negation by strata, "as of", "why", three-valued answers,
//! beliefs, and results that do not depend on the order of a body's atoms.

use annal_det::Value;
use annal_lorelog::standing::Standing;
use annal_lorelog::{program, query, Db, EvalError, Facts, Truth};
use annal_model::claims::{ClaimKind, Rank};
use annal_model::{Kind, Schema};
use annal_store::Row;

const CK: ClaimKind = ClaimKind { kind: 3, subject: 1, holder: 2 };

fn schema() -> Schema {
    Schema::new(vec![
        Kind::new(1, "t.founded", &[(1, "place")]),
        Kind::new(2, "t.road", &[(1, "from"), (2, "to")]),
        Kind::new(3, "t.said", &[(1, "subject"), (2, "holder")]),
        Kind::new(4, "t.burned", &[(1, "place")]),
    ])
    .unwrap()
}

/// Places 1..=5 founded; roads 1-2, 2-3, 3-4 (5 alone); place 3 burned, caused by the road 2-3; a holder 9 says
/// place 3's property 1 is 7, then 8.
fn rows(schema: &Schema) -> Vec<Row> {
    let mut rows = Vec::new();
    let mut push = |kind: u32, time: u32, roles: Vec<(u32, u64)>, causes: Vec<u64>, body: Value| {
        let seq = rows.len() as u64;
        rows.push(Row { seq, kind, time, precision: 0, roles, causes, payload: schema.write(kind, body).unwrap() });
    };
    for p in 1..=5 {
        push(1, 0, vec![(1, p)], vec![], Value::List(vec![]));
    }
    for (a, b) in [(1, 2), (2, 3), (3, 4)] {
        push(2, 10, vec![(1, a), (2, b)], vec![], Value::List(vec![]));
    }
    push(4, 20, vec![(1, 3)], vec![6], Value::List(vec![]));
    push(3, 30, vec![(1, 3), (2, 9)], vec![8], ClaimKind::body(1, Value::Int(7), Rank::Normal));
    push(3, 40, vec![(1, 3), (2, 9)], vec![8], ClaimKind::body(1, Value::Int(8), Rank::Preferred));
    rows
}

const LINKS: &str = r#"
% roads join places both ways; reach is the closure
link(A, B) :- event(R, "t.road", _), role(R, 1, A), role(R, 2, B).
link(A, B) :- link(B, A).
reach(A, B) :- link(A, B).
reach(A, C) :- reach(A, B), link(B, C).
place(P) :- event(S, "t.founded", _), role(S, 1, P).
alone(P) :- place(P), not linked(P).
linked(P) :- link(P, _).
burned_by_road(P, R) :- event(B, "t.burned", _), role(B, 1, P), cause(B, R), event(R, "t.road", _).
"#;

#[test]
fn recursion_negation_why_and_three_values() {
    let schema = schema();
    let rows = rows(&schema);
    let facts = Facts { rows: &rows, schema: &schema, claims: &[CK], as_of: rows.len() as u64 };
    let db = Db::from_text(LINKS, &facts).unwrap();
    let reach = db.query_text("?- reach(1, X).").unwrap();
    assert_eq!(reach.rows.iter().map(|(t, _)| t[0]).collect::<Vec<_>>(), vec![1, 2, 3, 4], "1 reaches round and back");
    assert_eq!(db.query_text("?- alone(P).").unwrap().rows.iter().map(|(t, _)| t[0]).collect::<Vec<_>>(), vec![5]);
    let (t, why) = &db.query_text("?- burned_by_road(P, R).").unwrap().rows[0];
    assert_eq!(t, &vec![3, 6]);
    assert_eq!(why, &vec![6, 8], "why: the road and the burning");
    assert_eq!(db.ask_text("?- reach(1, 4).").unwrap(), Truth::Yes);
    assert_eq!(db.ask_text("?- reach(1, 5).").unwrap(), Truth::No, "complete up to now: no");
    // Beliefs: holder 9 now holds 8 (preferred, later); nobody else holds a view.
    assert_eq!(db.ask_text("?- believes(9, 3, 1, 8).").unwrap(), Truth::Yes);
    assert_eq!(db.ask_text("?- believes(9, 3, 1, 7).").unwrap(), Truth::No);
    assert_eq!(db.ask_text("?- believes(4, 3, 1, 8).").unwrap(), Truth::Unknown, "a holder with no view");
    assert_eq!(db.query_text("?- believes(H, S, P, V).").unwrap().rows.len(), 1);
}

#[test]
fn as_of_and_answers_that_never_reverse() {
    let schema = schema();
    let rows = rows(&schema);
    // As of row 6 the road 2-3 is not yet laid: 1 does not reach 3. As of the end it does.
    let early = Db::from_text(LINKS, &Facts { rows: &rows[..9], schema: &schema, claims: &[CK], as_of: 6 }).unwrap();
    assert_eq!(early.ask_text("?- reach(1, 3).").unwrap(), Truth::No);
    let later = Db::from_text(LINKS, &Facts { rows: &rows, schema: &schema, claims: &[CK], as_of: 6 }).unwrap();
    assert_eq!(later.ask_text("?- reach(1, 3).").unwrap(), Truth::No, "as of 6 stays no however the record grows");
    // Asked past what is recorded: unknown, until the record gets there.
    let past = Db::from_text(LINKS, &Facts { rows: &rows[..9], schema: &schema, claims: &[CK], as_of: 100 }).unwrap();
    assert_eq!(past.ask_text("?- burned_by_road(5, R).").unwrap(), Truth::Unknown);
    assert_eq!(past.ask_text("?- reach(1, 4).").unwrap(), Truth::Yes, "a yes needs no complete record");
}

#[test]
fn results_do_not_depend_on_body_order() {
    let schema = schema();
    let rows = rows(&schema);
    let facts = Facts { rows: &rows, schema: &schema, claims: &[CK], as_of: rows.len() as u64 };
    let db = Db::from_text(LINKS, &facts).unwrap();
    let a = db.query(&query("?- link(A, B), reach(B, C), place(C), not linked(C).").unwrap()).unwrap();
    let b = db.query(&query("?- not linked(C), place(C), reach(B, C), link(A, B).").unwrap()).unwrap();
    let vals = |x: &annal_lorelog::Answers, order: &[&str]| -> Vec<Vec<i64>> {
        let idx: Vec<usize> = order.iter().map(|v| x.vars.iter().position(|w| w == v).unwrap()).collect();
        let mut out: Vec<Vec<i64>> = x.rows.iter().map(|(t, _)| idx.iter().map(|&i| t[i]).collect()).collect();
        out.sort();
        out
    };
    assert_eq!(vals(&a, &["A", "B", "C"]), vals(&b, &["A", "B", "C"]));
    let reach = db.query_text("?- reach(A, B).").unwrap();
    let flipped = Db::from_text(&LINKS.replace("reach(A, C) :- reach(A, B), link(B, C).", "reach(A, C) :- link(B, C), reach(A, B)."), &facts).unwrap();
    assert_eq!(reach.rows.iter().map(|r| &r.0).collect::<Vec<_>>(), flipped.query_text("?- reach(A, B).").unwrap().rows.iter().map(|r| &r.0).collect::<Vec<_>>());
}

#[test]
fn bad_programs_are_refused() {
    let schema = schema();
    let rows = rows(&schema);
    let facts = Facts { rows: &rows, schema: &schema, claims: &[], as_of: 99 };
    let p = |t: &str| Db::new(&program(t).unwrap(), &facts).err();
    assert_eq!(p("a(X) :- event(Y, _, _)."), Some(EvalError::Unsafe("X".into())));
    assert!(matches!(p("a(X) :- event(X, _, _), not b(X). b(X) :- event(X, _, _), not a(X)."), Some(EvalError::NotStratified(_))), "negation through recursion");
    assert!(matches!(p("a(X) :- event(X, \"no.such\", _)."), Some(EvalError::UnknownName(_))));
    assert!(matches!(p("a(X) :- nothing(X)."), Some(EvalError::UnknownPredicate(_))));
    assert!(matches!(p("a(X) :- event(X, _)."), Some(EvalError::Arity(_))));
    assert!(program("a(X) :- ").is_err() && query("a(X).").is_err());
}

#[test]
fn standing_aggregates_equal_recomputation() {
    let schema = schema();
    let rows = rows(&schema);
    let mut s = Standing::new(15);
    for chunk in rows.chunks(3) {
        s.apply(chunk);
        s.apply(chunk); // a repeat counts once
    }
    assert_eq!(s, Standing::recompute(15, &rows));
    assert_eq!(s.in_era(0, 2), 3);
    assert_eq!(s.by_kind[&3], 2);
}
