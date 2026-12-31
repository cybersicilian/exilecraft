//! Validate post-formation snapshots with the simulator's normal material and routing rules.
//! Accept only observations, never a copy of the expected pattern from the live machine.
use exile_sim_rules::factory::frame::{Fitting, Material, Pattern};
use serde::Deserialize;
use std::collections::{BTreeMap, BTreeSet};
use std::fs::File;
use std::io::{BufRead, BufReader};

#[derive(Deserialize)]
struct Observation {
    id: String,
    rotation: u8,
    variant: u8,
    palette: Vec<Material>,
    cells: Vec<[i32; 4]>,
    before: Vec<Fitting>,
    after: Vec<Fitting>,
}

fn verify(pattern: &Pattern, observed: &Observation) -> Result<usize, &'static str> {
    let mut live = BTreeMap::new();
    for &[x, y, z, i] in &observed.cells {
        let material = observed.palette.get(i as usize).ok_or("palette index")?;
        if live.insert([x, y, z], material.clone()).is_some() {
            return Err("two cells in one position");
        }
    }
    let clear = BTreeSet::new();
    let rot = observed.rotation;
    let check = |placed: &[Fitting]| pattern.validate_build(rot, &live, placed, &clear);
    let first = observed.before.first().ok_or("no installed fittings")?;
    if observed.after.is_empty() {
        return Err("missing remount");
    }
    check(&observed.before)?;
    check(&[])?;
    check(&observed.after)?;
    // Minecraft also attempts the duplicate, occupied and off-frame fits.
    let blocked = BTreeSet::from([(first.offset, first.face)]);
    if pattern
        .validate_build(rot, &live, &observed.before, &blocked)
        .is_ok()
    {
        return Err("accepted obstruction");
    }
    if check(&[first.clone(), first.clone()]).is_ok() {
        return Err("accepted duplicate");
    }
    let mut bad = first.clone();
    bad.offset = [0, 0, 0];
    bad.role = "panel".into();
    if check(&[bad]).is_ok() {
        return Err("accepted controller");
    }
    // Additional negative controls on handoff.
    let original = live.remove(&first.offset).ok_or("missing support")?;
    if pattern
        .validate_build(rot, &live, &observed.before, &clear)
        .is_ok()
    {
        return Err("accepted missing frame");
    }
    live.insert(
        first.offset,
        Material {
            id: "minecraft:air".into(),
            ..Material::default()
        },
    );
    if pattern
        .validate_build(rot, &live, &observed.before, &clear)
        .is_ok()
    {
        return Err("accepted air support");
    }
    live.insert(first.offset, original.clone());
    live.insert([10000, 0, 0], original);
    if pattern
        .validate_build(rot, &live, &observed.before, &clear)
        .is_ok()
    {
        return Err("grew beyond footprint");
    }
    Ok(observed.cells.len())
}

pub fn run(plans: &str, samples: &str) {
    let definitions: BTreeMap<String, Pattern> =
        serde_json::from_reader(File::open(plans).unwrap()).unwrap();
    let mut expected = BTreeSet::new();
    for id in definitions.keys() {
        for variant in [1, 2] {
            expected.insert((id.clone(), variant));
        }
    }
    let mut defects = 0;
    for line in BufReader::new(File::open(samples).unwrap()).lines() {
        let row: Observation = serde_json::from_str(&line.unwrap()).expect("malformed live sample");
        assert!(
            expected.remove(&(row.id.clone(), row.variant)),
            "duplicate or foreign sample"
        );
        match verify(&definitions[&row.id], &row) {
            Ok(cells) => println!(
                "{},{},{},{},{},{}",
                row.id,
                row.variant,
                row.rotation,
                cells,
                row.before.len(),
                row.after.len()
            ),
            Err(reason) => {
                defects += 1;
                eprintln!("{} layout {}: {}", row.id, row.variant, reason);
            }
        }
    }
    assert!(expected.is_empty(), "unobserved designs {expected:?}");
    assert_eq!(defects, 0, "construction disagreements");
}
