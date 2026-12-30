package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A paid, unbound frame. Only the selected pattern can expose a socket. */
public final class MachineFrame extends Block {
    static final String[] GRADES = {"brass", "bronze", "cobalt"};
    final int units;

    private MachineFrame(int units) {
        super(Properties.of().mapColor(MapColor.METAL).strength(3,6).sound(SoundType.METAL));
        this.units = units;
    }

    static void init(IEventBus bus) {
        var items = DeferredRegister.createItems(ExileCore.MODID);
        for (int i=0; i<GRADES.length; i++) {
            int units = i+1;
            String name = GRADES[i]+"_machine_frame";
            var block = FormRegistry.BLOCKS.register(name, () -> new MachineFrame(units));
            var item = items.registerSimpleBlockItem(block);
            bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
                if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(item.get());
            });
        }
        items.register(bus);
    }
}
