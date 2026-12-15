//! U8's check (#3173): a 3,000-year soak of every standard pack together stays in band, century by century, and
//! every row it writes is of a kind its schema declares. U9's (#3174): in the same soak a default causes a war: some
//! war's first cause is a defaulted loan. U10's (#3175): wars are fought as campaigns, conquests caused by battles;
//! story patterns are sifted incrementally a year at a time in under a millisecond a year on average; standing
//! aggregates kept a year at a time equal their recomputation; Lorelog finds the debt wars; era metrics stay in band.
//! #3196: living places and people hold steady from year 300 to 3,000 (`ANNAL_SEED` picks another seed).

use annal_slice::{Config, World};
use std::collections::BTreeSet;

/// What one century mark looks like.
#[derive(Debug)]
struct Mark {
    year: u32,
    living: usize,
    people: u64,
    cultures: usize,
    fertility: u32,
    pollution: u64,
    tales: usize,
    /// Mean field, forest and hunger over living places.
    field: u32,
    forest: u32,
    hungry: u64,
}

fn mark(w: &World, year: u32) -> Mark {
    let living: Vec<_> = w.regions.iter().filter(|r| r.living()).collect();
    Mark {
        year,
        living: living.len(),
        people: living.iter().filter_map(|r| r.people.as_ref()).map(|p| p.pool.total()).sum(),
        cultures: living.iter().filter_map(|r| r.culture.as_ref()).map(|c| c.id).collect::<BTreeSet<_>>().len(),
        fertility: living.iter().filter_map(|r| r.land).map(|l| l.fertility).sum::<u32>() / living.len().max(1) as u32,
        pollution: living.iter().filter_map(|r| r.land).map(|l| l.pollution).max().unwrap_or(0),
        tales: w.tales.iter().filter(|t| year < t.year + annal_slice::TALE_LIFE).count(),
        field: living.iter().filter_map(|r| r.land).map(|l| l.field).sum::<u32>() / living.len().max(1) as u32,
        forest: living.iter().filter_map(|r| r.land).map(|l| l.forest).sum::<u32>() / living.len().max(1) as u32,
        hungry: living.iter().map(|r| r.hungry).sum::<u64>() / living.len().max(1) as u64,
    }
}

/// #3214: the same bands hold with whole-cohort demotion on (everything but the last century coarse).
#[test]
fn the_soak_stays_in_band_with_cohorts_demoted() {
    let seed: u64 = std::env::var("ANNAL_SEED").ok().and_then(|s| s.parse().ok()).unwrap_or(3_000);
    let cfg = Config { seal_every: 50, fine_years: Some(100), ..Config::new(seed, 30, 3_000, 4) };
    let mut w = World::new(cfg).unwrap();
    let mut marks = Vec::new();
    for year in 0..cfg.years {
        w.year(year).unwrap();
        if year % 100 == 99 {
            marks.push(mark(&w, year));
        }
    }
    w.log.seal().unwrap();
    for m in marks.iter().filter(|m| m.year >= 300) {
        assert!((18..=30).contains(&m.living), "{m:?}: living places in band");
        assert!(m.people >= 150 * m.living as u64 && m.people <= 2_500 * m.living as u64, "{m:?}: people in band");
        assert!((1..=30).contains(&m.cultures), "{m:?}: cultures in band");
        assert!(m.fertility >= 100 && m.pollution <= 1_000 && m.tales <= 600, "{m:?}: soil, pollution and tales in band");
    }
    let mean = |ms: &[&Mark]| ms.iter().map(|m| m.people).sum::<u64>() / ms.len().max(1) as u64;
    let early: Vec<&Mark> = marks.iter().filter(|m| (300..800).contains(&m.year)).collect();
    let late: Vec<&Mark> = marks.iter().filter(|m| m.year >= 2_500).collect();
    assert!(5 * mean(&late) >= 4 * mean(&early), "people hold steady: {} early, {} late", mean(&early), mean(&late));
    let rows = w.log.rows().unwrap();
    let count = |k: u32| rows.iter().filter(|r| r.kind == k).count();
    let last = rows.iter().filter(|r| r.kind == annal_std_demography::DEMOTED).map(|r| r.time / annal_slice::YEAR_DAYS).max().unwrap_or(0);
    println!("demotion: {} rows, {} digests standing for {} promotions, the last in year {last}", rows.len(), count(annal_std_demography::DEMOTED), count(annal_std_demography::PROMOTED));
    assert!(count(annal_std_demography::DEMOTED) > 1_000 && last < 2_900, "cohorts are demoted, and only past the fine window");
    assert_eq!(count(annal_std_demography::CULLED_BACK), rows.iter().filter(|r| r.kind == annal_std_demography::CULLED_BACK && r.time / annal_slice::YEAR_DAYS >= 2_899).count(), "in coarse years the fold takes the elders before a cull does");
    for row in &rows {
        w.schema.admit(row.kind, &row.roles).unwrap();
    }
}

#[test]
fn a_three_thousand_year_soak_stays_in_band() {
    let seed: u64 = std::env::var("ANNAL_SEED").ok().and_then(|s| s.parse().ok()).unwrap_or(3_000);
    let cfg = Config { seal_every: 50, ..Config::new(seed, 30, 3_000, 4) };
    let mut w = World::new(cfg).unwrap();
    let started = std::time::Instant::now();
    let mut marks = Vec::new();
    let mut sifter = annal_std_sifting::Sifter::new(annal_std_sifting::patterns(&w.schema, annal_std_sifting::STANDARD).unwrap());
    let mut standing = annal_lorelog::standing::Standing::new(100 * annal_slice::YEAR_DAYS);
    let (mut sifting, mut slowest, mut digests) = (std::time::Duration::ZERO, std::time::Duration::ZERO, Vec::new());
    for year in 0..cfg.years {
        let from = w.log.next_seq();
        w.year(year).unwrap();
        let mut fresh = Vec::new();
        w.log.rows_in(from, w.log.next_seq(), |rows| fresh.extend_from_slice(rows)).unwrap();
        let t = std::time::Instant::now();
        digests.extend(sifter.feed_all(&fresh));
        let took = t.elapsed();
        sifting += took;
        slowest = slowest.max(took);
        standing.apply(&fresh);
        if year % 100 == 99 {
            marks.push(mark(&w, year));
        }
    }
    w.log.seal().unwrap();
    let rows = w.log.rows().unwrap();
    println!("soak: {} rows in {:?}", rows.len(), started.elapsed());
    for m in &marks {
        println!("{m:?}");
    }
    for m in marks.iter().filter(|m| m.year >= 300) {
        assert!((18..=30).contains(&m.living), "{m:?}: living places in band (#3196: no slow decline)");
        assert!(m.people >= 150 * m.living as u64 && m.people <= 2_500 * m.living as u64, "{m:?}: people in band");
        assert!((1..=30).contains(&m.cultures), "{m:?}: cultures in band");
        assert!(m.fertility >= 100, "{m:?}: the soil not exhausted");
        assert!(m.pollution <= 1_000, "{m:?}: pollution bounded");
        assert!(m.tales <= 600, "{m:?}: tales bounded");
    }
    // #3196: no downward trend: the last five centuries hold at least four fifths of the people of centuries 3 to 7.
    let mean = |ms: &[&Mark]| ms.iter().map(|m| m.people).sum::<u64>() / ms.len().max(1) as u64;
    let early: Vec<&Mark> = marks.iter().filter(|m| (300..800).contains(&m.year)).collect();
    let late: Vec<&Mark> = marks.iter().filter(|m| m.year >= 2_500).collect();
    assert!(5 * mean(&late) >= 4 * mean(&early), "people hold steady: {} early, {} late", mean(&early), mean(&late));
    for row in &rows {
        w.schema.admit(row.kind, &row.roles).unwrap();
    }
    let kinds: BTreeSet<u32> = rows.iter().map(|r| r.kind).collect();
    let by_seq: std::collections::BTreeMap<u64, u32> = rows.iter().map(|r| (r.seq, r.kind)).collect();
    let wars: Vec<_> = rows.iter().filter(|r| r.kind == annal_std_kin_polity::WAR).collect();
    let for_default = wars.iter().filter(|r| r.causes.first().and_then(|c| by_seq.get(c)) == Some(&annal_std_economy::DEFAULTED)).count();
    let count = |k: u32| rows.iter().filter(|r| r.kind == k).count();
    println!("wars: {} ({for_default} for a default); loans {} lent, {} repaid, {} defaulted; {} places conquered; {} prices", wars.len(), count(annal_std_economy::LENT), count(annal_std_economy::REPAID), count(annal_std_economy::DEFAULTED), count(annal_std_kin_polity::CONQUERED), count(annal_std_economy::PRICED));
    assert!(for_default > 0, "a default causes a war");
    assert!(wars.iter().all(|r| !r.causes.is_empty()), "every war has a cause");
    for k in [annal_std_ecology::LAND, annal_std_culture::SPLIT, annal_std_demography::MIGRATED, annal_std_demography::EPIDEMIC, annal_std_artifacts::RUINED] {
        assert!(kinds.contains(&k), "kind {k} happens in three thousand years");
    }

    // U10: campaigns.
    let battles: BTreeSet<u64> = rows.iter().filter(|r| r.kind == annal_std_conflict::BATTLE).map(|r| r.seq).collect();
    let by_battle = rows.iter().filter(|r| r.kind == annal_std_kin_polity::CONQUERED && r.causes.iter().any(|c| battles.contains(c))).count();
    println!("campaigns: {} mustered, {} marches, {} battles, {} ended; {by_battle} conquests won in battle", count(annal_std_conflict::MUSTERED), count(annal_std_conflict::MARCHED), battles.len(), count(annal_std_conflict::ENDED));
    assert!(by_battle > 0 && by_battle == count(annal_std_kin_polity::CONQUERED), "every conquest is won in a battle");
    assert!(count(annal_std_conflict::MARCHED) > 0, "armies march");

    // U10: sifting, a year at a time.
    let mean = sifting / cfg.years;
    let names: Vec<&str> = sifter.patterns.iter().map(|p| p.name.as_str()).collect();
    let per: Vec<(&str, usize)> = names.iter().enumerate().map(|(i, n)| (*n, digests.iter().filter(|d| d.pattern == i).count())).collect();
    println!("sifting: {per:?}; {mean:?} a year on average, {slowest:?} at most; {} partial matches held", sifter.partial_count());
    assert!(mean < std::time::Duration::from_millis(1), "sifting costs under a millisecond a year");
    assert!(per.iter().find(|(n, _)| *n == "debt_war").is_some_and(|(_, k)| *k > 0), "the sifter finds debt wars");
    let again = annal_std_sifting::Sifter::new(sifter.patterns.clone()).feed_all(&rows);
    assert_eq!(again, digests, "sifting all at once finds what a year at a time found");
    for t in annal_std_sifting::presets() {
        let up = t.surface(&sifter.patterns, &digests);
        assert!(!up.is_empty() && up.len() <= t.per_era, "the {} temperament surfaces something", t.name);
    }

    // U10: standing aggregates and era metrics.
    assert_eq!(standing, annal_lorelog::standing::Standing::recompute(100 * annal_slice::YEAR_DAYS, &rows), "standing aggregates equal recomputation");
    let eras: Vec<(u64, u64, u64)> = (3..30).map(|e| (standing.in_era(e, annal_std_kin_polity::WAR), standing.in_era(e, annal_std_conflict::BATTLE), standing.in_era(e, annal_std_demography::EPIDEMIC))).collect();
    println!("eras from 300 (wars, battles, epidemics): {eras:?}");
    let politics: Vec<[u64; 5]> = (0..30).map(|e| [annal_std_kin_polity::FORMED, annal_std_kin_polity::FELL, annal_std_economy::LENT, annal_std_economy::DEFAULTED, annal_std_economy::REPAID].map(|k| standing.in_era(e, k))).collect();
    println!("eras (formed, fell, lent, defaulted, repaid): {politics:?}");
    let life: Vec<[u64; 6]> = (0..30).map(|e| [annal_std_artifacts::DESTROYED, annal_std_artifacts::RUINED, annal_std_demography::SETTLED, annal_std_demography::MIGRATED, annal_std_demography::EPIDEMIC, annal_std_artifacts::LAID].map(|k| standing.in_era(e, k))).collect();
    println!("eras (destroyed, ruined, settled, migrated, epidemic, laid): {life:?}");
    assert!(eras.iter().all(|&(wars, battles, _)| (1..=40).contains(&wars) && battles <= 120), "wars in every century, wars and battles in band");

    // #3208: intrigue as a mechanic. Plots change who rules: every crowning by coup rests on a strike, the strike on
    // its plot, the plot on what the old ruler did; the sifter finds them; Lorelog names the usurpers the same.
    use annal_std_kin_polity::court;
    let row_of: std::collections::BTreeMap<u64, &annal_store::Row> = rows.iter().map(|r| (r.seq, r)).collect();
    let role = |r: &annal_store::Row, role: u32| r.roles.iter().find(|(x, _)| *x == role).map(|(_, e)| *e);
    let first = |r: &annal_store::Row| match w.schema.read(r).unwrap() {
        annal_model::Read::Event { body: annal_det::Value::List(f), .. } => match f.first() {
            Some(annal_det::Value::Int(n)) => *n,
            _ => 0,
        },
        _ => 0,
    };
    let (mut coups, mut over_defeat, mut over_debt) = (0usize, 0usize, 0usize);
    let mut ruler: std::collections::BTreeMap<u64, u64> = std::collections::BTreeMap::new();
    for r in rows.iter().filter(|r| r.kind == court::CROWNED) {
        let polity = role(r, annal_std_kin_polity::POLITY).unwrap();
        assert_eq!(ruler.insert(polity, role(r, court::RULER).unwrap()), role(r, annal_std_kin_polity::LOSER), "the one crowned follows the one who ruled");
        if first(r) != court::BY_COUP {
            continue;
        }
        coups += 1;
        assert_ne!(role(r, court::RULER), role(r, annal_std_kin_polity::LOSER), "a coup changes who rules");
        let struck = row_of[&r.causes[0]];
        let plot = row_of[&struck.causes[0]];
        let grievance = row_of[&plot.causes[0]];
        assert_eq!((struck.kind, plot.kind), (court::STRUCK, court::PLOTTED));
        match first(plot) {
            court::OVER_DEFEAT => {
                over_defeat += 1;
                assert_eq!((grievance.kind, role(grievance, annal_std_kin_polity::LOSER)), (annal_std_kin_polity::CONQUERED, Some(polity)), "plotted against for a place lost");
            }
            court::OVER_DEBT => {
                over_debt += 1;
                assert_eq!(grievance.kind, annal_std_economy::DEFAULTED, "plotted against for a default");
            }
            _ => assert_eq!(grievance.kind, court::CROWNED, "ambition cites the crowning"),
        }
    }
    for (polity, c) in &w.courts {
        assert_eq!(ruler.get(polity), Some(&c.ruler), "the record's last crowning is who rules");
    }
    assert!(w.realm.polities.keys().all(|p| w.courts.contains_key(p)), "every polity has a court");
    let sifted = |name: &str| per.iter().find(|(n, _)| *n == name).map_or(0, |(_, k)| *k);
    println!("courts: {} crownings, {coups} by coup ({over_defeat} over a defeat, {over_debt} over a debt), {} plots, {} exposed, {} rulers died; sifted {} coups, {} falls after defeat, {} foiled plots", count(court::CROWNED), count(court::PLOTTED), count(court::EXPOSED), count(court::RULER_DIED), sifted("coup"), sifted("fall_after_defeat"), sifted("foiled_plot"));
    assert!(coups > 0 && over_defeat + over_debt > 0, "plots change who rules, some over what the ruler did");
    assert_eq!(count(court::PLOTTED), count(court::STRUCK) + count(court::EXPOSED) + w.courts.values().filter(|c| c.plot.is_some()).count() + rows.iter().filter(|r| r.kind == court::PLOTTED && !w.courts.contains_key(&role(r, annal_std_kin_polity::POLITY).unwrap()) && !rows.iter().any(|x| (x.kind == court::STRUCK || x.kind == court::EXPOSED) && x.causes.contains(&r.seq))).count(), "every plot strikes, is exposed, is still afoot, or fell with its polity");
    assert_eq!(sifted("coup"), coups, "the sifter finds every coup");
    assert!(sifted("fall_after_defeat") > 0 && sifted("foiled_plot") == count(court::EXPOSED), "the sifter finds the falls and the foiled plots");

    // U10: Lorelog over the whole record finds the debt wars the counts found.
    let t = std::time::Instant::now();
    let facts = annal_lorelog::Facts { rows: &rows, schema: &w.schema, claims: &[], as_of: w.log.next_seq() };
    let db = annal_lorelog::Db::from_text(r#"debt_war(W) :- event(W, "polity.war", _), cause(W, D), event(D, "economy.defaulted", _)."#, &facts).unwrap();
    let found = db.query_text("?- debt_war(W).").unwrap().rows.len();
    println!("lorelog: {found} debt wars over {} rows in {:?}", rows.len(), t.elapsed());
    assert_eq!(found, for_default);
    let db = annal_lorelog::Db::from_text(r#"usurper(P, X) :- event(C, "polity.crowned", _), cause(C, S), event(S, "polity.struck", _), role(C, 1, P), role(C, 6, X)."#, &facts).unwrap();
    assert_eq!(db.query_text("?- usurper(P, X).").unwrap().rows.len(), coups, "Lorelog finds the usurpers");
}
