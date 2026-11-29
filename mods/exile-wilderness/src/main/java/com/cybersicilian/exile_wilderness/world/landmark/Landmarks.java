package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the landmark structure type, its piece and its ring placement. */
public final class Landmarks {
    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, ExileWilderness.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<LandmarkStructure>> STRUCTURE =
            STRUCTURES.register("landmark", () -> () -> LandmarkStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("landmark", () -> LandmarkPiece::new);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<LandmarkPlacement>> PLACEMENT =
            PLACEMENTS.register("landmark", () -> () -> LandmarkPlacement.CODEC);

    private Landmarks() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        PLACEMENTS.register(modBus);
    }
}
