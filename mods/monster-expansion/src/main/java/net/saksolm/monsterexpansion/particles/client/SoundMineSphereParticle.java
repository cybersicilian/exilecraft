package net.saksolm.monsterexpansion.particles.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.client.DistortionFieldHandler;

public class SoundMineSphereParticle extends TextureSheetParticle {
   private static final float BASE_SIZE = 0.5F;
   private static final float TWITCH_CHANCE = 0.3F;
   private static final float TWITCH_LERP = 0.4F;
   private final Entity targetEntity;
   private double posOffsetX;
   private double posOffsetY;
   private double posOffsetZ;
   private double targetOffsetX;
   private double targetOffsetY;
   private double targetOffsetZ;
   private float targetQuadSize = 0.5F;

   protected SoundMineSphereParticle(ClientLevel level, double x, double y, double z, SpriteSet spriteSet, double entityIdEncoded) {
      super(level, x, y, z, 0.0, 0.0, 0.0);
      this.xd = 0.0;
      this.yd = 0.0;
      this.zd = 0.0;
      this.gravity = 0.0F;
      this.friction = 1.0F;
      this.lifetime = 1073741823;
      this.quadSize = 0.5F;
      this.alpha = 1.0F;
      int entityId = (int)entityIdEncoded;
      this.targetEntity = level.getEntity(entityId);
      if (this.targetEntity == null) {
         this.remove();
      }

      this.roll = this.random.nextFloat() * (float) (Math.PI * 2);
      this.oRoll = this.roll;
      this.pickSprite(spriteSet);
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.targetEntity != null && this.targetEntity.isAlive()) {
         if (this.random.nextFloat() < 0.3F) {
            float r = 0.12F;
            this.targetOffsetX = (double)((this.random.nextFloat() - 0.5F) * r);
            this.targetOffsetY = (double)((this.random.nextFloat() - 0.5F) * r);
            this.targetOffsetZ = (double)((this.random.nextFloat() - 0.5F) * r);
         }

         this.posOffsetX = this.posOffsetX + (this.targetOffsetX - this.posOffsetX) * 0.4F;
         this.posOffsetY = this.posOffsetY + (this.targetOffsetY - this.posOffsetY) * 0.4F;
         this.posOffsetZ = this.posOffsetZ + (this.targetOffsetZ - this.posOffsetZ) * 0.4F;
         this.setPos(
            this.targetEntity.getX() + this.posOffsetX,
            this.targetEntity.getY() + 0.25 + this.posOffsetY,
            this.targetEntity.getZ() + this.posOffsetZ
         );
         if (this.random.nextFloat() < 0.3F) {
            this.targetQuadSize = 0.5F + (this.random.nextFloat() - 0.5F) * 0.25F;
         }

         this.quadSize = this.quadSize + (this.targetQuadSize - this.quadSize) * 0.4F;
         this.oRoll = this.roll;
         this.roll = this.roll + (this.random.nextFloat() - 0.5F) * 0.12F;
      } else {
         this.remove();
      }
   }

   public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
      double ix = Mth.lerp((double)partialTicks, this.xo, this.x);
      double iy = Mth.lerp((double)partialTicks, this.yo, this.y);
      double iz = Mth.lerp((double)partialTicks, this.zo, this.z);
      DistortionFieldHandler.registerSource(new Vec3(ix, iy, iz), this.quadSize * 1.2F, 0.6F);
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
         return new SoundMineSphereParticle(level, x, y, z, this.spriteSet, xd);
      }
   }
}
