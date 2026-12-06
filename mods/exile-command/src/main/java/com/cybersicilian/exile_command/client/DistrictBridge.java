package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.DistrictNetwork;

/** Hands the server's district book to the tray, from the network package (#2442). */
public final class DistrictBridge {
    private DistrictBridge() {}

    public static void received(DistrictNetwork.Book msg) {
        DistrictTray.received(msg);
    }
}
