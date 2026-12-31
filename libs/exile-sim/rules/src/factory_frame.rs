//! Machine Frame projection. The adapter must supply the selected modular pattern and actual
//! paid frame cells. Reject the complete binding if even one attachment cannot be represented.
//! Loaded machines retain authority until the caller can give the entire line to the simulation.
use serde::Deserialize;
use std::collections::{BTreeMap, BTreeSet};

#[derive(Deserialize)]
pub struct Pattern {
    controller: char,
    layers: Vec<Vec<String>>,
    frame: char,
    required: Vec<[usize; 3]>,
    ports: BTreeMap<String, String>,
    /// An optional native side contract. Material transfer does not grant
    /// access to a machine side which the controller has not exposed.
    #[serde(default)]
    port_sides: Option<BTreeMap<String, BTreeSet<String>>>,
    minimum_grade: Option<String>,
    #[serde(default)]
    grades: Option<Vec<String>>,
    blocked: Vec<[i32; 5]>,
    choices: BTreeMap<char, Vec<String>>,
    #[serde(default = "control_defaults")]
    controls: BTreeSet<String>,
}

fn control_defaults() -> BTreeSet<String> {
    ["panel", "signal", "relay"].map(String::from).into()
}

#[derive(Deserialize, Debug, Clone)]
pub struct Fitting {
    /// World axes, relative to the controller.
    pub offset: [i32; 3],
    pub face: [i32; 2],
    pub role: String,
}

/// Validate distinct exposed faces on the installed frames of a single pattern.
/// Coordinates use the same clockwise turns as MultiblockPattern.cells.
impl Pattern {
    pub fn validate(
        &self,
        rotation: u8,
        frames: &BTreeSet<[i32; 3]>,
        fittings: &[Fitting],
    ) -> Result<(), &'static str> {
        if !self.controls.contains("panel") || self.controls.iter().any(|s| !matches!(s.as_str(),"panel"|"signal"|"relay")) {
            return Err("invalid controls");
        }
        if rotation > 3 || self.controller == self.frame || self.frame.is_whitespace() {
            return Err("invalid pattern");
        }
        let first = self.layers.first().ok_or("missing layers")?;
        let depth = first.len();
        let width = first.first().ok_or("missing rows")?.len();
        let mut origin = None;
        let mut cells = BTreeSet::new();
        for (y, layer) in self.layers.iter().enumerate() {
            if layer.len() != depth {
                return Err("ragged layer");
            }
            for (z, row) in layer.iter().enumerate() {
                if row.len() != width || !row.is_ascii() {
                    return Err("invalid row");
                }
                for (x, key) in row.chars().enumerate() {
                    if key == self.controller && origin.replace([x, y, z]).is_some() {
                        return Err("multiple controllers");
                    }
                    if key == self.frame {
                        cells.insert([x, y, z]);
                    }
                }
            }
        }
        let [cx, cy, cz] = origin.ok_or("missing controller")?;
        if self.required.iter().any(|p| !cells.contains(p)) || cells.len() != frames.len() {
            return Err("frame mismatch");
        }
        let turn = |mut x: i32, mut z: i32| {
            for _ in 0..rotation {
                (x, z) = (-z, x);
            }
            [x, z]
        };
        let mut open = BTreeMap::new();
        for [x, y, z] in cells {
            let [dx, dz] = turn(x as i32 - cx as i32, z as i32 - cz as i32);
            let offset = [dx, y as i32 - cy as i32, dz];
            if !frames.contains(&offset) {
                return Err("missing paid frame");
            }
            if !self.required.contains(&[x, y, z]) {
                open.insert(offset, [x, z]);
            }
        }
        let mut occupied = BTreeSet::new();
        for fitting in fittings {
            let &[x, z] = open.get(&fitting.offset).ok_or("fixed cell")?;
            if !occupied.insert((fitting.offset, fitting.face)) {
                return Err("occupied face");
            }
            let allowed = match fitting.role.as_str() {
                "panel" | "signal" | "relay" => self.controls.contains(&fitting.role),
                "shaft" => self.ports.contains_key("crank"),
                "dynamo" => self.ports.contains_key("receiver"),
                "meter" => {
                    self.ports.contains_key("receiver") || self.ports.contains_key("generator")
                }
                "input" | "output" | "fluid" | "drain" | "receiver" | "generator" | "crank" => {
                    self.ports.contains_key(&fitting.role)
                }
                _ => false,
            };
            if !allowed {
                return Err("unsupported role");
            }
            let face = fitting.face;
            if let Some(sides) = &self.port_sides {
                if fitting.role != "panel" {
                    let directions = sides.get(&fitting.role).ok_or("unavailable native role")?;
                    let open = directions.iter().any(|side| match side.as_str() {
                        "north" => face == turn(0, -1),
                        "south" => face == turn(0, 1),
                        "west" => face == turn(-1, 0),
                        "east" => face == turn(1, 0),
                        _ => false,
                    });
                    if !open {
                        return Err("unavailable native side");
                    }
                }
            }
            for &[bx, by, bz, dx, dz] in &self.blocked {
                if bx == x as i32
                    && bz == z as i32
                    && by == fitting.offset[1] + cy as i32
                    && face == turn(dx, dz)
                {
                    return Err("reserved approach");
                }
            }
            if !(x == 0 && face == turn(-1, 0)
                || z == 0 && face == turn(0, -1)
                || x + 1 == width && face == turn(1, 0)
                || z + 1 == depth && face == turn(0, 1))
            {
                return Err("inaccessible face");
            }
        }
        Ok(())
    }
}

/// Server-resolved IDs and tags, never a player-provided choice of tags.
#[derive(Deserialize, Clone, Debug, Default)]
pub struct Material {
    pub id: String,
    pub tags: BTreeSet<String>,
}

impl Material {
    fn satisfies(&self, rule: &str) -> bool {
        let namespace = |s: &str| {
            if s.contains(':') {
                s.to_string()
            } else {
                format!("minecraft:{s}")
            }
        };
        match rule {
            "any" => true,
            "air" => matches!(
                self.id.as_str(),
                "minecraft:air" | "minecraft:cave_air" | "minecraft:void_air"
            ),
            s if s.starts_with('#') => self.tags.contains(&namespace(&s[1..])),
            s => self.id == namespace(s),
        }
    }
}

pub type Face = ([i32; 3], [i32; 2]);

pub(super) const FRAME_GRADES: [&str; 6] = ["primitive", "brass", "bronze", "steel", "cobalt", "duratium"];

impl Pattern {
    // Older drawings declared the lowest grade first. Never treat the list as an allow-list.
    fn structural_grades(&self) -> Result<&'static [&'static str], &'static str> {
        let legacy = self.grades.as_deref();
        let first = legacy.and_then(|list| list.first()).map(String::as_str);
        let minimum = self.minimum_grade.as_deref().or(first).ok_or("missing frame grade")?;
        if let Some(list) = legacy {
            if first != Some(minimum) || list.iter().collect::<BTreeSet<_>>().len() != list.len()
                || list.iter().any(|g| !FRAME_GRADES.contains(&g.as_str()))
            {
                return Err("invalid frame grades");
            }
        }
        let start = FRAME_GRADES.iter().position(|&g| g == minimum).ok_or("unknown frame grade")?;
        Ok(&FRAME_GRADES[start..])
    }

    /// Validate every paid or reserved cell and each occupied approach at handoff.
    /// A deliberate connection is clear. Foreign obstructions and unrelated machines are not.
    pub fn validate_build(
        &self,
        rotation: u8,
        materials: &BTreeMap<[i32; 3], Material>,
        fittings: &[Fitting],
        obstructed: &BTreeSet<Face>,
    ) -> Result<(), &'static str> {
        let grades = self.structural_grades()?;
        if rotation > 3 || !self.controller.is_ascii() {
            return Err("invalid design");
        }
        let [cx, cy, cz] = self
            .layers
            .iter()
            .enumerate()
            .find_map(|(y, layer)| {
                layer
                    .iter()
                    .enumerate()
                    .find_map(|(z, row)| row.find(self.controller).map(|x| [x, y, z]))
            })
            .ok_or("missing controller")?;
        let mut frames = BTreeSet::new();
        let mut required = 0;
        for (y, layer) in self.layers.iter().enumerate() {
            for (z, row) in layer.iter().enumerate() {
                for (x, key) in row.chars().enumerate() {
                    if key == ' ' {
                        continue;
                    }
                    let (mut dx, mut dz) = (x as i32 - cx as i32, z as i32 - cz as i32);
                    for _ in 0..rotation {
                        (dx, dz) = (-dz, dx);
                    }
                    let at = [dx, y as i32 - cy as i32, dz];
                    let material = materials.get(&at).ok_or("missing cell")?;
                    required += 1;
                    if key == self.frame {
                        let grade = material.id.strip_prefix("exile_core:")
                            .and_then(|id| id.strip_suffix("_machine_frame"));
                        if !grade.is_some_and(|g| grades.contains(&g)) {
                            return Err("wrong structural grade");
                        }
                        frames.insert(at);
                    } else {
                        let choices = self.choices.get(&key).ok_or("missing parameter")?;
                        if !choices.iter().any(|rule| material.satisfies(rule)) {
                            return Err("incompatible material");
                        }
                    }
                }
            }
        }
        if materials.len() != required {
            return Err("outside chosen design");
        }
        if fittings
            .iter()
            .any(|f| obstructed.contains(&(f.offset, f.face)))
        {
            return Err("blocked connection");
        }
        self.validate(rotation, &frames, fittings)
    }
}

#[cfg(test)]
mod native_tests {
    use super::*;

    #[test]
    fn every_frame_must_reach_the_minimum() {
        for declaration in [r#""minimum_grade":"steel""#, r#""grades":["steel","duratium"]"#] {
            let json = r#"{"controller":"C","frame":"F","layers":[["FCF"]],"required":[],
                GRADES,"ports":{},"blocked":[],"choices":{"C":["test:device"]}}"#;
            let design: Pattern = serde_json::from_str(&json.replace("GRADES",declaration)).unwrap();
            let block = |id: &str| Material { id: id.into(), ..Material::default() };
            let mut cells = BTreeMap::from([
                ([-1,0,0], block("exile_core:duratium_machine_frame")),
                ([0,0,0], block("test:device")),
            ]);
            for (index, grade) in FRAME_GRADES.iter().enumerate() {
                cells.insert([1,0,0], block(&format!("exile_core:{grade}_machine_frame")));
                assert_eq!(design.validate_build(0,&cells,&[],&BTreeSet::new()).is_ok(), index >= 3);
            }
        }
    }

    #[test]
    fn rotated_panel_does_not_grant_a_different_native_side() {
        let design: Pattern = serde_json::from_str(r#"{
            "controller":"C", "frame":"F", "layers":[["FC"]], "required":[],
            "grades":["steel"], "ports":{"input":"controller"}, "blocked":[],
            "choices":{"C":["test:device"]}, "controls":["panel"], "port_sides":{"input":["north"]}
        }"#).unwrap();
        for (r, (offset, face)) in [
            ([-1, 0, 0], [0, -1]), ([0, 0, -1], [1, 0]),
            ([1, 0, 0], [0, 1]), ([0, 0, 1], [-1, 0]),
        ].into_iter().enumerate() {
            let mounted = BTreeSet::from([offset]);
            let mut part = Fitting { offset, face, role: "input".into() };
            assert_eq!(design.validate(r as u8, &mounted, &[part.clone()]), Ok(()));
            part.face = [-face[0], -face[1]];
            assert_eq!(design.validate(r as u8, &mounted, &[part.clone()]), Err("unavailable native side"));
            part.role = "panel".into();
            assert_eq!(design.validate(r as u8, &mounted, &[part]), Ok(()));
        }
    }
}
