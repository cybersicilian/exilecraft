package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Circle.Done;
import com.cybersicilian.exile.rules.story.Happening.Kind;
import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reply.Does;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What comes of the player's own deeds (docs/exile-ai.md § Events): kin who ask a price for their dead, a song or a
 * challenger for a name earned, a lord's summons, the fence for an heirloom kept, and the hold a buried proof gives,
 * which is spent once.
 */
final class Echoes {
    private Echoes() {
    }

    static void find(Circle c, List<Happening> out) {
        for (Done x : c.done()) {
            switch (x.deed().kind()) {
                case FIGURE_SLAIN -> { if (c.now(x.turn())) weregild(c, x, out); }
                case ARTIFACT_KEPT -> { if (c.now(x.turn())) fence(c, x, out); }
                case PROOF_BURIED -> leverage(c, x, out);
                default -> { }
            }
        }
        c.renown().epithet().ifPresent(e -> named(c, e, out));
        summons(c, out);
    }

    private static String id(Done x) { return x.deed().subject().v() + ":" + x.turn(); }

    private static void weregild(Circle c, Done x, List<Happening> out) {
        if (!(x.deed().subject() instanceof Ref.PersonRef slain)) return;
        Optional<PersonId> next = Adapt.successor(slain.id(), c.w()).filter(c.w()::alive);
        Optional<House> h = next.flatMap(c.w()::houseOf).map(c.w().ix::house).filter(k -> !k.player());
        if (h.isEmpty()) return;
        PersonId kin = next.get();
        Page g = new Page(c, Kind.WEREGILD, id(x), 80).cites(new Fact.Did(x)).tied(kin).cast(Role.PATRON, Ref.of(kin))
                .cast(Role.FALLEN, slain);
        g.say(Does.PAY, g.deliver(kin, Carry.WEREGILD), List.of(Deed.of(Deed.Kind.WEREGILD_PAID, Ref.of(kin))),
                List.of(g.gain(h.get().id())));
        g.say(Does.CONFRONT, g.talk(kin), List.of(Deed.of(Deed.Kind.FIGURE_ATONED, Ref.of(kin))), List.of(),
                Page.risks(kin));
        g.say(Does.REFUSE, Optional.empty(), List.of(), List.of(g.loss(h.get().id())), Page.risks(kin))
                .opens(Archetype.VENGEANCE, "weregild:" + slain.v());
        out.add(g.done());
    }

    private static void fence(Circle c, Done x, List<Happening> out) {
        if (!(x.deed().subject() instanceof Ref.ArtifactRef prize) || !c.w().resolves(prize)) return;
        Optional<HouseId> owner = c.w().holders(prize.id()).stream().filter(c.w()::living)
                .filter(h -> c.house().filter(h::equals).isEmpty()).reduce((a, b) -> b);
        Optional<Person> lord = owner.flatMap(c.w()::ruler);
        Optional<Ref.TownRef> purse = owner.flatMap(c.w()::seatTown).map(t -> Ref.of(t.id()));
        if (lord.isEmpty() || purse.isEmpty()) return;
        Page g = new Page(c, Kind.FENCE, id(x), 45).cites(new Fact.Did(x)).cast(Role.PRIZE, prize)
                .cast(Role.TARGET, Ref.of(lord.get().id()));
        g.say(Does.SELL, Optional.empty(), List.of(Deed.of(Deed.Kind.ARTIFACT_RANSOMED, prize, Ref.of(owner.get()))),
                List.of(new Reward.Coin(purse.get())));
        g.say(Does.EXPOSE, g.deliver(lord.get().id(), Carry.PROOF), List.of(), List.of(g.gain(owner.get())));
        g.say(Does.REFUSE);
        out.add(g.done());
    }

    /** A proof kept back is a hold on its house: spent once, or shown after all. Each spending they take as a wrong. */
    private static void leverage(Circle c, Done x, List<Happening> out) {
        if (!(x.deed().subject() instanceof Ref.HouseRef held) || !(x.deed().object().orElse(null) instanceof Ref.HouseRef
                wronged)) return;
        Optional<Person> lord = c.w().ruler(held.id());
        Optional<Person> judge = c.w().ruler(wronged.id());
        if (lord.isEmpty()) return;
        Page g = new Page(c, Kind.LEVERAGE, id(x), 40).cites(new Fact.Did(x)).tied(lord.get().id())
                .cast(Role.TARGET, Ref.of(lord.get().id()));
        Reply.Price risk = Page.risks(lord.get().id());
        List<Reward> cost = List.of(g.loss(held.id()));
        c.home().filter(t -> c.w().landOf(t).flatMap(l -> c.w().ix.realmHouse(l)).filter(held.id()::equals).isPresent())
                .ifPresent(t -> g.say(Does.REMIT, Optional.empty(),
                        List.of(Deed.of(Deed.Kind.TITHE_REMITTED, t, held)), cost, risk));
        Optional<Claim> claim = c.w().s.claims().stream()
                .filter(k -> c.w().ruler(k.house()).filter(r -> c.warm(r.id())).isPresent())
                .filter(k -> c.w().ix.holding(k.on()) != null && c.w().ix.houseOf(c.w().ix.holding(k.on()))
                        .filter(held.id()::equals).isPresent()).findFirst();
        claim.ifPresent(k -> g.say(Does.BACK, Optional.empty(),
                List.of(Deed.of(Deed.Kind.CLAIM_BACKED, Ref.of(k.house()), Ref.of(k.on()))),
                List.of(g.loss(held.id()), g.gain(k.house())), risk));
        if (g.choices() < 2) {
            c.w().s.artifacts().stream().filter(a -> a.holder().filter(held.id()::equals).isPresent()).findFirst()
                    .map(Artifact::id).map(Ref::of).ifPresent(a -> g.cast(Role.PRIZE, a).say(Does.TAKE, Optional.empty(),
                            List.of(Deed.of(Deed.Kind.ARTIFACT_KEPT, a)), List.of(new Reward.Heirloom(a),
                                    g.loss(held.id())), risk));
        }
        if (g.choices() < 2) {
            judge.ifPresent(j -> g.say(Does.EXPOSE, g.deliver(j.id(), Carry.PROOF),
                    List.of(Deed.of(Deed.Kind.BETRAYER_EXPOSED, held, wronged)),
                    List.of(g.gain(wronged.id()), g.loss(held.id())), risk));
        }
        g.say(Does.DECLINE);
        if (g.choices() >= 2) out.add(g.done());
    }

    /** A name sung by the house that likes it best, and answered by one that likes it least. */
    private static void named(Circle c, Epithet e, List<Happening> out) {
        List<Person> lords = new ArrayList<>();
        for (House h : c.w().s.houses()) {
            if (h.player()) continue;
            c.w().ruler(h.id()).filter(p -> c.w().at(p.house()).isPresent()).ifPresent(lords::add);
        }
        Comparator<Person> regard = Comparator.<Person>comparingInt(p -> e.regard(p.traits()))
                .thenComparing(p -> c.near().contains(p.house()));
        lords.stream().filter(p -> e.regard(p.traits()) > 0).max(regard.thenComparing(Person::id,
                Comparator.reverseOrder())).ifPresent(p -> {
            Page g = new Page(c, Kind.SONG, e.key(), 35).cites(new Fact.Known(e.key())).tied(p.id())
                    .cast(Role.PATRON, Ref.of(p.id()));
            g.say(Does.ATTEND, g.go(Verb.REACH, c.w().at(p.house()).orElseThrow()), List.of(), List.of(g.gain(p.house())),
                    Happenings.risk(c, p.house()));
            g.say(Does.DECLINE);
            out.add(g.done());
        });
        lords.stream().filter(p -> e.regard(p.traits()) < 0 && p.has(TraitTag.PROUD) && c.tie(p.id()).isEmpty())
                .min(Comparator.comparing(Person::id))
                .ifPresent(p -> Rivalries.challenge(c, p, new Fact.Known(e.key()), e.key(), out));
    }

    /** The lord they are sworn to calls them in after a season's deeds. */
    private static void summons(Circle c, List<Happening> out) {
        Optional<Done> news = c.done().stream().filter(x -> c.now(x.turn())).reduce((a, b) -> b);
        if (news.isEmpty()) return;
        for (Person p : c.friends()) {
            if (c.tie(p.id()).orElseThrow().kind() != Bond.Kind.SWORN) continue;
            Page g = new Page(c, Kind.SUMMONS, p.id().v() + ":" + c.turn(), 45).cites(new Fact.Did(news.get()))
                    .cites(new Fact.Tied(p.id())).cast(Role.PATRON, Ref.of(p.id()));
            g.say(Does.GO, g.talk(p.id()), List.of(), List.of(g.gain(p.house())));
            g.say(Does.SEND, g.deliver(p.id(), Carry.PETITION), List.of(), List.of());
            g.say(Does.DECLINE, Optional.empty(), List.of(), List.of(g.loss(p.house())));
            out.add(g.done());
        }
    }
}
