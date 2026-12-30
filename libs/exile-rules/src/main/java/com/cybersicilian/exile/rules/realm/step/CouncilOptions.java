package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Diplomacy;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import java.util.List;
import java.util.Optional;

/**
 * Reads the same frozen record as the seasonal steps. Previews have no access to the live outbox or purses.
 * These are present conditions, not a promise that earlier steps in the next season will leave them unchanged.
 */
public final class CouncilOptions {
    public record Oath(Holding subject, boolean grant, int tithePermille) {}
    private final Index ix;
    private final HouseId house;
    private final Optional<LandId> seat;
    private final Optional<PersonId> leader;
    private final Ctx preview;

    public CouncilOptions(Index ix, HouseId house, Optional<LandId> seat, Optional<PersonId> leader) {
        this.ix = ix;
        this.house = house;
        this.seat = seat;
        this.leader = leader;
        this.preview = new Ctx(ix, Step.COURT, List.of(), ix.s.nextId(), new Purses());
    }

    /** Both the Court and the map table use this decision, including the exact title and income share. */
    static Optional<Oath> oath(Index ix, HouseId h, Holding n, LandId companySeat, boolean hasLeader) {
        Optional<HouseId> nh = n == null || n.liege().isPresent() ? Optional.empty() : ix.houseOf(n);
        if (nh.isEmpty() || nh.get().equals(h) || ix.rel().atWar(h, nh.get())) return Optional.empty();
        Optional<Holding> own = ix.realm(h);
        if (own.isPresent()) {
            Holding b = own.get();
            if (b.rank().compareTo(n.rank()) >= 0 || ix.geo.hops(ix.seat(b), ix.seat(n)) > ix.c.tuning().reachHops())
                return Optional.empty();
            return Optional.of(new Oath(b, false, Tithe.rateFor(ix, n, ix.culture(b.culture()))));
        }
        Holding g = companySeat == null ? null : ix.barony(companySeat).orElse(null);
        if (!hasLeader || g == null || ix.house(nh.get()).player() || g.liege().isEmpty()
                || !ix.top(g).id().equals(n.id()) || !g.holder().equals(n.holder()) || g.lands().contains(ix.seat(n)))
            return Optional.empty();
        return Optional.of(new Oath(g, true, Tithe.rateFor(ix, n, ix.culture(g.culture()))));
    }

    public Optional<Oath> oath(Holding to) {
        return oath(ix, house, to, seat.orElse(null), leader.isPresent());
    }

    public boolean canTreat(HouseId other) {
        return ix.realm(house).isPresent() && ix.realm(other).isPresent()
                && ix.rel().borders(house, other) && !ix.rel().atWar(house, other)
                && !ix.rel().embargoed(house, other) && ix.rel().pact(house, other, Pact.Kind.TRADE).isEmpty()
                && ix.rel().tie(house, other) >= Diplomacy.TRADE_ASKED_AT;
    }

    public boolean canForge(Holding on) {
        return ix.realm(house).map(ix::seat).or(() -> seat)
                .filter(home -> Claims.forgeable(preview, house, on, home)).isPresent();
    }

    public boolean canPress(Holding on) {
        return Forecast.pressable(ix, house).stream().anyMatch(p -> p.claim().on().equals(on.id()));
    }

    public boolean canPlot(PlayerOrder.Kind kind, int target) {
        return Court.canPlot(ix, house, leader.orElse(null), kind, target);
    }

    /** One effective instruction per decision. A second signatory must see the first order before spending. */
    public static boolean conflicts(PlayerOrder.Kind a, PlayerOrder.Kind b) {
        if (a == b) return true;
        return switch (a) {
            case DECLARE, HOLD_PEACE -> b == PlayerOrder.Kind.DECLARE || b == PlayerOrder.Kind.HOLD_PEACE;
            case GRANT, REFUSE -> b == PlayerOrder.Kind.GRANT || b == PlayerOrder.Kind.REFUSE;
            case MARRY, ACCEPT -> b == PlayerOrder.Kind.MARRY || b == PlayerOrder.Kind.ACCEPT;
            case SCHEME, STEAL, ABDUCT -> b == PlayerOrder.Kind.SCHEME || b == PlayerOrder.Kind.STEAL || b == PlayerOrder.Kind.ABDUCT;
            default -> false;
        };
    }
}
