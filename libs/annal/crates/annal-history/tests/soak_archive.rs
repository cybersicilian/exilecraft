//! #3184: a 3,000-year soak archive passes the audit. The slice runs three millennia, the bulk rows of every whole
//! century but the last are digested and culled, every segment is compacted, and then: the audit finds the chain
//! whole, no row citing a culled one and no loose file; a fold over the compacted log equals the fold over the
//! original for every row not culled; and the packaged archive verifies.

use annal_archive::{compact_all, digest_eras, package, verify};
use annal_history::tier::{schema, BULK, ERA_DAYS};
use annal_slice::{Config, World};
use annal_store::{MemDir, Row, CULLED};

fn fold(rows: &[Row], keep: impl Fn(&Row) -> bool) -> annal_det::Hash {
    let mut bytes = Vec::new();
    for r in rows.iter().filter(|r| keep(r)) {
        bytes.extend(r.seq.to_le_bytes());
        bytes.extend(r.kind.to_le_bytes());
        bytes.extend(r.time.to_le_bytes());
        for (role, e) in &r.roles {
            bytes.extend(role.to_le_bytes());
            bytes.extend(e.to_le_bytes());
        }
        for c in &r.causes {
            bytes.extend(c.to_le_bytes());
        }
        bytes.extend(&r.payload);
    }
    annal_det::Hash::of(&bytes)
}

#[test]
fn a_three_thousand_year_archive_passes_the_audit() {
    let cfg = Config { seal_every: 50, ..Config::new(3_000, 30, 3_000, 4) };
    let mut world = World::run(cfg).unwrap();
    world.schema = schema();
    world.log.seal().unwrap();
    let original = world.log.rows().unwrap();
    let before = (original.last().unwrap().time / ERA_DAYS) * ERA_DAYS - ERA_DAYS;
    let eras = digest_eras(&mut world.log, &world.schema, ERA_DAYS, before, &BULK).unwrap();
    let compacted = compact_all(&mut world.log, |r| r.time < before && BULK.contains(&r.kind)).unwrap();
    let audit = world.log.audit().unwrap();
    println!("3,000 years: {} rows, {eras} eras digested, {compacted:?}; audit {:?}", original.len(), (audit.segments, audit.cold, audit.rows, audit.culled));
    assert!(audit.cites_culled.is_empty(), "no row cites a culled row");
    assert_eq!(world.log.sweep().unwrap(), audit.loose_files.len());
    assert!(world.log.audit().unwrap().loose_files.is_empty(), "after a sweep nothing is loose");
    assert!(audit.culled > 0 && audit.cold > 0);

    // Compaction preserves results: every row not culled folds the same as before.
    let after = world.log.rows().unwrap();
    let culled: std::collections::BTreeSet<u64> = after.iter().filter(|r| r.kind == CULLED).map(|r| r.seq).collect();
    assert_eq!(fold(&after[..original.len()], |r| !culled.contains(&r.seq)), fold(&original, |r| !culled.contains(&r.seq)));
    assert!(culled.iter().all(|s| !original.iter().any(|r| r.causes.contains(s))), "culled only at zero references");

    let mut out = MemDir::default();
    let pkg = package(&world.log, &world.schema, &mut out, None).unwrap();
    assert_eq!(verify(&out).unwrap(), pkg.files - 1, "every file but the fixity list verifies");
}
