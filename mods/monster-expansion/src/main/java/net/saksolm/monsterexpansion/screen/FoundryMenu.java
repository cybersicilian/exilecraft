package net.saksolm.monsterexpansion.screen;

import net.saksolm.monsterexpansion.recipe.FoundryInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.saksolm.monsterexpansion.block.ModBlocks;
import net.saksolm.monsterexpansion.recipe.FoundryRecipe;

public class FoundryMenu extends AbstractContainerMenu {
   private static final int CRAFTING_GRID_SIZE = 5;
   private static final int RESULT_SLOT_INDEX = 25;
   private final int containerSize = 25;
   private final ContainerLevelAccess access;
   private final Player player;
   private final ResultContainer resultContainer = new ResultContainer();
   private final FoundryMenu.FoundryCraftingContainer craftingContainer;

   public FoundryMenu(int pContainerId, Inventory pPlayerInventory, FriendlyByteBuf pBuffer) {
      this(pContainerId, pPlayerInventory, ContainerLevelAccess.create(pPlayerInventory.player.level(), pBuffer.readBlockPos()));
   }

   public FoundryMenu(int pContainerId, Inventory pPlayerInventory, ContainerLevelAccess pAccess) {
      super((MenuType)ModBlocks.FOUNDRY_MENU.get(), pContainerId);
      this.access = pAccess;
      this.player = pPlayerInventory.player;
      this.craftingContainer = new FoundryMenu.FoundryCraftingContainer(5, 5);

      for (int row = 0; row < 5; row++) {
         for (int col = 0; col < 5; col++) {
            this.addSlot(new Slot(this.craftingContainer, col + row * 5, 17 + col * 18, 19 + row * 18));
         }
      }

      this.addSlot(new FoundryResultSlot(pPlayerInventory.player, this.craftingContainer, this.resultContainer, 25, 147, 56));

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(pPlayerInventory, col + row * 9 + 9, 12 + col * 18, 127 + row * 18));
         }
      }

      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(pPlayerInventory, col, 12 + col * 18, 185));
      }
   }

   public ItemStack quickMoveStack(Player pPlayer, int pIndex) {
      ItemStack itemstack = ItemStack.EMPTY;
      Slot slot = (Slot)this.slots.get(pIndex);
      if (slot != null && slot.hasItem()) {
         ItemStack itemstack1 = slot.getItem();
         itemstack = itemstack1.copy();
         int craftGridSlots = 25;
         int resultSlot = 25;
         int playerInvStart = craftGridSlots + 1;
         int playerInvEnd = this.slots.size();
         if (pIndex == resultSlot) {
            this.access.execute((level, pos) -> itemstack1.getItem().onCraftedBy(itemstack1, level, pPlayer));
            if (!this.moveItemStackTo(itemstack1, playerInvStart, playerInvEnd, true)) {
               return ItemStack.EMPTY;
            }

            slot.onQuickCraft(itemstack1, itemstack);
         } else if (pIndex >= playerInvStart && pIndex < playerInvEnd) {
            if (!this.moveItemStackTo(itemstack1, 0, craftGridSlots, false)) {
               return ItemStack.EMPTY;
            }
         } else if (pIndex >= 0 && pIndex < craftGridSlots && !this.moveItemStackTo(itemstack1, playerInvStart, playerInvEnd, true)) {
            return ItemStack.EMPTY;
         }

         if (itemstack1.isEmpty()) {
            slot.set(ItemStack.EMPTY);
         } else {
            slot.setChanged();
         }

         if (itemstack1.getCount() == itemstack.getCount()) {
            return ItemStack.EMPTY;
         }

         slot.onTake(pPlayer, itemstack1);
         this.broadcastChanges();
      }

      return itemstack;
   }

   public boolean stillValid(Player pPlayer) {
      return stillValid(this.access, pPlayer, (Block)ModBlocks.FOUNDRY.get());
   }

   public void slotsChanged(Container pContainer) {
      this.access.execute((level, pos) -> updateCraftingResult(this, level, this.player, this.craftingContainer, this.resultContainer));
   }

   protected static void updateCraftingResult(
      AbstractContainerMenu pMenu, Level pLevel, Player pPlayer, CraftingContainer pCraftingContainer, ResultContainer pResultContainer
   ) {
      if (!pLevel.isClientSide) {
         RecipeManager recipeManager = pLevel.getRecipeManager();
         FoundryInput input = FoundryInput.of(pCraftingContainer);
         Optional<RecipeHolder<FoundryRecipe>> optionalRecipe = recipeManager.getRecipeFor(ModBlocks.FOUNDRY_RECIPE_TYPE.get(), input, pLevel);
         if (optionalRecipe.isPresent()) {
            RecipeHolder<FoundryRecipe> foundryRecipe = optionalRecipe.get();
            pResultContainer.setRecipeUsed(foundryRecipe);
            pResultContainer.setItem(0, foundryRecipe.value().assemble(input, pLevel.registryAccess()));
         } else {
            pResultContainer.setItem(0, ItemStack.EMPTY);
         }

         pMenu.broadcastChanges();
      }
   }

   public void removed(Player pPlayer) {
      super.removed(pPlayer);
      this.access.execute((p_39785_, p_39786_) -> this.clearContainer(pPlayer, this.craftingContainer));
   }

   private class FoundryCraftingContainer implements CraftingContainer {
      private final NonNullList<ItemStack> internalInventory;
      private final int width;
      private final int height;

      public FoundryCraftingContainer(int width, int height) {
         this.width = width;
         this.height = height;
         this.internalInventory = NonNullList.withSize(width * height, ItemStack.EMPTY);
      }

      public int getContainerSize() {
         return this.internalInventory.size();
      }

      public boolean isEmpty() {
         for (ItemStack stack : this.internalInventory) {
            if (!stack.isEmpty()) {
               return false;
            }
         }

         return true;
      }

      public ItemStack getItem(int i) {
         return (ItemStack)this.internalInventory.get(i);
      }

      public ItemStack removeItem(int i, int i1) {
         ItemStack itemstack = ItemStack.EMPTY;
         if (i >= 0 && i < this.internalInventory.size()) {
            itemstack = (ItemStack)this.internalInventory.get(i);
            if (itemstack.getCount() > i1) {
               itemstack = itemstack.split(i1);
            } else {
               this.internalInventory.set(i, ItemStack.EMPTY);
            }
         }

         if (!itemstack.isEmpty()) {
            this.setChanged();
         }

         return itemstack;
      }

      public ItemStack removeItemNoUpdate(int i) {
         ItemStack itemstack = ItemStack.EMPTY;
         if (i >= 0 && i < this.internalInventory.size()) {
            itemstack = (ItemStack)this.internalInventory.get(i);
            this.internalInventory.set(i, ItemStack.EMPTY);
         }

         return itemstack;
      }

      public void setItem(int i, ItemStack itemStack) {
         this.internalInventory.set(i, itemStack);
         this.setChanged();
      }

      public void setChanged() {
         FoundryMenu.this.slotsChanged(this);
      }

      public boolean stillValid(Player player) {
         return true;
      }

      public int getWidth() {
         return this.width;
      }

      public int getHeight() {
         return this.height;
      }

      public List<ItemStack> getItems() {
         return this.internalInventory;
      }

      public void clearContent() {
         this.internalInventory.clear();
      }

      public void fillStackedContents(StackedContents stackedContents) {
         for (ItemStack stack : this.internalInventory) {
            stackedContents.accountStack(stack);
         }
      }
   }
}
