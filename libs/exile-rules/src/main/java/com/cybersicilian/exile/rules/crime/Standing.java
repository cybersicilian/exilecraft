package com.cybersicilian.exile.rules.crime;

import java.util.Objects;
import java.util.UUID;

/**
 * How one player stands with one holding's law (docs/crime/README.md): their heat, its band, and what it costs to
 * settle. Built by {@link Heat#standing}. Pure.
 *
 * @param town            the holding (a settlement's id)
 * @param player          the offender (a character id, {@code Characters.id})
 * @param heat            points of heat now
 * @param band            what the watch does about it
 * @param bountyCopper    the bounty on the town's board
 * @param fineCopper      what a guard asks to settle it now
 * @param sentenceSeconds real seconds in a cell to serve it off
 */
public record Standing(UUID town, UUID player, int heat, Heat.Band band, long bountyCopper, long fineCopper,
                       int sentenceSeconds) {
    public Standing {
        Objects.requireNonNull(town, "town");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(band, "band");
    }

    public static Standing clean(UUID town, UUID player) {
        return new Standing(town, player, 0, Heat.Band.CLEAN, 0, 0, 0);
    }

    public boolean clean() {
        return band == Heat.Band.CLEAN;
    }
}
