package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TradeNetwork;
import com.cybersicilian.exile_command.net.TradeNetwork.Row;
import java.util.Optional;

/** A reserve changes what the town is allowed to send. It never orders a purchase. */
final class TradeReserve {
    static final int STEP = 16;

    private TradeReserve() {}

    static boolean uncovered(Row row) { return row.reserve() > Math.max(row.target(), row.keep()); }

    static Optional<TradeNetwork.Order> proposal(Row row, MarketGrid.Action action, boolean shift,
                                                  boolean allowed, boolean waiting) {
        if (!allowed || waiting || row.good().isEmpty()) return Optional.empty();
        int keep = row.keep(), all = TradeNetwork.KEEP_ALL;
        int next = switch (action) {
            case RAISE -> shift ? all : Math.min(all, keep + STEP);
            case LOWER -> shift || keep >= all ? 0 : Math.max(0, keep - STEP);
            case COVER -> uncovered(row) ? Math.min(all, row.reserve()) : keep;
            default -> keep;
        };
        return next == keep ? Optional.empty() : Optional.of(new TradeNetwork.Order(row.good(), next, keep));
    }
}
