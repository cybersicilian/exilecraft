package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_frontier.foundry.FoundryStone;

/** The only class that names Exile Frontier types; loaded only when Frontier is present. */
final class FrontierCompat {
    private FrontierCompat() {
    }

    static void registerBreaker() {
        FoundryStone.registerBreaker(FoundryBreakers::isBreaker);
    }
}
