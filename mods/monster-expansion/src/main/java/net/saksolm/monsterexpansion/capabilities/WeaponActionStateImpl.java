package net.saksolm.monsterexpansion.capabilities;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.WeaponStateSyncPacket;

public class WeaponActionStateImpl implements IWeaponActionState {
   private String currentAction = "IDLE";
   private String lastAction = "IDLE";
   private long actionStartTick = 0L;
   private int comboStage = 0;
   private long lastActionCompleteTick = 0L;
   private boolean canAct = true;
   private CompoundTag customData = new CompoundTag();
   private Player player;

   public void setPlayer(Player player) {
      this.player = player;
   }

   @Override
   public void syncToClient() {
      if (this.player != null && !this.player.level().isClientSide && this.player instanceof ServerPlayer serverPlayer) {
         ModNetwork.sendToPlayer(new WeaponStateSyncPacket(this.currentAction, this.canAct, this.customData.copy()), serverPlayer);
      }
   }

   @Override
   public String getCurrentAction() {
      return this.currentAction;
   }

   @Override
   public void setCurrentAction(String action) {
      if (!this.currentAction.equals(action)) {
         this.lastAction = this.currentAction;
      }

      this.currentAction = action;
   }

   @Override
   public String getLastAction() {
      return this.lastAction;
   }

   @Override
   public void setLastAction(String action) {
      this.lastAction = action;
   }

   @Override
   public long getActionStartTick() {
      return this.actionStartTick;
   }

   @Override
   public void setActionStartTick(long tick) {
      this.actionStartTick = tick;
   }

   @Override
   public int getComboStage() {
      return this.comboStage;
   }

   @Override
   public void setComboStage(int stage) {
      this.comboStage = stage;
   }

   @Override
   public long getLastActionCompleteTick() {
      return this.lastActionCompleteTick;
   }

   @Override
   public void setLastActionCompleteTick(long tick) {
      this.lastActionCompleteTick = tick;
   }

   @Override
   public boolean canAct() {
      return this.canAct;
   }

   @Override
   public void setCanAct(boolean canAct) {
      this.canAct = canAct;
   }

   @Override
   public CompoundTag getCustomData() {
      return this.customData;
   }

   @Override
   public void setCustomData(CompoundTag data) {
      this.customData = data;
      this.syncToClient();
   }

   @Override
   public void syncCustomDataToClient() {
      this.syncToClient();
   }

   @Override
   public void reset() {
      this.lastAction = this.currentAction;
      this.currentAction = "IDLE";
      this.actionStartTick = 0L;
      this.comboStage = 0;
      this.canAct = true;
      this.customData = new CompoundTag();
   }

   @Override
   public void copyFrom(IWeaponActionState source) {
      this.currentAction = source.getCurrentAction();
      this.lastAction = source.getLastAction();
      this.actionStartTick = source.getActionStartTick();
      this.comboStage = source.getComboStage();
      this.lastActionCompleteTick = source.getLastActionCompleteTick();
      this.canAct = source.canAct();
      this.customData = source.getCustomData().copy();
   }

   public CompoundTag serializeNBT() {
      CompoundTag tag = new CompoundTag();
      tag.putString("CurrentAction", this.currentAction);
      tag.putString("LastAction", this.lastAction);
      tag.putLong("ActionStartTick", this.actionStartTick);
      tag.putInt("ComboStage", this.comboStage);
      tag.putLong("LastActionCompleteTick", this.lastActionCompleteTick);
      tag.putBoolean("CanAct", this.canAct);
      tag.put("CustomData", this.customData);
      return tag;
   }

   public void deserializeNBT(CompoundTag tag) {
      this.currentAction = tag.getString("CurrentAction");
      this.lastAction = tag.contains("LastAction") ? tag.getString("LastAction") : "IDLE";
      this.actionStartTick = tag.getLong("ActionStartTick");
      this.comboStage = tag.getInt("ComboStage");
      this.lastActionCompleteTick = tag.getLong("LastActionCompleteTick");
      this.canAct = tag.getBoolean("CanAct");
      if (tag.contains("CustomData")) {
         this.customData = tag.getCompound("CustomData");
      }
   }
}
