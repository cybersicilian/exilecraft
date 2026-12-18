package com.cybersicilian.exile_wilderness.world.island;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * A floating island ({@code exile_wilderness:sky_island}; docs/welkin.md, "Floating islands"). The start picks a
 * spot in its chunk, draws the island's size and level, then makes room: the level rises until the underside clears
 * the highest ground under the island by the spec's clearance, and the start gives up when that pushes the level
 * past the ceiling (a mountain in the way) or the spot is over water and the spec wants dry land. The ground under
 * the centre chooses the palette, so an overworld island is a clod of the land below it.
 */
public final class SkyIslandStructure extends Structure implements com.cybersicilian.exile_core.world.gen.PaintsBiome {
    public static final MapCodec<SkyIslandStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            IslandSpec.CODEC.forGetter(s -> s.spec)
    ).apply(i, SkyIslandStructure::new));

    final IslandSpec spec;

    public SkyIslandStructure(StructureSettings settings, IslandSpec spec) {
        super(settings);
        this.spec = spec;
    }

    /** The biome painted over this island, where the dimension paints (the Welkin's sky isles). */
    @Override
    public Optional<Holder<Biome>> paints() {
        return spec.biome();
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        RandomSource rnd = start(ctx.seed(), chunk);
        int x = chunk.getMinBlockX() + rnd.nextInt(16);
        int z = chunk.getMinBlockZ() + rnd.nextInt(16);
        int radius = spec.radius().sample(rnd);
        int depth = Math.max(3, Math.round(radius * spec.depth()));
        ChunkGenerator gen = ctx.chunkGenerator();
        LevelHeightAccessor height = ctx.heightAccessor();
        RandomState noise = ctx.randomState();

        int centre = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, noise);
        if (spec.dryLand() && gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, noise) > centre) {
            return Optional.empty();
        }
        // The highest ground under the island: its centre and eight points as far out as its outline may stretch.
        int ground = centre;
        double far = radius * IslandShape.STRETCH_MAX;
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            int gx = x + (int) Math.round(Math.cos(a) * far);
            int gz = z + (int) Math.round(Math.sin(a) * far);
            ground = Math.max(ground, gen.getBaseHeight(gx, gz, Heightmap.Types.OCEAN_FLOOR_WG, height, noise));
        }
        IslandShape shape = new IslandShape(0, radius, depth);
        int lowest = Math.max(ground + spec.clearance(), spec.floor()) + shape.maxBelow();
        int level = Math.max(spec.level().sample(rnd), lowest);
        int top = Math.min(spec.ceiling(), height.getMaxBuildHeight() - IslandBuilding.tallest() - 2);
        if (level + shape.maxAbove() > top) {
            return Optional.empty();
        }
        // No island starts in the ground a landmark island keeps for what it builds round itself (the fortress's castles).
        if (Malignance.crowds(ctx, spec, x, z, shape.extent(), level)) {
            return Optional.empty();
        }

        Holder<Biome> under = ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(centre),
                QuartPos.fromBlock(z), noise.sampler());
        BlockPos origin = new BlockPos(x, level, z);
        IslandPlan drawn = IslandPlan.draw(spec, origin, radius, depth, spec.paletteFor(under), rnd);
        // An island that always has a building (a landmark's, most of all) is drawn again until its outline has room.
        boolean built = spec.hut().map(h -> h.chance() >= 1).orElse(false);
        for (int i = 0; i < REDRAWS && built && drawn.hut() == null; i++) {
            drawn = IslandPlan.draw(spec, origin, radius, depth, spec.paletteFor(under), rnd);
        }
        IslandPlan plan = drawn;
        Malignance.Blight blight = Malignance.over(ctx, spec, x, z);
        return Optional.of(new GenerationStub(origin, builder -> {
            builder.addPiece(new SkyIslandPiece(plan));
            if (blight != null) {
                builder.addPiece(new MalignancePiece(plan, blight));
            }
        }));
    }

    /** How many more outlines an island that must have its building may draw before it stands bare. */
    private static final int REDRAWS = 32;

    /** A start's own random source: the same for a chunk on every run, and for whoever asks where its island is. */
    private static RandomSource start(long seed, ChunkPos chunk) {
        return RandomSource.create(seed ^ chunk.toLong() * 0x9E3779B97F4A7C15L);
    }

    /**
     * The column (x, z) an island starting in a chunk is centred on and the level it draws, from the seed alone
     * ({@link Malignance}): the draws of {@link #findGenerationPoint}, in its order. The level is the one drawn, which
     * is the island's own wherever the ground under it does not push it up (the Welkin's open sky).
     */
    int[] spot(long seed, ChunkPos chunk) {
        RandomSource rnd = start(seed, chunk);
        int x = chunk.getMinBlockX() + rnd.nextInt(16);
        int z = chunk.getMinBlockZ() + rnd.nextInt(16);
        spec.radius().sample(rnd);
        return new int[] {x, z, spec.level().sample(rnd)};
    }

    @Override
    public StructureType<?> type() {
        return SkyIslands.STRUCTURE.get();
    }
}
