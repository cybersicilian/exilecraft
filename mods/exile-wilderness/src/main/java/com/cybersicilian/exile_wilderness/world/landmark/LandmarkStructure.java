package com.cybersicilian.exile_wilderness.world.landmark;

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
 * its kind stands in shallow water (the hedge hut on its stilts).
 */
public final class LandmarkStructure extends Structure {
    public static final MapCodec<LandmarkStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("landmark").forGetter(s -> s.kind)
    ).apply(i, LandmarkStructure::new));

    final String kind;

    public LandmarkStructure(StructureSettings settings, String kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        LandmarkKind k = LandmarkKind.byId(kind);
        if (k == null) {
            return Optional.empty();
        }
        ChunkPos chunk = ctx.chunkPos();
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
                if (score > bestY) {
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
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new LandmarkPiece(k, origin, seed))));
    }

    @Override
    public StructureType<?> type() {
        return Landmarks.STRUCTURE.get();
    }
}
