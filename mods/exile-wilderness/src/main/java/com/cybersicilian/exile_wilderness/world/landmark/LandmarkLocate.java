package com.cybersicilian.exile_wilderness.world.landmark;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/**
 * Vanilla's structure search ({@code ChunkGenerator.findNearestMapStructure}, behind /locate, explorer maps, dolphins
 * and eyes of ender) only knows concentric rings and random spread. In a finite world every structure set placed by
 * {@link LandmarkPlacement} has a short list of guaranteed spots, so this answers for them: the nearest spot whose
 * start is really there, compared against whatever vanilla found. The mixin is LandmarkLocateMixin.
 *
 * <p>A spot whose check throws (a broken start, #3449) is logged with its trace and passed over, so one bad structure
 * neither fails the command nor hides the rest; vanilla's command reports only "an unexpected error" and logs nothing.
 */
public final class LandmarkLocate {
    /** Spots tried per search, nearest first: each untried one loads its chunk to structure starts. */
    private static final int TRIES = 12;

    private LandmarkLocate() {
    }

    private record Spot(ChunkPos chunk, StructurePlacement placement, Holder<Structure> structure) {
    }

    /** The nearer of vanilla's answer and the nearest landmark-placed start of one of these structures. */
    @Nullable
    public static Pair<BlockPos, Holder<Structure>> nearest(ServerLevel level, HolderSet<Structure> structures, BlockPos from,
                                                         boolean skipKnown, @Nullable Pair<BlockPos, Holder<Structure>> vanilla) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        List<Spot> spots = new ArrayList<>();
        for (Holder<Structure> structure : structures) {
            for (StructurePlacement p : state.getPlacementsForStructure(structure)) {
                if (p instanceof LandmarkPlacement landmark) {
                    for (ChunkPos c : landmark.lookup(state)) {
                        spots.add(new Spot(c, landmark, structure));
                    }
                } else if (p instanceof com.cybersicilian.exile_wilderness.world.sea.HoldPlacement hold) {
                    for (ChunkPos c : hold.listed(state)) spots.add(new Spot(c, hold, structure));
                } else if (p instanceof com.cybersicilian.exile_wilderness.world.wonder.WonderPlacement wonder) {
                    // The wonders (Thanok, Olsyippius) stand at one chosen site each: /locate and maps find them too.
                    for (ChunkPos c : wonder.listed(state)) {
                        spots.add(new Spot(c, wonder, structure));
                    }
                }
            }
        }
        if (spots.isEmpty()) {
            return vanilla;
        }
        double best = vanilla == null ? Double.MAX_VALUE : from.distSqr(vanilla.getFirst());
        spots.sort(Comparator.comparingDouble(s -> from.distSqr(s.placement.getLocatePos(s.chunk))));
        StructureManager manager = level.structureManager();
        for (int i = 0; i < Math.min(TRIES, spots.size()); i++) {
            Spot s = spots.get(i);
            BlockPos at = s.placement.getLocatePos(s.chunk);
            if (from.distSqr(at) >= best) {
                break;
            }
            try {
                Pair<BlockPos, Holder<Structure>> found = check(level, manager, s, at, skipKnown);
                if (found != null) {
                    return found;
                }
            } catch (RuntimeException e) {
                com.cybersicilian.exile_wilderness.ExileWilderness.LOGGER.error("Locating {} at chunk {}: its start failed; passed over",
                        s.structure.unwrapKey().map(k -> k.location().toString()).orElse("?"), s.chunk, e);
            }
        }
        return vanilla;
    }

    /** The spot's start when it is really there (and, with skipKnown, not yet claimed), else null. */
    @Nullable
    private static Pair<BlockPos, Holder<Structure>> check(ServerLevel level, StructureManager manager, Spot s, BlockPos at,
                                                         boolean skipKnown) {
        StructureCheckResult check = manager.checkStructurePresence(s.chunk, s.structure.value(), s.placement, skipKnown);
        if (check == StructureCheckResult.START_NOT_PRESENT) {
            return null;
        }
        if (!skipKnown && check == StructureCheckResult.START_PRESENT) {
            return Pair.of(at, s.structure);
        }
        ChunkAccess chunk = level.getChunk(s.chunk.x, s.chunk.z, ChunkStatus.STRUCTURE_STARTS);
        StructureStart start = manager.getStartForStructure(SectionPos.bottomOf(chunk), s.structure.value(), chunk);
        if (start != null && start.isValid() && (!skipKnown || reference(manager, start))) {
            return Pair.of(s.placement.getLocatePos(start.getChunkPos()), s.structure);
        }
        return null;
    }

    /** As vanilla's tryAddReference: an explorer map claims a start so the next map points elsewhere. */
    private static boolean reference(StructureManager manager, StructureStart start) {
        if (start.canBeReferenced()) {
            manager.addReference(start);
            return true;
        }
        return false;
    }
}
