package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.RingPrices;
import org.junit.jupiter.api.Test;

/** Town prices by ring (Ian's Q6, 2026-12-16): Wake 1, Settling 1.5, Frontier 3, Hardlands 8, Outlands 20. */
class RingPricesTest {
    @Test
    void theLadder() {
        assertEquals(1.0, RingPrices.factor("wake"));
        assertEquals(1.5, RingPrices.factor("settling"));
        assertEquals(3.0, RingPrices.factor("frontier"));
        assertEquals(8.0, RingPrices.factor("hardlands"));
        assertEquals(20.0, RingPrices.factor("outlands"));
        assertEquals(20.0, RingPrices.factor("default"));
        assertEquals(1.0, RingPrices.factor(null), "no ring: no factor");
        assertEquals(1.0, RingPrices.factor("nowhere"), "an unknown ring: no factor");
    }

    @Test
    void aMarketsLevelIsTheServersTimesItsRing() {
        Market market = new Market(0);
        double server = Market.priceLevel();
        assertEquals(server, market.level(), 1e-9, "a market starts at the server's level");
        market.setRingFactor(RingPrices.factor("frontier"));
        assertEquals(server * 3, market.level(), 1e-9);
        market.setRingFactor(Double.NaN);
        assertEquals(server, market.level(), 1e-9, "a bad factor falls back to 1");
    }
}
