package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HeirSucceeded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Happening.Kind;
import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reply.Does;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What a death brings (docs/exile-ai.md § Events): a friend's will, a funeral, an orphan's plea, a widow's claim. Read
 * from the season's deaths among the houses the player has to do with.
 */
final class Passings {
    private Passings() {
    }

    static void find(Circle c, List<Happening> out) {
        Set<HouseId> near = c.near();
        List<RealmEvent> season = c.season();
        for (RealmEvent e : season) {
            if (!(e instanceof PersonDied d)) continue;
            Optional<HouseId> h = c.w().houseOf(d.person()).filter(near::contains);
            Optional<PersonId> next = Adapt.successor(d.person(), c.w()).filter(c.w()::alive);
            if (h.isEmpty() || next.isEmpty()) continue;
            Person heir = c.w().person(next.get()).orElseThrow();
            if (c.warm(d.person())) will(c, d, h.get(), heir, out);
            if (c.tie(d.person()).isPresent() || ruled(season, d.person())) funeral(c, d, h.get(), heir, out);
            orphan(c, d, h.get(), heir, out);
            widow(c, d, season, out);
        }
    }

    private static boolean ruled(List<RealmEvent> season, PersonId p) {
        return season.stream().anyMatch(e -> e instanceof HeirSucceeded s && s.houseHead()
                && s.from().filter(p::equals).isPresent());
    }

    private static Page page(Circle c, Kind k, PersonDied d, int weight) {
        return new Page(c, k, Long.toString(d.id()), weight).cites(new Fact.Told(d.id())).tied(d.person())
                .cast(Role.FALLEN, Ref.of(d.person()));
    }

    /**
     * An heirloom the dead friend made (or, a ruler's, one their house holds), else coin. An heir who is proud or
     * greedy takes an heirloom's going as a wrong.
     */
    private static void will(Circle c, PersonDied d, HouseId h, Person heir, List<Happening> out) {
        Page g = page(c, Kind.WILL, d, 65).cast(Role.PATRON, Ref.of(heir.id())).cast(Role.HEIR, Ref.of(heir.id()));
        Optional<Artifact> left = c.w().s.artifacts().stream()
                .filter(a -> a.holder().filter(h::equals).isPresent())
                .filter(a -> a.maker().equals(d.person()) || ruled(c.season(), d.person())).findFirst();
        Optional<Reward> coin = c.w().seatTown(h).map(t -> new Reward.Coin(Ref.of(t.id())));
        if (left.isPresent()) {
            Ref.ArtifactRef prize = Ref.of(left.get().id());
            boolean minds = heir.house().equals(h) && (heir.has(TraitTag.PROUD) || heir.has(TraitTag.GREEDY));
            List<Reward> terms = minds ? List.of(new Reward.Heirloom(prize), g.loss(h))
                    : List.of(new Reward.Heirloom(prize));
            g.cast(Role.PRIZE, prize).say(Does.TAKE, Optional.empty(), List.of(Deed.of(Deed.Kind.ARTIFACT_KEPT, prize)),
                    terms);
            if (minds) g.opens(Archetype.INHERITANCE, "heirloom:" + prize.v());
            coin.ifPresent(x -> g.say(Does.SELL, Optional.empty(),
                    List.of(Deed.of(Deed.Kind.ARTIFACT_RANSOMED, prize, Ref.of(h))), List.of(x)));
            g.say(Does.REFUSE, Optional.empty(), List.of(Deed.of(Deed.Kind.ARTIFACT_RETURNED, prize, Ref.of(h))),
                    List.of(g.gain(h)));
        } else if (coin.isPresent()) {
            g.say(Does.TAKE, Optional.empty(), List.of(), List.of(coin.get()));
            g.say(Does.REFUSE, Optional.empty(), List.of(), List.of(g.gain(h)));
        } else {
            return;
        }
        out.add(g.done());
    }

    private static void funeral(Circle c, PersonDied d, HouseId h, Person heir, List<Happening> out) {
        Optional<Ref.LandRef> grave = c.w().at(d.where()).or(() -> c.w().at(h));
        if (grave.isEmpty()) return;
        Page g = page(c, Kind.FUNERAL, d, 50).cast(Role.PATRON, Ref.of(heir.id())).cast(Role.PLACE, grave.get());
        g.say(Does.ATTEND, g.go(Verb.REACH, grave.get()), List.of(), List.of(g.gain(heir.house())),
                Happenings.risk(c, heir.house()));
        g.say(Does.SEND, g.deliver(heir.id(), Carry.ENVOY_OFFER), List.of(), List.of());
        g.say(Does.DECLINE);
        out.add(g.done());
    }

    /** The eldest child under age of someone who has no one left to raise them. */
    private static void orphan(Circle c, PersonDied d, HouseId h, Person heir, List<Happening> out) {
        Optional<Person> child = c.w().ix.children(d.person()).stream()
                .filter(p -> p.alive() && !c.w().ix.adult(p))
                .filter(p -> c.w().ix.parents(p.id()).stream().noneMatch(c.w()::alive)).findFirst();
        Optional<Ref.TownRef> kin = c.w().seatTown(h).map(t -> Ref.of(t.id()));
        if (child.isEmpty() || kin.isEmpty()) return;
        Page g = page(c, Kind.ORPHAN, d, 60).cast(Role.PATRON, Ref.of(child.get().id())).cast(Role.TOWN, kin.get())
                .cast(Role.HOME, c.home());
        c.home().ifPresent(t -> g.say(Does.SHELTER, Objective.of(Verb.ESCORT, t, c.w().landOf(t).map(Ref::of))
                .carrying(Carry.PERSON, Ref.of(child.get().id())), List.of(), List.of(g.gain(h))));
        g.say(Does.SEND, g.escort(kin.get(), Carry.RELIEF), List.of(), List.of(g.gain(h)));
        g.say(Does.DECLINE);
        out.add(g.done());
    }

    /** The dead lord's spouse holds a claim through the marriage, and someone else has the title. */
    private static void widow(Circle c, PersonDied d, List<RealmEvent> season, List<Happening> out) {
        Optional<Person> spouse = c.w().person(d.person()).flatMap(Person::spouse).flatMap(c.w()::person)
                .filter(Person::alive);
        if (spouse.isEmpty()) return;
        Person s = spouse.get();
        for (RealmEvent e : season) {
            if (!(e instanceof HeirSucceeded hs) || hs.from().filter(d.person()::equals).isEmpty()
                    || hs.heirHouse().equals(s.house()) || !c.w().alive(hs.heir())) continue;
            Holding on = c.w().ix.holding(hs.holding());
            Optional<Claim> claim = c.w().s.claims().stream()
                    .filter(x -> x.house().equals(s.house()) && x.on().equals(hs.holding())).findFirst();
            if (on == null || claim.isEmpty()) continue;
            Page g = page(c, Kind.WIDOW, d, 60).cites(new Fact.Told(hs.id())).cast(Role.PATRON, Ref.of(s.id()))
                    .cast(Role.HOLDER, Ref.of(hs.heir())).cast(Role.GOAL, Ref.of(hs.holding()));
            Optional<PersonId> lord = Hooks.liegeOf(c.w(), on).map(Person::id).filter(x -> !x.equals(hs.heir()));
            Objective road = lord.map(l -> g.deliver(l, Carry.PETITION)).orElseGet(() -> g.talk(hs.heir()));
            g.say(Does.BACK, road, List.of(Deed.of(Deed.Kind.CLAIM_BACKED, Ref.of(s.house()), Ref.of(hs.holding()))),
                    List.of(g.gain(s.house()), g.loss(hs.heirHouse())))
                    .opens(Archetype.SUCCESSION, "title:" + hs.holding().v() + ":" + s.house().v());
            g.say(Does.MEDIATE, g.talk(hs.heir()), List.of(), List.of(g.gain(hs.heirHouse())));
            g.say(Does.DECLINE);
            out.add(g.done());
            return;
        }
    }
}
