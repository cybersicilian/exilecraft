package net.saksolm.monsterexpansion.util;

import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Upstream kept small per-stack flags in the stack's NBT; on 1.21.1 they live in the stack's custom_data component. */
public final class StackData {
   private StackData() {
   }

   /** A copy of the stack's custom data (empty when it has none). */
   public static CompoundTag read(ItemStack stack) {
      return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
   }

   public static void update(ItemStack stack, Consumer<CompoundTag> updater) {
      CustomData.update(DataComponents.CUSTOM_DATA, stack, updater);
   }
}
