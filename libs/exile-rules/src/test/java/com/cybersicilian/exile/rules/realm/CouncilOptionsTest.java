package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.model.CompanyHouse;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.step.CouncilOptions;
import com.cybersicilian.exile.rules.realm.step.CouncilResults;
import com.cybersicilian.exile.rules.realm.step.Ctx;
import com.cybersicilian.exile.rules.realm.step.Purses;
import com.cybersicilian.exile.rules.realm.step.Step;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static com.cybersicilian.exile.rules.realm.RealmFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class CouncilOptionsTest {
    @Test void landlessOathGrantsTheNonCapitalBaronyAndRecordsIt() { swear(true); }
    @Test void freeOathChangesTheLiegeAndRecordsIt() { swear(false); }

    /** A fixed capital, a directly held neighbouring barony and a player house. Neither branch can skip. */
    private static void swear(boolean landless) {
        Hand h = new Hand(config(1), 3);
        var duke = h.adult(h.house(SETTLER));
        var mine = h.house(SETTLER);
        var me = h.adult(mine);
        h.houses.replaceAll(x -> x.id().equals(mine) ? new House(mine, x.culture(), x.nameKey(), 1, true, 0, 0) : x);
        Holding duchy = h.duchy(duke);
        Holding capital = h.barony(0, duke, duchy, 0, 0);
        Holding subject = landless ? h.barony(1, duke, duchy, 0, 0) : h.barony(1, me, null, 0, 0);
        h.town(0, 30);
        h.town(1, 5);
        var s = h.state();
        var st = new RealmState(s.version(), s.turn(), s.nextId(), s.holdings(), s.houses(), s.people(), s.lineages(),
                s.claims(), s.grudges(), s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(), s.beasts(), s.plots(),
                s.deJure(), List.of(new Seat("one", me.id())), List.of(new CompanyHouse("house", mine)));
        var seat = Optional.of(new LandId(1));
        var cv = new CompanyView("house", seat, List.of(new CompanyView.Member("one", me.sex(), true)));
        var o = new PlayerOrder(mine, PlayerOrder.Kind.SWEAR, duchy.id().v());
        var w = new WorldView(h.lands, h.towns, h.ties, List.of(), List.of(), List.of(o), List.of(cv));
        Index ix = new Index(st, w, Geo.of(h.lands), h.config);
        var options = new CouncilOptions(ix, mine, seat, Optional.of(me.id()));
        assertTrue(options.oath(capital).isEmpty());
        if (landless) {
            assertTrue(new CouncilOptions(ix, mine, Optional.of(new LandId(0)), Optional.of(me.id())).oath(duchy).isEmpty());
            assertTrue(new CouncilOptions(ix, mine, seat, Optional.empty()).oath(duchy).isEmpty());
        }
        var preview = options.oath(duchy).orElseThrow();
        assertEquals(landless, preview.grant());
        assertEquals(subject, preview.subject());
        Ctx court = new Ctx(ix, Step.COURT, List.of(), st.nextId(), new Purses());
        Step.COURT.run(court);
        RealmState after = Apply.fold(st, court.events());
        Holding actual = after.holdings().stream().filter(g -> subject.id().equals(g.id())).findFirst().orElseThrow();
        assertEquals(Optional.of(me.id()), actual.holder());
        assertEquals(Optional.of(duchy.id()), actual.liege());
        assertEquals(preview.tithePermille(), actual.titheRatePermille());
        var result = new CouncilResults(after, court.events());
        assertTrue(result.recorded(o));
        assertFalse(result.recorded(new PlayerOrder(mine, PlayerOrder.Kind.SWEAR, capital.id().v())));
        assertFalse(new CouncilResults(after, List.of()).recorded(o));
    }
}
