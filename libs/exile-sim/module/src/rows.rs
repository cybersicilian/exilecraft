//! The tables. All private: a caller sees rows through the views, its own only.

use crate::run_slice;
use spacetimedb::{Identity, ScheduleAt, table};

/// A world and where it stands. Its history is being made while `turn` is short of `until`.
#[table(accessor = world)]
#[derive(Clone)]
pub struct World {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    /// Its owner and name.
    #[unique]
    pub key: String,
    #[index(btree)]
    pub owner: Identity,
    pub name: String,
    /// Seasons turned.
    pub turn: i32,
    /// Seasons of history.
    pub until: i32,
    /// The turn the Starfall strikes in, or -1.
    pub starfall_turn: i32,
    pub starfall_severity: i32,
    /// The seasons it shows, none when the first is past the last.
    pub from_turn: i32,
    pub to_turn: i32,
    /// Its seasons turn on its economy's clock (`seasons`, #2322): the game reads them back, and a save opened behind
    /// the world goes on from where the world is, never back.
    #[default(false)]
    pub clocked: bool,
    /// The turn whose ledger a reopened save of a clocked world reads (`my_ledgers`); -1 for the world's own turn.
    #[default(OWN_TURN)]
    pub opened: i32,
}

/// `World::opened` when the game reads the world's own turn.
pub const OWN_TURN: i32 = -1;

impl World {
    pub fn making(&self) -> bool {
        self.turn < self.until
    }

    /// The turn whose records the game reads.
    pub fn ledger_turn(&self) -> i32 {
        if self.opened >= 0 { self.opened } else { self.turn }
    }

    pub fn show(&mut self, from_turn: i32, to_turn: i32) {
        self.from_turn = from_turn;
        self.to_turn = to_turn;
    }
}

/// What a world is made on and never changes: the rules' config and the lands.
#[table(accessor = ground)]
pub struct Ground {
    #[primary_key]
    pub world: u64,
    pub config: String,
    pub lands: String,
}

/// A world's records after a turn. The live ones are kept for a few turns, so an older save can go back.
#[table(accessor = ledger, index(accessor = by_turn, btree(columns = [world, turn])))]
#[derive(Clone)]
pub struct Ledger {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    pub world: u64,
    pub turn: i32,
    pub state: String,
    /// The towns and ties, without the lands.
    pub view: String,
}

/// What happened in the season that led to `turn`.
#[table(accessor = season, index(accessor = by_turn, btree(columns = [world, turn])))]
#[derive(Clone)]
pub struct Season {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    pub world: u64,
    pub turn: i32,
    pub events: String,
}

/// A deed the game reported, and the ledger's turn then: the next season reads it.
#[table(accessor = deed, index(accessor = by_turn, btree(columns = [world, turn])))]
pub struct Deed {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    #[unique]
    pub key: String,
    pub world: u64,
    pub turn: i32,
    pub act: String,
}

/// The next slice of a history.
#[table(accessor = slice, scheduled(run_slice))]
pub struct Slice {
    #[primary_key]
    #[auto_inc]
    pub id: u64,
    pub scheduled_at: ScheduleAt,
    #[index(btree)]
    pub world: u64,
}

/// The gate on making worlds (#1773): the key a server must show to be let in, and who set it. Private, one row.
#[table(accessor = gate)]
pub struct Gate {
    #[primary_key]
    pub id: u32,
    pub key: String,
    pub keeper: Identity,
}

/// An identity let in by the key: it may make worlds.
#[table(accessor = admitted)]
pub struct Admitted {
    #[primary_key]
    pub who: Identity,
}
