package com.cybersicilian.exile_commons.economy.trade;

import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Book;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Lot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Alternatives at the quoted first prices. Different routes may compete for the same stock or treasury. */
public final class TradeRoutes {
    private TradeRoutes() {}

    public record Route<T>(T from, T to, long units, long cost, long proceeds) {
        public long gross() { return proceeds - cost; }
    }

    /** Best supplier for each destination. Both sides must take whole lots with no leftovers. */
    public static <T> List<Route<T>> best(List<T> towns, Function<T, Book> prices) {
        List<Route<T>> routes = new ArrayList<>();
        for (T to : towns) {
            Lot bid = prices.apply(to).sell();
            if (bid == null) continue;
            Route<T> best = null;
            for (T from : towns) {
                if (from == to) continue;
                Lot ask = prices.apply(from).buy();
                if (ask == null) continue;
                long bundle = (long) ask.units() / gcd(ask.units(), bid.units()) * bid.units();
                long units = Math.min(ask.volume(), bid.volume()) / bundle * bundle;
                if (units == 0 || units / ask.units() > Long.MAX_VALUE / ask.price()
                        || units / bid.units() > Long.MAX_VALUE / bid.price()) continue;
                long cost = units / ask.units() * ask.price();
                long proceeds = units / bid.units() * bid.price();
                if (proceeds > cost && (best == null || proceeds - cost > best.gross()))
                    best = new Route<>(from, to, units, cost, proceeds);
            }
            if (best != null) routes.add(best);
        }
        routes.sort(Comparator.comparingLong(Route<T>::gross).reversed());
        return List.copyOf(routes);
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }
}
