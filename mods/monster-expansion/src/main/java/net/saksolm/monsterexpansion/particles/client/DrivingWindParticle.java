package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ParticleImpactPacket;
import net.saksolm.monsterexpansion.particles.IForcedParticle;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.ColorParticleOptions;

public class DrivingWindParticle extends TextureSheetParticle implements IForcedParticle {
   private boolean forceRender = false;
   private final int ownerId;

   protected DrivingWindParticle(
      ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pYSpeed, double pZSpeed, ColorParticleOptions pOptions, SpriteSet pSpriteSet
   ) {
      super(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed);
      this.pickSprite(pSpriteSet);
      this.setColor(1.0F, 1.0F, 1.0F);
      this.ownerId = pOptions.getOwnerId();
      this.friction = 0.99F;
      this.gravity = 0.05F;
      this.quadSize = pOptions.getScale() * (0.5F + this.random.nextFloat() * 0.5F);
      this.lifetime = 15 + this.random.nextInt(10);
      this.xd = pXSpeed;
      this.yd = pYSpeed;
      this.zd = pZSpeed;
   }

   public void tick() {
      super.tick();
      LivingEntity hitTarget = null;
      if (this.ownerId != -1) {
         AABB searchBox = this.getBoundingBox().inflate(0.2);

         for (LivingEntity entity : this.level.getEntitiesOfClass(LivingEntity.class, searchBox)) {
            if (entity.getId() != this.ownerId && !(entity instanceof LargeMonsterPartEntity)) {
               hitTarget = entity;
               break;
            }
         }
      }

      boolean hasHit = hitTarget != null;
      if (this.ownerId == -1) {
         if (hasHit || this.onGround) {
            Vec3 impactPos = hasHit ? hitTarget.position() : new Vec3(this.x, this.y, this.z);
            if (this.random.nextDouble() < 0.3) {
               this.spawnMistCloud(impactPos);
            }

            this.remove();
            return;
         }
      } else if (hasHit || this.onGround) {
         Vec3 impactPos = hasHit ? hitTarget.position() : new Vec3(this.x, this.y, this.z);
         ModNetwork.sendToServer(new ParticleImpactPacket(impactPos, this.ownerId));
         if (this.random.nextDouble() < 0.3) {
            this.spawnMistCloud(impactPos);
         }

         this.remove();
         return;
      }

      this.alpha = (1.0F - (float)this.age / (float)this.lifetime) * 0.75F;
   }

   private void spawnMistCloud(Vec3 pos) {
      RandomSource random = this.level.random;
      int mistCount = 1;

      for (int i = 0; i < mistCount; i++) {
         double velX = (random.nextDouble() - 0.5) * 0.3;
         double velY = random.nextDouble() * 0.4;
         double velZ = (random.nextDouble() - 0.5) * 0.3;
         ColorParticleOptions options = new ColorParticleOptions(
            (ParticleType<ColorParticleOptions>)ModParticles.CORE_MIST.get(), 1.0F, 1.0F, 1.0F, 0.3F, this.ownerId
         );
         this.level.addParticle(options, pos.x(), pos.y(), pos.z(), velX, velY, velZ);
      }
   }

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
         return new DrivingWindParticle(pLevel, pX, pY, pZ, pXSpeed, pYSpeed, pZSpeed, pType, this.sprite);
      }
   }
}
