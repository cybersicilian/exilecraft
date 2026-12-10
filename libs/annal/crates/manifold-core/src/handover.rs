//! The hand-over: moving a line between two sides (the game and the engine) so that at most one of them ever runs
//! it, over a channel that may lose, repeat, delay and reorder messages.
//!
//! Each side keeps the number of the last hand-over it has seen (its epoch). The owner gives by stopping work and
//! offering the load under the next number; it repeats the offer until it is answered and keeps the load meanwhile.
//! The other side takes any offer numbered above its epoch, and answers. An offer numbered above the giver's own is
//! an answer too: the other side can only have offered again after taking. Old offers and answers are ignored.
//! While an offer is in flight nobody runs the line; nothing is lost, because the giver holds the load until it
//! knows the other side has it.

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Msg<P> {
    Offer { epoch: u64, load: P },
    Accept { epoch: u64 },
}

#[derive(Clone, Debug, PartialEq, Eq)]
enum Phase<P> {
    Away,
    Mine(P),
    Giving(P),
}

/// One side's view of one line.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Side<P> {
    epoch: u64,
    phase: Phase<P>,
}

impl<P: Clone> Side<P> {
    /// The side that starts with the line.
    pub fn owner(load: P) -> Side<P> {
        Side { epoch: 0, phase: Phase::Mine(load) }
    }

    /// The side that starts without it.
    pub fn away() -> Side<P> {
        Side { epoch: 0, phase: Phase::Away }
    }

    pub fn epoch(&self) -> u64 {
        self.epoch
    }

    /// Whether this side may run the line now.
    pub fn owns(&self) -> bool {
        matches!(self.phase, Phase::Mine(_))
    }

    /// Whether this side is waiting for an offer to be answered.
    pub fn giving(&self) -> bool {
        matches!(self.phase, Phase::Giving(_))
    }

    /// The line, to run it: only while this side owns it.
    pub fn load(&mut self) -> Option<&mut P> {
        match &mut self.phase {
            Phase::Mine(load) => Some(load),
            _ => None,
        }
    }

    /// Stops running the line and offers it. `None` unless this side owns it.
    pub fn give(&mut self) -> Option<Msg<P>> {
        match std::mem::replace(&mut self.phase, Phase::Away) {
            Phase::Mine(load) => {
                self.epoch += 1;
                self.phase = Phase::Giving(load);
                self.resend()
            }
            other => {
                self.phase = other;
                None
            }
        }
    }

    /// The offer again, while it is unanswered.
    pub fn resend(&self) -> Option<Msg<P>> {
        match &self.phase {
            Phase::Giving(load) => Some(Msg::Offer { epoch: self.epoch, load: load.clone() }),
            _ => None,
        }
    }

    /// Takes one message from the other side and returns the answer to send, if any.
    pub fn receive(&mut self, msg: Msg<P>) -> Option<Msg<P>> {
        match msg {
            Msg::Offer { epoch, load } if epoch > self.epoch => {
                self.epoch = epoch;
                self.phase = Phase::Mine(load);
                Some(Msg::Accept { epoch })
            }
            // The answer to this offer may have been lost: answer again.
            Msg::Offer { epoch, .. } if epoch == self.epoch && !self.giving() => Some(Msg::Accept { epoch }),
            Msg::Accept { epoch } if epoch == self.epoch && self.giving() => {
                self.phase = Phase::Away;
                None
            }
            _ => None,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::{Msg, Side};
    use annal_det::Stream;

    /// 5,000 seeded runs over a channel that drops, repeats, delays and reorders. The load is a count of the ticks
    /// its owners ran it: never two owners at once, and at the end one owner holding every tick ever run.
    #[test]
    fn one_owner_and_nothing_lost_over_a_lossy_channel() {
        let mut handovers = 0u64;
        for case in 0..5000u64 {
            let s = Stream::new(0x4A2D_0FF, case);
            let mut n = 0u64;
            let mut draw = |k: u64| {
                n += 1;
                s.below(n, k)
            };
            let mut sides = [Side::owner(0u64), Side::away()];
            let mut wires: [Vec<Msg<u64>>; 2] = [vec![], vec![]];
            let mut ticks = 0u64;
            for _ in 0..200 {
                for i in 0..2 {
                    if let Some(load) = sides[i].load() {
                        *load += 1;
                        ticks += 1;
                    }
                    if draw(8) == 0 {
                        wires[1 - i].extend(sides[i].give());
                    }
                    if draw(2) == 0 {
                        wires[1 - i].extend(sides[i].resend());
                    }
                }
                for i in 0..2 {
                    let mut arriving = std::mem::take(&mut wires[i]);
                    while !arriving.is_empty() {
                        let msg = arriving.swap_remove(draw(arriving.len() as u64) as usize);
                        match draw(10) {
                            0..=2 => {}
                            3..=4 => wires[i].push(msg),
                            5 => {
                                wires[i].push(msg.clone());
                                wires[1 - i].extend(sides[i].receive(msg));
                            }
                            _ => wires[1 - i].extend(sides[i].receive(msg)),
                        }
                        assert!(!(sides[0].owns() && sides[1].owns()), "case {case}: two owners");
                    }
                }
            }
            // The channel heals: every message now arrives, and offers are repeated until answered.
            for _ in 0..8 {
                for i in 0..2 {
                    wires[1 - i].extend(sides[i].resend());
                    for msg in std::mem::take(&mut wires[i]) {
                        wires[1 - i].extend(sides[i].receive(msg));
                        assert!(!(sides[0].owns() && sides[1].owns()), "case {case}: two owners");
                    }
                }
            }
            let owners: Vec<u64> = sides.iter_mut().filter_map(|side| side.load().copied()).collect();
            assert_eq!(owners, vec![ticks], "case {case}: one owner holding every tick");
            assert!(!sides[0].giving() && !sides[1].giving(), "case {case}: an offer left unanswered");
            handovers += sides[0].epoch().max(sides[1].epoch());
        }
        println!("{handovers} hand-overs in 5000 runs");
        assert!(handovers > 20_000);
    }
}
