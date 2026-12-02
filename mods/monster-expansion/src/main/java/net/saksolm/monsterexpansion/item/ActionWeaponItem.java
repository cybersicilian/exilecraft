package net.saksolm.monsterexpansion.item;

import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.saksolm.monsterexpansion.capabilities.IWeaponActionState;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;

public abstract class ActionWeaponItem extends TieredItem {
   public ActionWeaponItem(Tier tier, Properties properties) {
      super(tier, properties);
   }

   protected abstract void tick(Player var1, ItemStack var2, IWeaponActionState var3, Level var4, long var5);

   protected abstract boolean onActionPress(Player var1, ItemStack var2, IWeaponActionState var3, Level var4, long var5);

   protected abstract boolean onActionRelease(Player var1, ItemStack var2, IWeaponActionState var3, Level var4, long var5);

   protected abstract void onActionHold(Player var1, ItemStack var2, IWeaponActionState var3, Level var4, long var5, int var7);

   protected boolean canPerformAction(IWeaponActionState state) {
      return state.canAct();
   }

   protected void resetToIdle(IWeaponActionState state, Level level) {
      state.setCurrentAction("IDLE");
      state.setCanAct(true);
      state.setLastActionCompleteTick(level.getGameTime());
   }

   protected boolean isInComboWindow(IWeaponActionState state, Level level, long windowTicks) {
      long timeSinceLastAction = level.getGameTime() - state.getLastActionCompleteTick();
      return timeSinceLastAction <= windowTicks;
   }

   public boolean shouldBlockMovement(String currentAction) {
      return false;
   }

   public boolean useVanillaLeftClick() {
      return false;
   }

   public boolean shouldBlockInput(String currentAction) {
      return !currentAction.equals("IDLE");
   }

   public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
      if (entity instanceof Player player) {
         if (isSelected) {
            Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).ifPresent(state -> this.tick(player, stack, state, level, level.getGameTime()));
         }
      }
   }

   public void handleActionPress(Player player, ItemStack stack, Level level) {
      if (!level.isClientSide) {
         Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).ifPresent(state -> {
            boolean consumed = this.onActionPress(player, stack, state, level, level.getGameTime());
            if (consumed) {
               state.syncToClient();
            }
         });
      }
   }

   public void handleActionRelease(Player player, ItemStack stack, Level level) {
      if (!level.isClientSide) {
         Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).ifPresent(state -> {
            boolean consumed = this.onActionRelease(player, stack, state, level, level.getGameTime());
            if (consumed) {
               state.syncToClient();
            }
         });
      }
   }

   public void handleActionHold(Player player, ItemStack stack, Level level, int holdDuration) {
      if (!level.isClientSide) {
         Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE))
            .ifPresent(state -> this.onActionHold(player, stack, state, level, level.getGameTime(), holdDuration));
      }
   }
}
