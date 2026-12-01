package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

public class FlameGlobParticle extends TextureSheetParticle {
   private final SpriteSet spriteSet;

   protected FlameGlobParticle(ClientLevel level, double x, double y, double z, SpriteSet spriteSet, double xd, double yd, double zd) {
      super(level, x, y, z, 0.0, 0.0, 0.0);
      this.spriteSet = spriteSet;
      this.pickSprite(spriteSet);
      this.quadSize *= 1.75F;
      this.rCol = 1.0F;
      this.gCol = 1.0F;
      this.bCol = 1.0F;
      this.hasPhysics = true;
      this.friction = 0.9F;
      this.gravity = 0.08F;
      this.lifetime = 30;
      this.xd = xd + (this.random.nextDouble() - 0.5) * 0.15;
      this.yd = yd + (this.random.nextDouble() - 0.5) * 0.15;
      this.zd = zd + (this.random.nextDouble() - 0.5) * 0.15;
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      this.oRoll = this.roll;
      if (this.age++ >= this.lifetime) {
         this.remove();
      } else {
         this.yd = this.yd - (double)this.gravity;
         this.move(this.xd, this.yd, this.zd);
         this.xd = this.xd * (double)this.friction;
         this.yd = this.yd * (double)this.friction;
         this.zd = this.zd * (double)this.friction;
         if (this.lifetime - this.age <= 6) {
            this.alpha = Mth.clamp(this.alpha - 0.16F, 0.0F, 1.0F);
         }
      }
   }

   public int getLightColor(float partialTick) {
      return 15728880;
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   @OnlyIn(Dist.CLIENT)
   public static class Provider implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet spriteSet;

      public Provider(SpriteSet spriteSet) {
         this.spriteSet = spriteSet;
      }

      public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
         return new FlameGlobParticle(level, x, y, z, this.spriteSet, xd, yd, zd);
      }
   }
}
