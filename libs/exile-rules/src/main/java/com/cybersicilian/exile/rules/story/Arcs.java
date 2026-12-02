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

/**
 * What each archetype asks and how it can end. Every archetype gives a setup and a complication; its shape gives the
 * reversal; its endings each use a different verb and between them at least two approaches (by arms, by word,
 * unseen). Endings' deeds are what the next world turn reads (#1662).
 */
final class Arcs {
    private Arcs() {
    }

    static Questline build(Lead l, ArcShape shape, StoryWorld w, Director.Config cfg) {
        Plot p = new Plot(l, w);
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
                u, p.endings, p.base + "." + sh);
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
            p.end("steal", List.of(p.reach(PLACE), p.take(PRIZE)),
                    List.of(deed(ARTIFACT_RETURNED, prize, p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(RIVAL)));
            p.end("ransom", List.of(p.talk(RIVAL), p.deliver(RIVAL, Carry.ENVOY_OFFER)),
                    List.of(deed(ARTIFACT_RANSOMED, prize, p.house(PATRON))),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(RIVAL)));
            return;
        }
        if (!p.has(SITE) || !p.at(p.r(SITE)).equals(p.at(p.r(PLACE)))) p.complication.add(p.reach(PLACE));
        p.complication.add(p.recover(PRIZE));
        p.end("return", List.of(p.deliver(PATRON, Carry.HEIRLOOM, PRIZE)),
                List.of(deed(ARTIFACT_RETURNED, prize, p.house(PATRON))),
                pay(p.coin(HOME), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON)));
        p.end("keep", List.of(p.recover(PRIZE)), List.of(deed(ARTIFACT_KEPT, prize)),
                pay(Optional.empty(), p.heirloom(PRIZE), p.loss(PATRON)));
    }

    private static void vengeance(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.find(TARGET));
        Ref target = p.r(TARGET);
        p.end("blood", List.of(p.slay(TARGET)),
                List.of(deed(FIGURE_SLAIN, target), deed(GRUDGE_SETTLED, p.house(PATRON), p.house(TARGET))),
                pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(TARGET)));
        p.end("weregild", List.of(p.talk(TARGET), p.deliver(PATRON, Carry.WEREGILD)),
                List.of(deed(WEREGILD_PAID, p.house(TARGET), p.house(PATRON)),
                        deed(GRUDGE_SETTLED, p.house(PATRON), p.house(TARGET))),
                pay(Optional.empty(), p.gain(PATRON), p.gain(TARGET)));
    }

    /** Relief by caravan, or the town's tithe remitted by its liege, else by the lord who asked; a ruin's survivors
     * send the board to the ruin first. */
    private static void board(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(p.has(SITE) ? SITE : PLACE));
        Ref town = p.r(TOWN);
        p.end("relief", List.of(p.escort(TOWN, Carry.RELIEF)), List.of(deed(TOWN_RELIEVED, town)),
                pay(p.coin(HOME), p.gain(PATRON), p.title(Rank.REEVE, TOWN)));
        Role lord = p.has(LIEGE) ? LIEGE : PATRON;
        p.end("remit", List.of(p.deliver(lord, Carry.PETITION)), List.of(deed(TITHE_REMITTED, town, p.house(lord))),
                pay(Optional.empty(), p.gain(PATRON), p.title(Rank.REEVE, TOWN)));
    }

    private static void investigation(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.talk(WITNESS));
        Ref target = p.r(TARGET);
        p.end("expose", List.of(p.read(PLACE), p.deliver(PATRON, Carry.PROOF)),
                List.of(deed(BETRAYER_EXPOSED, p.house(TARGET), p.house(PATRON))),
                pay(Optional.empty(), p.gain(PATRON), p.loss(TARGET)));
        p.end("bury", List.of(p.takeProof(PLACE)), List.of(deed(PROOF_BURIED, p.house(TARGET), p.house(PATRON))),
                pay(p.coinOf(TARGET), p.gain(TARGET)));
        p.end("blood", List.of(p.slay(TARGET)), List.of(deed(FIGURE_SLAIN, target)),
                pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(TARGET)));
    }

    private static void succession(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(PLACE));
        p.complication.add(p.talk(HOLDER));
        Ref goal = p.r(GOAL);
        Ref.HouseRef claimant = p.house(PATRON);
        p.end("press", List.of(p.has(TOWN) ? p.escort(TOWN, PATRON) : p.slay(HOLDER)),
                List.of(deed(CLAIM_PRESSED, claimant, goal)),
                pay(Optional.empty(), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON), p.loss(HOLDER)));
        if (p.has(LIEGE)) {
            p.end("petition", List.of(p.deliver(LIEGE, Carry.PETITION)), List.of(deed(CLAIM_BACKED, claimant, goal)),
                    pay(Optional.empty(), p.gain(PATRON), p.gain(LIEGE)));
        } else {
            p.end("renounce", List.of(p.talk(HOLDER), p.deliver(PATRON, Carry.ENVOY_OFFER)),
                    List.of(deed(CLAIM_RENOUNCED, claimant, goal)), pay(p.coinOf(HOLDER), p.gain(HOLDER)));
        }
        p.end("proof", List.of(p.takeProof(PLACE)), List.of(deed(CLAIM_PROVEN, claimant, goal)),
                pay(Optional.empty(), p.gain(PATRON)));
    }

    private static void unrest(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(PLACE));
        p.end("petition", List.of(p.deliver(TARGET, Carry.PETITION)),
                List.of(deed(PETITION_CARRIED, p.house(PATRON), p.house(TARGET))),
                pay(p.has(HOME) ? Optional.of(p.title(Rank.REEVE, HOME)) : Optional.empty(), p.gain(PATRON)));
        p.end("loyal", List.of(p.defend(TOWN)), List.of(deed(UNREST_PUT_DOWN, p.house(PATRON), p.house(TARGET))),
                pay(Optional.empty(), p.gain(TARGET), p.title(Rank.WARDEN, TARGET), p.loss(PATRON)));
    }

    private static void warLine(Plot p) {
        p.setup.add(p.reach(PLACE));
        p.setup.add(p.talk(DEFENDER));
        p.complication.add(p.talk(ATTACKER));
        Ref war = p.r(WAR);
        p.end("hold", List.of(p.defend(TOWN)), List.of(deed(SIDE_TAKEN, war, p.house(DEFENDER))),
                pay(Optional.empty(), p.gain(DEFENDER), p.title(Rank.CHAMPION, DEFENDER), p.loss(ATTACKER)));
        p.end("march", List.of(p.escort(TOWN, Carry.LEVY)), List.of(deed(SIDE_TAKEN, war, p.house(ATTACKER))),
                pay(Optional.empty(), p.gain(ATTACKER), p.title(Rank.CHAMPION, ATTACKER), p.loss(DEFENDER)));
        p.end("peace", List.of(p.deliver(ATTACKER, Carry.ENVOY_OFFER)), List.of(deed(PEACE_CARRIED, war)),
                pay(Optional.empty(), p.gain(DEFENDER), p.gain(ATTACKER), p.title(Rank.ENVOY, DEFENDER)));
    }

    private static void inheritance(Plot p) {
        p.setup.add(p.talk(HEIR));
        p.complication.add(p.reach(PLACE));
        p.complication.add(p.read(PLACE));
        Ref goal = p.r(GOAL);
        Ref.HouseRef heir = p.house(HEIR);
        p.end("petition", List.of(p.deliver(p.has(LIEGE) ? LIEGE : HOLDER, Carry.PETITION)),
                List.of(deed(CLAIM_BACKED, heir, goal)), pay(Optional.empty(), p.gain(HEIR), p.place(PLACE)));
        p.end("seat", List.of(p.has(TOWN) ? p.escort(TOWN, HEIR) : p.slay(HOLDER)),
                List.of(deed(CLAIM_PRESSED, heir, goal)),
                pay(Optional.empty(), p.gain(HEIR), p.title(Rank.CHAMPION, HEIR), p.loss(HOLDER)));
        if (p.has(PRIZE)) {
            p.end("heirloom", List.of(p.take(PRIZE)), List.of(deed(ARTIFACT_RETURNED, p.r(PRIZE), heir)),
                    pay(Optional.empty(), p.gain(HEIR)));
        }
    }

    /**
     * A wrong the figure did ends in atonement or judgement; a wrong they suffered in a pact or a duel; a founder's
     * want to be accepted in a match, in holding their seat, or in bringing home the old house's heirloom.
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
            return;
        }
        if (p.lead.hook().kind() == Hook.Kind.HOUSE_RAISED) {
            p.end("match", List.of(p.deliver(TARGET, Carry.ENVOY_OFFER)), List.of(deed(PACT_OFFERED, mine, theirs)),
                    pay(Optional.empty(), p.gain(FIGURE), p.gain(TARGET), p.title(Rank.ENVOY, FIGURE)));
            p.end("hold", List.of(p.defend(TOWN)), List.of(deed(CLAIM_BACKED, mine, p.r(GOAL))),
                    pay(Optional.empty(), p.gain(FIGURE), p.title(Rank.WARDEN, FIGURE)));
            if (p.has(PRIZE)) {
                p.end("relic", List.of(p.recover(PRIZE)),
                        List.of(deed(ARTIFACT_RETURNED, p.r(PRIZE), mine)),
                        pay(Optional.empty(), p.gain(FIGURE), p.title(Rank.CHAMPION, FIGURE)));
            }
            return;
        }
        p.end("peace", List.of(p.deliver(TARGET, Carry.ENVOY_OFFER)), List.of(deed(PACT_OFFERED, mine, theirs)),
                pay(Optional.empty(), p.gain(FIGURE), p.gain(TARGET), p.title(Rank.ENVOY, FIGURE)));
        p.end("duel", List.of(p.slay(TARGET)), List.of(deed(FIGURE_SLAIN, p.r(TARGET))),
                pay(Optional.empty(), p.gain(FIGURE), p.title(Rank.CHAMPION, FIGURE), p.loss(TARGET)));
    }

    /**
     * A beast that still raids, for the house it last wronged: slay it in its lair, carry relief to the town it fell on,
     * or have that town's tithe remitted while it rebuilds.
     */
    private static void bounty(Plot p) {
        p.setup.add(p.talk(PATRON));
        p.complication.add(p.reach(SITE));
        Ref town = p.r(TOWN);
        p.end("slay", List.of(p.slay(BEAST)), List.of(deed(BEAST_SLAIN, p.r(BEAST), p.house(PATRON))),
                pay(p.coin(HOME), p.gain(PATRON), p.title(Rank.CHAMPION, PATRON)));
        p.end("relief", List.of(p.escort(TOWN, Carry.RELIEF)), List.of(deed(TOWN_RELIEVED, town)),
                pay(Optional.empty(), p.gain(PATRON), p.title(Rank.REEVE, TOWN)));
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
        p.end("price", List.of(p.slay(TARGET)),
                List.of(deed(FIGURE_SLAIN, p.r(TARGET)), deed(BARGAIN_KEPT, offerer, p.house(TARGET))), price);
        List<Reward> theft = new ArrayList<>(gift(p));
        theft.add(p.loss(TARGET));
        p.end("theft", List.of(p.takeProof(PLACE)), List.of(deed(BARGAIN_KEPT, offerer, p.house(TARGET))), theft);
        p.end("warn", List.of(p.deliver(TARGET, Carry.WARNING)),
                List.of(deed(BARGAIN_REFUSED, offerer, p.house(TARGET))),
                pay(Optional.empty(), p.gain(TARGET), p.loss(PATRON)));
    }
}
