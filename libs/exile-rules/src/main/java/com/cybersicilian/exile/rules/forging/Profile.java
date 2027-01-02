package com.cybersicilian.exile.rules.forging;

import java.util.Locale;
import java.util.Optional;

/**
 * The profile a smith draws a blade or a plate out to on the anvil (#2912, split from #302): the same part, hammered to
 * a different outline. The profile is a choice on the part wheel, the part keeps it as a stamp and shows its shape, and
 * the tool it goes into leans by it (a modifier, {@code exile_tinkers:profile_<id>}; the numbers are data).
 * <ul>
 *   <li>{@link #STRAIGHT}: the part as every press and cast makes it. No lean; a part with no stamp is straight.</li>
 *   <li>{@link #CURVED}: a slicing edge. Quicker in the hand, a little less metal to wear.</li>
 *   <li>{@link #LEAF}: the weight carried forward to the point. Hits harder, swings slower.</li>
 *   <li>{@link #BROAD}: more metal behind the edge. Lasts longer, swings slower.</li>
 * </ul>
 * Metal and part determine the available outlines. Preserve the order for existing parts.
 * Pure rule, no Minecraft.
 */
public enum Profile {
    STRAIGHT, CURVED, LEAF, BROAD;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Profile> byId(String id) {
        for (Profile p : values()) {
            if (p.id().equals(id)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    /** Whether the tool leans by it: every profile but the straight one. */
    public boolean leans() {
        return this != STRAIGHT;
    }

    /** The profile the tool leans by: the first part's, in part order, that leans at all. */
    public static Optional<Profile> lean(Iterable<Profile> parts) {
        for (Profile p : parts) {
            if (p != null && p.leans()) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }
}
