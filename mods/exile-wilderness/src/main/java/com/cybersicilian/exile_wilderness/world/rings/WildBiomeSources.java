package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The ring wrapper's codec, so level.dat can save and load an overworld that has it. */
public final class WildBiomeSources {
    public static final DeferredRegister<MapCodec<? extends BiomeSource>> SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, ExileWilderness.MODID);

    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<BiomeSource>> RINGS =
            SOURCES.register("rings", () -> RingBiomeSource.CODEC);

    /** The Fathom's zones by its sea floor (world/sea/FathomBiomes). */
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<? extends BiomeSource>> FATHOM_ZONES =
            SOURCES.register("fathom_zones", () -> com.cybersicilian.exile_wilderness.world.sea.FathomBiomes.CODEC);

    private WildBiomeSources() {
    }
}
