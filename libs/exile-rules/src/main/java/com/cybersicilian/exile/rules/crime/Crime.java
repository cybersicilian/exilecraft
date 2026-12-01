package com.cybersicilian.exile.rules.crime;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One unlawful act, as a mod reports it (docs/realms.md § R10).
 *
 * @param kind        what was done
 * @param offender    who did it (a player or any entity's UUID)
 * @param victim      the person or owner wronged (a townsperson, a settlement, a house), when there is one
 * @param valueCopper what was taken or broken, in copper (garnet beads) at the local price (0 when nothing was)
 */
public record Crime(CrimeKind kind, UUID offender, Optional<UUID> victim, long valueCopper) {
    public Crime {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(offender, "offender");
        Objects.requireNonNull(victim, "victim");
        if (valueCopper < 0) throw new IllegalArgumentException("valueCopper < 0");
    }

    public static Crime of(CrimeKind kind, UUID offender, UUID victim, long valueCopper) {
        return new Crime(kind, offender, Optional.ofNullable(victim), valueCopper);
    }
}
