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

public class BreathParticle extends TextureSheetParticle implements IForcedParticle {
   private boolean forceRender = false;

   protected BreathParticle(
      ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed, ColorParticleOptions pOptions, SpriteSet pSpriteSet
   ) {
      super(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed);
      this.pickSprite(pSpriteSet);
      this.setColor(1.0F, 1.0F, 1.0F);
      this.friction = 0.96F;
      this.gravity = 0.0F;
      this.xd = pXSpeed;
      this.yd = pYSpeed;
      this.zd = pZSpeed;
      this.quadSize = pOptions.getScale();
      this.lifetime = 5 + this.random.nextInt(10);
   }

   public void tick() {
      super.tick();
      this.quadSize *= 1.2F;
      float lifeRatio = (float)this.age / (float)this.lifetime;
      this.alpha = 1.0F - lifeRatio;
      if (this.alpha < 0.05F) {
         this.remove();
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
         return new BreathParticle(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed, pType, this.sprite);
      }
   }
}
