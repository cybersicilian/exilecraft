package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ServerboundClimbPacket {
   private float wallYaw;
   private boolean start;

   public ServerboundClimbPacket(float wallYaw, boolean start) {
      this.wallYaw = wallYaw;
      this.start = start;
   }

   public ServerboundClimbPacket(FriendlyByteBuf buf) {
      this.wallYaw = buf.readFloat();
      this.start = buf.readBoolean();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeFloat(this.wallYaw);
      buf.writeBoolean(this.start);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            if (this.start) {
               arborix.startClimbing(this.wallYaw);
            } else {
               arborix.stopClimbing();
            }
         }
      });
      return true;
   }
}
