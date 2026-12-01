package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ServerboundPivotPacket implements ModPacket {
   private float yaw;

   public ServerboundPivotPacket(float yaw) {
      this.yaw = yaw;
   }

   public ServerboundPivotPacket(FriendlyByteBuf buf) {
      this.yaw = buf.readFloat();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeFloat(this.yaw);
   }

   public boolean handle(Supplier<PacketContext> supplier) {
      PacketContext context = supplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            arborix.startPivot(this.yaw);
         }
      });
      return true;
   }
}
