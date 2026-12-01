package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixOneShotAnimationPacket {
   private final int entityId;
   private final ArborixEntity.OneShotAnimation animation;

   public ArborixOneShotAnimationPacket(int entityId, ArborixEntity.OneShotAnimation animation) {
      this.entityId = entityId;
      this.animation = animation;
   }

   public ArborixOneShotAnimationPacket(FriendlyByteBuf buf) {
      this.entityId = buf.readInt();
      this.animation = (ArborixEntity.OneShotAnimation)buf.readEnum(ArborixEntity.OneShotAnimation.class);
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeInt(this.entityId);
      buf.writeEnum(this.animation);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> {
         ClientLevel level = Minecraft.getInstance().level;
         if (level != null && level.getEntity(this.entityId) instanceof ArborixEntity arborix) {
            arborix.handleClientOneShotAnimation(this.animation);
         }
      });
      return true;
   }
}
