//! Chunk keeping's daily upkeep (#2324): the twin of Commons' `keeping/ChunkKeeping.upkeep`. Towns keep their own
//! ground by tier and pay for it; an Outpost Deed binds a remote spot to a town for a daily fee and a resident keeper.
//! Half of each fee is destroyed, the rest goes to the keeping town. The database's dawn charges a town its own
//! ground ([`ground`]); outposts are paid from a player's account, which the game holds.

use super::town::Tier;

pub const TOWN_FEE_PER_CHUNK: i64 = 20;
pub const OUTPOST_FEE_PER_CHUNK: i64 = 200;
/// Share of each fee destroyed.
pub const SINK_SHARE: f64 = 0.5;
/// Days of missed upkeep before the chunks unload (the first missed day only warns).
pub const GRACE_DAYS: i32 = 1;
/// A keeper below this mood leaves, unless they like the payer this much (Commons `Mood.STRIKE_BELOW`, friendly).
pub const KEEPER_MOOD: f64 = 20.0;
pub const KEEPER_FRIENDLY: i32 = 25;

/// A request to keep some chunks loaded.
#[derive(Clone, Debug, PartialEq)]
pub struct Claim {
    pub id: String,
    /// Who pays: the town itself for its own ground, or the player who placed the deed.
    pub payer: String,
    pub outpost: bool,
    pub placed_day: i64,
    pub radius: i32,
    pub missed_days: i32,
    pub keeper_present: bool,
    pub keeper_mood: f64,
    pub keeper_relationship: i32,
}

impl Claim {
    pub fn chunks(&self) -> i32 {
        let side = self.radius * 2 + 1;
        side * side
    }

    /// The day's fee at the price level, so the sink keeps pace with inflation.
    pub fn daily_fee(&self, price_level: f64) -> i64 {
        at_level(i64::from(self.chunks()) * if self.outpost { OUTPOST_FEE_PER_CHUNK } else { TOWN_FEE_PER_CHUNK }, price_level)
    }

    /// Does an outpost keeper stay today? A bad mood is survivable if they like you.
    pub fn keeper_stays(&self) -> bool {
        self.keeper_present && (self.keeper_mood >= KEEPER_MOOD || self.keeper_relationship >= KEEPER_FRIENDLY)
    }
}

/// A price at the price level, never rounded away (Commons `PriceLevel.apply`).
pub fn at_level(base: i64, level: f64) -> i64 {
    if base <= 0 {
        return base;
    }
    (((base as f64) * level + 0.5).floor() as i64).max(1)
}

/// The part of a fee that is destroyed.
pub fn sunk(fee: i64) -> i64 {
    ((fee as f64) * SINK_SHARE + 0.5).floor() as i64
}

/// The chunk radius a town of the tier keeps around its hall, or none for a hamlet (Commons `Tier.townKeepRadius`).
pub fn town_radius(tier: Tier) -> Option<i32> {
    match tier {
        Tier::Hamlet => None,
        Tier::Village => Some(1),
        Tier::Town => Some(2),
        Tier::City => Some(3),
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Status {
    Kept,
    Warned,
    Unloaded,
    KeeperLeft,
    OverCap,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Outcome {
    /// The claim's place in the list handed in.
    pub claim: usize,
    pub status: Status,
    pub paid: i64,
    pub sunk: i64,
}

/// One day of upkeep over every claim: town ground first, then outposts oldest first, until the server cap is spent.
/// `pay` takes a fee from a payer and says whether they could cover it. The claims' missed days are counted here.
pub fn upkeep(claims: &mut [Claim], mut pay: impl FnMut(&str, i64) -> bool, server_cap: i32, price_level: f64) -> Vec<Outcome> {
    let mut order: Vec<usize> = (0..claims.len()).collect();
    order.sort_by_key(|&i| (claims[i].outpost, claims[i].placed_day)); // stable, as Java's List.sort
    let mut out = Vec::new();
    let mut used = 0;
    for i in order {
        let c = &mut claims[i];
        if c.outpost && !c.keeper_stays() {
            out.push(Outcome { claim: i, status: Status::KeeperLeft, paid: 0, sunk: 0 });
            continue;
        }
        if used + c.chunks() > server_cap {
            out.push(Outcome { claim: i, status: Status::OverCap, paid: 0, sunk: 0 });
            continue;
        }
        let fee = c.daily_fee(price_level);
        if pay(&c.payer, fee) {
            c.missed_days = 0;
            used += c.chunks();
            out.push(Outcome { claim: i, status: Status::Kept, paid: fee, sunk: sunk(fee) });
        } else {
            c.missed_days += 1;
            let status = if c.missed_days <= GRACE_DAYS { Status::Warned } else { Status::Unloaded };
            if status == Status::Warned {
                used += c.chunks();
            }
            out.push(Outcome { claim: i, status, paid: 0, sunk: 0 });
        }
    }
    out
}

/// A town's own ground for a day at the database's dawn: what its treasury is after the fee, whose kept half comes
/// straight back (so a town that can cover the fee loses the sunk half), and whether it paid. A hamlet keeps no ground
/// and pays nothing; a town that cannot cover the whole fee pays nothing, and the game counts the missed day.
pub fn ground(tier: Tier, treasury: i64, price_level: f64) -> (i64, bool) {
    let Some(radius) = town_radius(tier) else { return (treasury, true) };
    let side = i64::from(radius * 2 + 1);
    let fee = at_level(side * side * TOWN_FEE_PER_CHUNK, price_level);
    if treasury < fee { (treasury, false) } else { (treasury - sunk(fee), true) }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn claim(id: &str, payer: &str, outpost: bool, radius: i32, placed: i64) -> Claim {
        Claim {
            id: id.into(),
            payer: payer.into(),
            outpost,
            placed_day: placed,
            radius,
            missed_days: 0,
            keeper_present: true,
            keeper_mood: 50.0,
            keeper_relationship: 0,
        }
    }

    /// Commons `KeepingTest`: a deed is kept while paid, warned on the first missed day, unloaded on the second, and
    /// kept again once paid.
    #[test]
    fn a_missed_day_warns_and_the_next_unloads() {
        let mut claims = vec![claim("deed", "player", true, 0, 1)];
        let mut coin = 2 * OUTPOST_FEE_PER_CHUNK;
        let day = |claims: &mut Vec<Claim>, coin: &mut i64| {
            upkeep(claims, |_, fee| if *coin >= fee { *coin -= fee; true } else { false }, 100, 1.0)[0].status
        };
        assert_eq!(day(&mut claims, &mut coin), Status::Kept);
        assert_eq!(day(&mut claims, &mut coin), Status::Kept);
        assert_eq!(day(&mut claims, &mut coin), Status::Warned);
        assert_eq!(day(&mut claims, &mut coin), Status::Unloaded);
        coin = OUTPOST_FEE_PER_CHUNK;
        assert_eq!(day(&mut claims, &mut coin), Status::Kept);
        assert_eq!(claims[0].missed_days, 0);
    }

    #[test]
    fn half_of_a_fee_is_sunk_and_it_follows_the_price_level() {
        let mut claims = vec![claim("ground", "town", false, 1, 0)];
        let o = &upkeep(&mut claims, |_, _| true, 100, 1.0)[0];
        assert_eq!((o.paid, o.sunk), (9 * TOWN_FEE_PER_CHUNK, 90));
        assert_eq!(claims[0].daily_fee(1.5), 270);
        assert_eq!(at_level(1, 0.1), 1);
        assert_eq!(at_level(0, 2.0), 0);
    }

    #[test]
    fn town_ground_goes_first_then_outposts_oldest_first_under_the_cap() {
        let mut gone = claim("abandoned", "p", true, 0, 2);
        gone.keeper_present = false;
        let mut claims =
            vec![claim("young", "p", true, 1, 9), gone, claim("old", "p", true, 1, 3), claim("ground", "t", false, 3, 5)];
        let out = upkeep(&mut claims, |_, _| true, 60, 1.0);
        let got: Vec<(&str, Status)> = out.iter().map(|o| (claims[o.claim].id.as_str(), o.status)).collect();
        assert_eq!(
            got,
            [("ground", Status::Kept), ("abandoned", Status::KeeperLeft), ("old", Status::Kept), ("young", Status::OverCap)]
        );
    }

    #[test]
    fn a_sour_keeper_stays_for_a_friend() {
        let mut c = claim("deed", "p", true, 0, 0);
        c.keeper_mood = 5.0;
        assert!(!c.keeper_stays());
        c.keeper_relationship = KEEPER_FRIENDLY;
        assert!(c.keeper_stays());
    }

    #[test]
    fn a_towns_ground_costs_it_the_sunk_half_at_dawn() {
        assert_eq!(ground(Tier::Hamlet, 50, 1.0), (50, true));
        assert_eq!(ground(Tier::Village, 1000, 1.0), (910, true));
        assert_eq!(ground(Tier::Village, 179, 1.0), (179, false));
        assert_eq!(ground(Tier::City, 10_000, 2.0), (10_000 - 980, true));
    }
}
