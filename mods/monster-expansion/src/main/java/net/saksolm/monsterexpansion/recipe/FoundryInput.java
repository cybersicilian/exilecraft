package net.saksolm.monsterexpansion.recipe;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** The foundry's whole 5x5 grid, row-major and untrimmed, as upstream's recipe indexed it. */
public record FoundryInput(List<ItemStack> items) implements RecipeInput {
   public static FoundryInput of(Container container) {
      List<ItemStack> items = new ArrayList<>(container.getContainerSize());
      for (int i = 0; i < container.getContainerSize(); i++) {
         items.add(container.getItem(i));
      }
      return new FoundryInput(items);
   }

   @Override
   public ItemStack getItem(int index) {
      return this.items.get(index);
   }

   @Override
   public int size() {
      return this.items.size();
   }
}
