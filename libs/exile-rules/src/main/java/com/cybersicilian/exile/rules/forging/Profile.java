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
 * The four are Smithing's "basic profiles", open from level {@value #BASIC_LEVEL}; a later profile names its own level.
 * Pure rule, no Minecraft.
 */
public enum Profile {
    STRAIGHT(1),
    CURVED(1),
    LEAF(1),
    BROAD(1);

    /** The Smithing level the basic profiles open at (skills/smithing.json: "basic profiles"). */
    public static final int BASIC_LEVEL = 1;

    private final int level;

    Profile(int level) {
        this.level = level;
    }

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

    /** The Smithing level a smith needs to draw this profile. */
    public int level() {
        return level;
    }

    /** Whether a smith of {@code smithing} levels can draw it: the straight part always, the rest from their level. */
    public boolean open(int smithing) {
        return this == STRAIGHT || smithing >= level;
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
