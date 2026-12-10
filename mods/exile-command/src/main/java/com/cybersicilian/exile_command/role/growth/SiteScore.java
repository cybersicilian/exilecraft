package com.cybersicilian.exile_command.role.growth;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * How a settlement's site is scored and picked, whatever ground it reads (#2756): the builder's three needs,
 * <b>water</b>, a <b>crossing</b> and <b>shelter</b> (a ruin nearby, {@link #near}); a steading and a hamlet need
 * one, a hub two ({@link #needs}), a seat of the world's history one size less ({@link #needsFor}, {@link SiteHistory}). A few {@link #SPOTS} round the placement point are scored and the best that
 * meets enough is taken, ties to the nearer ({@link #choose}). What each need means on the ground is the site kind's:
 * {@link CavernSite} reads cave floors in the rock, {@link SurfaceSite} open ground; both hand their scores here.
 * {@link #passages} counts the ways out round a ring of spokes, which both kinds read a crossing from.
 */
public final class SiteScore {
    /** Spots tried round the placement point, the middle first: ties go to the nearer. */
    static final int SPREAD = 32;
    static final int[][] SPOTS = {{0, 0}, {SPREAD, 0}, {-SPREAD, 0}, {0, SPREAD}, {0, -SPREAD}};
    /** A ruin set within this many chunks shelters the site (a surface structure may set its own, {@code shelter_chunks}). */
    static final int SHELTER_CHUNKS = 4;

    /**
     * Which needs a site meets, and whether lava or magma lies near its floor ({@code heat}: not a need, a draw for the
     * Runehands and kobolds, #2662; the surface never sets it). {@link #marks} packs them for the town's book;
     * {@link DeepPeoples} weighs by them.
     */
    public record Score(boolean water, boolean crossing, boolean shelter, boolean heat) {
        public static final int WATER = 1, CROSSING = 2, SHELTER = 4, HEAT = 8;

        public Score(boolean water, boolean crossing, boolean shelter) {
            this(water, crossing, shelter, false);
        }

        /** How many of the three needs are met ({@code heat} is not one). */
        int count() {
            return (water ? 1 : 0) + (crossing ? 1 : 0) + (shelter ? 1 : 0);
        }

        /** Whether this meets what a settlement of {@code size} needs: its count (#3091: no longer a hub's ruin). */
        boolean enough(Settlements.Size size) {
            return count() >= needs(size);
        }

        public int marks() {
            return (water ? WATER : 0) | (crossing ? CROSSING : 0) | (shelter ? SHELTER : 0) | (heat ? HEAT : 0);
        }
    }

    /** The spot taken: where the settlement stands, the floor it stands on and what it scored. */
    public record Pick(int x, int z, int floor, Score score) {
    }

    /** One spot as a site kind reads it: its scored pick, or null where nothing can stand (no cave floor, water). */
    @FunctionalInterface
    interface Spot {
        Pick at(int x, int z);
    }

    private SiteScore() {
    }

    /**
     * How many of the three needs a settlement of {@code size} must meet. Until 2026-12-10 a hamlet needed two and a hub
     * all three and always its ruin; with the ruins thinned that left worlds with almost no hamlets or hubs (#3091), so a
     * hamlet now needs one, like a steading (the spread sets keep them apart), and a hub two, a ruin or not. The best
     * spot still wins: {@link #choose} takes the one meeting the most.
     */
    static int needs(Settlements.Size size) {
        return switch (size) {
            case STEADING, HAMLET -> 1;
            case HUB -> 2;
        };
    }

    /**
     * The size whose needs a start of {@code size} must meet where history left {@code mark} ({@link SiteHistory}): a
     * seat, where people still live, needs one size less (a steading's seat needs nothing a steading would not); a ruin
     * is read as shelter by the caller, not here.
     */
    static Settlements.Size needsFor(Settlements.Size size, SiteHistory.Mark mark) {
        if (mark != SiteHistory.Mark.LIVING) return size;
        return switch (size) {
            case STEADING, HAMLET -> Settlements.Size.STEADING;
            case HUB -> Settlements.Size.HAMLET;
        };
    }

    /** The best of the {@link #SPOTS} round ({@code x}, {@code z}) meeting enough needs for {@code size}, or empty. */
    static Optional<Pick> choose(int x, int z, Settlements.Size size, Spot spot) {
        Pick best = null;
        for (int[] d : SPOTS) {
            Pick p = spot.at(x + d[0], z + d[1]);
            if (p == null || !p.score().enough(size)) continue;
            if (best == null || p.score().count() > best.score().count()) best = p;
        }
        return Optional.ofNullable(best);
    }

    /** Runs of walkable spokes round the ring, each a passage leaving the site; a ring all open is one way, not a crossing. */
    static int passages(int[] spokes) {
        int runs = 0;
        for (int i = 0; i < spokes.length; i++) {
            if (spokes[i] == 1 && spokes[(i + spokes.length - 1) % spokes.length] != 1) runs++;
        }
        return runs == 0 && spokes.length > 0 && spokes[0] == 1 ? 1 : runs;
    }

    /**
     * Whether any of these structure sets may place a structure within {@code chunks} of the start's chunk. Read from
     * the sets' random spreads by the seed alone (no chunk is generated): their potential chunk and their frequency, not
     * the ground checks of the structure itself, so it errs toward "yes". Sets that are not random spreads, or not
     * installed, are passed over.
     */
    static boolean near(Structure.GenerationContext ctx, List<ResourceLocation> sets, int chunks) {
        if (sets.isEmpty()) return false;
        var registry = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        ChunkPos c = ctx.chunkPos();
        for (ResourceLocation id : sets) {
            StructureSet set = registry.get(id);
            if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement p) || p.spacing() <= 0) continue;
            int s = p.spacing();
            for (int rx = Math.floorDiv(c.x - chunks, s); rx <= Math.floorDiv(c.x + chunks, s); rx++) {
                for (int rz = Math.floorDiv(c.z - chunks, s); rz <= Math.floorDiv(c.z + chunks, s); rz++) {
                    ChunkPos at = p.getPotentialStructureChunk(ctx.seed(), rx * s, rz * s);
                    if (Math.abs(at.x - c.x) <= chunks && Math.abs(at.z - c.z) <= chunks
                            && p.applyAdditionalChunkRestrictions(at.x, at.z, ctx.seed())) return true;
                }
            }
        }
        return false;
    }
}
