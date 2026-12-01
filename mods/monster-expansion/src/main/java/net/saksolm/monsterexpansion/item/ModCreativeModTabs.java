package net.saksolm.monsterexpansion.item;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.saksolm.monsterexpansion.block.ModBlocks;

public class ModCreativeModTabs {
   public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "monsterexpansion");
   public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MONSTEREXPANSION_TAB = CREATIVE_MODE_TABS.register(
      "monsterexpansion_tab",
      () -> CreativeModeTab.builder()
            .icon(() -> new ItemStack((ItemLike)ModItems.SKRYTHE_FANG.get()))
            .title(Component.translatable("creativetab.monsterexpansion_tab"))
            .displayItems((itemDisplayParameters, output) -> {
               for (DeferredHolder<Item, ? extends Item> item : ModItems.ITEMS.getEntries()) {
                  output.accept((ItemLike)item.get());
               }

               output.accept((ItemLike)ModBlocks.FOUNDRY.get());
            })
            .build()
   );

   public static void register(IEventBus eventBus) {
      CREATIVE_MODE_TABS.register(eventBus);
   }
}
