package com.cybersicilian.exile.rules.lockpick;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import java.util.Optional;
import java.util.Set;

/**
 * Which crime breaking a block is (Ian, 2026-12-01: "breaking a building with a locked door you don't have access to
 * is a crime; breaking a building in general is a crime in a town"). Breaking into a building whose locked door keeps
 * you out is a {@link CrimeKind#BREAK_IN}; breaking any other block someone else owns (a town's buildings, as the law
 * answers ownership) is {@link CrimeKind#VANDALISM}; breaking what's yours, or nobody's, is no crime.
 */
public final class BreakIns {
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private BreakIns() {}

    /**
     * The crime in breaking a block.
     *
     * @param lockedOut     the block is part of a building whose locked door keeps the breaker out
     * @param ownedByOther  the law says someone other than the breaker owns the block
     */
    public static Optional<CrimeKind> kind(boolean lockedOut, boolean ownedByOther) {
        if (lockedOut) return Optional.of(CrimeKind.BREAK_IN);
        if (ownedByOther) return Optional.of(CrimeKind.VANDALISM);
        return Optional.empty();
    }

    /**
     * Whether {@code block} is part of the building whose rooms are {@code interior} (the open cells inside): a wall,
     * floor, roof, door, window or furnishing touching the inside. An open cell inside is not a block to break.
     */
    public static boolean partOf(Set<Pos> interior, Pos block) {
        if (interior.isEmpty() || interior.contains(block)) return false;
        for (int[] s : SIDES) if (interior.contains(block.offset(s[0], s[1], s[2]))) return true;
        return false;
    }
}
