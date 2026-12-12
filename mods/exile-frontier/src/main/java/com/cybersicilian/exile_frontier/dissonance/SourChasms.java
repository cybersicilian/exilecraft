package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Dissonance's deep chasms: the structure type and its one piece ({@link SourChasmStructure}). */
public final class SourChasms {
    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<SourChasmStructure>> STRUCTURE =
            STRUCTURES.register("sour_chasm", () -> () -> SourChasmStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("sour_chasm", () -> SourChasmPiece::new);

    private SourChasms() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }
}
