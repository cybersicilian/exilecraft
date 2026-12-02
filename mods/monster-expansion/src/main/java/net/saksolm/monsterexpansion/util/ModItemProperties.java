package net.saksolm.monsterexpansion.util;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.saksolm.monsterexpansion.item.ModItems;

public class ModItemProperties {
   public static void addCustomItemProperties() {
      makeShieldBlockingProperty((Item)ModItems.SPIRE_SHELL_BULWARK.get());
   }

   private static void makeShieldBlockingProperty(Item item) {
      ItemProperties.register(item, ResourceLocation.withDefaultNamespace("blocking"), (pStack, pLevel, pEntity, pSeed) -> {
         if (pEntity != null && pEntity.isUsingItem() && pEntity.getUseItem() == pStack) {
            return StackData.read(pStack).getBoolean("IsCharging") ? 0.0F : 1.0F;
         } else {
            return 0.0F;
         }
      });
   }
}
