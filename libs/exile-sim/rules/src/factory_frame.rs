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
                "panel" | "relay" => true,
                "meter" => {
                    self.ports.contains_key("receiver") || self.ports.contains_key("generator")
                }
                "input" | "output" | "fluid" | "receiver" | "generator" => {
                    self.ports.contains_key(&fitting.role)
                }
                _ => false,
            };
            if !allowed {
                return Err("unsupported role");
            }
            let face = fitting.face;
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
