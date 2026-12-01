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
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    public Head head(int salience, LandId where, List<Cause> causes, long... figures) {
        List<Long> f = new ArrayList<>(figures.length);
        for (long x : figures) f.add(x);
        return new Head(next++, turn, causes, where, f, salience);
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
        return e;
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

    /** A seeded given name from the people's stock, for a person born or raised this season. */
    public String given(Culture cu, long subject) {
        return cu.names().givenAt(pick(subject, 8, Math.max(1, cu.names().given().size())));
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
