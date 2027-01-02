package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The working parts a builder sets into a frame. These are ordinary recoverable blocks.
 * FormService already retains the original at each position. The existing master still
 * owns motion, processing, upgrades and saved state. No extra ticking or block entities.
 */
final class WorkingParts {
    private WorkingParts() {}

    static void init(IEventBus bus) {
        DeferredRegister.Items items = DeferredRegister.createItems(ExileCore.MODID);
        List<DeferredItem<BlockItem>> stock = new ArrayList<>();
        for (String name : NAMES) {
            boolean wood = name.equals("riddle_mesh") || name.equals("drying_beam");
            var properties = wood
                    ? BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
                    : BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5F, 5F).sound(SoundType.METAL);
            var block = FormRegistry.BLOCKS.registerSimpleBlock(name, properties);
            stock.add(items.registerSimpleBlockItem(block));
        }
        for (var mesh : com.cybersicilian.exile_core.dressing.SifterMesh.values()) {
            if (mesh == com.cybersicilian.exile_core.dressing.SifterMesh.FIBRE) continue;
            var block = FormRegistry.BLOCKS.registerSimpleBlock(mesh.id.getPath(),
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5F).sound(SoundType.METAL));
            stock.add(items.registerSimpleBlockItem(block));
        }
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.MACHINERY) stock.forEach(i -> e.accept(i.get()));
        });
    }

    // Registry names are stable across datapack reloads. working_parts.py checks the set against the plans.
    static final List<String> NAMES = List.of(
            "riddle_mesh", "drying_beam", "annealing_rack", "beater_roll", "breaker_jaw", "bath_jacket", "cleaving_vise",
            "winnowing_fan", "scrubber_drum", "sample_prism", "orrery_mount", "contact_comb", "condensing_coil",
            "retort_throat", "descent_brake", "sighting_lens", "pearl_cradle", "anchor_yoke", "solar_collector",
            "acid_impeller", "injection_lens", "sintering_die", "vacuum_trap", "draught_valve", "index_wheel",
            "veil_prism", "tempering_tuyere", "earth_bus");
}
