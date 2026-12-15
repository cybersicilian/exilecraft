//! The numbers of the realms' diplomacy (docs/plans/realm-politics-deepening.md phases 4 to 6; #1916, #1917, #1918),
//! the twin of Java `calc/Diplomacy`. Constants here and not in `Tuning`, as the trade law's are.

/// Standing at which two bordering realms treat for open roads.
pub const TRADE_AT: i32 = 40;
/// Standing at which a realm takes a trade pact a player house asks of it.
pub const TRADE_ASKED_AT: i32 = 20;
/// Standing below which a trade pact is broken off.
pub const TRADE_BREAK: i32 = 10;
/// Seasons a trade pact runs before it must be made again.
pub const TRADE_TURNS: i32 = 40;
/// What a trade pact adds to standing.
pub const TRADE_STANDING: i64 = 10;

/// A realm this many times a neighbour's power may take it as a tributary.
pub const TRIBUTE_POWER: i64 = 3;
/// The chance each season, permille, that a realm so placed asks for tribute.
pub const TRIBUTE_ASK_PERMILLE: i32 = 50;
/// Standing at or above which the weaker realm pays rather than refuse.
pub const TRIBUTE_ACCEPT_AT: i32 = -20;
/// Standing below which a tributary stops paying.
pub const TRIBUTE_BREAK: i32 = -40;
/// The share of its seat's income a tributary renders each season, permille.
pub const TRIBUTE_RATE: i64 = 100;
/// Seasons a tribute runs before it must be sworn again.
pub const TRIBUTE_TURNS: i32 = 80;

/// What the goodwill of a gift adds to standing.
pub const GOODWILL_STANDING: i64 = 10;
/// Seasons a gift is remembered.
pub const GOODWILL_TURNS: i32 = 8;
/// A gift counts when it is worth at least this share of the receiving seat's seasonal income, permille.
pub const GIFT_NOTICED: i64 = 100;
/// The share of its seat's purse a realm sends as a gift, permille.
pub const GIFT_PURSE: i64 = 50;
/// The chance each season, permille, that a realm on cool terms with a neighbour sends one.
pub const GIFT_SEND_PERMILLE: i32 = 100;
/// Standing below which a realm thinks of mending things with a gift, and the floor under which it won't.
pub const GIFT_BELOW: i32 = 20;
pub const GIFT_ABOVE: i32 = -40;

/// Whether a tributary has grown past paying: more than two thirds of its protector's power.
pub fn outgrown(payer: i64, protector: i64) -> bool {
    payer * 3 > protector * 2
}

/// Whether a gift of `copper` is noticed by a seat with this seasonal income.
pub fn noticed(copper: i64, income: i64) -> bool {
    copper >= (income * GIFT_NOTICED / 1000).max(1)
}
