//! Plots, right after the season's deaths and before succession, so a murdered lord's titles pass the same season and
//! the lord lies in the house's tomb. A ruler whose traits lean to it (the crafty, the cruel, the ambitious; never
//! readily the just) and who has a motive the ledger holds hatches a plot: murder for a hot grudge (the cruel or crafty)
//! or for a claim on another's title (the ambitious), theft of an heirloom their house's forebear made (the crafty or
//! greedy). Each season a plot may be found; ripe, it strikes and succeeds on a roll, else the plotter is caught. Found,
//! the wronged house swears a grudge. A plot that struck unseen stays a secret while its plotter lives, and may still
//! come out. A plot on a player's house signs first, at least a season before it may strike, and its strike is the play
//! side's to stage.

use super::{Ctx, vitals};
use crate::realm::event::{Cause, Death, Event, Loss};
use crate::realm::ids::{ArtifactId, HouseId, LandId, PersonId, PlotId};
use crate::realm::index::Index;
use crate::realm::model::{Exposure, GrudgeTag, Method, Motive, PactKind, Person, Plot, PlotKind};
use crate::realm::people::TraitTag;
use std::cmp::Reverse;
use std::collections::BTreeSet;

/// Chance a season, per point of lean, that a ruler with a motive hatches a plot, permille.
const HATCH_PERMILLE: i32 = 5;
/// Chance a season that a plot in the making comes to light, permille.
const FIND_PERMILLE: i32 = 40;
/// Chance a season that a secret (a plot that struck unseen) comes to light, permille.
const SECRET_PERMILLE: i32 = 12;
/// Chance a ripe plot on a figure succeeds, permille; failing, the plotter is caught.
const STRIKE_PERMILLE: i32 = 700;
/// A grudge must run this hot to be worth a murder.
pub(super) const GRUDGE_HEAT: i32 = 30;
/// Seasons from hatching to ripeness: the least, and the spread above it.
pub(super) const RIPE_MIN: i32 = 4;
pub(super) const RIPE_SPREAD: usize = 8;
/// Lands per plot in the making at once.
const LANDS_PER_PLOT: usize = 8;

/// What a plot is aimed at: one plot per victim (or per player's house) and per prize at a time.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
enum Mark {
    Prize(ArtifactId),
    Victim(PersonId),
    House(HouseId),
}

/// A motive acted on.
struct Design {
    kind: PlotKind,
    motive: Motive,
    against: HouseId,
    victim: Option<PersonId>,
    prize: Option<ArtifactId>,
    cause: Cause,
}

fn mark(against: HouseId, victim: Option<PersonId>, prize: Option<ArtifactId>) -> Mark {
    match (prize, victim) {
        (Some(a), _) => Mark::Prize(a),
        (None, Some(v)) => Mark::Victim(v),
        (None, None) => Mark::House(against),
    }
}

/// Who is plotting, and at what.
#[derive(Default)]
struct Afoot {
    plotters: BTreeSet<PersonId>,
    marks: BTreeSet<Mark>,
    count: usize,
}

impl Afoot {
    fn add(&mut self, p: &Plot) {
        self.plotters.insert(p.plotter);
        self.marks.insert(mark(p.against, p.victim, p.prize));
        self.count += 1;
    }
}

pub fn run(x: &mut Ctx) {
    let mut afoot = Afoot::default();
    for p in x.ix.s.plots.values() {
        if advance(x, p) && !p.struck() {
            afoot.add(p);
        }
    }
    hatch(x, afoot);
}

// Plots under way.

/// Moves one plot on a season; true when it is still under way afterwards.
fn advance(x: &mut Ctx, p: &Plot) -> bool {
    let ix = x.ix;
    let id = p.id.l();
    let at = home(ix, p.against);
    let plotter = ix.living(p.plotter).filter(|_| p.struck() || !gone(ix, p));
    let Some(plotter) = plotter else {
        let head = x.head(0, at, &[p.cause], &[p.plotter.l()]);
        x.emit(head, Event::PlotAbandoned { plot: p.id });
        return false;
    };
    if p.struck() {
        if x.chance(id, 2, SECRET_PERMILLE) {
            found(x, p, exposure(x, id));
        }
        return true;
    }
    if x.chance(id, 3, find(ix, p, plotter)) {
        found(x, p, exposure(x, id));
        return false;
    }
    if !ix.house(p.against).player {
        if x.turn >= p.ripe_turn {
            strike(x, p, plotter);
            return false;
        }
    } else if !p.signed() {
        if x.turn >= p.ripe_turn - 1 {
            sign(x, p);
        }
    } else if x.turn >= p.ripe_turn && p.sign_turn < x.turn {
        let head = x.head(0, at, &[p.cause], &[p.plotter.l(), p.against.l()]);
        x.emit(head, Event::PlotStruck { plot: p.id });
        return false;
    }
    true
}

/// Whether there is nothing left to strike at: the victim dead, the house ended, the heirloom moved on, the heir gone
/// from the house.
fn gone(ix: &Index, p: &Plot) -> bool {
    let against = ix.house(p.against);
    if !against.living() {
        return true;
    }
    match p.kind {
        PlotKind::Theft => {
            let holder = p.prize.and_then(|a| ix.s.artifacts.get(&a)).and_then(|a| a.holder);
            holder != Some(p.against)
        }
        PlotKind::Murder => !against.player && p.victim.and_then(|v| ix.living(v)).is_none(),
        PlotKind::Abduct => p.victim.and_then(|v| ix.living(v)).is_none_or(|v| v.house != p.against),
    }
}

fn find(ix: &Index, p: &Plot, plotter: &Person) -> i32 {
    let sly = if plotter.has(TraitTag::Crafty) { 25 } else { 0 };
    let watched = ix.ruler(p.against).is_some_and(|r| r.has(TraitTag::Crafty) || r.has(TraitTag::Just));
    FIND_PERMILLE - sly + if watched { 25 } else { 0 }
}

fn exposure(x: &Ctx, id: i64) -> Exposure {
    let ways = [Exposure::Rumour, Exposure::LetterTaken, Exposure::Confession];
    ways[x.pick(id, 4, ways.len())]
}

/// A plot comes to light: told, and the wronged house swears a grudge against the plotter's: kin slain for a murder
/// done, betrayal (hotter, naming the heir) for an abduction done, betrayal otherwise.
pub fn found(x: &mut Ctx, p: &Plot, how: Exposure) {
    let at = home(x.ix, p.against);
    let head = x.head(40, at, &[p.cause], &[p.plotter.l(), p.against.l()]);
    let cause = x.emit(head, Event::PlotFound { plot: p.id, how });
    if !x.ix.house(p.against).living() || p.against == p.house {
        return;
    }
    let (tag, heat, wronged) = match (p.kind, p.struck()) {
        (PlotKind::Murder, true) => (GrudgeTag::KinSlain, 80, p.victim),
        (PlotKind::Abduct, true) => (GrudgeTag::Betrayed, 80, p.victim),
        _ => (GrudgeTag::Betrayed, 60, None),
    };
    x.grudge(p.against, p.house, tag, heat, wronged, cause, at);
}

/// The sign before a strike on a player's house: a friend's letter where a friendly house stands near.
fn sign(x: &mut Ctx, p: &Plot) {
    let mut allies = x.ix.s.pacts.values().filter(|a| a.kind == PactKind::Alliance);
    let friend = allies.any(|a| a.other(p.against).is_some_and(|o| o != p.house));
    let head = x.head(0, home(x.ix, p.against), &[p.cause], &[p.against.l()]);
    x.emit(head, Event::PlotSigned { plot: p.id, sign: p.method.sign(friend) });
}

/// A ripe plot on a figure: done (a murder, a theft, an heir taken into the plotter's house) or the plotter caught.
fn strike(x: &mut Ctx, p: &Plot, plotter: &Person) {
    let ix = x.ix;
    let sly = |p: &Person| if p.has(TraitTag::Crafty) { 100 } else { 0 };
    let odds = STRIKE_PERMILLE + sly(plotter) - ix.ruler(p.against).map_or(0, sly);
    if !x.chance(p.id.l(), 5, odds) {
        found(x, p, Exposure::Caught);
        return;
    }
    let at = home(ix, p.against);
    let head = x.head(0, at, &[p.cause], &[p.plotter.l(), p.against.l()]);
    let cause = x.emit(head, Event::PlotStruck { plot: p.id });
    let victim = p.victim.and_then(|v| ix.person(v));
    if let (PlotKind::Abduct, Some(v)) = (p.kind, victim) {
        let head = x.head(30, at, &[cause], &[v.id.l(), p.against.l(), p.house.l()]);
        x.emit(head, Event::HouseJoined { person: v.id, from: p.against, to: p.house });
    } else if let Some(v) = victim {
        let loud = if ix.titled(v.id) { 40 } else { 20 };
        let head = x.head(loud, home(ix, v.house), &[cause], &[v.id.l(), v.house.l()]);
        let head = vitals::laid_to_rest(x, v, head);
        x.emit(head, Event::PersonDied { person: v.id, death: Death::Murder });
    } else if let Some(artifact) = p.prize {
        let head = x.head(30, at, &[cause], &[artifact.l(), p.against.l()]);
        x.emit(head, Event::ArtifactMoved { artifact, to: Some(p.house), lost_at: None, how: Loss::Stolen });
    }
}

// New plots.

fn hatch(x: &mut Ctx, mut afoot: Afoot) {
    let ix = x.ix;
    let cap = (ix.w.lands.len() / LANDS_PER_PLOT).max(2);
    for h in ix.s.houses.values() {
        if afoot.count >= cap {
            return;
        }
        let ruler = ix.ruler(h.id).filter(|_| h.living() && !h.player);
        let ready = |p: &&Person| p.alive() && ix.adult(p) && !afoot.plotters.contains(&p.id) && lean(p) > 0;
        let Some(p) = ruler.filter(ready) else { continue };
        let Some(g) = design(ix, p, h.id, &afoot.marks) else { continue };
        if !x.chance(p.id.l(), 1, HATCH_PERMILLE * lean(p)) {
            continue;
        }
        let warned = i32::from(ix.house(g.against).player);
        let method = match () {
            _ if g.kind == PlotKind::Theft => Method::Hand,
            _ if p.has(TraitTag::Crafty) => Method::Poison,
            _ if p.has(TraitTag::Cruel) => Method::Knife,
            _ => Method::Blades,
        };
        let plot = Plot {
            id: PlotId::new(x.new_id()),
            kind: g.kind,
            method,
            motive: g.motive,
            plotter: p.id,
            house: h.id,
            against: g.against,
            victim: g.victim,
            prize: g.prize,
            start_turn: x.turn,
            ripe_turn: x.turn + RIPE_MIN + x.pick(p.id.l(), 6, RIPE_SPREAD) as i32 + warned,
            sign: None,
            sign_turn: 0,
            struck_turn: 0,
            cause: g.cause,
        };
        afoot.add(&plot);
        let head = x.head(0, home(ix, g.against), &[g.cause], &[p.id.l(), g.against.l()]);
        x.emit(head, Event::PlotHatched { plot });
    }
}

/// How far a ruler's traits lean to plotting: the crafty and cruel most, the ambitious and greedy less.
fn lean(p: &Person) -> i32 {
    let each = |t| match t {
        TraitTag::Crafty | TraitTag::Cruel => 3,
        TraitTag::Ambitious => 2,
        TraitTag::Greedy => 1,
        TraitTag::Just => -3,
        TraitTag::Pious => -1,
        _ => 0,
    };
    p.traits.iter().copied().map(each).sum()
}

/// The plotter's motive, the strongest first: a hot grudge, a claim on another's title, a forebear's heirloom.
fn design(ix: &Index, p: &Person, mine: HouseId, marks: &BTreeSet<Mark>) -> Option<Design> {
    let (cruel, crafty) = (p.has(TraitTag::Cruel), p.has(TraitTag::Crafty));
    // A claim alone makes a usurper; murder for it takes a ruthless streak besides.
    let grudge = || grudge(ix, mine, marks).filter(|_| cruel || crafty);
    let claim = || claim(ix, mine, marks).filter(|_| p.has(TraitTag::Ambitious) && (cruel || crafty));
    let heirloom = || heirloom(ix, mine, marks).filter(|_| crafty || p.has(TraitTag::Greedy));
    grudge().or_else(claim).or_else(heirloom)
}

/// The house's hottest grudge.
fn grudge(ix: &Index, mine: HouseId, marks: &BTreeSet<Mark>) -> Option<Design> {
    let hot = ix.s.grudges.values().filter(|g| g.holder == mine && g.against != mine && g.heat >= GRUDGE_HEAT);
    let g = hot.filter(|g| ix.house(g.against).living()).max_by_key(|g| (g.heat, Reverse(g.id)))?;
    let victim = ix.ruler(g.against).filter(|r| r.alive()).map(|r| r.id);
    let aimed = victim.is_some() || ix.house(g.against).player;
    if !aimed || marks.contains(&mark(g.against, victim, None)) {
        return None;
    }
    let (kind, motive) = (PlotKind::Murder, Motive::Grudge);
    Some(Design { kind, motive, against: g.against, victim, prize: None, cause: g.cause })
}

/// The holder of a title the house claims.
fn claim(ix: &Index, mine: HouseId, marks: &BTreeSet<Mark>) -> Option<Design> {
    ix.s.claims.values().filter(|c| c.house == mine).find_map(|c| {
        let holder = ix.holding(c.on).and_then(|on| ix.holder(on))?;
        let fair = holder.alive() && holder.house != mine && !ix.house(holder.house).player;
        if !fair || marks.contains(&Mark::Victim(holder.id)) {
            return None;
        }
        let (kind, motive, victim) = (PlotKind::Murder, Motive::Claim, Some(holder.id));
        Some(Design { kind, motive, against: holder.house, victim, prize: None, cause: c.cause })
    })
}

/// An heirloom a forebear made, in another house's hall.
fn heirloom(ix: &Index, mine: HouseId, marks: &BTreeSet<Mark>) -> Option<Design> {
    let house = |maker: PersonId| {
        let folded = || ix.s.lineages.get(&maker).map(|l| l.house);
        ix.person(maker).map(|p| p.house).or_else(folded)
    };
    ix.s.artifacts.values().filter(|a| house(a.maker) == Some(mine)).find_map(|a| {
        let against = a.holder.filter(|h| *h != mine && ix.house(*h).living())?;
        if marks.contains(&Mark::Prize(a.id)) {
            return None;
        }
        let cause = a.life.first().copied().unwrap_or(Cause::GENESIS);
        let (kind, motive) = (PlotKind::Theft, Motive::Heirloom);
        Some(Design { kind, motive, against, victim: None, prize: Some(a.id), cause })
    })
}

pub(super) fn home(ix: &Index, h: HouseId) -> LandId {
    ix.realm(h).map_or(LandId::NONE, |r| ix.seat(r))
}
