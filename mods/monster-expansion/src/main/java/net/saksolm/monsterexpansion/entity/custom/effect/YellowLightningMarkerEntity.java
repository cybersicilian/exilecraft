package net.saksolm.monsterexpansion.entity.custom.effect;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.saksolm.monsterexpansion.client.ShakeEasing;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.ScreenShakePacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.particles.options.DebrisParticleOptions;
import net.saksolm.monsterexpansion.particles.options.DustParticleOptions;

public class YellowLightningMarkerEntity extends Entity {
   public static final int WARN_PHASE_TICKS = 40;
   public static final int FADE_TICKS = 4;
   public static final int LIGHT_LEVEL = 10;
   public static final int PHASE_WARN = 0;
   public static final int PHASE_STRIKE = 1;
   public static final int PHASE_FADE = 2;
   private int lastLightLevel = 0;
   private BlockPos lightPos = null;
   private LivingEntity owner;

   public YellowLightningMarkerEntity(EntityType<?> type, Level level) {
      super(type, level);
      this.noPhysics = true;
      this.noCulling = true;
   }

   public YellowLightningMarkerEntity(Level level, Vec3 position, LivingEntity owner) {
      this((EntityType<?>)ModEntities.YELLOW_LIGHTNING_MARKER.get(), level);
      this.setPos(position.x, position.y, position.z);
      this.owner = owner;
   }

   protected void defineSynchedData() {
   }

   public void tick() {
      super.tick();
      if (!this.level().isClientSide) {
         if (this.tickCount <= 40) {
            float progress = (float)this.tickCount / 40.0F;
            int targetLevel = Math.max(1, Math.round(10.0F * progress));
            if (targetLevel != this.lastLightLevel) {
               BlockPos pos = this.blockPosition();
               if (this.lightPos == null) {
                  if (this.level().getBlockState(pos).canBeReplaced()) {
                     this.level().setBlock(pos, (BlockState)Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, targetLevel), 3);
                     this.lightPos = pos;
                     this.lastLightLevel = targetLevel;
                  }
               } else if (this.level().getBlockState(this.lightPos).getBlock() == Blocks.LIGHT) {
                  this.level().setBlock(this.lightPos, (BlockState)Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, targetLevel), 3);
                  this.lastLightLevel = targetLevel;
               }
            }
         }

         if (this.tickCount == 40) {
            this.removeLightBlock();
            this.level()
               .playSound(
                  null,
                  this.getX(),
                  this.getY(),
                  this.getZ(),
                  SoundEvents.LIGHTNING_BOLT_THUNDER,
                  SoundSource.WEATHER,
                  5.0F,
                  0.8F + this.random.nextFloat() * 0.2F
               );
            this.level()
               .playSound(
                  null,
                  this.getX(),
                  this.getY(),
                  this.getZ(),
                  SoundEvents.LIGHTNING_BOLT_IMPACT,
                  SoundSource.WEATHER,
                  2.0F,
                  0.9F + this.random.nextFloat() * 0.2F
               );
            this.spawnImpactEffects();
            ModNetwork.sendToClientsTracking(new ScreenShakePacket(20, 2.0F, ShakeEasing.EASE_OUT_QUAD), this);
         }

         if (this.tickCount > 44) {
            this.discard();
         }
      }
   }

   public void remove(RemovalReason reason) {
      if (!this.level().isClientSide) {
         this.removeLightBlock();
      }

      super.remove(reason);
   }

   private void spawnImpactEffects() {
      Vec3 center = this.position();
      float radius = 1.5F;

      for (int i = 0; i < 50; i++) {
         double angle = this.random.nextDouble() * 2.0 * Math.PI;
         double distance = this.random.nextDouble() * (double)radius;
         Vec3 spawnPos = center.add(Math.cos(angle) * distance, 0.1, Math.sin(angle) * distance);
         BlockPos groundPos = BlockPos.containing(spawnPos).below();
         BlockState groundState = this.level().getBlockState(groundPos);
         if (!groundState.isAir()) {
            DebrisParticleOptions options = new DebrisParticleOptions(groundState);
            Vec3 vel = new Vec3((this.random.nextDouble() - 0.5) * 0.2, this.random.nextDouble() * 0.9, (this.random.nextDouble() - 0.5) * 0.2);
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, spawnPos, vel, true), this);
         }
      }

      for (int ix = 0; ix < 25; ix++) {
         double angle = this.random.nextDouble() * 2.0 * Math.PI;
         double distance = this.random.nextDouble() * (double)radius;
         Vec3 spawnPos = center.add(Math.cos(angle) * distance, 0.1, Math.sin(angle) * distance);
         double speed = 0.05 + this.random.nextDouble() * 0.3;
         double velX = Math.cos(angle) * speed;
         double velY = 0.1 + this.random.nextDouble() * 0.5;
         double velZ = Math.sin(angle) * speed;
         GenericParticlePacket impactPacket = new GenericParticlePacket(
            (ParticleOptions)ModParticles.FLAME_GLOB.get(), spawnPos.add(0.0, 0.1, 0.0), new Vec3(velX * 0.25, velY * 2.5, velZ * 0.25), false
         );
         ModNetwork.sendToClientsTracking(impactPacket, this);
      }

      for (int ix = 0; ix < 5; ix++) {
         double angle = this.random.nextDouble() * 2.0 * Math.PI;
         double distance = this.random.nextDouble() * (double)radius;
         Vec3 spawnPos = center.add(Math.cos(angle) * distance, 0.1, Math.sin(angle) * distance);
         BlockPos groundPos = BlockPos.containing(spawnPos).below();
         BlockState groundState = this.level().getBlockState(groundPos);
         if (!groundState.isAir()) {
            DustParticleOptions options = new DustParticleOptions(groundState);
            Vec3 vel = new Vec3((this.random.nextDouble() - 0.5) * 0.1, this.random.nextDouble() * 0.1, (this.random.nextDouble() - 0.5) * 0.1);
            ModNetwork.sendToClientsTracking(new GenericParticlePacket(options, spawnPos, vel, true), this);
         }
      }
   }

   private void removeLightBlock() {
      if (this.lightPos != null) {
         if (this.level().getBlockState(this.lightPos).getBlock() == Blocks.LIGHT) {
            this.level().removeBlock(this.lightPos, false);
         }

         this.lightPos = null;
      }
   }

   protected void readAdditionalSaveData(CompoundTag tag) {
      if (tag.contains("LightPosX")) {
         this.lightPos = new BlockPos(tag.getInt("LightPosX"), tag.getInt("LightPosY"), tag.getInt("LightPosZ"));
      }

      this.lastLightLevel = tag.getInt("LastLightLevel");
   }

   protected void addAdditionalSaveData(CompoundTag tag) {
      if (this.lightPos != null) {
         tag.putInt("LightPosX", this.lightPos.getX());
         tag.putInt("LightPosY", this.lightPos.getY());
         tag.putInt("LightPosZ", this.lightPos.getZ());
      }

      tag.putInt("LastLightLevel", this.lastLightLevel);
   }

   public Packet<ClientGamePacketListener> getAddEntityPacket() {
      return NetworkHooks.getEntitySpawningPacket(this);
   }
}
