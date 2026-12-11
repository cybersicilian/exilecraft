package net.saksolm.monsterexpansion.network;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.item.ActionWeaponItem;
import net.saksolm.monsterexpansion.item.MonsterWeapons;

public class WeaponActionPacket implements ModPacket {
   private final String actionType;
   private final boolean isHolding;
   private final boolean isRightClickHeld;

   public WeaponActionPacket(String actionType, boolean isHolding, boolean isRightClickHeld) {
      this.actionType = actionType;
      this.isHolding = isHolding;
      this.isRightClickHeld = isRightClickHeld;
   }

   public static void encode(WeaponActionPacket msg, FriendlyByteBuf buf) {
      buf.writeUtf(msg.actionType);
      buf.writeBoolean(msg.isHolding);
      buf.writeBoolean(msg.isRightClickHeld);
   }

   public static WeaponActionPacket decode(FriendlyByteBuf buf) {
      return new WeaponActionPacket(buf.readUtf(), buf.readBoolean(), buf.readBoolean());
   }

   public static void handle(WeaponActionPacket msg, Supplier<PacketContext> ctx) {
      ctx.get()
         .enqueueWork(
            () -> {
               ServerPlayer player = ctx.get().getSender();
               if (player != null) {
                  ItemStack mainHandItem = player.getMainHandItem();
                  if (MonsterWeapons.of(mainHandItem) instanceof ActionWeaponItem weapon) {
                     Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE))
                        .ifPresent(state -> state.getCustomData().putBoolean("RightClickHeld", msg.isRightClickHeld));
                     String var7 = msg.actionType;
                     switch (var7) {
                        case "PRESS":
                           weapon.handleActionPress(player, mainHandItem, player.level());
                           break;
                        case "RELEASE":
                           weapon.handleActionRelease(player, mainHandItem, player.level());
                           break;
                        case "HOLD":
                           weapon.handleActionHold(player, mainHandItem, player.level(), 0);
                     }
                  }
               }
            }
         );
      ctx.get().setPacketHandled(true);
   }

   public String getActionType() {
      return this.actionType;
   }

   public boolean isHolding() {
      return this.isHolding;
   }

   public boolean isRightClickHeld() {
      return this.isRightClickHeld;
   }
}
