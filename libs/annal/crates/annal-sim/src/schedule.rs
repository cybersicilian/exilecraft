//! The schedule: which slices of work are due over a stretch of a world's time. It is a pure function of the
//! stretch and of when the world was last attended, so a world caught up on open runs exactly the slices a daemon
//! left running would have run.
//!
//! While anyone is in the world, and for the first seven real days after the last of them leaves (the **fine
//! window**), the economy runs every in-game hour and the seasons turn every 42 in-game days, at full fidelity.
//! Past the window only the seasons turn, and they turn **coarse**: towns in aggregate, factories at steady state
//! (Ian, 2026-12-10: "Keep the switch"). A season exactly at the window's end is still fine.

use crate::clock::{Cadence, DAY_TICKS, HOUR_TICKS, TICKS_PER_SECOND};

/// Seven real days, and the world time that passes in them: 504 in-game days.
pub const FINE_WINDOW_MS: u64 = 7 * 24 * 60 * 60 * 1_000;
pub const FINE_WINDOW_TICKS: u64 = FINE_WINDOW_MS / 1_000 * TICKS_PER_SECOND;

pub const ECONOMY: Cadence = Cadence::new(HOUR_TICKS, 0);
pub const SEASON: Cadence = Cadence::new(42 * DAY_TICKS, 0);

#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub enum Work {
    /// One in-game hour of the economy: townsfolk, trade, factory lines.
    Economy,
    /// A season's turn: the calendar, harvests, the history that moves by seasons.
    Season,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Fidelity {
    /// As if someone were there.
    Fine,
    /// Towns in aggregate, factories at steady state.
    Coarse,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Slice {
    /// The world time the slice falls due.
    pub at: u64,
    pub work: Work,
    pub fidelity: Fidelity,
}

/// The slices due in `(from, to]`, in order (the economy's hour before a season's turn at the same moment), for a
/// world last attended at world time `attended`. While someone is in the world, `attended` is the present.
pub fn due(attended: u64, from: u64, to: u64) -> Vec<Slice> {
    let fine_end = attended.saturating_add(FINE_WINDOW_TICKS);
    let mut slices: Vec<Slice> = ECONOMY
        .crossed(from, to.min(fine_end))
        .map(|at| Slice { at, work: Work::Economy, fidelity: Fidelity::Fine })
        .chain(SEASON.crossed(from, to).map(|at| Slice { at, work: Work::Season, fidelity: if at <= fine_end { Fidelity::Fine } else { Fidelity::Coarse } }))
        .collect();
    slices.sort_by_key(|slice| (slice.at, slice.work));
    slices
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::clock::run_on;

    const DAY_MS: u64 = 24 * 60 * 60 * 1_000;

    #[test]
    fn catching_up_runs_what_running_live_would_have() {
        // A daemon left running asks every so often; a world opened after the absence asks once. Same slices.
        for (attended, from, to, every) in [(0u64, 0u64, 40_000_000u64, 977u64), (5_000_123, 5_000_123, 30_000_000, 250_000), (1_000, 900_000, 13_500_000, 1), (77, 77, 77, 5)] {
            let whole = due(attended, from, to);
            let mut live = Vec::new();
            let mut at = from;
            while at < to {
                let next = (at + every.max((to - from) / 5_000)).min(to);
                live.extend(due(attended, at, next));
                at = next;
            }
            assert_eq!(live, whole, "attended {attended}, {from}..{to}");
            assert!(whole.windows(2).all(|w| (w[0].at, w[0].work) < (w[1].at, w[1].work)));
        }
    }

    #[test]
    fn seven_days_fine_then_seasons_only() {
        let left = 48_000u64;
        let back = run_on(left, 30 * DAY_MS);
        let slices = due(left, left, back);
        let economy: Vec<&Slice> = slices.iter().filter(|s| s.work == Work::Economy).collect();
        let seasons: Vec<&Slice> = slices.iter().filter(|s| s.work == Work::Season).collect();
        // Seven real days are 504 in-game days: 12,096 hours of economy, then none.
        assert_eq!(economy.len(), 12_096);
        assert_eq!(economy.last().map(|s| s.at), Some(left + FINE_WINDOW_TICKS));
        assert!(economy.iter().all(|s| s.fidelity == Fidelity::Fine));
        // Thirty real days are 2,160 in-game days: 51 seasons, the 12 inside the window fine, the rest coarse.
        assert_eq!(seasons.len(), 51);
        assert_eq!(seasons.iter().filter(|s| s.fidelity == Fidelity::Fine).count(), 12);
        assert!(seasons.iter().all(|s| (s.fidelity == Fidelity::Fine) == (s.at <= left + FINE_WINDOW_TICKS)));
        // Coming back resets the window: the next stretch is fine again from the first hour.
        let later = due(back, back, back + 3 * DAY_TICKS);
        assert_eq!(later.iter().filter(|s| s.work == Work::Economy).count(), 72);
        assert!(later.iter().all(|s| s.fidelity == Fidelity::Fine));
    }

    #[test]
    fn a_season_at_the_windows_last_tick_is_fine_and_the_next_is_not() {
        // Attended at a season's turn: the twelfth season after it falls exactly at the window's end.
        let attended = 10 * 42 * DAY_TICKS;
        let slices = due(attended, attended, attended + 14 * 42 * DAY_TICKS);
        let seasons: Vec<Fidelity> = slices.iter().filter(|s| s.work == Work::Season).map(|s| s.fidelity).collect();
        assert_eq!(seasons.len(), 14);
        assert!(seasons[..12].iter().all(|f| *f == Fidelity::Fine) && seasons[12..].iter().all(|f| *f == Fidelity::Coarse));
    }
}
