//! Counter-based randomness: a value is a pure function of (seed, stream, counter). There is no generator state to
//! advance, so adding a draw never reshuffles any other draw, and draws can be made in any order on any thread.

use crate::fixed::Fix;

const fn mix(mut z: u64) -> u64 {
    z ^= z >> 30;
    z = z.wrapping_mul(0xBF58_476D_1CE4_E5B9);
    z ^= z >> 27;
    z = z.wrapping_mul(0x94D0_49BB_1331_11EB);
    z ^ (z >> 31)
}

/// The 64 bits at (seed, stream, counter).
pub const fn at(seed: u64, stream: u64, counter: u64) -> u64 {
    let a = mix(seed.wrapping_add(0x9E37_79B9_7F4A_7C15));
    let b = mix(a ^ stream.wrapping_mul(0xC2B2_AE3D_27D4_EB4F).wrapping_add(0x1656_67B1_9E37_79F9));
    mix(b ^ counter.wrapping_mul(0x9E37_79B9_7F4A_7C15).wrapping_add(0xD6E8_FEB8_6659_FD93))
}

/// One stream of a seed: the draws a single subject makes.
#[derive(Copy, Clone, Debug, PartialEq, Eq)]
pub struct Stream {
    seed: u64,
    stream: u64,
}

impl Stream {
    pub const fn new(seed: u64, stream: u64) -> Stream {
        Stream { seed, stream }
    }

    pub const fn at(&self, counter: u64) -> u64 {
        at(self.seed, self.stream, counter)
    }

    /// A stream of its own under this one, for a labelled sub-subject.
    pub const fn child(&self, label: u64) -> Stream {
        Stream { seed: at(self.seed, self.stream, label), stream: label }
    }

    /// A uniform value in `[0, n)`, without modulo bias; 0 when `n` is 0. A rejected draw is redrawn from a salted
    /// seed, so it takes no other counter's value.
    pub fn below(&self, counter: u64, n: u64) -> u64 {
        if n == 0 {
            return 0;
        }
        let threshold = n.wrapping_neg() % n;
        let mut attempt = 0u64;
        loop {
            let x = if attempt == 0 { self.at(counter) } else { at(self.seed ^ mix(attempt), self.stream, counter) };
            let wide = u128::from(x) * u128::from(n);
            if (wide as u64) >= threshold {
                return (wide >> 64) as u64;
            }
            attempt += 1;
        }
    }

    /// True with probability `p`, which is clamped to `[0, 1]`.
    pub fn chance(&self, counter: u64, p: Fix) -> bool {
        let p = p.raw().clamp(0, Fix::ONE.raw()) as u64;
        (self.at(counter) >> 32) < p
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn draws_are_pure_and_spread() {
        assert_eq!(at(1, 2, 3), at(1, 2, 3));
        assert_ne!(at(1, 2, 3), at(1, 2, 4));
        assert_ne!(at(1, 2, 3), at(1, 3, 3));
        assert_ne!(at(1, 2, 3), at(2, 2, 3));
        let s = Stream::new(42, 0);
        let mut buckets = [0u32; 10];
        for c in 0..100_000 {
            buckets[s.below(c, 10) as usize] += 1;
        }
        assert!(buckets.iter().all(|&b| (9_500..10_500).contains(&b)), "{buckets:?}");
        let heads = (0..100_000).filter(|&c| s.chance(c, Fix::ratio(1, 4).unwrap())).count();
        assert!((24_000..26_000).contains(&heads), "{heads}");
        assert!(s.chance(0, Fix::ONE) && !s.chance(0, Fix::ZERO));
        assert_eq!(s.below(5, 0), 0);
        assert!((0..1000).all(|c| s.below(c, 3) < 3 && s.below(c, u64::MAX) < u64::MAX));
        assert_ne!(s.child(1).at(0), s.child(2).at(0));
    }
}
