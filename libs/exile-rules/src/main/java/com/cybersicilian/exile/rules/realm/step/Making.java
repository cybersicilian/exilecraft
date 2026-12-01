package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Step 12: things worth keeping are made: a CROWN at a coronation, a BLADE or BANNER for a won war, a RING at a great
 * marriage, a RELIC at a seat's peak of wealth. At most {@code artifactsPerYear}, the most salient first; the material
 * is one of the maker's people's {@code #c:} tags.
 */
final class Making {
    private Making() {
    }

    private record Candidate(Artifact.Form form, Person maker, int salience, Cause cause, LandId where) {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        int year = x.turn / 4;
        long made = ix.s.artifacts().stream().filter(a -> !a.life().isEmpty() && a.life().get(0).turn() / 4 == year)
                .count();
        long budget = x.t.artifactsPerYear() - made;
        if (budget <= 0) return;
        List<Candidate> cs = new ArrayList<>();
        for (RealmEvent e : x.prior) {
            switch (e) {
                case Usurped u when u.title().rank() == Rank.KINGDOM -> person(ix, u.title().holder())
                        .ifPresent(p -> cs.add(new Candidate(Artifact.Form.CROWN, p, 70, e.cause(), e.where())));
                case PeaceMade pm when pm.winner() != Side.NONE -> {
                    HouseId w = pm.winner() == Side.ATTACKER ? house(e, 0) : house(e, 1);
                    Artifact.Form f = pm.winner() == Side.ATTACKER ? Artifact.Form.BLADE : Artifact.Form.BANNER;
                    ix.ruler(w).ifPresent(p -> cs.add(new Candidate(f, p, 50, e.cause(), e.where())));
                }
                case Married m when Matchmaking.rank(ix, ix.person(m.a())) >= 2 ->
                        cs.add(new Candidate(Artifact.Form.RING, ix.person(m.a()), 30, e.cause(), e.where()));
                default -> { }
            }
        }
        for (Holding t : ix.tops()) {
            Optional<TownView> seat = ix.seatTown(t);
            Optional<HouseId> h = ix.houseOf(t);
            if (seat.isEmpty() || h.isEmpty() || seat.get().treasuryCopper() < x.t.relicTreasury()) continue;
            boolean has = ix.s.artifacts().stream().anyMatch(a -> a.form() == Artifact.Form.RELIC
                    && a.holder().equals(h));
            if (!has) {
                cs.add(new Candidate(Artifact.Form.RELIC, ix.person(t.holder().get()), 40,
                        new Cause(-1, x.turn), seat.get().land()));
            }
        }
        cs.sort(Comparator.comparingInt((Candidate c) -> -c.salience()).thenComparingLong(c -> c.cause().eventId())
                .thenComparing(c -> c.maker().id()));
        List<HouseId> relicked = new ArrayList<>();
        for (Candidate c : cs) {
            if (budget-- <= 0) break;
            if (c.form() == Artifact.Form.RELIC && relicked.contains(c.maker().house())) continue;
            relicked.add(c.maker().house());
            Culture cu = ix.cultureOf(c.maker().house());
            String tag = cu.materials().isEmpty() ? "#c:ingots/iron"
                    : cu.materials().get(x.pick(c.maker().id().v(), c.form().ordinal(), cu.materials().size()));
            ArtifactId id = new ArtifactId(x.newId());
            List<Cause> causes = c.cause().eventId() < 0 ? List.of() : List.of(c.cause());
            var head = x.head(c.salience() + 10, c.where(), causes, c.maker().id().v(), id.v());
            Artifact a = new Artifact(id, c.form(), tag, c.maker().id(), Optional.of(c.maker().house()),
                    Optional.empty(), List.of(new Cause(head.id(), x.turn)));
            x.emit(new ArtifactMade(head, a));
        }
    }

    private static Optional<Person> person(Index ix, Optional<PersonId> p) {
        return p.map(ix::person);
    }

    private static HouseId house(RealmEvent e, int i) {
        return new HouseId((int) (long) e.figures().get(i));
    }
}
