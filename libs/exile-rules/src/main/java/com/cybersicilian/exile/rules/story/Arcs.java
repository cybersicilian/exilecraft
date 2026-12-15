package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reward.Title.Rank;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

import static com.cybersicilian.exile.rules.story.Deed.Kind.*;
import static com.cybersicilian.exile.rules.story.Plot.deed;
import static com.cybersicilian.exile.rules.story.Plot.pay;
import static com.cybersicilian.exile.rules.story.Role.*;
import static com.cybersicilian.exile.rules.story.Tenor.*;

/**
 * What each archetype asks and how it can end. Every archetype gives a setup and a complication; its shape gives the
 * reversal; its endings each use a different verb and between them at least two approaches (by arms, by word,
 * unseen). Some roads open only for some tenors (#1729), so two questlines of one kind play differently. Endings' deeds are what the next world turn reads (#1662).
 */
final class Arcs {
    private Arcs() {
    }

    /** In the first tenor the lead's facts allow. */
    static Questline build(Lead l, ArcShape shape, StoryWorld w, Director.Config cfg) {
        return build(l, shape, Tellings.tenors(l, shape, w).get(0), w, cfg);
    }

    static Questline build(Lead l, ArcShape shape, Tenor tenor, StoryWorld w, Director.Config cfg) {
        // An archetype the pack tells from a Skald script (play turns Recovery on; docs/quest-script.md P7). A
        // script that cannot build this lead's questline never costs the lead its story: the Java below tells it.
        com.cybersicilian.exile.rules.skald.SkaldIr.Package script = SkaldArcs.scripted.get(l.archetype());
        if (script != null && SkaldArcs.questFor(script, l).isPresent()) {
            try {
                return SkaldArcs.build(script, l, shape, tenor, w, cfg);
            } catch (RuntimeException e) {
                SkaldArcs.onFault.accept(script.name() + " could not tell the lead on " + l.hook().kind() + " ("
                        + e + "); told by Arcs instead");
            }
        }
        Plot p = new Plot(l, tenor, w);
        switch (l.archetype()) {
            case RECOVERY -> recovery(p);
            case VENGEANCE -> vengeance(p);
            case BOARD -> board(p);
            case INVESTIGATION -> investigation(p);
            case SUCCESSION -> succession(p);
            case UNREST -> unrest(p);
            case WAR_LINE -> warLine(p);
            case INHERITANCE -> inheritance(p);
            case FIGURE_ARC -> figure(p, shape);
            case BARGAIN -> bargain(p);
            case BOUNTY -> bounty(p);
            case ORDER_LINE -> throw new IllegalArgumentException("order lines wrap a crisis (Orders)");
        }
        return finish(p, shape, cfg);
    }

    /**
     * What every arc ends with, once its setup, complication and endings are laid: the shape's reversal, the lead's
     * place, and the questline itself. Skald's archetypes ({@link SkaldArcs}) end the same way.
     */
    static Questline finish(Plot p, ArcShape shape, Director.Config cfg) {
        Lead l = p.lead;
        StoryWorld w = p.w;
        Tenor tenor = p.tenor;
        reversal(p, shape);
        if (l.has(SITE)) place(p);
        String sh = shape.name().toLowerCase(Locale.ROOT);
        List<Undertaking> u = new ArrayList<>();
        u.add(Undertaking.of(Beat.SETUP, p.base + ".setup", p.setup, List.of()));
        if (!p.complication.isEmpty()) {
            u.add(Undertaking.of(Beat.COMPLICATION, p.base + ".complication", p.complication, List.of()));
        }
        if (!p.reversal.isEmpty()) {
            u.add(Undertaking.of(Beat.REVERSAL, "story.shape." + sh + ".reversal", p.reversal, List.of()));
        }
        String id = l.archetype().name().toLowerCase(Locale.ROOT) + ":" + l.subject();
        return new Questline(id, l.archetype(), Optional.empty(), shape, l.hook(), band(l.cast(), w, cfg), l.cast(),
                u, p.endings, Telling.of(tenor, Tellings.moods(l, tenor).get(0)), p.base + "." + sh);
    }

    /** The acts of the rings the cast's places lie in. */
    static ActBand band(List<Cast> cast, StoryWorld w, Director.Config cfg) {
        int lo = Integer.MAX_VALUE;
        int hi = Integer.MIN_VALUE;
        for (Cast c : cast) {
            Optional<Integer> ring = w.landOf(c.ref()).flatMap(w::land).map(x -> x.ring());
            if (ring.isEmpty()) continue;
            ActBand b = cfg.band(ring.get());
            lo = Math.min(lo, b.low());
            hi = Math.max(hi, b.high());
        }
        return lo > hi ? cfg.band(0) : new ActBand(lo, hi);
    }

    /** The turn the shape gives the story, from whoever the cast holds; none if the cast gives it no one. */
    private static void reversal(Plot p, ArcShape shape) {
        List<Objective> r = p.reversal;
        switch (shape) {
            case RESTORATION -> first(p, r, Verb.TALK, HOLDER, RIVAL, TARGET, LIEGE);
            case BETRAYAL -> {
                if (!first(p, r, Verb.TALK, WITNESS, LIEGE)) first(p, r, Verb.READ, SITE, PLACE);
            }
            case VENGEANCE, EXILE_AND_RETURN -> first(p, r, Verb.REACH, SITE, PLACE);
            case REDEMPTION -> first(p, r, Verb.TALK, TARGET, FIGURE);
            case SUCCESSION -> first(p, r, Verb.TALK, LIEGE, HOLDER);
            case INHERITANCE, CURSE -> first(p, r, Verb.READ, SITE, PLACE);
            case INVESTIGATION -> {
                if (!first(p, r, Verb.FIND, WITNESS)) first(p, r, Verb.READ, SITE, PLACE);
            }
        }
        if (!r.isEmpty() && (p.setup.contains(r.get(0)) || p.complication.contains(r.get(0)))) r.clear();
    }

    /** A lead pinned to a place goes there: where the arc or the reversal already does, else in the complication. */
    private static void place(Plot p) {
        Ref site = p.r(SITE);
        boolean goes = Stream.of(p.setup, p.complication, p.reversal).flatMap(List::stream)
                .anyMatch(o -> o.target().equals(site))
                || p.endings.stream().flatMap(e -> e.objectives().stream()).anyMatch(o -> o.target().equals(site));
        if (!goes) p.complication.add(p.reach(SITE));
    }

    private static boolean first(Plot p, List<Objective> into, Verb v, Role... roles) {
        for (Role role : roles) {
            if (!p.has(role)) continue;
            Ref x = p.r(role);
            into.add(Objective.of(v, x, p.at(x)));
            return true;
        }
        return false;
    }

    private static void recovery(Plot p) {
        p.setup.add(p.talk(PATRON));
        if (p.has(SITE)) p.complication.add(p.read(SITE));
        Ref prize = p.r(PRIZE);
        if (p.has(RIVAL)) {
            p.complication.add(p.find(RIVAL));
            taken(p, prize);
            return;
        }
        if (!p.has(SITE) || !p.at(p.r(SITE)).equals(p.at(p.r(PLACE)))) p.complication.add(p.reach(PLACE));
        p.complication.add(p.recover(PRIZE));
        p.end("return", List.of(p.deliver(PATRON, Carry.HEIRLOOM, PRIZE)),
                List.of(deed(ARTIFACT_RETURNED, prize, p.house(PATRON))),
                pay(p.coin(HOME), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON)));
        if (p.asks(GREED, DEBT, FAITH, DUTY)) {
            p.end("keep", List.of(p.recover(PRIZE)), List.of(deed(ARTIFACT_KEPT, prize)),
                    pay(Optional.empty(), p.heirloom(PRIZE), p.loss(PATRON)));
        }
        if (p.asks(BELONGING, GRIEF, FAITH, DUTY)) {
            Ref rest = restingPlace(p);
            p.end("lay", List.of(p.recover(PRIZE), Objective.of(Verb.REACH, rest, p.at(rest))),
                    List.of(deed(ARTIFACT_LAID, prize, rest)), pay(Optional.empty(), p.gain(PATRON)));
        }
        if (p.asks(DEBT, DUTY) && p.has(HOME)) {
            p.end("price", List.of(p.talk(PATRON)), List.of(deed(ARTIFACT_RANSOMED, prize, p.house(PATRON))),
                    pay(p.coin(HOME)));
        }
    }

    /** An heirloom in a rival's hands: stolen back, bought back, fought for, or let go as a gift of peace. */
    private static void taken(Plot p, Ref prize) {
        if (p.asks(GREED, BELONGING, REVENGE, MERCY)) {
            p.end("steal", List.of(p.reach(PLACE), p.take(PRIZE)),
                    List.of(deed(ARTIFACT_RETURNED, prize, p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(RIVAL)));
        }
        if (p.asks(GREED, BELONGING, DUTY)) {
            p.end("ransom", List.of(p.talk(RIVAL), p.deliver(RIVAL, Carry.ENVOY_OFFER)),
                    List.of(deed(ARTIFACT_RANSOMED, prize, p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(RIVAL)));
        }
        if (p.asks(REVENGE, DUTY)) {
            p.end("duel", List.of(p.slay(RIVAL)),
                    List.of(deed(FIGURE_SLAIN, p.r(RIVAL)), deed(ARTIFACT_RETURNED, prize, p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(RIVAL)));
        }
        if (p.asks(MERCY, BELONGING)) {
            p.end("gift", List.of(p.talk(PATRON), p.talk(RIVAL)),
                    List.of(deed(PACT_OFFERED, p.house(PATRON), p.house(RIVAL))),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(RIVAL), p.title(Rank.ENVOY, PATRON)));
        }
    }

    /** Where an heirloom is laid to rest: its tomb if it lies elsewhere, else the patron's own land, else where it lay. */
    static Ref restingPlace(Plot p) {
        if (p.has(SITE) && !p.at(p.r(SITE)).equals(p.at(p.r(PLACE)))) return p.r(SITE);
        return p.w.at(p.house(PATRON).id()).map(l -> (Ref) l).orElse(p.r(PLACE));
    }

    private static void vengeance(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.find(TARGET));
        Ref target = p.r(TARGET);
        p.end("blood", List.of(p.slay(TARGET)),
                List.of(deed(FIGURE_SLAIN, target), deed(GRUDGE_SETTLED, p.house(PATRON), p.house(TARGET))),
                pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(TARGET)));
        if (!p.asks(REVENGE) || !p.has(PLACE)) {
            p.end("weregild", List.of(p.talk(TARGET), p.deliver(PATRON, Carry.WEREGILD)),
                    List.of(deed(WEREGILD_PAID, p.house(TARGET), p.house(PATRON)),
                            deed(GRUDGE_SETTLED, p.house(PATRON), p.house(TARGET))),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(TARGET)));
        }
        if (p.asks(REVENGE, DUTY) && p.has(PLACE)) {
            p.end("shame", List.of(p.takeProof(PLACE)),
                    List.of(deed(BETRAYER_EXPOSED, p.house(TARGET), p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON), p.loss(TARGET)));
        }
        if (p.asks(MERCY, GRIEF)) {
            p.end("forgive", List.of(p.talk(TARGET), p.talk(PATRON)),
                    List.of(deed(GRUDGE_SETTLED, p.house(PATRON), p.house(TARGET))),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(TARGET), p.title(Rank.ENVOY, PATRON)));
        }
    }

    /** Relief by caravan, or the town's tithe remitted by its liege, else by the lord who asked; a ruin's survivors
     * send the board to the ruin first. */
    private static void board(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(p.has(SITE) ? SITE : PLACE));
        Ref town = p.r(TOWN);
        if (!p.asks(DUTY)) {
            p.end("relief", List.of(p.escort(TOWN, Carry.RELIEF)), List.of(deed(TOWN_RELIEVED, town)),
                    pay(p.coin(HOME), p.gain(PATRON), p.title(Rank.REEVE, TOWN)));
        }
        if (!p.asks(BELONGING)) {
            Role lord = p.has(LIEGE) ? LIEGE : PATRON;
            p.end("remit", List.of(p.deliver(lord, Carry.PETITION)),
                    List.of(deed(TITHE_REMITTED, town, p.house(lord))),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.REEVE, TOWN)));
        }
        if (p.asks(DUTY, DEBT, FAITH)) {
            p.end("watch", List.of(p.defend(TOWN)), List.of(deed(TOWN_RELIEVED, town)),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.WARDEN, PATRON)));
        }
        if (p.asks(BELONGING)) {
            p.end("stay", List.of(p.talk(PATRON)), List.of(deed(TOWN_RELIEVED, town)),
                    pay(Optional.empty(), p.gain(PATRON), p.place(PLACE)));
        }
    }

    private static void investigation(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.talk(WITNESS));
        Ref target = p.r(TARGET);
        p.end("expose", List.of(p.read(PLACE), p.deliver(PATRON, Carry.PROOF)),
                List.of(deed(BETRAYER_EXPOSED, p.house(TARGET), p.house(PATRON))),
                pay(Optional.empty(), p.gain(PATRON), p.loss(TARGET)));
        if (!p.asks(REVENGE, GRIEF)) {
            p.end("bury", List.of(p.takeProof(PLACE)), List.of(deed(PROOF_BURIED, p.house(TARGET), p.house(PATRON))),
                    pay(p.coinOf(TARGET), p.gain(TARGET)));
        }
        if (p.asks(DUTY, REVENGE, GRIEF)) {
            p.end("blood", List.of(p.slay(TARGET)), List.of(deed(FIGURE_SLAIN, target)),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(TARGET)));
        }
        if (p.asks(TRUTH, GREED, GRIEF)) {
            p.end("confess", List.of(p.talk(PATRON), p.talk(TARGET)),
                    List.of(deed(BETRAYER_EXPOSED, p.house(TARGET), p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON)));
        }
    }

    private static void succession(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(PLACE));
        p.complication.add(p.talk(HOLDER));
        Ref goal = p.r(GOAL);
        Ref.HouseRef claimant = p.house(PATRON);
        if (p.asks(AMBITION, BELONGING)) {
            p.end("press", List.of(p.has(TOWN) ? p.escort(TOWN, PATRON) : p.slay(HOLDER)),
                    List.of(deed(CLAIM_PRESSED, claimant, goal)),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(HOLDER)));
        }
        if (p.has(LIEGE) && p.asks(AMBITION, DUTY, BELONGING)) {
            p.end("petition", List.of(p.deliver(LIEGE, Carry.PETITION)), List.of(deed(CLAIM_BACKED, claimant, goal)),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(LIEGE)));
        } else if (p.asks(AMBITION, DUTY, BELONGING, GREED)) {
            p.end("renounce", List.of(p.talk(HOLDER), p.deliver(PATRON, Carry.ENVOY_OFFER)),
                    List.of(deed(CLAIM_RENOUNCED, claimant, goal)), pay(p.coinOf(HOLDER), p.gain(HOLDER)));
        }
        if (p.asks(AMBITION, TRUTH, GREED)) {
            p.end("proof", List.of(p.takeProof(PLACE)), List.of(deed(CLAIM_PROVEN, claimant, goal)),
                    pay(Optional.empty(), p.gain(PATRON)));
        }
        if (p.asks(DUTY, GREED) && p.has(TOWN)) {
            p.end("hold", List.of(p.defend(TOWN)), List.of(deed(CLAIM_RENOUNCED, claimant, goal)),
                    pay(Optional.empty(), p.gain(HOLDER), p.title(Rank.WARDEN, HOLDER), p.loss(PATRON)));
        }
        if (p.asks(DUTY, TRUTH)) {
            p.end("witness", List.of(p.talk(PATRON), p.read(PLACE)), List.of(deed(CLAIM_PROVEN, claimant, goal)),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.ENVOY, PATRON)));
        }
        if (p.asks(BELONGING, TRUTH)) {
            p.end("heir", List.of(p.talk(PATRON), p.talk(HOLDER)), List.of(deed(CLAIM_BACKED, claimant, goal)),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(HOLDER)));
        }
    }

    private static void unrest(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(PLACE));
        Deed carried = deed(PETITION_CARRIED, p.house(PATRON), p.house(TARGET));
        Optional<Reward> reeve = p.has(HOME) ? Optional.of(p.title(Rank.REEVE, HOME)) : Optional.empty();
        if (p.asks(DUTY, MERCY, AMBITION)) {
            p.end("petition", List.of(p.deliver(TARGET, Carry.PETITION)), List.of(carried), pay(reeve, p.gain(PATRON)));
        }
        if (!p.asks(AMBITION)) {
            p.end("loyal", List.of(p.defend(TOWN)), List.of(deed(UNREST_PUT_DOWN, p.house(PATRON), p.house(TARGET))),
                    pay(Optional.empty(), p.gain(TARGET), p.title(Rank.WARDEN, TARGET), p.loss(PATRON)));
        }
        if (p.asks(MERCY, BELONGING)) {
            p.end("counsel", List.of(p.talk(PATRON), p.talk(TARGET)), List.of(carried),
                    pay(reeve, p.gain(PATRON), p.gain(TARGET)));
        }
        if (p.asks(AMBITION, GREED)) {
            p.end("expose", List.of(p.takeProof(PLACE)),
                    List.of(deed(BETRAYER_EXPOSED, p.house(TARGET), p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON), p.loss(TARGET)));
        }
    }

    private static void warLine(Plot p) {
        p.setup.add(p.reach(PLACE));
        p.setup.add(p.talk(DEFENDER));
        p.complication.add(p.talk(ATTACKER));
        Ref war = p.r(WAR);
        p.end("hold", List.of(p.defend(TOWN)), List.of(deed(SIDE_TAKEN, war, p.house(DEFENDER))),
                pay(Optional.empty(), p.gain(DEFENDER), p.title(Rank.CHAMPION, DEFENDER), p.loss(ATTACKER)));
        if (p.asks(DUTY, AMBITION, FAITH)) {
            p.end("march", List.of(p.escort(TOWN, Carry.LEVY)), List.of(deed(SIDE_TAKEN, war, p.house(ATTACKER))),
                    pay(Optional.empty(), p.gain(ATTACKER), p.title(Rank.CHAMPION, ATTACKER), p.loss(DEFENDER)));
        }
        if (!p.asks(AMBITION)) {
            p.end("peace", List.of(p.deliver(ATTACKER, Carry.ENVOY_OFFER)), List.of(deed(PEACE_CARRIED, war)),
                    pay(Optional.empty(), p.gain(DEFENDER), p.gain(ATTACKER), p.title(Rank.ENVOY, DEFENDER)));
        }
        if (p.asks(AMBITION)) {
            p.end("spy", List.of(p.takeProof(PLACE)), List.of(deed(SIDE_TAKEN, war, p.house(DEFENDER))),
                    pay(Optional.empty(), p.gain(DEFENDER), p.loss(ATTACKER)));
        }
        if (p.asks(MERCY)) {
            p.end("truce", List.of(p.talk(ATTACKER), p.talk(DEFENDER)), List.of(deed(PEACE_CARRIED, war)),
                    pay(Optional.empty(), p.gain(DEFENDER), p.gain(ATTACKER)));
        }
    }

    private static void inheritance(Plot p) {
        p.setup.add(p.talk(HEIR));
        p.complication.add(p.reach(PLACE));
        p.complication.add(p.read(PLACE));
        Ref goal = p.r(GOAL);
        Ref.HouseRef heir = p.house(HEIR);
        if (!p.asks(GRIEF)) {
            p.end("petition", List.of(p.deliver(p.has(LIEGE) ? LIEGE : HOLDER, Carry.PETITION)),
                    List.of(deed(CLAIM_BACKED, heir, goal)), pay(Optional.empty(), p.gain(HEIR), p.place(PLACE)));
        }
        if (p.asks(AMBITION, BELONGING) || p.asks(GREED) && !p.has(PRIZE)) {
            p.end("seat", List.of(p.has(TOWN) ? p.escort(TOWN, HEIR) : p.slay(HOLDER)),
                    List.of(deed(CLAIM_PRESSED, heir, goal)),
                    pay(Optional.empty(), p.gain(HEIR), p.title(Rank.CHAMPION, HEIR), p.loss(HOLDER)));
        }
        if (p.asks(BELONGING, GRIEF)) {
            p.end("share", List.of(p.talk(HEIR), p.talk(HOLDER)), List.of(deed(PACT_OFFERED, heir, p.house(HOLDER))),
                    pay(Optional.empty(), p.gain(HEIR), p.gain(HOLDER)));
        }
        if (p.asks(GRIEF, DEBT)) {
            p.end("rest", List.of(p.talk(HEIR), p.read(PLACE)), List.of(deed(CLAIM_RENOUNCED, heir, goal)),
                    pay(Optional.empty(), p.gain(HEIR), p.gain(HOLDER)));
        }
        if (p.has(PRIZE) && p.asks(AMBITION, GREED)) {
            p.end("heirloom", List.of(p.take(PRIZE)), List.of(deed(ARTIFACT_RETURNED, p.r(PRIZE), heir)),
                    pay(Optional.empty(), p.gain(HEIR)));
        }
    }

    /**
     * A wrong the figure did ends in atonement or judgement; a wrong they suffered in a pact or a duel; a founder's
     * want to be accepted in a match, in holding their seat, in settlers brought to it, or in bringing home the old
     * house's heirloom.
     */
    private static void figure(Plot p, ArcShape shape) {
        p.setup.add(p.talk(FIGURE));
        p.complication.add(p.reach(PLACE));
        Ref.HouseRef mine = p.house(FIGURE);
        Ref.HouseRef theirs = p.house(TARGET);
        if (shape == ArcShape.REDEMPTION) {
            p.end("atone", List.of(p.talk(TARGET), p.deliver(TARGET, Carry.WEREGILD)),
                    List.of(deed(FIGURE_ATONED, p.r(FIGURE), theirs), deed(GRUDGE_SETTLED, theirs, mine)),
                    pay(Optional.empty(), p.gain(FIGURE), p.gain(TARGET)));
            p.end("judge", List.of(p.slay(FIGURE)), List.of(deed(FIGURE_SLAIN, p.r(FIGURE))),
                    pay(Optional.empty(), p.gain(TARGET), p.title(Rank.CHAMPION, TARGET), p.loss(FIGURE)));
            if (!p.asks(DEBT)) {
                p.end("confess", List.of(p.talk(FIGURE), p.talk(TARGET)),
                        List.of(deed(FIGURE_ATONED, p.r(FIGURE), theirs)), pay(Optional.empty(), p.gain(TARGET)));
            }
            return;
        }
        if (p.lead.hook().kind() == Hook.Kind.HOUSE_RAISED) {
            p.end("match", List.of(p.deliver(TARGET, Carry.ENVOY_OFFER)), List.of(deed(PACT_OFFERED, mine, theirs)),
                    pay(Optional.empty(), p.gain(FIGURE), p.gain(TARGET), p.title(Rank.ENVOY, FIGURE)));
            if (!p.asks(BELONGING, FAITH)) {
                p.end("hold", List.of(p.defend(TOWN)), List.of(deed(CLAIM_BACKED, mine, p.r(GOAL))),
                        pay(Optional.empty(), p.gain(FIGURE), p.title(Rank.WARDEN, FIGURE)));
            }
            if (p.asks(BELONGING, FAITH, DUTY)) {
                p.end("settle", List.of(p.escort(TOWN, Carry.RELIEF)), List.of(deed(TOWN_RELIEVED, p.r(TOWN))),
                        pay(Optional.empty(), p.gain(FIGURE), p.title(Rank.REEVE, TOWN)));
            }
            if (p.has(PRIZE)) {
                p.end("relic", List.of(p.recover(PRIZE)),
                        List.of(deed(ARTIFACT_RETURNED, p.r(PRIZE), mine)),
                        pay(Optional.empty(), p.gain(FIGURE), p.title(Rank.CHAMPION, FIGURE)));
            }
            return;
        }
        if (!p.asks(TRUTH)) {
            p.end("peace", List.of(p.deliver(TARGET, Carry.ENVOY_OFFER)), List.of(deed(PACT_OFFERED, mine, theirs)),
                    pay(Optional.empty(), p.gain(FIGURE), p.gain(TARGET), p.title(Rank.ENVOY, FIGURE)));
        }
        if (!p.asks(REVENGE)) {
            p.end("reckon", List.of(p.talk(FIGURE), p.talk(TARGET)),
                    List.of(deed(FIGURE_ATONED, p.r(TARGET), mine)), pay(Optional.empty(), p.gain(FIGURE)));
        }
        p.end("duel", List.of(p.slay(TARGET)), List.of(deed(FIGURE_SLAIN, p.r(TARGET))),
                pay(Optional.empty(), p.gain(FIGURE), p.title(Rank.CHAMPION, FIGURE), p.loss(TARGET)));
    }

    /**
     * A beast that still raids, for the house it last wronged: slay it in its lair, carry relief to the town it fell on
     * or stand watch over it, or have that town's tithe remitted while it rebuilds.
     */
    private static void bounty(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(SITE));
        Ref town = p.r(TOWN);
        p.end("slay", List.of(p.slay(BEAST)), List.of(deed(BEAST_SLAIN, p.r(BEAST), p.house(PATRON))),
                pay(p.coin(HOME), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON)));
        if (p.asks(MERCY, BELONGING, GRIEF)) {
            p.end("relief", List.of(p.escort(TOWN, Carry.RELIEF)), List.of(deed(TOWN_RELIEVED, town)),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.REEVE, TOWN)));
        }
        if (p.asks(DUTY, BELONGING)) {
            p.end("watch", List.of(p.defend(TOWN)), List.of(deed(TOWN_RELIEVED, town)),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.WARDEN, PATRON)));
        }
        Role lord = p.has(LIEGE) ? LIEGE : PATRON;
        p.end("remit", List.of(p.deliver(lord, Carry.PETITION)), List.of(deed(TITHE_REMITTED, town, p.house(lord))),
                pay(Optional.empty(), p.gain(PATRON)));
    }

    /** The offerer's relic, or a plot in its land and coin from its seat when it holds none. */
    private static List<Reward> gift(Plot p) {
        if (p.has(PRIZE)) return List.of(p.heirloom(PRIZE));
        List<Reward> g = new ArrayList<>();
        p.at(p.r(PATRON)).ifPresent(l -> g.add(new Reward.Place(l)));
        p.coin(HOME).ifPresent(g::add);
        return g;
    }

    private static void bargain(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(PLACE));
        Ref.HouseRef offerer = p.house(PATRON);
        List<Reward> price = new ArrayList<>(gift(p));
        price.add(p.gain(PATRON));
        price.add(p.loss(TARGET));
        if (p.asks(GREED, REVENGE, FAITH)) {
            p.end("price", List.of(p.slay(TARGET)),
                    List.of(deed(FIGURE_SLAIN, p.r(TARGET)), deed(BARGAIN_KEPT, offerer, p.house(TARGET))), price);
        }
        List<Reward> theft = new ArrayList<>(gift(p));
        theft.add(p.loss(TARGET));
        if (p.asks(GREED, DEBT, TRUTH)) {
            p.end("theft", List.of(p.takeProof(PLACE)), List.of(deed(BARGAIN_KEPT, offerer, p.house(TARGET))), theft);
        }
        Deed refused = deed(BARGAIN_REFUSED, offerer, p.house(TARGET));
        if (!p.asks(FAITH)) {
            p.end("warn", List.of(p.deliver(TARGET, Carry.WARNING)), List.of(refused),
                    pay(Optional.empty(), p.gain(TARGET), p.loss(PATRON)));
        }
        if (p.asks(TRUTH, FAITH)) {
            p.end("refuse", List.of(p.talk(PATRON)), List.of(refused), pay(Optional.empty(), p.loss(PATRON)));
        }
    }
}
