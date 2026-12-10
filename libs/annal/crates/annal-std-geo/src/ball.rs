//! Geometry on the ball in integers. A point on the ball is a unit vector in Q2.30 (`ONE` is 1.0), +Y toward the
//! map's centre (the north pole). The map is the ball's azimuthal-equidistant projection round that pole, as the
//! game's `GlobeMap` draws it: a map position `r` blocks out stands for the point at angle `r / R` from the pole.
//! Sines and cosines are Taylor series in 128-bit integers and square roots are integer Newton steps, so the same
//! inputs give the same bits on every build, native and WebAssembly (decision 5).

pub const BITS: u32 = 30;
pub const ONE: i64 = 1 << BITS;
/// pi in Q2.30, rounded.
pub const PI: i64 = 3_373_259_426;

/// A unit vector on the ball, Q2.30.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord, Hash, Default)]
pub struct V3(pub [i64; 3]);

/// The integer square root, rounded down.
pub fn isqrt(n: u128) -> u128 {
    if n < 2 {
        return n;
    }
    let mut x = 1u128 << (128 - n.leading_zeros()).div_ceil(2);
    loop {
        let y = (x + n / x) / 2;
        if y >= x {
            return x;
        }
        x = y;
    }
}

fn mul(a: i128, b: i128) -> i128 {
    (a * b) >> BITS
}

/// sin and cos of `x` in `[0, pi/2]`, Q2.30.
fn sin_cos_quarter(x: i64) -> (i64, i64) {
    let x = i128::from(x);
    let one = i128::from(ONE);
    let x2 = mul(x, x);
    // Horner from the deepest term: sin x = x(1 - x²/(2·3)(1 - x²/(4·5)(...))), cos x = 1 - x²/(1·2)(1 - x²/(3·4)(...)).
    let mut s = one;
    for k in (1..=8i128).rev() {
        s = one - mul(x2, s) / ((2 * k) * (2 * k + 1));
    }
    let mut c = one;
    for k in (1..=8i128).rev() {
        c = one - mul(x2, c) / ((2 * k - 1) * (2 * k));
    }
    (mul(x, s) as i64, c as i64)
}

/// sin and cos of `x` in `[0, pi]`, Q2.30.
pub fn sin_cos(x: i64) -> (i64, i64) {
    let x = x.clamp(0, PI);
    if x <= PI / 2 {
        sin_cos_quarter(x)
    } else {
        let (s, c) = sin_cos_quarter(PI - x);
        (s, -c)
    }
}

/// The point on the ball that map block (x, z) stands for, on a ball of `radius` blocks; `None` past the south
/// pole (more than pi·R out), which the disc does not hold.
pub fn to_ball(x: i64, z: i64, radius: i64) -> Option<V3> {
    let r2 = (i128::from(x) * i128::from(x) + i128::from(z) * i128::from(z)) as u128;
    if r2 == 0 {
        return Some(V3([0, ONE, 0]));
    }
    let r = isqrt(r2 << (2 * BITS)) as i128;
    let phi = r / i128::from(radius);
    if phi > i128::from(PI) {
        return None;
    }
    let (s, c) = sin_cos(phi as i64);
    let along = |a: i64| ((i128::from(a) * i128::from(s)) << BITS) / r;
    Some(V3([along(x) as i64, c, along(z) as i64]))
}

impl V3 {
    /// The vector scaled to length one; `None` for the zero vector.
    pub fn unit(raw: [i64; 3]) -> Option<V3> {
        let len2: u128 = raw.iter().map(|&v| (i128::from(v) * i128::from(v)) as u128).sum();
        let len = isqrt(len2) as i128;
        if len == 0 {
            return None;
        }
        Some(V3(raw.map(|v| ((i128::from(v) << BITS) / len) as i64)))
    }

    /// Squared chord between two points, Q4.60.
    pub fn chord2(&self, o: &V3) -> u128 {
        (0..3).map(|i| {
            let d = i128::from(self.0[i] - o.0[i]);
            (d * d) as u128
        }).sum()
    }

    /// The chord, Q2.30.
    pub fn chord(&self, o: &V3) -> i64 {
        isqrt(self.chord2(o)) as i64
    }
}

/// The squared chord, Q4.60, that spans `blocks` of great-circle distance on a ball of `radius` blocks.
pub fn chord2_for(blocks: i64, radius: i64) -> u128 {
    let half = ((i128::from(blocks) << BITS) / i128::from(radius) / 2).clamp(0, i128::from(PI / 2)) as i64;
    let c = 2 * i128::from(sin_cos(half).0);
    (c * c) as u128
}

#[cfg(test)]
mod tests {
    use super::*;

    fn f(q: i64) -> f64 {
        q as f64 / ONE as f64
    }

    #[test]
    fn integer_trig_matches_the_floats_to_two_parts_in_a_hundred_million() {
        for i in 0..=2_000i64 {
            let x = PI * i / 2_000;
            let (s, c) = sin_cos(x);
            let xf = f(x);
            assert!((f(s) - xf.sin()).abs() < 2e-8 && (f(c) - xf.cos()).abs() < 2e-8, "at {xf}");
        }
        for n in [0u128, 1, 2, 3, 4, 15, 16, 17, 1 << 64, u128::MAX] {
            let r = isqrt(n);
            assert!(r * r <= n && (r + 1).checked_mul(r + 1).is_none_or(|q| q > n), "isqrt {n}");
        }
    }

    #[test]
    fn the_projection_is_the_games_and_the_disc_ends_at_the_south_pole() {
        let r = 3_189i64;
        for (x, z) in [(0, 0), (100, -40), (2_500, 0), (-3_000, 4_000), (0, 10_000)] {
            let p = to_ball(x, z, r).unwrap();
            let (xf, zf) = (x as f64, z as f64);
            let d = (xf * xf + zf * zf).sqrt();
            let t = if d == 0.0 { 1.0 } else { (d / r as f64).sin() / (d / r as f64) };
            let want = [xf * t / r as f64, (d / r as f64).cos(), zf * t / r as f64];
            for i in 0..3 {
                assert!((f(p.0[i]) - want[i]).abs() < 5e-8, "({x}, {z}) axis {i}");
            }
            let len2: i128 = p.0.iter().map(|&v| i128::from(v) * i128::from(v)).sum();
            assert!((len2 - (i128::from(ONE) * i128::from(ONE))).abs() < i128::from(ONE) * 16, "unit length");
        }
        assert!(to_ball(0, 10_018, r).is_some() && to_ball(0, 10_019, r).is_none());
        // A quarter of a great circle (about 5,009 blocks) is a chord of sqrt 2.
        assert!((f(isqrt(chord2_for(5_009, r)) as i64) - 2f64.sqrt()).abs() < 1e-3);
    }
}
