package com.cybersicilian.exile.compat.trains;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/** Our variants of a mod's part go in whichever creative tab holds that mod's own part, so they sit with their kin. */
final class TrainTabs {
    private TrainTabs() {}

    static void after(IEventBus modBus, ResourceLocation kin, List<? extends ItemLike> ours) {
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            Item base = BuiltInRegistries.ITEM.get(kin);
            if (ours.isEmpty() || event.getParentEntries().stream().noneMatch(s -> s.is(base))) return;
            for (ItemLike part : ours) event.accept(part);
        });
    }
}
