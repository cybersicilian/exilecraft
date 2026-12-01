package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;

public class ClientboundAnimationSpeedPacket {
   private final int entityId;
   private final float speed;

   public ClientboundAnimationSpeedPacket(int entityId, float speed) {
      this.entityId = entityId;
      this.speed = speed;
   }

   public ClientboundAnimationSpeedPacket(FriendlyByteBuf buf) {
      this.entityId = buf.readInt();
      this.speed = buf.readFloat();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeInt(this.entityId);
      buf.writeFloat(this.speed);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
               if (Minecraft.getInstance().level != null) {
                  Entity target = Minecraft.getInstance().level.getEntity(this.entityId);
                  if (target != null) {
                     target.getCapability(ModCapabilities.ACTION_ANIMATOR).ifPresent(cap -> cap.setSpeed(this.speed));
                  }
               }
            }));
      return true;
   }
}
