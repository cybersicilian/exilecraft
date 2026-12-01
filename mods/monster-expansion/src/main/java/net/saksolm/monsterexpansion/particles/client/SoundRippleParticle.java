package net.saksolm.monsterexpansion.particles.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.DistortionFieldHandler;

public class SoundRippleParticle extends TextureSheetParticle {
   protected SoundRippleParticle(ClientLevel pLevel, double pX, double pY, double pZ) {
      super(pLevel, pX, pY, pZ, 0.0, 0.0, 0.0);
      this.lifetime = 15;
      this.gravity = 0.0F;
      this.xd = 0.0;
      this.yd = 0.0;
      this.zd = 0.0;
      this.alpha = 1.0F;
      this.quadSize = 1.0F;
   }

   public void tick() {
      super.tick();
      float progress = (float)this.age / (float)this.lifetime;
      this.alpha = 1.0F * (1.0F - progress);
      this.quadSize = 1.0F + 2.0F * progress;
   }

   public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
      double ix = Mth.lerp((double)partialTicks, this.xo, this.x);
      double iy = Mth.lerp((double)partialTicks, this.yo, this.y);
      double iz = Mth.lerp((double)partialTicks, this.zo, this.z);
      DistortionFieldHandler.registerSource(new Vec3(ix, iy, iz), this.quadSize * 1.2F, this.alpha);
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public static class Provider implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet sprite;

      public Provider(SpriteSet pSprites) {
         this.sprite = pSprites;
      }

      public Particle createParticle(
         SimpleParticleType pType, ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed
      ) {
         SoundRippleParticle p = new SoundRippleParticle(pLevel, pX, pY, pZ);
         p.pickSprite(this.sprite);
         return p;
      }
   }
}
