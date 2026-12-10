//! Exact share splitting: a whole quantity divided by weights, with nothing created and nothing lost.

/// Splits `total` in proportion to `weights`. Each share is the floor of its exact portion; the units left over go
/// one each to the largest remainders, ties to the lower index. The shares always sum to `total`, and a zero weight
/// always gets zero. `None` only when there is something to split and every weight is zero.
pub fn split(total: u64, weights: &[u64]) -> Option<Vec<u64>> {
    let sum: u128 = weights.iter().map(|&w| u128::from(w)).sum();
    if sum == 0 {
        return (total == 0).then(|| vec![0; weights.len()]);
    }
    let mut shares = Vec::with_capacity(weights.len());
    let mut rest = Vec::with_capacity(weights.len());
    let mut given: u128 = 0;
    for (i, &w) in weights.iter().enumerate() {
        let exact = u128::from(total) * u128::from(w);
        let whole = exact / sum;
        shares.push(whole as u64);
        rest.push((exact % sum, i));
        given += whole;
    }
    let left = (u128::from(total) - given) as usize;
    rest.sort_by(|a, b| b.0.cmp(&a.0).then(a.1.cmp(&b.1)));
    for &(_, i) in rest.iter().take(left) {
        shares[i] += 1;
    }
    Some(shares)
}

#[cfg(test)]
mod tests {
    use super::split;
    use crate::rng::Stream;

    #[test]
    fn shares_return_the_whole() {
        assert_eq!(split(10, &[1, 1, 1]), Some(vec![4, 3, 3]));
        assert_eq!(split(0, &[0, 0]), Some(vec![0, 0]));
        assert_eq!(split(5, &[0, 0]), None);
        assert_eq!(split(7, &[]), None);
        assert_eq!(split(u64::MAX, &[u64::MAX, u64::MAX]).unwrap().iter().map(|&x| u128::from(x)).sum::<u128>(), u128::from(u64::MAX));
        let s = Stream::new(7, 1);
        for case in 0..2000u64 {
            let n = 1 + s.below(case * 64, 9) as usize;
            let weights: Vec<u64> = (0..n).map(|j| s.below(case * 64 + 1 + j as u64, 50)).collect();
            let total = s.at(case * 64 + 20) >> s.below(case * 64 + 21, 64);
            match split(total, &weights) {
                None => assert!(weights.iter().all(|&w| w == 0) && total > 0),
                Some(shares) => {
                    assert_eq!(shares.iter().map(|&x| u128::from(x)).sum::<u128>(), u128::from(total));
                    assert!(shares.iter().zip(&weights).all(|(&x, &w)| w > 0 || x == 0));
                }
            }
        }
    }
}
