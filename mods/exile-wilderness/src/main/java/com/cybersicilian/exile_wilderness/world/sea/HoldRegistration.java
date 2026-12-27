package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

final class HoldRegistration {
    private static final DeferredRegister<StructurePlacementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, ExileWilderness.MODID);
    static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<HoldPlacement>> PLACEMENT =
            TYPES.register("throne_hold", () -> () -> HoldPlacement.CODEC);
    private HoldRegistration() {}
    static void register(IEventBus bus) { TYPES.register(bus); }
}
