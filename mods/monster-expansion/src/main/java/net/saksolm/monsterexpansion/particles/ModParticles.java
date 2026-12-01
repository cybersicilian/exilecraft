package net.saksolm.monsterexpansion.particles;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;

public class ModParticles {
   public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, "monsterexpansion");
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHOCKWAVE = PARTICLES.register("shockwave_ring_particle", () -> new SimpleParticleType(true));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUND_RIPPLE = PARTICLES.register("sound_ripple_particle", () -> new SimpleParticleType(true));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUND_MINE_SPHERE = PARTICLES.register(
      "sound_mine_sphere_particle", () -> new SimpleParticleType(true)
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<DebrisParticleOptions>> DEBRIS = PARTICLES.register(
      "debris_particle", () -> blockStateType(DebrisParticleOptions.CODEC, DebrisParticleOptions.STREAM_CODEC)
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<DustParticleOptions>> DUST = PARTICLES.register(
      "dust_particle", () -> blockStateType(DustParticleOptions.CODEC, DustParticleOptions.STREAM_CODEC)
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<BigDustParticleOptions>> BIG_DUST = PARTICLES.register(
      "big_dust_particle", () -> blockStateType(BigDustParticleOptions.CODEC, BigDustParticleOptions.STREAM_CODEC)
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> CORE_MIST = PARTICLES.register(
      "core_mist_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> DRIVING_WIND = PARTICLES.register(
      "driving_wind_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> ICE_SHARD = PARTICLES.register(
      "ice_shard_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> VOLATILE_GLOB = PARTICLES.register(
      "volatile_glob_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> FROST_MOTE = PARTICLES.register(
      "frost_mote_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> BREATH = PARTICLES.register(
      "breath_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLAME_GLOB = PARTICLES.register("flame_glob_particle", () -> new SimpleParticleType(true));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLASH = PARTICLES.register("flash_particle", () -> new SimpleParticleType(true));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STUN_STAR = PARTICLES.register("stun_star", () -> new SimpleParticleType(true));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLAME_BALL = PARTICLES.register("flame_ball_particle", () -> new SimpleParticleType(true));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BIG_FLAME_BALL = PARTICLES.register("big_flame_ball_particle", () -> new SimpleParticleType(true));
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> SMOKE = PARTICLES.register(
      "smoke_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> TRACKFLY = PARTICLES.register(
      "trackfly_particle", () -> colorType()
   );
   public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOptions>> TRACKFLY_GOLD = PARTICLES.register(
      "trackflygold_particle", () -> colorType()
   );

   private static ParticleType<ColorParticleOptions> colorType() {
      return new ParticleType<ColorParticleOptions>(false) {
         @Override
         public MapCodec<ColorParticleOptions> codec() {
            return ColorParticleOptions.codec(this);
         }

         @Override
         public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOptions> streamCodec() {
            return ColorParticleOptions.streamCodec(this);
         }
      };
   }

   private static <T extends ParticleOptions> ParticleType<T> blockStateType(MapCodec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
      return new ParticleType<T>(false) {
         @Override
         public MapCodec<T> codec() {
            return codec;
         }

         @Override
         public StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec() {
            return streamCodec;
         }
      };
   }

   public static void register(IEventBus eventBus) {
      PARTICLES.register(eventBus);
   }
}
