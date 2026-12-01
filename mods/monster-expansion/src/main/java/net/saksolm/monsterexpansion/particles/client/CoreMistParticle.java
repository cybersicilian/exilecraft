package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.world.phys.AABB;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.client.ModRenderTypes;
import net.saksolm.monsterexpansion.particles.IForcedParticle;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class CoreMistParticle extends TextureSheetParticle implements IForcedParticle {
   private boolean forceRender = false;
   private final float startQuadSize;

   protected CoreMistParticle(
      ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed, ColorParticleOptions pOptions, SpriteSet pSpriteSet
   ) {
      super(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed);
      this.setSpriteFromAge(pSpriteSet);
      this.setColor(pOptions.getR(), pOptions.getG(), pOptions.getB());
      this.friction = 0.9F;
      this.gravity = 0.02F;
      this.quadSize = pOptions.getScale() * (2.5F + this.random.nextFloat() * 1.5F);
      this.lifetime = 60 + this.random.nextInt(20);
      this.xd = pXSpeed;
      this.yd = pYSpeed;
      this.zd = pZSpeed;
      this.startQuadSize = this.quadSize;
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.age++ >= this.lifetime) {
         this.remove();
      } else {
         float progress = (float)this.age / (float)this.lifetime;
         float easedProgress = Mth.sqrt(progress);
         this.quadSize = Mth.lerp(easedProgress, this.startQuadSize, this.startQuadSize * 5.0F);
         this.alpha = (1.0F - easedProgress) * 0.7F * 0.75F;
         this.yd = this.yd - 0.04 * (double)this.gravity;
         this.move(this.xd, this.yd, this.zd);
         this.xd = this.xd * (double)this.friction;
         this.yd = this.yd * (double)this.friction;
         this.zd = this.zd * (double)this.friction;
      }
   }

   public ParticleRenderType getRenderType() {
      return ModRenderTypes.TRANSLUCENT_NO_DEPTH_MASK;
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
         return new CoreMistParticle(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed, pType, this.sprite);
      }
   }
}
