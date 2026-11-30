package com.cybersicilian.exile_legends.memorial;

import java.util.List;

/**
 * The carver's choice at a memorial: each tap of the chisel moves on to the next of the nearby Chronicle entries,
 * wrapping round; a sneak-tap carves the one shown. No Minecraft types.
 */
public final class MemorialCycle {
    /** How many of the nearest entries a memorial offers. */
    public static final int CHOICES = 8;
    /** How far away (blocks) an event can have happened and still be carved here. */
    public static final int RADIUS = 256;

    private MemorialCycle() {}

    /** The entry after {@code current} in {@code ids}, or the first when {@code current} isn't one of them; 0 if none. */
    public static long next(List<Long> ids, long current) {
        if (ids.isEmpty()) return 0;
        int i = ids.indexOf(current);
        return ids.get((i + 1) % ids.size());
    }

    /** 1-based place of {@code id} in {@code ids}, for the "3 of 8" the carver sees; 0 if absent. */
    public static int position(List<Long> ids, long id) {
        return ids.indexOf(id) + 1;
    }

    /** Whether {@code shown} may be carved now: it must still be one of the choices on offer. */
    public static boolean canCarve(List<Long> ids, long shown) {
        return shown != 0 && ids.contains(shown);
    }
}
