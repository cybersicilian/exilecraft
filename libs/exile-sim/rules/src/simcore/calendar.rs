//! The calendar the realm's seasons turn on (#2322), ported from libs/exile-rules `calendar/Reckoning` (the part a
//! season needs: years of equal months, grouped four seasons to the year) and `sim/Prehistory.Ages.turnOn`. The
//! economy's clock keeps a world's time in the database whether or not the game runs ([`super::clock::Pace`]); a world
//! whose realm has a [`SeasonClock`] turns its seasons on that time, so a season passes while the server is off.
//! Golden fixtures in the tests come from the Java, run on the pack's reckoning (`Reckonings.FALL`).

use super::clock::{Cadence, DAY_TICKS};
use serde::{Deserialize, Serialize};

/// Seasons in a year (Java `Season.values().length`).
pub const SEASONS: i64 = 4;

/// A year of equal months, the same number to each season, counted from day 0, the first day of `year_of_day_zero`.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Reckoning {
    pub months: i64,
    pub days_per_month: i64,
    pub year_of_day_zero: i64,
}

impl Reckoning {
    /// The pack's reckoning (Java `Reckonings.FALL`): twelve months of 14 days, day 0 the 1st of Thaw in year 61.
    pub const FALL: Reckoning = Reckoning { months: 12, days_per_month: 14, year_of_day_zero: 61 };

    /// What the Java's constructor refuses.
    pub fn check(&self) -> Result<(), String> {
        if self.months < 1 || self.months % SEASONS != 0 {
            return Err(format!("months must split evenly into {SEASONS} seasons"));
        }
        if self.days_per_month < 1 {
            return Err("a month needs at least one day".into());
        }
        Ok(())
    }

    pub const fn year_days(&self) -> i64 {
        self.months * self.days_per_month
    }

    /// Days in a season.
    pub const fn season_days(&self) -> i64 {
        self.year_days() / SEASONS
    }

    /// The year `day` falls in (Java `date(day).year()`).
    pub fn year(&self, day: i64) -> i64 {
        self.year_of_day_zero + day.div_euclid(self.year_days())
    }

    /// The season `day` falls in, 0 spring to 3 winter (Java `season(day).ordinal()`).
    pub fn season(&self, day: i64) -> i64 {
        let month = day.rem_euclid(self.year_days()) / self.days_per_month;
        month / (self.months / SEASONS)
    }
}

/// When a world's realm turns: its reckoning, the years of history before the Fall (`Ages.before`), and how its
/// calendar sits on the economy's clock: calendar day = the clock's day (time / [`DAY_TICKS`]) + `offset`. The game
/// sends it (Exile Core `WorldCalendar.dated`: the season clock's day less the overworld's).
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct SeasonClock {
    pub reckoning: Reckoning,
    pub before: i64,
    pub offset: i64,
}

impl SeasonClock {
    pub fn check(&self) -> Result<(), String> {
        self.reckoning.check()?;
        if self.before < 0 { Err("no years before the Fall".into()) } else { Ok(()) }
    }

    /// The turn of the season holding calendar day `day` (Java `Prehistory.Ages.turnOn`): the history ends on the turn
    /// the Wake's spring opens, and each season the calendar passes after it is one more.
    pub fn turn_on(&self, day: i64) -> i64 {
        (self.reckoning.year(day) + self.before - 1) * SEASONS + self.reckoning.season(day)
    }

    /// The turn a world whose economy's time is `time` has reached: the realm is behind until it reports this turn.
    pub fn due(&self, time: i64) -> i64 {
        self.turn_on(time.div_euclid(DAY_TICKS) + self.offset)
    }

    /// The moments on the economy's clock a season opens: each one crossed is one more turn due.
    pub fn seasons(&self) -> Cadence {
        let every = self.reckoning.season_days() * DAY_TICKS;
        Cadence::new(every, (-self.offset * DAY_TICKS).rem_euclid(every))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    /// `(before, calendar day, Ages.turnOn)` from the Java on `Reckonings.FALL`.
    const GOLDEN: &[(i64, i64, i64)] = &[
        (240, -1000, 1176), (240, -169, 1195), (240, -168, 1196), (240, -167, 1196), (240, -57, 1198),
        (240, -56, 1198), (240, -1, 1199), (240, 0, 1200), (240, 1, 1200), (240, 13, 1200), (240, 14, 1200),
        (240, 41, 1200), (240, 42, 1201), (240, 55, 1201), (240, 56, 1201), (240, 83, 1201), (240, 84, 1202),
        (240, 111, 1202), (240, 125, 1202), (240, 126, 1203), (240, 167, 1203), (240, 168, 1204), (240, 169, 1204),
        (240, 335, 1207), (240, 336, 1208), (240, 1000, 1223), (240, 10000, 1438), (240, 123457, 4139),
        (1, -1000, 220), (1, -169, 239), (1, -168, 240), (1, -167, 240), (1, -57, 242), (1, -56, 242), (1, -1, 243),
        (1, 0, 244), (1, 1, 244), (1, 13, 244), (1, 14, 244), (1, 41, 244), (1, 42, 245), (1, 55, 245),
        (1, 56, 245), (1, 83, 245), (1, 84, 246), (1, 111, 246), (1, 125, 246), (1, 126, 247), (1, 167, 247),
        (1, 168, 248), (1, 169, 248), (1, 335, 251), (1, 336, 252), (1, 1000, 267), (1, 10000, 482),
        (1, 123457, 3183),
    ];

    fn clock(before: i64, offset: i64) -> SeasonClock {
        SeasonClock { reckoning: Reckoning::FALL, before, offset }
    }

    #[test]
    fn turns_fall_where_the_javas_do() {
        for &(before, day, turn) in GOLDEN {
            assert_eq!(clock(before, 0).turn_on(day), turn, "before {before}, day {day}");
        }
    }

    #[test]
    fn the_history_ends_on_the_wakes_spring() {
        let c = clock(240, 0);
        assert_eq!(c.turn_on(0), (240 + 60) * SEASONS, "ages.json: 240 years before and 60 after, four seasons each");
        assert!(Reckoning { months: 10, ..Reckoning::FALL }.check().is_err());
        assert!(Reckoning { days_per_month: 0, ..Reckoning::FALL }.check().is_err());
    }

    #[test]
    fn a_season_turns_exactly_when_the_economys_time_crosses_the_boundary() {
        for offset in [0, 5, -3, 41, 1_000] {
            let c = clock(240, offset);
            let opens = c.seasons();
            let mut at = -3 * DAY_TICKS;
            for to in [7, 23_999, 24_000, 41 * DAY_TICKS, 42 * DAY_TICKS - 1, 42 * DAY_TICKS, 400 * DAY_TICKS + 17] {
                let crossed: Vec<i64> = opens.crossed(at, to).collect();
                assert_eq!(c.due(to) - c.due(at), crossed.len() as i64, "offset {offset}, {at}..{to}");
                for t in crossed {
                    assert_eq!(c.due(t) - c.due(t - 1), 1, "the turn comes due on the boundary's own tick");
                }
                at = to;
            }
        }
    }
}
