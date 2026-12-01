package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent.Context;

public class StunFlagPacket {
   private final int entityId;
   private final boolean isStunned;

   public StunFlagPacket(int entityId, boolean isStunned) {
      this.entityId = entityId;
      this.isStunned = isStunned;
   }

   public StunFlagPacket(FriendlyByteBuf buf) {
      this.entityId = buf.readInt();
      this.isStunned = buf.readBoolean();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeInt(this.entityId);
      buf.writeBoolean(this.isStunned);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> {
         if (Minecraft.getInstance().level != null) {
            Entity entity = Minecraft.getInstance().level.getEntity(this.entityId);
            if (entity != null) {
               entity.getPersistentData().putBoolean("client_stunned", this.isStunned);
            }
         }
      });
      return true;
   }
}
