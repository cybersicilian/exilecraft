//! One issuer, one share class. Amounts are whole garnet beads.
//! Call inside one authoritative transaction with unique accounts and the
//! issuer's real share register. The simulation owns time, order priority,
//! observer knowledge, signing, and durable contract IDs.
#[derive(Debug, PartialEq, Eq)]
pub enum Error {
    Terms,
    SelfTrade,
    Funds,
    Shares,
    Overflow,
    Expired,
    StillOpen,
    Settled,
    Parties,
}

type Result<T> = std::result::Result<T, Error>;

#[derive(Debug, PartialEq, Eq)]
pub struct Position<'a> {
    pub owner: &'a str,
    pub cash: i64,
    pub reserve: i64,
    pub shares: i64,
}

impl Position<'_> {
    fn spendable(&self) -> Result<i64> {
        if self.cash < 0 || self.reserve < 0 || self.shares < 0 || self.owner.is_empty() {
            return Err(Error::Terms);
        }
        Ok((self.cash - self.reserve).max(0))
    }

    /// Evaluate both legs before changing either account. Negative debits
    /// release collateral back from escrow.
    fn after(&self, debit: i64, delivered: i64) -> Result<(i64, i64)> {
        if debit > self.spendable()? {
            return Err(Error::Funds);
        }
        if delivered > self.shares {
            return Err(Error::Shares);
        }
        Ok((
            self.cash.checked_sub(debit).ok_or(Error::Overflow)?,
            self.shares.checked_sub(delivered).ok_or(Error::Overflow)?,
        ))
    }
}

fn total(units: i64, price: i64) -> Result<i64> {
    if units <= 0 || price <= 0 {
        return Err(Error::Terms);
    }
    units.checked_mul(price).ok_or(Error::Overflow)
}

fn settle(
    a: &mut Position<'_>,
    b: &mut Position<'_>,
    debit_a: (i64, i64),
    debit_b: (i64, i64),
) -> Result<()> {
    if a.owner == b.owner {
        return Err(Error::SelfTrade);
    }
    let next_a = a.after(debit_a.0, debit_a.1)?;
    let next_b = b.after(debit_b.0, debit_b.1)?;
    (a.cash, a.shares) = next_a;
    (b.cash, b.shares) = next_b;
    Ok(())
}

/// For a primary offering the seller is the issuer with treasury shares.
/// For a resale the proceeds go only to the selling investor.
pub fn transfer(
    buyer: &mut Position<'_>,
    seller: &mut Position<'_>,
    units: i64,
    price: i64,
) -> Result<()> {
    let amount = total(units, price)?;
    settle(buyer, seller, (amount, -units), (-amount, units))
}

#[derive(Debug, Copy, Clone, PartialEq, Eq)]
pub enum Right {
    Call,
    Put,
}

#[derive(Debug, PartialEq, Eq)]
pub struct Terms {
    pub right: Right,
    pub units: i64,
    pub strike: i64,
    pub premium_per_share: i64,
    pub expires: i64,
}

#[derive(Debug)]
pub struct Contract {
    terms: Terms,
    holder: String,
    writer: String,
    opened: i64,
    closed: bool,
}

impl Contract {
    /// Covered calls lock shares. Cash-secured puts lock the full strike.
    /// The premium cannot be used to satisfy the writer's initial margin.
    pub fn open(
        holder: &mut Position<'_>,
        writer: &mut Position<'_>,
        terms: Terms,
        now: i64,
    ) -> Result<Self> {
        if now < 0 || terms.expires <= now {
            return Err(Error::Terms);
        }
        let premium = total(terms.units, terms.premium_per_share)?;
        let strike = total(terms.units, terms.strike)?;
        let collateral = match terms.right {
            Right::Call => (0, terms.units),
            Right::Put => (strike, 0),
        };
        if writer.spendable()? < collateral.0 {
            return Err(Error::Funds);
        }
        settle(
            holder,
            writer,
            (premium, 0),
            (collateral.0 - premium, collateral.1),
        )?;
        Ok(Self {
            terms,
            holder: holder.owner.into(),
            writer: writer.owner.into(),
            opened: now,
            closed: false,
        })
    }

    /// Include the first value in the money census and the second in shares outstanding.
    pub fn escrow(&self) -> (i64, i64) {
        if self.closed {
            return (0, 0);
        }
        match self.terms.right {
            Right::Call => (0, self.terms.units),
            Right::Put => (self.terms.units * self.terms.strike, 0),
        }
    }

    pub fn exercise(
        &mut self,
        holder: &mut Position<'_>,
        writer: &mut Position<'_>,
        now: i64,
    ) -> Result<()> {
        if self.closed {
            return Err(Error::Settled);
        }
        if now < self.opened {
            return Err(Error::Terms);
        }
        if now >= self.terms.expires {
            return Err(Error::Expired);
        }
        if holder.owner != self.holder || writer.owner != self.writer {
            return Err(Error::Parties);
        }
        let units = self.terms.units;
        let amount = total(units, self.terms.strike)?;
        match self.terms.right {
            Right::Call => settle(holder, writer, (amount, -units), (-amount, 0))?,
            Right::Put => settle(holder, writer, (-amount, units), (0, -units))?,
        }
        self.closed = true;
        Ok(())
    }

    pub fn expire(&mut self, writer: &mut Position<'_>, now: i64) -> Result<()> {
        if self.closed {
            return Err(Error::Settled);
        }
        if now < self.terms.expires {
            return Err(Error::StillOpen);
        }
        if writer.owner != self.writer {
            return Err(Error::Parties);
        }
        let (cash, shares) = self.escrow();
        (writer.cash, writer.shares) = writer.after(-cash, -shares)?;
        self.closed = true;
        Ok(())
    }
}

/// An offer to finance an expedition. The observer supplies a local estimate
/// using news that has reached them. Only legally recoverable loot counts.
/// Shares split the residual after wages, supplies, tolls and the bank fee.
pub struct Expedition {
    pub recoverable_value: i64,
    pub prior_claims: i64,
    pub success_per_thousand: u16,
    pub shares_outstanding: i64,
}

pub const HOARD: &str = "The Eternal Hoard";
pub const HOARD_DISCLOSURE: &str =
    "Your claim survives the death of the expedition. We regret that the collateral may not.";

/// One NPC's bid ceiling, in beads per share. The household's needs reserve
/// is protected even if the bankers have classified the risk as negligible.
/// The caller checks adulthood and supplies the individual's risk budget.
pub fn expedition_bid(
    investor: &Position<'_>,
    offer: &Expedition,
    risk_budget: i64,
    needs_met: f64,
) -> Result<Option<(i64, i64)>> {
    if offer.recoverable_value < 0
        || offer.prior_claims < 0
        || offer.shares_outstanding <= 0
        || offer.success_per_thousand > 1000
        || risk_budget < 0
    {
        return Err(Error::Terms);
    }
    let budget = investor.spendable()?.min(risk_budget);
    // A negative needs score means the person has not yet been to market.
    if needs_met != 1.0 || budget == 0 {
        return Ok(None);
    }
    let residue = (offer.recoverable_value - offer.prior_claims).max(0);
    let price = (i128::from(residue) * i128::from(offer.success_per_thousand)
        / 1000
        / i128::from(offer.shares_outstanding)) as i64;
    if price == 0 || price > budget {
        return Ok(None);
    }
    Ok(Some((price, offer.shares_outstanding.min(budget / price))))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn position(owner: &str, cash: i64, shares: i64) -> Position<'_> {
        Position {
            owner,
            cash,
            reserve: 10,
            shares,
        }
    }
    fn terms(right: Right) -> Terms {
        Terms {
            right,
            units: 3,
            strike: 20,
            premium_per_share: 2,
            expires: 10,
        }
    }
    fn balances(a: &Position, b: &Position, c: &Contract) -> (i64, i64) {
        let (cash, shares) = c.escrow();
        (a.cash + b.cash + cash, a.shares + b.shares + shares)
    }

    #[test]
    fn issue_and_resale_preserve_household_reserve() {
        let mut mill = position("mill", 0, 100);
        let mut npc = position("miller", 60, 0);
        let mut player = position("baker", 100, 0);
        assert_eq!(transfer(&mut npc, &mut mill, 6, 10), Err(Error::Funds));
        transfer(&mut npc, &mut mill, 5, 10).unwrap();
        transfer(&mut player, &mut npc, 2, 12).unwrap();
        assert_eq!((mill.cash, npc.cash, player.cash), (50, 34, 76));
        assert_eq!((mill.shares, npc.shares, player.shares), (95, 3, 2));
    }

    #[test]
    fn call_locks_inventory_and_exercises_only_once() {
        let mut a = position("baker", 100, 0);
        let mut b = position("miller", 20, 3);
        let mut c = Contract::open(&mut a, &mut b, terms(Right::Call), 1).unwrap();
        assert_eq!(balances(&a, &b, &c), (120, 3));
        assert_eq!(transfer(&mut a, &mut b, 1, 1), Err(Error::Shares));
        c.exercise(&mut a, &mut b, 9).unwrap();
        assert_eq!((a.cash, a.shares, b.cash, b.shares), (34, 3, 86, 0));
        assert_eq!(c.exercise(&mut a, &mut b, 9), Err(Error::Settled));
        assert_eq!(c.expire(&mut b, 10), Err(Error::Settled));
    }

    #[test]
    fn put_requires_funding_and_delivery() {
        let mut a = position("baker", 100, 2);
        let mut b = position("bank", 69, 1);
        assert_eq!(
            Contract::open(&mut a, &mut b, terms(Right::Put), 1).unwrap_err(),
            Error::Funds
        );
        assert_eq!((a.cash, b.cash), (100, 69));
        b.cash += 1;
        let mut c = Contract::open(&mut a, &mut b, terms(Right::Put), 1).unwrap();
        assert_eq!(c.escrow(), (60, 0));
        assert_eq!(c.exercise(&mut a, &mut b, 4), Err(Error::Shares));
        assert_eq!(balances(&a, &b, &c), (170, 3));
        transfer(&mut a, &mut b, 1, 15).unwrap();
        c.exercise(&mut a, &mut b, 5).unwrap();
        assert_eq!((a.cash, a.shares, b.cash, b.shares), (139, 0, 31, 3));
    }

    #[test]
    fn expiry_returns_only_collateral_to_the_writer() {
        for right in [Right::Call, Right::Put] {
            let mut a = position("baker", 100, 3);
            let mut b = position("bank", 100, 3);
            let mut imposter = position("other", 100, 3);
            let mut c = Contract::open(&mut a, &mut b, terms(right), 1).unwrap();
            assert_eq!(c.exercise(&mut imposter, &mut b, 4), Err(Error::Parties));
            assert_eq!(c.expire(&mut b, 9), Err(Error::StillOpen));
            assert_eq!(c.exercise(&mut a, &mut b, 10), Err(Error::Expired));
            assert_eq!(c.expire(&mut imposter, 10), Err(Error::Parties));
            c.expire(&mut b, 10).unwrap();
            assert_eq!((a.cash, a.shares, b.cash, b.shares), (94, 3, 106, 3));
            assert_eq!(c.expire(&mut b, 11), Err(Error::Settled));
        }
    }

    #[test]
    fn no_partial_updates_on_overflow() {
        let mut a = position("baker", 100, 0);
        let mut b = position("mill", i64::MAX, 3);
        assert_eq!(transfer(&mut a, &mut b, 1, 10), Err(Error::Overflow));
        assert_eq!(transfer(&mut a, &mut b, 2, i64::MAX), Err(Error::Overflow));
        assert_eq!((a.cash, a.shares, b.cash, b.shares), (100, 0, i64::MAX, 3));
    }

    #[test]
    fn rejected_transfers_leave_both_sides_unchanged() {
        let mut buyer = position("same", 100, 0);
        let mut seller = position("same", 30, 5);
        assert_eq!(transfer(&mut buyer, &mut seller, 1, 5), Err(Error::SelfTrade));
        assert_eq!((buyer.cash, buyer.shares, seller.cash, seller.shares), (100, 0, 30, 5));

        seller.owner = "other";
        assert_eq!(transfer(&mut buyer, &mut seller, 6, 5), Err(Error::Shares));
        assert_eq!(transfer(&mut buyer, &mut seller, 1, 91), Err(Error::Funds));
        assert_eq!((buyer.cash, buyer.shares, seller.cash, seller.shares), (100, 0, 30, 5));
    }

    #[test]
    fn failed_expiry_keeps_collateral_and_contract_open() {
        let mut holder = position("holder", 100, 0);
        let mut writer = position("writer", 100, 0);
        let mut contract = Contract::open(&mut holder, &mut writer, terms(Right::Put), 1).unwrap();
        writer.cash = i64::MAX;
        assert_eq!(contract.expire(&mut writer, 10), Err(Error::Overflow));
        assert_eq!(contract.escrow(), (60, 0));
        writer.cash = 46;
        contract.expire(&mut writer, 10).unwrap();
        assert_eq!(writer.cash, 106);
        assert_eq!(contract.escrow(), (0, 0));
    }

    #[test]
    fn news_changes_bids_and_hunger_stops_investment() {
        let trader = position("miller", 50, 0);
        let mut offer = Expedition {
            recoverable_value: 600,
            prior_claims: 100,
            success_per_thousand: 800,
            shares_outstanding: 20,
        };
        assert_eq!(expedition_bid(&trader, &offer, 100, 1.0), Ok(Some((20, 2))));
        offer.success_per_thousand = 400;
        assert_eq!(expedition_bid(&trader, &offer, 15, 1.0), Ok(Some((10, 1))));
        assert_eq!(expedition_bid(&trader, &offer, 100, 0.5), Ok(None));
        assert_eq!(expedition_bid(&trader, &offer, 100, -1.0), Ok(None));
        offer.prior_claims = 610;
        assert_eq!(expedition_bid(&trader, &offer, 100, 1.0), Ok(None));
    }
}
