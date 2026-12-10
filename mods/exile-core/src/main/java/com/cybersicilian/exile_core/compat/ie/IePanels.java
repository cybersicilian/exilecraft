package com.cybersicilian.exile_core.compat.ie;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Machine panels for Immersive Engineering's kept machines: registers the panel host finders when IE is loaded, so
 * their classes load only then: {@link IeFurnacePanel} (coke oven, blast furnaces, #2588), {@link IeExcavatorPanel}
 * and {@link IeSampleDrillPanel} (#2591). The plate's use is the panel kit's own ({@code BlockPlates#onUse}); the
 * plates' refresh and the settings' hold run from {@link #tick}, which {@code MultiblockMasterPanelMixin} calls at the
 * head of every IE master's server tick, and from {@link #drillTick}, which {@code SampleDrillPanelMixin} calls at the
 * head of the sample drill's.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class IePanels {
    private IePanels() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        if (!ModList.get().isLoaded("immersiveengineering")) return;
        e.enqueueWork(() -> {
            MachinePanels.addHost(IeFurnacePanel::at);
            MachinePanels.addHost(IeExcavatorPanel::at);
            MachinePanels.addHost(IeSampleDrillPanel::at);
        });
    }

    /** True when the master's panel settings hold it this tick (skip IE's tick); also refreshes its plate now and then. */
    public static boolean tick(BlockEntity master) { return IeFurnacePanel.held(master) || IeExcavatorPanel.held(master); }

    /** True when the sample drill's panel settings hold it this tick (skip IE's tick); also refreshes its plate. */
    public static boolean drillTick(BlockEntity drill) { return IeSampleDrillPanel.held(drill); }

    /** The power a machine holds, as its plate and State band show it: a fuel dial with the figure in kFE. */
    static MachinePanel.Gauge power(IEnergyStorage energy) {
        int max = energy.getMaxEnergyStored(), held = energy.getEnergyStored();
        return new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.REDSTONE, max <= 0 ? 0f : held / (float) max,
                held >= 10_000 ? held / 1000 + "k" : String.valueOf(held), IeFurnacePanel.KEY + "unit.fe", IeFurnacePanel.KEY + "gauge.power");
    }

    /** A share as a whole percent. */
    static String percent(float share) { return Math.round(Math.max(0f, Math.min(1f, share)) * 100) + "%"; }
}
