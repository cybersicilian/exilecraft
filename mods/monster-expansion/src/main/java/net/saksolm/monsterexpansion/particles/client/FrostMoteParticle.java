package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.world.phys.AABB;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.saksolm.monsterexpansion.particles.IForcedParticle;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class FrostMoteParticle extends TextureSheetParticle implements IForcedParticle {
   private boolean forceRender = false;

   protected FrostMoteParticle(
      ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed, ColorParticleOptions pOptions, SpriteSet pSpriteSet
   ) {
      super(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed);
      this.pickSprite(pSpriteSet);
      this.setColor(pOptions.getR(), pOptions.getG(), pOptions.getB());
      this.gravity = 0.025F;
      this.friction = 0.98F;
      this.quadSize = pOptions.getScale() * (0.4F + this.random.nextFloat() * 0.3F);
      this.lifetime = 80 + this.random.nextInt(40);
      this.xd = pXSpeed;
      this.yd = pYSpeed;
      this.zd = pZSpeed;
   }

   public void tick() {
      super.tick();
      this.xd = this.xd + (double)((this.random.nextFloat() - 0.5F) * 0.005F);
      this.zd = this.zd + (double)((this.random.nextFloat() - 0.5F) * 0.005F);
      this.yd = this.yd + (double)((this.random.nextFloat() - 0.5F) * 0.005F);
      float progress = (float)this.age / (float)this.lifetime;
      this.alpha = 1.0F - Mth.square(progress);
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_LIT;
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
         return new FrostMoteParticle(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed, pType, this.sprite);
      }
   }
}
