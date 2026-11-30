package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * One landmark: a named, hand-shaped ruin built in code by its kind's builder. The start looks around its chunk for
 * the highest dry ground (a ruin on a hill reads from far off), and gives up rather than build in water, unless
 * its kind stands in shallow water (the hedge hut on its stilts). A kind with a slope limit (the wayside: camps,
 * folds, yards) skips spots whose footprint rises or falls more than that. min_radius and max_radius keep a
 * structure placed by vanilla's spread inside a band of distance from the Foundry, which is how the wayside
 * follows the rings.
 */
public final class LandmarkStructure extends Structure {
    public static final MapCodec<LandmarkStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("landmark").forGetter(s -> s.kind),
            Codec.INT.optionalFieldOf("min_radius", 0).forGetter(s -> s.minRadius),
            Codec.INT.optionalFieldOf("max_radius", Integer.MAX_VALUE).forGetter(s -> s.maxRadius)
    ).apply(i, LandmarkStructure::new));

    final String kind;
    final int minRadius;
    final int maxRadius;

    public LandmarkStructure(StructureSettings settings, String kind, int minRadius, int maxRadius) {
        super(settings);
        this.kind = kind;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        LandmarkKind k = LandmarkKind.byId(kind);
        if (k == null) {
            return Optional.empty();
        }
        ChunkPos chunk = ctx.chunkPos();
        double r = Math.hypot(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        if (r < minRadius || r > maxRadius) {
            return Optional.empty();
        }
        BlockPos best = null;
        int bestY = Integer.MIN_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = chunk.getMiddleBlockX() + dx * 12;
                int z = chunk.getMiddleBlockZ() + dz * 12;
                int y = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
                int surface = ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
                if (surface - y > k.wetDepth) {
                    continue; // deeper water above the ground here than this kind stands in
                }
                // A kind that stands in water is built on the water's surface (its stilts reach down); prefer the
                // shallowest spot for it, and the highest for the rest.
                int score = k.wetDepth > 0 ? -(surface - y) * 64 + y : y;
                // The slope test costs nine height samples, so only a spot that would win pays for it.
                if (score > bestY && (k.maxSlope == 0 || slope(ctx, x, z, k.reach, y) <= k.maxSlope)) {
                    bestY = score;
                    best = new BlockPos(x, surface + 1, z);
                }
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        BlockPos origin = best;
        long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L;
        // Its title from where it stands (the region, peak or river it is in), when the world has named geography.
        Geography g = k.announce ? Places.of(ctx.chunkGenerator(), ctx.randomState(), ctx.heightAccessor()) : null;
        LandmarkPiece.Siting siting = g == null ? null : (id, o, own, draw) -> g.landmarkTitle(id, o.getX(), o.getZ(), own, draw);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new LandmarkPiece(k, origin, seed, null, siting))));
    }

    /** How far the ground at the footprint's corners and edges strays from the centre's height. */
    private static int slope(GenerationContext ctx, int x, int z, int reach, int y) {
        int worst = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int h = ctx.chunkGenerator().getFirstOccupiedHeight(x + dx * reach, z + dz * reach, Heightmap.Types.OCEAN_FLOOR_WG,
                        ctx.heightAccessor(), ctx.randomState());
                worst = Math.max(worst, Math.abs(h - y));
            }
        }
        return worst;
    }

    @Override
    public StructureType<?> type() {
        return Landmarks.STRUCTURE.get();
    }
}
