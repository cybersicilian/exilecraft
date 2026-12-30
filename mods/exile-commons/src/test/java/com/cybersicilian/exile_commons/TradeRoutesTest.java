package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Book;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Lot;
import com.cybersicilian.exile_commons.economy.trade.TradeRoutes;
import java.util.List;
import org.junit.jupiter.api.Test;

class TradeRoutesTest {
    private record Town(String name, Book book) {}
    private static Town source(int units, long price, int lots) {
        return new Town("Mill", new Book(new Lot(units, price, lots), null));
    }
    private static Town buyer(int units, long price, int lots) {
        return new Town("Port", new Book(null, new Lot(units, price, lots)));
    }

    @Test void noCircularLossMakingOrPartialBundleRoutes() {
        var both = new Town("Fair", new Book(new Lot(1, 1, 1), new Lot(1, 10, 1)));
        assertTrue(TradeRoutes.best(List.of(both), Town::book).isEmpty());
        for (var destination : List.of(buyer(6, 40, 1), buyer(2, 4, 5), buyer(2, 3, 8))) {
            assertTrue(TradeRoutes.best(List.of(source(4, 8, 10), destination), Town::book).isEmpty());
        }
    }

    @Test void matchesWholeLotsOnBothSidesAndRanksByTotalGross() {
        var source = source(4, 8, 8);
        var buyer = buyer(6, 18, 5);
        var routes = TradeRoutes.best(List.of(source(4, 5, 3), buyer(1, 3, 10), source, buyer), Town::book);
        assertEquals(2, routes.size());
        var route = routes.getFirst();
        assertSame(source, route.from());
        assertSame(buyer, route.to());
        assertEquals(24, route.units());
        assertEquals(48, route.cost());
        assertEquals(72, route.proceeds());
        assertEquals(24, route.gross());
    }

    @Test void overflowCannotCreateAProfit() {
        assertTrue(TradeRoutes.best(List.of(source(1, Long.MAX_VALUE, 2), buyer(1, 8, 2)), Town::book).isEmpty());
        assertTrue(TradeRoutes.best(List.of(source(1, 1, 2), buyer(1, Long.MAX_VALUE, 2)), Town::book).isEmpty());
    }

    @Test void agreesWithExhaustiveSmallOrders() {
        for (int a = 1; a <= 10; a++) for (int b = 1; b <= 10; b++) {
            for (int supply = 1; supply <= 7; supply++) for (int demand = 1; demand <= 7; demand++) {
                int profit = 0;
                for (int i = 1; i <= supply; i++) for (int j = 1; j <= demand; j++)
                    if (i * a == j * b) profit = Math.max(profit, j * 13 - i * 7);
                var routes = TradeRoutes.best(List.of(source(a, 7, supply), buyer(b, 13, demand)), Town::book);
                assertEquals(profit, routes.isEmpty() ? 0L : routes.getFirst().gross());
            }
        }
    }
}
