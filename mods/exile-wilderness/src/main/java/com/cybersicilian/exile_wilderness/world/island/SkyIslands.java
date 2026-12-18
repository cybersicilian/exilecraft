package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Floating islands (docs/welkin.md, "Floating islands"): the structure type, its piece, and the biome source a
 * dimension uses when its islands carry their own biome (the Welkin's sky isles).
 */
public final class SkyIslands {
    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);
    static final DeferredRegister<MapCodec<? extends BiomeSource>> SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, ExileWilderness.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<SkyIslandStructure>> STRUCTURE =
            STRUCTURES.register("sky_island", () -> () -> SkyIslandStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("sky_island", () -> SkyIslandPiece::new);
    /** A malignance's hold on an island near its source ({@link Malignance}). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> MALIGNANCE =
            PIECES.register("malignance", () -> MalignancePiece::new);
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<PaintedBiomeSource>> PAINTED =
            SOURCES.register("painted", () -> PaintedBiomeSource.CODEC);

    private SkyIslands() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        SOURCES.register(modBus);
    }
}
