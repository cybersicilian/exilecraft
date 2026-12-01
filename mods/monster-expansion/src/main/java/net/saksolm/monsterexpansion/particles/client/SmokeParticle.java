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

public class SmokeParticle extends TextureSheetParticle implements IForcedParticle {
   private static final int NUM_FRAMES = 7;
   private boolean forceRender = false;
   private final SpriteSet spriteSet;
   private final int startFrame;

   protected SmokeParticle(
      ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed, ColorParticleOptions pOptions, SpriteSet pSpriteSet
   ) {
      super(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed);
      this.spriteSet = pSpriteSet;
      this.startFrame = this.random.nextInt(7);
      float variation = (this.random.nextFloat() - 0.5F) * 0.2F;
      float r = Math.max(0.0F, Math.min(1.0F, pOptions.getR() + variation));
      float g = Math.max(0.0F, Math.min(1.0F, pOptions.getG() + variation));
      float b = Math.max(0.0F, Math.min(1.0F, pOptions.getB() + variation));
      this.setColor(r, g, b);
      this.setAlpha(0.8F);
      this.setSprite(pSpriteSet.get(this.startFrame, 6));
      this.xd = pXSpeed + (this.random.nextDouble() - 0.5) * 0.02;
      this.yd = 0.02 + this.random.nextDouble() * 0.12;
      this.zd = pZSpeed + (this.random.nextDouble() - 0.5) * 0.02;
      this.quadSize = pOptions.getScale() * (0.8F + this.random.nextFloat() * 0.4F);
      this.lifetime = 42;
      this.gravity = -0.1F;
      this.friction = 0.96F;
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.age++ >= this.lifetime) {
         this.remove();
      } else {
         int framesRemaining = 6 - this.startFrame;
         int currentFrame = this.startFrame + (int)((float)this.age / (float)this.lifetime * (float)framesRemaining);
         currentFrame = Math.min(currentFrame, 6);
         this.setSprite(this.spriteSet.get(currentFrame, 6));
         this.quadSize *= 1.01F;
         float lifeRatio = (float)this.age / (float)this.lifetime;
         this.alpha = (1.0F - lifeRatio) * 0.8F;
         if (this.alpha < 0.01F) {
            this.remove();
         } else {
            this.yd = this.yd - 0.04 * (double)this.gravity;
            this.move(this.xd, this.yd, this.zd);
            this.xd = this.xd * (double)this.friction;
            this.yd = this.yd * (double)this.friction;
            this.zd = this.zd * (double)this.friction;
         }
      }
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
         return new SmokeParticle(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed, pType, this.sprite);
      }
   }
}
