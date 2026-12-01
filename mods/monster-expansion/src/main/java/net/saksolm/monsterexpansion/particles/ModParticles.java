package net.saksolm.monsterexpansion.particles;

import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleOptions.Deserializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.saksolm.monsterexpansion.particles.options.BigDustParticleOptions;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;

public class ModParticles {
   public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, "monsterexpansion");
   public static final RegistryObject<SimpleParticleType> SHOCKWAVE = PARTICLES.register("shockwave_ring_particle", () -> new SimpleParticleType(true));
   public static final RegistryObject<SimpleParticleType> SOUND_RIPPLE = PARTICLES.register("sound_ripple_particle", () -> new SimpleParticleType(true));
   public static final RegistryObject<SimpleParticleType> SOUND_MINE_SPHERE = PARTICLES.register(
      "sound_mine_sphere_particle", () -> new SimpleParticleType(true)
   );
   public static final RegistryObject<ParticleType<DebrisParticleOptions>> DEBRIS = PARTICLES.register(
      "debris_particle", () -> new ParticleType<DebrisParticleOptions>(false, DebrisParticleOptions.DESERIALIZER) {
            public Codec<DebrisParticleOptions> codec() {
               return DebrisParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<DustParticleOptions>> DUST = PARTICLES.register(
      "dust_particle", () -> new ParticleType<DustParticleOptions>(false, DustParticleOptions.DESERIALIZER) {
            public Codec<DustParticleOptions> codec() {
               return DustParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<BigDustParticleOptions>> BIG_DUST = PARTICLES.register(
      "big_dust_particle", () -> new ParticleType<BigDustParticleOptions>(false, BigDustParticleOptions.DESERIALIZER) {
            public Codec<BigDustParticleOptions> codec() {
               return BigDustParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> CORE_MIST = PARTICLES.register(
      "core_mist_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> DRIVING_WIND = PARTICLES.register(
      "driving_wind_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> ICE_SHARD = PARTICLES.register(
      "ice_shard_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> VOLATILE_GLOB = PARTICLES.register(
      "volatile_glob_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> FROST_MOTE = PARTICLES.register(
      "frost_mote_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> BREATH = PARTICLES.register(
      "breath_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<SimpleParticleType> FLAME_GLOB = PARTICLES.register("flame_glob_particle", () -> new SimpleParticleType(true));
   public static final RegistryObject<SimpleParticleType> FLASH = PARTICLES.register("flash_particle", () -> new SimpleParticleType(true));
   public static final RegistryObject<SimpleParticleType> STUN_STAR = PARTICLES.register("stun_star", () -> new SimpleParticleType(true));
   public static final RegistryObject<SimpleParticleType> FLAME_BALL = PARTICLES.register("flame_ball_particle", () -> new SimpleParticleType(true));
   public static final RegistryObject<SimpleParticleType> BIG_FLAME_BALL = PARTICLES.register("big_flame_ball_particle", () -> new SimpleParticleType(true));
   public static final RegistryObject<ParticleType<ColorParticleOptions>> SMOKE = PARTICLES.register(
      "smoke_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> TRACKFLY = PARTICLES.register(
      "trackfly_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );
   public static final RegistryObject<ParticleType<ColorParticleOptions>> TRACKFLY_GOLD = PARTICLES.register(
      "trackflygold_particle", () -> new ParticleType<ColorParticleOptions>(false, ColorParticleOptions.DESERIALIZER) {
            public Codec<ColorParticleOptions> codec() {
               return ColorParticleOptions.CODEC;
            }
         }
   );

   public static void register(IEventBus eventBus) {
      PARTICLES.register(eventBus);
   }
}
