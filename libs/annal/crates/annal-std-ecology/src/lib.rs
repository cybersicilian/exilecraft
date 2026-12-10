//! Ecology, a tier-4 standard pack with no setting. A place's land is shared out, in thousandths, between forest,
//! field and waste; its soil has a fertility, and the air and water a pollution level. Each year the people eat
//! what the fields yield: short of food they clear forest, with food to spare they let fields go to waste; fields
//! tire the soil and fallow rests it; waste grows back to forest; pollution halves and what was emitted is added.
//!
//! Laws (draft, T4): the shares always make the whole; fertility stays within 0 and 1,000; with nothing emitted,
//! pollution never rises.
#![forbid(unsafe_code)]

use annal_det::{Hash, Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};

pub const LAND: u32 = 1200;
pub const PLACE: u32 = 1;

/// The whole of a place's land, in thousandths.
pub const WHOLE: u32 = 1_000;
/// People a thousandth of field feeds at full fertility.
pub const FEEDS: u64 = 2;
/// The most land cleared, or let go, in one year.
pub const STEP: u32 = 40;

pub fn kinds() -> Vec<Kind> {
    vec![Kind::new(LAND, "ecology.land", &[(PLACE, "place")])]
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub struct Land {
    pub forest: u32,
    pub field: u32,
    pub waste: u32,
    /// 0 to 1,000.
    pub fertility: u32,
    pub pollution: u64,
}

/// What a year of land gave.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Default)]
pub struct Year {
    pub yield_: u64,
    /// People fed: the rest go hungry.
    pub fed: u64,
    pub cleared: u32,
    pub abandoned: u32,
}

impl Land {
    pub fn wild(s: Stream, counter: u64) -> Land {
        let waste = 50 + s.below(counter, 150) as u32;
        Land { forest: WHOLE - waste, field: 0, waste, fertility: WHOLE, pollution: 0 }
    }

    pub fn valid(&self) -> bool {
        self.forest + self.field + self.waste == WHOLE && self.fertility <= WHOLE
    }

    pub fn yields(&self) -> u64 {
        u64::from(self.field) * FEEDS * u64::from(self.fertility) / u64::from(WHOLE)
    }

    /// One year for `people`, who emit `emitted` pollution.
    pub fn year(&mut self, people: u64, emitted: u64, s: Stream, counter: u64) -> Year {
        let mut y = Year::default();
        let have = self.yields();
        let per = (FEEDS * u64::from(self.fertility.max(1)) / u64::from(WHOLE)).max(1);
        if have < people {
            y.cleared = (((people - have).div_ceil(per)).min(u64::from(STEP)) as u32).min(self.forest);
            self.forest -= y.cleared;
            self.field += y.cleared;
        } else if have > 2 * people + 2 * per {
            y.abandoned = (((have - 2 * people) / per).min(u64::from(STEP)) as u32).min(self.field);
            self.field -= y.abandoned;
            self.waste += y.abandoned;
        }
        y.yield_ = self.yields();
        y.fed = y.yield_.min(people);
        // Tired soil is rested: below two fifths, a tenth of the fields lie fallow.
        if self.fertility < 400 && self.field > 300 {
            let fallow = self.field / 10;
            self.field -= fallow;
            self.waste += fallow;
        }
        // Fields tire the soil (less as it tires), rest and wild land restore it, pollution poisons it.
        let tired = self.field * self.fertility / 25 / WHOLE;
        let rested = (WHOLE - self.fertility) * (self.forest + self.waste) / WHOLE / 10;
        let poisoned = (self.pollution / 200).min(u64::from(WHOLE)) as u32;
        self.fertility = (self.fertility + rested).saturating_sub(tired + poisoned).min(WHOLE);
        let regrown = (self.waste / 12 + u32::from(s.chance(counter, annal_det::Fix::ratio(1, 3).expect("a third")))).min(self.waste);
        self.waste -= regrown;
        self.forest += regrown;
        self.pollution = self.pollution / 2 + emitted;
        y
    }

    /// Land left empty for `years`: the fields go to waste, the soil recovers, and waste grows back toward forest.
    pub fn left(&mut self, years: u32) {
        let years = years.min(50);
        self.waste += self.field;
        self.field = 0;
        self.fertility += (WHOLE - self.fertility) * years / 50;
        let regrown = self.waste * years / 60;
        self.waste -= regrown;
        self.forest += regrown;
        self.pollution >>= years.min(63);
    }

    pub fn to_value(&self) -> Value {
        Value::List([u64::from(self.forest), u64::from(self.field), u64::from(self.waste), u64::from(self.fertility), self.pollution].iter().map(|&n| Value::Int(n as i64)).collect())
    }
}

/// The record of a place's land, with the year's yield and how many were fed.
pub fn record(schema: &Schema, lane: &mut Lane, time: u32, place: u64, land: &Land, year: &Year, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    let body = Value::List(vec![land.to_value(), Value::Int(year.yield_ as i64), Value::Int(year.fed as i64)]);
    Ok(lane.propose(Proposal::new(LAND, time, vec![(PLACE, place)], causes, schema.write(LAND, body)?)))
}

/// The pack's vectors: forty seeded places run for a century with seeded people and emissions, a line each decade.
/// Any implementation of these rules must print the same text; its hash is compared natively and as WebAssembly.
pub fn vectors() -> String {
    let mut out = String::new();
    for case in 0..40u64 {
        let s = Stream::new(0xEC0, case);
        let mut land = Land::wild(s, 0);
        let mut people = 20 + s.below(1, 300);
        for year in 0..100u64 {
            let emitted = if s.below(1_000 + year, 4) == 0 { s.below(2_000 + year, 500) } else { 0 };
            let y = land.year(people, emitted, s.child(year), 0);
            people = people - (people - y.fed) / 2 + people / 30 + 1;
            if year % 10 == 9 {
                out.push_str(&format!("{case} {year} {} {} {} {} {} {} {} {}\n", land.forest, land.field, land.waste, land.fertility, land.pollution, y.yield_, y.fed, people));
            }
        }
    }
    out
}

pub fn vectors_digest() -> Hash {
    Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn shares_make_the_whole_fertility_stays_in_bounds_and_clean_air_clears() {
        for case in 0..300u64 {
            let s = Stream::new(1, case);
            let mut land = Land::wild(s, 0);
            for year in 0..200u64 {
                let people = s.below(10_000 + year, 3_000);
                let emitted = if case % 3 == 0 { s.below(20_000 + year, 2_000) } else { 0 };
                let before = land.pollution;
                let y = land.year(people, emitted, s.child(year), 1);
                assert!(land.valid(), "case {case} year {year}: {land:?}");
                assert!(y.fed <= people && y.fed <= y.yield_);
                if emitted == 0 {
                    assert!(land.pollution <= before);
                }
            }
        }
    }

    #[test]
    fn land_left_empty_recovers() {
        let mut land = Land { forest: 100, field: 800, waste: 100, fertility: 50, pollution: 900 };
        land.left(50);
        assert!(land.valid() && land.field == 0 && land.fertility == WHOLE && land.forest > 100 && land.pollution == 0);
        let mut land = Land { forest: 100, field: 800, waste: 100, fertility: 50, pollution: 900 };
        land.left(5);
        assert!(land.valid() && land.fertility > 50 && land.fertility < WHOLE);
    }

    #[test]
    fn hungry_people_clear_forest_and_sated_ones_let_fields_go() {
        let mut land = Land { forest: 900, field: 0, waste: 100, fertility: 1_000, pollution: 0 };
        let y = land.year(500, 0, Stream::new(2, 0), 0);
        assert_eq!(y.cleared, STEP);
        let mut land = Land { forest: 0, field: 900, waste: 100, fertility: 1_000, pollution: 0 };
        let y = land.year(10, 0, Stream::new(2, 0), 0);
        assert_eq!(y.abandoned, STEP);
    }

    /// The vectors file is what these rules print. After a deliberate change of rules, rewrite it with
    /// `ANNAL_BLESS=1 cargo test -p annal-std-ecology`.
    #[test]
    fn the_vectors_hold() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/vectors.txt");
        let now = vectors();
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(path, &now).unwrap();
        }
        assert_eq!(std::fs::read_to_string(path).expect("vectors.txt (bless with ANNAL_BLESS=1)"), now);
    }
}
