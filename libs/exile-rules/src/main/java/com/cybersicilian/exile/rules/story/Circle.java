package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * What the storyteller reads for one player each season (docs/exile-ai.md § Events): the ledger, whom they know, what
 * they hold and have done, and what townsfolk and the calendar bring.
 *
 * @param house the house they keep in the realm, if any
 * @param home  the town they live in, if any
 * @param hurt  their home is still hurt, so a kindness is due
 */
public record Circle(UUID player, StoryWorld w, List<Bond> ties, List<Reward.Title> titles, Optional<HouseId> house,
                     Optional<Ref.TownRef> home, boolean hurt, Renown renown, List<Done> done, List<Word> words,
                     List<Gathering> gatherings) {
    /** A deed of the player's and the season they did it in. */
    public record Done(Deed deed, int turn) {
    }

    /** Something between townsfolk, as Legends saw it: a quarrel, a courtship, an ambition, a sickness, a haunting, a
     * parting. {@code id} tells two of a kind apart. */
    public record Word(String id, Happening.Kind kind, Ref.TownRef town, UUID who, Optional<UUID> other) {
        public Word {
            if (kind.from() != Happening.From.TOWNSFOLK) throw new IllegalArgumentException(kind + " is not townsfolk's");
        }
    }

    /** A feast of the calendar or a court day, with the house that hosts it. */
    public record Gathering(String id, Happening.Kind kind, Ref.TownRef town, HouseId host) {
        public Gathering {
            if (kind.from() != Happening.From.GATHERING) throw new IllegalArgumentException(kind + " is not a gathering");
        }
    }

    public Circle {
        ties = List.copyOf(ties);
        titles = List.copyOf(titles);
        done = List.copyOf(done);
        words = List.copyOf(words);
        gatherings = List.copyOf(gatherings);
    }

    /** The same player with other ties. */
    public Circle knowing(List<Bond> now) {
        return new Circle(player, w, now, titles, house, home, hurt, renown, done, words, gatherings);
    }

    public int turn() { return w.turn(); }

    /** True for what happened in the season just run. */
    public boolean now(int turn) { return turn >= w.turn() - 1; }

    /** The season's events, as the ledger told them. */
    public List<RealmEvent> season() {
        return w.history().stream().filter(e -> now(e.turn())).toList();
    }

    public Optional<Bond> tie(PersonId p) { return Bonds.with(ties, p); }

    public boolean warm(PersonId p) { return tie(p).filter(b -> b.kind().warm()).isPresent(); }

    public boolean cold(PersonId p) { return tie(p).filter(b -> !b.kind().warm()).isPresent(); }

    /** Friends alive, in order of id. */
    public List<Person> friends() { return living(true); }

    /** Rivals and nemeses alive, in order of id. */
    public List<Person> rivals() { return living(false); }

    private List<Person> living(boolean warm) {
        return ties.stream().filter(b -> b.kind().warm() == warm).sorted((a, b) -> a.other().compareTo(b.other()))
                .map(b -> w.person(b.other())).flatMap(Optional::stream).filter(Person::alive).toList();
    }

    /** The houses the player has to do with: those of people they know, of their titles, and the lord of their home. */
    public Set<HouseId> near() {
        Set<HouseId> near = new TreeSet<>();
        ties.forEach(b -> w.houseOf(b.other()).ifPresent(near::add));
        titles.forEach(t -> { if (t.of() instanceof Ref.HouseRef h) near.add(h.id()); });
        home.flatMap(w::landOf).flatMap(l -> w.ix.realmHouse(l)).ifPresent(near::add);
        house.ifPresent(near::remove);
        return near;
    }

    public boolean holds(Fact f) {
        return switch (f) {
            case Fact.Told t -> w.event(t.event()).isPresent();
            case Fact.Tied t -> tie(t.other()).isPresent();
            case Fact.Did d -> done.contains(d.done());
            case Fact.Known k -> renown.epithet().map(Epithet::key).filter(k.epithet()::equals).isPresent();
            case Fact.Heard h -> words.contains(h.word());
            case Fact.Kept k -> gatherings.contains(k.gathering());
        };
    }

    /** A number of this player's, so two of them never roll alike. */
    long salt(int subject) { return subject * 31L + Objects.hashCode(player); }
}
