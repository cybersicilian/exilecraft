package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.saksolm.monsterexpansion.util.DistExecutor;
import net.saksolm.monsterexpansion.particles.CustomParticles;

public class GenericParticlePacket implements ModPacket {
   private final ParticleOptions particle;
   private final Vec3 pos;
   private final Vec3 velocity;
   private final boolean force;

   public GenericParticlePacket(ParticleOptions particle, Vec3 pos, Vec3 velocity, boolean force) {
      this.particle = particle;
      this.pos = pos;
      this.velocity = velocity;
      this.force = force;
   }

   public static void encode(GenericParticlePacket message, RegistryFriendlyByteBuf buffer) {
      ParticleTypes.STREAM_CODEC.encode(buffer, message.particle);
      buffer.writeDouble(message.pos.x);
      buffer.writeDouble(message.pos.y);
      buffer.writeDouble(message.pos.z);
      buffer.writeDouble(message.velocity.x);
      buffer.writeDouble(message.velocity.y);
      buffer.writeDouble(message.velocity.z);
      buffer.writeBoolean(message.force);
   }

   public static GenericParticlePacket decode(RegistryFriendlyByteBuf buffer) {
      ParticleOptions particleOptions = ParticleTypes.STREAM_CODEC.decode(buffer);
      Vec3 pos = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
      Vec3 velocity = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
      boolean force = buffer.readBoolean();
      return new GenericParticlePacket(particleOptions, pos, velocity, force);
   }

   public static void handle(GenericParticlePacket message, Supplier<PacketContext> contextSupplier) {
      PacketContext context = contextSupplier.get();
      context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GenericParticlePacket.ClientPacketHandler.handleParticle(message)));
      context.setPacketHandled(true);
   }

   public static class ClientPacketHandler {
      public static void handleParticle(GenericParticlePacket message) {
         Level level = Minecraft.getInstance().level;
         if (level != null) {
            CustomParticles.addParticle(
               level,
               message.particle,
               message.force,
               message.pos.x,
               message.pos.y,
               message.pos.z,
               message.velocity.x,
               message.velocity.y,
               message.velocity.z
            );
         }
      }
   }
}
