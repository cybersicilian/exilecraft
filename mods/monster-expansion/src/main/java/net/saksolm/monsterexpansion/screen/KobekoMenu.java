package net.saksolm.monsterexpansion.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.item.IKobekoArmor;

public class KobekoMenu extends AbstractContainerMenu {
   public final KobekoEntity kobeko;

   public KobekoMenu(int pContainerId, Inventory pPlayerInventory, KobekoEntity kobeko) {
      super((MenuType)ModMenuTypes.KOBEKO_MENU.get(), pContainerId);
      this.kobeko = kobeko;
      this.addSlot(new Slot(kobeko.inventory, 0, 44, 16) {
         public boolean mayPlace(ItemStack stack) {
            if (stack.getItem() instanceof IKobekoArmor armor && armor.getArmorType() == IKobekoArmor.ArmorSlot.HELMET) {
               return true;
            }

            return false;
         }
      });
      this.addSlot(new Slot(kobeko.inventory, 1, 44, 34) {
         public boolean mayPlace(ItemStack stack) {
            if (stack.getItem() instanceof IKobekoArmor armor && armor.getArmorType() == IKobekoArmor.ArmorSlot.CHESTPLATE) {
               return true;
            }

            return false;
         }
      });
      this.addSlot(new Slot(kobeko.inventory, 2, 44, 52) {
         public boolean mayPlace(ItemStack stack) {
            return stack.getAttributeModifiers().modifiers().stream().anyMatch(e -> e.attribute().is(Attributes.ATTACK_DAMAGE) && e.slot().test(EquipmentSlot.MAINHAND));
         }
      });
      this.addSlot(new Slot(kobeko.inventory, 3, 116, 16));
      this.addSlot(new Slot(kobeko.inventory, 4, 116, 34));
      this.addSlot(new Slot(kobeko.inventory, 5, 116, 52));

      for (int i = 0; i < 3; i++) {
         for (int j = 0; j < 9; j++) {
            this.addSlot(new Slot(pPlayerInventory, j + i * 9 + 9, 8 + j * 18, 74 + i * 18));
         }
      }

      for (int k = 0; k < 9; k++) {
         this.addSlot(new Slot(pPlayerInventory, k, 8 + k * 18, 132));
      }
   }

   public KobekoMenu(int pContainerId, Inventory pPlayerInventory, FriendlyByteBuf extraData) {
      this(pContainerId, pPlayerInventory, (KobekoEntity)Minecraft.getInstance().level.getEntity(extraData.readInt()));
   }

   public boolean clickMenuButton(Player pPlayer, int pId) {
      if (!this.kobeko.isOwnedBy(pPlayer)) {
         return false;
      } else {
         switch (pId) {
            case 0:
               this.kobeko.setTamedBehavior(KobekoEntity.TamedBehavior.AGGRESSIVE);
               break;
            case 1:
               this.kobeko.setTamedBehavior(KobekoEntity.TamedBehavior.NEUTRAL);
               break;
            case 2:
               this.kobeko.setTamedBehavior(KobekoEntity.TamedBehavior.PASSIVE);
               break;
            case 3:
               this.kobeko.setTamedStance(KobekoEntity.TamedStance.FOLLOWING);
               break;
            case 4:
               this.kobeko.setTamedStance(KobekoEntity.TamedStance.SITTING);
               break;
            case 5:
               this.kobeko.setTamedStance(KobekoEntity.TamedStance.WANDERING);
         }

         return true;
      }
   }

   public ItemStack quickMoveStack(Player pPlayer, int pIndex) {
      return ItemStack.EMPTY;
   }

   public boolean stillValid(Player pPlayer) {
      return this.kobeko.isAlive() && this.kobeko.distanceTo(pPlayer) < 8.0F;
   }
}
