package com.cybersicilian.exile_tinkers.compat.client;

import com.cybersicilian.exile_core.ui.client.ScreenAreas;
import com.cybersicilian.exile_core.ui.client.dusk.DuskSlots;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import slimeknights.mantle.client.screen.MultiModuleScreen;
import slimeknights.tconstruct.smeltery.block.entity.HeaterBlockEntity;
import slimeknights.tconstruct.smeltery.client.screen.AlloyerScreen;
import slimeknights.tconstruct.smeltery.client.screen.HeatingStructureScreen;
import slimeknights.tconstruct.smeltery.client.screen.MelterScreen;
import slimeknights.tconstruct.smeltery.menu.SingleItemContainerMenu;
import slimeknights.tconstruct.tables.client.inventory.BaseTabbedScreen;
import slimeknights.tconstruct.tables.client.inventory.TinkerChestScreen;
import slimeknights.tconstruct.tools.client.ToolContainerScreen;

/**
 * Tinkers' stations draw panels outside their window (the Tinker Station's tool picker, a neighbouring chest), the
 * same areas they hand JEI to keep clear. Exile Core's purse steps past them through {@link ScreenAreas}.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TinkersScreenAreas {
    private TinkersScreenAreas() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        // Let Mantle choose which side-inventory slots are visible. Dusk only gets their final coordinates.
        DuskSlots.register(s -> s instanceof BaseTabbedScreen || s instanceof TinkerChestScreen
                || s instanceof ToolContainerScreen || s instanceof HeatingStructureScreen
                || s instanceof AlloyerScreen || s instanceof MelterScreen
                || s.getMenu() instanceof SingleItemContainerMenu heater && heater.getTile() instanceof HeaterBlockEntity);
        ScreenAreas.register(s -> s instanceof MultiModuleScreen<?> m ? m.getModuleAreas() : null);
    }
}
