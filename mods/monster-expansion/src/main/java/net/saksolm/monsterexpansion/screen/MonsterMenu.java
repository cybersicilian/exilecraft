package net.saksolm.monsterexpansion.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class MonsterMenu extends AbstractContainerMenu {
   public final AbstractLargeMonster<?, ?> largeMonster;

   public MonsterMenu(int pContainerId, Inventory pPlayerInventory, AbstractLargeMonster<?, ?> largeMonster) {
      super((MenuType)ModMenuTypes.SKRYTHE_MENU.get(), pContainerId);
      this.largeMonster = largeMonster;
   }

   public MonsterMenu(int pContainerId, Inventory pPlayerInventory, FriendlyByteBuf extraData) {
      this(pContainerId, pPlayerInventory, (AbstractLargeMonster<?, ?>)Minecraft.getInstance().level.getEntity(extraData.readInt()));
   }

   public boolean clickMenuButton(Player pPlayer, int pId) {
      switch (pId) {
         case 0:
            this.largeMonster.setTamedBehavior(AbstractLargeMonster.TamedBehavior.AGGRESSIVE);
            break;
         case 1:
            this.largeMonster.setTamedBehavior(AbstractLargeMonster.TamedBehavior.NEUTRAL);
            break;
         case 2:
            this.largeMonster.setTamedBehavior(AbstractLargeMonster.TamedBehavior.PASSIVE);
            break;
         case 3:
            this.largeMonster.setTamedStance(AbstractLargeMonster.TamedStance.FOLLOWING);
            break;
         case 4:
            this.largeMonster.setTamedStance(AbstractLargeMonster.TamedStance.SITTING);
            break;
         case 5:
            this.largeMonster.setTamedStance(AbstractLargeMonster.TamedStance.WANDERING);
      }

      return true;
   }

   public ItemStack quickMoveStack(Player pPlayer, int pIndex) {
      return ItemStack.EMPTY;
   }

   public boolean stillValid(Player pPlayer) {
      return true;
   }
}
