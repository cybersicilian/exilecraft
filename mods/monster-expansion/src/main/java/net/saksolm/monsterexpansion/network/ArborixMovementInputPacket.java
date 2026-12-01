package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;
import net.saksolm.monsterexpansion.sounds.ModSounds;

public class ArborixMovementInputPacket {
   private final boolean hasInput;

   public ArborixMovementInputPacket(boolean hasInput) {
      this.hasInput = hasInput;
   }

   public static void encode(ArborixMovementInputPacket message, FriendlyByteBuf buffer) {
      buffer.writeBoolean(message.hasInput);
   }

   public static ArborixMovementInputPacket decode(FriendlyByteBuf buffer) {
      return new ArborixMovementInputPacket(buffer.readBoolean());
   }

   public static void handle(ArborixMovementInputPacket message, Supplier<Context> contextSupplier) {
      Context context = contextSupplier.get();
      context.enqueueWork(
         () -> {
            ServerPlayer player = context.getSender();
            if (player != null && player.getVehicle() instanceof ArborixEntity arborix && message.hasInput) {
               if (!arborix.hasMomentum() && !arborix.isInstantStopping()) {
                  ModNetwork.sendToClientsTracking(
                     new ArborixOneShotAnimationPacket(arborix.getId(), ArborixEntity.OneShotAnimation.MOUNT_STATE_CHANGE), arborix
                  );
                  arborix.level().playSound(null, arborix.blockPosition(), (SoundEvent)ModSounds.ARBORIX_VOCAL.get(), arborix.getSoundSource(), 1.5F, 1.0F);
               }

               arborix.setHasMomentum(true);
            }
         }
      );
      context.setPacketHandled(true);
   }
}
