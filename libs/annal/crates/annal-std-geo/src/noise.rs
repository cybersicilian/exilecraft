//! Value noise read on the ball, in integers: lattice values from the counter-based generator, smoothstep blended.
//! A field read at a point on the ball has the same size everywhere on it, as `docs/globe.md` § Generated on the
//! sphere asks of every field.

use crate::ball::{V3, BITS, ONE};
use annal_det::rng::at;

fn lattice(seed: u64, octave: u64, c: [i64; 3]) -> i64 {
    let key = (c[0] as u64).wrapping_mul(0x9E37_79B9_7F4A_7C15) ^ (c[1] as u64).wrapping_mul(0xC2B2_AE3D_27D4_EB4F) ^ (c[2] as u64).wrapping_mul(0x1656_67B1_9E37_79F9);
    // Q2.30 in [-1/2, 1/2).
    ((at(seed, octave, key) >> 34) as i64) - (ONE >> 1)
}

fn smooth(t: i64) -> i64 {
    let t = i128::from(t);
    let one = i128::from(ONE);
    ((t * t >> BITS) * (3 * one - 2 * t) >> BITS) as i64
}

fn lerp(a: i64, b: i64, t: i64) -> i64 {
    a + ((i128::from(b - a) * i128::from(t)) >> BITS) as i64
}

/// One octave at `freq` lattice cells per unit of length.
fn octave(seed: u64, n: u64, p: &V3, freq: i64) -> i64 {
    let q = p.0.map(|v| v * freq);
    let cell = q.map(|v| v >> BITS);
    let frac = q.map(|v| smooth(v & (ONE - 1)));
    let mut corner = [0i64; 8];
    for (i, c) in corner.iter_mut().enumerate() {
        *c = lattice(seed, n, [cell[0] + (i & 1) as i64, cell[1] + (i >> 1 & 1) as i64, cell[2] + (i >> 2 & 1) as i64]);
    }
    let x: Vec<i64> = (0..4).map(|j| lerp(corner[2 * j], corner[2 * j + 1], frac[0])).collect();
    lerp(lerp(x[0], x[1], frac[1]), lerp(x[2], x[3], frac[1]), frac[2])
}

/// Fractal value noise: `octaves` octaves from `freq`, each twice as fine and half as strong. Q2.30, within ±1.
pub fn field(seed: u64, p: &V3, freq: i64, octaves: u32) -> i64 {
    (0..octaves).map(|o| octave(seed, u64::from(o), p, freq << o) >> o).sum()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::ball::to_ball;

    #[test]
    fn the_field_is_pure_bounded_and_continuous() {
        let r = 3_189;
        let mut last: Option<i64> = None;
        for x in (-4_000..4_000).step_by(16) {
            let p = to_ball(x, 1_200, r).unwrap();
            let v = field(11, &p, 8, 4);
            assert_eq!(v, field(11, &p, 8, 4));
            assert!(v.abs() < ONE);
            if let Some(prev) = last {
                assert!((v - prev).abs() < ONE / 2, "a step of 16 blocks moves the field a little");
            }
            last = Some(v);
        }
        assert_ne!(field(11, &to_ball(5, 5, r).unwrap(), 8, 4), field(12, &to_ball(5, 5, r).unwrap(), 8, 4));
    }
}
