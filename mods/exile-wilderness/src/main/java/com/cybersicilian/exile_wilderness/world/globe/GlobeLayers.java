package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.SeamBlocks;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The globe's layers below the crust (docs/globe.md): the biter world (the hive, 1:2), the Undergarden (mantle, 1:4),
 * the Nether (outer core, 1:8) and the Core (inner core, 1:16). Each floor opens onto the next layer's roof at half the
 * coordinates; the Core's floor opens onto its own far side (through the centre). The overworld is not a layer here:
 * it meets the underground at the poles (the Descent, the Rising) and through the Outlands' burrows into the hive
 * ({@link Burrows}), so its floor stays bedrock. The hive's floor opens one way (Ian, 2026-12-03: "you should be
 * able to access the undergarden from it"): the Undergarden's roof stays bedrock, so the hive stays an Act 7 place.
 */
public final class GlobeLayers {
    /** MineTorio's biter dimension, the hive between the crust and the mantle (named by key: no compile dependency). */
    public static final ResourceKey<Level> HIVE = dimension(ResourceLocation.parse("minetorio:biter_dimension"));
    public static final ResourceKey<Level> UNDERGARDEN = dimension(ResourceLocation.parse("undergarden:undergarden"));
    public static final ResourceKey<Level> CORE = dimension(ExileWilderness.id("core"));
    /** The Core's scale: 1:16 of the overworld (Ian, 2026-12-01). */
    public static final double CORE_SCALE = 1.0 / 16;
    /** The Core's disc when the overworld has no sphere (no Boundary Seas): 1:16 of 10,000. */
    public static final double CORE_RADIUS = 625;
    /** How many layers at a floor or roof may hold bedrock (vanilla's gradient is five). */
    static final int BAND = 6;

    /**
     * Where a floor opens: the layer below at a scale, or (through the centre) the same layer's far side. A one-way
     * floor lets you down but leaves the roof under it bedrock, so nothing climbs back through it.
     */
    public record Floor(ResourceKey<Level> below, double scale, boolean throughCentre, Supplier<? extends Block> seam,
            boolean oneWay) {
        public Floor(ResourceKey<Level> below, double scale, boolean throughCentre, Supplier<? extends Block> seam) {
            this(below, scale, throughCentre, seam, false);
        }
    }

    /** A layer: its dimension, its floor, and the rock an arrival hollow is walled with. */
    public record Layer(ResourceKey<Level> dimension, Floor floor, Supplier<BlockState> shell) {
    }

    static final List<Layer> LAYERS = List.of(
            new Layer(HIVE, new Floor(UNDERGARDEN, 0.5, false, SeamBlocks.MANTLE_SEAM, true),
                    Blocks.DEEPSLATE::defaultBlockState),
            new Layer(UNDERGARDEN, new Floor(Level.NETHER, 0.5, false, SeamBlocks.MANTLE_SEAM),
                    () -> block("undergarden:depthrock", Blocks.DEEPSLATE)),
            new Layer(Level.NETHER, new Floor(CORE, 0.5, false, SeamBlocks.CORE_SEAM),
                    Blocks.BLACKSTONE::defaultBlockState),
            new Layer(CORE, new Floor(CORE, 1, true, SeamBlocks.CORE_SEAM), Blocks.STONE::defaultBlockState));

    private GlobeLayers() {
    }

    /**
     * The Core's disc: 1:16 of the overworld's pole distance (pi x 3,189 / 16, about 626), the radius its border is
     * scaled to, so the turn through the centre meets the rim exactly; CORE_RADIUS without the Boundary Seas.
     */
    public static double coreRadius() {
        BoundarySea sea = RingInstaller.sea();
        return sea.on() ? sea.pole() * CORE_SCALE : CORE_RADIUS;
    }

    /** The layer this dimension is, or null for one outside the globe's stack. */
    public static @Nullable Layer of(ResourceKey<Level> dimension) {
        for (Layer layer : LAYERS) {
            if (layer.dimension().equals(dimension)) {
                return layer;
            }
        }
        return null;
    }

    /** The layer whose floor opens onto this one's roof both ways, or null when the roof is closed. */
    public static @Nullable Layer above(ResourceKey<Level> dimension) {
        for (Layer layer : LAYERS) {
            Floor floor = layer.floor();
            if (!floor.throughCentre() && !floor.oneWay() && floor.below().equals(dimension)) {
                return layer;
            }
        }
        return null;
    }

    /** The seam in this dimension's floor, or null when its floor is bedrock. */
    static @Nullable Block floorSeam(ResourceKey<Level> dimension) {
        Layer layer = of(dimension);
        return layer == null ? null : layer.floor().seam().get();
    }

    /** The seam in this dimension's roof (the floor seam of the layer above), or null when its roof is bedrock. */
    static @Nullable Block roofSeam(ResourceKey<Level> dimension) {
        Layer layer = above(dimension);
        return layer == null ? null : layer.floor().seam().get();
    }

    /**
     * The highest block of the roof: the top of the generator's noise, where a ceiling's bedrock lies. Not the
     * dimension type's heights: Amplified Nether raises the Nether's noise to 256 and keeps vanilla's logical 128.
     */
    static int roofTop(ChunkGenerator generator, LevelHeightAccessor height) {
        if (generator instanceof NoiseBasedChunkGenerator noise) {
            NoiseSettings settings = noise.generatorSettings().value().noiseSettings();
            return settings.minY() + settings.height() - 1;
        }
        return height.getMaxBuildHeight() - 1;
    }

    static int roofTop(ServerLevel level) {
        return roofTop(level.getChunkSource().getGenerator(), level);
    }

    private static BlockState block(String id, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(fallback).defaultBlockState();
    }

    private static ResourceKey<Level> dimension(ResourceLocation id) {
        return ResourceKey.create(Registries.DIMENSION, id);
    }
}
