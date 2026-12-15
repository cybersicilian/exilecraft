package com.cybersicilian.exile_wilderness.world.wonder;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.olsyippius.Olsyippius;
import com.cybersicilian.exile_wilderness.world.thanok.MinesOfThanok;
import com.cybersicilian.exile_wilderness.world.thanok.ThanokCavern;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The world's two wonders, one of each per world (docs/places): the Mines of Thanok under a range of the Hardlands
 * (#2267) and Olsyippius, the citadel from the sea to the sky, in the Frontier's seas (#2265). Registers their
 * placement, structures and the cavern's density functions.
 */
public final class Wonders {
    static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, ExileWilderness.MODID);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<WonderPlacement>> PLACEMENT =
            PLACEMENTS.register("wonder", () -> () -> WonderPlacement.CODEC);

    private Wonders() {
    }

    public static void register(IEventBus modBus) {
        PLACEMENTS.register(modBus);
        ThanokCavern.register(modBus);
        MinesOfThanok.register(modBus);
        Olsyippius.register(modBus);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> WonderSites.onServerStopped());
    }
}
