//! What each archetype asks and how it can end. Every archetype gives a setup and a complication; its shape gives the
//! reversal; its endings each use a different verb and between them at least two approaches. Some roads open only for
//! some tenors (#1729). Endings' deeds are what the next world turn reads (#1662).

use super::build::{Build, deed, deed2, key_name, pay};
use super::director::Config;
use super::model::DeedKind::*;
use super::model::Role::*;
use super::model::Tenor::*;
use super::model::*;
use super::refs::Ref;
use super::tellings;
use super::world::StoryWorld;

pub(super) fn build(l: &Lead, shape: ArcShape, tenor: Tenor, w: &StoryWorld, cfg: &Config) -> Questline {
    let mut p = Build::new(l, tenor, w);
    match l.archetype {
        Archetype::Recovery => recovery(&mut p),
        Archetype::Vengeance => vengeance(&mut p),
        Archetype::Board => board(&mut p),
        Archetype::Investigation => investigation(&mut p),
        Archetype::Succession => succession(&mut p),
        Archetype::Unrest => unrest(&mut p),
        Archetype::WarLine => war_line(&mut p),
        Archetype::Inheritance => inheritance(&mut p),
        Archetype::FigureArc => figure(&mut p, shape),
        Archetype::Bargain => bargain(&mut p),
        Archetype::Bounty => bounty(&mut p),
        Archetype::OrderLine => panic!("order lines wrap a crisis (Orders)"),
    }
    reversal(&mut p, shape);
    if l.has(Site) {
        place(&mut p);
    }
    let sh = key_name(shape);
    let mut u = vec![Undertaking::of(Beat::Setup, format!("{}.setup", p.base), std::mem::take(&mut p.setup), vec![])];
    if !p.complication.is_empty() {
        let c = std::mem::take(&mut p.complication);
        u.push(Undertaking::of(Beat::Complication, format!("{}.complication", p.base), c, vec![]));
    }
    if !p.reversal.is_empty() {
        let r = std::mem::take(&mut p.reversal);
        u.push(Undertaking::of(Beat::Reversal, format!("story.shape.{sh}.reversal"), r, vec![]));
    }
    Questline {
        id: format!("{}:{}", key_name(l.archetype), l.subject),
        archetype: l.archetype,
        wraps: None,
        shape,
        hook: l.hook,
        band: band(&l.cast, w, cfg),
        cast: l.cast.clone(),
        undertakings: u,
        endings: std::mem::take(&mut p.endings),
        telling: Telling::of(tenor, tellings::moods(l, tenor)[0]),
        key: format!("{}.{sh}", p.base),
    }
}

/// The acts of the rings the cast's places lie in.
pub(super) fn band(cast: &[Cast], w: &StoryWorld, cfg: &Config) -> ActBand {
    let (mut lo, mut hi) = (i32::MAX, i32::MIN);
    for c in cast {
        let Some(land) = w.land_of(&c.reference).and_then(|l| w.land(l)) else { continue };
        let b = cfg.band(land.ring);
        lo = lo.min(b.low);
        hi = hi.max(b.high);
    }
    if lo > hi { cfg.band(0) } else { ActBand { low: lo, high: hi } }
}

/// The turn the shape gives the story, from whoever the cast holds; none if the cast gives it no one.
fn reversal(p: &mut Build, shape: ArcShape) {
    let mut r = vec![];
    match shape {
        ArcShape::Restoration => {
            first(p, &mut r, Verb::Talk, &[Holder, Rival, Target, Liege]);
        }
        ArcShape::Betrayal => {
            if !first(p, &mut r, Verb::Talk, &[Witness, Liege]) {
                first(p, &mut r, Verb::Read, &[Site, Place]);
            }
        }
        ArcShape::Vengeance | ArcShape::ExileAndReturn => {
            first(p, &mut r, Verb::Reach, &[Site, Place]);
        }
        ArcShape::Redemption => {
            first(p, &mut r, Verb::Talk, &[Target, Figure]);
        }
        ArcShape::Succession => {
            first(p, &mut r, Verb::Talk, &[Liege, Holder]);
        }
        ArcShape::Inheritance | ArcShape::Curse => {
            first(p, &mut r, Verb::Read, &[Site, Place]);
        }
        ArcShape::Investigation => {
            if !first(p, &mut r, Verb::Find, &[Witness]) {
                first(p, &mut r, Verb::Read, &[Site, Place]);
            }
        }
    }
    if r.first().is_some_and(|o| p.setup.contains(o) || p.complication.contains(o)) {
        r.clear();
    }
    p.reversal.extend(r);
}

/// A lead pinned to a place goes there: where the arc or the reversal already does, else in the complication.
fn place(p: &mut Build) {
    let site = p.r(Site);
    let steps = p.setup.iter().chain(&p.complication).chain(&p.reversal);
    let goes = steps.chain(p.endings.iter().flat_map(|e| &e.objectives)).any(|o| o.target == site);
    if !goes {
        let o = p.reach(Site);
        p.complication.push(o);
    }
}

fn first(p: &Build, into: &mut Vec<Objective>, v: Verb, roles: &[Role]) -> bool {
    for role in roles {
        if !p.has(*role) {
            continue;
        }
        let x = p.r(*role);
        into.push(Objective::of(v, x, p.at(&x)));
        return true;
    }
    false
}

fn recovery(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    if p.has(Site) {
        let o = p.read(Site);
        p.complication.push(o);
    }
    let prize = p.r(Prize);
    if p.has(Rival) {
        let o = p.find(Rival);
        p.complication.push(o);
        taken(p, prize);
        return;
    }
    if !p.has(Site) || p.at(&p.r(Site)) != p.at(&p.r(Place)) {
        let o = p.reach(Place);
        p.complication.push(o);
    }
    let o = p.recover(Prize);
    p.complication.push(o);
    let (objs, deeds) = (vec![p.deliver_what(Patron, Carry::Heirloom, Prize)], vec![deed2(ArtifactReturned, prize, p.house(Patron))]);
    let rewards = pay(p.coin(Home), vec![p.gain(Patron), p.title(Rank::Champion, Patron)]);
    p.end("return", objs, deeds, rewards);
    if p.asks(&[Greed, Debt, Faith, Duty]) {
        let rewards = pay(None, vec![p.heirloom(Prize), p.loss(Patron)]);
        p.end("keep", vec![p.recover(Prize)], vec![deed(ArtifactKept, prize)], rewards);
    }
    if p.asks(&[Belonging, Grief, Faith, Duty]) {
        let rest = resting_place(p);
        let objs = vec![p.recover(Prize), Objective::of(Verb::Reach, rest, p.at(&rest))];
        p.end("lay", objs, vec![deed2(ArtifactLaid, prize, rest)], vec![p.gain(Patron)]);
    }
    if p.asks(&[Debt, Duty]) && p.has(Home) {
        let deeds = vec![deed2(ArtifactRansomed, prize, p.house(Patron))];
        p.end("price", vec![p.talk(Patron)], deeds, pay(p.coin(Home), vec![]));
    }
}

/// An heirloom in a rival's hands: stolen back, bought back, fought for, or let go as a gift of peace.
fn taken(p: &mut Build, prize: Ref) {
    if p.asks(&[Greed, Belonging, Revenge, Mercy]) {
        let objs = vec![p.reach(Place), p.take(Prize)];
        let deeds = vec![deed2(ArtifactReturned, prize, p.house(Patron))];
        let rewards = vec![p.gain(Patron), p.title(Rank::Champion, Patron), p.loss(Rival)];
        p.end("steal", objs, deeds, rewards);
    }
    if p.asks(&[Greed, Belonging, Duty]) {
        let objs = vec![p.talk(Rival), p.deliver(Rival, Carry::EnvoyOffer)];
        let deeds = vec![deed2(ArtifactRansomed, prize, p.house(Patron))];
        p.end("ransom", objs, deeds, vec![p.gain(Patron), p.gain(Rival)]);
    }
    if p.asks(&[Revenge, Duty]) {
        let deeds = vec![deed(FigureSlain, p.r(Rival)), deed2(ArtifactReturned, prize, p.house(Patron))];
        let rewards = vec![p.gain(Patron), p.title(Rank::Champion, Patron), p.loss(Rival)];
        p.end("duel", vec![p.slay(Rival)], deeds, rewards);
    }
    if p.asks(&[Mercy, Belonging]) {
        let objs = vec![p.talk(Patron), p.talk(Rival)];
        let deeds = vec![deed2(PactOffered, p.house(Patron), p.house(Rival))];
        let rewards = vec![p.gain(Patron), p.gain(Rival), p.title(Rank::Envoy, Patron)];
        p.end("gift", objs, deeds, rewards);
    }
}

/// Where an heirloom is laid to rest: its tomb if it lies elsewhere, else the patron's own land, else where it lay.
fn resting_place(p: &Build) -> Ref {
    if p.has(Site) && p.at(&p.r(Site)) != p.at(&p.r(Place)) {
        return p.r(Site);
    }
    let Ref::HouseRef { id } = p.house(Patron) else { unreachable!("a house") };
    p.w.at_house(id).unwrap_or_else(|| p.r(Place))
}

fn vengeance(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    let o = p.find(Target);
    p.complication.push(o);
    let target = p.r(Target);
    let settled = deed2(GrudgeSettled, p.house(Patron), p.house(Target));
    let rewards = vec![p.gain(Patron), p.title(Rank::Champion, Patron), p.loss(Target)];
    p.end("blood", vec![p.slay(Target)], vec![deed(FigureSlain, target), settled.clone()], rewards);
    if !p.asks(&[Revenge]) || !p.has(Place) {
        let objs = vec![p.talk(Target), p.deliver(Patron, Carry::Weregild)];
        let deeds = vec![deed2(WeregildPaid, p.house(Target), p.house(Patron)), settled.clone()];
        p.end("weregild", objs, deeds, vec![p.gain(Patron), p.gain(Target)]);
    }
    if p.asks(&[Revenge, Duty]) && p.has(Place) {
        let deeds = vec![deed2(BetrayerExposed, p.house(Target), p.house(Patron))];
        p.end("shame", vec![p.take_proof(Place)], deeds, vec![p.gain(Patron), p.loss(Target)]);
    }
    if p.asks(&[Mercy, Grief]) {
        let objs = vec![p.talk(Target), p.talk(Patron)];
        let rewards = vec![p.gain(Patron), p.gain(Target), p.title(Rank::Envoy, Patron)];
        p.end("forgive", objs, vec![settled], rewards);
    }
}

/// Relief by caravan, or the town's tithe remitted by its liege, else by the lord who asked.
fn board(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    let o = p.reach(if p.has(Site) { Site } else { Place });
    p.complication.push(o);
    let town = p.r(Town);
    if !p.asks(&[Duty]) {
        let rewards = pay(p.coin(Home), vec![p.gain(Patron), p.title(Rank::Reeve, Town)]);
        p.end("relief", vec![p.escort(Town, Carry::Relief)], vec![deed(TownRelieved, town)], rewards);
    }
    if !p.asks(&[Belonging]) {
        let lord = if p.has(Liege) { Liege } else { Patron };
        let deeds = vec![deed2(TitheRemitted, town, p.house(lord))];
        let rewards = vec![p.gain(Patron), p.title(Rank::Reeve, Town)];
        p.end("remit", vec![p.deliver(lord, Carry::Petition)], deeds, rewards);
    }
    if p.asks(&[Duty, Debt, Faith]) {
        let rewards = vec![p.gain(Patron), p.title(Rank::Warden, Patron)];
        p.end("watch", vec![p.defend(Town)], vec![deed(TownRelieved, town)], rewards);
    }
    if p.asks(&[Belonging]) {
        let rewards = vec![p.gain(Patron), p.place(Place)];
        p.end("stay", vec![p.talk(Patron)], vec![deed(TownRelieved, town)], rewards);
    }
}

fn investigation(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    let o = p.talk(Witness);
    p.complication.push(o);
    let target = p.r(Target);
    let exposed = deed2(BetrayerExposed, p.house(Target), p.house(Patron));
    let objs = vec![p.read(Place), p.deliver(Patron, Carry::Proof)];
    p.end("expose", objs, vec![exposed.clone()], vec![p.gain(Patron), p.loss(Target)]);
    if !p.asks(&[Revenge, Grief]) {
        let deeds = vec![deed2(ProofBuried, p.house(Target), p.house(Patron))];
        p.end("bury", vec![p.take_proof(Place)], deeds, pay(p.coin_of(Target), vec![p.gain(Target)]));
    }
    if p.asks(&[Duty, Revenge, Grief]) {
        let rewards = vec![p.gain(Patron), p.title(Rank::Champion, Patron), p.loss(Target)];
        p.end("blood", vec![p.slay(Target)], vec![deed(FigureSlain, target)], rewards);
    }
    if p.asks(&[Truth, Greed, Grief]) {
        p.end("confess", vec![p.talk(Patron), p.talk(Target)], vec![exposed], vec![p.gain(Patron)]);
    }
}

fn succession(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    let (a, b) = (p.reach(Place), p.talk(Holder));
    p.complication.extend([a, b]);
    let goal = p.r(Goal);
    let claimant = p.house(Patron);
    if p.asks(&[Ambition, Belonging]) {
        let o = if p.has(Town) { p.escort_who(Town, Patron) } else { p.slay(Holder) };
        let rewards = vec![p.gain(Patron), p.title(Rank::Champion, Patron), p.loss(Holder)];
        p.end("press", vec![o], vec![deed2(ClaimPressed, claimant, goal)], rewards);
    }
    if p.has(Liege) && p.asks(&[Ambition, Duty, Belonging]) {
        let objs = vec![p.deliver(Liege, Carry::Petition)];
        p.end("petition", objs, vec![deed2(ClaimBacked, claimant, goal)], vec![p.gain(Patron), p.gain(Liege)]);
    } else if p.asks(&[Ambition, Duty, Belonging, Greed]) {
        let objs = vec![p.talk(Holder), p.deliver(Patron, Carry::EnvoyOffer)];
        let rewards = pay(p.coin_of(Holder), vec![p.gain(Holder)]);
        p.end("renounce", objs, vec![deed2(ClaimRenounced, claimant, goal)], rewards);
    }
    if p.asks(&[Ambition, Truth, Greed]) {
        p.end("proof", vec![p.take_proof(Place)], vec![deed2(ClaimProven, claimant, goal)], vec![p.gain(Patron)]);
    }
    if p.asks(&[Duty, Greed]) && p.has(Town) {
        let rewards = vec![p.gain(Holder), p.title(Rank::Warden, Holder), p.loss(Patron)];
        p.end("hold", vec![p.defend(Town)], vec![deed2(ClaimRenounced, claimant, goal)], rewards);
    }
    if p.asks(&[Duty, Truth]) {
        let objs = vec![p.talk(Patron), p.read(Place)];
        let rewards = vec![p.gain(Patron), p.title(Rank::Envoy, Patron)];
        p.end("witness", objs, vec![deed2(ClaimProven, claimant, goal)], rewards);
    }
    if p.asks(&[Belonging, Truth]) {
        let objs = vec![p.talk(Patron), p.talk(Holder)];
        p.end("heir", objs, vec![deed2(ClaimBacked, claimant, goal)], vec![p.gain(Patron), p.gain(Holder)]);
    }
}

fn unrest(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    let o = p.reach(Place);
    p.complication.push(o);
    let carried = deed2(PetitionCarried, p.house(Patron), p.house(Target));
    let reeve = if p.has(Home) { Some(p.title(Rank::Reeve, Home)) } else { None };
    if p.asks(&[Duty, Mercy, Ambition]) {
        let objs = vec![p.deliver(Target, Carry::Petition)];
        p.end("petition", objs, vec![carried.clone()], pay(reeve.clone(), vec![p.gain(Patron)]));
    }
    if !p.asks(&[Ambition]) {
        let deeds = vec![deed2(UnrestPutDown, p.house(Patron), p.house(Target))];
        let rewards = vec![p.gain(Target), p.title(Rank::Warden, Target), p.loss(Patron)];
        p.end("loyal", vec![p.defend(Town)], deeds, rewards);
    }
    if p.asks(&[Mercy, Belonging]) {
        let objs = vec![p.talk(Patron), p.talk(Target)];
        p.end("counsel", objs, vec![carried], pay(reeve, vec![p.gain(Patron), p.gain(Target)]));
    }
    if p.asks(&[Ambition, Greed]) {
        let deeds = vec![deed2(BetrayerExposed, p.house(Target), p.house(Patron))];
        p.end("expose", vec![p.take_proof(Place)], deeds, vec![p.gain(Patron), p.loss(Target)]);
    }
}

fn war_line(p: &mut Build) {
    let (a, b) = (p.reach(Place), p.talk(Defender));
    p.setup.extend([a, b]);
    let o = p.talk(Attacker);
    p.complication.push(o);
    let war = p.r(War);
    let rewards = vec![p.gain(Defender), p.title(Rank::Champion, Defender), p.loss(Attacker)];
    p.end("hold", vec![p.defend(Town)], vec![deed2(SideTaken, war, p.house(Defender))], rewards);
    if p.asks(&[Duty, Ambition, Faith]) {
        let rewards = vec![p.gain(Attacker), p.title(Rank::Champion, Attacker), p.loss(Defender)];
        let deeds = vec![deed2(SideTaken, war, p.house(Attacker))];
        p.end("march", vec![p.escort(Town, Carry::Levy)], deeds, rewards);
    }
    if !p.asks(&[Ambition]) {
        let rewards = vec![p.gain(Defender), p.gain(Attacker), p.title(Rank::Envoy, Defender)];
        p.end("peace", vec![p.deliver(Attacker, Carry::EnvoyOffer)], vec![deed(PeaceCarried, war)], rewards);
    }
    if p.asks(&[Ambition]) {
        let deeds = vec![deed2(SideTaken, war, p.house(Defender))];
        p.end("spy", vec![p.take_proof(Place)], deeds, vec![p.gain(Defender), p.loss(Attacker)]);
    }
    if p.asks(&[Mercy]) {
        let objs = vec![p.talk(Attacker), p.talk(Defender)];
        p.end("truce", objs, vec![deed(PeaceCarried, war)], vec![p.gain(Defender), p.gain(Attacker)]);
    }
}

fn inheritance(p: &mut Build) {
    p.setup.push(p.talk(Heir));
    let (a, b) = (p.reach(Place), p.read(Place));
    p.complication.extend([a, b]);
    let goal = p.r(Goal);
    let heir = p.house(Heir);
    if !p.asks(&[Grief]) {
        let objs = vec![p.deliver(if p.has(Liege) { Liege } else { Holder }, Carry::Petition)];
        p.end("petition", objs, vec![deed2(ClaimBacked, heir, goal)], vec![p.gain(Heir), p.place(Place)]);
    }
    if p.asks(&[Ambition, Belonging]) || p.asks(&[Greed]) && !p.has(Prize) {
        let o = if p.has(Town) { p.escort_who(Town, Heir) } else { p.slay(Holder) };
        let rewards = vec![p.gain(Heir), p.title(Rank::Champion, Heir), p.loss(Holder)];
        p.end("seat", vec![o], vec![deed2(ClaimPressed, heir, goal)], rewards);
    }
    if p.asks(&[Belonging, Grief]) {
        let objs = vec![p.talk(Heir), p.talk(Holder)];
        let deeds = vec![deed2(PactOffered, heir, p.house(Holder))];
        p.end("share", objs, deeds, vec![p.gain(Heir), p.gain(Holder)]);
    }
    if p.asks(&[Grief, Debt]) {
        let objs = vec![p.talk(Heir), p.read(Place)];
        p.end("rest", objs, vec![deed2(ClaimRenounced, heir, goal)], vec![p.gain(Heir), p.gain(Holder)]);
    }
    if p.has(Prize) && p.asks(&[Ambition, Greed]) {
        let deeds = vec![deed2(ArtifactReturned, p.r(Prize), heir)];
        p.end("heirloom", vec![p.take(Prize)], deeds, vec![p.gain(Heir)]);
    }
}

/// A wrong the figure did ends in atonement or judgement; a wrong they suffered in a pact or a duel; a founder's want
/// to be accepted in a match, in holding their seat, in settlers brought to it, or the old house's heirloom.
fn figure(p: &mut Build, shape: ArcShape) {
    p.setup.push(p.talk(Figure));
    let o = p.reach(Place);
    p.complication.push(o);
    let mine = p.house(Figure);
    let theirs = p.house(Target);
    if shape == ArcShape::Redemption {
        let objs = vec![p.talk(Target), p.deliver(Target, Carry::Weregild)];
        let deeds = vec![deed2(FigureAtoned, p.r(Figure), theirs), deed2(GrudgeSettled, theirs, mine)];
        p.end("atone", objs, deeds, vec![p.gain(Figure), p.gain(Target)]);
        let rewards = vec![p.gain(Target), p.title(Rank::Champion, Target), p.loss(Figure)];
        p.end("judge", vec![p.slay(Figure)], vec![deed(FigureSlain, p.r(Figure))], rewards);
        if !p.asks(&[Debt]) {
            let objs = vec![p.talk(Figure), p.talk(Target)];
            p.end("confess", objs, vec![deed2(FigureAtoned, p.r(Figure), theirs)], vec![p.gain(Target)]);
        }
        return;
    }
    if p.lead.hook.kind == HookKind::HouseRaised {
        let rewards = vec![p.gain(Figure), p.gain(Target), p.title(Rank::Envoy, Figure)];
        p.end("match", vec![p.deliver(Target, Carry::EnvoyOffer)], vec![deed2(PactOffered, mine, theirs)], rewards);
        if !p.asks(&[Belonging, Faith]) {
            let rewards = vec![p.gain(Figure), p.title(Rank::Warden, Figure)];
            p.end("hold", vec![p.defend(Town)], vec![deed2(ClaimBacked, mine, p.r(Goal))], rewards);
        }
        if p.asks(&[Belonging, Faith, Duty]) {
            let rewards = vec![p.gain(Figure), p.title(Rank::Reeve, Town)];
            p.end("settle", vec![p.escort(Town, Carry::Relief)], vec![deed(TownRelieved, p.r(Town))], rewards);
        }
        if p.has(Prize) {
            let rewards = vec![p.gain(Figure), p.title(Rank::Champion, Figure)];
            p.end("relic", vec![p.recover(Prize)], vec![deed2(ArtifactReturned, p.r(Prize), mine)], rewards);
        }
        return;
    }
    if !p.asks(&[Truth]) {
        let rewards = vec![p.gain(Figure), p.gain(Target), p.title(Rank::Envoy, Figure)];
        p.end("peace", vec![p.deliver(Target, Carry::EnvoyOffer)], vec![deed2(PactOffered, mine, theirs)], rewards);
    }
    if !p.asks(&[Revenge]) {
        let objs = vec![p.talk(Figure), p.talk(Target)];
        p.end("reckon", objs, vec![deed2(FigureAtoned, p.r(Target), mine)], vec![p.gain(Figure)]);
    }
    let rewards = vec![p.gain(Figure), p.title(Rank::Champion, Figure), p.loss(Target)];
    p.end("duel", vec![p.slay(Target)], vec![deed(FigureSlain, p.r(Target))], rewards);
}

/// A beast that still raids, for the house it last wronged.
fn bounty(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    let o = p.reach(Site);
    p.complication.push(o);
    let town = p.r(Town);
    let rewards = pay(p.coin(Home), vec![p.gain(Patron), p.title(Rank::Champion, Patron)]);
    p.end("slay", vec![p.slay(Beast)], vec![deed2(BeastSlain, p.r(Beast), p.house(Patron))], rewards);
    if p.asks(&[Mercy, Belonging, Grief]) {
        let rewards = vec![p.gain(Patron), p.title(Rank::Reeve, Town)];
        p.end("relief", vec![p.escort(Town, Carry::Relief)], vec![deed(TownRelieved, town)], rewards);
    }
    if p.asks(&[Duty, Belonging]) {
        let rewards = vec![p.gain(Patron), p.title(Rank::Warden, Patron)];
        p.end("watch", vec![p.defend(Town)], vec![deed(TownRelieved, town)], rewards);
    }
    let lord = if p.has(Liege) { Liege } else { Patron };
    let deeds = vec![deed2(TitheRemitted, town, p.house(lord))];
    p.end("remit", vec![p.deliver(lord, Carry::Petition)], deeds, vec![p.gain(Patron)]);
}

/// The offerer's relic, or a plot in its land and coin from its seat when it holds none.
fn gift(p: &Build) -> Vec<Reward> {
    if p.has(Prize) {
        return vec![p.heirloom(Prize)];
    }
    let mut g = vec![];
    g.extend(p.at(&p.r(Patron)).map(|land| Reward::Place { land }));
    g.extend(p.coin(Home));
    g
}

fn bargain(p: &mut Build) {
    p.setup.push(p.talk(Patron));
    let o = p.reach(Place);
    p.complication.push(o);
    let offerer = p.house(Patron);
    let mut price = gift(p);
    price.extend([p.gain(Patron), p.loss(Target)]);
    if p.asks(&[Greed, Revenge, Faith]) {
        let deeds = vec![deed(FigureSlain, p.r(Target)), deed2(BargainKept, offerer, p.house(Target))];
        p.end("price", vec![p.slay(Target)], deeds, price);
    }
    let mut theft = gift(p);
    theft.push(p.loss(Target));
    if p.asks(&[Greed, Debt, Truth]) {
        p.end("theft", vec![p.take_proof(Place)], vec![deed2(BargainKept, offerer, p.house(Target))], theft);
    }
    let refused = deed2(BargainRefused, offerer, p.house(Target));
    if !p.asks(&[Faith]) {
        let rewards = vec![p.gain(Target), p.loss(Patron)];
        p.end("warn", vec![p.deliver(Target, Carry::Warning)], vec![refused.clone()], rewards);
    }
    if p.asks(&[Truth, Faith]) {
        p.end("refuse", vec![p.talk(Patron)], vec![refused], vec![p.loss(Patron)]);
    }
}
