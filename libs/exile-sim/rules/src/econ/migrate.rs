//! Where an unhappy townsperson goes (#2324): the best nearby town with a free bedroom and a better life. The twin of
//! Commons' `town/Migration.destination`, so the choice can be made on the economy's dawn for towns no player is near;
//! the game keeps the bodies. [`super::town::migrate_all`] moves a day's migrants by it; the database's dawn does not
//! call that yet, since it does not own who lives where.

/// Towns this close (blocks) swap people by road.
pub const ROAD_RANGE: f64 = 512.0;
/// A rail line between two stations doubles it.
pub const RAIL_RANGE: f64 = 1024.0;
/// The destination must be at least this much happier.
pub const MOOD_MARGIN: f64 = 10.0;
/// Each point of standing between two towns counts as this much mood when a migrant picks where to go.
pub const STANDING_MOOD: f64 = 0.5;

/// A town as migration sees it: where it is and how life is there.
#[derive(Debug, Clone, PartialEq)]
pub struct Place {
    pub id: String,
    pub x: f64,
    pub z: f64,
    pub mood: f64,
    pub free_bedrooms: i32,
}

pub fn distance(a: &Place, b: &Place) -> f64 {
    libm::hypot(a.x - b.x, a.z - b.z) // fdlibm's, as Java's Math.hypot: the same bits natively and in wasm
}

/// The happiest town in reach with a free bedroom and a better life, a friendly town counted happier by its standing
/// with `from` (`standing`, by the other town's id). Standing picks among the towns that would take them; it never
/// makes a worse town good enough. Of equals, the first in `others`.
pub fn destination<'a>(
    from: &Place,
    others: &'a [Place],
    rail_linked: &[&str],
    standing: impl Fn(&str) -> i32,
) -> Option<&'a Place> {
    let reach = |p: &Place| if rail_linked.contains(&p.id.as_str()) { RAIL_RANGE } else { ROAD_RANGE };
    let fits = |p: &&Place| {
        p.id != from.id && p.free_bedrooms > 0 && p.mood >= from.mood + MOOD_MARGIN && distance(from, p) <= reach(p)
    };
    let mut best: Option<(&Place, f64)> = None;
    for p in others.iter().filter(fits) {
        let score = p.mood + STANDING_MOOD * f64::from(standing(&p.id));
        if best.is_none_or(|(_, s)| score > s) {
            best = Some((p, score));
        }
    }
    best.map(|(p, _)| p)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn place(id: &str, x: f64, mood: f64, beds: i32) -> Place {
        Place { id: id.into(), x, z: 0.0, mood, free_bedrooms: beds }
    }

    #[test]
    fn the_happiest_town_in_reach_with_a_bed_takes_them() {
        let from = place("home", 0.0, 40.0, 0);
        let others =
            [place("home", 0.0, 90.0, 5), place("near", 100.0, 60.0, 1), place("glad", 400.0, 70.0, 2), place("full", 50.0, 95.0, 0)];
        assert_eq!(destination(&from, &others, &[], |_| 0).map(|p| p.id.as_str()), Some("glad"));
    }

    #[test]
    fn a_town_must_be_ten_happier_and_within_the_road_or_the_rail() {
        let from = place("home", 0.0, 40.0, 0);
        let barely = [place("same", 10.0, 49.9, 3)];
        assert_eq!(destination(&from, &barely, &[], |_| 0), None);
        let far = [place("far", 800.0, 80.0, 3)];
        assert_eq!(destination(&from, &far, &[], |_| 0), None);
        assert_eq!(destination(&from, &far, &["far"], |_| 0).map(|p| p.id.as_str()), Some("far"));
        let beyond = [place("beyond", 1100.0, 80.0, 3)];
        assert_eq!(destination(&from, &beyond, &["beyond"], |_| 0), None);
    }

    #[test]
    fn standing_picks_among_good_towns_and_never_makes_a_worse_one_good_enough() {
        let from = place("home", 0.0, 40.0, 0);
        let others = [place("glad", 100.0, 70.0, 1), place("friend", 200.0, 60.0, 1), place("poor", 300.0, 45.0, 1)];
        let standing = |id: &str| match id {
            "friend" => 30,
            "poor" => 100,
            _ => 0,
        };
        assert_eq!(destination(&from, &others, &[], standing).map(|p| p.id.as_str()), Some("friend"));
    }

    #[test]
    fn of_equals_the_first_listed() {
        let from = place("home", 0.0, 40.0, 0);
        let others = [place("a", 100.0, 60.0, 1), place("b", 200.0, 60.0, 1)];
        assert_eq!(destination(&from, &others, &[], |_| 0).map(|p| p.id.as_str()), Some("a"));
    }
}
