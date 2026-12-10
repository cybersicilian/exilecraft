//! U11's check on a small plan (#3176): a tier's retention keeps every row's place, the era digests count exactly
//! what was culled, the packaged archive verifies and fails when a byte changes, and the bundled Python decoder reads
//! the archive's log. The overworld's size and peak memory are measured with `--example generate` (see the plan).

use annal_archive::{package, verify, ERA};
use annal_det::Value;
use annal_history::tier::{generate, Tier, BULK};
use annal_model::schema::Read;
use annal_std_geo::plan::{Plan, PlanConfig};
use annal_store::dir::FsDir;
use annal_store::{Dir, MemDir, CULLED};

fn small() -> Plan {
    Plan::build(PlanConfig { seed: 2027, radius: 400, cell: 16, regions: 60, ores_per_region: 3, ore_kinds: 6, caves_per_region: 2 }, 4)
}

#[test]
fn standard_culls_what_its_digests_count_and_the_archive_reads_back() {
    let plan = small();
    let (world, _, kept) = generate(&plan, Tier::Standard, Some(300), 4).unwrap();
    let rows = world.log.rows().unwrap();
    assert_eq!(rows.len() as u64, world.log.next_seq(), "every row keeps its place");
    assert!(rows.windows(2).all(|w| w[0].seq + 1 == w[1].seq));
    assert_eq!(kept.eras, 2, "two whole centuries before the last are digested");
    let mut counted = 0u64;
    for r in rows.iter().filter(|r| r.kind == ERA) {
        let Read::Event { body: Value::List(pairs), .. } = world.schema.read(r).unwrap() else { panic!("an era row") };
        for p in pairs {
            let Value::List(kv) = p else { panic!() };
            let [Value::Int(k), Value::Int(n)] = kv.as_slice() else { panic!() };
            assert!(BULK.contains(&(*k as u32)));
            counted += *n as u64;
        }
    }
    let culled = rows.iter().filter(|r| r.kind == CULLED).count() as u64;
    eprintln!("standard: {} rows, {culled} culled, {} kept for a reference, {counted} counted; {:?}", rows.len(), kept.compacted.kept_for_a_reference, kept.compacted);
    assert!(culled > 0);
    assert_eq!(culled + kept.compacted.kept_for_a_reference, counted, "the digests count exactly the rows the cull picked");
    assert!(kept.compacted.after < kept.compacted.before, "segments merged");

    let mut out = MemDir::default();
    let pkg = package(&world.log, &world.schema, &mut out, Some(b"\0asm")).unwrap();
    assert_eq!(verify(&out).unwrap(), pkg.files - 1, "every file but the fixity list is listed");
    let name = out.list().unwrap().into_iter().find(|n| n.starts_with("seg-")).unwrap();
    let mut bytes = out.read(&name).unwrap().unwrap();
    bytes[10] ^= 1;
    out.write_atomic(&name, &bytes).unwrap();
    assert!(verify(&out).is_err(), "a changed byte fails fixity");
}

#[test]
fn full_keeps_every_row_and_the_python_decoder_reads_the_archive() {
    let plan = small();
    let (world, _, kept) = generate(&plan, Tier::Full, Some(150), 4).unwrap();
    assert_eq!(kept.compacted.culled, 0);
    let dir = std::env::temp_dir().join(format!("annal-archive-{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&dir);
    let mut out = FsDir::open(&dir).unwrap();
    package(&world.log, &world.schema, &mut out, None).unwrap();
    assert!(verify(&out).is_ok());
    let decoder = dir.join(annal_archive::DECODE_PY_FILE);
    let run = std::process::Command::new("python3").arg(&decoder).arg(&dir).output();
    let Ok(run) = run else {
        eprintln!("no python3: the decoder was not run");
        return;
    };
    let said = String::from_utf8_lossy(&run.stdout).to_string();
    eprintln!("decoder: {said}{}", String::from_utf8_lossy(&run.stderr));
    assert!(run.status.success());
    assert!(said.starts_with(&format!("rows {} ", world.log.next_seq())), "the bundled decoder reads every row");
    let _ = std::fs::remove_dir_all(&dir);
}
