package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.saksolm.monsterexpansion.particles.options.ModParticleRenderTypes;

public class FlashParticle extends TextureSheetParticle {
   private final float rotationSpeed;
   private final float maxSize;

   protected FlashParticle(ClientLevel world, double x, double y, double z, double xd, double yd, double zd) {
      super(world, x, y, z, xd, yd, zd);
      this.lifetime = 15;
      this.maxSize = 10.0F;
      this.rotationSpeed = 0.2F;
      this.gravity = 0.0F;
      this.xd = 0.0;
      this.yd = 0.0;
      this.zd = 0.0;
   }

   public void tick() {
      super.tick();
      float progress = (float)this.age / (float)this.lifetime;
      float scale = (float)Math.sin((double)progress * Math.PI);
      this.quadSize = this.maxSize * scale;
      this.oRoll = this.roll;
      this.roll = this.roll + this.rotationSpeed;
   }

   public ParticleRenderType getRenderType() {
      return ModParticleRenderTypes.ADDITIVE_PARTICLE;
   }

   public static class Provider implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet sprite;

      public Provider(SpriteSet sprite) {
         this.sprite = sprite;
      }

      public Particle createParticle(SimpleParticleType type, ClientLevel world, double x, double y, double z, double xd, double yd, double zd) {
         FlashParticle particle = new FlashParticle(world, x, y, z, xd, yd, zd);
         particle.pickSprite(this.sprite);
         return particle;
      }
   }
}
