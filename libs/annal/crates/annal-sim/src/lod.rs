//! Levels of detail for people (axiom A10). A place's people are a **cohort**, a count, until someone among them
//! matters: then one is **promoted** to a figure with an id of their own. A figure who no longer matters and whom
//! nothing refers to is **culled** back into the count. Moving between the levels conserves the total (the tier-3
//! law "people are conserved across levels of detail"), and a figure something refers to is never culled.
//!
//! Past the fine window a whole cohort is **demoted** (#3214): every figure nothing refers to folds back into the
//! count at once. The total is the same before and after; the tier above writes one digest row for the fold.

use std::collections::BTreeSet;

#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Pool {
    /// People held only as a count.
    pub count: u64,
    /// People held as figures.
    pub figures: BTreeSet<u64>,
}

impl Pool {
    pub fn new(count: u64) -> Pool {
        Pool { count, figures: BTreeSet::new() }
    }

    pub fn total(&self) -> u64 {
        self.count + self.figures.len() as u64
    }

    /// Promotes one of the count to `figure`. Refused when the count is empty or the id is already a figure here.
    pub fn promote(&mut self, figure: u64) -> bool {
        if self.count == 0 || self.figures.contains(&figure) {
            return false;
        }
        self.count -= 1;
        self.figures.insert(figure);
        true
    }

    /// Culls `figure` back into the count unless `referenced` says something still refers to them.
    pub fn cull(&mut self, figure: u64, referenced: impl Fn(u64) -> bool) -> bool {
        if referenced(figure) || !self.figures.remove(&figure) {
            return false;
        }
        self.count += 1;
        true
    }

    /// Demotes the cohort: every figure `referenced` does not vouch for folds back into the count. Returns the
    /// figures folded, in order. The total does not change.
    pub fn demote(&mut self, referenced: impl Fn(u64) -> bool) -> Vec<u64> {
        let folded: Vec<u64> = self.figures.iter().copied().filter(|f| !referenced(*f)).collect();
        for f in &folded {
            self.figures.remove(f);
        }
        self.count += folded.len() as u64;
        folded
    }

    /// A figure's death: they leave the total.
    pub fn died(&mut self, figure: u64) -> bool {
        self.figures.remove(&figure)
    }

    /// Births and deaths among the count; the count never goes below zero. Returns the deaths that happened.
    pub fn change(&mut self, born: u64, died: u64) -> u64 {
        let died = died.min(self.count + born);
        self.count = self.count + born - died;
        died
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_det::Stream;

    /// Seeded runs of promotions and culls: the total moves only by births and deaths, and a referenced figure stays.
    #[test]
    fn people_are_conserved_across_levels_of_detail() {
        for case in 0..100u64 {
            let s = Stream::new(31, case);
            let mut pool = Pool::new(s.below(0, 40));
            let mut expected = pool.total();
            let keep: BTreeSet<u64> = (0..5).map(|i| s.below(1000 + i, 20)).collect();
            for i in 0..200u64 {
                let figure = s.below(10 + i, 20);
                match s.below(5000 + i, 5) {
                    4 => {
                        // A whole-cohort demotion now and then: the unreferenced fold, the referenced stay.
                        if s.below(9000 + i, 10) == 0 {
                            let before = pool.figures.clone();
                            let folded = pool.demote(|f| keep.contains(&f));
                            assert!(folded.iter().all(|f| before.contains(f) && !keep.contains(f)));
                            assert!(pool.figures.iter().all(|f| keep.contains(f)), "only referenced figures remain");
                            assert_eq!(pool.figures.len() + folded.len(), before.len());
                        }
                    }
                    0 => {
                        pool.promote(figure);
                    }
                    1 => {
                        let was = pool.figures.contains(&figure);
                        let culled = pool.cull(figure, |f| keep.contains(&f));
                        assert_eq!(culled, was && !keep.contains(&figure));
                    }
                    2 => {
                        let (born, died) = (s.below(7000 + i, 5), s.below(8000 + i, 5));
                        let died = pool.change(born, died);
                        expected = expected + born - died;
                    }
                    _ => {
                        if pool.died(figure) {
                            expected -= 1;
                        }
                    }
                }
                assert_eq!(pool.total(), expected, "case {case} step {i}");
            }
        }
    }
}
