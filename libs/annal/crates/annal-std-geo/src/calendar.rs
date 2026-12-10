//! Calendars as data: a world's day length, months and seasons are a value in the canonical encoding, written into
//! the log, not constants in code. A date is a pure function of the calendar and a tick.

use annal_det::Value;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Calendar {
    pub day_ticks: u64,
    /// Days in each month, in order; a year is their sum.
    pub months: Vec<u32>,
    /// The day of the year each season starts on, ascending, the first 0.
    pub seasons: Vec<u32>,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Date {
    pub year: u64,
    /// From 0.
    pub month: u32,
    /// Day of the month, from 0.
    pub day: u32,
    pub season: u32,
}

impl Calendar {
    /// The runtime's own: four seasons of 42 days of 24,000 ticks (`annal_sim::schedule::SEASON`), one month each.
    pub fn standard() -> Calendar {
        Calendar { day_ticks: annal_sim::clock::DAY_TICKS, months: vec![42; 4], seasons: vec![0, 42, 84, 126] }
    }

    pub fn year_days(&self) -> u64 {
        self.months.iter().map(|&m| u64::from(m)).sum()
    }

    /// Whether the calendar is one a date can be read from.
    pub fn valid(&self) -> bool {
        self.day_ticks > 0 && self.year_days() > 0 && self.months.iter().all(|&m| m > 0) && self.seasons.first() == Some(&0) && self.seasons.windows(2).all(|w| w[0] < w[1]) && self.seasons.last().is_some_and(|&s| u64::from(s) < self.year_days())
    }

    pub fn date(&self, tick: u64) -> Date {
        let days = tick / self.day_ticks;
        let (year, mut day) = (days / self.year_days(), (days % self.year_days()) as u32);
        let of_year = day;
        let mut month = 0;
        for &m in &self.months {
            if day < m {
                break;
            }
            day -= m;
            month += 1;
        }
        let season = self.seasons.iter().rposition(|&s| s <= of_year).unwrap_or(0) as u32;
        Date { year, month, day, season }
    }

    pub fn to_value(&self) -> Value {
        let list = |v: &[u32]| Value::List(v.iter().map(|&n| Value::Int(i64::from(n))).collect());
        Value::List(vec![Value::Int(self.day_ticks as i64), list(&self.months), list(&self.seasons)])
    }

    /// The calendar a value holds, if it holds a valid one.
    pub fn from_value(v: &Value) -> Option<Calendar> {
        let Value::List(f) = v else { return None };
        let [Value::Int(day), Value::List(months), Value::List(seasons)] = f.as_slice() else { return None };
        let nums = |l: &[Value]| l.iter().map(|v| if let Value::Int(n) = v { u32::try_from(*n).ok() } else { None }).collect::<Option<Vec<u32>>>();
        let c = Calendar { day_ticks: u64::try_from(*day).ok()?, months: nums(months)?, seasons: nums(seasons)? };
        c.valid().then_some(c)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_sim::schedule::SEASON;

    #[test]
    fn the_standard_calendar_turns_its_seasons_where_the_schedule_does() {
        let c = Calendar::standard();
        assert!(c.valid());
        assert_eq!(Calendar::from_value(&Value::decode(&c.to_value().encode()).unwrap()), Some(c.clone()));
        for at in SEASON.crossed(0, 20 * 168 * annal_sim::clock::DAY_TICKS) {
            let (before, now) = (c.date(at - 1), c.date(at));
            assert_ne!(before.season, now.season, "a season turns at {at}");
            assert_eq!(now.day, 0);
        }
        let other = Calendar { day_ticks: 10, months: vec![30, 31, 29], seasons: vec![0, 45] };
        assert_eq!(other.date(10 * (90 + 30)), Date { year: 1, month: 1, day: 0, season: 0 });
        assert_eq!(other.date(10 * 89), Date { year: 0, month: 2, day: 28, season: 1 });
        assert_eq!(Calendar::from_value(&Value::List(vec![Value::Int(0), Value::List(vec![]), Value::List(vec![])])), None);
    }
}
