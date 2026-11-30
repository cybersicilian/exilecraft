package com.cybersicilian.exile_scp.mutation;

import java.util.Locale;
import java.util.Optional;

/**
 * The fixed list of rule changes a mutation can make. Each is one plain effect, so a mutated form reads at a glance:
 * a specimen from a fungal world slows what comes near, one from a burning world shrugs off fire.
 */
public enum MutationRule {
    /** Bursts when it dies: a small blast that breaks no blocks. */
    BURSTS_ON_DEATH,
    /** Whatever strikes it in melee is shocked back. */
    SHOCKS_ON_CONTACT,
    /** Puffs a cloud that slows anything close that is not crouching. */
    SLOWS_NEARBY,
    /** Its bite or grip poisons. */
    POISONS_ON_HIT,
    /** Fire does nothing to it. */
    FIRE_IMMUNE,
    /** Fire hurts it twice as much. */
    FIRE_WEAK;

    /** The id used in mutation files: the name in lower case. */
    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static Optional<MutationRule> byId(String id) {
        for (MutationRule r : values()) if (r.id().equals(id)) return Optional.of(r);
        return Optional.empty();
    }
}
