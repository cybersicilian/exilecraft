package com.cybersicilian.exile_legends.raids;

import java.util.Locale;

/**
 * What a raid band or an invasion marches on (docs/invasions-and-defense.md, {@code target}): the town's centre, or
 * the polluter, the strongest smoke source in the dirtiest chunk near the town (Exile Core's
 * {@code PollutionAccess.polluter}), as Factorio's attack groups go for what pollutes; or, for an invasion only, a
 * named machine ({@code block}, #1172: the Backlash's Harmonizer), lost with it; or, for the later rosters (#2978),
 * the town's stores (the Gleaning), the loudest block heard in town (the Hush) or the players themselves (Storm Night,
 * the Eclipse). No Minecraft types.
 */
public enum RaidTarget {
    CENTRE, POLLUTER, BLOCK,
    /** The nearest store round the centre with anything in it that isn't a strongbox; the next one once it is emptied. */
    STORES,
    /** The loudest block sound heard in town in the last few seconds (a bell, a machine), followed as it changes. */
    LOUDEST,
    /** Each invader goes for the player nearest it near the town. */
    PLAYERS;

    /** {@code "centre"}, {@code "polluter"}, {@code "block"}, {@code "stores"}, {@code "loudest"} or {@code "players"}. */
    public static RaidTarget parse(String s) {
        return valueOf(s.trim().toUpperCase(Locale.ROOT));
    }

    /** Whether only an invasion may march on it; a raid band goes for the centre or the polluter. */
    public boolean invasionOnly() {
        return this != CENTRE && this != POLLUTER;
    }
}
