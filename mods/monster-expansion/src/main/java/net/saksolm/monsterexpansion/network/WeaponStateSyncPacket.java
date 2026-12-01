package net.saksolm.monsterexpansion.network;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.saksolm.monsterexpansion.util.DistExecutor;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;

public class WeaponStateSyncPacket implements ModPacket {
   private final String currentAction;
   private final boolean canAct;
   private final CompoundTag customData;

   public WeaponStateSyncPacket(String currentAction, boolean canAct, CompoundTag customData) {
      this.currentAction = currentAction;
      this.canAct = canAct;
      this.customData = customData;
   }

   public static void encode(WeaponStateSyncPacket msg, FriendlyByteBuf buf) {
      buf.writeUtf(msg.currentAction);
      buf.writeBoolean(msg.canAct);
      buf.writeNbt(msg.customData);
   }

   public static WeaponStateSyncPacket decode(FriendlyByteBuf buf) {
      String action = buf.readUtf();
      boolean canAct = buf.readBoolean();
      CompoundTag data = buf.readNbt();
      return new WeaponStateSyncPacket(action, canAct, data != null ? data : new CompoundTag());
   }

   public static void handle(WeaponStateSyncPacket msg, Supplier<PacketContext> ctx) {
      PacketContext context = ctx.get();
      context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WeaponStateSyncPacket.ClientPacketHandler.handle(msg)));
      context.setPacketHandled(true);
   }

   public static class ClientPacketHandler {
      public static void handle(WeaponStateSyncPacket msg) {
         Minecraft mc = Minecraft.getInstance();
         Player player = mc.player;
         if (player != null) {
            Optional.ofNullable(player.getCapability(ModCapabilities.WEAPON_ACTION_STATE)).ifPresent(state -> {
               state.setCurrentAction(msg.currentAction);
               state.setCanAct(msg.canAct);
               state.setCustomData(msg.customData.copy());
            });
         }
      }
   }
}
