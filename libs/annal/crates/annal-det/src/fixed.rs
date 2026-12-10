//! Q32.32 fixed point. Persistent state holds no floats (decision 5), so every build computes the same bits.

/// A signed number with 32 fractional bits. Operations are checked: overflow is `None`, never a wrap.
#[derive(Copy, Clone, PartialEq, Eq, PartialOrd, Ord, Hash, Debug, Default)]
pub struct Fix(i64);

fn floor_div(a: i128, b: i128) -> i128 {
    let q = a / b;
    if a % b != 0 && ((a < 0) != (b < 0)) { q - 1 } else { q }
}

impl Fix {
    pub const FRAC_BITS: u32 = 32;
    pub const ZERO: Fix = Fix(0);
    pub const ONE: Fix = Fix(1 << 32);

    pub const fn from_raw(raw: i64) -> Fix {
        Fix(raw)
    }

    pub const fn raw(self) -> i64 {
        self.0
    }

    pub fn from_int(i: i32) -> Fix {
        Fix(i64::from(i) << Self::FRAC_BITS)
    }

    /// `n / d`, rounded toward negative infinity. `None` when `d` is zero or the result does not fit.
    pub fn ratio(n: i64, d: i64) -> Option<Fix> {
        if d == 0 {
            return None;
        }
        i64::try_from(floor_div(i128::from(n) << Self::FRAC_BITS, i128::from(d))).ok().map(Fix)
    }

    /// The whole part, rounded toward negative infinity.
    pub fn floor(self) -> i64 {
        self.0 >> Self::FRAC_BITS
    }

    /// The fraction left above the floor, in `[0, 1)`.
    pub fn fract(self) -> Fix {
        Fix(self.0 & 0xFFFF_FFFF)
    }

    pub fn checked_add(self, o: Fix) -> Option<Fix> {
        self.0.checked_add(o.0).map(Fix)
    }

    pub fn checked_sub(self, o: Fix) -> Option<Fix> {
        self.0.checked_sub(o.0).map(Fix)
    }

    /// The product, rounded toward negative infinity.
    pub fn checked_mul(self, o: Fix) -> Option<Fix> {
        i64::try_from((i128::from(self.0) * i128::from(o.0)) >> Self::FRAC_BITS).ok().map(Fix)
    }

    /// The quotient, rounded toward negative infinity.
    pub fn checked_div(self, o: Fix) -> Option<Fix> {
        if o.0 == 0 {
            return None;
        }
        i64::try_from(floor_div(i128::from(self.0) << Self::FRAC_BITS, i128::from(o.0))).ok().map(Fix)
    }
}

/// Whole units out of a fractional flow: add the flow to the carry, take the floor, keep the fraction. Over any
/// number of steps the units taken plus the carry equal the flow put in, so no step creates or loses a unit.
pub fn take_whole(carry: &mut Fix, flow: Fix) -> Option<i64> {
    let total = carry.checked_add(flow)?;
    *carry = total.fract();
    Some(total.floor())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn arithmetic_rounds_down_and_checks() {
        assert_eq!(Fix::ratio(1, 2).unwrap().raw(), 1 << 31);
        assert_eq!(Fix::ratio(-1, 2).unwrap().floor(), -1);
        assert_eq!(Fix::ratio(7, 2).unwrap().floor(), 3);
        assert_eq!(Fix::ratio(1, 0), None);
        let third = Fix::ratio(1, 3).unwrap();
        assert_eq!(third.checked_mul(Fix::from_int(3)).unwrap().raw(), (1i64 << 32) - 1);
        assert_eq!(Fix::from_int(6).checked_div(Fix::from_int(4)).unwrap(), Fix::ratio(3, 2).unwrap());
        assert_eq!(Fix::from_raw(i64::MAX).checked_add(Fix::ONE), None);
        assert_eq!(Fix::from_raw(i64::MAX).checked_mul(Fix::from_int(2)), None);
        assert_eq!(Fix::ratio(-7, 2).unwrap().fract(), Fix::ratio(1, 2).unwrap());
    }

    #[test]
    fn carried_fractions_conserve_units() {
        let flow = Fix::ratio(7, 3).unwrap();
        let mut carry = Fix::ZERO;
        let mut taken = 0i64;
        for _ in 0..3000 {
            taken += take_whole(&mut carry, flow).unwrap();
        }
        let put_in = flow.raw() * 3000;
        assert_eq!((taken << 32) + carry.raw(), put_in);
        assert!(carry < Fix::ONE && carry >= Fix::ZERO);
    }
}
