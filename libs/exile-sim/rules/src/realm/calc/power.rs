//! Sums over town ledgers, never stored. Levies and defences are in thousandths of a fighter so integer rounding never
//! zeroes a hamlet; loyalty and reach are permille. Floats appear only in the odds, and are used at once.

use crate::realm::people::Culture;
use crate::realm::world::TownView;

/// L_t = (⌈pop·levy_share/1000⌉ + guards) · (500 + mood/2)/1000, in thousandths.
pub fn levy(t: &TownView, c: &Culture) -> i64 {
    let raised = (i64::from(t.population) * i64::from(c.levy_share) + 999) / 1000 + i64::from(t.guards);
    raised * i64::from(500 + t.mood_permille / 2)
}

/// D_t = L_t·(1 + walls/4)·min(1, stock_days/8).
pub fn defence(t: &TownView, c: &Culture) -> i64 {
    levy(t, c) * i64::from(4 + t.walls) / 4 * i64::from(t.stock_days.clamp(0, 8)) / 8
}

/// λ = clamp((opinion + 50)/100, 0, 1), permille.
pub fn loyalty(opinion: i32) -> i64 {
    i64::from((opinion + 50) * 10).clamp(0, 1000)
}

/// e(h) = 1/(1 + (h/4)²), permille.
pub fn reach(hops: i32) -> i64 {
    let q = f64::from(hops) / 4.0;
    (1000.0 / (1.0 + q * q) + 0.5).floor() as i64
}

/// A vassal's power as its liege counts it: λ·e(h)·P_v.
pub fn vassal_share(power: i64, opinion: i32, hops: i32) -> i64 {
    power * loyalty(opinion) / 1000 * reach(hops) / 1000
}

/// Off-screen siege odds: p = A²/(A² + D²).
pub fn siege_odds(attack: i64, defence: i64) -> f64 {
    let (a, d) = (attack as f64, defence as f64);
    if a <= 0.0 {
        return 0.0;
    }
    a * a / (a * a + d * d)
}

/// Revolt chance: p = 0.5·σ((F/P_liege − 0.6)/0.15).
pub fn revolt_chance(faction: i64, liege: i64) -> f64 {
    let ratio = if liege <= 0 { 10.0 } else { faction as f64 / liege as f64 };
    0.5 / (1.0 + libm::exp(-(ratio - 0.6) / 0.15))
}

/// Death chance a season: q = 0.0012·e^(0.022·(age − 120)), capped at 0.25.
pub fn death_chance(age_turns: i32) -> f64 {
    (0.0012 * libm::exp(0.022 * f64::from(age_turns - 120))).min(0.25)
}
