package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixMountStatePacket implements ModPacket {
   private final boolean increase;

   public ArborixMountStatePacket(boolean increase) {
      this.increase = increase;
   }

   public static void encode(ArborixMountStatePacket message, FriendlyByteBuf buffer) {
      buffer.writeBoolean(message.increase);
   }

   public static ArborixMountStatePacket decode(FriendlyByteBuf buffer) {
      return new ArborixMountStatePacket(buffer.readBoolean());
   }

   public static void handle(ArborixMountStatePacket message, Supplier<PacketContext> contextSupplier) {
      PacketContext context = contextSupplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            if (message.increase) {
               arborix.increaseMountState();
            } else if (!arborix.handleSprintPress()) {
               arborix.decreaseMountState();
            }
         }
      });
      context.setPacketHandled(true);
   }
}
