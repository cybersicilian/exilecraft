package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.world.phys.AABB;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.saksolm.monsterexpansion.particles.IForcedParticle;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;
import org.jetbrains.annotations.NotNull;

public class TrackflyGoldParticle extends TextureSheetParticle implements IForcedParticle {
   private static final int NUM_FRAMES = 11;
   private static final int DART_INTERVAL = 15;
   private boolean forceRender = false;
   private final SpriteSet spriteSet;
   private int dartTimer;

   protected TrackflyGoldParticle(
      ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed, ColorParticleOptions pOptions, SpriteSet pSpriteSet
   ) {
      super(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed);
      this.spriteSet = pSpriteSet;
      this.dartTimer = this.random.nextInt(15);
      float variation = (this.random.nextFloat() - 0.5F) * 0.2F;
      float r = Math.max(0.0F, Math.min(1.0F, pOptions.getR() + variation));
      float g = Math.max(0.0F, Math.min(1.0F, pOptions.getG() + variation));
      float b = Math.max(0.0F, Math.min(1.0F, pOptions.getB() + variation));
      this.setColor(r, g, b);
      this.setAlpha(0.9F);
      this.setSprite(pSpriteSet.get(0, 10));
      this.xd = pXSpeed + (this.random.nextDouble() - 0.5) * 0.05;
      this.yd = (this.random.nextDouble() - 0.5) * 0.03;
      this.zd = pZSpeed + (this.random.nextDouble() - 0.5) * 0.05;
      this.quadSize = pOptions.getScale() * (0.6F + this.random.nextFloat() * 0.4F);
      this.lifetime = 60 + this.random.nextInt(40);
      this.gravity = 0.0F;
      this.friction = 0.92F;
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.age++ >= this.lifetime) {
         this.remove();
      } else {
         int frame = Math.min((int)((float)this.age / (float)this.lifetime * 11.0F), 10);
         this.setSprite(this.spriteSet.get(frame, 10));
         this.xd = this.xd + (this.random.nextDouble() - 0.5) * 0.008;
         this.yd = this.yd + (this.random.nextDouble() - 0.5) * 0.005;
         this.zd = this.zd + (this.random.nextDouble() - 0.5) * 0.008;
         if (++this.dartTimer >= 15) {
            this.dartTimer = 0;
            this.xd = this.xd + (this.random.nextDouble() - 0.5) * 0.05;
            this.yd = this.yd + (this.random.nextDouble() - 0.5) * 0.03;
            this.zd = this.zd + (this.random.nextDouble() - 0.5) * 0.05;
         }

         float lifeRatio = (float)this.age / (float)this.lifetime;
         if (lifeRatio > 0.7F) {
            this.alpha = (1.0F - lifeRatio) / 0.3F * 0.9F;
         }

         this.move(this.xd, this.yd, this.zd);
         this.xd = this.xd * (double)this.friction;
         this.yd = this.yd * (double)this.friction;
         this.zd = this.zd * (double)this.friction;
      }
   }

   public int getLightColor(float pPartialTick) {
      return 15728880;
   }

   @NotNull
   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   @Override
   public void setForceRender(boolean force) {
      this.forceRender = force;
   }

   public AABB getRenderBoundingBox(float partialTicks) {
      return this.forceRender ? AABB.INFINITE : super.getRenderBoundingBox(partialTicks);
   }

   public static class Provider implements ParticleProvider<ColorParticleOptions> {
      private final SpriteSet sprite;

      public Provider(SpriteSet pSprites) {
         this.sprite = pSprites;
      }

      public Particle createParticle(
         ColorParticleOptions pType, ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed
      ) {
         return new TrackflyGoldParticle(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed, pType, this.sprite);
      }
   }
}
