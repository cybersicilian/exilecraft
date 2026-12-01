package net.saksolm.monsterexpansion.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.saksolm.monsterexpansion.particles.CustomParticles;

public class GenericParticlePacket {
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

   public static void encode(GenericParticlePacket message, FriendlyByteBuf buffer) {
      buffer.writeId(BuiltInRegistries.PARTICLE_TYPE, message.particle.getType());
      message.particle.writeToNetwork(buffer);
      buffer.writeDouble(message.pos.x);
      buffer.writeDouble(message.pos.y);
      buffer.writeDouble(message.pos.z);
      buffer.writeDouble(message.velocity.x);
      buffer.writeDouble(message.velocity.y);
      buffer.writeDouble(message.velocity.z);
      buffer.writeBoolean(message.force);
   }

   public static GenericParticlePacket decode(FriendlyByteBuf buffer) {
      ParticleOptions particleOptions = readParticle(buffer);
      Vec3 pos = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
      Vec3 velocity = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
      boolean force = buffer.readBoolean();
      return new GenericParticlePacket(particleOptions, pos, velocity, force);
   }

   private static ParticleOptions readParticle(FriendlyByteBuf buffer) {
      ParticleType<?> particleType = (ParticleType<?>)buffer.readById(BuiltInRegistries.PARTICLE_TYPE);
      return readParticle(buffer, (ParticleType<ParticleOptions>)particleType);
   }

   private static <T extends ParticleOptions> T readParticle(FriendlyByteBuf buffer, ParticleType<T> type) {
      return (T)type.getDeserializer().fromNetwork(type, buffer);
   }

   public static void handle(GenericParticlePacket message, Supplier<Context> contextSupplier) {
      Context context = contextSupplier.get();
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
