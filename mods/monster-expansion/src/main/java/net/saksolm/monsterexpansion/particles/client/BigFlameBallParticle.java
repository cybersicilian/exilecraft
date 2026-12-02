package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.Entity;

public class BigFlameBallParticle extends TextureSheetParticle {
   private final Entity targetEntity;

   protected BigFlameBallParticle(ClientLevel level, double x, double y, double z, SpriteSet spriteSet, double entityIdEncoded, double lifetimeEncoded) {
      super(level, x, y, z, 0.0, 0.0, 0.0);
      this.gravity = 0.0F;
      this.xd = 0.0;
      this.yd = 0.0;
      this.zd = 0.0;
      this.friction = 1.0F;
      this.lifetime = (int)lifetimeEncoded;
      this.quadSize = 1.0F;
      this.rCol = 1.0F;
      this.gCol = 1.0F;
      this.bCol = 1.0F;
      this.alpha = 1.0F;
      int entityId = (int)entityIdEncoded;
      if (entityId >= 0) {
         this.targetEntity = level.getEntity(entityId);
         if (this.targetEntity == null) {
            this.remove();
         }
      } else {
         this.targetEntity = null;
      }

      this.pickSprite(spriteSet);
      this.roll = this.random.nextFloat() * (float) (Math.PI * 2);
      this.oRoll = this.roll;
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.age >= this.lifetime) {
         this.remove();
      } else {
         this.age++;
         this.oRoll = this.roll;
         this.roll += 0.15F;
         if (this.targetEntity != null) {
            if (!this.targetEntity.isAlive()) {
               this.remove();
               return;
            }

            this.setPos(this.targetEntity.getX(), this.targetEntity.getY(), this.targetEntity.getZ());
         }
      }
   }

   public int getLightColor(float partialTick) {
      return 15728880;
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public static class Provider implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet spriteSet;

      public Provider(SpriteSet spriteSet) {
         this.spriteSet = spriteSet;
      }

      public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
         return new BigFlameBallParticle(level, x, y, z, this.spriteSet, xd, yd);
      }
   }
}
