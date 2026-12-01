package com.cybersicilian.exile_legends.raids;

import java.util.Locale;

/**
 * What a raid band or an invasion marches on (docs/invasions-and-defense.md, {@code target}): the town's centre, or
 * the polluter, the strongest smoke source in the dirtiest chunk near the town (Exile Core's
 * {@code PollutionAccess.polluter}), as Factorio's attack groups go for what pollutes; or, for an invasion only, a
 * named machine ({@code block}, #1172: the Backlash's Harmonizer), lost with it. No Minecraft types.
 */
public enum RaidTarget {
    CENTRE, POLLUTER, BLOCK;

    /** {@code "centre"} or {@code "polluter"}; throws {@link IllegalArgumentException} on anything else. */
    public static RaidTarget parse(String s) {
        return valueOf(s.trim().toUpperCase(Locale.ROOT));
    }
}
