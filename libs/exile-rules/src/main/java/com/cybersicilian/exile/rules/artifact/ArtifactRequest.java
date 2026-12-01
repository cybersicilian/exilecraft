package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.Scaling;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * What the world turn knows when an artifact is made, and what has happened to it since (docs/realms.md R9): the
 * inputs to {@link ArtifactGenerator#generate}. The same request always gives the same artifact.
 *
 * @param seed  the artifact's own seed (the world seed mixed with its maker and year, say)
 * @param form  the form, or empty to roll one from the seed
 * @param act   the act its era and ring put it in, 0 to 10; it is never stronger than that act's band
 * @param maker the named crafter who made it
 * @param house the house it was made for
 * @param year  when it was made, in years before the Wake (0 the Wake's year, negative after it)
 * @param life  what happened to it since, oldest first
 */
public record ArtifactRequest(long seed, Optional<ArtifactForm> form, int act, String maker, String house, int year,
                              List<LifeEvent> life) {
    public ArtifactRequest {
        Objects.requireNonNull(form);
        Objects.requireNonNull(maker);
        Objects.requireNonNull(house);
        if (act < 0 || act >= Scaling.ACT_BANDS.length) throw new IllegalArgumentException("act out of range: " + act);
        life = List.copyOf(life);
    }

    /** The things that happen to an artifact after it is made. */
    public enum Deed {
        /** Kept in a house's treasury. */
        TREASURED,
        /** Given in a marriage. */
        WED,
        /** Carried into a war. */
        WAR,
        /** Taken as plunder. */
        PLUNDERED,
        /** Lost in a ruin or a field. */
        LOST,
        /** Stolen. */
        STOLEN,
        /** Brought back to its house. */
        RECOVERED;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /**
     * One event of an artifact's life.
     *
     * @param who   the house or person who acts in the deed: the keeper ({@code TREASURED}), the one wed ({@code WED}),
     *              the levy's lord ({@code WAR}), the plunderer ({@code PLUNDERED}), the thief ({@code STOLEN}), the
     *              one who brought it back ({@code RECOVERED}); for {@code LOST}, the last to hold it
     * @param where the named place it happened
     */
    public record LifeEvent(Deed deed, int year, String who, String where) {
        public LifeEvent {
            Objects.requireNonNull(deed);
            Objects.requireNonNull(who);
            Objects.requireNonNull(where);
        }
    }
}
