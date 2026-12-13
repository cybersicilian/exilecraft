package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_frontier.boss.Tethers;
import com.cybersicilian.exile_frontier.foundry.FoundryStone;
import com.cybersicilian.exile_tinkers.modifier.Unbinding;

/** The only class that names Exile Frontier types; loaded only when Frontier is present. */
final class FrontierCompat {
    private FrontierCompat() {
    }

    static void registerBreaker() {
        FoundryStone.registerBreaker(FoundryBreakers::isBreaker);
    }

    /** The Matriarch's strand pegs aren't living, so Frontier asks Tinkers which tools unbind (#2050). */
    static void registerUnbinder() {
        Tethers.registerUnbinder(Unbinding::on);
    }
}
