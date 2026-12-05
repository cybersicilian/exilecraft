//! What falls on the realms from the land itself. Fevers start in marsh and floodplain and reach the lands beside them;
//! rivers flood the floodplains; the Starfall strikes its craters. A world without those features keeps the old blanket
//! plague, and its Starfall falls on the innermost ring.

use crate::dice;
use crate::realm::ids::LandId;
use crate::realm::world::{FeatureKind, Land, Shock, ShockKind};

pub(super) const STEP: i32 = 31;
/// Chance a season that a plague starts somewhere.
const PLAGUE: f64 = 0.004;
/// Chance a season that a floodplain floods: about once a decade.
const FLOOD: f64 = 0.025;
/// Plague and flood death chance per person, permille.
const PLAGUE_SEVERITY: i32 = 25;
const FLOOD_SEVERITY: i32 = 15;

/// This season's plague and floods.
pub fn season(seed: i64, turn: i32, lands: &[Land]) -> Vec<Shock> {
    let mut out = vec![];
    if dice::roll(seed, turn, STEP, 0, 3) < PLAGUE {
        out.push(plague(seed, turn, lands));
    }
    for l in lands {
        if l.has(FeatureKind::Floodplain) && dice::roll(seed, turn, STEP, l.id.l(), 6) < FLOOD {
            out.push(Shock { kind: ShockKind::Flood, lands: vec![l.id], severity: FLOOD_SEVERITY });
        }
    }
    out
}

/// A plague out of a wet land and into its neighbours; everywhere if no land is wet.
fn plague(seed: i64, turn: i32, lands: &[Land]) -> Shock {
    let wet = |l: &&Land| l.has(FeatureKind::Marsh) || l.has(FeatureKind::Floodplain);
    let wet: Vec<&Land> = lands.iter().filter(wet).collect();
    let mut reach = vec![];
    if !wet.is_empty() {
        let origin = wet[dice::pick(seed, turn, STEP, 0, 7, wet.len() as i32) as usize];
        reach.push(origin.id);
        reach.extend(origin.neighbours());
    }
    Shock { kind: ShockKind::Plague, lands: reach, severity: PLAGUE_SEVERITY }
}

/// The Starfall: its craters' lands, or the innermost ring when the map has no crater, or everywhere.
pub fn starfall(lands: &[Land], severity: i32) -> Shock {
    let of = |struck: &dyn Fn(&Land) -> bool| -> Vec<LandId> {
        lands.iter().filter(|l| struck(l)).map(|l| l.id).collect()
    };
    let mut struck = of(&|l| l.has(FeatureKind::Crater));
    if struck.is_empty() {
        struck = of(&|l| l.ring == 0);
    }
    Shock { kind: ShockKind::Starfall, lands: struck, severity }
}
