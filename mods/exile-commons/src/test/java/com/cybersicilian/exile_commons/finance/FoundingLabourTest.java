package com.cybersicilian.exile_commons.finance;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Workforce;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The same fed household and two funded shifts, before and after a release from town work. */
class FoundingLabourTest {
    private static long paid(Settlement town) {
        Exchange market = new Exchange();
        market.day = 10;
        for (int i = 0; i < 2; i++) {
            var owner = "n-baker-" + i;
            market.change(owner, Exchange.CASH, 37);
            market.found(owner, Exchange.Trade.SHOP, 18);
        }
        MarketDay day = new MarketDay(market);
        day.local = true;
        day.treasury = 100;
        day.stock.putAll(Map.of("produce", 2L, "meals", 0L));
        day.prices.putAll(Map.of("produce", 4L, "meals", 8L));
        var p = town.people.getFirst();
        String id = "n" + p.id;
        day.people.add(new MarketDay.Resident(id, 0, 2, 40, true, "cook", 0));
        if (Workforce.committed(town, p)) day.onDuty.add(id);
        long start = market.census() + day.treasury;
        day.run(new MarketDay.Conditions(11, 90, false, false, 1, 42));
        assertEquals(start, market.census() + day.treasury + day.purses.values().stream().mapToLong(Long::longValue).sum());
        market.audit();
        return day.purses.getOrDefault(id, 0L);
    }

    @Test void onlyAFreeHandCanEarnTheWinningBid() {
        var town = new Settlement(new UUID(4, 2), "Whitecliff", 0);
        var id = new UUID(7, 2);
        assertTrue(town.crew.admit(town, id, 1, town.crew.revision()));
        assertEquals(0, paid(town));
        assertTrue(town.crew.setActive(false, town.crew.revision()));
        assertTrue(paid(town) >= 2);
        town.jobs.pin(id, "farmer");
        assertEquals(0, paid(town));
        town.jobs.pin(id, "");
        assertTrue(paid(town) >= 2);
    }
}
