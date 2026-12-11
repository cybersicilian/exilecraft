package com.cybersicilian.exile_legends.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.calendar.Reckoning;
import com.cybersicilian.exile.rules.calendar.Reckonings;
import com.cybersicilian.exile.rules.sky.LocalSeason;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SeasonStoresTest {
    static final CommodityRegistry GOODS = CommodityRegistry.defaults();
    static final Reckoning R = Reckonings.FALL;

    @Test
    void theStoresRunOutInTheMonthTheirDaysReach() {
        int salting = R.monthIndex("salting");
        LocalSeason here = LocalSeason.at(salting * 14 + 4, 45);
        assertEquals(salting, SeasonStores.lastMonth(here, 5, R));
        assertEquals(R.monthIndex("frost"), SeasonStores.lastMonth(here, 10, R));
        assertEquals(R.monthIndex("longnight"), SeasonStores.lastMonth(here, 24, R));
        assertEquals(R.monthIndex("thaw"), SeasonStores.lastMonth(here, 52, R), "the year wraps");
    }

    @Test
    void foodDaysCountEveryFoodAtOneAHead() {
        Settlement s = new Settlement(UUID.randomUUID(), "Saltmarsh", 0);
        for (int i = 0; i < 4; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        s.market.setStock("grain", 20);
        s.market.setStock("meat", 20);
        s.market.setStock("timber", 500);
        assertEquals(10, SeasonStores.foodDays(s, GOODS), 1e-9);
    }

    @Test
    void grainIsDearUnderHalfWhatATownWants() {
        Settlement s = new Settlement(UUID.randomUUID(), "Saltmarsh", 0);
        for (int i = 0; i < 8; i++) s.people.add(new Townsperson(UUID.randomUUID(), null));
        var grain = GOODS.require("grain");
        double target = s.target(grain);
        s.market.setStock("grain", target * 0.4);
        assertTrue(SeasonStores.dear(s, grain));
        s.market.setStock("grain", target * 0.6);
        assertFalse(SeasonStores.dear(s, grain));
    }
}
