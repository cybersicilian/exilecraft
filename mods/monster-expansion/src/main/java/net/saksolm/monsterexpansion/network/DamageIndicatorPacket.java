package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.client.DamageIndicatorManager;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public class DamageIndicatorPacket {
   public final float rawDamage;
   public final float elemDamage;
   public final DamageTypes.ElementType elemType;
   public final float rawHitzoneMultiplier;
   public final double posX;
   public final double posY;
   public final double posZ;

   public DamageIndicatorPacket(float rawDamage, float elemDamage, DamageTypes.ElementType elemType, float rawHitzoneMultiplier, Vec3 pos) {
      this.rawDamage = rawDamage;
      this.elemDamage = elemDamage;
      this.elemType = elemType;
      this.rawHitzoneMultiplier = rawHitzoneMultiplier;
      this.posX = pos.x;
      this.posY = pos.y;
      this.posZ = pos.z;
   }

   public static void encode(DamageIndicatorPacket pkt, FriendlyByteBuf buf) {
      buf.writeFloat(pkt.rawDamage);
      buf.writeFloat(pkt.elemDamage);
      buf.writeEnum(pkt.elemType);
      buf.writeFloat(pkt.rawHitzoneMultiplier);
      buf.writeDouble(pkt.posX);
      buf.writeDouble(pkt.posY);
      buf.writeDouble(pkt.posZ);
   }

   public static DamageIndicatorPacket decode(FriendlyByteBuf buf) {
      float raw = buf.readFloat();
      float elem = buf.readFloat();
      DamageTypes.ElementType type = (DamageTypes.ElementType)buf.readEnum(DamageTypes.ElementType.class);
      float hz = buf.readFloat();
      double x = buf.readDouble();
      double y = buf.readDouble();
      double z = buf.readDouble();
      return new DamageIndicatorPacket(raw, elem, type, hz, new Vec3(x, y, z));
   }

   public static void handle(DamageIndicatorPacket pkt, Supplier<Context> ctx) {
      ctx.get()
         .enqueueWork(
            () -> DistExecutor.unsafeRunWhenOn(
                  Dist.CLIENT,
                  () -> () -> DamageIndicatorManager.add(
                           pkt.rawDamage, pkt.elemDamage, pkt.elemType, pkt.rawHitzoneMultiplier, new Vec3(pkt.posX, pkt.posY, pkt.posZ)
                        )
               )
         );
      ctx.get().setPacketHandled(true);
   }
}
