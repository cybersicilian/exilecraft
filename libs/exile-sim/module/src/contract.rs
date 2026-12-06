//! The contract with the game, published as a row (docs/spacetime.md § The contract; the rules crate's
//! `simcore::contract`). The game reads `sim_contract` when it links, or calls `speak` with the contract it was built
//! for, and stands a system down when the database does not serve it, instead of failing call by call.

use exile_sim_rules::simcore::contract::{self, CONTRACT, OLDEST};
use spacetimedb::{ReducerContext, Table, reducer, table};

/// One row: the contract this module serves, the oldest it still serves, and every system as JSON.
#[table(accessor = sim_contract, public)]
#[derive(Clone, PartialEq)]
pub struct SimContract {
    #[primary_key]
    pub id: u32,
    pub contract: u32,
    pub oldest: u32,
    pub systems: String,
}

/// Writes the row when it is missing or older than this module's.
pub fn publish(ctx: &ReducerContext) {
    let systems = serde_json::to_string(&contract::published().systems).unwrap_or_default();
    let row = SimContract { id: 0, contract: CONTRACT, oldest: OLDEST, systems };
    match ctx.db.sim_contract().id().find(0) {
        Some(old) if old == row => {}
        Some(_) => {
            ctx.db.sim_contract().id().update(row);
        }
        None => {
            ctx.db.sim_contract().insert(row);
        }
    }
}

/// The game says which contract it speaks: refused, with what to update, when this module does not serve it.
#[reducer]
pub fn speak(ctx: &ReducerContext, contract: u32) -> Result<(), String> {
    publish(ctx);
    contract::serves(contract)
}
