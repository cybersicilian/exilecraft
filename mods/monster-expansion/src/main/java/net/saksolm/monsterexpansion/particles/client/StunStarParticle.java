package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

public class StunStarParticle extends TextureSheetParticle {
   private final Entity targetEntity;
   private final double angleOffset;
   private double prevRealX;
   private double prevRealY;
   private double prevRealZ;
   private boolean firstTick = true;
   private final SpriteSet spriteSet;

   protected StunStarParticle(
      ClientLevel level, double x, double y, double z, SpriteSet spriteSet, double entityIdEncoded, double angleOffsetEncoded, double lifetimeEncoded
   ) {
      super(level, x, y, z, 0.0, 0.0, 0.0);
      this.spriteSet = spriteSet;
      this.quadSize *= 2.5F;
      this.setSpriteFromAge(spriteSet);
      this.rCol = 1.0F;
      this.gCol = 1.0F;
      this.bCol = 1.0F;
      this.friction = 1.0F;
      int entityId = (int)entityIdEncoded;
      this.targetEntity = level.getEntity(entityId);
      this.angleOffset = angleOffsetEncoded;
      this.lifetime = (int)lifetimeEncoded;
      if (this.targetEntity == null) {
         this.remove();
      }
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      this.oRoll = this.roll;
      if (this.age++ >= this.lifetime) {
         this.remove();
      } else if (this.targetEntity != null && this.targetEntity.isAlive()) {
         if (!this.targetEntity.getPersistentData().getBoolean("client_stunned")) {
            this.remove();
         } else {
            this.roll += 0.25F;
            double speed = 0.15;
            double currentAngle = (double)this.age * speed + this.angleOffset;
            double radius = 0.7;
            double offsetX = Math.cos(currentAngle) * radius;
            double offsetZ = Math.sin(currentAngle) * radius;
            double bobY = (double)Mth.sin((float)((double)this.age * 0.1 + this.angleOffset)) * 0.1;
            double newX = this.targetEntity.getX() + offsetX;
            double newY = this.targetEntity.getEyeY() + 0.5 + bobY;
            double newZ = this.targetEntity.getZ() + offsetZ;
            if (!this.firstTick) {
               double distance = Math.sqrt(Math.pow(newX - this.prevRealX, 2.0) + Math.pow(newY - this.prevRealY, 2.0) + Math.pow(newZ - this.prevRealZ, 2.0));
               int steps = (int)Math.max(3.0, distance * 20.0);

               for (int i = 0; i < steps; i++) {
                  double t = (double)i / (double)steps;
                  double lerpX = this.prevRealX + (newX - this.prevRealX) * t;
                  double lerpY = this.prevRealY + (newY - this.prevRealY) * t;
                  double lerpZ = this.prevRealZ + (newZ - this.prevRealZ) * t;
                  StunTrailParticle trail = new StunTrailParticle(this.level, lerpX, lerpY, lerpZ, this.spriteSet, this.roll, this.oRoll);
                  Minecraft.getInstance().particleEngine.add(trail);
               }
            }

            this.setPos(newX, newY, newZ);
            this.prevRealX = newX;
            this.prevRealY = newY;
            this.prevRealZ = newZ;
            this.firstTick = false;
         }
      } else {
         this.remove();
      }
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
         return new StunStarParticle(level, x, y, z, this.spriteSet, xd, yd, zd);
      }
   }
}
