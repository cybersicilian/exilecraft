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

/// Every ordering of a list, in a fixed order.
fn orderings<T: Clone>(items: &[T]) -> Vec<Vec<T>> {
    if items.len() <= 1 {
        return vec![items.to_vec()];
    }
    let mut out = Vec::new();
    for i in 0..items.len() {
        let mut rest = items.to_vec();
        let first = rest.remove(i);
        for mut tail in orderings(&rest) {
            tail.insert(0, first.clone());
            out.push(tail);
        }
    }
    out
}

/// Draft law M6 (#3208): the answers are one set for every order of a question's atoms and of a program's rules.
#[test]
fn every_body_order_and_every_rule_order_gives_the_same_answers() {
    let schema = schema();
    let rows = rows(&schema);
    let facts = Facts { rows: &rows, schema: &schema, claims: &[CK], as_of: rows.len() as u64 };
    let db = Db::from_text(LINKS, &facts).unwrap();
    let named = |x: &annal_lorelog::Answers| -> Vec<Vec<i64>> {
        let idx: Vec<usize> = ["A", "B", "C"].iter().map(|v| x.vars.iter().position(|w| w == v).unwrap()).collect();
        let mut out: Vec<Vec<i64>> = x.rows.iter().map(|(t, _)| idx.iter().map(|&i| t[i]).collect()).collect();
        out.sort();
        out
    };
    let atoms = ["link(A, B)", "reach(B, C)", "place(C)", "not alone(C)"];
    let all = orderings(&atoms);
    assert_eq!(all.len(), 24);
    let first = named(&db.query_text(&format!("?- {}.", all[0].join(", "))).unwrap());
    assert!(!first.is_empty(), "the question has answers to compare");
    for order in &all {
        assert_eq!(named(&db.query_text(&format!("?- {}.", order.join(", "))).unwrap()), first, "{order:?}");
    }
    // The rules in every rotation and reversed: each derived relation is the same set.
    let rules: Vec<&str> = LINKS.lines().filter(|l| l.contains(":-")).collect();
    let preds = ["link", "reach", "place", "alone", "linked", "burned_by_road"];
    let sorted = |db: &Db, p: &str| {
        let mut t = db.relation(p);
        t.sort();
        t
    };
    for turn in 0..rules.len() {
        for reversed in [false, true] {
            let mut order = rules.clone();
            order.rotate_left(turn);
            if reversed {
                order.reverse();
            }
            let other = Db::from_text(&order.join("\n"), &facts).unwrap();
            for p in preds {
                assert_eq!(sorted(&other, p), sorted(&db, p), "{p} with the rules turned {turn}, reversed {reversed}");
            }
        }
    }
}

/// Draft law M7 (#3208): asked as of a point, every question has the answer it had when the record ended there,
/// on every longer record; and past the record's end nothing is answered no.
#[test]
fn an_answer_as_of_a_point_is_the_same_on_every_longer_record() {
    let schema = schema();
    let rows = rows(&schema);
    let questions = ["?- reach(1, 2).", "?- reach(1, 3).", "?- reach(1, 4).", "?- reach(1, 5).", "?- alone(5).", "?- alone(3).", "?- burned_by_road(3, R).", "?- believes(9, 3, 1, 7).", "?- believes(9, 3, 1, 8).", "?- believes(4, 3, 1, 8)."];
    for point in 0..=rows.len() {
        let then = Db::from_text(LINKS, &Facts { rows: &rows[..point], schema: &schema, claims: &[CK], as_of: point as u64 }).unwrap();
        for longer in point..=rows.len() {
            let now = Db::from_text(LINKS, &Facts { rows: &rows[..longer], schema: &schema, claims: &[CK], as_of: point as u64 }).unwrap();
            for q in questions {
                assert_eq!(now.ask_text(q).unwrap(), then.ask_text(q).unwrap(), "{q} as of {point} on {longer} rows");
            }
        }
        // Asked past the end of what is recorded: never no; and a yes given there is still yes once the record gets
        // there, whatever rows came (a question on a negation or a belief is unknown until then).
        let past = Db::from_text(LINKS, &Facts { rows: &rows[..point], schema: &schema, claims: &[CK], as_of: rows.len() as u64 + 50 }).unwrap();
        let whole = Db::from_text(LINKS, &Facts { rows: &rows, schema: &schema, claims: &[CK], as_of: rows.len() as u64 }).unwrap();
        for q in questions {
            let early = past.ask_text(q).unwrap();
            assert_ne!(early, Truth::No, "{q} asked past row {point}");
            if early == Truth::Yes {
                assert_eq!(whole.ask_text(q).unwrap(), Truth::Yes, "{q}: a yes given at row {point} stands");
            }
        }
        assert_eq!(past.ask_text("?- alone(5).").unwrap(), Truth::Unknown, "a road may yet reach 5");
        assert_eq!(past.ask_text("?- believes(9, 3, 1, 7).").unwrap(), Truth::Unknown, "9 may yet say otherwise");
    }
}
