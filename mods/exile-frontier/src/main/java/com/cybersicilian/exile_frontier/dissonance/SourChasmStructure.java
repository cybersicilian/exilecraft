package com.cybersicilian.exile_frontier.dissonance;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * A sour chasm ({@code exile_frontier:sour_chasm}; Ian, 2026-12-12: "deepen the Dissonance's chasms dramatically
 * ... and give way into a crimson like artery system that connects thus to the biter tunnels"). Terraria's evil
 * biomes split the land into shafts that drop far underground; ours is a mechanic of the same kind, built from the
 * Dissonance's own palette: a slot 56 to 88 blocks deep whose floor opens into two or three arteries running out and
 * down to brood chambers, where the biters come from ({@link SourChasmPiece}). Shape: {@link ChasmShape}.
 *
 * <p>The start stands on dry ground in the middle of its chunk (the biome check is the structure's own, by its
 * {@code biomes} tag); one piece carries the whole chasm, so a chunk carves its share whenever it is generated.
 */
public final class SourChasmStructure extends Structure {
    public static final MapCodec<SourChasmStructure> CODEC = simpleCodec(SourChasmStructure::new);

    public SourChasmStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        int ground = ctx.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
        int water = ctx.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        if (water > ground) return Optional.empty();  // under water: a chasm here would drain a lake into the arteries
        int minY = ctx.heightAccessor().getMinBuildHeight();
        if (ground - minY < ChasmShape.MIN_DEPTH + ChasmShape.FLOOR_MARGIN + 20) return Optional.empty();
        long seed = ctx.seed() ^ chunk.toLong() * 0x2545F4914F6CDD1DL;
        BlockPos origin = new BlockPos(x, ground, z);
        ChasmShape shape = new ChasmShape(seed, x, ground, z, minY);
        return Optional.of(new GenerationStub(origin, b -> b.addPiece(new SourChasmPiece(seed, origin, minY, shape))));
    }

    @Override
    public StructureType<?> type() {
        return SourChasms.STRUCTURE.get();
    }
}
