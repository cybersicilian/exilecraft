package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixAutoPilotPacket {
   private final int mode;
   private final BlockPos targetPos;
   private final int targetEntityId;

   public ArborixAutoPilotPacket(BlockPos targetPos) {
      this.mode = 1;
      this.targetPos = targetPos;
      this.targetEntityId = -1;
   }

   public ArborixAutoPilotPacket(int targetEntityId) {
      this.mode = 2;
      this.targetPos = BlockPos.ZERO;
      this.targetEntityId = targetEntityId;
   }

   public ArborixAutoPilotPacket() {
      this.mode = 0;
      this.targetPos = BlockPos.ZERO;
      this.targetEntityId = -1;
   }

   public static void encode(ArborixAutoPilotPacket message, FriendlyByteBuf buffer) {
      buffer.writeInt(message.mode);
      buffer.writeBlockPos(message.targetPos);
      buffer.writeInt(message.targetEntityId);
   }

   public static ArborixAutoPilotPacket decode(FriendlyByteBuf buffer) {
      int mode = buffer.readInt();
      BlockPos pos = buffer.readBlockPos();
      int entId = buffer.readInt();
      if (mode == 0) {
         return new ArborixAutoPilotPacket();
      } else {
         return mode == 2 ? new ArborixAutoPilotPacket(entId) : new ArborixAutoPilotPacket(pos);
      }
   }

   public static void handle(ArborixAutoPilotPacket message, Supplier<Context> contextSupplier) {
      Context context = contextSupplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null && player.getVehicle() instanceof ArborixEntity arborix) {
            if (message.mode == 0) {
               arborix.cancelAutoPilot();
            } else if (message.mode == 1) {
               arborix.setLocationTarget(message.targetPos);
            } else if (message.mode == 2) {
               Entity target = player.level().getEntity(message.targetEntityId);
               if (target != null) {
                  arborix.setBattleTarget(target);
               }
            }
         }
      });
      context.setPacketHandled(true);
   }
}
