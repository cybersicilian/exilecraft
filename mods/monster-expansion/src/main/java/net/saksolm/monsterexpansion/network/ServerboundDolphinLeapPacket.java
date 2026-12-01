package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ServerboundDolphinLeapPacket {
   private boolean start;

   public ServerboundDolphinLeapPacket(boolean start) {
      this.start = start;
   }

   public ServerboundDolphinLeapPacket(FriendlyByteBuf buf) {
      this.start = buf.readBoolean();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeBoolean(this.start);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            if (this.start) {
               arborix.startDolphinLeap();
            } else {
               arborix.endDolphinLeap(false);
            }
         }
      });
      return true;
   }
}
