//! Keeps `FeatureKind` in step with the game's `Feature.Kind` (#3534): every kind the Java enum names must deserialize.
use std::path::PathBuf;

#[test]
fn every_java_feature_kind_deserializes() {
    let java = PathBuf::from(env!("CARGO_MANIFEST_DIR"))
        .join("../../exile-rules/src/main/java/com/cybersicilian/exile/rules/realm/world/Feature.java");
    let src = std::fs::read_to_string(&java).unwrap_or_else(|e| panic!("cannot read {}: {e}", java.display()));
    let body = src.split("enum Kind {").nth(1).expect("Kind enum").split("\n    }").next().unwrap();
    let kinds: Vec<&str> = body
        .lines()
        .map(str::trim)
        .filter(|l| !l.is_empty() && l.chars().all(|c| c.is_ascii_uppercase() || c == '_' || c == ','))
        .map(|l| l.trim_end_matches(','))
        .collect();
    assert!(kinds.len() >= 16, "parsed too few kinds: {kinds:?}");
    for k in kinds {
        let r: Result<exile_sim_rules::realm::world::FeatureKind, _> = serde_json::from_str(&format!("\"{k}\""));
        assert!(r.is_ok(), "module cannot read game feature kind {k}");
    }
}
