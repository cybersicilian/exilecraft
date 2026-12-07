//! The land yields by the month and stores carry the year (docs/seasons.md § N1, N2; #2237, #2238). The twin of
//! `libs/exile-rules` `economy/SeasonYield`; both read `economy/seasons.txt`. A land-grown good carries twelve monthly
//! yields, Thaw to Hunger, averaging 1; they apply where it comes from the land, at the town's local month, flattened
//! toward 1 by the place's swing (0 on the equator, 1 from the tropics to the poles). Spoilage follows the season.

/// Days in a month of the calendar (`Reckonings.FALL`), months in a season, and months in a year.
pub const MONTH_DAYS: u32 = 14;
pub const MONTHS_PER_SEASON: u8 = 3;
pub const MONTHS: u8 = 12;
/// A trade from the land works its off-season product when its own yields less than this.
pub const OFF_SEASON_BELOW: f64 = 0.5;
/// Share of a good's spoil rate in spring, summer, autumn and winter, before the swing flattens it.
const SPOIL: [f64; 4] = [0.75, 1.0, 0.75, 0.5];

fn clamp(swing: f64) -> f64 {
    if swing.is_finite() { swing.clamp(0.0, 1.0) } else { 1.0 }
}

/// The yield of a good with `curve` (empty: the same all year) in `month` (none: unknown).
pub fn factor(curve: &[f64], month: Option<i32>, swing: f64) -> f64 {
    match month {
        Some(m) if m >= 0 && !curve.is_empty() => {
            let raw = curve[m.rem_euclid(curve.len() as i32) as usize];
            (1.0 + (raw - 1.0) * clamp(swing)).max(0.0)
        }
        _ => 1.0,
    }
}

/// What a day's spoil rate is multiplied by in season `season` (0 spring .. 3 winter) at a place with `swing`.
pub fn spoil_scale(season: Option<u8>, swing: f64) -> f64 {
    match season {
        Some(s) => 1.0 + (SPOIL[(s % 4) as usize] - 1.0) * clamp(swing),
        None => 1.0,
    }
}

/// The season of a month.
pub fn season_of(month: Option<i32>) -> Option<u8> {
    month.filter(|m| *m >= 0).map(|m| (m.rem_euclid(i32::from(MONTHS)) as u8) / MONTHS_PER_SEASON)
}

/// The month `days` after a month began.
pub fn later(month: Option<i32>, days: u32) -> Option<i32> {
    month.filter(|m| *m >= 0).map(|m| (m + (days / MONTH_DAYS) as i32).rem_euclid(i32::from(MONTHS)))
}

/// Whether a trade from the land turns to its off-season product at this yield.
pub fn off_season(y: f64) -> bool {
    y < OFF_SEASON_BELOW
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::BTreeMap;

    /// The fixture the Java reads too.
    #[test]
    fn seasons_match_the_shared_fixture() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/../../exile-rules/src/test/resources/economy/seasons.txt");
        let text = std::fs::read_to_string(path).expect("shared fixture");
        let mut curves: BTreeMap<String, Vec<f64>> = BTreeMap::new();
        let mut checked = 0;
        for line in text.lines().map(str::trim).filter(|l| !l.is_empty() && !l.starts_with('#')) {
            let f: Vec<&str> = line.split_whitespace().collect();
            let num = |i: usize| f[i].parse::<f64>().unwrap();
            match f[0] {
                "curve" => {
                    curves.insert(f[1].to_string(), f[2..].iter().map(|v| v.parse().unwrap()).collect());
                }
                "yield" => {
                    let m: i32 = f[2].parse().unwrap();
                    let got = factor(&curves[f[1]], if m < 0 { None } else { Some(m) }, num(3));
                    assert!((got - num(4)).abs() < 1e-12, "{line}: got {got}");
                    checked += 1;
                }
                _ => {
                    let got = spoil_scale(Some(f[1].parse().unwrap()), num(2));
                    assert!((got - num(3)).abs() < 1e-12, "{line}: got {got}");
                    checked += 1;
                }
            }
        }
        assert!(checked >= 15);
    }

    #[test]
    fn months_run_on_by_whole_months() {
        assert_eq!(later(Some(11), 14), Some(0));
        assert_eq!(later(Some(3), 41), Some(5));
        assert_eq!(later(None, 30), None);
        assert_eq!(season_of(Some(10)), Some(3));
    }
}
