//! Generation tiers (U11, #3176; decision 25): how much of a world's pre-history is kept.
//!
//! - **Standard** (the default): 500 years. Bulk rows (prices, supplies, census) older than the last century are
//!   culled to their place and time, after era digests have counted them; the rest is kept whole and compacted.
//! - **Full** (by choice): 1,000 years, every row kept whole, compacted.
//! - **Archive** (dedicated servers): as Full, and packaged with its fixity, schema, encoding and decoders.

use crate::{prehistory, Seat};
use annal_archive::{compact_all, digest_eras, Compacted};
use annal_model::{ModelError, Schema};
use annal_slice::{World, YEAR_DAYS};
use annal_std_geo::plan::Plan;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Tier {
    Standard,
    Full,
    Archive,
}

/// Kinds whose old detail the Standard tier culls.
pub const BULK: [u32; 3] = [annal_std_economy::PRICED, annal_std_economy::SUPPLIED, annal_std_demography::CENSUS];
/// The span of an era digest: a century.
pub const ERA_DAYS: u32 = 100 * YEAR_DAYS;

impl Tier {
    pub fn word(self) -> &'static str {
        match self {
            Tier::Standard => "standard",
            Tier::Full => "full",
            Tier::Archive => "archive",
        }
    }

    pub fn from_word(w: &str) -> Option<Tier> {
        [Tier::Standard, Tier::Full, Tier::Archive].into_iter().find(|t| t.word() == w)
    }

    pub fn years(self) -> u32 {
        match self {
            Tier::Standard => 500,
            Tier::Full | Tier::Archive => 1_000,
        }
    }
}

/// The slice's schema with the archive's kinds.
pub fn schema() -> Schema {
    Schema::new(annal_slice::schema().kinds().cloned().chain(annal_archive::kinds()).collect()).expect("the kinds are distinct")
}

/// What retention did to a generated world.
#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Retained {
    pub eras: u64,
    pub compacted: Compacted,
}

/// Generates a plan's pre-history at a tier (`years` overrides the tier's), then keeps it as the tier says.
pub fn generate(plan: &Plan, tier: Tier, years: Option<u32>, threads: usize) -> Result<(World, Vec<Seat>, Retained), ModelError> {
    let years = years.unwrap_or(tier.years());
    let (mut world, seats) = prehistory(plan, years, threads)?;
    world.schema = schema();
    world.log.seal()?;
    let mut kept = Retained::default();
    let compacted = if tier == Tier::Standard {
        let cutoff = years.saturating_sub(100) * YEAR_DAYS;
        let before = cutoff / ERA_DAYS * ERA_DAYS;
        kept.eras = digest_eras(&mut world.log, &world.schema, ERA_DAYS, before, &BULK)?;
        compact_all(&mut world.log, |r| r.time < before && BULK.contains(&r.kind))?
    } else {
        compact_all(&mut world.log, |_| false)?
    };
    kept.compacted = compacted;
    Ok((world, seats, kept))
}
