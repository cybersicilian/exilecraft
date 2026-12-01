package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public class ShockwaveParticle extends TextureSheetParticle {
   protected ShockwaveParticle(ClientLevel world, double x, double y, double z, double xd, double yd, double zd) {
      super(world, x, y, z, xd, yd, zd);
      this.lifetime = 20;
      this.gravity = 0.0F;
      this.xd = 0.0;
      this.yd = 0.0;
      this.zd = 0.0;
      this.scale(0.5F);
   }

   public void tick() {
      super.tick();
      float progress = (float)this.age / (float)this.lifetime;
      this.alpha = 0.5F - progress * 0.5F;
      this.quadSize = 0.5F + 20.0F * progress;
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public static class Provider implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet sprite;

      public Provider(SpriteSet sprite) {
         this.sprite = sprite;
      }

      public Particle createParticle(SimpleParticleType type, ClientLevel world, double x, double y, double z, double xd, double yd, double zd) {
         ShockwaveParticle p = new ShockwaveParticle(world, x, y, z, xd, yd, zd);
         p.pickSprite(this.sprite);
         return p;
      }
   }
}
