package net.saksolm.monsterexpansion.screen;

import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.saksolm.monsterexpansion.block.ModBlocks;
import net.saksolm.monsterexpansion.recipe.FoundryRecipe;
import net.saksolm.monsterexpansion.recipe.FoundryTriggers;

public class FoundryResultSlot extends ResultSlot {
   private final CraftingContainer craftSlots;
   private final Player player;

   public FoundryResultSlot(Player pPlayer, CraftingContainer pCraftSlots, Container pContainer, int pSlot, int pX, int pY) {
      super(pPlayer, pCraftSlots, pContainer, pSlot, pX, pY);
      this.player = pPlayer;
      this.craftSlots = pCraftSlots;
   }

   public void onTake(Player pPlayer, ItemStack pStack) {
      super.onTake(pPlayer, pStack);
      Optional<FoundryRecipe> optionalRecipe = this.player
         .level()
         .getRecipeManager()
         .getRecipeFor((RecipeType)ModBlocks.FOUNDRY_RECIPE_TYPE.get(), this.craftSlots, this.player.level());
      if (optionalRecipe.isPresent()) {
         FoundryRecipe recipe = optionalRecipe.get();
         if (!this.player.level().isClientSide && this.player instanceof ServerPlayer) {
            ResourceLocation recipeId = recipe.getId();
            FoundryTriggers.FOUNDRY_CRAFTED.trigger((ServerPlayer)this.player, recipeId);
         }

         NonNullList<ItemStack> remainingItems = recipe.getRemainingItems(this.craftSlots);

         for (int i = 0; i < this.craftSlots.getContainerSize(); i++) {
            ItemStack oldItem = this.craftSlots.getItem(i);
            if (!oldItem.isEmpty()) {
               this.craftSlots.removeItem(i, 1);
            }
         }

         for (int ix = 0; ix < remainingItems.size(); ix++) {
            ItemStack remaining = (ItemStack)remainingItems.get(ix);
            if (!remaining.isEmpty()) {
               ItemStack oldItem = this.craftSlots.getItem(ix);
               if (!oldItem.isEmpty() && oldItem.isEdible()) {
                  if (!this.player.getInventory().add(remaining)) {
                     this.player.drop(remaining, false);
                  }
               } else {
                  this.craftSlots.setItem(ix, remaining);
               }
            }
         }
      }
   }
}
