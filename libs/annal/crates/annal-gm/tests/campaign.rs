//! U12's check (#3177): a demonstration campaign with no Exilecraft content. A table plays three sessions over a
//! small generic world: the party's deeds are recorded (a repeat is taken once), told where they happened and spread,
//! so the party's fame grows; a place's beliefs include them; the vault exports, imports with a new session's deeds,
//! and the world rebuilt from the campaign file is the same.

use annal_gm::{ask, export, fame, import, Campaign};

const PARTY: u64 = 900;
const RIVAL: u64 = 901;

#[test]
fn a_demonstration_campaign() {
    let mut c = Campaign::new(7, 24);
    c.year = 40;
    let w = c.world(4).unwrap();
    let home = (0..24).find(|&p| w.regions[p as usize].living()).expect("somewhere lives by year 40");

    // Session one: the party does two deeds at home; the rival one elsewhere.
    c.deed(PARTY, home, 1).unwrap();
    c.deed(PARTY, home, 2).unwrap();
    c.deed(RIVAL, (home + 12) % 24, 1).unwrap();
    c.year += 1;
    let w = c.world(4).unwrap();
    let said = ask(&w, home);
    assert!(said.contains(&format!("believes actor {PARTY} did deed 1")), "{said}");
    let before = w.fame()[&PARTY];

    // Between sessions the world moves on: the tales spread.
    c.year += 8;
    let w = c.world(4).unwrap();
    let after = w.fame()[&PARTY];
    eprintln!("fame: {before} -> {after}\n{}", fame(&w));
    assert!(after > before, "the party's deeds spread");

    // Replaying the same deed id is taken once.
    let mut again = c.clone();
    again.deeds.push(again.deeds[0]);
    assert_eq!(again.world(4).unwrap().fame(), w.fame());
    assert_eq!(c.world(1).unwrap().log.head(), w.log.head(), "the same world on one thread or four");

    // Export, add a session note, import, advance.
    let vault = std::env::temp_dir().join(format!("annal-gm-vault-{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&vault);
    let notes = export(&w, &c, &vault).unwrap();
    assert!(notes > 24, "a note a place, an actor and a deed, and the index");
    let party = std::fs::read_to_string(vault.join(format!("Actor {PARTY}.md"))).unwrap();
    assert!(party.contains("[[Deed 1]]") && party.contains(&format!("Heard of in {after} places")), "{party}");
    std::fs::write(vault.join("Session 3.md"), format!("# Session 3\n\n- deed {PARTY} {home} 3\n")).unwrap();
    let (mut back, added) = import(&vault).unwrap();
    assert_eq!(added, 1);
    assert_eq!(back.deeds.len(), c.deeds.len() + 1);
    assert_eq!(Campaign::parse(&c.render()).unwrap(), c);
    back.year += 1;
    let w = back.world(4).unwrap();
    assert!(ask(&w, home).contains(&format!("believes actor {PARTY} did deed 4")));
    let _ = std::fs::remove_dir_all(&vault);
}
