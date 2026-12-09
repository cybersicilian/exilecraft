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

/// The winter season, Frost to Hunger.
pub const WINTER: u8 = 3;
/// A river freezes over in a winter colder than this swing (docs/seasons.md § N4).
pub const FREEZE_SWING: f64 = 0.5;
/// A trail's and a road's pace in the depth of winter, as a share of their own, before the swing flattens it.
const WINTER_TRAIL: f64 = 0.5;
const WINTER_ROAD: f64 = 0.75;

/// How a link carries a caravan: on foot over the ground (a trail or a road), by boat on a river or over the sea, or
/// on rails. Commons' `Transport.Kind`, with a sea lane (`Link.sea`) told apart from a river.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, serde::Serialize, serde::Deserialize)]
pub enum Way {
    Trail,
    #[default]
    Road,
    River,
    Sea,
    Rail,
}

impl Way {
    /// The way of a link of `kind` (`trail`, `road`, `river`, `train`), `sea` when its route crosses open sea.
    pub fn of(kind: &str, sea: bool) -> Way {
        match kind.to_ascii_lowercase().as_str() {
            "trail" => Way::Trail,
            "river" if sea => Way::Sea,
            "river" => Way::River,
            "train" | "rail" => Way::Rail,
            _ => Way::Road,
        }
    }

    /// Does the ground slow it? Boats ride the water and rails are graded; trails and roads climb every hill.
    pub fn over_ground(self) -> bool {
        matches!(self, Way::Trail | Way::Road)
    }
}

/// What a link's pace is multiplied by in `season` at a town with `swing`, or none while it is shut (N4, #2206): in
/// winter a trail goes at half pace and a road at three-quarters, flattened toward full pace by the swing as the
/// land's yields are; a river freezes in a cold winter; a pass above the snow line is shut all winter. The sea and
/// the rails run all year.
pub fn road_pace(way: Way, pass: bool, season: Option<u8>, swing: f64) -> Option<f64> {
    if season != Some(WINTER) {
        return Some(1.0);
    }
    if pass {
        return None;
    }
    let s = clamp(swing);
    match way {
        Way::Trail => Some(1.0 + (WINTER_TRAIL - 1.0) * s),
        Way::Road => Some(1.0 + (WINTER_ROAD - 1.0) * s),
        Way::River if s > FREEZE_SWING => None,
        _ => Some(1.0),
    }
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

    #[test]
    fn winter_slows_the_ground_freezes_rivers_and_shuts_passes() {
        let winter = season_of(Some(9));
        assert_eq!(road_pace(Way::Trail, false, winter, 1.0), Some(0.5));
        assert_eq!(road_pace(Way::Road, false, winter, 1.0), Some(0.75));
        assert_eq!(road_pace(Way::Trail, false, winter, 0.0), Some(1.0), "no winter on the equator");
        assert_eq!(road_pace(Way::River, false, winter, 0.8), None, "frozen");
        assert_eq!(road_pace(Way::River, false, winter, 0.4), Some(1.0), "a mild winter leaves it open");
        assert_eq!(road_pace(Way::Sea, false, winter, 1.0), Some(1.0));
        assert_eq!(road_pace(Way::Rail, false, winter, 1.0), Some(1.0));
        assert_eq!(road_pace(Way::Road, true, winter, 0.0), None, "the pass is snowed in");
        assert_eq!(road_pace(Way::Road, true, season_of(Some(0)), 1.0), Some(1.0), "open again at Thaw");
        assert_eq!(road_pace(Way::Trail, false, None, 1.0), Some(1.0));
        assert_eq!(Way::of("river", true), Way::Sea);
        assert_eq!(Way::of("TRAIN", false), Way::Rail);
    }
}
