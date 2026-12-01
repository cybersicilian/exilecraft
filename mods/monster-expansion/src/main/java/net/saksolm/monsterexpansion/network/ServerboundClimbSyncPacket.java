package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ServerboundClimbSyncPacket {
   private final float wallYaw;
   private final int direction;
   private final float inputX;
   private final float inputY;

   public ServerboundClimbSyncPacket(float wallYaw, int direction, float inputX, float inputY) {
      this.wallYaw = wallYaw;
      this.direction = direction;
      this.inputX = inputX;
      this.inputY = inputY;
   }

   public ServerboundClimbSyncPacket(FriendlyByteBuf buf) {
      this.wallYaw = buf.readFloat();
      this.direction = buf.readVarInt();
      this.inputX = buf.readFloat();
      this.inputY = buf.readFloat();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeFloat(this.wallYaw);
      buf.writeVarInt(this.direction);
      buf.writeFloat(this.inputX);
      buf.writeFloat(this.inputY);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            arborix.setClimbWallYaw(this.wallYaw);
            arborix.setClimbDirection(this.direction);
            arborix.setClimbInputX(this.inputX);
            arborix.setClimbInputY(this.inputY);
         }
      });
      return true;
   }
}
