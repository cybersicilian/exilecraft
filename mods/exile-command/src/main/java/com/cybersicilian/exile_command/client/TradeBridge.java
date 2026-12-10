package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.TradeNetwork;

/** Hands the server's trade book to the trade page, from the network package (#1926). */
public final class TradeBridge {
    private TradeBridge() {}

    public static void received(TradeNetwork.Book msg) {
        TradePage.received(msg);
    }
}
