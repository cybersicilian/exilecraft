package com.cybersicilian.exile_core.compat.ie;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Machine panels for Immersive Engineering's kept furnaces (#2588): registers {@link IeFurnacePanel} as a panel host
 * finder when IE is loaded, so its classes load only then. The plate's use is the panel kit's own
 * ({@code BlockPlates#onUse}); the plate's refresh and the settings' hold run from {@link #tick}, which
 * {@code MultiblockMasterPanelMixin} calls at the head of every IE master's server tick.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class IePanels {
    private IePanels() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (ModList.get().isLoaded("immersiveengineering")) e.enqueueWork(() -> MachinePanels.addHost(IeFurnacePanel::at));
    }

    /** True when the master's panel settings hold it this tick (skip IE's tick); also refreshes its plate now and then. */
    public static boolean tick(BlockEntity master) { return IeFurnacePanel.held(master); }
}
