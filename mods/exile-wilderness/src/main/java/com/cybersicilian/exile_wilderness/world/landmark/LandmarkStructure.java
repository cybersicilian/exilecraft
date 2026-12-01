package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * One landmark: a named, hand-shaped ruin built in code by its kind's builder. The start looks around its chunk for
 * the highest dry ground (a ruin on a hill reads from far off), and gives up rather than build in water, unless
 * its kind stands in shallow water (the hedge hut on its stilts). A kind with a slope limit (the wayside: camps,
 * folds, yards) skips spots whose footprint rises or falls more than that. min_radius and max_radius keep a
 * structure placed by vanilla's spread inside a band of distance from the Foundry, which is how the wayside
 * follows the rings. The search itself is {@link SiteSearch}: it reads a height only where it can change the pick.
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
        ChunkGenerator gen = ctx.chunkGenerator();
        LevelHeightAccessor height = ctx.heightAccessor();
        RandomState noise = ctx.randomState();
        SiteSearch.Site site = SiteSearch.find(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), k.wetDepth, k.maxSlope, k.reach,
                new SiteSearch.Ground() {
                    @Override
                    public int floor(int x, int z) {
                        return gen.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, noise);
                    }

                    @Override
                    public int surface(int x, int z) {
                        return gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, noise);
                    }
                });
        if (site == null) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(site.x(), site.surface() + 1, site.z());
        long seed = ctx.seed() ^ origin.asLong() * 0x9E3779B97F4A7C15L;
        // Its title from where it stands (the region, peak or river it is in), when the world has named geography.
        Geography g = k.announce ? Places.of(ctx.chunkGenerator(), ctx.randomState(), ctx.heightAccessor()) : null;
        LandmarkPiece.Siting siting = g == null ? null : (id, o, own, draw) -> g.landmarkTitle(id, o.getX(), o.getZ(), own, draw);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new LandmarkPiece(k, origin, seed, null, siting))));
    }

    @Override
    public StructureType<?> type() {
        return Landmarks.STRUCTURE.get();
    }
}
