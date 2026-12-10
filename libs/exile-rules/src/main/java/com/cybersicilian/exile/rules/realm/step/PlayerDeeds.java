package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMoved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ClaimGained;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Loss;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.world.PlayerDeed;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Players' deeds read into the season (docs/exile-ai.md § Deeds, #1662), first thing in {@link Vitals}, so the rest
 * of the turn sees them as it sees any death, move or claim: a slain holder's titles pass in {@code SUCCESSION}, a slain
 * heir is passed over there, a returned heirloom is its house's again, a backed claim is a degree stronger when wars
 * are weighed. Nothing here rolls a die, so a season without deeds turns exactly as before.
 */
final class PlayerDeeds {
    private PlayerDeeds() {
    }

    /** Emits each deed's event; returns the people slain, whom the rest of {@code VITALS} counts as dying. */
    static Set<Integer> run(Ctx x) {
        Index ix = x.ix;
        Set<Integer> slain = new HashSet<>();
        Set<Integer> moved = new HashSet<>();
        for (PlayerDeed d : ix.w.deeds()) {
            switch (d.kind()) {
                case SLAIN -> slay(x, new PersonId(d.subject()), slain);
                case RETURNED, KEPT, LAID -> { if (moved.add(d.subject())) move(x, d); }
                case BACKED -> back(x, new HouseId(d.subject()), new HoldingId(d.other()));
            }
        }
        return slain;
    }

    /** A figure slain by a player's hand dies by the sword, buried as any of their rank. Seated players never are. */
    private static void slay(Ctx x, PersonId id, Set<Integer> slain) {
        Index ix = x.ix;
        Person p = ix.person(id);
        if (p == null || !p.alive() || ix.seated(id) || !slain.add(id.v())) return;
        boolean holds = !ix.heldBy(id).isEmpty();
        Head head = x.head(holds ? 45 : 20, Vitals.home(ix, p.house()), id.v(), p.house().v());
        x.emit(new PersonDied(holds ? Vitals.crypt(x, p.house(), head) : Vitals.lodged(ix, p.house(), head), id,
                Death.WAR));
    }

    private static void move(Ctx x, PlayerDeed d) {
        Index ix = x.ix;
        Optional<Artifact> found = ix.s.artifacts().stream().filter(a -> a.id().v() == d.subject()).findFirst();
        if (found.isEmpty()) return;
        Artifact a = found.get();
        boolean laid = d.kind() == PlayerDeed.Kind.LAID;
        Optional<HouseId> to = laid ? Optional.empty() : living(ix, d.other());
        Optional<LandId> lostAt = laid && ix.w.lands().stream().anyMatch(l -> l.id().v() == d.other())
                ? Optional.of(new LandId(d.other())) : Optional.empty();
        if (d.kind() == PlayerDeed.Kind.RETURNED && to.isEmpty() || laid && lostAt.isEmpty()) return;
        if (a.holder().equals(to) && lostAt.isEmpty()) return;
        Loss how = d.kind() == PlayerDeed.Kind.KEPT ? Loss.STOLEN : Loss.SURRENDERED;
        LandId where = lostAt.or(() -> to.map(h -> Vitals.home(ix, h))).orElse(LandId.NONE);
        long by = to.map(HouseId::v).orElse(PlayerDeed.NONE);
        x.emit(new ArtifactMoved(x.head(40, where, a.id().v(), by), a.id(), to, lostAt, how));
    }

    private static Optional<HouseId> living(Index ix, int house) {
        if (house == PlayerDeed.NONE) return Optional.empty();
        House h = ix.house(new HouseId(house));
        return h != null && h.living() ? Optional.of(h.id()) : Optional.empty();
    }

    /** A claim players backed gains a degree, up to the strongest; a house with no claim there has nothing to back. */
    private static void back(Ctx x, HouseId house, HoldingId on) {
        Index ix = x.ix;
        Holding h = ix.holding(on);
        if (h == null) return;
        List<Claim> held = ix.s.claims().stream().filter(c -> c.house().equals(house) && c.on().equals(on)).toList();
        Optional<Claim> best = held.stream().max((a, b) -> Integer.compare(a.strength(), b.strength()));
        if (best.isEmpty() || best.get().strength() >= 3) return;
        Claim c = best.get();
        Head head = x.head(25, ix.seat(h), house.v(), on.v());
        x.emit(new ClaimGained(head, new Claim(house, on, c.kind(), c.strength() + 1, c.sinceTurn(), c.cause())));
    }
}
