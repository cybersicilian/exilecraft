package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Ledger;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import java.util.Optional;
import com.cybersicilian.exile.rules.realm.step.Ctx;
import com.cybersicilian.exile.rules.realm.step.Purses;
import com.cybersicilian.exile.rules.realm.step.Step;
import com.cybersicilian.exile.rules.realm.step.Telling;
import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import java.util.HashSet;
import java.util.Set;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.ArrayList;
import java.util.List;

/**
 * The seasonal world turn: one pure function, snapshot in, events out. No I/O, clock, {@code Random} or statics;
 * all chance is {@code Dice}'s counter hash. Steps run in fixed order, each reading a frozen copy of the state as the
 * previous steps left it, so {@code Apply.fold(s, events).equals(next)} by construction. Live play runs one turn per
 * 8-day season; history runs four a year.
 */
public final class WorldTurn {
    private WorldTurn() {
    }

    public static TurnResult run(RealmState s, WorldView w, TurnConfig c) {
        return run(s, w, c, Geo.of(w.lands()));
    }

    /** The same, reusing a hop table built for this world's lands (history does, as the land never changes). */
    public static TurnResult run(RealmState s, WorldView w, TurnConfig c, Geo geo) {
        Ledger led = Ledger.of(s);
        RealmState cur = s;
        List<RealmEvent> all = new ArrayList<>();
        Index ix = new Index(cur, w, geo, c);
        long next = s.nextId();
        Purses purses = new Purses();
        // Resolve player deaths before vitals and succession, folding them like every other realm event.
        Ctx deeds = new Ctx(ix, Step.VITALS, all, next, purses);
        Set<Deed> seen = new HashSet<>();
        Set<Ref> slain = new HashSet<>();
        Set<Ref> movedArtifacts = new HashSet<>();
        Set<String> backedClaims = new HashSet<>();
        for (Deed deed : w.deeds()) {
            if (!seen.add(deed)) continue;
            if (deed.kind() == Deed.Kind.FIGURE_SLAIN && deed.subject() instanceof Ref.PersonRef ref) {
                Person person = ix.person(ref.id());
                if (person == null || !person.alive() || !slain.add(ref)) continue;
                LandId land = ix.realm(person.house()).map(ix::seat).orElse(LandId.NONE);
                deeds.emit(new RealmEvent.PersonDied(deeds.head(30, land, person.id().v()), person.id(),
                        RealmEvent.Death.MURDER));
            } else if (deed.kind() == Deed.Kind.ARTIFACT_RETURNED
                    && deed.subject() instanceof Ref.ArtifactRef ref && deed.object().isPresent()) {
                Optional<HouseId> recipient = houseOf(ix, deed.object().get());
                Artifact artifact = cur.artifacts().stream().filter(a -> a.id().equals(ref.id())).findFirst().orElse(null);
                if (recipient.isEmpty() || artifact == null || artifact.holder().equals(recipient)
                        || !movedArtifacts.add(ref)) continue;
                LandId land = ix.realm(recipient.get()).map(ix::seat).orElse(LandId.NONE);
                deeds.emit(new RealmEvent.ArtifactMoved(deeds.head(30, land, ref.v(), recipient.get().v()),
                        ref.id(), recipient, Optional.empty(), RealmEvent.Loss.SURRENDERED));
            } else if ((deed.kind() == Deed.Kind.CLAIM_BACKED || deed.kind() == Deed.Kind.CLAIM_PROVEN)
                    && deed.object().orElse(null) instanceof Ref.HoldingRef target) {
                Optional<HouseId> claimant = houseOf(ix, deed.subject());
                if (claimant.isEmpty() || ix.holding(target.id()) == null
                        || !backedClaims.add(claimant.get().v() + ":" + target.v())) continue;
                Claim claim = cur.claims().stream().filter(cl -> cl.house().equals(claimant.get())
                        && cl.on().equals(target.id())).max(java.util.Comparator.comparingInt(Claim::strength)
                        .thenComparing(Claim::kind)).orElse(null);
                if (claim != null && claim.strength() < 3) deeds.claim(claim.house(), claim.on(), claim.kind(),
                        claim.strength() + 1, claim.cause());
            }
        }
        next = deeds.nextId();
        for (RealmEvent e : deeds.events()) led.apply(e);
        all.addAll(deeds.events());
        if (!deeds.events().isEmpty()) {
            cur = led.state();
            ix = new Index(cur, w, geo, c);
        }
        for (Step step : Step.values()) {
            Ctx x = new Ctx(ix, step, all, next, purses);
            step.run(x);
            next = x.nextId();
            for (RealmEvent e : x.events()) led.apply(e);
            all.addAll(x.events());
            if (x.events().stream().anyMatch(WorldTurn::changesState)) {
                cur = led.state();
                ix = new Index(cur, w, geo, c);
            }
        }
        all = Telling.budget(ix, all);
        led.finish();
        return new TurnResult(s.turn(), c.hash(), led.state(), all);
    }

    private static Optional<HouseId> houseOf(Index ix, Ref ref) {
        if (ref instanceof Ref.HouseRef h && ix.house(h.id()) != null) return Optional.of(h.id());
        if (ref instanceof Ref.PersonRef p) {
            Person person = ix.person(p.id());
            if (person != null) return Optional.of(person.house());
        }
        return Optional.empty();
    }

    /** Whether folding the event changes the state (a step that emits only news reuses the frozen index). */
    private static boolean changesState(RealmEvent e) {
        return !(e instanceof RealmEvent.TitheMoved || e instanceof RealmEvent.FactionFormed
                || e instanceof RealmEvent.DemandRefused || e instanceof RealmEvent.Witnessed);
    }
}
