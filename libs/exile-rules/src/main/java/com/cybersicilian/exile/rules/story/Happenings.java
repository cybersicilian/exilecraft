package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Married;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Circle.Gathering;
import com.cybersicilian.exile.rules.story.Circle.Word;
import com.cybersicilian.exile.rules.story.Happening.Kind;
import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reply.Does;
import com.cybersicilian.exile.rules.story.Reply.Price;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Everything a season offers one player (docs/exile-ai.md § Events, #1698): what their friends and rivals do, what the
 * season's deaths, weddings and gatherings ask, what townsfolk are about, and what their own deeds bring back. The
 * {@link Storyteller} chooses among these; nothing here is told by itself.
 */
public final class Happenings {
    private static final int SALT = 9402;
    /** Chance a season that a friend sends a gift, twice that a generous one does, and that one asks for something. */
    private static final double GIFT = 0.15, ASK = 0.3;

    private Happenings() {
    }

    /** The season's events for this player, heaviest first; each passes {@link Checks#check(Happening, Circle)}. */
    public static List<Happening> find(Circle c, Diary d) {
        return all(c, d).stream().filter(h -> !d.told(h.id()) && Checks.check(h, c).isEmpty()).sorted(Storyteller.ORDER)
                .toList();
    }

    static List<Happening> all(Circle c, Diary d) {
        List<Happening> out = new ArrayList<>();
        Rivalries.find(c, d, out);
        friends(c, out);
        Passings.find(c, out);
        Echoes.find(c, out);
        c.words().forEach(x -> townsfolk(c, x, out));
        c.gatherings().forEach(g -> gathering(c, g, out));
        weddings(c, out);
        return out;
    }

    // --- friends ---

    private static void friends(Circle c, List<Happening> out) {
        List<Lead> leads = c.friends().isEmpty() ? List.of() : Hooks.find(c.w(), Director.Config.defaults());
        for (Person p : c.friends()) {
            long salt = c.salt(p.id().v());
            double gift = p.has(TraitTag.GENEROUS) ? 2 * GIFT : p.has(TraitTag.GREEDY) ? 0 : GIFT;
            if (c.hurt() && !p.has(TraitTag.GREEDY) || Dice.roll(c.w().c.seed(), c.turn(), SALT, salt, 1) < gift) {
                gift(c, p, out);
            }
            if (Dice.roll(c.w().c.seed(), c.turn(), SALT, salt, 2) >= ASK) continue;
            leads.stream().filter(l -> l.role(Role.PATRON).filter(Ref.of(p.id())::equals).isPresent())
                    .max(Comparator.comparingInt(Lead::weight).thenComparing(Lead::subject))
                    .ifPresent(l -> ask(c, p, l, out));
        }
    }

    private static void gift(Circle c, Person p, List<Happening> out) {
        Optional<Ref.TownRef> purse = c.w().seatTown(p.house()).map(t -> Ref.of(t.id()));
        if (purse.isEmpty()) return;
        Page g = new Page(c, Kind.GIFT, p.id().v() + ":" + c.turn(), 30).cites(new Fact.Tied(p.id()))
                .cast(Role.PATRON, Ref.of(p.id()));
        g.say(Does.TAKE, Optional.empty(), List.of(), List.of(new Reward.Coin(purse.get())));
        g.say(Does.REFUSE);
        out.add(g.done());
    }

    /** A friend's trouble is a lead the ledger holds: going opens it; sending help is thanks enough. */
    private static void ask(Circle c, Person p, Lead l, List<Happening> out) {
        Page g = new Page(c, Kind.ASK, l.subject(), 55).cites(new Fact.Tied(p.id())).cast(Role.PATRON, Ref.of(p.id()));
        if (l.hook().event() >= 0) g.cites(new Fact.Told(l.hook().event()));
        g.say(Does.GO, g.talk(p.id()), List.of(), List.of()).opens(l.archetype(), l.subject());
        c.w().seatTown(p.house()).ifPresent(t -> g.say(Does.SEND, g.escort(Ref.of(t.id()), Carry.RELIEF), List.of(),
                List.of(g.gain(p.house()))));
        g.say(Does.DECLINE);
        out.add(g.done());
    }

    // --- townsfolk ---

    /** Townsfolk are no one in the ledger: what is done is done by hand in their town, and they remember it. */
    private static void townsfolk(Circle c, Word x, List<Happening> out) {
        Page g = new Page(c, x.kind(), x.id(), weight(x.kind())).cites(new Fact.Heard(x)).cast(Role.TOWN, x.town())
                .folk(x.who());
        x.other().ifPresent(g::folk);
        if (x.kind() != Kind.PARTING) g.at(x.town());
        switch (x.kind()) {
            case QUARREL -> {
                g.say(Does.MEDIATE);
                x.other().ifPresent(o -> g.say(Does.SIDE, new Price.Slights(o)));
                g.say(Does.DECLINE);
            }
            case COURTSHIP -> g.say(Does.MEDIATE).say(Does.DECLINE);
            case AMBITION -> {
                if (x.other().isPresent()) g.say(Does.BACK, new Price.Slights(x.other().get()));
                else g.say(Does.BACK);
                g.say(Does.MEDIATE).say(Does.DECLINE);
            }
            case SICKNESS -> g.say(Does.CURE).say(Does.SEND).say(Does.DECLINE);
            case HAUNTING -> g.say(Does.LAY_TO_REST).say(Does.FIGHT).say(Does.DECLINE);
            case PARTING -> g.say(Does.GO).say(Does.SEND).say(Does.DECLINE);
            default -> throw new IllegalStateException(x.kind() + " is not townsfolk's");
        }
        out.add(g.done());
    }

    private static int weight(Kind k) {
        return switch (k) {
            case SICKNESS, HAUNTING -> 50;
            case QUARREL, PARTING -> 42;
            case AMBITION -> 34;
            default -> 32;
        };
    }

    // --- gatherings ---

    private static void gathering(Circle c, Gathering x, List<Happening> out) {
        Optional<Person> host = c.w().ruler(x.host());
        Optional<Ref.LandRef> where = c.w().landOf(x.town()).map(Ref::of);
        if (host.isEmpty() || where.isEmpty()) return;
        seats(c, new Page(c, x.kind(), x.id(), c.warm(host.get().id()) ? 48 : 38).cites(new Fact.Kept(x))
                .tied(host.get().id()).cast(Role.PATRON, Ref.of(host.get().id())).cast(Role.TOWN, x.town()),
                host.get(), where.get(), x.kind() == Kind.COURT_DAY ? Carry.PETITION : Carry.ENVOY_OFFER, false, out);
    }

    /** A wedding of the season in a house the player has to do with, kept at that house's seat. */
    private static void weddings(Circle c, List<Happening> out) {
        Set<HouseId> near = c.near();
        for (RealmEvent e : c.season()) {
            if (!(e instanceof Married m)) continue;
            for (PersonId p : List.of(m.a(), m.b())) {
                Optional<HouseId> h = c.w().houseOf(p).filter(near::contains);
                Optional<Person> host = h.flatMap(c.w()::ruler);
                Optional<Ref.LandRef> at = h.flatMap(c.w()::at);
                if (host.isEmpty() || at.isEmpty() || !c.w().alive(m.a()) || !c.w().alive(m.b())) continue;
                seats(c, new Page(c, Kind.WEDDING, Long.toString(m.id()), c.tie(p).isPresent() ? 52 : 44)
                        .cites(new Fact.Told(m.id())).tied(host.get().id()).cast(Role.PATRON, Ref.of(host.get().id())),
                        host.get(), at.get(), Carry.ENVOY_OFFER, true, out);
                break;
            }
        }
    }

    /** A day kept every year is company; one kept once ({@code marks}) is remembered who came to. */
    private static void seats(Circle c, Page g, Person host, Ref.LandRef where, Carry sent, boolean marks,
                              List<Happening> out) {
        g.cast(Role.PLACE, where);
        g.say(Does.ATTEND, g.go(Verb.REACH, where), List.of(), marks ? List.of(g.gain(host.house())) : List.of(),
                risk(c, host.house()));
        g.say(Does.SEND, g.deliver(host.id(), sent), List.of(), List.of());
        g.say(Does.DECLINE);
        out.add(g.done());
    }

    /** The rivals a gathering of this house would seat: its own, its allies and its realm's. */
    static Price[] risk(Circle c, HouseId host) {
        Optional<Holding> top = c.w().realm(host).map(c.w().ix::top);
        return c.rivals().stream().filter(r -> r.house().equals(host)
                || c.w().s.pacts().stream().anyMatch(p -> p.between(r.house(), host))
                || top.isPresent() && c.w().realm(r.house()).map(c.w().ix::top).equals(top))
                .map(r -> Page.risks(r.id())).toArray(Price[]::new);
    }
}
