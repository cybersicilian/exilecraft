package com.cybersicilian.exile_core.multiblock.installation;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Physical stock for workshop assembly and the matching service caps. No ticking block entities. */
public final class InstallationParts {
    private InstallationParts() {}

    public static void init(IEventBus bus) {
        var blocks = DeferredRegister.createBlocks(ExileCore.MODID);
        var items = DeferredRegister.createItems(ExileCore.MODID);
        List<DeferredItem<BlockItem>> parts = new ArrayList<>();
        for (var plan : Installation.ALL) {
            if (plan.part() == null) continue;
            var block = blocks.register(plan.path(), () -> new Block(Block.Properties.of()
                    .strength(2f).sound(SoundType.METAL).noOcclusion()) {
                @Override public MutableComponent getName() {
                    return Component.translatableWithFallback(getDescriptionId(), plan.title());
                }
            });
            parts.add(items.register(plan.path(), () -> new BlockItem(block.get(), new Item.Properties()) {
                @Override public Component getName(ItemStack stack) { return getBlock().getName(); }
            }));
        }
        blocks.register(bus);
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeSections.MACHINERY) parts.forEach(p -> event.accept(p.get()));
        });
    }
}
