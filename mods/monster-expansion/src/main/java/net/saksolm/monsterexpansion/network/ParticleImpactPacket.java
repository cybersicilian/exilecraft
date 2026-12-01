package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;

public class ParticleImpactPacket {
   private final Vec3 impactPos;
   private final int ownerId;

   public ParticleImpactPacket(Vec3 impactPos, int ownerId) {
      this.impactPos = impactPos;
      this.ownerId = ownerId;
   }

   public ParticleImpactPacket(FriendlyByteBuf buf) {
      this.impactPos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
      this.ownerId = buf.readInt();
   }

   public void toBytes(FriendlyByteBuf buf) {
      buf.writeDouble(this.impactPos.x());
      buf.writeDouble(this.impactPos.y());
      buf.writeDouble(this.impactPos.z());
      buf.writeInt(this.ownerId);
   }

   public boolean handle(Supplier<Context> supplier) {
      Context context = supplier.get();
      context.enqueueWork(() -> {
         ServerPlayer player = context.getSender();
         if (player != null) {
            Level level = player.level();
            if (level.getEntity(this.ownerId) instanceof AbstractLargeMonster monster) {
               monster.handleParticleImpact(this.impactPos);
            }
         }
      });
      return true;
   }
}
