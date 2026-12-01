package net.saksolm.monsterexpansion.screen;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.item.IArborixCosmetic;

public class ArborixMenu extends AbstractContainerMenu {
   public final ArborixEntity arborix;

   public ArborixMenu(int pContainerId, Inventory pPlayerInventory, ArborixEntity entity) {
      super((MenuType)ModMenuTypes.ARBORIX_MENU.get(), pContainerId);
      this.arborix = entity;
      this.addSlot(new Slot(this.arborix.inventory, 0, 80, 18) {
         public boolean mayPlace(ItemStack stack) {
            return stack.is(Items.SADDLE);
         }

         public void setChanged() {
            ArborixMenu.this.arborix.inventory.setChanged();
            super.setChanged();
         }
      });
      this.addSlot(new Slot(this.arborix.inventory, 1, 8, 18) {
         public boolean mayPlace(ItemStack stack) {
            if (stack.getItem() instanceof IArborixCosmetic cosmetic && cosmetic.getCosmeticSlot() == IArborixCosmetic.CosmeticSlot.HEAD) {
               return true;
            }

            return false;
         }

         public void setChanged() {
            ArborixMenu.this.arborix.inventory.setChanged();
            super.setChanged();
         }
      });
      this.addSlot(new Slot(this.arborix.inventory, 2, 8, 36) {
         public boolean mayPlace(ItemStack stack) {
            if (stack.getItem() instanceof IArborixCosmetic cosmetic && cosmetic.getCosmeticSlot() == IArborixCosmetic.CosmeticSlot.CHEST) {
               return true;
            }

            return false;
         }

         public void setChanged() {
            ArborixMenu.this.arborix.inventory.setChanged();
            super.setChanged();
         }
      });
      this.addSlot(new Slot(this.arborix.inventory, 3, 8, 54) {
         public boolean mayPlace(ItemStack stack) {
            if (stack.getItem() instanceof IArborixCosmetic cosmetic && cosmetic.getCosmeticSlot() == IArborixCosmetic.CosmeticSlot.TAIL) {
               return true;
            }

            return false;
         }

         public void setChanged() {
            ArborixMenu.this.arborix.inventory.setChanged();
            super.setChanged();
         }
      });

      for (int i = 0; i < 3; i++) {
         for (int j = 0; j < 9; j++) {
            this.addSlot(new Slot(pPlayerInventory, j + i * 9 + 9, 8 + j * 18, 84 + i * 18));
         }
      }

      for (int k = 0; k < 9; k++) {
         this.addSlot(new Slot(pPlayerInventory, k, 8 + k * 18, 142));
      }
   }

   public ArborixMenu(int pContainerId, Inventory pPlayerInventory, FriendlyByteBuf extraData) {
      this(pContainerId, pPlayerInventory, (ArborixEntity)pPlayerInventory.player.level().getEntity(extraData.readInt()));
   }

   public boolean clickMenuButton(Player pPlayer, int pId) {
      if (!this.arborix.isOwnedBy(pPlayer)) {
         return false;
      } else {
         switch (pId) {
            case 0:
               this.arborix.setBehaviorState(ArborixEntity.BehaviorState.FOLLOW);
               break;
            case 1:
               this.arborix.setBehaviorState(ArborixEntity.BehaviorState.SIT);
               break;
            case 2:
               this.arborix.setBehaviorState(ArborixEntity.BehaviorState.WANDER);
         }

         return true;
      }
   }

   public ItemStack quickMoveStack(Player pPlayer, int pIndex) {
      ItemStack itemstack = ItemStack.EMPTY;
      Slot slot = (Slot)this.slots.get(pIndex);
      if (slot != null && slot.hasItem()) {
         ItemStack itemstack1 = slot.getItem();
         itemstack = itemstack1.copy();
         if (pIndex < 4) {
            if (!this.moveItemStackTo(itemstack1, 4, 40, true)) {
               return ItemStack.EMPTY;
            }
         } else if (!this.moveItemStackTo(itemstack1, 0, 4, false)) {
            return ItemStack.EMPTY;
         }

         if (itemstack1.isEmpty()) {
            slot.set(ItemStack.EMPTY);
         } else {
            slot.setChanged();
         }
      }

      return itemstack;
   }

   public boolean stillValid(Player pPlayer) {
      return this.arborix.isAlive() && this.arborix.distanceTo(pPlayer) < 8.0F;
   }
}
