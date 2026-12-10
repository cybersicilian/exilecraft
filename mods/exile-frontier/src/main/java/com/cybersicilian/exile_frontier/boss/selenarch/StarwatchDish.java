package com.cybersicilian.exile_frontier.boss.selenarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

/**
 * The Starwatch observatory's dish (#1164): the great telescope's gimbal on the dome's crown
 * ({@link SelenarchShelf}, the observatory's Moon placement). The Surveyor flies to it to report the group.
 * <ul>
 *   <li><b>Live</b> while its gimbal (waxed cut copper) stands: mine it out and the dish is broken.</li>
 *   <li><b>Jammed</b> while a redstone signal reaches the gimbal: fed a signal of its own, it hears only noise.</li>
 * </ul>
 * The dish is found from the Shelf's tether stone, the plan's origin; the observatory is found by its structure tag
 * {@link #OBSERVATORIES}, and the answer is kept per 256-block region so a spawn check or a Surveyor asks once.
 */
public final class StarwatchDish {
    /** The structures that carry a Starwatch dish (the Shelf; the End placement joins when it is built). */
    public static final TagKey<Structure> OBSERVATORIES = TagKey.create(Registries.STRUCTURE, ExileFrontier.id("starwatch_observatories"));
    /** The world flag a report sets: the observatory has woken (Legends' {@code starwatch_wakes} invasion keys on it). */
    public static final String WOKEN = "starwatch/woken";
    /** How high over the tether stone the dish stands (the dome's crown). */
    public static final int CROWN = SelenarchShelf.GIMBAL_Y;
    /** Region size, in bits of a block coordinate, of the found-tether cache. */
    private static final int REGION = 8;
    private static final Map<ServerLevel, Map<Long, Optional<BlockPos>>> FOUND = Collections.synchronizedMap(new WeakHashMap<>());

    private StarwatchDish() {
    }

    /**
     * The tether stone of the nearest observatory within {@code chunks} of {@code from}, or empty. Read from the
     * structure's start (its box's centre column, the mesa top's layer), so the ground need not be loaded yet; it may
     * sit a block off where the jigsaw nudged it, which {@link #dishAt} allows for.
     */
    public static Optional<BlockPos> tetherNear(ServerLevel level, BlockPos from, int chunks) {
        long region = ChunkPos.asLong(from.getX() >> REGION, from.getZ() >> REGION);
        Map<Long, Optional<BlockPos>> found = FOUND.computeIfAbsent(level, l -> Collections.synchronizedMap(new HashMap<>()));
        Optional<BlockPos> known = found.get(region);
        if (known != null) return known;
        Optional<BlockPos> tether = find(level, from, chunks);
        found.put(region, tether);
        return tether;
    }

    private static Optional<BlockPos> find(ServerLevel level, BlockPos from, int chunks) {
        BlockPos at = level.findNearestMapStructure(OBSERVATORIES, from, chunks, false);
        if (at == null) return Optional.empty();
        Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(at),
                s -> structures.wrapAsHolder(s).is(OBSERVATORIES))) {
            if (start.getPieces().isEmpty()) continue;
            BoundingBox box = start.getPieces().get(0).getBoundingBox();
            BlockPos centre = box.getCenter();
            return Optional.of(new BlockPos(centre.getX(), box.minY() + SelenarchShelf.DROP, centre.getZ()));
        }
        return Optional.empty();
    }

    /**
     * The dish of the Shelf whose tether stone is at or within a few blocks of {@code tether}: its gimbal, turned as
     * the Shelf is turned. Null when no Shelf with a standing gimbal is there (or its ground is not loaded).
     */
    public static @Nullable BlockPos dishAt(Level level, BlockPos tether) {
        if (!level.isLoaded(tether)) return null;
        BlockPos stone = SelenarchShelf.tetherNear(level, tether);
        if (stone == null) return null;
        Rotation turn = SelenarchShelf.turnAt(level, stone);
        return turn == null ? null : stone.offset(new BlockPos(0, SelenarchShelf.GIMBAL_Y, SelenarchShelf.DOME_Z).rotate(turn));
    }

    /** Where an unturned Shelf's dish stands over its tether stone (GameTests build a bare dish there). */
    public static BlockPos planDish(BlockPos tether) {
        return tether.offset(0, SelenarchShelf.GIMBAL_Y, SelenarchShelf.DOME_Z);
    }

    /** Whether the dish at {@code dish} still stands (its gimbal is there). */
    public static boolean live(Level level, BlockPos dish) {
        return level.isLoaded(dish) && level.getBlockState(dish).is(Blocks.WAXED_CUT_COPPER);
    }

    /** Whether a redstone signal reaches the dish: jammed, it takes no report. */
    public static boolean jammed(Level level, BlockPos dish) {
        return level.hasNeighborSignal(dish);
    }
}
