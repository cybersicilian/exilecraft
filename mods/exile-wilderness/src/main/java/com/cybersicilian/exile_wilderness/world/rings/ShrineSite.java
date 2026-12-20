package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.world.globe.GlobeSpreadPlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.structure.Structure;

/** A sky-high shrine stands over a tagged mountain. Its floating start often reads Summit Scree instead. */
public final class ShrineSite {
    private static final ResourceLocation WIND = ResourceLocation.fromNamespaceAndPath("goety", "wind_shrine");

    private ShrineSite() {}

    public static boolean applies(Structure structure, BiomeSource source, RegistryAccess access) {
        if (!(source instanceof RingBiomeSource rings) || rings.layout() == null
                || !WIND.equals(access.registryOrThrow(Registries.STRUCTURE).getKey(structure))) return false;
        var set = access.registryOrThrow(Registries.STRUCTURE_SET).get(WIND);
        return set != null && set.placement() instanceof GlobeSpreadPlacement;
    }

    /** The chunk must pass even before Goety picks the precise start. Do this before its terrain survey. */
    public static boolean excludesChunk(Structure structure, Structure.GenerationContext ctx) {
        BiomeSource source = ctx.chunkGenerator().getBiomeSource();
        if (!applies(structure, source, ctx.registryAccess())) return false;
        RingLayout layout = ((RingBiomeSource) source).layout();
        return layout != null && !eligible(layout, ctx.chunkPos().getMiddleBlockX(), ctx.chunkPos().getMiddleBlockZ());
    }

    /** Retain the actual structure's predicate and all normal terrain and water checks (#3644). */
    public static boolean allows(Structure.GenerationContext ctx, BlockPos start) {
        RingBiomeSource rings = (RingBiomeSource) ctx.chunkGenerator().getBiomeSource();
        RingLayout layout = rings.layout();
        if (layout == null || !eligible(layout, start.getX(), start.getZ())
                || !eligible(layout, ctx.chunkPos().getMiddleBlockX(), ctx.chunkPos().getMiddleBlockZ())) return false;
        return ctx.validBiome().test(rings.columnBiome(QuartPos.fromBlock(start.getX()), QuartPos.fromBlock(start.getY()),
                QuartPos.fromBlock(start.getZ()), ctx.randomState().sampler()));
    }

    public static boolean eligible(RingLayout layout, int x, int z) {
        String ring = layout.ringName(layout.ringOf(layout.cellAt(x, z)));
        return ring.equals("hardlands") || ring.equals("outlands");
    }
}
