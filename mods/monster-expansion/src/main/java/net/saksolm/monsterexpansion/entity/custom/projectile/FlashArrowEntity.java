package net.saksolm.monsterexpansion.entity.custom.projectile;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.effect.ModEffects;
import net.saksolm.monsterexpansion.entity.ModEntities;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;
import net.saksolm.monsterexpansion.event.RhyzaSetBonusEvents;
import net.saksolm.monsterexpansion.item.ModItems;
import net.saksolm.monsterexpansion.network.FlashbangSequencePacket;
import net.saksolm.monsterexpansion.network.GenericParticlePacket;
import net.saksolm.monsterexpansion.network.ModNetwork;
import net.saksolm.monsterexpansion.network.SoundPacket;
import net.saksolm.monsterexpansion.particles.ModParticles;
import net.saksolm.monsterexpansion.sounds.ModSounds;
import org.jetbrains.annotations.NotNull;

public class FlashArrowEntity extends AbstractArrow {
   private static final int MAX_LIFETIME_IN_AIR = 50;
   private boolean effectTriggered = false;
   private int effectTicks = 0;

   public FlashArrowEntity(EntityType<? extends FlashArrowEntity> entityType, Level level) {
      super(entityType, level);
   }

   public FlashArrowEntity(Level level, LivingEntity shooter) {
      super(ModEntities.FLASH_ARROW.get(), shooter, level, new ItemStack(ModItems.FLASH_ARROW.get()), null);
   }

   @NotNull
   protected ItemStack getDefaultPickupItem() {
      return new ItemStack((ItemLike)ModItems.FLASH_ARROW.get());
   }

   public void tick() {
      super.tick();
      if (this.effectTriggered) {
         this.effectTicks++;
         if (this.effectTicks == 1) {
            this.flashParticles();
         } else if (this.effectTicks >= 3) {
            this.flashEffects();
            this.discard();
         }
      } else {
         boolean inAir = !this.onGround() && this.inGroundTime <= 0;
         if (inAir && this.tickCount >= 50) {
            this.startEffectSequence();
         }
      }
   }

   protected void onHitBlock(@NotNull BlockHitResult result) {
      super.onHitBlock(result);
      this.startEffectSequence();
   }

   private void startEffectSequence() {
      if (!this.effectTriggered && !this.level().isClientSide()) {
         this.effectTriggered = true;
         this.setNoGravity(true);
         this.setDeltaMovement(Vec3.ZERO);
      }
   }

   private void flashParticles() {
      if (!this.level().isClientSide()) {
         Vec3 pos = this.position();
         ParticleOptions flashParticle = ParticleTypes.FLASH;
         ParticleOptions flash = (ParticleOptions)ModParticles.FLASH.get();
         GenericParticlePacket particlePacket = new GenericParticlePacket(flashParticle, pos, Vec3.ZERO, true);
         GenericParticlePacket flashParticlePacket = new GenericParticlePacket(flash, pos, Vec3.ZERO, true);
         ModNetwork.sendToClientsTracking(particlePacket, this);
         ModNetwork.sendToClientsTracking(flashParticlePacket, this);
      }
   }

   private void flashEffects() {
      if (!this.level().isClientSide()) {
         this.level()
            .playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.RHYZA_FLASHBANG.get(), this.getSoundSource(), 5.0F, 1.0F);
         AABB area = this.getBoundingBox().inflate(50.0);

         for (LivingEntity entity : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (!(this.getOwner() instanceof KobekoEntity kobeko) || entity != kobeko.getOwner()) {
               if (entity instanceof ServerPlayer player) {
                  this.handlePlayerFlash(player);
               } else if (!(entity instanceof KobekoEntity kobekox) || this.getOwner() != kobekox) {
                  if (entity instanceof AbstractLargeMonster<?, ?> largeMonster) {
                     largeMonster.flash();
                  } else if (entity instanceof Mob mob) {
                     mob.addEffect(new MobEffectInstance(ModEffects.BLINDED, 400, 0));
                  }
               }
            }
         }
      }
   }

   private void handlePlayerFlash(ServerPlayer player) {
      double GUARANTEED_FLASH_RANGE = 20.0;
      double distanceSq = this.distanceToSqr(player);
      if (distanceSq <= 400.0) {
         this.flashPlayer(player);
      } else {
         boolean hasLineOfSight = player.hasLineOfSight(this);
         Vec3 playerLookVec = player.getViewVector(1.0F);
         Vec3 directionToBoss = this.position().subtract(player.getEyePosition()).normalize();
         double dotProduct = playerLookVec.dot(directionToBoss);
         if (hasLineOfSight && dotProduct > 0.5) {
            this.flashPlayer(player);
         }
      }
   }

   private void flashPlayer(ServerPlayer player) {
      if (!player.isSpectator() && !player.isCreative() && !RhyzaSetBonusEvents.isFullSetWorn(player)) {
         player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 400, 0));
         ModNetwork.sendToPlayer(new FlashbangSequencePacket(), player);
         ModNetwork.sendToPlayer(new SoundPacket(((SoundEvent)ModSounds.RHYZA_FLASHBANG_RING.get()).getLocation(), true), player);
      }
   }

   protected boolean tryPickup(Player pPlayer) {
      return false;
   }
}
