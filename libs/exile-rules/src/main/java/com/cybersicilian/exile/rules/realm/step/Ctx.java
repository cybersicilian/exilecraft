package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.Tuning;
import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Relations;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ClaimGained;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.GrudgeSworn;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteMade;
import com.cybersicilian.exile.rules.realm.history.Lineage;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One step's view of the season: the frozen state's index, the config, an id counter continuing from
 * {@code nextId}, the events earlier steps emitted this turn, and the step's own output.
 */
public final class Ctx {
    public final Index ix;
    public final Step step;
    public final int turn;
    public final TurnConfig c;
    public final Tuning t;
    public final List<RealmEvent> prior;
    private final Purses purses;
    private final List<RealmEvent> out = new ArrayList<>();
    private final Map<Integer, List<Name>> named = new HashMap<>();
    /** Sites this step made, which the frozen index has not seen. */
    private final List<Site> made = new ArrayList<>();
    /** Sites {@link #place} reserved, keyed by the head that will make them. */
    private final Map<Long, Due> due = new HashMap<>();
    private long next;

    /**
     * {@code next} is the first free id: the frozen state's, or past the ids earlier steps used on news alone.
     * {@code purses} is the season's, shared by every step, so money is priced from what earlier draws left.
     */
    public Ctx(Index ix, Step step, List<RealmEvent> prior, long next, Purses purses) {
        this.ix = ix;
        this.step = step;
        this.turn = ix.turn();
        this.c = ix.c;
        this.t = ix.c.tuning();
        this.prior = prior;
        this.purses = purses;
        this.next = Math.max(next, ix.s.nextId());
    }

    /** What a town can still pay this season. */
    public long purse(TownView town) {
        return purses.left(town);
    }

    /** The first id this step left unused. */
    public long nextId() {
        return next;
    }

    public Relations rel() {
        return ix.rel();
    }

    public int newId() {
        return (int) next++;
    }

    /** A head at {@code where}, naming the settlement there (docs/lore-generation.md rule 3); steps that know a
     * closer place (the battlefield, the crypt) re-place it with {@link Head#at(Site)}. Nowhere names no site. */
    public Head head(int salience, LandId where, List<Cause> causes, long... figures) {
        List<Long> f = new ArrayList<>(figures.length);
        for (long x : figures) f.add(x);
        return new Head(next++, turn, causes, where, f, salience, Optional.empty(), dwelling(where).map(Site::id));
    }

    public Head head(int salience, LandId where, long... figures) {
        return head(salience, where, List.of(), figures);
    }

    /** Salience for an event about a holding of this rank: base + 10·rank. */
    public static int sal(int base, Rank r) {
        return base + 10 * r.ordinal();
    }

    public <E extends RealmEvent> E emit(E e) {
        out.add(e);
        purses.record(e);
        Due d = due.remove(e.id());
        if (d != null) site(d.id(), d.plan(), e.cause(), 0);
        return e;
    }

    /** Where the land's events happen ({@link Site#dwelling()}), counting sites made earlier this step. */
    public Optional<Site> dwelling(LandId land) {
        if (land.equals(LandId.NONE)) return Optional.empty();
        for (int i = made.size() - 1; i >= 0; i--) if (made.get(i).land().equals(land) && made.get(i).dwelling() == 0) return Optional.of(made.get(i));
        return ix.sites().dwelling(land);
    }

    /** The site a plan names, counting ones made earlier this step. */
    public Optional<Site> find(Site.Plan p) {
        for (Site s : made) if (p.is(s)) return Optional.of(s);
        return ix.sites().find(p);
    }

    /**
     * Makes the site {@code id} names (from {@link #newId()}, so an event can name it before it exists) with its
     * SiteMade, caused by the event that made it: quiet ({@code salience} 0) when that event is told, louder when the
     * site is the deed itself.
     */
    public Site site(SiteId id, Site.Plan p, Cause cause, int salience, long... figures) {
        Site s = p.make(id, cause);
        emit(new SiteMade(head(salience, p.land(), List.of(cause), figures).at(s), s));
        made.add(s);
        return s;
    }

    /** Makes a site that is the deed itself (a road laid, a camp pitched): its SiteMade is the event that made it. */
    public Site deed(Site.Plan p, int salience, long... figures) {
        Head h = head(salience, p.land(), List.of(), figures);
        Site s = p.make(new SiteId(newId()), new Cause(h.id(), turn));
        emit(new SiteMade(h.at(s), s));
        made.add(s);
        return s;
    }

    /**
     * Places a head at the site the plan names: the one there, or a new one whose id is reserved now and which is made
     * when the event carrying this head is emitted (caused by it, so a site's first event is the one that made it).
     */
    public Head place(Site.Plan p, Head h) {
        Optional<Site> there = find(p);
        if (there.isPresent()) return h.at(there.get());
        SiteId id = new SiteId(newId());
        due.put(h.id(), new Due(id, p));
        return h.at(p.feature()).in(id);
    }

    private record Due(SiteId id, Site.Plan plan) {
    }

    public List<RealmEvent> events() {
        return out;
    }

    public double roll(long subject, int salt) {
        return Dice.roll(c.seed(), turn, step.ordinal(), subject, salt);
    }

    public int pick(long subject, int salt, int n) {
        return Dice.pick(c.seed(), turn, step.ordinal(), subject, salt, n);
    }

    /** A given name and which bearer of it in the house this is (1 the first). */
    public record Name(String given, int ordinal) {
    }

    /**
     * A name for someone born or raised into {@code house} this step: never one a living member bears (nor one given
     * earlier this step). A {@code regnal} name (a dead ancestor of the house) is taken first when one is free; else a
     * seeded name the house has never borne; else the next bearer of an old one. The ordinal counts the bearers.
     */
    public Name name(Culture cu, HouseId house, long subject, List<String> regnal) {
        List<Name> here = named.computeIfAbsent(house.v(), k -> new ArrayList<>());
        Set<String> living = new HashSet<>();
        ix.members(house).forEach(p -> living.add(p.given()));
        Map<String, Integer> borne = new HashMap<>();
        for (Person p : ix.s.people()) if (p.house().equals(house)) borne.merge(p.given(), p.ordinal(), Math::max);
        for (Lineage l : ix.s.lineages()) if (l.house().equals(house)) borne.merge(l.given(), l.ordinal(), Math::max);
        for (Name n : here) {
            living.add(n.given());
            borne.merge(n.given(), n.ordinal(), Math::max);
        }
        String g = regnal.stream().filter(r -> !living.contains(r)).findFirst().orElseGet(() -> cu.names()
                .givenFree(pick(subject, 8, Math.max(1, cu.names().given().size())), living, borne.keySet()));
        Name n = new Name(g, borne.getOrDefault(g, 0) + 1);
        here.add(n);
        return n;
    }

    public boolean player(HouseId h) {
        return ix.house(h).player();
    }

    public Optional<PlayerOrder> order(HouseId h, PlayerOrder.Kind kind) {
        return ix.w.orders().stream().filter(o -> o.house().equals(h) && o.kind() == kind).findFirst();
    }

    public GrudgeSworn grudge(HouseId holder, HouseId against, Grudge.Tag tag, int heat, Optional<PersonId> wronged,
                              Cause cause, LandId where) {
        Grudge g = new Grudge(new GrudgeId(newId()), holder, against, tag, heat, wronged, turn, cause);
        return emit(new GrudgeSworn(head(20, where, List.of(cause), holder.v(), against.v()), g));
    }

    /** A claim citing {@code cause}, or (null) citing the very event that records it. */
    public ClaimGained claim(HouseId house, HoldingId on, Claim.Kind kind, int strength, Cause cause) {
        Holding h = ix.holding(on);
        LandId where = h == null ? LandId.NONE : ix.seat(h);
        Head head = head(10, where, cause == null ? List.of() : List.of(cause), house.v(), on.v());
        Claim cl = new Claim(house, on, kind, strength, turn, cause == null ? new Cause(head.id(), turn) : cause);
        return emit(new ClaimGained(head, cl));
    }
}
