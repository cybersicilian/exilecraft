//! Fitted controller inputs. The host supplies observed topology (including
//! source identities), configured limits and clock. No inventory is owned here.
use super::frame::FRAME_GRADES;
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// Resolve the strongest fitted panel. Grade is independent of frame material.
pub fn lead<'a>(grades: impl IntoIterator<Item = &'a str>) -> Result<Option<usize>, &'static str> {
    let mut best = None;
    for grade in grades {
        let ix = FRAME_GRADES
            .iter()
            .position(|&name| name == grade)
            .ok_or("unknown panel")?;
        best = best.max(Some(ix));
    }
    Ok(best)
}

/// Only fitted machines use the panel setting for this host limit.
/// Each extra batch needs both an installed chamber and a control lane.
pub fn jobs(
    fitted: bool,
    grade: Option<usize>,
    limit: u8,
    installed: u32,
    setting: i32,
) -> Result<u32, &'static str> {
    if !matches!(limit, 1 | 2 | 4 | 8) || installed == 0 {
        return Err("invalid batch limit");
    }
    if !fitted {
        if grade.is_some() {
            return Err("panel on conventional machine");
        }
        return Ok(installed);
    }
    let lanes = match grade {
        None => 1,
        Some(i) => *[1u8, 1, 1, 2, 4, 8].get(i).ok_or("unknown panel")?,
    }
    .min(limit);
    let choice = setting.rem_euclid(1 + lanes.trailing_zeros() as i32);
    let count = if choice == 0 {
        u32::from(lanes)
    } else {
        1u32 << (choice - 1)
    };
    Ok(installed.min(count))
}

/// Four independent 0..15 strands. The caller filters endpoints by direction
/// and loaded state before folding a colour's sources into its maximum.
#[derive(Copy, Clone, Debug, Default, Eq, PartialEq)]
pub struct Levels(pub u16);
impl Levels {
    pub fn legacy(mask: u8) -> Self {
        let mut result = Self::default();
        for c in 0..4 {
            if mask & (1 << c) != 0 {
                result.0 |= 15 << (4 * c);
            }
        }
        result
    }
    pub fn include(&mut self, colour: u8, strength: i32) -> Result<(), &'static str> {
        if colour >= 4 {
            return Err("unknown wire colour");
        }
        let shift = colour * 4;
        let next = ((self.0 >> shift) & 15).max(strength.clamp(0, 15) as u16);
        self.0 = (self.0 & !(15 << shift)) | (next << shift);
        Ok(())
    }
}

#[derive(Copy, Clone, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Charge {
    pub joules: i64,
    pub capacity: i64,
    pub sources: i32,
}
impl Charge {
    fn valid(self) -> bool {
        (0..=8192).contains(&self.sources)
            && (0..=self.capacity).contains(&self.joules)
            && self.capacity <= i64::MAX / 100
            && (self.sources == 0) == (self.capacity == 0)
    }

    /// The same store may appear on multiple connected faces. Consume a
    /// snapshot once and exclude the receiving controller's own contribution.
    pub fn bus(endpoints: &[(i64, Charge)], exclude: Option<i64>) -> Result<Self, &'static str> {
        let mut seen = BTreeMap::new();
        let mut sum = Self::default();
        for &(id, charge) in endpoints {
            if Some(id) == exclude {
                continue;
            }
            if !charge.valid() || charge.sources != 1 {
                return Err("invalid source");
            }
            if let Some(old) = seen.insert(id, charge) {
                if old != charge {
                    return Err("inconsistent readings");
                }
                continue;
            }
            sum.capacity += charge.capacity;
            sum.joules += charge.joules;
            sum.sources += 1;
            if !sum.valid() {
                return Err("wire network exceeds limits");
            }
        }
        Ok(sum)
    }
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct Options {
    pub band: u8,
    pub source: u8,
    pub delay: u8,
    pub join: u8,
    pub lead: u8,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
struct Policy {
    grade: usize,
    contact: i64,
    input: Option<i64>,
    source: u8,
    low: i64,
    high: i64,
    delay: i64,
    join: u8,
    lead: i64,
}
impl Policy {
    fn from(
        grade: usize,
        contact: i64,
        input: Option<i64>,
        opts: Options,
    ) -> Result<Self, &'static str> {
        if grade >= FRAME_GRADES.len()
            || opts.band > 3
            || opts.source > 4
            || opts.delay > 3
            || opts.join > 2
            || opts.lead > 3
        {
            return Err("invalid options");
        }
        let (low, high) = [(20, 80), (10, 40), (35, 65), (60, 90)]
            [if grade >= 1 { opts.band as usize } else { 0 }];
        Ok(Self {
            grade,
            contact,
            input: if opts.source > 0 { input } else { None },
            source: opts.source,
            low,
            high,
            delay: if grade >= 3 {
                [0, 20, 100, 200][opts.delay as usize]
            } else {
                0
            },
            join: if grade >= 4 && opts.source != 0 {
                opts.join
            } else {
                0
            },
            lead: if grade == 5 {
                [0, 300, 600, 1200][opts.lead as usize]
            } else {
                0
            },
        })
    }
}

/// A switch has no persisted authority after reload. One second of history
/// is needed for a forecast. Long gaps invalidate both history and the latch.
#[derive(Clone, Copy, Debug, Default)]
struct Switch {
    previous: Charge,
    sampled: i64,
    active: bool,
    since: Option<i64>,
    drain: f64,
}
impl Switch {
    fn update(&mut self, signal: Charge, now: i64, p: Policy) -> bool {
        if signal.sources == 0
            || signal.sources != self.previous.sources
            || signal.capacity != self.previous.capacity
            || now < self.sampled
            || now - self.sampled > 40
        {
            *self = Self {
                previous: signal,
                sampled: now,
                ..Self::default()
            };
        }
        if signal.sources == 0 {
            return false;
        }
        if now - self.sampled >= 20 {
            self.drain = ((self.previous.joules - signal.joules) as f64
                / (now - self.sampled) as f64)
                .max(0.);
            self.sampled = now;
            self.previous = signal;
        }
        let below_high = signal.joules * 100 < signal.capacity * p.high;
        let soon = p.lead > 0
            && self.drain > 0.
            && signal.joules as f64 - self.drain * (p.lead as f64)
                <= (signal.capacity * p.low) as f64 / 100.;
        let request =
            below_high && (self.active || signal.joules * 100 <= signal.capacity * p.low || soon);
        if !request {
            self.since = None;
            self.active = false;
        } else if !self.active {
            self.active = now - *self.since.get_or_insert(now) >= p.delay;
        }
        self.active
    }
}

#[derive(Clone, Debug, Default)]
pub struct Controller {
    last: Option<Policy>,
    primary: Switch,
    local: Switch,
}

/// Values come from one sampling instant. None means no eligible installed
/// controller. A disconnected wire stays disconnected after a downgrade.
pub struct Sample {
    pub tick: i64,
    pub contact: Option<(usize, i64)>,
    pub options: Options,
    pub enabled: bool,
    pub local: Charge,
    pub remote: Option<(i64, Charge)>,
}
impl Controller {
    pub fn poll(&mut self, s: Sample) -> Result<bool, &'static str> {
        if s.tick < 0 || !s.local.valid() || s.remote.is_some_and(|(_, c)| !c.valid()) {
            *self = Self::default();
            return Err("invalid charge sample");
        }
        let Some((grade, contact)) = s
            .contact
            .filter(|(g, _)| s.enabled && (*g >= 2 || s.options.source == 0))
        else {
            *self = Self::default();
            return Ok(false);
        };
        let remote = s.remote.filter(|(_, c)| c.sources > 0);
        let p = Policy::from(grade, contact, remote.map(|r| r.0), s.options)?;
        if Some(p) != self.last {
            *self = Self {
                last: Some(p),
                ..Self::default()
            };
        }
        let input = if p.source == 0 {
            s.local
        } else {
            remote.map(|r| r.1).unwrap_or_default()
        };
        let requested = self.primary.update(input, s.tick, p);
        if p.join == 0 {
            return Ok(requested);
        }
        let own = self.local.update(s.local, s.tick, p);
        Ok(if p.join == 1 {
            requested && own
        } else {
            requested || own
        })
    }
}
