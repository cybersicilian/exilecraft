package com.cybersicilian.exile_core.world.gen;

import java.util.Optional;
import net.minecraft.core.BlockPos;

/**
 * A generated structure piece that is somebody's home though no town laid it out: a lone building whose mod has no
 * folk of its own (#3623). The mod that keeps towns founds a household there the first time the piece's start chunk
 * loads, once. The piece only says where its people stand, who they are and how many.
 */
public interface HouseholdSite {
    /** {@code people} is a species of the creation sheet (the town-keeper passes over one it does not know). */
    record Household(BlockPos at, String people, int settlers) {
    }

    /** The household this piece keeps, if it keeps one. */
    Optional<Household> household();
}
