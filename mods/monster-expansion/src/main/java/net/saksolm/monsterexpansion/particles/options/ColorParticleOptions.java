package net.saksolm.monsterexpansion.particles.options;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public class ColorParticleOptions implements ParticleOptions {
   /** Codecs per particle type, as vanilla's ItemParticleOption does: the options carry their own type. */
   public static MapCodec<ColorParticleOptions> codec(ParticleType<ColorParticleOptions> type) {
      return RecordCodecBuilder.mapCodec(
         instance -> instance.group(
                  Codec.FLOAT.fieldOf("r").forGetter(options -> options.r),
                  Codec.FLOAT.fieldOf("g").forGetter(options -> options.g),
                  Codec.FLOAT.fieldOf("b").forGetter(options -> options.b),
                  Codec.FLOAT.fieldOf("scale").forGetter(options -> options.scale),
                  Codec.INT.fieldOf("ownerId").forGetter(options -> options.ownerId)
               )
               .apply(instance, (r, g, b, scale, ownerId) -> new ColorParticleOptions(type, r, g, b, scale, ownerId))
      );
   }

   public static StreamCodec<RegistryFriendlyByteBuf, ColorParticleOptions> streamCodec(ParticleType<ColorParticleOptions> type) {
      return StreamCodec.composite(
         ByteBufCodecs.FLOAT,
         options -> options.r,
         ByteBufCodecs.FLOAT,
         options -> options.g,
         ByteBufCodecs.FLOAT,
         options -> options.b,
         ByteBufCodecs.FLOAT,
         options -> options.scale,
         ByteBufCodecs.INT,
         options -> options.ownerId,
         (r, g, b, scale, ownerId) -> new ColorParticleOptions(type, r, g, b, scale, ownerId)
      );
   }

   private final ParticleType<ColorParticleOptions> type;
   private final float r;
   private final float g;
   private final float b;
   private final float scale;
   private final int ownerId;

   public ColorParticleOptions(ParticleType<ColorParticleOptions> type, float r, float g, float b, float scale, int ownerId) {
      this.type = type;
      this.r = r;
      this.g = g;
      this.b = b;
      this.scale = scale;
      this.ownerId = ownerId;
   }

   public ColorParticleOptions(float r, float g, float b, float scale, int ownerId) {
      this(null, r, g, b, scale, ownerId);
   }

   public ParticleType<?> getType() {
      return this.type;
   }

   public float getR() {
      return this.r;
   }

   public float getG() {
      return this.g;
   }

   public float getB() {
      return this.b;
   }

   public float getScale() {
      return this.scale;
   }

   public int getOwnerId() {
      return this.ownerId;
   }
}
