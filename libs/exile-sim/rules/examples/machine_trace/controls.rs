//! Stream chronological switch observations or test vectors through one
//! controller. The wire snapshot is filtered by the caller's actual ports.
use exile_sim_rules::factory::control::{Charge, Controller, Levels, Options, Sample, jobs, lead};
use serde::Deserialize;
use std::io::{BufRead, stdin};

#[derive(Deserialize)]
#[serde(deny_unknown_fields)]
struct Tick {
    tick: i64,
    panels: Vec<String>,
    controller: i64,
    contact: i64,
    port: Option<i64>,
    fitted: bool,
    host_limit: u8,
    chambers: u32,
    lane_setting: i32,
    enabled: bool,
    options: Options,
    local: Charge,
    // Stable store key, resolved charge in joules. Only the selected colour.
    remote: Vec<(i64, Charge)>,
    old_mask: Option<u8>,
    inputs: Vec<(u8, i32)>,
}
fn step(unit: &mut Controller, row: Tick) -> Result<String, &'static str> {
    let grade = lead(row.panels.iter().map(String::as_str))?;
    let jobs = jobs(
        row.fitted,
        grade,
        row.host_limit,
        row.chambers,
        row.lane_setting,
    )?;
    let charge = Charge::bus(&row.remote, Some(row.controller))?;
    if charge.sources > 0 && row.port.is_none() {
        return Err("unconnected source");
    }
    let mut levels = Levels::legacy(row.old_mask.unwrap_or(0));
    for (colour, value) in row.inputs {
        levels.include(colour, value)?;
    }
    let demand = unit.poll(Sample {
        tick: row.tick,
        contact: grade.map(|g| (g, row.contact)),
        options: row.options,
        enabled: row.enabled,
        local: row.local,
        remote: row.port.map(|id| (id, charge)),
    })?;
    Ok(format!(
        "{},{jobs},{demand},{},{},{},{}",
        row.tick, charge.joules, charge.capacity, charge.sources, levels.0
    ))
}
pub fn run() {
    let mut control = Controller::default();
    for line in stdin().lock().lines() {
        let value = line.expect("read control input");
        let parsed = serde_json::from_str::<Tick>(&value).map_err(|_| "invalid control input");
        match parsed.and_then(|row| step(&mut control, row)) {
            Ok(line) => println!("{line}"),
            Err(reason) => {
                control = Controller::default();
                println!("invalid,{reason}");
            }
        }
    }
}
