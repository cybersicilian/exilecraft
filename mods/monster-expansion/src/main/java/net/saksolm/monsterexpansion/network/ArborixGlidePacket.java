package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixGlidePacket {
   private final boolean wasClimbing;

   public ArborixGlidePacket(boolean wasClimbing) {
      this.wasClimbing = wasClimbing;
   }

   public static void encode(ArborixGlidePacket message, FriendlyByteBuf buffer) {
      buffer.writeBoolean(message.wasClimbing);
   }

   public static ArborixGlidePacket decode(FriendlyByteBuf buffer) {
      return new ArborixGlidePacket(buffer.readBoolean());
   }

   public static void handle(ArborixGlidePacket message, Supplier<Context> contextSupplier) {
      Context context = contextSupplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            if (message.wasClimbing) {
               arborix.startClimbJump();
            } else {
               arborix.handleGlideInput();
            }
         }
      });
      context.setPacketHandled(true);
   }
}
