package com.cybersicilian.exile.rules.story;

import java.util.Optional;

/**
 * What players did, as the next world turn reads it (WorldView deeds, #1662): a slain figure is a death, a returned
 * heirloom a move, a backed claim gains strength. {@code subject} is who or what the deed is about, {@code object}
 * the other party where there is one (the house an heirloom went back to, the house that paid weregild).
 */
public record Deed(Kind kind, Ref subject, Optional<Ref> object) {
    public enum Kind {
        ARTIFACT_RETURNED, ARTIFACT_KEPT, ARTIFACT_RANSOMED,
        /** Laid to rest in a land or a tomb, out of every hand. */
        ARTIFACT_LAID,
        FIGURE_SLAIN, FIGURE_ATONED,
        GRUDGE_SETTLED, WEREGILD_PAID,
        TOWN_RELIEVED, TITHE_REMITTED, PETITION_CARRIED, UNREST_PUT_DOWN,
        BETRAYER_EXPOSED, PROOF_BURIED,
        CLAIM_PRESSED, CLAIM_BACKED, CLAIM_RENOUNCED, CLAIM_PROVEN,
        SIDE_TAKEN, PEACE_CARRIED, PACT_OFFERED,
        BARGAIN_KEPT, BARGAIN_REFUSED,
        BEAST_SLAIN,
        /** A delve's restless dead laid to rest without slaughter (#2391). */
        DEAD_LAID,
        /** A delve fought through and its hoard claimed (#2391). */
        SITE_PLUNDERED,
        /** Not an ending's: a deed that wronged a figure the player was sworn to ({@link Bonds}). */
        OATH_BROKEN
    }

    public static Deed of(Kind kind, Ref subject) {
        return new Deed(kind, subject, Optional.empty());
    }

    public static Deed of(Kind kind, Ref subject, Ref object) {
        return new Deed(kind, subject, Optional.of(object));
    }
}
