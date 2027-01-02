package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseGameTest;
import com.cybersicilian.exile_core.multiblock.storehouse.StorehouseRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Exile Core's multiblock framework (#16; design bible: Multiblocks), started by one call from {@code ExileCore}:
 * the definition table (reloaded from {@code data/<ns>/exile/multiblocks/}), the watcher that wakes controllers on
 * nearby block changes, the {@link ExileServices#multiblocks()} service, and the machines built on it (the storehouse).
 * Another mod's machine needs none of this registered here: it subclasses {@link MultiblockControllerBlock} and
 * {@link MultiblockControllerBlockEntity}, registers them itself and ships a definition file.
 */
public final class MultiblockRegistry {
    private MultiblockRegistry() {}

    public static void init(IEventBus modBus) {
        ExileServices.installMultiblocks(MultiblockService.INSTANCE);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(MultiblockTable.INSTANCE);
            e.addListener(com.cybersicilian.exile_core.multiblock.form.Fittings.INSTANCE);
            e.addListener(com.cybersicilian.exile_core.multiblock.upgrade.UpgradeTable.INSTANCE);
        });
        NeoForge.EVENT_BUS.register(new MultiblockWatcher());
        com.cybersicilian.exile_core.multiblock.form.FrameComponent.init(modBus);
        FrameGuide.init(modBus);
        StorehouseRegistry.init(modBus);
        com.cybersicilian.exile_core.chemistry.atoms.AtomBlocks.init(modBus);
        com.cybersicilian.exile_core.multiblock.factory.FactoryRegistry.init(modBus);
        com.cybersicilian.exile_core.multiblock.form.FormRegistry.init(modBus);
        com.cybersicilian.exile_core.multiblock.upgrade.UpgradeBlocks.init(modBus);   // #2404
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(StorehouseGameTest.class));
    }
}
