package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMoved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.GrudgeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.GrudgeSworn;
import com.cybersicilian.exile.rules.realm.history.Lineage;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.ArtifactId;
import com.cybersicilian.exile.rules.realm.model.Ids.BeastId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The ledger as the director reads it: the realm state at the end of the history, the world it ran on and the events
 * it told, with the lookups casting needs. Read only; everything a questline names must resolve here.
 */
public final class StoryWorld {
    /** The history runs four turns (seasons) a year. */
    public static final int TURNS_A_YEAR = 4;
    public final RealmState s;
    public final WorldView w;
    public final TurnConfig c;
    public final Index ix;
    private final List<RealmEvent> history;
    private final Map<Long, RealmEvent> events = new HashMap<>();
    private final Map<Integer, Land> lands = new HashMap<>();
    private final Map<Integer, TownView> towns = new HashMap<>();
    private final Map<Integer, War> wars = new HashMap<>();
    private final Map<Integer, Artifact> artifacts = new HashMap<>();
    private final Map<Integer, Beast> beasts = new HashMap<>();
    private final Map<Integer, List<HouseId>> holders = new HashMap<>();
    private final Map<Integer, ArtifactMoved> lastMove = new HashMap<>();
    private final Map<Integer, Lineage> folded = new HashMap<>();
    private final List<Grudge> wrongs = new ArrayList<>();

    public StoryWorld(RealmState s, WorldView w, TurnConfig c, List<RealmEvent> history) {
        this.s = s;
        this.w = w;
        this.c = c;
        this.ix = new Index(s, w, Geo.of(w.lands()), c);
        this.history = List.copyOf(history);
        w.lands().forEach(l -> lands.put(l.id().v(), l));
        w.towns().forEach(t -> towns.put(t.id().v(), t));
        s.wars().forEach(x -> wars.put(x.id().v(), x));
        s.artifacts().forEach(a -> artifacts.put(a.id().v(), a));
        s.beasts().forEach(b -> beasts.put(b.id().v(), b));
        s.lineages().forEach(l -> folded.put(l.id().v(), l));
        Map<Integer, Grudge> live = new HashMap<>();
        s.grudges().forEach(g -> live.put(g.id().v(), g));
        Set<Integer> settled = new HashSet<>();
        List<Grudge> sworn = new ArrayList<>();
        for (RealmEvent e : this.history) {
            events.put(e.id(), e);
            if (e instanceof GrudgeSworn g) sworn.add(g.grudge());
            if (e instanceof GrudgeSettled g) settled.add(g.grudge().v());
            if (e instanceof ArtifactMade m) {
                m.artifact().holder().ifPresent(h -> held(m.artifact().id(), h));
            } else if (e instanceof ArtifactMoved m) {
                lastMove.put(m.artifact().v(), m);
                m.to().ifPresent(h -> held(m.artifact(), h));
            }
        }
        for (Grudge g : sworn) if (!settled.contains(g.id().v())) wrongs.add(live.getOrDefault(g.id().v(), g));
    }

    private void held(ArtifactId a, HouseId h) {
        List<HouseId> l = holders.computeIfAbsent(a.v(), k -> new ArrayList<>());
        if (l.isEmpty() || !l.get(l.size() - 1).equals(h)) l.add(h);
    }

    public List<RealmEvent> history() { return history; }

    public int turn() { return s.turn(); }

    public Optional<RealmEvent> event(long id) { return Optional.ofNullable(events.get(id)); }

    public <T extends RealmEvent> Optional<T> event(long id, Class<T> kind) {
        return event(id).filter(kind::isInstance).map(kind::cast);
    }

    public Optional<Land> land(LandId id) { return Optional.ofNullable(lands.get(id.v())); }

    public Optional<TownView> town(TownId id) { return Optional.ofNullable(towns.get(id.v())); }

    /** The houses that held an artifact, in order, from the events the history told. */
    public List<HouseId> holders(ArtifactId a) { return holders.getOrDefault(a.v(), List.of()); }

    /**
     * Every wrong the history swore that was never settled, as it stands now (the live grudge, passed to an heir and
     * cooled, where the realm still holds it). A faded grudge no longer moves a house's politics, but the story
     * remembers it: the killer still lives, the sacked town still stands.
     */
    public List<Grudge> wrongs() { return wrongs; }

    public Optional<ArtifactMoved> lastMove(ArtifactId a) { return Optional.ofNullable(lastMove.get(a.v())); }

    public boolean living(HouseId h) {
        House x = ix.house(h);
        return x != null && x.living();
    }

    /** A living house's ruler, if it has one. */
    public Optional<Person> ruler(HouseId h) {
        return living(h) ? ix.ruler(h).filter(Person::alive) : Optional.empty();
    }

    /** A person still in the realm's list (living or lately dead); long-dead ones are folded into the lineage. */
    public Optional<Person> person(PersonId id) { return Optional.ofNullable(ix.person(id)); }

    public Optional<Lineage> lineage(PersonId id) { return Optional.ofNullable(folded.get(id.v())); }

    public Optional<HouseId> houseOf(PersonId id) {
        return person(id).map(Person::house).or(() -> lineage(id).map(Lineage::house));
    }

    public boolean alive(PersonId id) { return person(id).filter(Person::alive).isPresent(); }

    /** True when a turn falls within the last {@code years} of the history. */
    public boolean within(int turn, int years) { return turn >= s.turn() - years * TURNS_A_YEAR; }

    /** How recent a turn is in this history, 0 (its first season) to 20 (its last). */
    public int recency(int turn) { return s.turn() <= 0 ? 0 : Math.max(0, Math.min(20, 20 * turn / s.turn())); }

    /** Where a house sits: its realm's seat, else nowhere. */
    public LandId home(HouseId h) {
        return ix.realm(h).map(ix::seat).orElse(LandId.NONE);
    }

    public Optional<TownView> seatTown(HouseId h) {
        return ix.realm(h).flatMap(ix::seatTown);
    }

    public Optional<Ref.LandRef> at(HouseId h) {
        LandId l = home(h);
        return lands.containsKey(l.v()) ? Optional.of(Ref.of(l)) : Optional.empty();
    }

    public Optional<Ref.LandRef> at(LandId l) {
        return lands.containsKey(l.v()) ? Optional.of(Ref.of(l)) : Optional.empty();
    }

    /** True when the ledger holds what the ref points at. */
    public boolean resolves(Ref r) {
        return switch (r) {
            case Ref.PersonRef p -> houseOf(p.id()).isPresent();
            case Ref.HouseRef h -> ix.house(h.id()) != null;
            case Ref.HoldingRef h -> ix.holding(h.id()) != null;
            case Ref.LandRef l -> lands.containsKey(l.v());
            case Ref.TownRef t -> towns.containsKey(t.v());
            case Ref.ArtifactRef a -> artifacts.containsKey(a.v());
            case Ref.WarRef x -> wars.containsKey(x.v());
            case Ref.SiteRef x -> site(x.id()).isPresent();
            case Ref.BeastRef x -> beasts.containsKey(x.v());
        };
    }

    /** True for a living person or house; anything else that resolves is there. */
    public boolean alive(Ref r) {
        return switch (r) {
            case Ref.PersonRef p -> alive(p.id());
            case Ref.HouseRef h -> resolves(h) && living(h.id());
            case Ref.BeastRef b -> beast(b.id()).filter(Beast::alive).isPresent();
            default -> resolves(r);
        };
    }

    public Optional<Artifact> artifact(ArtifactId id) { return Optional.ofNullable(artifacts.get(id.v())); }

    public Optional<War> war(int id) { return Optional.ofNullable(wars.get(id)); }

    /** A place the history made, standing or fallen. */
    public Optional<Site> site(SiteId id) { return Optional.ofNullable(ix.sites().get(id)); }

    public Optional<Beast> beast(BeastId id) { return Optional.ofNullable(beasts.get(id.v())); }

    /** The land a ref lies in, where it has one: a person's or house's seat, a title's seat, an heirloom's resting
     * place or its holder's seat, a war's goal, a site's land, a beast's lair. */
    public Optional<LandId> landOf(Ref r) {
        LandId l = switch (r) {
            case Ref.PersonRef p -> houseOf(p.id()).map(this::home).orElse(LandId.NONE);
            case Ref.HouseRef h -> home(h.id());
            case Ref.HoldingRef h -> ix.seat(ix.holding(h.id()));
            case Ref.LandRef x -> x.id();
            case Ref.TownRef t -> towns.get(t.v()).land();
            case Ref.ArtifactRef a -> {
                Artifact x = artifacts.get(a.v());
                yield x.lostAt().orElseGet(() -> x.holder().map(this::home).orElse(LandId.NONE));
            }
            case Ref.WarRef x -> ix.seat(ix.holding(wars.get(x.v()).goal()));
            case Ref.SiteRef x -> site(x.id()).map(Site::land).orElse(LandId.NONE);
            case Ref.BeastRef x -> beast(x.id()).map(Beast::land).orElse(LandId.NONE);
        };
        return lands.containsKey(l.v()) ? Optional.of(l) : Optional.empty();
    }

    public Optional<Holding> realm(HouseId h) { return ix.realm(h); }
}
