//! All the simulation's chance: a counter hash of (seed, turn, step, subject, salt), never a sequential generator, so
//! adding a step or a subject never reshuffles anyone else's outcome. Bit for bit the Java's `Dice`.

const TWO_POW_MINUS_53: f64 = 1.0 / (1u64 << 53) as f64;

fn mul(v: i32, m: u64) -> u64 {
    (i64::from(v) as u64).wrapping_mul(m)
}

pub fn hash(seed: i64, x: i32, z: i32, salt: i32) -> i64 {
    let mut h = seed as u64
        ^ mul(x, 0x9E37_79B9_7F4A_7C15)
        ^ mul(z, 0xC2B2_AE3D_27D4_EB4F)
        ^ mul(salt, 0x1656_67B1_9E37_79F9);
    h ^= h >> 33;
    h = h.wrapping_mul(0xFF51_AFD7_ED55_8CCD);
    h ^= h >> 33;
    h = h.wrapping_mul(0xC4CE_B9FE_1A85_EC53);
    h ^= h >> 33;
    h as i64
}

/// A uniform roll in [0, 1).
pub fn roll(seed: i64, turn: i32, step: i32, subject: i64, salt: i32) -> f64 {
    let h = hash(seed, turn, step, salt);
    let h = hash(h, subject as i32, (subject as u64 >> 32) as i32, 0x5EA5);
    (h as u64 >> 11) as f64 * TWO_POW_MINUS_53
}

/// A uniform index in [0, n).
pub fn pick(seed: i64, turn: i32, step: i32, subject: i64, salt: i32, n: i32) -> i32 {
    (n - 1).min((roll(seed, turn, step, subject, salt) * f64::from(n)) as i32)
}

/// Java's `String.hashCode`, which names some dice subjects.
pub fn java_hash(s: &str) -> i32 {
    s.encode_utf16().fold(0i32, |h, u| h.wrapping_mul(31).wrapping_add(i32::from(u)))
}

#[cfg(test)]
mod tests {
    #[test]
    fn java_hash_is_javas() {
        assert_eq!(super::java_hash("star_wyrm"), "star_wyrm".bytes().fold(0i32, |h, b| h.wrapping_mul(31).wrapping_add(b.into())));
        assert_eq!(super::java_hash("hello"), 99_162_322);
    }
}
