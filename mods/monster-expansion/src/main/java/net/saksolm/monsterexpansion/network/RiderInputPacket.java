package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.SkrytheEntity;

public class RiderInputPacket {
   private final boolean isJumping;
   private final boolean isDescending;

   public RiderInputPacket(boolean isJumping, boolean isDescending) {
      this.isJumping = isJumping;
      this.isDescending = isDescending;
   }

   public static void encode(RiderInputPacket message, FriendlyByteBuf buffer) {
      buffer.writeBoolean(message.isJumping);
      buffer.writeBoolean(message.isDescending);
   }

   public static RiderInputPacket decode(FriendlyByteBuf buffer) {
      return new RiderInputPacket(buffer.readBoolean(), buffer.readBoolean());
   }

   public static void handle(RiderInputPacket message, Supplier<Context> contextSupplier) {
      Context context = contextSupplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof SkrytheEntity skrythe) {
            skrythe.setRiderAscending(message.isJumping);
            skrythe.setRiderDescending(message.isDescending);
         }
      });
      context.setPacketHandled(true);
   }
}
