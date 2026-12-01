package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.particles.ModParticles;

public class ShockwaveEffectPacket {
   public final Vec3 pos;
   public final Vec3 look;

   public ShockwaveEffectPacket(Vec3 pos, Vec3 look) {
      this.pos = pos;
      this.look = look.normalize();
   }

   public static void encode(ShockwaveEffectPacket pkt, FriendlyByteBuf buf) {
      buf.writeDouble(pkt.pos.x);
      buf.writeDouble(pkt.pos.y);
      buf.writeDouble(pkt.pos.z);
      buf.writeDouble(pkt.look.x);
      buf.writeDouble(pkt.look.y);
      buf.writeDouble(pkt.look.z);
   }

   public static ShockwaveEffectPacket decode(FriendlyByteBuf buf) {
      Vec3 pos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
      Vec3 look = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
      return new ShockwaveEffectPacket(pos, look);
   }

   public static void handle(ShockwaveEffectPacket pkt, Supplier<Context> ctx) {
      ctx.get()
         .enqueueWork(
            () -> {
               Minecraft mc = Minecraft.getInstance();
               if (mc.player != null && mc.level != null) {
                  Vec3 mouthPos = pkt.pos.add(pkt.look.scale(5.0)).add(0.0, 5.0, 0.0);

                  for (int i = 0; i < 1; i++) {
                     double angle = (double)i * (Math.PI / 4);
                     double xOffset = Math.cos(angle) * 0.5;
                     double zOffset = Math.sin(angle) * 0.5;
                     mc.level
                        .addParticle(
                           (ParticleOptions)ModParticles.SHOCKWAVE.get(),
                           mouthPos.x + xOffset,
                           mouthPos.y,
                           mouthPos.z + zOffset,
                           xOffset * 0.2,
                           0.0,
                           zOffset * 0.2
                        );
                  }
               }
            }
         );
      ctx.get().setPacketHandled(true);
   }
}
