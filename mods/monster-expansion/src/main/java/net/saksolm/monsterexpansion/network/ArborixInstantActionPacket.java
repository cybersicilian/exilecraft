package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixInstantActionPacket {
   private final boolean isMaxSpeed;

   public ArborixInstantActionPacket(boolean isMaxSpeed) {
      this.isMaxSpeed = isMaxSpeed;
   }

   public static void encode(ArborixInstantActionPacket message, FriendlyByteBuf buffer) {
      buffer.writeBoolean(message.isMaxSpeed);
   }

   public static ArborixInstantActionPacket decode(FriendlyByteBuf buffer) {
      return new ArborixInstantActionPacket(buffer.readBoolean());
   }

   public static void handle(ArborixInstantActionPacket message, Supplier<Context> contextSupplier) {
      Context context = contextSupplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            if (message.isMaxSpeed) {
               arborix.startInstantMaxSpeed();
            } else {
               arborix.startInstantStop();
            }
         }
      });
      context.setPacketHandled(true);
   }
}
